package com.example

import com.example.model.AppSettings
import com.example.viewmodel.pickLatestSettings
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class PlayerSettingsSyncTest {

    @Test
    fun nullLivePreservesServerSettings() {
        val server = AppSettings(maintenanceMode = true, appName = "Expo Gamer")
        val picked = pickLatestSettings(live = null, server = server)
        assertTrue(picked.maintenanceMode)
    }

    @Test
    fun newerUpdatedAtDisablesMaintenanceWhenUpdatePublishedAtUnchanged() {
        val server = AppSettings(
            maintenanceMode = true,
            updatePublishedAt = 1000L,
            updatedAt = Timestamp(Date(10_000L))
        )
        val live = AppSettings(
            maintenanceMode = false,
            updatePublishedAt = 1000L,
            updatedAt = Timestamp(Date(20_000L))
        )
        val picked = pickLatestSettings(live = live, server = server)
        assertFalse(picked.maintenanceMode)
    }

    @Test
    fun newerServerUpdatePublishedAtWinsOverOlderLive() {
        val live = AppSettings(
            latestVersionCode = 1L,
            updatePublishedAt = 1000L
        )
        val server = AppSettings(
            latestVersionCode = 2L,
            updatePublishedAt = 2000L
        )
        val picked = pickLatestSettings(live = live, server = server)
        assertEquals(2L, picked.latestVersionCode)
    }

    @Test
    fun bothNullReturnsDefaultSettingsWithMaintenanceOff() {
        val picked = pickLatestSettings(live = null, server = null)
        assertFalse(picked.maintenanceMode)
    }
}
