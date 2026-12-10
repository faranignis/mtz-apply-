package com.faranignis.mtztester

import java.io.File
import kotlin.system.exitProcess

/** UserService: dijalankan oleh AX Manager/Shizuku dengan hak shell, sehingga bisa menulis ke penyimpanan tema. */
class FileService : IFileService.Stub() {
    override fun destroy() { exitProcess(0) }

    override fun copyTo(src: String, destDir: String): String = try {
        val s = File(src)
        require(s.isFile) { "sumber tidak ada: $src" }
        val d = File(destDir).apply { mkdirs() }
        s.copyTo(File(d, s.name), overwrite = true)
        ""
    } catch (e: Exception) { e.message ?: e.javaClass.simpleName }

    override fun list(dir: String): String = try {
        val f = File(dir)
        if (!f.isDirectory) "(tidak ada)"
        else f.listFiles()?.sortedBy { it.name }?.joinToString("\n") { (if (it.isDirectory) "d " else "- ") + it.name }
            ?.ifEmpty { "(kosong)" } ?: "(tidak bisa dibaca)"
    } catch (e: Exception) { "error: ${e.message}" }
}
