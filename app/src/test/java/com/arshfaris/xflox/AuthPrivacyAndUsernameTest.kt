package com.arshfaris.xflox

import com.arshfaris.xflox.data.SupabaseAuthService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthPrivacyAndUsernameTest {

    @Test
    fun sanitizeUsername_preservesValidRegistrationUsernameExactly() {
        assertEquals("arsh.faris_07", SupabaseAuthService.sanitizeUsername("  @Arsh.Faris_07  "))
        assertEquals("cooluser", SupabaseAuthService.sanitizeUsername("Cool User!!"))
        assertEquals("a.b_c", SupabaseAuthService.sanitizeUsername("...a..b_c..."))
    }

    @Test
    fun generateDefaultUsernameFromGoogle_combinesNameAndEmailPrefixWithUniqueSuffix() {
        val username = SupabaseAuthService.generateDefaultUsernameFromGoogle(
            fullName = "Zara Khan",
            email = "zkhan99@gmail.com",
            uniqueSeed = "uid-alpha-1"
        )
        assertTrue("Expected username to stay <= 24 chars, got: $username", username.length <= 24)
        assertTrue("Expected clean lowercase handle chars, got: $username", Regex("^[a-z0-9_]+$").matches(username))
        assertTrue("Expected name segment in handle: $username", username.contains("zarakha"))
        assertTrue("Expected email prefix segment in handle: $username", username.contains("zkhan"))
        assertTrue("Expected 4-digit numeric suffix: $username", Regex("_\\d{4}$").containsMatchIn(username))
    }

    @Test
    fun generateDefaultUsernameFromGoogle_avoidsDuplicatingMatchingNameAndEmailPrefix() {
        val username = SupabaseAuthService.generateDefaultUsernameFromGoogle(
            fullName = "Arsh Faris",
            email = "arshfaris@gmail.com",
            uniqueSeed = "uid-same-1"
        )
        assertTrue("Expected consolidated base without duplication: $username", username.startsWith("arshfaris_"))
        assertTrue("Expected 4-digit suffix: $username", Regex("^arshfaris_\\d{4}$").matches(username))
    }

    @Test
    fun generateDefaultUsernameFromGoogle_producesDistinctUsernamesForDifferentSeeds() {
        val first = SupabaseAuthService.generateDefaultUsernameFromGoogle(
            fullName = "Alex Roy",
            email = "alexroy@gmail.com",
            uniqueSeed = "user-seed-101"
        )
        val second = SupabaseAuthService.generateDefaultUsernameFromGoogle(
            fullName = "Alex Roy",
            email = "alexroy@gmail.com",
            uniqueSeed = "user-seed-202"
        )
        assertNotEquals(first, second)
    }

    @Test
    fun generateDefaultUsernameFromGoogle_fallsBackCleanlyWhenNameAndEmailAreEmpty() {
        val username = SupabaseAuthService.generateDefaultUsernameFromGoogle(
            fullName = "   ",
            email = "",
            uniqueSeed = "seed-fallback"
        )
        assertTrue("Expected xfloxuser fallback: $username", username.startsWith("xfloxuser_"))
    }
}
