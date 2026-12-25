package net.thunderbird.feature.mcp.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class McpBootReceiver : BroadcastReceiver(), KoinComponent {
    private val controller: McpServerController by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            controller.restoreIfEnabled()
        }
    }
}
