#!/bin/sh
# Builds the commit checked out here the way F-Droid does, with F-Droid's own tools:
# checks the recipe, scans the source for anything not free, builds from a fresh clone, then scans the app.
# Needs fdroid (pip install fdroidserver) and Gradle at the wrapper's version. Uncommitted changes are not seen.
#     test/fdroid.sh [FOLDER FOR THE BUILT APP]
# With COMPARE=yes it also checks that the build matches the signed app on GitHub Releases.
# That works only on a released commit, because the app records the commit it was built from.
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
[ -z "${1:-}" ] || output=$(cd "$1" && pwd)
app=fyi.punkdev.jfn
commit=$(git -C "$root" rev-parse HEAD)
gradle=${GRADLE:-$(command -v gradle)}
sdk=${ANDROID_HOME:-$HOME/Library/Android/sdk}

wanted=$(sed -n 's/.*gradle-\([0-9.]*\)-bin.zip/\1/p' "$root/gradle/wrapper/gradle-wrapper.properties")
"$gradle" --version | grep -qx "Gradle $wanted" || { echo "Needs Gradle $wanted: set GRADLE to its path" >&2; exit 1; }

# The recipe must describe the version being built.
for field in versionName versionCode; do
    built=$(sed -n "s/^ *$field = \"*\([^\"]*\)\"*$/\1/p" "$root/app/build.gradle.kts")
    listed=$(sed -n "s/^  *-* *$field: //p" "$root/fdroid/$app.yml" | tail -1)
    [ "$built" = "$listed" ] || { echo "$field is $built in the app but $listed in the F-Droid recipe" >&2; exit 1; }
done

# The store listing, which F-Droid reads from the tagged commit.
listing=$root/fastlane/metadata/android/en-US
code=$(sed -n 's/^ *versionCode = //p' "$root/app/build.gradle.kts")
fits() { [ -s "$listing/$1" ] && [ "$(wc -m <"$listing/$1")" -le "$2" ] || { echo "$1 is missing or over $2 characters" >&2; exit 1; }; }
fits title.txt 50
fits short_description.txt 80
fits full_description.txt 4000
fits "changelogs/$code.txt" 500

work=$(mktemp -d "${TMPDIR:-/tmp}/jfn-fdroid.XXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir "$work/metadata"
sed "s/^    commit: .*/    commit: $commit/" "$root/fdroid/$app.yml" >"$work/metadata/$app.yml"
if [ "${COMPARE:-}" != yes ]; then
    sed '/^Binaries:/d; /^AllowedAPKSigningKeys:/d' "$work/metadata/$app.yml" >"$work/recipe"
    mv "$work/recipe" "$work/metadata/$app.yml"
fi
printf 'sdk_path: %s\ngradle: %s\n' "$sdk" "$gradle" >"$work/config.yml"
chmod 600 "$work/config.yml"
# F-Droid's own lists of categories and warning labels, which the recipe is checked against.
mkdir "$work/config"
for list in categories antiFeatures; do
    curl -sSf --retry 3 -o "$work/$list.yml" "https://gitlab.com/fdroid/fdroiddata/-/raw/master/config/$list.yml"
    grep -v '^ *icon:' "$work/$list.yml" >"$work/config/$list.yml" # The icon files are not fetched.
done
rm "$work"/categories.yml "$work"/antiFeatures.yml

# The recipe names the public repository; read this checkout instead, so unpushed commits can be tested.
GIT_CONFIG_COUNT=2
GIT_CONFIG_KEY_0=url.file://$root.insteadOf GIT_CONFIG_VALUE_0=https://github.com/TheScottBot/JFN.git
GIT_CONFIG_KEY_1=protocol.file.allow GIT_CONFIG_VALUE_1=always
export GIT_CONFIG_COUNT GIT_CONFIG_KEY_0 GIT_CONFIG_VALUE_0 GIT_CONFIG_KEY_1 GIT_CONFIG_VALUE_1

cd "$work"
# The tools expect the recipe to be in a Git repository, as it is at F-Droid.
git init -q . && git add metadata
git -c user.name=JFN -c user.email=jfn@example.invalid -c commit.gpgsign=false commit -qm "Recipe"
fdroid lint "$app"
fdroid build --verbose "$app:$code"
# A failed build does not always make fdroid exit with an error, so look for the app itself.
[ -f "unsigned/${app}_$code.apk" ] || { echo "F-Droid's tools did not build the app" >&2; exit 1; }
fdroid scanner --exit-code "unsigned/${app}_$code.apk"
[ -z "${1:-}" ] || cp "unsigned/${app}_$code.apk" "$output/"
echo "F-Droid's tools accept and build $commit"
