package com.faranignis.mtztester

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.IBinder
import rikka.shizuku.Shizuku

/**
 * Akses file berhak-shell lewat API Shizuku. AX Manager kompatibel dengan API ini,
 * jadi aplikasi ini tidak perlu tahu AX Manager atau Shizuku yang sedang jalan.
 */
class Privileged(private val ctx: Context, private val onChange: () -> Unit) {
    private val reqCode = 7001
    private var service: IFileService? = null

    private val binderReceived = Shizuku.OnBinderReceivedListener { onChange() }
    private val binderDead = Shizuku.OnBinderDeadListener { service = null; onChange() }
    private val permResult = Shizuku.OnRequestPermissionResultListener { _, _ -> bind(); onChange() }

    private val conn = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
            service = if (binder != null && binder.pingBinder()) IFileService.Stub.asInterface(binder) else null
            onChange()
        }
        override fun onServiceDisconnected(name: ComponentName) { service = null; onChange() }
    }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permResult)
    }

    fun stop() {
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        Shizuku.removeRequestPermissionResultListener(permResult)
        try { Shizuku.unbindUserService(args(), conn, false) } catch (_: Throwable) {}
    }

    private fun args() = Shizuku.UserServiceArgs(ComponentName(ctx.packageName, FileService::class.java.name))
        .daemon(false).processNameSuffix("file").debuggable(false).version(1)

    val serverAvailable get() = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
    val granted get() = serverAvailable && !Shizuku.isPreV11() &&
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    val ready get() = service != null

    /** Minta izin (dialog AX Manager muncul) lalu sambungkan service. */
    fun connect(): String = when {
        !serverAvailable -> "AX Manager/Shizuku belum berjalan. Buka AX Manager dan start dulu."
        Shizuku.isPreV11() -> "Versi server terlalu lama."
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> { bind(); "Menyambung..." }
        Shizuku.shouldShowRequestPermissionRationale() ->
            "Izin ditolak. Izinkan MTZ Tester di menu Privilege AX Manager."
        else -> { Shizuku.requestPermission(reqCode); "Menunggu izin di AX Manager..." }
    }

    private fun bind() {
        if (granted && service == null) try { Shizuku.bindUserService(args(), conn) } catch (_: Throwable) {}
    }

    /** Salin ke folder tujuan sebagai shell. Cadangan: `cp` lewat proses Shizuku bila UserService tidak didukung. */
    fun copy(src: String, destDir: String): String {
        service?.let { return it.copyTo(src, destDir).ifEmpty { "OK" } }
        return try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
            m.isAccessible = true
            val p = m.invoke(null,
                arrayOf("sh", "-c", "mkdir -p \"\$1\" && cp -f \"\$2\" \"\$1/\"", "sh", destDir, src), null, null) as Process
            val err = p.errorStream.bufferedReader().readText().trim()
            if (p.waitFor() == 0) "OK" else "cp gagal: $err"
        } catch (e: Throwable) { "Gagal: ${e.message}" }
    }

    fun list(dir: String): String = service?.list(dir) ?: "(service belum tersambung)"
}
