@echo off
REM Apply tema .mtz ke HP Xiaomi lewat USB debugging.
REM Pemakaian: apply-mtz.bat tema.mtz
if "%~1"=="" (
  echo Pemakaian: %0 tema.mtz
  exit /b 1
)
where adb >nul 2>nul || (echo adb tidak ditemukan. Pasang platform-tools dulu. & exit /b 1)

adb shell mkdir -p /sdcard/MIUI/theme
adb push "%~1" "/sdcard/MIUI/theme/%~nx1" || exit /b 1
adb shell am start -a android.intent.action.VIEW -d "file:///sdcard/MIUI/theme/%~nx1" -t "application/octet-stream" -p com.android.thememanager
echo Selesai. Lanjutkan di layar HP.
