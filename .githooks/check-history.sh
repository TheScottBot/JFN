#!/bin/sh
# Checks the recorded message of every commit after BASE up to TIP.
#     sh .githooks/check-history.sh TIP [BASE]
# BASE defaults to the commit in history-baseline, where the message rules begin.
set -eu
hooks=$(cd "$(dirname "$0")" && pwd)
base=${2:-$(cat "$hooks/history-baseline")}
commits=$(git rev-list --reverse "$base..$1")
for commit in $commits; do
    git log -1 --format=%B "$commit" | sh "$hooks/check-message.sh" || {
        echo "in commit $(git log -1 --format='%h %s' "$commit")" >&2
        exit 1
    }
done
