#!/bin/bash
# Makinedeki en yeni kararlı Xcode'u seçer (beta hariç). Apple ITMS-90725: Nisan 2027'den sonra iOS 27 SDK (Xcode 27) şart;
# GitHub makine imajında öntanımlı Xcode daha eskiyse bile kurulu en yenisiyle derlenir (26 Aralık 2026).
set -euo pipefail
best=$(ls -d /Applications/Xcode_*.app 2>/dev/null | grep -vi beta | sed 's#.*/Xcode_\(.*\)\.app#\1#' | sort -V | tail -1 || true)
if [ -n "$best" ] && [ -d "/Applications/Xcode_$best.app" ]; then
  sudo xcode-select -s "/Applications/Xcode_$best.app"
fi
xcodebuild -version
