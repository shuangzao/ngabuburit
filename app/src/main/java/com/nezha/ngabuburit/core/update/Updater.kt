package com.nezha.ngabuburit.core.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.fragment.app.FragmentManager
import com.nezha.ngabuburit.BuildConfig
import com.nezha.ngabuburit.ui.common.UpdateSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updater seperti NurQalam: cek version.json, popup sheet hanya bila
 * versionCode lebih baru. Cache CDN dibypass dengan timestamp + no-cache
 * agar popup muncul segera setelah rilis, bukan menunggu cache 5 menit.
 */
object Updater {
    private const val VERSION_URL =
        "https://raw.githubusercontent.com/shuangzao/ngabuburit/main/update/version.json"
    private var lastShownCode = -1
    private var lastCheckAt = 0L

    fun check(
        context: Context,
        scope: CoroutineScope,
        fragmentManager: FragmentManager,
        force: Boolean = false,
        onUpToDate: (() -> Unit)? = null
    ) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCheckAt < 45_000) return
        lastCheckAt = now
        scope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL("$VERSION_URL?t=$now").openConnection() as HttpURLConnection
                    conn.useCaches = false
                    conn.setRequestProperty("Cache-Control", "no-cache")
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 10_000
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(text)
                    Triple(json.optInt("versionCode"), json.optString("versionName"), json.optString("apkUrl"))
                }.getOrNull()
            }
            if (info == null) { if (force) onUpToDate?.invoke(); return@launch }
            val (code, name, apkUrl) = info
            if (code <= BuildConfig.VERSION_CODE || apkUrl.isBlank()) {
                onUpToDate?.invoke()
                return@launch
            }
            if (!force && code == lastShownCode) return@launch
            if (fragmentManager.isStateSaved) return@launch
            if (fragmentManager.findFragmentByTag("update") != null) return@launch
            lastShownCode = code
            UpdateSheet.newInstance(name, apkUrl).show(fragmentManager, "update")
        }
    }

    fun download(context: Context, name: String, apkUrl: String) {
        val request = DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle("Ngabuburit $name")
            .setDescription("Mengunduh pembaruan")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "ngabuburit-v$name.apk")
            .setMimeType("application/vnd.android.package-archive")
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    }
}
