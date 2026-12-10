# MTZ Tester

Aplikasi Android untuk menguji berkas tema Xiaomi `.mtz` pada **HyperOS 1** (dan MIUI):

1. **Uji statis**: memeriksa arsip zip, `description.xml` (judul, author, `uiVersion`), komponen tema, serta nama entri yang berbahaya.
2. **Deteksi perangkat**: membaca `ro.mi.os.version.name` / `ro.miui.ui.version.code` (HyperOS 1 = `816`) dan memberi tahu bila perangkat bukan HyperOS 1.
3. **Coba apply**: menyalin `.mtz` ke `/sdcard/MIUI/theme/` lalu membuka Theme Manager.
4. **Salin laporan** untuk dibagikan.

> Uji statis adalah heuristik. Lolos tidak menjamin tema tampil benar; HyperOS 1 bisa mengabaikan komponen tertentu. Belum diuji di perangkat nyata.

## Akses penyimpanan lewat AX Manager (tanpa "Akses semua file")

MTZ Tester memakai API Shizuku, yang juga dipahami [AX Manager](https://github.com/fahrez182/AxManager) (menurut README-nya, aplikasi berbasis Shizuku-API bisa tersambung tanpa Shizuku berjalan).

1. Jalankan AX Manager (start via ADB nirkabel atau root).
2. Di MTZ Tester ketuk **Hubungkan AX Manager / Shizuku**, lalu izinkan di dialog AX Manager. Bila tidak muncul dialog, izinkan di menu *Privilege* (mode AX-Stealth mematikan dialog).
3. Status berubah menjadi TERSAMBUNG. **Coba apply** kini menyalin `.mtz` ke `/sdcard/MIUI/theme` sebagai shell. **Lihat folder tema** menampilkan isi folder tema, termasuk `Android/data/com.android.thememanager`.

Bila server menolak UserService, aplikasi mencoba `cp` lewat proses Shizuku (memakai refleksi pada API internal). Belum diuji di perangkat nyata.

## Izin file (alternatif, sekali)

Android 14 (dasar HyperOS 1) butuh "Akses semua file":

```
adb shell appops set com.faranignis.mtztester MANAGE_EXTERNAL_STORAGE allow
```

## Build

Push ke `main` memicu workflow `Build MTZ Tester APK`; ambil artifact `mtz-tester-debug`. Lokal: `cd mtz-tester && gradle assembleDebug` (Gradle 8.9, JDK 17).
