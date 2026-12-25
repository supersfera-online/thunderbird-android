package net.thunderbird.feature.mcp.ui

import net.thunderbird.core.ui.contract.mvi.UnidirectionalViewModel

internal interface McpSettingsContract {
    data class State(
        val enabled: Boolean = false,
        val running: Boolean = false,
        val port: String = "8765",
        val url: String = "",
        val token: String = "",
        val portError: String? = null,
    )

    sealed interface Event {
        data class EnableChanged(val enabled: Boolean) : Event
        data class PortChanged(val port: String) : Event
        data object SavePort : Event
        data object CopyUrl : Event
        data object CopyToken : Event
        data object RegenerateToken : Event
        data object Refresh : Event
        data object NavigateBack : Event
    }

    sealed interface Effect {
        data class CopyText(val text: String) : Effect
        data object NavigateBack : Effect
    }

    interface ViewModel : UnidirectionalViewModel<State, Event, Effect>
}
