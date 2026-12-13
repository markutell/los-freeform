package com.xiaochuang.freeform.manager.broadcastreceiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import com.xiaochuang.freeform.manager.sidebar.SidebarService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences(
            "sidebar_settings",
            Context.MODE_PRIVATE
        )

        val enabled = prefs.getBoolean("sidebar_enabled", false)

        if (!enabled) {
            Log.i("LOSFreeform_Boot", "Sidebar disabled by user")
            return
        }

        if (!Settings.canDrawOverlays(context)) {
            Log.w("LOSFreeform_Boot", "Overlay permission unavailable")
            return
        }

        try {
            val serviceIntent = Intent(context, SidebarService::class.java)
            androidx.core.content.ContextCompat.startForegroundService(
                context,
                serviceIntent
            )
            Log.i("LOSFreeform_Boot", "Sidebar startup requested")
        } catch (e: Exception) {
            Log.e("LOSFreeform_Boot", "Sidebar startup failed", e)
        }
    }
}
