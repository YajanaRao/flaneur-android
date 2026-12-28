package com.yajanarao.flaneur.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.yajanarao.flaneur.BuildConfig
import com.yajanarao.flaneur.core.releaseCode
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

const val REPOSITORY = "https://github.com/YajanaRao/flaneur-android"
private const val LATEST = "https://api.github.com/repos/YajanaRao/flaneur-android/releases/latest"

data class Release(val tag: String, val notes: String, val bytes: Long, val digest: String)

private fun <T> fetch(url: String, read: (InputStream) -> T): T {
    val connection = URL(url).openConnection() as HttpsURLConnection
    return try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "Flaneur-Android")
        check(connection.responseCode == 200)
        connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}

fun latestRelease(): String = fetch(LATEST) { it.bufferedReader().readText() }

fun parseRelease(json: String): Release? {
    val release = JSONObject(json)
    if (release.getBoolean("draft") || release.getBoolean("prerelease")) return null
    val tag = release.getString("tag_name")
    if (requireNotNull(releaseCode(tag)) <= BuildConfig.VERSION_CODE) return null
    val assets = release.getJSONArray("assets")
    val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
        .single { it.getString("name") == "Flaneur.apk" }
    val size = apk.getLong("size")
    val digest = apk.getString("digest")
    require(size in 1L..100_000_000 && Regex("sha256:[a-f0-9]{64}").matches(digest))
    return Release(tag, release.optString("body").take(4000), size, digest)
}

@Suppress("DEPRECATION")
fun downloadUpdate(context: Context, release: Release): Intent {
    val directory = File(context.cacheDir, "updates").apply { mkdirs() }
    val file = File(directory, "Flaneur.apk")
    val hash = MessageDigest.getInstance("SHA-256")
    fetch("$REPOSITORY/releases/download/${release.tag}/Flaneur.apk") { input ->
        file.outputStream().use { output ->
            val buffer = ByteArray(32768)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                check(total <= release.bytes)
                hash.update(buffer, 0, n)
                output.write(buffer, 0, n)
            }
            check(total == release.bytes)
        }
    }
    check(hash.digest().joinToString("", "sha256:") { "%02x".format(it) } == release.digest)
    val pm = context.packageManager
    val flags = PackageManager.GET_SIGNING_CERTIFICATES
    val installed = pm.getPackageInfo(context.packageName, flags)
    val candidate = checkNotNull(pm.getPackageArchiveInfo(file.path, flags))
    check(candidate.packageName == installed.packageName)
    check(candidate.longVersionCode > installed.longVersionCode)
    check(candidate.longVersionCode == requireNotNull(releaseCode(release.tag)).toLong())
    val expected = checkNotNull(installed.signingInfo).apkContentsSigners.single()
    check(checkNotNull(candidate.signingInfo).apkContentsSigners.single() == expected)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
