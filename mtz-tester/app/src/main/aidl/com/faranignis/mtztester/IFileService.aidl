package com.faranignis.mtztester;

// Berjalan sebagai proses shell (uid 2000) lewat AX Manager / Shizuku.
interface IFileService {
    void destroy() = 16777114; // transaksi yang dipakai Shizuku untuk menutup service
    String copyTo(String src, String destDir) = 1; // string kosong = sukses, selain itu pesan error
    String list(String dir) = 2;
}
