#!/usr/bin/env bash
# Apply tema .mtz ke HP Xiaomi lewat USB debugging.
# Pemakaian: ./apply-mtz.sh path/ke/tema.mtz
set -e

FILE="$1"
if [ -z "$FILE" ] || [ ! -f "$FILE" ]; then
  echo "Pemakaian: $0 tema.mtz"; exit 1
fi

command -v adb >/dev/null || { echo "adb tidak ditemukan. Pasang platform-tools dulu."; exit 1; }

echo "Mengecek perangkat..."
adb get-state >/dev/null 2>&1 || { echo "HP belum terhubung / USB debugging belum diizinkan."; exit 1; }

NAME="$(basename "$FILE")"
DEST="/sdcard/MIUI/theme/$NAME"

adb shell mkdir -p /sdcard/MIUI/theme
adb push "$FILE" "$DEST"

# Buka file dengan Theme Manager; tekan "Terapkan" di layar HP.
adb shell am start -a android.intent.action.VIEW \
  -d "file://$DEST" -t "application/octet-stream" \
  -p com.android.thememanager

echo "Selesai. Lanjutkan di layar HP."
