package net.thunderbird.feature.mcp.ui

import net.thunderbird.core.ui.contract.mvi.BaseViewModel
import net.thunderbird.feature.mcp.McpConstants
import net.thunderbird.feature.mcp.config.McpConfigStore
import net.thunderbird.feature.mcp.service.McpServerController
import net.thunderbird.feature.mcp.ui.McpSettingsContract.Effect
import net.thunderbird.feature.mcp.ui.McpSettingsContract.Event
import net.thunderbird.feature.mcp.ui.McpSettingsContract.State

internal class McpSettingsViewModel(
    private val configStore: McpConfigStore,
    private val controller: McpServerController,
) : BaseViewModel<State, Event, Effect>(State()), McpSettingsContract.ViewModel {

    init {
        refresh()
    }

    override fun event(event: Event) {
        when (event) {
            is Event.EnableChanged -> {
                controller.setEnabled(event.enabled)
                refresh()
            }

            is Event.PortChanged -> updateState { it.copy(port = event.port, portError = null) }

            Event.SavePort -> savePort()

            Event.CopyUrl -> emitEffect(Effect.CopyText(state.value.url))

            Event.CopyToken -> emitEffect(Effect.CopyText(state.value.token))

            Event.RegenerateToken -> {
                configStore.regenerateToken()
                refresh()
            }

            Event.Refresh -> refresh()

            Event.NavigateBack -> emitEffect(Effect.NavigateBack)
        }
    }

    private fun savePort() {
        val port = state.value.port.toIntOrNull()
        if (port == null || port !in McpConstants.MIN_PORT..McpConstants.MAX_PORT) {
            updateState { it.copy(portError = "Port must be between 1024 and 65535") }
            return
        }
        controller.applyPort(port)
        refresh()
    }

    private fun refresh() {
        val config = configStore.get()
        updateState {
            it.copy(
                enabled = config.enabled,
                running = controller.isRunning(),
                port = config.port.toString(),
                url = controller.serverUrl(),
                token = config.token,
                portError = null,
            )
        }
    }
}
