#!/bin/sh
# Tests the hooks in throwaway repositories, with a stand in for build.sh.
set -eu
hooks=$(cd "$(dirname "$0")/.." && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/jfn-hook-tests.XXXXXX")
trap 'rm -rf "$work"' EXIT
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE
mkdir "$work/tmp"; TMPDIR="$work/tmp"; export TMPDIR
count=0
pass() { count=$((count + 1)); }
broken() { echo "FAILED: $1" >&2; exit 1; }
good() { if "$@" >"$work/out" 2>&1; then pass; else cat "$work/out"; broken "should pass: $label"; fi; }
bad() { if "$@" >"$work/out" 2>&1; then broken "should be refused: $label"; else pass; fi; }
message() { printf "$1" | sh "$hooks/check-message.sh"; }

label=plain; good message 'feat(app): add a thing\n\nAdds the thing.\n'
label=breaking; good message 'fix(we-2)!: change a thing\n\nChanges it.\n'
label=merge; good message "Merge branch 'x'\n"
label='ordinary words'; good message 'build(app): x\n\nBuilt with Kotlin. Made by hand.\n'
label='no scope'; bad message 'feat: add\n\nBody.\n'
label='unknown type'; bad message 'wip(app): add\n\nBody.\n'
label='no body'; bad message 'feat(app): add\n'
label='no blank line'; bad message 'feat(app): add\nBody.\n'
label='long title'; bad message "feat(app): $(printf '%070d' 0)\n\nBody.\n"
label='co-author'; bad message 'feat(app): add\n\nBody.\n\nCo-Authored-By: Someone <a@b.c>\n'
label='generated with'; bad message 'feat(app): add\n\nGenerated with [Claude Code](https://x)\n'
label='attributed merge'; bad message "Merge branch 'x'\n\nCo-Authored-By: Someone <a@b.c>\n"

git init -q --bare "$work/remote"
git init -q -b main "$work/repo"
cd "$work/repo"
git config user.name Test; git config user.email test@example.invalid; git config commit.gpgsign false
echo 'exit 0' >build.sh; git add .; git commit -qm 'Initial commit'
mkdir .githooks; mkdir .githooks/tests; echo 'exit 0' >.githooks/tests/test-hooks.sh; cp "$hooks"/library.sh "$hooks"/check-message.sh "$hooks"/commit-msg "$hooks"/pre-commit "$hooks"/pre-push .githooks/
sed -i.old "s/^baseline=.*/baseline=$(git rev-parse HEAD)/" .githooks/pre-push; rm .githooks/pre-push.old
git config core.hooksPath .githooks; git remote add origin "$work/remote"; git add .
commit() { git commit -q -m "$1" -m "Body."; }

git init -q --bare "$work/empty"
git rm -q --cached build.sh; git commit -q --no-verify --amend -m 'Initial commit'
sed -i.old "s/^baseline=.*/baseline=$(git rev-parse HEAD)/" .githooks/pre-push; rm .githooks/pre-push.old
label='first push of a commit with nothing to build'; good git push -q "$work/empty" main
git add .
label='good commit'; good commit 'feat(app): one'
label='bad message through git'; bad commit 'nope'
echo 'exit 1' >build.sh
label='broken file that is not staged'; echo a >a; git add a; good commit 'feat(app): two'
label='broken file that is staged'; git add build.sh; bad commit 'feat(app): three'
git reset -q --hard
label='first push'; good git push -q origin main
label='push another branch'; bad git push -q origin main:other
label='delete main'; bad git push -q origin :main
git commit -q --no-verify --allow-empty -m 'skipped the hook'
label='bad message at push'; bad git push -q origin main
git reset -q --hard HEAD~1
echo 'exit 1' >build.sh; git add .; git commit -q --no-verify -m 'fix(app): broken' -m 'Body.'
label='broken build at push'; bad git push -q origin main
git reset -q --hard HEAD~2; echo b >b; git add b; git commit -q -m 'feat(app): other' -m 'Body.'
label='overwrite main'; bad git push -q --force origin main
[ -z "$(ls "$TMPDIR")" ] || broken "a copy was left behind"
echo "$count hook checks passed"
