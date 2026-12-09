# MTZ Apply

Aplikasi Android sederhana untuk menerapkan tema Xiaomi (`.mtz`) di MIUI/HyperOS, dengan aktivasi izin lewat **USB debugging**.

## Cara kerja

1. Aplikasi menyalin file `.mtz` pilihanmu ke `/sdcard/MIUI/theme/`.
2. Aplikasi membuka file itu dengan Theme Manager (`com.android.thememanager`).
3. Kamu menekan **Terapkan** di Theme Manager.

> Status: kode belum diuji di perangkat nyata. Perilaku Theme Manager bisa berbeda antar versi HyperOS, jadi jalur folder dan intent mungkin perlu disesuaikan.

## Aktivasi lewat USB debugging

Android 11+ tidak mengizinkan aplikasi menulis ke `/sdcard/MIUI/theme/` tanpa izin "Akses semua file". Izin ini bisa diberikan lewat ADB, tanpa root.

1. Aktifkan **Opsi Pengembang**: Pengaturan > Tentang ponsel > ketuk **Versi MIUI/OS** 7 kali.
2. Pengaturan > Pengaturan tambahan > Opsi pengembang > aktifkan **Debugging USB** (dan **Instal via USB** bila ada).
3. Sambungkan HP ke PC dengan kabel USB, pilih **Izinkan** pada dialog "Izinkan debugging USB?".
4. Di PC (sudah ada [platform-tools](https://developer.android.com/tools/releases/platform-tools)), jalankan:

   ```
   adb devices
   adb shell appops set com.faranignis.mtzapply MANAGE_EXTERNAL_STORAGE allow
   ```

   Tombol **Salin perintah ADB** di aplikasi menyalin baris kedua.
5. Buka aplikasi, pilih `.mtz`, tekan **Apply tema**.

## Tanpa aplikasi (hanya PC)

```
./scripts/apply-mtz.sh tema.mtz      # Linux/macOS
scripts\apply-mtz.bat tema.mtz       # Windows
```

Skrip mendorong file ke `/sdcard/MIUI/theme/` lalu membuka Theme Manager lewat `adb shell am start`.

## Build

- **GitHub Actions**: push ke `main`, lalu ambil `mtz-apply-debug` di tab Actions > Artifacts.
- **Lokal**: `gradle assembleDebug` (Gradle 8.9, JDK 17). Hasil: `app/build/outputs/apk/debug/app-debug.apk`.

## Catatan

- Perintah ADB hanya perlu dijalankan sekali per pemasangan aplikasi.
- Matikan lagi USB debugging setelah selesai bila tidak dipakai.
- Hanya terapkan tema `.mtz` dari sumber yang kamu percaya.
