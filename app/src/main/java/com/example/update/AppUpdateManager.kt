package com.example.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

private const val TAG = "AppUpdateManager"
private const val LATEST_RELEASE_API_URL =
    "https://api.github.com/repos/kali786kamli-art/noorstudy/releases/latest"
private const val UPDATES_SUBDIR = "updates"
private const val UPDATE_APK_FILE_NAME = "noorstudy-latest-update.apk"
private const val MAX_REDIRECTS = 5

data class GitHubReleaseUpdate(
    val versionCode: Int,
    val tagName: String,
    val title: String,
    val assetName: String,
    val downloadUrl: String,
    val releaseNotes: String
)

sealed interface UpdateDialogState {
    data object Hidden : UpdateDialogState
    data class Available(val update: GitHubReleaseUpdate) : UpdateDialogState
    data class Downloading(
        val update: GitHubReleaseUpdate,
        val progress: Float // -1f for indeterminate, 0f..1f for known progress
    ) : UpdateDialogState

    data class ReadyToInstall(
        val update: GitHubReleaseUpdate,
        val apkFile: File,
        val needsInstallPermission: Boolean,
        val signatureMismatch: Boolean = false
    ) : UpdateDialogState

    data class Error(
        val update: GitHubReleaseUpdate,
        val message: String
    ) : UpdateDialogState
}

enum class ApkCompatibilityResult {
    COMPATIBLE,
    SIGNATURE_MISMATCH,
    VERSION_DOWNGRADE,
    CORRUPT_OR_INVALID
}

object AppUpdateManager {

    suspend fun checkLatestRelease(currentVersionCode: Int): GitHubReleaseUpdate? =
        withContext(Dispatchers.IO) {
            try {
                val connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "NoorStudy-Android/$currentVersionCode")
                }

