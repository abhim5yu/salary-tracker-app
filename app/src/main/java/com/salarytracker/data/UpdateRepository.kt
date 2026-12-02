package com.salarytracker.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest

/** What the newest GitHub Release says. Version info comes from "versionName:" / "versionCode:" lines in its notes. */
data class ReleaseInfo(
    val tag: String,
    val title: String,
    val versionName: String?,
    val versionCode: Long?,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String?,
    val apkSize: Long,
    val apkSha256: String?
)

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    object UpToDate : UpdateState()
    data class Available(val release: ReleaseInfo) : UpdateState()
    data class Downloading(val release: ReleaseInfo, val percent: Int) : UpdateState()
    data class ReadyToInstall(val release: ReleaseInfo) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

object AppLinks {
    const val OWNER = "abhim5yu"
    const val REPO = "salary-tracker-app"
    const val REPO_URL = "https://github.com/abhim5yu/salary-tracker-app"
    const val RELEASES_URL = "https://github.com/abhim5yu/salary-tracker-app/releases"
    const val INSTAGRAM_URL = "https://www.instagram.com/abhim5yu/"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/abhim5yu/salary-tracker-app/releases/latest"
}

/**
 * In-app update checker. Reads the latest GitHub Release, compares its versionCode with the installed
 * one, downloads the debug APK (the one signed with the fixed key, so it can update the installed app),
 * verifies it, and hands it to Android's installer. Nothing is installed silently: the user taps
 * Install and Android asks for confirmation.
 */
class UpdateRepository private constructor(context: Context) {

    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state

    private val _latest = MutableStateFlow<ReleaseInfo?>(null)
    val latest: StateFlow<ReleaseInfo?> = _latest

    @Volatile private var autoChecked = false

    val installedVersionName: String
        get() = try {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "?"
        } catch (e: Exception) {
            "?"
        }

    val installedVersionCode: Long
        get() = try {
            codeOf(app.packageManager.getPackageInfo(app.packageName, 0))
        } catch (e: Exception) {
            0L
        }

    /** auto = quiet check on app start (once per launch, errors ignored). */
    fun check(auto: Boolean) {
        val s = _state.value
        if (s is UpdateState.Checking || s is UpdateState.Downloading) return
        if (auto) {
            if (autoChecked) return
            autoChecked = true
        }
        _state.value = UpdateState.Checking
        scope.launch {
            try {
                val info = fetchLatest()
                _latest.value = info
                val code = info.versionCode
                _state.value = if (code == null) {
                    if (auto) UpdateState.Idle
                    else UpdateState.Error("The latest release (" + info.title + ") has no version info, so it cannot be compared.")
                } else if (code > installedVersionCode) {
                    UpdateState.Available(info)
                } else {
                    UpdateState.UpToDate
                }
            } catch (e: Exception) {
                _state.value = if (auto) UpdateState.Idle else UpdateState.Error(friendly(e))
            }
        }
    }

    fun download(release: ReleaseInfo) {
        if (_state.value is UpdateState.Downloading) return
        val url = release.apkUrl
        if (url == null) {
            _state.value = UpdateState.Error("This release has no APK file.")
            return
        }
        _state.value = UpdateState.Downloading(release, 0)
        scope.launch {
            try {
                val dir = File(app.cacheDir, "updates")
                dir.mkdirs()
                dir.listFiles()?.forEach { it.delete() }
                val file = File(dir, "update.apk")

                val conn = open(url)
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) throw IllegalStateException("Download failed (HTTP " + code + ")")
                    val total = if (conn.contentLengthLong > 0) conn.contentLengthLong else release.apkSize
                    var done = 0L
                    var lastPercent = -1
                    conn.inputStream.use { input ->
                        file.outputStream().use { out ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                done += n
                                val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    _state.value = UpdateState.Downloading(release, percent)
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }

                verify(file, release)
                _state.value = UpdateState.ReadyToInstall(release)
            } catch (e: Exception) {
                File(app.cacheDir, "updates").listFiles()?.forEach { it.delete() }
                _state.value = UpdateState.Error(friendly(e))
            }
        }
    }

