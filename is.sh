#!/bin/bash
set -euo pipefail
# Kod tabani (yeni isler buradan dallanir ve PR buna acilir). Degistirmek icin: ARIES_BASE_BRANCH=... bash is.sh ...
ARIES_BASE_BRANCH="${ARIES_BASE_BRANCH:-is/nitelik-yas-iptal}"

base_ref() {
  if git rev-parse --verify -q "$ARIES_BASE_BRANCH" >/dev/null; then echo "$ARIES_BASE_BRANCH"; else echo "origin/$ARIES_BASE_BRANCH"; fi
}
son_not() {
  git ls-tree --name-only origin/durum | grep -E '^S[0-9]+_DURUM\.md$' | sort -V | tail -n 1
}

case "${1:-}" in
  durum)
    # En son oturum notunu yazdirir. Her oturum bununla baslar.
    git fetch -q origin +refs/heads/durum:refs/remotes/origin/durum
    son="$(son_not)"
    echo ">> En son oturum notu: $son (durum dali)"
    git show "origin/durum:$son"
    ;;
  not)
    # Yeni oturum notunu stdin'den okur, numarayi otomatik verir, durum dalina yazar (force yok).
    git fetch -q origin +refs/heads/durum:refs/remotes/origin/durum
    son="$(son_not)"
    n=$(( ${son//[!0-9]/} + 1 ))
    d="$(mktemp -d)"
    git worktree add -q --detach "$d" origin/durum
    cat > "$d/S${n}_DURUM.md"
    [ -s "$d/S${n}_DURUM.md" ] || { git worktree remove --force "$d"; echo "bos not yazilmaz"; exit 1; }
    git -C "$d" add "S${n}_DURUM.md"
    git -C "$d" commit -q -m "S${n}: kayit"
    git -C "$d" push -q origin HEAD:durum || { git worktree remove --force "$d"; echo "push olmadi (baska bulut yazdi?): tekrar dene"; exit 1; }
    git worktree remove --force "$d"
    echo ">> S${n}_DURUM.md durum dalina yazildi"
    ;;
  baslat)
    [ -n "${2:-}" ] || { echo "kullanim: is.sh baslat <ad>"; exit 1; }
    git fetch -q origin "+refs/heads/$ARIES_BASE_BRANCH:refs/remotes/origin/$ARIES_BASE_BRANCH"
    if git ls-remote --exit-code --heads origin "is/$2" >/dev/null 2>&1; then
      echo "DUR: is/$2 zaten var. Baska bir bulut bu uzerinde calisiyor olabilir; baska is sec."
      exit 1
    fi
    git switch -c "is/$2" "origin/$ARIES_BASE_BRANCH"
    ;;
  denetle)
    git add -u
    git add . ':!.env' ':!local.properties' ':!*.jks' ':!*.keystore'
    git diff --cached "$(base_ref)" > .git/fark.diff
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
    # Merge YOK: dali gonder, PR'i Cem birlestirir ("Onay: PR #N'yi merge et").
    if git push -u origin "$b"; then
      url="$(git remote get-url origin | sed -E 's#\.git$##')"
      echo ">> PR ac: $url/compare/$ARIES_BASE_BRANCH...$b?expand=1"
    else
      echo ">> push olmadi: baglantiyi kontrol edip 'git push -u origin $b' calistir"
    fi
    ;;
  *) echo "kullanim: is.sh durum | not | baslat <ad> | denetle | bitir" ;;
esac
