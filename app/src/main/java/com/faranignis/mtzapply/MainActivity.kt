package com.faranignis.mtzapply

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
import android.view.Gravity
import android.view.View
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

    private var pickedName: String? = null
    private var pickedFile: File? = null

    private lateinit var status: TextView
    private lateinit var pickedLabel: TextView
    private lateinit var applyBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        val title = TextView(this).apply {
            text = "MTZ Apply"
            textSize = 26f
            gravity = Gravity.START
        }
        status = TextView(this).apply { textSize = 14f; setPadding(0, 24, 0, 24) }
        pickedLabel = TextView(this).apply { text = "Belum ada file .mtz dipilih"; setPadding(0, 16, 0, 16) }

        val pickBtn = Button(this).apply {
            text = "Pilih file .mtz"
            setOnClickListener { pickMtz() }
        }
        applyBtn = Button(this).apply {
            text = "Apply tema"
            isEnabled = false
            setOnClickListener { applyTheme() }
        }
        val copyAdb = Button(this).apply {
            text = "Salin perintah ADB (aktivasi sekali)"
            setOnClickListener { copyAdbCommand() }
        }
        val openDev = Button(this).apply {
            text = "Buka Opsi Pengembang"
            setOnClickListener {
                try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                catch (e: ActivityNotFoundException) { toast("Opsi Pengembang tidak ditemukan") }
            }
        }

        root.addView(title)
        root.addView(status)
        root.addView(openDev)
        root.addView(copyAdb)
        root.addView(pickedLabel)
        root.addView(pickBtn)
        root.addView(applyBtn)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun usbDebuggingOn(): Boolean =
        Settings.Global.getInt(contentResolver, Settings.Global.ADB_ENABLED, 0) == 1

    private fun storageGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true

    private fun refreshStatus() {
        val tm = try { packageManager.getPackageInfo(themeManagerPkg, 0); true } catch (e: Exception) { false }
        status.text = buildString {
            appendLine("USB debugging: " + if (usbDebuggingOn()) "AKTIF" else "MATI")
            appendLine("Akses semua file: " + if (storageGranted()) "DIBERIKAN" else "BELUM")
            append("Theme Manager Xiaomi: " + if (tm) "ada" else "tidak ditemukan")
        }
    }

    private fun copyAdbCommand() {
        val cmd = "adb shell appops set $packageName MANAGE_EXTERNAL_STORAGE allow"
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("adb", cmd))
        toast("Disalin. Tempel di terminal PC (HP terhubung via USB debugging).")
    }

    private fun pickMtz() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, pickCode)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickCode || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val name = queryName(uri) ?: "theme.mtz"
        if (!name.endsWith(".mtz", ignoreCase = true)) {
            toast("File harus berekstensi .mtz")
            return
        }
        val dir = File(getExternalFilesDir(null), "mtz").apply { mkdirs() }
        val out = File(dir, name)
        try {
            contentResolver.openInputStream(uri)!!.use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
        } catch (e: Exception) {
            toast("Gagal menyalin: ${e.message}")
            return
        }
        pickedFile = out
        pickedName = name
        pickedLabel.text = "Dipilih: $name"
        applyBtn.isEnabled = true
    }

    private fun queryName(uri: Uri): String? =
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
        }

    private fun applyTheme() {
        val src = pickedFile ?: return
        var target = src

        // Salin ke /sdcard/MIUI/theme/ bila akses file diberikan (via perintah ADB di atas).
        if (storageGranted()) {
            try {
                val themeDir = File(Environment.getExternalStorageDirectory(), "MIUI/theme").apply { mkdirs() }
                target = File(themeDir, src.name)
                src.copyTo(target, overwrite = true)
            } catch (e: Exception) {
                target = src
            }
        }

        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            setPackage(themeManagerPkg)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(view)
        } catch (e: ActivityNotFoundException) {
            // Cadangan: biarkan sistem memilih aplikasi pembuka .mtz.
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try { startActivity(Intent.createChooser(fallback, "Buka dengan")) }
            catch (e2: Exception) { toast("Tidak ada aplikasi yang bisa membuka .mtz") }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
