package io.github.bokchidevchan.edm.agent.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.bokchidevchan.edm.agent.service.EDMService
import timber.log.Timber

/**
 * Boot receiver to start EDM service on device boot.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON") {

            Timber.i("Boot completed, starting EDM service")

            val serviceIntent = Intent(context, EDMService::class.java).apply {
                action = EDMService.ACTION_START_SERVICE
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
}
