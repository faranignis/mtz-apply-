package com.faranignis.mtztester

import android.util.Xml
import java.io.File
import java.util.zip.ZipFile

enum class Level { OK, WARN, FAIL }
data class Finding(val level: Level, val text: String)

data class MtzReport(
    val meta: Map<String, String>,
    val components: List<String>,
    val entryCount: Int,
    val findings: List<Finding>,
) {
    val worst: Level
        get() = when {
            findings.any { it.level == Level.FAIL } -> Level.FAIL
            findings.any { it.level == Level.WARN } -> Level.WARN
            else -> Level.OK
        }
}

/**
 * Pemeriksaan struktur .mtz (zip berisi description.xml + komponen tema).
 * Ini heuristik statis: lolos bukan jaminan tema tampil benar di Theme Manager.
 */
object MtzAnalyzer {
    private const val HYPEROS1_UI = 816
    private const val MAX_ENTRIES = 20000
    private const val MAX_UNCOMPRESSED = 1_500L * 1024 * 1024

    // Komponen umum pada tema MIUI/HyperOS (nama entri di zip, tanpa ekstensi).
    private val knownComponents = mapOf(
        "wallpaper" to "Wallpaper",
        "lockscreen" to "Layar kunci",
        "icons" to "Ikon",
        "fonts" to "Font",
        "launcher" to "Launcher",
        "com.miui.home" to "Launcher (MIUI Home)",
        "com.android.systemui" to "SystemUI",
        "statusbar" to "Status bar",
        "bootanimation" to "Boot animation",
        "ringtones" to "Nada dering",
        "audio" to "Audio",
        "com.android.settings" to "Pengaturan",
        "com.android.contacts" to "Kontak",
        "com.android.mms" to "Pesan",
        "com.miui.gallery" to "Galeri",
        "com.android.thememanager" to "Theme Manager",
    )

    fun analyze(file: File, device: DeviceInfo): MtzReport {
        val f = mutableListOf<Finding>()
        val meta = linkedMapOf<String, String>()
        val comps = linkedSetOf<String>()

        val zip = try { ZipFile(file) } catch (e: Exception) {
            return MtzReport(meta, emptyList(), 0,
                listOf(Finding(Level.FAIL, "Bukan arsip zip yang valid (${e.javaClass.simpleName}). Berkas .mtz rusak atau terenkripsi.")))
        }
        zip.use { z ->
            val entries = z.entries().toList()
            if (entries.size > MAX_ENTRIES)
                f += Finding(Level.FAIL, "Jumlah entri tidak wajar (${entries.size}).")
            var total = 0L
            for (e in entries) {
                if (e.size > 0) total += e.size
                val n = e.name
                if (n.contains("..") || n.startsWith("/") || n.contains('\\'))
                    f += Finding(Level.FAIL, "Nama entri mencurigakan (path traversal): $n")
                val top = n.substringBefore('/')
                if (top.isNotEmpty() && top != "description.xml") {
                    val key = top.substringBefore('.', top).let { s -> if (top.startsWith("com.")) top else s }
                    comps += key
                }
            }
            if (total > MAX_UNCOMPRESSED)
                f += Finding(Level.WARN, "Ukuran setelah diekstrak sangat besar (${total / 1024 / 1024} MB).")

            val desc = z.getEntry("description.xml")
            if (desc == null) {
                f += Finding(Level.FAIL, "description.xml tidak ada. Theme Manager menolak .mtz tanpa berkas ini.")
            } else {
                try {
                    meta.putAll(parseDescription(z.getInputStream(desc).bufferedReader().readText()))
                } catch (e: Exception) {
                    f += Finding(Level.FAIL, "description.xml tidak bisa di-parse: ${e.message}")
                }
            }
            if (entries.none { !it.isDirectory && it.name != "description.xml" })
                f += Finding(Level.FAIL, "Tidak ada komponen tema selain description.xml.")

            checkMeta(meta, device, f)
            if (comps.isEmpty() && f.none { it.level == Level.FAIL })
                f += Finding(Level.WARN, "Tidak ada folder/komponen yang dikenali.")
            return MtzReport(meta, comps.map { knownComponents[it] ?: it }, entries.size,
                f.ifEmpty { listOf(Finding(Level.OK, "Struktur valid.")) })
        }
    }

    private fun checkMeta(meta: Map<String, String>, device: DeviceInfo, f: MutableList<Finding>) {
        if (meta["title"].isNullOrBlank()) f += Finding(Level.WARN, "Judul tema (<title>) kosong.")
        val ui = (meta["uiVersion"] ?: meta["uiversion"])?.trim()?.toIntOrNull()
        when {
            ui == null -> f += Finding(Level.WARN, "uiVersion tidak tertulis; kompatibilitas tidak bisa dinilai.")
            ui > HYPEROS1_UI -> f += Finding(Level.WARN, "uiVersion $ui lebih baru dari HyperOS 1 ($HYPEROS1_UI); bisa ditolak.")
            ui < 12 -> f += Finding(Level.WARN, "uiVersion $ui sangat lama (era MIUI 11 ke bawah); sebagian komponen bisa tidak terpasang di HyperOS 1.")
            else -> f += Finding(Level.OK, "uiVersion $ui dalam rentang yang masih dibaca HyperOS 1.")
        }
        if (device.isHyperOs1) f += Finding(Level.OK, "Perangkat ini HyperOS 1; pengujian apply relevan.")
        else f += Finding(Level.WARN, "Perangkat ini bukan HyperOS 1 (${device.label}); hasil apply tidak mewakili HyperOS 1.")
    }

    private fun parseDescription(xml: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val p = Xml.newPullParser()
        p.setInput(xml.reader())
        var tag: String? = null
        var ev = p.eventType
        while (ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            when (ev) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> tag = p.name
                org.xmlpull.v1.XmlPullParser.TEXT -> {
                    val t = p.text.trim()
                    if (t.isNotEmpty() && tag != null && tag != "theme") out.putIfAbsent(tag, t)
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> tag = null
            }
            ev = p.next()
        }
        return out
    }

    fun format(r: MtzReport, device: DeviceInfo): String = buildString {
        appendLine("Perangkat: ${device.model}, Android ${device.androidRelease} (SDK ${device.sdk})")
        appendLine("Sistem   : ${device.label}")
        appendLine()
        appendLine("== Metadata ==")
        if (r.meta.isEmpty()) appendLine("(tidak ada)")
        r.meta.forEach { (k, v) -> appendLine("$k: $v") }
        appendLine()
        appendLine("== Komponen (${r.entryCount} entri) ==")
        appendLine(if (r.components.isEmpty()) "(tidak ada)" else r.components.joinToString(", "))
        appendLine()
        appendLine("== Hasil ==")
        r.findings.forEach { appendLine("[${it.level}] ${it.text}") }
        appendLine()
        append("Verdict: " + when (r.worst) {
            Level.OK -> "LOLOS uji statis"
            Level.WARN -> "LOLOS dengan peringatan"
            Level.FAIL -> "GAGAL"
        })
    }
}
