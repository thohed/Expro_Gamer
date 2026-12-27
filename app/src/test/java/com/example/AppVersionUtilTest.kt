package com.example

import com.example.core.AppVersionUtil
import com.example.model.Game
import com.example.model.GameMode
import com.example.model.MatchResult
import com.example.model.TournamentMatch
import org.junit.Assert.*
import org.junit.Test

class AppVersionUtilTest {
    @Test
    fun semVerComparisonNormalizesShortVersions() {
        assertEquals(0, AppVersionUtil.compareSemVer("1.0", "1.0.0"))
        assertEquals(0, AppVersionUtil.compareSemVer("v1.2.0", "1.2"))
        assertTrue(AppVersionUtil.compareSemVer("1.0", "1.0.1") < 0)
        assertTrue(AppVersionUtil.compareSemVer("1.2.0", "1.10.0") < 0)
        assertTrue(AppVersionUtil.compareSemVer("2.0", "1.9.9") > 0)
    }

    @Test
    fun forceAndOptionalUpdateDetectionWorks() {
        assertFalse(AppVersionUtil.isForceUpdateRequired("1.0", "1.0.0"))
        assertTrue(AppVersionUtil.isForceUpdateRequired("1.0", "1.0.1"))
        assertFalse(AppVersionUtil.isForceUpdateRequired("1.1", "1.0.5"))
        assertFalse(AppVersionUtil.isForceUpdateRequired("1.0", ""))

        assertFalse(AppVersionUtil.isUpdateAvailable("1.0", "1.0.0"))
        assertTrue(AppVersionUtil.isUpdateAvailable("1.0", "1.2.0"))
        assertFalse(AppVersionUtil.isUpdateAvailable("2.0.0", "1.9.0"))
    }

    @Test
    fun versionCodeAndPublishTimestampDriveRealTimeSync() {
        assertTrue(AppVersionUtil.isUpdateAvailableForBuild("1.0", 1, "1.0", 2L))
        assertTrue(AppVersionUtil.isUpdateAvailableForBuild("1.0", 1, "1.1", 1L))
        assertFalse(AppVersionUtil.isUpdateAvailableForBuild("1.0", 2, "1.0", 2L))

        assertTrue(
            AppVersionUtil.isForceUpdateRequiredForBuild(
                currentVersionName = "1.0",
                currentVersionCode = 1,
                latestVersionName = "1.0",
                latestVersionCode = 2L,
                forceUpdateVersionName = "1.0",
                minimumSupportedVersionCode = 2L,
                forceUpdateFlag = false
            )
        )
        assertTrue(
            AppVersionUtil.isForceUpdateRequiredForBuild(
                currentVersionName = "1.0",
                currentVersionCode = 1,
                latestVersionName = "1.1",
                latestVersionCode = 2L,
                forceUpdateVersionName = "1.0",
                minimumSupportedVersionCode = 1L,
                forceUpdateFlag = true
            )
        )
        assertFalse(
            AppVersionUtil.isForceUpdateRequiredForBuild(
                currentVersionName = "1.0",
                currentVersionCode = 2,
                latestVersionName = "1.0",
                latestVersionCode = 2L,
                forceUpdateVersionName = "1.0",
                minimumSupportedVersionCode = 1L,
                forceUpdateFlag = true
            )
        )

        val key1 = AppVersionUtil.buildUpdateDismissKey("1.1", 2L, 1000L)
        val key2 = AppVersionUtil.buildUpdateDismissKey("1.1", 2L, 2000L)
        assertNotEquals(key1, key2)
    }

    @Test
    fun matchBannerResolutionUsesMatchThenModeThenGameAndIgnoresUnreadableFileUri() {
        val game = Game(
            id = "game_freefire",
            name = "Free Fire",
            bannerKey = "game_freefire",
            bannerUrl = "data:image/jpeg;base64,GAME"
        )
        val mode = GameMode(
            id = "mode_duo",
            gameId = "game_freefire",
            name = "BR Duo",
            bannerKey = "game_freefire",
            bannerUrl = "data:image/jpeg;base64,MODE"
        )
        val matchWithCustom = TournamentMatch(
            id = "m1",
            gameId = "game_freefire",
            modeId = "mode_duo",
            bannerUrl = "data:image/jpeg;base64,MATCH"
        )
        val matchWithUnreadableFile = TournamentMatch(
            id = "m2",
            gameId = "game_freefire",
            modeId = "mode_duo",
            bannerUrl = "file:///data/user/0/otherdevice/files/banners/old.jpg"
        )
        val matchWithNoBanner = TournamentMatch(
            id = "m3",
            gameId = "game_freefire",
            modeId = "mode_duo",
            bannerUrl = ""
        )

        val (u1, k1) = AppVersionUtil.resolveMatchBanner(matchWithCustom, listOf(game), listOf(mode)) { false }
        assertEquals("data:image/jpeg;base64,MATCH", u1)
        assertEquals("game_freefire", k1)

        val (u2, _) = AppVersionUtil.resolveMatchBanner(matchWithUnreadableFile, listOf(game), listOf(mode)) { false }
        assertEquals("data:image/jpeg;base64,MODE", u2)

        val modeWithNoUrl = mode.copy(bannerUrl = "")
        val (u3, _) = AppVersionUtil.resolveMatchBanner(matchWithNoBanner, listOf(game), listOf(modeWithNoUrl)) { false }
        assertEquals("data:image/jpeg;base64,GAME", u3)

        val res = MatchResult(matchId = "m1", gameId = "game_freefire", modeId = "mode_duo")
        val (resUrl, _) = AppVersionUtil.resolveResultBanner(res, listOf(game), listOf(mode), listOf(matchWithCustom)) { false }
        assertEquals("data:image/jpeg;base64,MATCH", resUrl)
    }

    @Test
    fun appUpdateUrlNormalizationAcceptsWebLinksAndRejectsUnsafeSchemes() {
        assertEquals(
            "https://drive.google.com/file/d/abc123/view",
            AppVersionUtil.normalizeAppUpdateUrl("  https://drive.google.com/file/d/abc123/view  ")
        )
        assertEquals(
            "https://github.com/org/repo/releases/latest/download/app.apk",
            AppVersionUtil.normalizeAppUpdateUrl("github.com/org/repo/releases/latest/download/app.apk")
        )
        assertEquals(
            "http://updates.example.org/app.apk",
            AppVersionUtil.normalizeAppUpdateUrl("HTTP://updates.example.org/app.apk")
        )

        assertEquals("", AppVersionUtil.normalizeAppUpdateUrl(""))
        assertEquals("", AppVersionUtil.normalizeAppUpdateUrl("https://example.com/my app.apk"))
        assertEquals("", AppVersionUtil.normalizeAppUpdateUrl("javascript:alert(1)"))
        assertEquals("", AppVersionUtil.normalizeAppUpdateUrl("file:///sdcard/app.apk"))
        assertEquals("", AppVersionUtil.normalizeAppUpdateUrl("data:text/html,hello"))
        assertEquals("", AppVersionUtil.normalizeAppUpdateUrl("localhost"))

        assertTrue(AppVersionUtil.isValidAppUpdateUrl("https://example.com/ExpoGamer.apk"))
        assertFalse(AppVersionUtil.isValidAppUpdateUrl("javascript:alert(1)"))
    }
}
