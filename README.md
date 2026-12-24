# JFN

Just Fucking Navigate. Share a place from Google Maps on Android and send it
straight to a Wahoo ELEMNT, without saving a route first.

The Wahoo app can already send a place to an ELEMNT, but it often fails to read
the links Google Maps shares and shows "Oops!". JFN works out where the place is
and opens Wahoo's own prompt with the location filled in.

Works with an unmodified Wahoo app. Tested with Wahoo 7.7.0, an ELEMNT ROAM and
a Pixel 10 Pro on Android 17. Not affiliated with Wahoo or Google.

## Using it

1. In Google Maps, open a place and tap **Share**.
2. Choose **JFN**, not Wahoo. Press and hold it to pin it, if your phone offers that.
3. Check the pin on Wahoo's map, then tap **Navigate**.

The ELEMNT works out the route itself, so it needs a GPS fix.

It also takes Apple Maps links that contain coordinates, `geo:` links and plain
`latitude, longitude` text.

### When it doesn't work

| What you see | Why |
|---|---|
| "Oops!" | You shared to Wahoo rather than JFN |
| "We weren't able to send your route" | The ELEMNT refused it. It refuses places that are too far away |
| "Ready", but nothing on the ELEMNT | Wahoo says "Ready" after a second whether or not the send worked. Check the ELEMNT is connected |
| A route appears later | Wahoo's code queues a place shared while the ELEMNT is off, and sends it on reconnecting (not tested) |

## Installing

Download the APK from the
[latest release](https://github.com/TheScottBot/JFN/releases/latest) and open it
on your phone. It needs Android 10 or later, and the Wahoo app with your ELEMNT
already paired.

### Building it yourself

You need a JDK, the Android SDK with platform 37, and a phone with USB debugging
on. Gradle fetches everything else.

```bash
ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew installDebug
```

This build is signed with your Android debug key. Android won't install it over a
copy with a different key, such as the one from Releases, so uninstall that first.

### Release builds

`./gradlew assembleRelease` makes an unsigned app, unless there is a key called
`jfn` in `~/Keystores/jfn-release.jks` and its password is in
`JFN_KEYSTORE_PASSWORD`. Then it is signed.

## How it works

1. If the shared text contains coordinates, use them.
2. Otherwise follow the Google link, only over HTTPS and only on Google's own
   hosts, stopping before the cookie consent page that trips Wahoo up.
3. Google's links often hold a name but no coordinates, so look the name up with
   Android's geocoder. The link's feature ID gives a rough position, used to pick
   the right match and to reject any more than 30 km away.
4. Open Wahoo's prompt:

   ```
   wahooapp://import_route_from_location/locationToElemnt?lat=51.500729&lng=-0.124625
   ```

That link is not documented by Wahoo, so an update to their app could break it.

JFN asks only for internet access. It has no analytics and does not log
coordinates. Place names go to Android's geocoder, which is Google's on most phones.

## Working on it

The code is in `app/src/main/kotlin/fyi/punkdev/jfn`.

| File | Job |
|---|---|
| `MapLink.kt` | Reads links and text. No network, no Android |
| `Resolver.kt` | Decides how a share becomes a destination |
| `ShareActivity.kt` | The Android part: network, geocoder, opening Wahoo |

### Tests

`build.sh` runs every check, including Android lint, then builds the app.

```bash
./build.sh
```

From many and fast to few and slow:

| Layer | What it covers | Runs |
|---|---|---|
| Parser | Every link format, on its own | every build |
| Lookup | Redirects, consent and choosing a match, with a fake web and geocoder | every build |
| App | The built release APK: app ID, share list entry, names, permissions | every build |
| Phone | The real app opening Wahoo's real prompt | by hand |

The phone tests open and close Wahoo's prompt three times. Don't tap Navigate
while they run.

```bash
test/phone.sh
```

### Continuous integration

Every push and pull request to GitHub runs two jobs:

- **checks** runs `build.sh`, the hook tests and the commit message rules.
- **f-droid** uses F-Droid's own tools to check the recipe in
  `fdroid/fyi.punkdev.jfn.yml`, scan for anything that isn't free software and
  build the app from a fresh clone.

To run the F-Droid job yourself, with `fdroidserver` from pip and Gradle at the
version in `gradle/wrapper/gradle-wrapper.properties`:

```bash
test/fdroid.sh
```

### New versions

1. Change `versionName` and `versionCode` in both `app/build.gradle.kts` and the
   recipe. The F-Droid job fails if they differ.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`. The rest of
   the store listing is in the same folder.
3. Commit, tag it `v<versionName>`, and build the signed app from that commit.
4. Attach it to the GitHub release as `jfn-<versionName>.apk`. F-Droid publishes
   that file only if it matches its own build.

To check the match, with the released commit checked out:

```bash
COMPARE=yes test/fdroid.sh
```

### Git hooks

Turn them on once per clone:

```bash
git config core.hooksPath .githooks
```

- **pre-commit** tests and builds exactly what is staged.
- **commit-msg** wants `type(scope): summary` in 72 characters or fewer, a blank
  line, then a short body. Types are feat, fix, docs, test, build, ci, chore and
  refactor. Attribution lines are refused.
- **pre-push** allows only `main`, never overwriting it, and checks the new
  messages, the build and the hooks themselves.

```bash
sh .githooks/tests/test-hooks.sh
```

## Licence

MIT. See [LICENSE](LICENSE).
