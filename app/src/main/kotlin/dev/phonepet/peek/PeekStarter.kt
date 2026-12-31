package dev.phonepet.peek

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts peeking again after the phone restarts or the app is updated, if it was on. */
class PeekStarter : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> PeekService.update(context)
        }
    }
}
