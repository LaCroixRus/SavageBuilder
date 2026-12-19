package com.savagebuilder.app.data

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.savagebuilder.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

object ApkVerifierAndInstaller {
    private const val UPDATES_SUBDIR = "updates"
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun updatesDir(context: Context): File =
        File(context.filesDir, UPDATES_SUBDIR).apply {
            if (!exists()) mkdirs()
        }

    fun apkFileFor(context: Context, assetName: String): File {
        val safeName = assetName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            .takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "update.apk"
        return File(updatesDir(context), safeName)
    }

    fun cleanupUpdatesDir(context: Context, keepFile: File? = null) {
        val dir = File(context.filesDir, UPDATES_SUBDIR)
        if (!dir.exists() || !dir.isDirectory) return
        val keepPath = keepFile?.canonicalPath
        dir.listFiles()?.forEach { file ->
            if (keepPath == null || runCatching { file.canonicalPath }.getOrNull() != keepPath) {
                runCatching { file.delete() }
            }
        }
    }

    fun getInstalledVersionName(context: Context): String {
        val pkgInfo = getInstalledPackageInfo(context, flags = 0)
        return pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
    }

    fun getInstalledVersionCode(context: Context): Long {
        val pkgInfo = getInstalledPackageInfo(context, flags = 0) ?: return BuildConfig.VERSION_CODE.toLong()
        return extractVersionCode(pkgInfo)
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }

    fun createManageUnknownSourcesIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }

    fun openManageUnknownSourcesSettings(context: Context): Result<Unit> = runCatching {
        val intent = createManageUnknownSourcesIntent(context)
        val activity = findActivity(context)
        if (activity != null) {
            activity.startActivity(intent)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchInstallIntent(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || !apkFile.isFile) {
            return InstallLaunchResult.Failure(UpdateErrorKind.FILE_MISSING)
        }
        if (!canRequestPackageInstalls(context)) {
            return InstallLaunchResult.PermissionRequired
        }
        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val activity = findActivity(context)
                if (activity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val activity = findActivity(context)
            if (activity != null) {
                activity.startActivity(intent)
            } else {
                context.startActivity(intent)
            }
            InstallLaunchResult.Launched
        } catch (anfe: ActivityNotFoundException) {
            InstallLaunchResult.Failure(UpdateErrorKind.INSTALLER_NOT_FOUND, anfe.message.orEmpty())
        } catch (se: SecurityException) {
            InstallLaunchResult.Failure(UpdateErrorKind.PERMISSION_DENIED, se.message.orEmpty())
        } catch (e: Exception) {
            InstallLaunchResult.Failure(UpdateErrorKind.INVALID_ARCHIVE, e.message.orEmpty())
        }
    }

    suspend fun verifyApk(
        context: Context,
        apkFile: File,
        asset: ApkAssetInfo
    ): ApkVerificationResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || !apkFile.isFile) {
            return@withContext ApkVerificationResult.Failed(UpdateErrorKind.FILE_MISSING)
        }

        val actualSize = apkFile.length()
        if (actualSize <= 0L) {
            return@withContext ApkVerificationResult.Failed(UpdateErrorKind.SIZE_MISMATCH, "0 bytes")
        }
        if (asset.sizeBytes > 0L && actualSize != asset.sizeBytes) {
            return@withContext ApkVerificationResult.Failed(
                UpdateErrorKind.SIZE_MISMATCH,
                "Expected ${asset.sizeBytes}, got $actualSize"
            )
        }

        val computedSha256 = runCatching { computeFileSha256(apkFile) }.getOrElse { err ->
            return@withContext ApkVerificationResult.Failed(
                UpdateErrorKind.DOWNLOAD_FAILED,
                err.message.orEmpty()
            )
        }

        val expectedSha256 = asset.sha256Hex?.lowercase(Locale.ROOT)
        if (expectedSha256 != null && computedSha256 != expectedSha256) {
            return@withContext ApkVerificationResult.Failed(
                UpdateErrorKind.SHA256_MISMATCH,
                "Checksum mismatch"
            )
        }

        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfoWithSignatures(pm, apkFile.absolutePath)
            ?: return@withContext ApkVerificationResult.Failed(UpdateErrorKind.INVALID_ARCHIVE)

        if (archiveInfo.packageName != context.packageName) {
            return@withContext ApkVerificationResult.Failed(
                UpdateErrorKind.PACKAGE_MISMATCH,
                archiveInfo.packageName.orEmpty()
            )
        }

        val installedVersionCode = getInstalledVersionCode(context)
        val archiveVersionCode = extractVersionCode(archiveInfo)
        if (archiveVersionCode < installedVersionCode) {
            return@withContext ApkVerificationResult.Failed(
                UpdateErrorKind.DOWNGRADE_BLOCKED,
                "Installed $installedVersionCode > archive $archiveVersionCode"
            )
        }

        val installedCerts = extractCertificateFingerprints(
            getInstalledPackageInfo(context, signatureFlags())
        )
        val archiveCerts = extractCertificateFingerprints(archiveInfo)
        if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty()) {
            val matches = archiveCerts.any { it in installedCerts }
            if (!matches) {
                return@withContext ApkVerificationResult.Failed(
                    UpdateErrorKind.SIGNATURE_MISMATCH,
                    "APK signing certificate does not match installed app"
                )
            }
        } else if (installedCerts.isNotEmpty() && archiveCerts.isEmpty()) {
            return@withContext ApkVerificationResult.Failed(
                UpdateErrorKind.SIGNATURE_MISMATCH,
                "APK archive has no readable signing certificate"
            )
        }

        if (expectedSha256 != null) {
            ApkVerificationResult.VerifiedWithSha256(
                sizeBytes = actualSize,
                sha256Hex = computedSha256,
                source = asset.sha256Source,
                apkVersionCode = archiveVersionCode,
                apkVersionName = archiveInfo.versionName
            )
        } else {
            ApkVerificationResult.VerifiedSizeOnly(
                sizeBytes = actualSize,
                apkVersionCode = archiveVersionCode,
                apkVersionName = archiveInfo.versionName
            )
        }
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    @Suppress("DEPRECATION")
    private fun signatureFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Combining both flags avoids the known Android bug where GET_SIGNING_CERTIFICATES
            // alone leaves signingInfo null for uninstalled APK archives on some OS builds.
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfo(context: Context, flags: Int): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            context.packageManager.getPackageInfo(context.packageName, flags)
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfoWithSignatures(pm: PackageManager, apkPath: String): PackageInfo? =
        runCatching {
            val flags = signatureFlags()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(apkPath, flags)
            }
        }.getOrNull()

    @Suppress("DEPRECATION")
    private fun extractVersionCode(pkgInfo: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            pkgInfo.versionCode.toLong()
        }

    @Suppress("DEPRECATION")
    private fun extractCertificateFingerprints(pkgInfo: PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && pkgInfo.signingInfo != null) {
            val signingInfo = pkgInfo.signingInfo!!
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            pkgInfo.signatures
        } ?: return emptySet()

        return rawSignatures.map { sig ->
            val sha = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            sha.joinToString("") { "%02x".format(Locale.ROOT, it) }
        }.toSet()
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object PermissionRequired : InstallLaunchResult
    data class Failure(
        val kind: UpdateErrorKind,
        val detail: String = ""
    ) : InstallLaunchResult
}
