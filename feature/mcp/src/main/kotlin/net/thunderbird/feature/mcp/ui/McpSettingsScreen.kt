package net.thunderbird.feature.mcp.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilled
import net.thunderbird.components.ui.bolt.atom.button.ButtonIcon
import net.thunderbird.components.ui.bolt.atom.button.ButtonText
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.atom.text.TextTitleMedium
import net.thunderbird.components.ui.bolt.molecule.input.SwitchInput
import net.thunderbird.components.ui.bolt.molecule.input.TextInput
import net.thunderbird.components.ui.bolt.organism.TopAppBar
import net.thunderbird.components.ui.bolt.template.Scaffold
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.core.ui.contract.mvi.observe
import net.thunderbird.feature.mcp.R
import net.thunderbird.feature.mcp.ui.McpSettingsContract.Effect
import net.thunderbird.feature.mcp.ui.McpSettingsContract.Event
import net.thunderbird.feature.mcp.ui.McpSettingsContract.State
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun McpSettingsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: McpSettingsContract.ViewModel = koinViewModel<McpSettingsViewModel>(),
) {
    val context = LocalContext.current
    val (state, dispatch) = viewModel.observe { effect ->
        when (effect) {
            is Effect.CopyText -> copyToClipboard(context, effect.text)
            Effect.NavigateBack -> onNavigateBack()
        }
    }

    McpSettingsContent(
        state = state.value,
        onEvent = dispatch,
        modifier = modifier,
    )
}

@Composable
private fun McpSettingsContent(
    state: State,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = stringResource(R.string.mcp_settings_title),
                navigationIcon = {
                    ButtonIcon(
                        onClick = { onEvent(Event.NavigateBack) },
                        imageVector = Icons.Outlined.ArrowBack,
                    )
                },
            )
        },
    ) { padding ->
        McpSettingsForm(
            state = state,
            onEvent = onEvent,
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun McpSettingsForm(
    state: State,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(BoltTheme.spacings.double)
            .verticalScroll(rememberScrollState())
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.default),
    ) {
        TextBodyMedium(text = stringResource(R.string.mcp_settings_warning))
        SwitchInput(
            text = stringResource(R.string.mcp_settings_enable),
            checked = state.enabled,
            onCheckedChange = { onEvent(Event.EnableChanged(it)) },
        )
        TextBodyMedium(text = stringResource(R.string.mcp_settings_enable_summary))
        TextBodyMedium(
            text = if (state.running) {
                stringResource(R.string.mcp_settings_status_running)
            } else {
                stringResource(R.string.mcp_settings_status_stopped)
            },
        )
        TextInput(
            text = state.port,
            onTextChange = { onEvent(Event.PortChanged(it)) },
            label = stringResource(R.string.mcp_settings_port),
            errorMessage = state.portError,
        )
        ButtonFilled(
            text = stringResource(R.string.mcp_settings_save_port),
            onClick = { onEvent(Event.SavePort) },
        )
        McpCopyRow(
            title = stringResource(R.string.mcp_settings_url),
            value = state.url,
            copyLabel = stringResource(R.string.mcp_settings_copy_url),
            onCopy = { onEvent(Event.CopyUrl) },
        )
        McpCopyRow(
            title = stringResource(R.string.mcp_settings_token),
            value = state.token,
            copyLabel = stringResource(R.string.mcp_settings_copy_token),
            onCopy = { onEvent(Event.CopyToken) },
        )
        ButtonFilled(
            text = stringResource(R.string.mcp_settings_regenerate_token),
            onClick = { onEvent(Event.RegenerateToken) },
        )
    }
}

@Composable
private fun McpCopyRow(
    title: String,
    value: String,
    copyLabel: String,
    onCopy: () -> Unit,
) {
    TextTitleMedium(text = title)
    TextBodyMedium(text = value)
    ButtonText(
        text = copyLabel,
        onClick = onCopy,
    )
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("mcp", text))
}
