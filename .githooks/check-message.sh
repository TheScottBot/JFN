#!/bin/sh
# Checks one commit message, read from standard input. Prints the first broken rule and fails.
set -eu
message=$(cat)
title=$(printf '%s\n' "$message" | sed -n 1p)
fail() { printf 'commit message: %s\n' "$*" >&2; exit 1; }

robot=$(printf '\360\237\244\226')
names='claude|anthropic|chatgpt|openai|copilot|codex|gemini|an? (ai|llm)'
if printf '%s\n' "$message" | grep -qiE \
    "^[[:space:]]*co-?author|noreply@(anthropic|openai)\.com|$robot|(generated|written|made|created|built|assisted|authored|developed)[- ](by|with|using):? *\[?($names)([^a-z]|$)|(ai|llm)[- ](generated|assisted)"; then
    fail "remove the attribution line"
fi

# Titles git writes itself.
case $title in
    "Merge "* | 'Revert "'* | 'Reapply "'*) exit 0 ;;
esac

printf '%s\n' "$title" |
    grep -qE '^(feat|fix|docs|test|build|ci|chore|refactor)\([a-z][a-z0-9-]*\)!?: [^ ]' ||
    fail "the title must be type(scope): summary, with type feat, fix, docs, test, build, ci, chore or refactor"
[ "${#title}" -le 72 ] || fail "the title is ${#title} characters; the limit is 72"
[ -z "$(printf '%s\n' "$message" | sed -n 2p)" ] || fail "leave a blank line after the title"
printf '%s\n' "$message" | sed 1,2d | grep -q '[[:alnum:]]' || fail "add a short body saying what changed"
