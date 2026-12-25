#!/usr/bin/env bash
# Commits everything but .claude/settings.json (the owner's own change), message from stdin.
# Commits are by jamesashley1 alone (owner, 2026-12-24): the GitHub account's noreply address, no co-author line.
set -eu
cd "$(dirname "$0")/../.."
# Owner, 2026-12-24 23:40: no commit until after midnight.
[ "$(date +%Y%m%d)" -ge 20261225 ] || { echo "no commit before midnight (owner)"; exit 1; }
MAIL="$(gh api user --jq .id)+jamesashley1@users.noreply.github.com"
git -c core.safecrlf=false add -A ${PATHS:-.}; git reset -q .claude/settings.json  # PATHS="docs production" commits only those
if git diff --cached --name-only | grep -iE '\.(jks|keystore)$|local\.properties$|(^|/)\.env'; then echo "secret in the commit: stopped"; exit 1; fi
git -c user.name=jamesashley1 -c user.email="$MAIL" commit -q -F -
git log -1 --format='%h %an: %s'
