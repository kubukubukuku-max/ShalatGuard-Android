package com.kubukubukuku.shalatguard

import com.kubukubukuku.shalatguard.updater.GitHubUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdaterTest {

    @Test
    fun normalizeStripsLeadingVAndSuffixes() {
        assertEquals("1.0.0", GitHubUpdater.normalizeVersion("v1.0.0"))
        assertEquals("1.2.3", GitHubUpdater.normalizeVersion("V1.2.3"))
        assertEquals("1.0.0", GitHubUpdater.normalizeVersion("1.0.0-debug"))
    }

    @Test
    fun comparesVersionsNumerically() {
        assertTrue(GitHubUpdater.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(GitHubUpdater.isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(GitHubUpdater.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(GitHubUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(GitHubUpdater.isNewerVersion("v1.0.0", "1.0.1"))
    }
}
