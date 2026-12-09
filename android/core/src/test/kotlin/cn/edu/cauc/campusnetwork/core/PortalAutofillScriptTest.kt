package cn.edu.cauc.campusnetwork.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalAutofillScriptTest {
    @Test
    fun `escapes special characters safely in generated javascript`() {
        val script = PortalAutofillScript.buildScript(
            username = "240340103",
            password = """p@ss'word"with\slash\nand中文""",
            autoSubmit = true,
            sessionToken = "tok-1",
        )

        assertTrue(script.contains("window.__caucAutofillToken === token"))
        assertTrue(script.contains(""""240340103""""))
        assertTrue(script.contains("""\"with\\slash"""))
        assertTrue(script.contains("if (true)"))
    }

    @Test
    fun `respects autoSubmit false`() {
        val script = PortalAutofillScript.buildScript(
            username = "240340103",
            password = "secret",
            autoSubmit = false,
            sessionToken = "tok-2",
        )

        assertTrue(script.contains("if (false)"))
        assertFalse(script.contains("if (true)"))
    }

    @Test
    fun `encodes localIpv6 backfill and 500ms submit delay`() {
        val script = PortalAutofillScript.buildScript(
            username = "240340103",
            password = "secret",
            autoSubmit = true,
            sessionToken = "tok-3",
            localIpv6 = "2001:da8:a012:389::1",
        )

        assertTrue(script.contains(""""2001:da8:a012:389::1""""))
        assertTrue(script.contains("""input[name="v6ip"]"""))
        assertTrue(script.contains("500"))
    }
}
