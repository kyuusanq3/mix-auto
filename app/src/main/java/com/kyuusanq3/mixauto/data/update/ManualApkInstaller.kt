package com.kyuusanq3.mixauto.data.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import com.kyuusanq3.mixauto.R
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class ManualApkInfo(
    val versionName: String,
    val versionCode: Long,
)

/**
 * Copies a user-picked APK into app cache, refuses anything that is not an in-place update
 * of this package, then installs it with a [PackageInstaller] session.
 *
 * Same package name and the same signing certificate means Android keeps app data,
 * preferences, and granted runtime permissions.
 */
object ManualApkInstaller {
    const val ACTION_INSTALL_STATUS = "com.kyuusanq3.mixauto.action.MANUAL_INSTALL_STATUS"

    private val resultsFlow = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val results: SharedFlow<String> = resultsFlow.asSharedFlow()

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_INSTALL_STATUS) return
            handleStatus(context, intent)
        }
    }
    private var receiverRegistered = false

    fun importApk(context: Context, uri: Uri): Result<File> {
        return try {
            val dir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val target = File(dir, MANUAL_APK_NAME)
            val temp = File(dir, "$MANUAL_APK_NAME.tmp")
            temp.delete()
            context.contentResolver.openInputStream(uri).use { input ->
                if (input == null) {
                    return Result.failure(IllegalStateException("Could not open the selected file"))
                }
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            if (temp.length() <= 0L) {
                temp.delete()
                return Result.failure(IllegalStateException("The selected file is empty"))
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            Result.success(target)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.message ?: "Could not read the file", t))
        }
    }

    fun validate(context: Context, apk: File): Result<ManualApkInfo> {
        val archive = readArchiveInfo(context.packageManager, apk.absolutePath)
            ?: return Result.failure(IllegalStateException("Could not read this APK"))
        val appName = context.getString(R.string.app_name)
        if (archive.packageName != context.packageName) {
            return Result.failure(IllegalStateException("This APK is not $appName"))
        }
        val installed = readInstalledInfo(context.packageManager, context.packageName)
            ?: return Result.failure(IllegalStateException("Could not read the installed app"))
        val archiveCerts = certFingerprints(archive)
        val installedCerts = certFingerprints(installed)
        if (archiveCerts.isEmpty() || installedCerts.isEmpty()) {
            return Result.failure(IllegalStateException("Could not read the APK signature"))
        }
        if (archiveCerts != installedCerts) {
            return Result.failure(
                IllegalStateException("Signed with a different key — would wipe settings, refusing"),
            )
        }
        val archiveCode = versionCodeOf(archive)
        val installedCode = versionCodeOf(installed)
        if (archiveCode < installedCode) {
            val name = archive.versionName ?: archiveCode.toString()
            return Result.failure(
                IllegalStateException("Older version (v$name) — downgrade not allowed"),
            )
        }
        return Result.success(
            ManualApkInfo(
                versionName = archive.versionName ?: archiveCode.toString(),
                versionCode = archiveCode,
            ),
        )
    }

    fun install(context: Context, apk: File) {
        ensureStatusReceiver(context.applicationContext)
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            params.setAppPackageName(context.packageName)
        }
        params.setSize(apk.length())
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            session.openWrite("base.apk", 0, apk.length()).use { output ->
                apk.inputStream().use { input -> input.copyTo(output) }
                session.fsync(output)
            }
            val statusIntent = Intent(ACTION_INSTALL_STATUS).setPackage(context.packageName)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pending = PendingIntent.getBroadcast(context, sessionId, statusIntent, flags)
            session.commit(pending.intentSender)
        } catch (t: Throwable) {
            try {
                session.abandon()
            } catch (_: Throwable) {
            }
            throw t
        } finally {
            session.close()
        }
    }

    private fun ensureStatusReceiver(context: Context) {
        synchronized(this) {
            if (receiverRegistered) return
            val filter = IntentFilter(ACTION_INSTALL_STATUS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(statusReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    private fun handleStatus(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = confirmIntent(intent)
                if (confirm == null) {
                    resultsFlow.tryEmit("Install needs confirmation, but no prompt was provided")
                    return
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(confirm)
                } catch (t: Throwable) {
                    resultsFlow.tryEmit(t.message ?: "Could not open the install prompt")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                resultsFlow.tryEmit(message?.takeIf { it.isNotBlank() } ?: "Install failed")
            }
        }
    }

    private fun confirmIntent(intent: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
    }

    private fun readArchiveInfo(packageManager: PackageManager, path: String): PackageInfo? {
        val modern = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageManager.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            null
        }
        if (modern != null && certFingerprints(modern).isNotEmpty()) return modern
        @Suppress("DEPRECATION")
        val legacy = packageManager.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
        if (legacy != null && certFingerprints(legacy).isNotEmpty()) return legacy
        return modern ?: legacy
    }

    private fun readInstalledInfo(packageManager: PackageManager, packageName: String): PackageInfo? {
        return try {
            val modern = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                null
            }
            if (modern != null && certFingerprints(modern).isNotEmpty()) return modern
            @Suppress("DEPRECATION")
            val legacy = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            if (certFingerprints(legacy).isNotEmpty()) legacy else modern ?: legacy
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun certFingerprints(info: PackageInfo): Set<String> {
        return signaturesOf(info).map { sha256(it.toByteArray()) }.toSet()
    }

    private fun signaturesOf(info: PackageInfo): Array<out Signature> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            if (signing != null) {
                val current = signing.apkContentsSigners
                if (current.isNotEmpty()) return current
                val history = signing.signingCertificateHistory
                if (history.isNotEmpty()) return arrayOf(history.last())
            }
        }
        @Suppress("DEPRECATION")
        return info.signatures ?: emptyArray()
    }

    private fun versionCodeOf(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private const val UPDATES_DIR = "updates"
    private const val MANUAL_APK_NAME = "manual.apk"
}
