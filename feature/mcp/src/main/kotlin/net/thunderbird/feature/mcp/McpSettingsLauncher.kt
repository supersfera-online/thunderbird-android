package net.thunderbird.feature.mcp

import android.app.Activity
import android.content.Intent
import net.thunderbird.feature.mcp.ui.McpSettingsActivity

interface McpSettingsLauncher {
    fun launch(activity: Activity)
}

internal class DefaultMcpSettingsLauncher : McpSettingsLauncher {
    override fun launch(activity: Activity) {
        activity.startActivity(Intent(activity, McpSettingsActivity::class.java))
    }
}
