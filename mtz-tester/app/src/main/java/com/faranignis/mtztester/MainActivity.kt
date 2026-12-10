package com.faranignis.mtztester

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.graphics.Typeface
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : Activity() {

    private val pickCode = 101
    private val themeManagerPkg = "com.android.thememanager"

    private val device by lazy { DeviceInfo.read() }
    private val priv by lazy { Privileged(this) { runOnUiThread { refreshStatus() } } }
    private val themeDirs = listOf(
        "/sdcard/MIUI/theme",
        "/sdcard/Android/data/com.android.thememanager/files/MIUI/theme",
    )
    private var picked: File? = null
    private var reportText = ""

    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var applyBtn: Button
    private lateinit var copyBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        root.addView(TextView(this).apply { text = "MTZ Tester"; textSize = 26f })
        status = TextView(this).apply { textSize = 14f; setPadding(0, 24, 0, 24) }
        root.addView(status)
        root.addView(button("Pilih & uji file .mtz") { pickMtz() })
        applyBtn = button("Salin ke folder tema") { applyTheme() }.apply { isEnabled = false }
        root.addView(applyBtn)
        copyBtn = button("Salin laporan") { copy("laporan", reportText, "Laporan disalin") }.apply { isEnabled = false }
        root.addView(copyBtn)
        root.addView(button("Buka Theme Manager") { openThemeManager() })
        root.addView(button("Hubungkan AX Manager / Shizuku") { toast(priv.connect()) })
        root.addView(button("Lihat folder tema (via AX)") { showThemeDirs() })
        root.addView(button("Salin perintah ADB (izin file)") {
            copy("adb", "adb shell appops set $packageName MANAGE_EXTERNAL_STORAGE allow", "Disalin. Jalankan di PC.")
        })
        root.addView(button("Buka Opsi Pengembang") {
            try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
            catch (e: ActivityNotFoundException) { toast("Opsi Pengembang tidak ditemukan") }
        })
        output = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = 12f; setPadding(0, 32, 0, 0)
            setTextIsSelectable(true)
        }
        root.addView(output)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onStart() { super.onStart(); priv.start() }
    override fun onDestroy() { priv.stop(); super.onDestroy() }
    override fun onResume() { super.onResume(); refreshStatus() }

    private fun refreshStatus() {
        val tm = try { packageManager.getPackageInfo(themeManagerPkg, 0); true } catch (e: Exception) { false }
        val adb = Settings.Global.getInt(contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        status.text = buildString {
            appendLine("Sistem: ${device.label}")
            appendLine("Android ${device.androidRelease} (SDK ${device.sdk}), ${device.model}")
            appendLine("USB debugging: " + if (adb) "AKTIF" else "MATI")
            appendLine("Akses semua file: " + if (storageGranted()) "DIBERIKAN" else "BELUM")
            appendLine("AX Manager/Shizuku: " + when {
                priv.ready -> "TERSAMBUNG"
                priv.granted -> "diizinkan, menyambung"
                priv.serverAvailable -> "berjalan, izin belum diberikan"
                else -> "tidak berjalan"
            })
            append("Theme Manager: " + if (tm) "ada" else "tidak ditemukan")
        }
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { onClick() } }

    private fun storageGranted() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true

    private fun pickMtz() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
        }, pickCode)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickCode || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val name = queryName(uri) ?: "theme.mtz"
        if (!name.endsWith(".mtz", ignoreCase = true)) { toast("File harus berekstensi .mtz"); return }
        // Hanya nama dasar, agar nama dari provider tidak keluar dari folder tujuan.
        val safe = File(name).name
        val dir = File(getExternalFilesDir(null), "mtz").apply { mkdirs() }
        val out = File(dir, safe)
        try {
            contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { i.copyTo(it) } }
        } catch (e: Exception) { toast("Gagal menyalin: ${e.message}"); return }
        picked = out
        val report = MtzAnalyzer.analyze(out, device)
        reportText = "File: $safe\n" + MtzAnalyzer.format(report, device)
        output.text = reportText
        copyBtn.isEnabled = true
        applyBtn.isEnabled = report.worst != Level.FAIL
    }

    private fun queryName(uri: Uri): String? =
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
        }

    private fun applyTheme() {
        val src = picked ?: return
        if (priv.granted) {
            // Salin langsung ke folder tema (bukan memberi Theme Manager URI dari penyimpanan app ini).
            val sb = StringBuilder(reportText).append("\n\n== Salin via AX ==\n")
            themeDirs.forEach { d ->
                val r = priv.copy(src.absolutePath, d)
                val check = if (!priv.ready) "" else
                    if (priv.list(d).lines().contains("- ${src.name}")) " (terverifikasi ada)" else " (TIDAK ditemukan setelah salin)"
                sb.appendLine("$d: $r$check")
            }
            sb.append("\nLalu tekan 'Buka Theme Manager' dan cari di tema lokal/impor.")
            output.text = sb.toString()
            return
        }
        var target = src
        if (storageGranted()) {
            try {
                val dir = File(Environment.getExternalStorageDirectory(), "MIUI/theme").apply { mkdirs() }
                target = File(dir, src.name).also { src.copyTo(it, overwrite = true) }
            } catch (e: Exception) { target = src }
        }
        viewInThemeManager(target)
    }

    private fun openThemeManager() {
        val i = packageManager.getLaunchIntentForPackage(themeManagerPkg)
        if (i == null) toast("Theme Manager tidak ditemukan") else startActivity(i)
    }

    private fun viewInThemeManager(target: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
        fun view(pkg: String?) = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            if (pkg != null) setPackage(pkg)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivity(view(themeManagerPkg)) }
        catch (e: ActivityNotFoundException) {
            try { startActivity(Intent.createChooser(view(null), "Buka dengan")) }
            catch (e2: Exception) { toast("Tidak ada aplikasi yang bisa membuka .mtz") }
        }
    }

    private fun showThemeDirs() {
        if (!priv.ready) { toast("Hubungkan AX Manager dulu (tunggu status TERSAMBUNG)"); return }
        output.text = buildString {
            themeDirs.forEach { appendLine("== $it ==\n${priv.list(it)}\n") }
            appendLine("== /sdcard/Android/data/com.android.thememanager ==")
            append(priv.list("/sdcard/Android/data/com.android.thememanager"))
        }
    }

    private fun copy(label: String, text: String, msg: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText(label, text))
        toast(msg)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
