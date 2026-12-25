plugins {
    id(ThunderbirdPlugins.Library.androidCompose)
}

android {
    namespace = "net.thunderbird.feature.mcp"
}

dependencies {
    implementation(projects.core.android.account)
    implementation(projects.core.android.common)
    implementation(projects.core.common)
    implementation(projects.core.logging.api)
    implementation(projects.core.ui.compose.common)
    implementation(projects.core.ui.contract)
    implementation(projects.core.ui.theme.api)
    implementation(projects.feature.account.api)
    implementation(projects.feature.mail.account.api)
    implementation(projects.feature.mail.folder.api)
    implementation(projects.feature.mail.message.api)
    implementation(projects.feature.mail.message.reader.api)
    implementation(projects.feature.search.implLegacy)
    implementation(projects.legacy.core)
    implementation(projects.legacy.mailstore)
    implementation(projects.legacy.message)
    implementation(projects.mail.common)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)

    testImplementation(projects.core.testing)
}

codeCoverage {
    branchCoverage = 0
    lineCoverage = 0
}
