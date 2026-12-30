package com.nezha.ngabuburit.core.update
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.nezha.ngabuburit.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
/** Updater seperti NurQalam: cek version.json, hanya tawarkan bila versionCode lebih baru. */
object Updater {
    private const val VERSION_URL =
        "https://raw.githubusercontent.com/shuangzao/ngabuburit/main/update/version.json"
    fun check(context: Context, scope: CoroutineScope) {
        scope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching {
                    val json = JSONObject(URL(VERSION_URL).readText())
                    Triple(json.optInt("versionCode"), json.optString("versionName"), json.optString("apkUrl"))
                }.getOrNull()
            } ?: return@launch
            val (code, name, apkUrl) = info
            if (code <= BuildConfig.VERSION_CODE || apkUrl.isBlank()) return@launch
            AlertDialog.Builder(context)
                .setTitle("Versi baru $name")
                .setMessage("Ngabuburit $name sudah tersedia. Unduh dan pasang sekarang?")
                .setPositiveButton("Unduh") { _, _ -> download(context, name, apkUrl) }
                .setNegativeButton("Nanti", null)
                .show()
        }
    }
    private fun download(context: Context, name: String, apkUrl: String) {
        val request = DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle("Ngabuburit $name")
            .setDescription("Mengunduh pembaruan")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "ngabuburit-v$name.apk")
            .setMimeType("application/vnd.android.package-archive")
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    }
}
