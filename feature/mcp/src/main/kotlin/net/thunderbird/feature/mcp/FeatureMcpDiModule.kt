package net.thunderbird.feature.mcp

import net.thunderbird.feature.mcp.config.McpConfigStore
import net.thunderbird.feature.mcp.http.McpHttpHandler
import net.thunderbird.feature.mcp.http.McpHttpServer
import net.thunderbird.feature.mcp.mail.LegacyMcpMailGateway
import net.thunderbird.feature.mcp.mail.McpMailGateway
import net.thunderbird.feature.mcp.protocol.McpJsonRpcHandler
import net.thunderbird.feature.mcp.protocol.McpTokenProvider
import net.thunderbird.feature.mcp.service.McpServerController
import net.thunderbird.feature.mcp.ui.McpSettingsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val featureMcpDiModule = module {
    single { McpConfigStore(androidContext()) }
    single<McpMailGateway> {
        LegacyMcpMailGateway(
            accountManager = get(),
            messageStoreManager = get(),
            localStoreProvider = get(),
            messagingController = get(),
            messageViewInfoExtractorFactory = get(),
        )
    }
    single { McpJsonRpcHandler(get<McpMailGateway>()) }
    single<McpTokenProvider> {
        McpTokenProvider { get<McpConfigStore>().get().token }
    }
    single {
        McpHttpHandler(
            rpcHandler = get<McpJsonRpcHandler>(),
            tokenProvider = get<McpTokenProvider>(),
        )
    }
    single { McpHttpServer(handler = get<McpHttpHandler>(), logger = get()) }
    single { McpServerController(androidContext()) }
    single<McpSettingsLauncher> { DefaultMcpSettingsLauncher() }
    viewModel {
        McpSettingsViewModel(
            configStore = get(),
            controller = get(),
        )
    }
}