    /** Opens Android's installer for the verified APK. Returns a hint to show, or null. */
    fun install(): String? {
        val file = File(app.cacheDir, "updates/update.apk")
        if (!file.exists()) {
            _state.value = UpdateState.Error("The downloaded file is gone. Download the update again.")
            return null
        }
        if (!app.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(intent)
            return "Allow installs from this app in the screen that just opened, come back and tap Install again."
        }
        val uri = FileProvider.getUriForFile(app, app.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
        return null
    }

    // ---- internals ----

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "SalaryTracker-Android")
        return conn
    }

    private fun fetchLatest(): ReleaseInfo {
        val conn = open(AppLinks.LATEST_RELEASE_API)
        try {
            val code = conn.responseCode
            if (code == 404) throw IllegalStateException("No release has been published yet.")
            if (code == 403 || code == 429) throw IllegalStateException("GitHub is limiting requests right now. Try again later.")
            if (code !in 200..299) throw IllegalStateException("GitHub answered with HTTP " + code + ".")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return parseRelease(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseRelease(json: String): ReleaseInfo {
        val o = JSONObject(json)
        val body = o.optString("body", "")
        val code = Regex("(?im)^\\s*versionCode:\\s*(\\d+)").find(body)?.groupValues?.get(1)?.toLongOrNull()
        val name = Regex("(?im)^\\s*versionName:\\s*(\\S+)").find(body)?.groupValues?.get(1)
        val notes = body.lines()
            .filterNot {
                val t = it.trim()
                t.startsWith("versionCode:", ignoreCase = true) || t.startsWith("versionName:", ignoreCase = true)
            }
            .joinToString("\n")
            .trim()

        // The debug APK is signed with the fixed key, so it is the one that can update the installed app
        var apk: JSONObject? = null
        val assets = o.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val n = a.optString("name")
                if (n.endsWith(".apk") && n.contains("debug")) {
                    apk = a
                    break
                }
            }
        }
        val digest = apk?.optString("digest", "") ?: ""
        return ReleaseInfo(
            tag = o.optString("tag_name", ""),
            title = o.optString("name", "").ifEmpty { o.optString("tag_name", "Latest release") },
            versionName = name,
            versionCode = code,
            notes = if (notes.length > 1200) notes.substring(0, 1200) + "\u2026" else notes,
            pageUrl = o.optString("html_url", AppLinks.RELEASES_URL),
            apkUrl = apk?.optString("browser_download_url")?.takeIf { it.isNotEmpty() },
            apkSize = apk?.optLong("size", 0L) ?: 0L,
            apkSha256 = if (digest.startsWith("sha256:")) digest.substring(7) else null
        )
    }

    /** Throws with a readable message if the file must not be installed. */
    private fun verify(file: File, release: ReleaseInfo) {
        val pm = app.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES

        if (release.apkSize > 0 && file.length() != release.apkSize) {
            throw IllegalStateException("The download is incomplete. Try again.")
        }
        val expectedHash = release.apkSha256
        if (expectedHash != null && !sha256(file).equals(expectedHash, ignoreCase = true)) {
            throw IllegalStateException("The download is corrupted (checksum does not match).")
        }
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw IllegalStateException("The downloaded file is not a valid APK.")
        if (archive.packageName != app.packageName) {
            throw IllegalStateException("The downloaded file belongs to a different app.")
        }
        val newCode = codeOf(archive)
        if (newCode <= installedVersionCode) {
            throw IllegalStateException("The downloaded file is not newer than the installed version.")
        }
        val promised = release.versionCode
        if (promised != null && promised != newCode) {
            throw IllegalStateException("The downloaded version does not match the release notes.")
        }
        val installed = pm.getPackageInfo(app.packageName, flags)
        val newCerts = certDigests(archive)
        if (newCerts.isEmpty() || newCerts.intersect(certDigests(installed)).isEmpty()) {
            throw IllegalStateException("The update is signed with a different key, so it cannot update this app. Uninstall once and install it manually.")
        }
    }

    private fun codeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()

    private fun certDigests(info: PackageInfo): Set<String> {
        val sigs: Array<Signature>? = if (Build.VERSION.SDK_INT >= 28) {
            val si = info.signingInfo
            if (si == null) null
            else if (si.hasMultipleSigners()) si.apkContentsSigners
            else si.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION") info.signatures
        }
        return sigs?.map { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }?.toSet() ?: emptySet()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return hex(digest.digest())
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun friendly(e: Exception): String =
        if (e is UnknownHostException || e is SocketTimeoutException || e is ConnectException) {
            "No internet connection, or GitHub cannot be reached."
        } else {
            e.message ?: e.javaClass.simpleName
        }

    companion object {
        @Volatile private var instance: UpdateRepository? = null
        fun getInstance(context: Context): UpdateRepository =
            instance ?: synchronized(this) {
                instance ?: UpdateRepository(context.applicationContext).also { instance = it }
            }
    }
}
