package com.example.data

import com.example.model.ModulePermission
import com.example.model.RbacModule
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object SeedData {
    const val BOOTSTRAP_SUPER_ADMIN_EMAIL = "emonislam79799@gmail.com"

    fun defaultSuperAdminPermissions(): Map<String, Map<String, Boolean>> =
        RbacModule.entries.associate { m ->
            m.key to ModulePermission(view = true, create = true, edit = true, delete = true, approve = true).toMap()
        }

    fun defaultAdminPermissions(): Map<String, Map<String, Boolean>> =
        RbacModule.entries.associate { m ->
            val restricted = m == RbacModule.ROLES || m == RbacModule.AUDIT_LOGS
            val canDelete = m in setOf(
                RbacModule.MATCHES,
                RbacModule.GAMES,
                RbacModule.RESULTS,
                RbacModule.BANNERS,
                RbacModule.NOTICES,
                RbacModule.NOTIFICATIONS,
                RbacModule.RULES
            )
            m.key to ModulePermission(
                view = !restricted || m == RbacModule.AUDIT_LOGS,
                create = !restricted && m != RbacModule.SETTINGS,
                edit = !restricted,
                delete = canDelete,
                approve = m == RbacModule.WALLETS || m == RbacModule.WITHDRAWALS || m == RbacModule.RESULTS,
            ).toMap()
        }

    fun defaultStaffPermissions(): Map<String, Map<String, Boolean>> =
        RbacModule.entries.associate { m ->
            val staffEdit = m in setOf(RbacModule.MATCHES, RbacModule.ROOM_RELEASE, RbacModule.RESULTS, RbacModule.TICKETS)
            val staffView = staffEdit || m in setOf(RbacModule.DASHBOARD, RbacModule.GAMES, RbacModule.RULES, RbacModule.LEADERBOARD)
            m.key to ModulePermission(
                view = staffView,
                create = m == RbacModule.MATCHES || m == RbacModule.RESULTS,
                edit = staffEdit,
                delete = false,
                approve = false,
            ).toMap()
        }

    suspend fun seedIfEmpty(db: FirebaseFirestore, force: Boolean = false) {
        val gamesSnap = db.collection("games").limit(1).get().await()
        if (!force && !gamesSnap.isEmpty) return

        val now = FieldValue.serverTimestamp()
        val batch = db.batch()

        // 1. Default RBAC Roles
        batch.set(
            db.collection("roles").document("super_admin"),
            mapOf(
                "name" to "Super Admin",
                "description" to "Full platform control including RBAC, gateway keys, refunds, and settings",
                "isSystem" to true,
                "permissions" to defaultSuperAdminPermissions(),
                "createdAt" to now,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("roles").document("admin"),
            mapOf(
                "name" to "Admin",
                "description" to "Manage games, matches, results, players, deposits, withdrawals, and content",
                "isSystem" to true,
                "permissions" to defaultAdminPermissions(),
                "createdAt" to now,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("roles").document("staff"),
            mapOf(
                "name" to "Staff",
                "description" to "Create/edit matches, publish room IDs, enter results, and handle support tickets",
                "isSystem" to true,
                "permissions" to defaultStaffPermissions(),
                "createdAt" to now,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("roles").document("player"),
            mapOf(
                "name" to "Player",
                "description" to "Standard esports tournament player",
                "isSystem" to true,
                "permissions" to emptyMap<String, Any>(),
                "createdAt" to now,
                "updatedAt" to now,
            )
        )

        // 2. Games
        val games = listOf(
             Triple("free_fire", "FREE FIRE", "ফ্রি ফায়ার") to Pair("game_freefire", 1L),
             Triple("pubg_mobile", "PUBG MOBILE / BGMI", "পাবজি মোবাইল") to Pair("game_pubg", 2L),
             Triple("efootball", "EFOOTBALL", "ই-ফুটবল") to Pair("game_efootball", 3L),
             Triple("other_custom", "CUSTOM GAMES", "কাস্টম গেমস") to Pair("banner_telegram", 4L),
        )
        games.forEach { (triple, meta) ->
            batch.set(
                db.collection("games").document(triple.first),
                mapOf(
                    "name" to triple.second,
                    "nameBn" to triple.third,
                    "slug" to triple.first,
                    "bannerKey" to meta.first,
                    "sortOrder" to meta.second,
                    "active" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
        }

        // 3. Game Modes
        data class ModeSeed(val id: String, val gameId: String, val name: String, val nameBn: String, val tag: String, val type: String, val bannerKey: String, val order: Long)
        val modes = listOf(
            ModeSeed("ff_br_duo", "free_fire", "BR DUO MATCH", "বিআর ডুও ম্যাচ", "BR", "Duo", "game_freefire", 1L),
            ModeSeed("ff_br_solo", "free_fire", "BR SOLO MATCH", "বিআর সোলো ম্যাচ", "BR", "Solo", "game_freefire", 2L),
            ModeSeed("ff_br_squad", "free_fire", "BR SQUAD SURVIVAL", "বিআর স্কোয়াড", "BR", "Squad", "game_freefire", 3L),
            ModeSeed("ff_lw_head", "free_fire", "LW HEAD HOST", "এলডব্লিউ হেড হোস্ট", "LW", "1v1", "game_freefire", 4L),
            ModeSeed("ff_lone_wolf", "free_fire", "LONE WOLF", "লোন উলফ", "LW", "1v1", "game_freefire", 5L),
            ModeSeed("ff_lost_win", "free_fire", "LOST TO WIN", "লস্ট টু উইন", "LTW", "1v1", "game_freefire", 6L),
            ModeSeed("ff_clash_squad", "free_fire", "CLASH SQUAD", "ক্ল্যাশ স্কোয়াড", "CS", "4v4", "game_freefire", 7L),
            ModeSeed("ff_cs_1v1_2v2", "free_fire", "CS 1v1...2v2", "সিএস ১ভ১...২ভ২", "CS", "2v2", "game_freefire", 8L),
            ModeSeed("ff_special_mode", "free_fire", "EXPO SPECIAL MODE", "এক টাকার স্পেশাল ম্যাচ", "SPECIAL MODE", "Solo", "game_freefire", 9L),
            ModeSeed("ff_free_match", "free_fire", "FREE MATCH", "ফ্রি ম্যাচ গিভঅ্যাওয়ে", "FREE", "Solo", "game_freefire", 10L),
            ModeSeed("pubg_solo", "pubg_mobile", "TPP/FPP SOLO", "টিপিপি/এফপিপি সোলো", "TPP", "Solo", "game_pubg", 11L),
            ModeSeed("pubg_duo", "pubg_mobile", "TPP/FPP DUO", "টিপিপি/এফপিপি ডুও", "TPP", "Duo", "game_pubg", 12L),
            ModeSeed("pubg_squad", "pubg_mobile", "CLASSIC SQUAD", "ক্লাসিক স্কোয়াড", "SQUAD", "Squad", "game_pubg", 13L),
            ModeSeed("pubg_tdm", "pubg_mobile", "TDM WAREHOUSE", "টিডিএম ওয়্যারহাউস", "TDM", "4v4", "game_pubg", 14L),
            ModeSeed("ef_1v1", "efootball", "EFOOTBALL 1V1", "ই-ফুটবল ১ভ১", "1V1", "1v1", "game_efootball", 15L),
            ModeSeed("ef_knockout", "efootball", "KNOCKOUT CUP", "নকআউট টুর্নামেন্ট", "CUP", "1v1", "game_efootball", 16L),
            ModeSeed("other_codm", "other_custom", "CODM / LUDO CUSTOM", "সিওডিএম / লুডু কাস্টম", "CUSTOM", "Squad", "banner_telegram", 17L),
        )
        modes.forEach { m ->
            batch.set(
                db.collection("modes").document(m.id),
                mapOf(
                    "gameId" to m.gameId,
                    "name" to m.name,
                    "nameBn" to m.nameBn,
                    "tag" to m.tag,
                    "bannerKey" to m.bannerKey,
                    "defaultType" to m.type,
                    "sortOrder" to m.order,
                    "active" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
        }

        // 4. Sample Matches
        val baseTime = System.currentTimeMillis() + 1800_000L
        data class MatchSeed(
            val id: String, val num: String, val title: String, val titleBn: String,
            val gameId: String, val gameName: String, val modeId: String, val modeName: String, val tag: String,
            val map: String, val platform: String, val type: String, val offsetMs: Long,
            val fee: Double, val kill: Double, val prize: Double, val maxP: Long, val joined: Long, val ef: Boolean
        )
        val matches = listOf(
            MatchSeed("match_ff_duo_1", "#111621", "DUO TIME II MOBILE II REGULAR II", "ডুও টাইম ।। মোবাইল ।। রেগুলার ।। সবাই ডুও এন্ট্রি করবেন", "free_fire", "FREE FIRE", "ff_br_duo", "BR DUO MATCH", "BR", "Bermuda", "Mobile", "Duo", 0L, 10.0, 6.0, 405.0, 48L, 34L, false),
            MatchSeed("match_ff_solo_1", "#111622", "BERMUDA SOLO RUSH || PER KILL 8 TK", "বারমুডা সোলো রাশ ।। প্রতি কিল ৮ টাকা", "free_fire", "FREE FIRE", "ff_br_solo", "BR SOLO MATCH", "BR", "Bermuda", "Mobile", "Solo", 1800_000L, 15.0, 8.0, 600.0, 48L, 28L, false),
            MatchSeed("match_ff_cs_1", "#111623", "CLASH SQUAD 2V2 PRO BATTLE", "ক্ল্যাশ স্কোয়াড ২ভ২ প্রো ব্যাটল", "free_fire", "FREE FIRE", "ff_cs_1v1_2v2", "CS 1v1...2v2", "CS", "Kalahari", "Mobile", "2v2", 3600_000L, 30.0, 0.0, 110.0, 4L, 2L, false),
            MatchSeed("match_ff_free_1", "#111624", "WEEKEND FREE GIVEAWAY ROOM", "উইকএন্ড ফ্রি গিভঅ্যাওয়ে কাস্টম রুম", "free_fire", "FREE FIRE", "ff_free_match", "FREE MATCH", "FREE", "Purgatory", "Mobile", "Solo", 5400_000L, 0.0, 2.0, 150.0, 48L, 41L, false),
            MatchSeed("match_pubg_squad_1", "#220410", "ERANGEL CLASSIC SQUAD NIGHT", "ইরাঙ্গেল ক্লাসিক স্কোয়াড নাইট", "pubg_mobile", "PUBG MOBILE / BGMI", "pubg_squad", "CLASSIC SQUAD", "SQUAD", "Erangel", "Mobile", "Squad", 7200_000L, 25.0, 10.0, 1800.0, 100L, 64L, false),
            MatchSeed("match_ef_1v1_1", "#330105", "EFOOTBALL DHAKA DERBY 1V1", "ই-ফুটবল ঢাকা ডার্বি ১ভ১", "efootball", "EFOOTBALL", "ef_1v1", "EFOOTBALL 1V1", "1V1", "Online Pitch", "Mobile", "1v1", 2400_000L, 20.0, 0.0, 36.0, 2L, 1L, true),
        )
        matches.forEach { m ->
            val sched = baseTime + m.offsetMs
            batch.set(
                db.collection("matches").document(m.id),
                mapOf(
                    "matchNumber" to m.num,
                    "title" to m.title,
                    "titleBn" to m.titleBn,
                    "gameId" to m.gameId,
                    "gameName" to m.gameName,
                    "modeId" to m.modeId,
                    "modeName" to m.modeName,
                    "modeTag" to m.tag,
                    "mapName" to m.map,
                    "platform" to m.platform,
                    "matchType" to m.type,
                    "scheduledAtMillis" to sched,
                    "durationMinutes" to 30L,
                    "endAtMillis" to (sched + 30 * 60_000L),
                    "entryFee" to m.fee,
                    "perKillReward" to m.kill,
                    "prizePool" to m.prize,
                    "prizeBreakdown" to listOf(
                        mapOf("rank" to 1L, "label" to "1st Booyah", "amount" to (m.prize * 0.45).toInt().toDouble()),
                        mapOf("rank" to 2L, "label" to "2nd Place", "amount" to (m.prize * 0.25).toInt().toDouble()),
                        mapOf("rank" to 3L, "label" to "3rd Place", "amount" to (m.prize * 0.15).toInt().toDouble()),
                    ),
                    "maxPlayers" to m.maxP,
                    "joinedCount" to m.joined,
                    "rulesSummary" to "No emulator/hack. ID level 50+ required. Room ID unlocks 5 minutes before match.",
                    "rulesLink" to "https://t.me/expogamerbd",
                    "status" to "UPCOMING",
                    "roomReleaseMinutesBefore" to 5L,
                    "roomReleased" to false,
                    "eFootball" to m.ef,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                db.collection("matches").document(m.id).collection("roomSecrets").document("credentials"),
                mapOf(
                    "roomId" to "78451290",
                    "roomPassword" to "EXPO26",
                    "released" to false,
                    "unlockAtMillis" to (sched - 300_000L),
                    "updatedAt" to now,
                )
            )
        }

        // 5. Completed Sample Match Result
        batch.set(
            db.collection("results").document("result_111620"),
            mapOf(
                "matchId" to "result_111620",
                "matchNumber" to "#111620",
                "title" to "DUO TIME II MOBILE II REGULAR II সবাই DUO এন্ট্রি করবেন",
                "gameId" to "free_fire",
                "modeId" to "ff_br_duo",
                "modeName" to "BR DUO MATCH",
                "prizePool" to 405.0,
                "perKillReward" to 6.0,
                "entryFee" to 10.0,
                "platform" to "MOBILE",
                "matchType" to "SOLO",
                "mapName" to "Bermuda",
                "totalPlayers" to 47L,
                "podium" to listOf(
                    mapOf("userId" to "u1", "username" to "TUFANIO", "inGameName" to "TUFANIO", "rank" to 1L, "kills" to 3L, "winnings" to 38.0, "isWinner" to true),
                    mapOf("userId" to "u2", "username" to "Asad M1NX", "inGameName" to "Asad M1NX", "rank" to 2L, "kills" to 2L, "winnings" to 37.0, "isWinner" to true),
                    mapOf("userId" to "u3", "username" to "NxTsafat_vai", "inGameName" to "NxTsafat_vai", "rank" to 3L, "kills" to 2L, "winnings" to 37.0, "isWinner" to true),
                ),
                "entries" to listOf(
                    mapOf("userId" to "u1", "username" to "TUFANIO", "inGameName" to "TUFANIO", "rank" to 1L, "kills" to 3L, "winnings" to 38.0, "isWinner" to true),
                    mapOf("userId" to "u2", "username" to "Asad M1NX", "inGameName" to "Asad M1NX", "rank" to 2L, "kills" to 2L, "winnings" to 37.0, "isWinner" to true),
                    mapOf("userId" to "u3", "username" to "NxTsafat_vai", "inGameName" to "NxTsafat_vai", "rank" to 3L, "kills" to 2L, "winnings" to 37.0, "isWinner" to true),
                    mapOf("userId" to "u4", "username" to "Prime cold 7", "inGameName" to "Prime cold 7", "rank" to 4L, "kills" to 3L, "winnings" to 33.0, "isWinner" to false),
                    mapOf("userId" to "u5", "username" to "Sabbir3751", "inGameName" to "Sabbir3751", "rank" to 5L, "kills" to 2L, "winnings" to 12.0, "isWinner" to false),
                ),
                "publishedBy" to "system_seed",
                "publishedAt" to now,
            )
        )

        // 6. Leaderboards (Daily, Weekly, Monthly)
        batch.set(
            db.collection("leaderboards").document("DAILY"),
            mapOf(
                "period" to "DAILY",
                "entries" to listOf(
                    mapOf("userId" to "l1", "username" to "eyasin123459", "avatarUrl" to "", "kills" to 13L, "matches" to 5L, "wonAmount" to 128.0, "rank" to 1L),
                    mapOf("userId" to "l2", "username" to "mimi00", "avatarUrl" to "", "kills" to 17L, "matches" to 6L, "wonAmount" to 102.0, "rank" to 2L),
                    mapOf("userId" to "l3", "username" to "rahim4433", "avatarUrl" to "", "kills" to 11L, "matches" to 4L, "wonAmount" to 86.0, "rank" to 3L),
                    mapOf("userId" to "l4", "username" to "jisanxx8", "avatarUrl" to "", "kills" to 6L, "matches" to 1L, "wonAmount" to 86.0, "rank" to 4L),
                    mapOf("userId" to "l5", "username" to "Sabbir3751", "avatarUrl" to "", "kills" to 6L, "matches" to 1L, "wonAmount" to 86.0, "rank" to 5L),
                    mapOf("userId" to "l6", "username" to "sifatkhan3", "avatarUrl" to "", "kills" to 4L, "matches" to 4L, "wonAmount" to 74.0, "rank" to 6L),
                ),
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("leaderboards").document("WEEKLY"),
            mapOf(
                "period" to "WEEKLY",
                "entries" to listOf(
                    mapOf("userId" to "w1", "username" to "sojib515", "avatarUrl" to "", "kills" to 76L, "matches" to 21L, "wonAmount" to 933.0, "rank" to 1L),
                    mapOf("userId" to "w2", "username" to "rahimvai324", "avatarUrl" to "", "kills" to 68L, "matches" to 19L, "wonAmount" to 898.0, "rank" to 2L),
                    mapOf("userId" to "w3", "username" to "rahim4433", "avatarUrl" to "", "kills" to 61L, "matches" to 16L, "wonAmount" to 746.0, "rank" to 3L),
                    mapOf("userId" to "w4", "username" to "Sabbir3751", "avatarUrl" to "", "kills" to 54L, "matches" to 13L, "wonAmount" to 704.0, "rank" to 4L),
                    mapOf("userId" to "w5", "username" to "yeasinmia621", "avatarUrl" to "", "kills" to 61L, "matches" to 24L, "wonAmount" to 656.0, "rank" to 5L),
                ),
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("leaderboards").document("MONTHLY"),
            mapOf(
                "period" to "MONTHLY",
                "entries" to listOf(
                    mapOf("userId" to "m1", "username" to "hush", "avatarUrl" to "", "kills" to 303L, "matches" to 84L, "wonAmount" to 2901.0, "rank" to 1L),
                    mapOf("userId" to "m2", "username" to "rahim4433", "avatarUrl" to "", "kills" to 215L, "matches" to 62L, "wonAmount" to 2720.0, "rank" to 2L),
                    mapOf("userId" to "m3", "username" to "hasira", "avatarUrl" to "", "kills" to 249L, "matches" to 71L, "wonAmount" to 2594.0, "rank" to 3L),
                    mapOf("userId" to "m4", "username" to "yeasinmia621", "avatarUrl" to "", "kills" to 216L, "matches" to 98L, "wonAmount" to 2416.0, "rank" to 4L),
                ),
                "updatedAt" to now,
            )
        )

        // 7. Payment Methods
        val pms = listOf(
            Triple("bkash", "bKash", "SEND_MONEY") to Triple("01711-000111", "#E2136E", true),
            Triple("nagad", "Nagad", "SEND_MONEY") to Triple("01811-222333", "#F7941D", true),
            Triple("rocket", "Rocket", "SEND_MONEY") to Triple("01911-444555", "#8C3494", true),
            Triple("upay", "Upay", "SEND_MONEY") to Triple("01611-666777", "#005DAA", true),
        )
        pms.forEach { (idNameFlow, numColorWithdraw) ->
            batch.set(
                db.collection("paymentMethods").document(idNameFlow.first),
                mapOf(
                    "name" to idNameFlow.second,
                    "flowType" to idNameFlow.third,
                    "accountNumber" to numColorWithdraw.first,
                    "instructions" to "Send Money to merchant number and submit TrxID for fast approval.",
                    "instructionsBn" to "উপরের নম্বরে Send Money করে সেন্ডার নম্বর এবং TrxID দিন।",
                    "supportsDeposit" to true,
                    "supportsWithdraw" to numColorWithdraw.third,
                    "active" to true,
                    "brandHex" to numColorWithdraw.second,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
        }

        // 8. Banners & Notices
        batch.set(
            db.collection("banners").document("banner_telegram"),
            mapOf(
                "title" to "Join our Telegram for Free Matches!",
                "titleBn" to "ফ্রি ম্যাচ খেলতে চাইলে টেলিগ্রাম চ্যানেলে জয়েন হন",
                "imageKey" to "banner_telegram",
                "actionUrl" to "https://t.me/expogamerbd",
                "buttonText" to "CLICK HERE",
                "buttonTextBn" to "এখানে দেখুন",
                "sortOrder" to 1L,
                "active" to true,
                "createdAt" to now,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("banners").document("banner_efootball"),
            mapOf(
                "title" to "eFootball Dhaka Cup Registration Open",
                "titleBn" to "ই-ফুটবল ঢাকা কাপ রেজিস্ট্রেশন চলছে!",
                "imageKey" to "game_efootball",
                "actionUrl" to "https://t.me/expogamerbd",
                "buttonText" to "CLICK HERE",
                "buttonTextBn" to "এখানে দেখুন",
                "sortOrder" to 2L,
                "active" to true,
                "createdAt" to now,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("notices").document("notice_1"),
            mapOf(
                "textEn" to "Room ID & Password unlock 5 minutes before match start. Join Telegram for instant alerts!",
                "textBn" to "ম্যাচ শুরুর ৫ মিনিট আগে রুম আইডি ও পাসওয়ার্ড পাবেন। যেকোনো প্রয়োজনে টেলিগ্রামে জয়েন করুন এবং এডমিনকে মেসেজ দিন।",
                "active" to true,
                "priority" to 1L,
                "createdAt" to now,
                "updatedAt" to now,
            )
        )

        // 9. Rules
        batch.set(
            db.collection("rules").document("rule_br_duo"),
            mapOf(
                "modeId" to "ff_br_duo",
                "modeName" to "BR DUO MATCH",
                "titleEn" to "BR Duo Classic Match Rules",
                "titleBn" to "বিআর ডুও ক্লাসিক ম্যাচের নিয়মাবলী",
                "contentEn" to "1. No vehicles allowed in match.\n2. Snipers (AWM, M82B, Kar98k, M24) and Double Vector are banned.\n3. Room ID & Password unlock 4-5 minutes prior to match start.\n4. Free Fire ID Level must be 50+ otherwise kicked without refund.\n5. 18+ Fair Play policy applies; screen recording required for kick appeals.",
                "contentBn" to "১. ম্যাচে কোনো গাড়ি চালানো যাবে না — যে গাড়ি চালাবে তাকে পুরস্কার দেওয়া হবে না।\n২. ম্যাচে কোনো প্রকার স্নাইপার (AWM, M82B, Kar98k, M24) এবং ডাবল ভেক্টর চালানো যাবে না।\n৩. ম্যাচ টাইমের ৪-৫ মিনিট আগে পাসওয়ার্ড দেওয়া হবে।\n৪. আপনার ফ্রি ফায়ার আইডি লেভেল ৫০ এর নিচে হলে কাস্টম রুম থেকে কিক করা হবে এবং রিফান্ড দেওয়া হবে না।\n৫. কাস্টম রুমে এডমিন কিক দিলে স্ক্রিন রেকর্ডিং ভিডিও দিতে হবে।",
                "sortOrder" to 1L,
                "active" to true,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("rules").document("rule_br_solo"),
            mapOf(
                "modeId" to "ff_br_solo",
                "modeName" to "BR SOLO MATCH",
                "titleEn" to "BR Solo Survival Rules",
                "titleBn" to "বিআর সোলো সারভাইভাল নিয়মাবলী",
                "contentEn" to "1. Strictly solo play — teaming up or sharing items will result in immediate disqualification.\n2. No vehicles or airstrike items allowed.\n3. Snipers and Double Vector are prohibited.\n4. Player level must be 40+ on Free Fire.\n5. Room ID unlocks 5 minutes before scheduled match start.",
                "contentBn" to "১. একদম সোলো খেলা — কোনো প্রকার টিম-আপ করা যাবে না। টিম-আপ করলে রিফান্ড ছাড়াই ব্যান করা হবে।\n২. ম্যাচে কোনো গাড়ি বা ড্রপ এয়ারস্ট্রাইক চালানো নিষেধ।\n৩. স্নাইপার ও ডাবল ভেক্টর চালানো সম্পূর্ণ নিষেধ।\n৪. ফ্রি ফায়ার একাউন্ট লেভেল ৪০+ হতে হবে।\n৫. ম্যাচ শুরুর ৫ মিনিট আগে রুম আইডি ও পাসওয়ার্ড দেওয়া হবে।",
                "sortOrder" to 2L,
                "active" to true,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("rules").document("rule_cs_clash"),
            mapOf(
                "modeId" to "ff_cs_1v1_2v2",
                "modeName" to "CS 1V1...2V2",
                "titleEn" to "Clash Squad & 1v1 / 2v2 Rules",
                "titleBn" to "সিএস ১ভ১ ও ২ভ২ কাস্টম নিয়মাবলী",
                "contentEn" to "1. Standard Clash Squad custom settings (Limited Ammo: YES, Character Skills: Allowed unless match specifies).\n2. Grenade spamming or roof camping outside boundaries is forbidden.\n3. Disconnections must be reported with video clip within 15 minutes of match finish.\n4. Both players must record full match gameplay.",
                "contentBn" to "১. স্ট্যান্ডার্ড সিএস কাস্টম সেটিংস প্রযোজ্য।\n২. গ্রেনেড স্প্যাম করা বা সীমানার বাইরে ঘরের ছাদে ক্যাম্পিং সম্পূর্ণ নিষিদ্ধ।\n৩. ডিসকানেক্ট বা হ্যাক রিপোর্ট করতে চাইলে ফুল ম্যাচ স্ক্রিন রেকর্ডিং প্রমাণ দিতে হবে।\n৪. ম্যাচ শেষে স্কোরবোর্ডের স্ক্রিনশট আপলোড করুন।",
                "sortOrder" to 3L,
                "active" to true,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("rules").document("rule_pubg_tdm"),
            mapOf(
                "modeId" to "pubg_tdm",
                "modeName" to "TDM WAREHOUSE",
                "titleEn" to "PUBG / BGMI TDM Warehouse Rules",
                "titleBn" to "টিডিএম ওয়্যারহাউস ম্যাচের নিয়মাবলী",
                "contentEn" to "1. M416 / AR only or standard guns — slide allowed, RPG/Grenade launcher strictly banned.\n2. Mobile devices only (No Emulators, No iPad view tools or modified APKs).\n3. Match finishes when one team reaches 40 kills.\n4. Winning team must submit end-game screenshot with player IDs.",
                "contentBn" to "১. M416/AR বা স্ট্যান্ডার্ড গান ব্যবহার করতে হবে। আরপিজি/গ্রেনেড লাউঞ্চার সম্পূর্ণ নিষিদ্ধ।\n২. শুধু মোবাইল খেলোয়াড় — কোনো এমুলেটর বা আইপ্যাড টুল এলাউড নয়।\n৩. ৪০ কিলের ম্যাচ শেষ হলে উইনিং স্কোরবোর্ডের স্ক্রিনশট দিতে হবে।\n৪. ফেক স্ক্রিনশট দিলে একাউন্ট চিরতরে ব্যান হবে।",
                "sortOrder" to 4L,
                "active" to true,
                "updatedAt" to now,
            )
        )
        batch.set(
            db.collection("rules").document("rule_special_mode"),
            mapOf(
                "modeId" to "ff_special_mode",
                "modeName" to "SPECIAL MODE",
                "titleEn" to "1 Taka Special Match & Fair Play",
                "titleBn" to "এক টাকার স্পেশাল ম্যাচ নিয়মাবলী",
                "contentEn" to "1. Entry fee is nominal 1 Tk. Every kill earns cash reward credited directly to winning balance.\n2. All players must use their registered in-game UID.\n3. Emulators, third-party crosshairs, and recoil macros are strictly prohibited.\n4. Prize distribution is completed within 30 minutes of match completion.",
                "contentBn" to "১. মাত্র ১ টাকা এন্ট্রি ফি দিয়ে জয়েন করুন। প্রতি কিলে নগদ টাকা উইনিং ব্যালেন্সে যুক্ত হবে।\n২. নিবন্ধিত গেম ইউআইডি দিয়ে সঠিক সময়ে কাস্টম রুমে প্রবেশ করুন।\n৩. কোনো হ্যাক বা ম্যাক্রো ব্যবহার করলে অ্যাকাউন্ট ব্লক করা হবে।\n৪. ম্যাচ শেষ হওয়ার ৩০ মিনিটের মধ্যে সকল জয়ী খেলোয়াড় টাকা পাবেন।",
                "sortOrder" to 5L,
                "active" to true,
                "updatedAt" to now,
            )
        )

        // 9b. Tutorial Videos
        val tutList = listOf(
            Triple("tut_add_money", "How to Add Money?", "কিভাবে টাকা ডিপোজিট করবেন?") to Pair("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "ADD_MONEY"),
            Triple("tut_room_id", "How to Collect Room ID?", "কিভাবে রুম আইডি ও পাসওয়ার্ড পাবেন?") to Pair("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "ROOM_ID"),
            Triple("tut_join_match", "How to Join a Match?", "কিভাবে ম্যাচে জয়েন করবেন?") to Pair("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "JOIN_MATCH"),
            Triple("tut_withdraw", "How to Withdraw Money?", "কিভাবে টাকা উত্তোলন করবেন?") to Pair("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "WITHDRAW"),
            Triple("tut_score_proof", "How to Submit Match Screenshot & Kills?", "কিভাবে খেলার স্ক্রিনশট ও স্কোর প্রুফ পাঠাবেন?") to Pair("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "PROOF")
        )
        tutList.forEachIndexed { idx, item ->
            batch.set(
                db.collection("tutorials").document(item.first.first),
                mapOf(
                    "titleEn" to item.first.second,
                    "titleBn" to item.first.third,
                    "youtubeUrl" to item.second.first,
                    "category" to item.second.second,
                    "sortOrder" to (idx + 1).toLong(),
                    "active" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
        }

        // 10. Global Settings
        batch.set(
            db.collection("settings").document("app_config"),
            mapOf(
                "appName" to "Expo Gamer",
                "minDeposit" to 10.0,
                "maxDeposit" to 5000.0,
                "minWithdrawal" to 50.0,
                "dailyWithdrawLimitCount" to 1L,
                "commissionPercent" to 10.0,
                "maintenanceMode" to false,
                "forceUpdateVersion" to "1.0.0",
                "latestAppVersion" to "1.0.0",
                "latestVersionCode" to 1L,
                "minimumSupportedVersionCode" to 1L,
                "updateAvailable" to false,
                "forceUpdate" to false,
                "updatePublishedAt" to 0L,
                "appUpdateUrl" to "",
                "updateMessage" to "",
                "telegramUrl" to "https://t.me/expogamerbd",
                "whatsappUrl" to "https://wa.me/8801700000000",
                "messengerUrl" to "https://m.me/expogamerbd",
                "supportPhone" to "+8801700000000",
                "tutorialAddMoneyUrl" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "tutorialRoomIdUrl" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "tutorialJoinMatchUrl" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "updatedAt" to now,
            )
        )

        // 11. Broadcast Welcome Notification
        batch.set(
            db.collection("notifications").document("welcome_notif"),
            mapOf(
                "userId" to "ALL",
                "titleEn" to "Welcome to Expo Gamer!",
                "titleBn" to "এক্সপো গেমারে স্বাগতম!",
                "bodyEn" to "Daily Free Fire, PUBG & eFootball tournaments are live. Deposit via bKash/Nagad & win instant BDT prizes!",
                "bodyBn" to "প্রতিদিনের ফ্রি ফায়ার, পাবজি ও ই-ফুটবল টুর্নামেন্ট লাইভ! বিকাশ/নগদে অ্যাড মানি করে জিতে নিন ক্যাশ পুরস্কার।",
                "type" to "PROMO",
                "createdAt" to now,
            )
        )

        batch.commit().await()
    }
}
