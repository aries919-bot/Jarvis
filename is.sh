#!/bin/bash
set -euo pipefail
DEFAULT_BASE="$(git rev-parse --verify main >/dev/null 2>&1 && echo main || echo kariyer-modulu)"
ARIES_BASE_BRANCH="${ARIES_BASE_BRANCH:-$DEFAULT_BASE}"
case "${1:-}" in
  baslat) git switch -c "is/$2" ;;
  denetle)
    git add -u
    git add . ':!.env' ':!local.properties' ':!*.jks' ':!*.keystore'
    git diff --cached "$ARIES_BASE_BRANCH" > .git/fark.diff
    [ -s .git/fark.diff ] || { echo "fark yok"; exit 1; }
    rm -f .git/onay
    python3 denetle.py | tee .git/denetim.txt
    [ "$(grep -v '^[[:space:]]*$' .git/denetim.txt | tail -n 1 | tr -d '*[:space:]')" = "ONAY" ] && touch .git/onay && echo ">> ONAY alindi" || echo ">> ONAY YOK"
    ;;
  bitir)
    bash "$0" denetle
    [ -f .git/onay ] || { echo "RED: .git/denetim.txt oku, duzelt, tekrar bitir"; exit 1; }
    rm -f .git/onay
    b="$(git branch --show-current)"
    git commit -m "$b"
    git switch "$ARIES_BASE_BRANCH" && git merge --no-ff "$b" -m "birlestir: $b"
    ;;
  *) echo "kullanim: is.sh baslat <ad> | denetle | bitir" ;;
esac
