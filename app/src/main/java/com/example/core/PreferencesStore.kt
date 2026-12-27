package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "expo_gamer_prefs")

enum class AppLang { EN, BN }

data class GameIdentity(
    val inGameName: String = "",
    val inGameUid: String = "",
    val idType: String = "UID", // "UID" or "GAME_ID"
)

data class PlayerCredentialAccount(
    val username: String = "",
    val email: String = "",
    val mobile: String = "",
    val passwordHash: String = "",
    val linkedUid: String = "",
)

data class PendingRegistration(
    val username: String = "",
    val email: String = "",
    val mobile: String = "",
)

data class LocalMatchNotification(
    val id: String = "",
    val matchId: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val bodyEn: String = "",
    val bodyBn: String = "",
    val type: String = "ROOM_RELEASED",
    val createdAtMillis: Long = 0L,
)

data class UserPreferences(
    val darkTheme: Boolean = true,
    val language: AppLang = AppLang.BN,
    val rememberMe: Boolean = true,
    val lastUsername: String = "",
    val pendingRegistration: PendingRegistration? = null,
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE = stringPreferencesKey("language")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val LAST_USERNAME = stringPreferencesKey("last_username")
        val PLAYER_ACCOUNTS = stringPreferencesKey("player_accounts_v1")
        val PENDING_REG = stringPreferencesKey("pending_registration_v1")
        fun gameIdentities(userId: String) = stringPreferencesKey("game_identities_$userId")
        fun localAvatar(userId: String) = stringPreferencesKey("local_avatar_$userId")
        fun seenNotifs(userId: String) = stringSetPreferencesKey("seen_notifs_$userId")
        fun alertedMatchKeys(userId: String) = stringSetPreferencesKey("alerted_match_keys_$userId")
        fun localNotifs(userId: String) = stringPreferencesKey("local_notifs_$userId")
        fun dismissedPopupNotice(userId: String) = stringPreferencesKey("dismissed_popup_notice_$userId")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val langRaw = prefs[Keys.LANGUAGE] ?: AppLang.BN.name
        UserPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            language = enumValues<AppLang>().firstOrNull { it.name == langRaw } ?: AppLang.BN,
            rememberMe = prefs[Keys.REMEMBER_ME] ?: true,
            lastUsername = prefs[Keys.LAST_USERNAME] ?: "",
            pendingRegistration = prefs[Keys.PENDING_REG]?.let(::parsePendingRegistration),
        )
    }

    val savedAccounts: Flow<List<PlayerCredentialAccount>> = context.dataStore.data.map { prefs ->
        prefs[Keys.PLAYER_ACCOUNTS]?.let(::parseAccounts) ?: emptyList()
    }

    fun observeGameIdentities(userId: String): Flow<Map<String, GameIdentity>> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.gameIdentities(userId)] ?: return@map emptyMap()
            parseGameIdentities(raw)
        }

    fun observeLocalAvatar(userId: String): Flow<String> =
        context.dataStore.data.map { prefs ->
            prefs[Keys.localAvatar(userId)] ?: ""
        }

    suspend fun saveLocalAvatar(userId: String, uri: String) {
        if (userId.isBlank()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.localAvatar(userId)] = uri.trim()
        }
    }

    fun observeSeenNotificationIds(userId: String): Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            prefs[Keys.seenNotifs(userId)] ?: emptySet()
        }

    suspend fun markNotificationsSeen(userId: String, ids: Collection<String>) {
        if (userId.isBlank() || ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.seenNotifs(userId)] ?: emptySet()
            prefs[Keys.seenNotifs(userId)] = (current + ids).toList().takeLast(200).toSet()
        }
    }

    fun observeDismissedPopupNoticeKey(userId: String): Flow<String> =
        context.dataStore.data.map { prefs ->
            prefs[Keys.dismissedPopupNotice(userId)] ?: ""
        }

    suspend fun dismissPopupNotice(userId: String, noticeKey: String) {
        if (userId.isBlank() || noticeKey.isBlank()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.dismissedPopupNotice(userId)] = noticeKey
        }
    }

    fun observeAlertedMatchKeys(userId: String): Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            prefs[Keys.alertedMatchKeys(userId)] ?: emptySet()
        }

    suspend fun markMatchAlerted(userId: String, key: String) {
        if (userId.isBlank() || key.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.alertedMatchKeys(userId)] ?: emptySet()
            prefs[Keys.alertedMatchKeys(userId)] = (current + key).toList().takeLast(200).toSet()
        }
    }

    fun observeLocalNotifications(userId: String): Flow<List<LocalMatchNotification>> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[Keys.localNotifs(userId)] ?: return@map emptyList()
            parseLocalNotifications(raw).sortedByDescending { it.createdAtMillis }
        }

    suspend fun addLocalNotification(userId: String, item: LocalMatchNotification) {
        if (userId.isBlank() || item.id.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.localNotifs(userId)]?.let(::parseLocalNotifications) ?: emptyList()
            if (current.any { it.id == item.id }) return@edit
            val updated = (listOf(item) + current).take(50)
            prefs[Keys.localNotifs(userId)] = encodeLocalNotifications(updated)
        }
    }

    suspend fun recordMatchNotificationIfNew(
        userId: String,
        alertKey: String,
        item: LocalMatchNotification
    ): Boolean {
        if (userId.isBlank() || alertKey.isBlank() || item.id.isBlank()) return false
        var inserted = false
        context.dataStore.edit { prefs ->
            val alerted = prefs[Keys.alertedMatchKeys(userId)] ?: emptySet()
            if (alertKey in alerted) return@edit
            val current = prefs[Keys.localNotifs(userId)]?.let(::parseLocalNotifications) ?: emptyList()
            if (current.none { it.id == item.id }) {
                val updated = (listOf(item) + current).take(50)
                prefs[Keys.localNotifs(userId)] = encodeLocalNotifications(updated)
            }
            prefs[Keys.alertedMatchKeys(userId)] = (alerted + alertKey).toList().takeLast(200).toSet()
            inserted = true
        }
        return inserted
    }

    suspend fun saveGameIdentity(userId: String, gameId: String, identity: GameIdentity) {
        if (userId.isBlank() || gameId.isBlank()) return
        val normalizedGameId = normalizeGameKey(gameId)
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.gameIdentities(userId)]?.let(::parseGameIdentities)?.toMutableMap()
                ?: mutableMapOf()
            existing[normalizedGameId] = identity.copy(
                inGameName = identity.inGameName.trim(),
                inGameUid = identity.inGameUid.trim(),
            )
            prefs[Keys.gameIdentities(userId)] = encodeGameIdentities(existing)
        }
    }

    suspend fun savePlayerAccountAndPending(account: PlayerCredentialAccount) {
        val cleanUser = account.username.trim()
        val cleanEmail = account.email.trim()
        val cleanMobile = account.mobile.trim()
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.PLAYER_ACCOUNTS]?.let(::parseAccounts) ?: emptyList())
                .filterNot {
                    it.username.equals(cleanUser, ignoreCase = true) ||
                        (cleanEmail.isNotBlank() && it.email.equals(cleanEmail, ignoreCase = true))
                }
            val updated = current + account.copy(
                username = cleanUser,
                email = cleanEmail,
                mobile = cleanMobile,
            )
            prefs[Keys.PLAYER_ACCOUNTS] = encodeAccounts(updated)
            prefs[Keys.LAST_USERNAME] = cleanUser
            prefs[Keys.PENDING_REG] = encodePendingRegistration(
                PendingRegistration(cleanUser, cleanEmail, cleanMobile)
            )
        }
    }

    suspend fun bindPendingRegistrationToUid(uid: String) {
        if (uid.isBlank()) return
        context.dataStore.edit { prefs ->
            val pending = prefs[Keys.PENDING_REG]?.let(::parsePendingRegistration)
            if (pending != null) {
                val accounts = (prefs[Keys.PLAYER_ACCOUNTS]?.let(::parseAccounts) ?: emptyList())
                    .map { acc ->
                        if (acc.username.equals(pending.username, ignoreCase = true)) {
                            acc.copy(linkedUid = uid)
                        } else acc
                    }
                prefs[Keys.PLAYER_ACCOUNTS] = encodeAccounts(accounts)
            }
            prefs.remove(Keys.PENDING_REG)
        }
    }

    suspend fun setLastUsername(username: String) {
        context.dataStore.edit { it[Keys.LAST_USERNAME] = username.trim() }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLanguage(lang: AppLang) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang.name }
    }

    suspend fun setRememberMe(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMEMBER_ME] = enabled }
    }

    companion object {
        fun normalizeGameKey(gameIdOrName: String): String =
            gameIdOrName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

        private fun parseLocalNotifications(raw: String): List<LocalMatchNotification> = try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) {
                        add(
                            LocalMatchNotification(
                                id = id,
                                matchId = obj.optString("matchId", ""),
                                titleEn = obj.optString("titleEn", ""),
                                titleBn = obj.optString("titleBn", ""),
                                bodyEn = obj.optString("bodyEn", ""),
                                bodyBn = obj.optString("bodyBn", ""),
                                type = obj.optString("type", "ROOM_RELEASED"),
                                createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }

        private fun encodeLocalNotifications(list: List<LocalMatchNotification>): String {
            val arr = JSONArray()
            list.forEach { n ->
                arr.put(
                    JSONObject().apply {
                        put("id", n.id)
                        put("matchId", n.matchId)
                        put("titleEn", n.titleEn)
                        put("titleBn", n.titleBn)
                        put("bodyEn", n.bodyEn)
                        put("bodyBn", n.bodyBn)
                        put("type", n.type)
                        put("createdAtMillis", n.createdAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        private fun parsePendingRegistration(raw: String): PendingRegistration? = try {
            val obj = JSONObject(raw)
            val uname = obj.optString("username", "")
            if (uname.isBlank()) null
            else PendingRegistration(
                username = uname,
                email = obj.optString("email", ""),
                mobile = obj.optString("mobile", ""),
            )
        } catch (_: Exception) {
            null
        }

        private fun encodePendingRegistration(pending: PendingRegistration): String =
            JSONObject().apply {
                put("username", pending.username)
                put("email", pending.email)
                put("mobile", pending.mobile)
            }.toString()

        private fun parseAccounts(raw: String): List<PlayerCredentialAccount> = try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val uname = item.optString("username", "")
                    val hash = item.optString("passwordHash", "")
                    if (uname.isNotBlank() && hash.isNotBlank()) {
                        add(
                            PlayerCredentialAccount(
                                username = uname,
                                email = item.optString("email", ""),
                                mobile = item.optString("mobile", ""),
                                passwordHash = hash,
                                linkedUid = item.optString("linkedUid", ""),
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }

        private fun encodeAccounts(accounts: List<PlayerCredentialAccount>): String {
            val arr = JSONArray()
            accounts.forEach { acc ->
                arr.put(
                    JSONObject().apply {
                        put("username", acc.username)
                        put("email", acc.email)
                        put("mobile", acc.mobile)
                        put("passwordHash", acc.passwordHash)
                        put("linkedUid", acc.linkedUid)
                    }
                )
            }
            return arr.toString()
        }

        private fun parseGameIdentities(raw: String): Map<String, GameIdentity> {
            return try {
                val obj = JSONObject(raw)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val item = obj.optJSONObject(k) ?: continue
                        put(
                            k,
                            GameIdentity(
                                inGameName = item.optString("inGameName", ""),
                                inGameUid = item.optString("inGameUid", ""),
                                idType = item.optString("idType", "UID").ifBlank { "UID" },
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyMap()
            }
        }

        private fun encodeGameIdentities(map: Map<String, GameIdentity>): String {
            val root = JSONObject()
            map.forEach { (gameKey, value) ->
                val item = JSONObject().apply {
                    put("inGameName", value.inGameName)
                    put("inGameUid", value.inGameUid)
                    put("idType", value.idType)
                }
                root.put(gameKey, item)
            }
            return root.toString()
        }
    }
}
