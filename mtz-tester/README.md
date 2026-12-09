# MTZ Tester

Aplikasi Android untuk menguji berkas tema Xiaomi `.mtz` pada **HyperOS 1** (dan MIUI):

1. **Uji statis**: memeriksa arsip zip, `description.xml` (judul, author, `uiVersion`), komponen tema, serta nama entri yang berbahaya.
2. **Deteksi perangkat**: membaca `ro.mi.os.version.name` / `ro.miui.ui.version.code` (HyperOS 1 = `816`) dan memberi tahu bila perangkat bukan HyperOS 1.
3. **Coba apply**: menyalin `.mtz` ke `/sdcard/MIUI/theme/` lalu membuka Theme Manager.
4. **Salin laporan** untuk dibagikan.

> Uji statis adalah heuristik. Lolos tidak menjamin tema tampil benar; HyperOS 1 bisa mengabaikan komponen tertentu. Belum diuji di perangkat nyata.

## Izin file (sekali)

Android 14 (dasar HyperOS 1) butuh "Akses semua file":

```
adb shell appops set com.faranignis.mtztester MANAGE_EXTERNAL_STORAGE allow
```

## Build

Push ke `main` memicu workflow `Build MTZ Tester APK`; ambil artifact `mtz-tester-debug`. Lokal: `cd mtz-tester && gradle assembleDebug` (Gradle 8.9, JDK 17).
