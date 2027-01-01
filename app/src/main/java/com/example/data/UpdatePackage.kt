package com.example.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val REPOSITORY = "parvezkhan206mr-cell/Hisab_khata"
private const val LATEST = "https://api.github.com/repos/$REPOSITORY/releases/latest"
internal const val MAX_APK_SIZE = 150L * 1024 * 1024
private val versionPattern = Regex("""\d+\.\d+\.\d+""")

internal fun newerVersion(candidate: String, installed: String): Boolean {
    if (!versionPattern.matches(candidate) || !versionPattern.matches(installed)) return false
    val next = candidate.split('.').map { it.toIntOrNull() ?: return false }
    val current = installed.split('.').map { it.toIntOrNull() ?: return false }
    val position = next.indices.firstOrNull { next[it] != current[it] } ?: return false
    return next[position] > current[position]
}

internal data class UpdatePackage(val version: String, val url: String)

private fun apkName(debug: Boolean) = if (debug) "app-debug.apk" else "app-release.apk"

internal fun selectUpdate(release: JSONObject, installed: String, debug: Boolean): UpdatePackage? {
    val tag = release.getString("tag_name")
    val version = tag.removePrefix("v").removeSuffix("-build")
    require(versionPattern.matches(version)) { "Invalid release version" }
    if (!newerVersion(version, installed) || release.optBoolean("draft") || release.optBoolean("prerelease")) return null
    val file = apkName(debug)
    val url = "https://github.com/$REPOSITORY/releases/download/$tag/$file"
    val assets = release.getJSONArray("assets")
    for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        if (asset.getString("name") == file && asset.getString("browser_download_url") == url &&
            asset.getLong("size") in 1L..MAX_APK_SIZE) return UpdatePackage(version, url)
    }
    error("No compatible APK in release")
}

internal fun latestUpdate(
    installed: String = BuildConfig.VERSION_NAME,
    debug: Boolean = BuildConfig.DEBUG,
    open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
): UpdatePackage? {
    fun connect(url: String) = open(URL(url)).apply {
        connectTimeout = 6000
        readTimeout = 8000
        instanceFollowRedirects = false
        useCaches = false
        setRequestProperty("Cache-Control", "no-cache")
        setRequestProperty("User-Agent", "Khata2X-Android")
    }

    val release = try {
        val api = connect(LATEST)
        try {
            api.setRequestProperty("Accept", "application/vnd.github+json")
            if (api.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Release API HTTP " + api.responseCode)
            api.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally {
            api.disconnect()
        }
    } catch (error: IOException) {
        // The public API can rate-limit a shared mobile IP. Read only GitHub's
        // redirect for this channel, without downloading an APK during a check.
        val file = apkName(debug)
        val web = connect("https://github.com/$REPOSITORY/releases/latest/download/$file")
        try {
            web.requestMethod = "HEAD"
            if (web.responseCode !in setOf(301, 302, 303, 307, 308)) throw IOException("Release lookup failed", error)
            val url = web.getHeaderField("Location") ?: throw IOException("Missing release URL", error)
            val prefix = "https://github.com/$REPOSITORY/releases/download/v"
            val version = url.removePrefix(prefix).removeSuffix("-build/$file")
            require(versionPattern.matches(version) && url == "$prefix$version-build/$file") { "Invalid release URL" }
            return if (newerVersion(version, installed)) UpdatePackage(version, url) else null
        } finally {
            web.disconnect()
        }
    }
    return selectUpdate(release, installed, debug)
}

@Suppress("DEPRECATION")
private fun PackageInfo.signers() = (if (Build.VERSION.SDK_INT >= 28) {
    signingInfo?.apkContentsSigners
} else {
    signatures
}).orEmpty().toSet()

// Parse and submit the same private copy. Android also verifies the APK during install.
@Suppress("DEPRECATION")
internal fun verifyUpdate(context: Context, file: File, expectedVersion: String) {
    require(file.length() in 1L..MAX_APK_SIZE)
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val manager = context.packageManager
    val installed = manager.getPackageInfo(context.packageName, flags)
    val apk = requireNotNull(manager.getPackageArchiveInfo(file.absolutePath, flags))
    require(apk.packageName == context.packageName && apk.versionName == expectedVersion)
    require(newerVersion(expectedVersion, installed.versionName.orEmpty()))
    require(PackageInfoCompat.getLongVersionCode(apk) > PackageInfoCompat.getLongVersionCode(installed))
    val trusted = installed.signers()
    require(trusted.isNotEmpty() && apk.signers() == trusted)
}

internal fun commitUpdate(context: Context, apk: File, rememberSession: (Int) -> Unit) {
    val installer = context.packageManager.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(context.packageName)
        setSize(apk.length())
        if (Build.VERSION.SDK_INT >= 31) {
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
    }
    val id = installer.createSession(params)
    try {
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0L, apk.length()).use { output ->
                apk.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            // PackageInstaller must be able to fill in the result on this private callback.
            val callback = Intent(context, UpdateResultReceiver::class.java)
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(context, id, callback, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
            rememberSession(id)
            session.commit(result.intentSender)
        }
    } catch (error: Exception) {
        runCatching { installer.abandonSession(id) }
        throw error
    }
}
