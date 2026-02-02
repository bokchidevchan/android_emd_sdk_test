package io.github.bokchidevchan.edm.agent.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import timber.log.Timber

/**
 * Receiver for package install/uninstall events.
 */
class PackageReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.data?.schemeSpecificPart ?: return

        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED -> {
                val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if (isReplacing) {
                    Timber.i("Package updated: $packageName")
                } else {
                    Timber.i("Package installed: $packageName")
                }
            }
            Intent.ACTION_PACKAGE_REMOVED -> {
                val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if (!isReplacing) {
                    Timber.i("Package removed: $packageName")
                }
            }
            Intent.ACTION_PACKAGE_REPLACED -> {
                Timber.i("Package replaced: $packageName")
            }
        }
    }
}
