package net.thunderbird.feature.mcp.protocol

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class McpAuthTest {
    @Test
    fun `accepts matching bearer token`() {
        val authorized = McpAuth.isAuthorized("Bearer secret-token", "secret-token")

        assertThat(authorized).isTrue()
    }

    @Test
    fun `rejects missing authorization header`() {
        val authorized = McpAuth.isAuthorized(null, "secret-token")

        assertThat(authorized).isFalse()
    }

    @Test
    fun `rejects wrong token`() {
        val authorized = McpAuth.isAuthorized("Bearer other-token", "secret-token")

        assertThat(authorized).isFalse()
    }

    @Test
    fun `rejects non bearer scheme`() {
        val authorized = McpAuth.isAuthorized("Basic secret-token", "secret-token")

        assertThat(authorized).isFalse()
    }

    @Test
    fun `rejects empty expected token`() {
        val authorized = McpAuth.isAuthorized("Bearer secret-token", "")

        assertThat(authorized).isFalse()
    }
}