                try {
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        Log.d(TAG, "GitHub release check returned HTTP $code")
                        return@withContext null
                    }
                    val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
                    parseReleaseUpdate(bodyText, currentVersionCode)
                } finally {
                    connection.disconnect()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.d(TAG, "Silent update check skipped: ${error.message}")
                null
            }
        }

    internal fun parseReleaseUpdate(jsonText: String, currentVersionCode: Int): GitHubReleaseUpdate? {
        return try {
            val root = JSONObject(jsonText)
            if (root.optBoolean("draft", false)) return null

            val tagName = root.optString("tag_name", "").trim()
            val title = root.optString("name", "").trim().ifBlank { tagName }
            val releaseNotes = root.optString("body", "").trim()
            val assets = root.optJSONArray("assets") ?: return null

            var selectedAssetName: String? = null
            var selectedDownloadUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim()
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (name.endsWith(".apk", ignoreCase = true) && isTrustedGitHubUrl(downloadUrl)) {
                    selectedAssetName = name
                    selectedDownloadUrl = downloadUrl
                    break
                }
            }

            val assetName = selectedAssetName ?: return null
            val downloadUrl = selectedDownloadUrl ?: return null

            val remoteBuildNumber = parseRemoteBuildNumber(
                tagName = tagName,
                releaseTitle = title,
                assetName = assetName,
                releaseNotes = releaseNotes
            ) ?: return null

            if (remoteBuildNumber <= currentVersionCode) {
                return null
            }

            GitHubReleaseUpdate(
                versionCode = remoteBuildNumber,
                tagName = tagName,
                title = title,
                assetName = assetName,
                downloadUrl = downloadUrl,
                releaseNotes = releaseNotes
            )
        } catch (error: Throwable) {
            Log.d(TAG, "Failed to parse GitHub release JSON: ${error.message}")
            null
        }
    }

    internal fun parseRemoteBuildNumber(
        tagName: String,
        releaseTitle: String,
        assetName: String,
        releaseNotes: String = ""
    ): Int? {
        val explicitVersionCode = Regex("""Version\s*Code\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(releaseNotes)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
        if (explicitVersionCode != null && explicitVersionCode > 0) {
            return explicitVersionCode
        }

        val primaryPatterns = listOf(
            Regex("""debug-apk-build-(\d+)""", RegexOption.IGNORE_CASE) to tagName,
            Regex("""debug-build-(\d+)\.apk""", RegexOption.IGNORE_CASE) to assetName,
            Regex("""build[-_\s#]*(\d+)""", RegexOption.IGNORE_CASE) to tagName,
            Regex("""build[-_\s#]*(\d+)""", RegexOption.IGNORE_CASE) to releaseTitle,
            Regex("""build[-_\s#]*(\d+)""", RegexOption.IGNORE_CASE) to assetName,
            Regex("""v?\d+\.\d+\.(\d+)""", RegexOption.IGNORE_CASE) to tagName
        )

        for ((regex, candidate) in primaryPatterns) {
            val number = regex.find(candidate)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (number != null && number > 0) return number
        }

        val fallback = Regex("""(\d+)""").find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Regex("""(\d+)""").find(assetName)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return fallback?.takeIf { it > 0 }
    }

    internal fun isTrustedGitHubUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            scheme == "https" && (
                host == "github.com" ||
                    host.endsWith(".github.com") ||
                    host == "githubusercontent.com" ||
                    host.endsWith(".githubusercontent.com")
                )
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun downloadApk(
        context: Context,
        update: GitHubReleaseUpdate,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!isTrustedGitHubUrl(update.downloadUrl)) {
            throw IllegalArgumentException("Untrusted update download URL.")
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        val targetFile = File(updatesDir, UPDATE_APK_FILE_NAME)
        val partFile = File(updatesDir, "$UPDATE_APK_FILE_NAME.part")
        if (partFile.exists()) partFile.delete()

        var currentUrl = update.downloadUrl
        var connection: HttpURLConnection? = null

        try {
            var redirects = 0
            while (true) {
                if (!isTrustedGitHubUrl(currentUrl)) {
                    throw IllegalArgumentException("Redirected to untrusted host.")
                }
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 12_000
                    readTimeout = 30_000
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "NoorStudy-Android-Updater")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim()
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirects >= MAX_REDIRECTS) {
                        throw IllegalStateException("Too many redirects while downloading update.")
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else if (code in 200..299) {
                    connection = conn
                    break
                } else {
                    conn.disconnect()
                    throw IllegalStateException("Server returned HTTP $code")
                }
            }

            val activeConnection = connection
                ?: throw IllegalStateException("Could not establish download connection.")

            val totalBytes = activeConnection.contentLengthLong
            onProgress(if (totalBytes > 0L) 0f else -1f)

            activeConnection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastReportedPercent = -1
                    while (true) {
                        if (!isActive) throw CancellationException("Download cancelled")
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val ratio = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            val percent = (ratio * 100f).toInt()
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(ratio)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (partFile.length() <= 0L || !hasValidApkMagicHeader(partFile)) {
                throw IllegalStateException("Downloaded file is not a valid APK package.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            onProgress(1f)
            targetFile
        } catch (cancelled: CancellationException) {
            runCatching { partFile.delete() }
            throw cancelled
        } catch (error: Throwable) {
            runCatching { partFile.delete() }
            throw error
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure { error ->
            Log.e(TAG, "Failed to open install unknown apps settings", error)
        }.getOrDefault(false)
    }

    internal fun hasValidApkMagicHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 && hasValidApkMagicBytes(header)
            }
        }.getOrDefault(false)
    }

    internal fun hasValidApkMagicBytes(header: ByteArray): Boolean {
        return header.size >= 4 &&
            header[0] == 0x50.toByte() && // 'P'
            header[1] == 0x4B.toByte() && // 'K'
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    internal fun haveMatchingCertificates(
        installedDigests: Set<String>,
        archiveDigests: Set<String>
    ): Boolean {
        if (installedDigests.isEmpty() || archiveDigests.isEmpty()) return true
        return installedDigests.intersect(archiveDigests).isNotEmpty()
    }

    @Suppress("DEPRECATION")
    fun verifyDownloadedApk(context: Context, apkFile: File): ApkCompatibilityResult {
        if (!hasValidApkMagicHeader(apkFile)) {
            return ApkCompatibilityResult.CORRUPT_OR_INVALID
        }
        return runCatching {
            val pm = context.packageManager
            val archiveFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(archiveFlags.toLong())
                )
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, archiveFlags)
            } ?: return ApkCompatibilityResult.CORRUPT_OR_INVALID

            if (archiveInfo.packageName != context.packageName) {
                return ApkCompatibilityResult.CORRUPT_OR_INVALID
            }

            val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(archiveFlags.toLong())
                )
            } else {
                pm.getPackageInfo(context.packageName, archiveFlags)
            }

            val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                archiveInfo.versionCode.toLong()
            }
            val installedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                installedInfo.longVersionCode
            } else {
                installedInfo.versionCode.toLong()
            }
            if (archiveVersionCode < installedVersionCode) {
                return ApkCompatibilityResult.VERSION_DOWNGRADE
            }

            val installedCerts = extractCertificateSha256Set(installedInfo)
            val archiveCerts = extractCertificateSha256Set(archiveInfo)
            if (!haveMatchingCertificates(installedCerts, archiveCerts)) {
                return ApkCompatibilityResult.SIGNATURE_MISMATCH
            }

            ApkCompatibilityResult.COMPATIBLE
        }.onFailure { error ->
            Log.w(TAG, "APK verification failed", error)
        }.getOrDefault(ApkCompatibilityResult.CORRUPT_OR_INVALID)
    }

    @Suppress("DEPRECATION")
    private fun extractCertificateSha256Set(packageInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo
            if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                packageInfo.signatures
            }
        } else {
            packageInfo.signatures
        } ?: return emptySet()

        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("apk", apkUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.onFailure { error ->
            Log.e(TAG, "Failed to launch APK package installer", error)
        }.getOrDefault(false)
    }
}
