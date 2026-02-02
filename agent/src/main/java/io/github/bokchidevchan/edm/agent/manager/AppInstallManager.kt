package io.github.bokchidevchan.edm.agent.manager

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manager for silent app installation and uninstallation.
 * Requires Device Owner privileges for silent operations.
 */
@Singleton
class AppInstallManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val devicePolicyController: DevicePolicyController
) {
    private val packageManager: PackageManager = context.packageManager
    private val packageInstaller: PackageInstaller = packageManager.packageInstaller

    companion object {
        const val INSTALL_ACTION = "io.github.bokchidevchan.edm.agent.INSTALL_COMPLETE"
        const val UNINSTALL_ACTION = "io.github.bokchidevchan.edm.agent.UNINSTALL_COMPLETE"
    }

    /**
     * Install an APK from a file descriptor.
     * @param apkFd File descriptor for the APK
     * @param packageName Expected package name for verification
     * @return Session ID if installation started, -1 on failure
     */
    fun installPackage(apkFd: ParcelFileDescriptor, packageName: String): Int {
        if (!devicePolicyController.isDeviceOwner) {
            Timber.e("Cannot install package: not device owner")
            return -1
        }

        return try {
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)

            try {
                // Copy APK to session
                session.openWrite("base.apk", 0, -1).use { outputStream ->
                    ParcelFileDescriptor.AutoCloseInputStream(apkFd).use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    session.fsync(outputStream)
                }

                // Commit the session
                val intent = Intent(INSTALL_ACTION).apply {
                    setPackage(context.packageName)
                    putExtra("package_name", packageName)
                    putExtra("session_id", sessionId)
                }

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )

                session.commit(pendingIntent.intentSender)
                Timber.i("Installation started for $packageName, session: $sessionId")
                sessionId
            } catch (e: IOException) {
                session.abandon()
                throw e
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to start installation for $packageName")
            -1
        }
    }

    /**
     * Uninstall a package silently.
     * @param packageName The package to uninstall
     * @return true if uninstallation started
     */
    fun uninstallPackage(packageName: String): Boolean {
        if (!devicePolicyController.isDeviceOwner) {
            Timber.e("Cannot uninstall package: not device owner")
            return false
        }

        return try {
            val intent = Intent(UNINSTALL_ACTION).apply {
                setPackage(context.packageName)
                putExtra("package_name", packageName)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                packageName.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )

            packageInstaller.uninstall(packageName, pendingIntent.intentSender)
            Timber.i("Uninstallation started for $packageName")
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to start uninstallation for $packageName")
            false
        }
    }

    /**
     * Check if a package is installed.
     */
    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Get list of installed packages.
     */
    fun getInstalledPackages(): List<String> {
        return packageManager.getInstalledPackages(0).map { it.packageName }
    }

    /**
     * Get package info as JSON.
     */
    fun getPackageInfoJson(packageName: String): String? {
        return try {
            val info = packageManager.getPackageInfo(packageName, 0)
            """
            {
                "packageName": "${info.packageName}",
                "versionName": "${info.versionName}",
                "versionCode": ${if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode},
                "firstInstallTime": ${info.firstInstallTime},
                "lastUpdateTime": ${info.lastUpdateTime}
            }
            """.trimIndent()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    /**
     * Cancel an ongoing installation session.
     */
    fun cancelInstallation(sessionId: Int) {
        try {
            packageInstaller.abandonSession(sessionId)
            Timber.i("Installation session $sessionId cancelled")
        } catch (e: Exception) {
            Timber.w(e, "Failed to cancel installation session $sessionId")
        }
    }
}
