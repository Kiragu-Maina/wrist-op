#!/usr/bin/env bash
set -euo pipefail

# x-harvest.sh: Weekly git-log harvest across active repos -> Markdown starter + wrist-ping.
# Works on macOS and Linux.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${WRISTOP_CONFIG:-$HOME/.config/wrist-op/config.env}"
if [[ -f "$CONFIG_FILE" ]]; then
  # shellcheck disable=SC1090
  source "$CONFIG_FILE"
fi

OUT_DIR="${WRISTOP_HARVEST_DIR:-$HOME/x-routine/drafts}"
DATE_STR="$(date +%Y-%m-%d)"
OUT_FILE="$OUT_DIR/harvest-$DATE_STR.md"

# Configure WRISTOP_REPOS in ~/.config/wrist-op/config.env as a colon-separated list:
#   WRISTOP_REPOS="$HOME/code/my-app:$HOME/code/my-api"
if [[ -z "${WRISTOP_REPOS:-}" ]]; then
  echo "Error: WRISTOP_REPOS is not set in $CONFIG_FILE" >&2
  exit 1
fi

mkdir -p "$OUT_DIR"

{
  echo "# Weekly X Content Harvest - $DATE_STR"
  echo
  echo "> Prompt for your AI assistant: Turn the most interesting fixes below into 5-7 plain-language X post drafts for your audience. Strip internal IPs, client names, and credentials."
  echo
} > "$OUT_FILE"

FOUND_ANY=0
IFS=':' read -r -a REPO_LIST <<< "$WRISTOP_REPOS"

for repo in "${REPO_LIST[@]}"; do
  if [[ -d "$repo/.git" ]]; then
    NAME="$(basename "$repo")"
    LOG="$(git -C "$repo" log --since="7 days ago" --no-merges \
      --pretty=format:"- %ad | %s" --date=short --stat \
      | grep -viE "secret|password|token|apikey|api_key|private|credential" || true)"

    if [[ -n "$LOG" ]]; then
      FOUND_ANY=1
      {
        echo "## $NAME"
        echo '```text'
        echo "$LOG"
        echo '```'
        echo
      } >> "$OUT_FILE"
    fi
  fi
done

if [[ "$FOUND_ANY" -eq 0 ]]; then
  echo "_No commits found in the last 7 days across configured repos._" >> "$OUT_FILE"
fi

"$SCRIPT_DIR/wrist-ping" --routine "X Harvest Ready" "Review harvest-$DATE_STR.md (10m)"
