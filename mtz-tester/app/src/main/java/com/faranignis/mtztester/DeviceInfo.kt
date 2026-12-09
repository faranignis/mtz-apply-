package com.faranignis.mtztester

import android.os.Build

/** Info perangkat + deteksi HyperOS. Properti dibaca lewat `getprop` (tanpa API privat). */
data class DeviceInfo(
    val androidRelease: String,
    val sdk: Int,
    val osName: String,      // ro.mi.os.version.name, mis. "OS1.0"
    val miuiUiCode: String,  // ro.miui.ui.version.code, HyperOS 1 = 816
    val miuiUiName: String,  // ro.miui.ui.version.name, mis. "V816"
    val incremental: String,
    val model: String,
) {
    val isHyperOs: Boolean get() = osName.startsWith("OS") || miuiUiCode == "816"
    val isHyperOs1: Boolean get() = osName.startsWith("OS1.") || miuiUiCode == "816"
    val isMiui: Boolean get() = miuiUiCode.isNotEmpty() && !isHyperOs

    val label: String
        get() = when {
            isHyperOs1 -> "HyperOS 1 (${osName.ifEmpty { "ui $miuiUiCode" }})"
            isHyperOs -> "HyperOS ($osName) - bukan seri 1"
            isMiui -> "MIUI (ui $miuiUiCode)"
            else -> "Bukan Xiaomi/HyperOS"
        }

    companion object {
        private fun prop(key: String): String = try {
            val p = Runtime.getRuntime().exec(arrayOf("getprop", key))
            p.inputStream.bufferedReader().use { it.readText().trim() }
        } catch (e: Exception) { "" }

        fun read() = DeviceInfo(
            androidRelease = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            osName = prop("ro.mi.os.version.name"),
            miuiUiCode = prop("ro.miui.ui.version.code"),
            miuiUiName = prop("ro.miui.ui.version.name"),
            incremental = Build.VERSION.INCREMENTAL,
            model = Build.MODEL,
        )
    }
}
