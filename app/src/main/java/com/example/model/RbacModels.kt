package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class RbacModule(val key: String, val labelEn: String, val labelBn: String) {
    DASHBOARD("dashboard", "Dashboard", "ড্যাশবোর্ড"),
    GAMES("games", "Games & Modes", "গেম ও মোড"),
    MATCHES("matches", "Matches", "ম্যাচ"),
    ROOM_RELEASE("roomRelease", "Room ID Release", "রুম আইডি"),
    RESULTS("results", "Results Entry", "রেজাল্ট"),
    PLAYERS("players", "Players", "প্লেয়ার"),
    WALLETS("wallets", "Wallet & Deposits", "ওয়ালেট ও ডিপোজিট"),
    WITHDRAWALS("withdrawals", "Withdrawals", "উইথড্র"),
    TRANSACTIONS("transactions", "Transactions", "লেনদেন"),
    BANNERS("banners", "Banners", "ব্যানার"),
    NOTICES("notices", "Notices", "নোটিশ"),
    RULES("rules", "Rules", "নিয়মাবলী"),
    LEADERBOARD("leaderboard", "Leaderboard", "লিডারবোর্ড"),
    TICKETS("tickets", "Support Tickets", "সাপোর্ট টিকেট"),
    NOTIFICATIONS("notifications", "Notifications", "নোটিফিকেশন"),
    PAYMENT_METHODS("paymentMethods", "Payment Methods", "পেমেন্ট মেথড"),
    ROLES("roles", "Roles & Staff", "রোল ও স্টাফ"),
    SETTINGS("settings", "Settings", "সেটিংস"),
    AUDIT_LOGS("auditLogs", "Audit Logs", "অডিট লগ"),
}

enum class RbacAction(val key: String, val label: String) {
    VIEW("view", "View"),
    CREATE("create", "Create"),
    EDIT("edit", "Edit"),
    DELETE("delete", "Delete"),
    APPROVE("approve", "Approve"),
}

@Keep
@IgnoreExtraProperties
data class ModulePermission(
    val view: Boolean = false,
    val create: Boolean = false,
    val edit: Boolean = false,
    val delete: Boolean = false,
    val approve: Boolean = false,
) {
    fun allows(action: RbacAction): Boolean = when (action) {
        RbacAction.VIEW -> view
        RbacAction.CREATE -> create
        RbacAction.EDIT -> edit
        RbacAction.DELETE -> delete
        RbacAction.APPROVE -> approve
    }

    fun toMap(): Map<String, Boolean> = mapOf(
        "view" to view,
        "create" to create,
        "edit" to edit,
        "delete" to delete,
        "approve" to approve,
    )
}

@Keep
@IgnoreExtraProperties
data class Role(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    @get:PropertyName("isSystem")
    @PropertyName("isSystem")
    val isSystem: Boolean = false,
    val permissions: Map<String, ModulePermission> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun has(module: RbacModule, action: RbacAction): Boolean {
        if (id == "super_admin") return true
        return permissions[module.key]?.allows(action) == true
    }

    fun hasAnyAdminAccess(): Boolean {
        if (id == "super_admin") return true
        return permissions.values.any { it.view || it.create || it.edit || it.delete || it.approve }
    }
}

@Keep
@IgnoreExtraProperties
data class AdminAssignment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val roleId: String = "",
    val roleName: String = "",
    val assignedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val module: String = "",
    val action: String = "",
    val targetId: String = "",
    val summary: String = "",
    val oldValue: String = "",
    val newValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)
