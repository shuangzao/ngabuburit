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
import java.net.URL

/** Updater seperti NurQalam: cek version.json, hanya tawarkan bila versionCode lebih baru. */
object Updater {
    private const val VERSION_URL =
        "https://raw.githubusercontent.com/shuangzao/ngabuburit/main/update/version.json"

    fun check(
        context: Context,
        scope: CoroutineScope,
        fragmentManager: FragmentManager,
        onUpToDate: (() -> Unit)? = null
    ) {
        scope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching {
                    val json = JSONObject(URL(VERSION_URL).readText())
                    Triple(json.optInt("versionCode"), json.optString("versionName"), json.optString("apkUrl"))
                }.getOrNull()
            }
            if (info == null) { onUpToDate?.invoke(); return@launch }
            val (code, name, apkUrl) = info
            if (code <= BuildConfig.VERSION_CODE || apkUrl.isBlank()) {
                onUpToDate?.invoke()
                return@launch
            }
            if (!fragmentManager.isStateSaved) {
                UpdateSheet.newInstance(name, apkUrl).show(fragmentManager, "update")
            }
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
