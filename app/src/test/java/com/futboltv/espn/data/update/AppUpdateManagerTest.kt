package com.futboltv.espn.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `parseVersionCode reads versionCode from release body`() {
        val code = AppUpdateManager.parseVersionCode(
            tagName = "v1.0.5",
            body = "Release notes\nversionCode: 6\ncommit: `abc1234`"
        )
        assertEquals(6, code)
    }

    @Test
    fun `parseVersionCode falls back to third tag segment`() {
        val code = AppUpdateManager.parseVersionCode(
            tagName = "v1.0.12",
            body = "No metadata"
        )
        assertEquals(13, code)
        assertEquals(0, AppUpdateManager.parseVersionCode("v1.0", null))
    }

    @Test
    fun `parseCommitShaFromBody extracts backticked short sha`() {
        assertEquals(
            "78442a4",
            AppUpdateManager.parseCommitShaFromBody("Commit `78442a4b9c123` built on CI")
        )
        assertNull(AppUpdateManager.parseCommitShaFromBody("Sin commit"))
    }

    @Test
    fun `compareVersionNames compares semantic versions numerically`() {
        assertTrue(AppUpdateManager.compareVersionNames("1.0.10", "1.0.2") > 0)
        assertTrue(AppUpdateManager.compareVersionNames("1.1.0", "1.0.99") > 0)
        assertEquals(0, AppUpdateManager.compareVersionNames("v1.0.5", "1.0.5"))
        assertTrue(AppUpdateManager.compareVersionNames("1.0.1", "1.0.2") < 0)
    }

    @Test
    fun `isRemoteUpdateNewer prioritizes versionCode then semver then commit sha`() {
        // Higher remote versionCode wins
        assertTrue(
            AppUpdateManager.isRemoteUpdateNewer(
                currentVersionCode = 1,
                currentVersionName = "1.0",
                currentCommitSha = "local",
                remoteVersionCode = 2,
                remoteVersionName = "1.0.1",
                remoteCommitSha = "abc1234"
            )
        )

        // Lower remote versionCode does NOT downgrade
        assertFalse(
            AppUpdateManager.isRemoteUpdateNewer(
                currentVersionCode = 5,
                currentVersionName = "1.0.4",
                currentCommitSha = "abc1234",
                remoteVersionCode = 4,
                remoteVersionName = "1.0.3",
                remoteCommitSha = "def5678"
            )
        )

        // Same versionCode & versionName, different CI commit sha triggers update
        assertTrue(
            AppUpdateManager.isRemoteUpdateNewer(
                currentVersionCode = 5,
                currentVersionName = "1.0.4",
                currentCommitSha = "abc1234",
                remoteVersionCode = 5,
                remoteVersionName = "1.0.4",
                remoteCommitSha = "def5678"
            )
        )

        // Identical versionCode, versionName, and commit sha is up to date
        assertFalse(
            AppUpdateManager.isRemoteUpdateNewer(
                currentVersionCode = 5,
                currentVersionName = "1.0.4",
                currentCommitSha = "abc1234",
                remoteVersionCode = 5,
                remoteVersionName = "1.0.4",
                remoteCommitSha = "abc1234"
            )
        )
    }
}
