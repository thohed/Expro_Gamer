package com.example

import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.data.SeedData
import com.example.model.ModulePermission
import com.example.model.RbacAction
import com.example.model.RbacModule
import com.example.model.Role
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun rbacRolePermissionsWorkAsExpected() {
        val staffPerms = SeedData.defaultStaffPermissions().mapValues { (_, m) ->
            ModulePermission(
                view = m["view"] == true,
                create = m["create"] == true,
                edit = m["edit"] == true,
                delete = m["delete"] == true,
                approve = m["approve"] == true,
            )
        }
        val staffRole = Role(id = "staff", name = "Staff", isSystem = true, permissions = staffPerms)

        assertTrue(staffRole.hasAnyAdminAccess())
        assertTrue(staffRole.has(RbacModule.ROOM_RELEASE, RbacAction.EDIT))
        assertTrue(staffRole.has(RbacModule.TICKETS, RbacAction.EDIT))
        assertFalse(staffRole.has(RbacModule.ROLES, RbacAction.EDIT))
        assertFalse(staffRole.has(RbacModule.WITHDRAWALS, RbacAction.APPROVE))

        val adminPerms = SeedData.defaultAdminPermissions().mapValues { (_, m) ->
            ModulePermission(
                view = m["view"] == true,
                create = m["create"] == true,
                edit = m["edit"] == true,
                delete = m["delete"] == true,
                approve = m["approve"] == true,
            )
        }
        val adminRole = Role(id = "admin", name = "Admin", isSystem = true, permissions = adminPerms)
        assertTrue(adminRole.has(RbacModule.NOTIFICATIONS, RbacAction.CREATE))
        assertTrue(adminRole.has(RbacModule.NOTIFICATIONS, RbacAction.DELETE))

        val superRole = Role(id = "super_admin", name = "Super Admin", isSystem = true)
        assertTrue(superRole.has(RbacModule.ROLES, RbacAction.DELETE))
        assertTrue(superRole.has(RbacModule.SETTINGS, RbacAction.EDIT))
    }

    @Test
    fun matchBannerCountdownIncludesDaysHoursMinsSecs() {
        val now = 1_700_000_000_000L
        val target = now + ((1L * 86400L + 9L * 3600L + 15L * 60L + 21L) * 1000L)
        val en = AppStrings.formatMatchBannerCountdown(target, now, AppLang.EN)
        assertEquals("01d:09h:15m:21s", en)

        val bn = AppStrings.formatMatchBannerCountdown(target, now, AppLang.BN)
        assertTrue(bn.contains("০১দিন") && bn.contains("০৯ঘ") && bn.contains("১৫মি") && bn.contains("২১সে"))

        val ts = AppStrings.formatNotificationTimestamp(now - 10 * 60_000L, now, AppLang.EN)
        assertTrue(ts.contains("10m ago"))
    }
}
