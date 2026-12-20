package com.breno2840.iptv.core.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class M3uUrlPolicyTest {
    @Test
    fun acceptsHttpsWithoutAdditionalConsent() {
        val url = M3uUrlPolicy.validate("https://example.com/list.m3u", false)
        assertEquals("https", url.protocol)
    }

    @Test
    fun rejectsHttpWithoutExplicitConsent() {
        try {
            M3uUrlPolicy.validate("http://example.com/list.m3u", false)
            fail("HTTP should require explicit consent")
        } catch (expected: SecurityException) {
            // Expected: cleartext HTTP must be explicitly accepted by the user.
        }
    }

    @Test
    fun acceptsHttpOnlyWhenConsentIsExplicitlyPassed() {
        val url = M3uUrlPolicy.validate("http://example.com/list.m3u", true)
        assertEquals("http", url.protocol)
    }

    @Test
    fun rejectsOtherSchemes() {
        try {
            M3uUrlPolicy.validate("ftp://example.com/list.m3u", true)
            fail("FTP should not be accepted")
        } catch (expected: IllegalArgumentException) {
            // Expected: only HTTP and HTTPS are supported.
        }
    }
}
