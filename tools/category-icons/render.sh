#!/bin/sh
# Renders the category icons drawn here (vegetables, fruits) into app/src/main/res/drawable-*dpi,
# at the sizes the other category icons use (50dp list icon, 100dp large icon).
# Needs a headless Chrome: pass its path as CHROME, or Playwright's cached chrome-headless-shell is used.
set -e
cd "$(dirname "$0")"
CHROME="${CHROME:-$(ls -d "$HOME"/Library/Caches/ms-playwright/chromium_headless_shell-*/chrome-headless-shell-*/chrome-headless-shell 2>/dev/null | tail -1)}"
[ -x "$CHROME" ] || { echo "no headless Chrome found; set CHROME" >&2; exit 1; }
RES=../../app/src/main/res
render() { # name size out
  html=$(mktemp -t icon).html
  printf '<html><body style="margin:0;background:transparent"><img src="file://%s/%s.svg" width="%s" height="%s" style="display:block"></body></html>' "$PWD" "$1" "$2" "$2" > "$html"
  "$CHROME" --headless --no-sandbox --hide-scrollbars --default-background-color=00000000 \
    --window-size="$2,$2" --screenshot="$3" "file://$html" >/dev/null 2>&1
  rm -f "$html"
}
for name in vegetables fruits; do
  for d in mdpi:50 hdpi:75 xhdpi:100 xxhdpi:150 xxxhdpi:200; do
    dir="$RES/drawable-${d%%:*}"; px="${d##*:}"
    [ -d "$dir" ] || continue
    render "$name" "$px" "$PWD/$dir/$name.png"
    render "$name" "$((px * 2))" "$PWD/$dir/${name}_large.png"
  done
done
