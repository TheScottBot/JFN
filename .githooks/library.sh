# Shared by the hooks here, cut down from tfii's. Sourced after hook_name is set. POSIX sh.
# Checks run on a temporary copy of what is being committed or pushed, never the working tree.
set -eu

repository_root=$(git rev-parse --show-toplevel)
index_file=$(git rev-parse --path-format=absolute --git-path index)
copy_directory=""

say() { printf '%s: %s\n' "$hook_name" "$*"; }
refuse() { printf '%s: refused: %s\n' "$hook_name" "$*" >&2; exit 1; }

clean_up() { [ -z "$copy_directory" ] || rm -rf "$copy_directory"; }
trap clean_up EXIT
trap 'exit 130' INT
trap 'exit 143' HUP TERM

make_copy_directory() {
    copy_directory=$(mktemp -d "${TMPDIR:-/tmp}/jfn-$hook_name.XXXXXX")
    mkdir "$copy_directory/tree"
}

copy_index() {
    make_copy_directory
    GIT_INDEX_FILE="$index_file" git checkout-index --all --prefix="$copy_directory/tree/"
}

copy_commit() {
    make_copy_directory
    GIT_INDEX_FILE="$copy_directory/index" git read-tree "$1"
    GIT_INDEX_FILE="$copy_directory/index" git checkout-index --all --prefix="$copy_directory/tree/"
}

# Runs the parser checks, then builds and signs the app, all inside the copy.
build_copy() {
    [ -f "$copy_directory/tree/build.sh" ] || refuse "build.sh is missing from what is being checked"
    if ! (cd "$copy_directory/tree" && unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE &&
        zsh ./build.sh </dev/null) >"$copy_directory/log" 2>&1; then
        grep -v '^WARNING' "$copy_directory/log" >&2
        refuse "the build or its checks failed"
    fi
}
