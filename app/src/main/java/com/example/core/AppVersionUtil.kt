package com.example.core

import com.example.model.Game
import com.example.model.GameMode
import com.example.model.MatchResult
import com.example.model.TournamentMatch

object AppVersionUtil {
    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split('.').map { segment ->
            val digits = segment.takeWhile { it.isDigit() }
            digits.toIntOrNull() ?: 0
        }
    }

    fun compareSemVer(currentVersion: String, targetVersion: String): Int {
        val a = parseVersionParts(currentVersion)
        val b = parseVersionParts(targetVersion)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isForceUpdateRequired(currentVersion: String, forceUpdateVersion: String): Boolean {
        val target = forceUpdateVersion.trim()
        if (target.isBlank()) return false
        return compareSemVer(currentVersion, target) < 0
    }

    fun isUpdateAvailable(currentVersion: String, latestVersion: String): Boolean {
        val target = latestVersion.trim()
        if (target.isBlank()) return false
        return compareSemVer(currentVersion, target) < 0
    }

    fun isUpdateAvailableForBuild(
        currentVersionName: String,
        currentVersionCode: Int,
        latestVersionName: String,
        latestVersionCode: Long
    ): Boolean {
        val newerByCode = latestVersionCode > 0L && currentVersionCode.toLong() < latestVersionCode
        val newerByName = isUpdateAvailable(currentVersionName, latestVersionName)
        return newerByCode || newerByName
    }

    fun isForceUpdateRequiredForBuild(
        currentVersionName: String,
        currentVersionCode: Int,
        latestVersionName: String,
        latestVersionCode: Long,
        forceUpdateVersionName: String,
        minimumSupportedVersionCode: Long,
        forceUpdateFlag: Boolean
    ): Boolean {
        val belowMinCode = minimumSupportedVersionCode > 0L && currentVersionCode.toLong() < minimumSupportedVersionCode
        val belowMinName = isForceUpdateRequired(currentVersionName, forceUpdateVersionName)
        val forcedNewer = forceUpdateFlag && isUpdateAvailableForBuild(
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
            latestVersionName = latestVersionName,
            latestVersionCode = latestVersionCode
        )
        return belowMinCode || belowMinName || forcedNewer
    }

    fun buildUpdateDismissKey(
        latestVersionName: String,
        latestVersionCode: Long,
        updatePublishedAt: Long
    ): String = "${latestVersionName.trim()}_${latestVersionCode}_$updatePublishedAt"

    fun normalizeAppUpdateUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.any { it.isWhitespace() }) return ""
        val schemeMatch = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):").find(trimmed)
        val candidate = if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            if (scheme != "http" && scheme != "https") return ""
            if (!trimmed.substring(scheme.length).startsWith("://")) return ""
            scheme + trimmed.substring(scheme.length)
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = java.net.URI(candidate)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank() && host.contains('.')) {
                uri.toASCIIString()
            } else {
                ""
            }
        }.getOrDefault("")
    }

    fun isValidAppUpdateUrl(raw: String): Boolean = normalizeAppUpdateUrl(raw).isNotBlank()

    fun isUsableImageUrl(
        raw: String?,
        localFileChecker: (String) -> Boolean = { false }
    ): Boolean {
        val url = raw?.trim().orEmpty()
        if (url.isBlank()) return false
        if (url.startsWith("data:image", ignoreCase = true) && url.contains(",")) return true
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) return true
        if (url.startsWith("file://", ignoreCase = true)) return localFileChecker(url)
        return false
    }

    fun resolveMatchBanner(
        match: TournamentMatch?,
        games: List<Game>,
        modes: List<GameMode>,
        localFileChecker: (String) -> Boolean = { false }
    ): Pair<String, String> {
        if (match == null) return "" to "game_freefire"
        val mode = modes.firstOrNull { it.id == match.modeId }
        val game = games.firstOrNull { it.id == match.gameId }
        val url = listOf(match.bannerUrl, mode?.bannerUrl, game?.bannerUrl)
            .firstOrNull { isUsableImageUrl(it, localFileChecker) }
            ?.trim()
            .orEmpty()
        val key = listOf(mode?.bannerKey, game?.bannerKey, match.gameId)
            .firstOrNull { !it.isNullOrBlank() }
            ?: "game_freefire"
        return url to key
    }

    fun resolveResultBanner(
        result: MatchResult,
        games: List<Game>,
        modes: List<GameMode>,
        matches: List<TournamentMatch> = emptyList(),
        localFileChecker: (String) -> Boolean = { false }
    ): Pair<String, String> {
        val match = matches.firstOrNull { it.id == result.matchId }
        val mode = modes.firstOrNull { it.id == result.modeId }
        val game = games.firstOrNull { it.id == result.gameId }
        val url = listOf(match?.bannerUrl, mode?.bannerUrl, game?.bannerUrl)
            .firstOrNull { isUsableImageUrl(it, localFileChecker) }
            ?.trim()
            .orEmpty()
        val key = listOf(mode?.bannerKey, game?.bannerKey, result.gameId)
            .firstOrNull { !it.isNullOrBlank() }
            ?: "game_freefire"
        return url to key
    }
}
