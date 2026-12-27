@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.model.*
import com.example.ui.components.ExpoCard
import com.example.ui.components.formatTk
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep

@Composable
fun AdminReportsTab(
    lang: AppLang,
    activeRole: Role,
    deposits: List<DepositRequest>,
    withdrawals: List<WithdrawalRequest>,
    matches: List<TournamentMatch>,
    auditLogs: List<AuditLog>,
    onReviewDeposit: (DepositRequest, Boolean, String) -> Unit,
    onReviewWithdrawal: (WithdrawalRequest, String, String) -> Unit,
) {
    val expo = LocalExpoColors.current
    val canViewDeposits = activeRole.has(RbacModule.WALLETS, RbacAction.VIEW)
    val canViewWithdrawals = activeRole.has(RbacModule.WITHDRAWALS, RbacAction.VIEW)
    val canViewHistory = activeRole.has(RbacModule.AUDIT_LOGS, RbacAction.VIEW) ||
        activeRole.has(RbacModule.MATCHES, RbacAction.VIEW)

    val availableTabs = remember(canViewDeposits, canViewWithdrawals, canViewHistory) {
        buildList {
            if (canViewDeposits || canViewWithdrawals) add(ReportSubTab.HISAB)
            if (canViewDeposits) add(ReportSubTab.SEND_MONEY)
            if (canViewWithdrawals) add(ReportSubTab.WITHDRAW)
            if (canViewHistory) {
                add(ReportSubTab.MATCH_END)
                add(ReportSubTab.ROOM_DELETE)
            }
        }.ifEmpty { listOf(ReportSubTab.HISAB) }
    }

    var selectedTab by remember(availableTabs) { mutableStateOf(availableTabs.first()) }
    var dateFilter by remember { mutableStateOf(ReportDateFilter.ALL) }
    var customDayKey by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var depositStatusFilter by remember { mutableStateOf("ALL") }
    var withdrawStatusFilter by remember { mutableStateOf("ALL") }

    var rejectDepositTarget by remember { mutableStateOf<DepositRequest?>(null) }
    var rejectWithdrawTarget by remember { mutableStateOf<WithdrawalRequest?>(null) }

    val matchEndRecords = remember(auditLogs, matches) {
        AdminReportsHelper.buildMatchEndRecords(auditLogs, matches)
    }
    val roomDeleteRecords = remember(auditLogs) {
        AdminReportsHelper.buildRoomDeleteRecords(auditLogs)
    }

    val hisab = remember(deposits, withdrawals, matchEndRecords, roomDeleteRecords, dateFilter, customDayKey, searchQuery) {
        AdminReportsHelper.computeHisabReport(
            deposits = deposits,
            withdrawals = withdrawals,
            matchEnds = matchEndRecords,
            roomDeletes = roomDeleteRecords,
            dateFilter = dateFilter,
            customDayKey = customDayKey,
            searchQuery = searchQuery,
        )
    }

    val filteredDeposits = remember(deposits, dateFilter, customDayKey, searchQuery, depositStatusFilter) {
        val q = searchQuery.trim().lowercase()
        deposits.filter { dep ->
            AdminReportsHelper.matchesDateFilter(AdminReportsHelper.depositTimestampMillis(dep), dateFilter, customDayKey) &&
                (depositStatusFilter == "ALL" || dep.status.equals(depositStatusFilter, ignoreCase = true)) &&
                (q.isBlank() ||
                    dep.username.lowercase().contains(q) ||
                    dep.methodName.lowercase().contains(q) ||
                    dep.senderNumber.lowercase().contains(q) ||
                    dep.trxId.lowercase().contains(q) ||
                    dep.invoiceNumber.lowercase().contains(q))
        }
    }
    val depositGroups = remember(filteredDeposits) {
        AdminReportsHelper.groupByDate(
            items = filteredDeposits,
            timestampSelector = { AdminReportsHelper.depositTimestampMillis(it) },
            amountSelector = { it.amount }
        )
    }

    val filteredWithdrawals = remember(withdrawals, dateFilter, customDayKey, searchQuery, withdrawStatusFilter) {
        val q = searchQuery.trim().lowercase()
        withdrawals.filter { wd ->
            val statusMatches = when (withdrawStatusFilter) {
                "ALL" -> true
                "PAID" -> AdminReportsHelper.isPaidWithdrawal(wd)
                else -> wd.status.equals(withdrawStatusFilter, ignoreCase = true)
            }
            AdminReportsHelper.matchesDateFilter(AdminReportsHelper.withdrawalTimestampMillis(wd), dateFilter, customDayKey) &&
                statusMatches &&
                (q.isBlank() ||
                    wd.username.lowercase().contains(q) ||
                    wd.methodName.lowercase().contains(q) ||
                    wd.mobileNumber.lowercase().contains(q) ||
                    wd.adminNote.lowercase().contains(q))
        }
    }
    val withdrawalGroups = remember(filteredWithdrawals) {
        AdminReportsHelper.groupByDate(
            items = filteredWithdrawals,
            timestampSelector = { AdminReportsHelper.withdrawalTimestampMillis(it) },
            amountSelector = { it.amount }
        )
    }

    val filteredMatchEnds = remember(matchEndRecords, dateFilter, customDayKey, searchQuery) {
        val q = searchQuery.trim().lowercase()
        matchEndRecords.filter { rec ->
            AdminReportsHelper.matchesDateFilter(rec.timestampMillis, dateFilter, customDayKey) &&
                (q.isBlank() ||
                    rec.matchNumber.lowercase().contains(q) ||
                    rec.title.lowercase().contains(q) ||
                    rec.details.lowercase().contains(q) ||
                    rec.actorEmail.lowercase().contains(q))
        }
    }
    val matchEndGroups = remember(filteredMatchEnds) {
        AdminReportsHelper.groupByDate(items = filteredMatchEnds, timestampSelector = { it.timestampMillis })
    }

    val filteredRoomDeletes = remember(roomDeleteRecords, dateFilter, customDayKey, searchQuery) {
        val q = searchQuery.trim().lowercase()
        roomDeleteRecords.filter { rec ->
            AdminReportsHelper.matchesDateFilter(rec.timestampMillis, dateFilter, customDayKey) &&
                (q.isBlank() ||
                    rec.matchNumber.lowercase().contains(q) ||
                    rec.roomTitle.lowercase().contains(q) ||
                    rec.summary.lowercase().contains(q) ||
                    rec.actorEmail.lowercase().contains(q))
        }
    }
    val roomDeleteGroups = remember(filteredRoomDeletes) {
        AdminReportsHelper.groupByDate(items = filteredRoomDeletes, timestampSelector = { it.timestampMillis })
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-tabs row
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(availableTabs) { tab ->
                val countBadge = when (tab) {
                    ReportSubTab.HISAB -> "${hisab.dailyRows.size}d"
                    ReportSubTab.SEND_MONEY -> "${filteredDeposits.size}"
                    ReportSubTab.WITHDRAW -> "${filteredWithdrawals.size}"
                    ReportSubTab.MATCH_END -> "${filteredMatchEnds.size}"
                    ReportSubTab.ROOM_DELETE -> "${filteredRoomDeletes.size}"
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = {
                        Text(
                            text = "${AppStrings.tr(lang, tab.labelEn, tab.labelBn)} ($countBadge)",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.testTag("reports_subtab_${tab.name}")
                )
            }
        }

        // Date-wise filter bar
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(ReportDateFilter.entries) { filter ->
                val isSelected = dateFilter == filter
                val labelText = if (filter == ReportDateFilter.CUSTOM_DAY && !customDayKey.isNullOrBlank()) {
                    AdminReportsHelper.formatDisplayDateFromDayKey(customDayKey!!)
                } else {
                    AppStrings.tr(lang, filter.labelEn, filter.labelBn)
                }
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (filter == ReportDateFilter.CUSTOM_DAY) {
                            showDatePicker = true
                        } else {
                            dateFilter = filter
                        }
                    },
                    leadingIcon = if (filter == ReportDateFilter.CUSTOM_DAY) {
                        { Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick Date", modifier = Modifier.size(16.dp)) }
                    } else null,
                    label = { Text(labelText, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("reports_date_${filter.name}")
                )
            }
        }

        // Search box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    AppStrings.tr(
                        lang,
                        "Search user, number, TrxID, match # or admin...",
                        "ইউজার, নম্বর, TrxID, ম্যাচ # বা অ্যাডমিন খুঁজুন..."
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("reports_search_input")
        )

        // Sub-tab status filters (when in Send Money or Withdraw)
        if (selectedTab == ReportSubTab.SEND_MONEY) {
            StatusFilterRow(
                options = listOf("ALL", "APPROVED", "PENDING", "REJECTED"),
                selected = depositStatusFilter,
                onSelect = { depositStatusFilter = it },
                summaryText = "${filteredDeposits.size} ${AppStrings.tr(lang, "entries", "টি")} • ${formatTk(filteredDeposits.sumOf { it.amount }, lang)}"
            )
        } else if (selectedTab == ReportSubTab.WITHDRAW) {
            StatusFilterRow(
                options = listOf("ALL", "PAID", "PENDING", "REJECTED"),
                selected = withdrawStatusFilter,
                onSelect = { withdrawStatusFilter = it },
                summaryText = "${filteredWithdrawals.size} ${AppStrings.tr(lang, "entries", "টি")} • ${formatTk(filteredWithdrawals.sumOf { it.amount }, lang)}"
            )
        }

        // Main scrollable report content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                ReportSubTab.HISAB -> {
                    item {
                        HisabHeroCard(
                            lang = lang,
                            hisab = hisab,
                            onJumpTab = { selectedTab = it }
                        )
                    }
                    if (hisab.methodBreakdown.isNotEmpty()) {
                        item {
                            MethodBreakdownCard(lang = lang, rows = hisab.methodBreakdown)
                        }
                    }
                    item {
                        Text(
                            text = AppStrings.tr(
                                lang,
                                "Date-Wise Total Hisab (${hisab.dailyRows.size} Days)",
                                "তারিখ অনুযায়ী টোটাল হিসাব (${hisab.dailyRows.size} দিন)"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = expo.accentAmber
                        )
                    }
                    if (hisab.dailyRows.isEmpty()) {
                        item { ReportEmptyCard(AppStrings.tr(lang, "No financial or match records for this date range.", "এই তারিখে কোনো হিসাব পাওয়া যায়নি।")) }
                    } else {
                        items(hisab.dailyRows, key = { it.dayKey }) { day ->
                            DailyHisabCard(
                                lang = lang,
                                row = day,
                                onSelectDay = {
                                    customDayKey = day.dayKey
                                    dateFilter = ReportDateFilter.CUSTOM_DAY
                                }
                            )
                        }
                    }
                }

                ReportSubTab.SEND_MONEY -> {
                    if (depositGroups.isEmpty()) {
                        item { ReportEmptyCard(AppStrings.tr(lang, "No send money records found for this filter.", "কোনো সেন্ড মানি রেকর্ড পাওয়া যায়নি।")) }
                    } else {
                        depositGroups.forEach { group ->
                            item(key = "dep_hdr_${group.dayKey}") {
                                DateGroupHeader(
                                    dateText = group.displayDate,
                                    countText = "${group.items.size} Send Money",
                                    amountText = formatTk(group.totalAmount, lang),
                                    accent = expo.success
                                )
                            }
                            items(group.items, key = { it.id }) { dep ->
                                SendMoneyReportCard(
                                    lang = lang,
                                    dep = dep,
                                    canApprove = activeRole.has(RbacModule.WALLETS, RbacAction.APPROVE),
                                    onApprove = { onReviewDeposit(dep, true, "Verified by staff") },
                                    onReject = { rejectDepositTarget = dep }
                                )
                            }
                        }
                    }
                }

                ReportSubTab.WITHDRAW -> {
                    if (withdrawalGroups.isEmpty()) {
                        item { ReportEmptyCard(AppStrings.tr(lang, "No withdraw records found for this filter.", "কোনো উইথড্র রেকর্ড পাওয়া যায়নি।")) }
                    } else {
                        withdrawalGroups.forEach { group ->
                            item(key = "wd_hdr_${group.dayKey}") {
                                DateGroupHeader(
                                    dateText = group.displayDate,
                                    countText = "${group.items.size} Withdraw",
                                    amountText = formatTk(group.totalAmount, lang),
                                    accent = InfoBlue
                                )
                            }
                            items(group.items, key = { it.id }) { wd ->
                                WithdrawReportCard(
                                    lang = lang,
                                    wd = wd,
                                    canApprove = activeRole.has(RbacModule.WITHDRAWALS, RbacAction.APPROVE),
                                    onMarkPaid = { onReviewWithdrawal(wd, "PAID", "Sent via ${wd.methodName}") },
                                    onReject = { rejectWithdrawTarget = wd }
                                )
                            }
                        }
                    }
                }

                ReportSubTab.MATCH_END -> {
                    item {
                        ReportCountBanner(
                            icon = Icons.Filled.Flag,
                            title = AppStrings.tr(lang, "Match End History", "ম্যাচ এন্ড হিস্ট্রি"),
                            subtitle = "${filteredMatchEnds.size} ${AppStrings.tr(lang, "ended matches", "টি ম্যাচ শেষ হয়েছে")}",
                            accent = expo.success
                        )
                    }
                    if (matchEndGroups.isEmpty()) {
                        item { ReportEmptyCard(AppStrings.tr(lang, "No ended matches found for this date range.", "এই তারিখে কোনো ম্যাচ এন্ড হিস্ট্রি নেই।")) }
                    } else {
                        matchEndGroups.forEach { group ->
                            item(key = "end_hdr_${group.dayKey}") {
                                DateGroupHeader(
                                    dateText = group.displayDate,
                                    countText = "${group.items.size} Ended",
                                    amountText = "",
                                    accent = expo.success
                                )
                            }
                            items(group.items, key = { it.id }) { rec ->
                                MatchEndHistoryCard(lang = lang, record = rec)
                            }
                        }
                    }
                }

                ReportSubTab.ROOM_DELETE -> {
                    item {
                        ReportCountBanner(
                            icon = Icons.Filled.DeleteSweep,
                            title = AppStrings.tr(lang, "Room Delete History", "রুম ডিলিট হিস্ট্রি"),
                            subtitle = "${filteredRoomDeletes.size} ${AppStrings.tr(lang, "deleted rooms", "টি রুম ডিলিট করা হয়েছে")}",
                            accent = expo.danger
                        )
                    }
                    if (roomDeleteGroups.isEmpty()) {
                        item { ReportEmptyCard(AppStrings.tr(lang, "No deleted rooms found for this date range.", "এই তারিখে কোনো রুম ডিলিট হিস্ট্রি নেই।")) }
                    } else {
                        roomDeleteGroups.forEach { group ->
                            item(key = "del_hdr_${group.dayKey}") {
                                DateGroupHeader(
                                    dateText = group.displayDate,
                                    countText = "${group.items.size} Deleted",
                                    amountText = "",
                                    accent = expo.danger
                                )
                            }
                            items(group.items, key = { it.id }) { rec ->
                                RoomDeleteHistoryCard(record = rec)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            customDayKey = AdminReportsHelper.utcPickerMillisToDayKey(utcMillis)
                            dateFilter = ReportDateFilter.CUSTOM_DAY
                        }
                        showDatePicker = false
                    }
                ) { Text("Select", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    rejectDepositTarget?.let { dep ->
        ReportRejectDialog(
            title = "Reject Send Money (${dep.invoiceNumber})",
            onDismiss = { rejectDepositTarget = null },
            onConfirm = { reason ->
                onReviewDeposit(dep, false, reason)
                rejectDepositTarget = null
            }
        )
    }

    rejectWithdrawTarget?.let { wd ->
        ReportRejectDialog(
            title = "Reject & Refund Withdraw (${wd.username})",
            onDismiss = { rejectWithdrawTarget = null },
            onConfirm = { reason ->
                onReviewWithdrawal(wd, "REJECTED", reason)
                rejectWithdrawTarget = null
            }
        )
    }
}

@Composable
private fun StatusFilterRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    summaryText: String
) {
    val expo = LocalExpoColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(options) { status ->
                FilterChip(
                    selected = selected == status,
                    onClick = { onSelect(status) },
                    label = { Text(status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                )
            }
        }
        Text(
            text = summaryText,
            style = MaterialTheme.typography.labelMedium,
            color = expo.accentAmber,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun HisabHeroCard(
    lang: AppLang,
    hisab: HisabReport,
    onJumpTab: (ReportSubTab) -> Unit
) {
    val expo = LocalExpoColors.current
    val netColor = if (hisab.netHisab >= 0) expo.success else expo.danger
    val netPrefix = if (hisab.netHisab >= 0) "+" else "-"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(expo.cardBg, expo.accentAmber.copy(alpha = 0.14f), InfoBlue.copy(alpha = 0.12f))
                )
            )
            .border(1.dp, expo.accentAmber.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = AppStrings.tr(lang, "TOTAL NET HISAB (CASH IN − OUT)", "টোটাল নেট হিসাব (আয় − ব্যয়)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = expo.mutedText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$netPrefix${formatTk(kotlin.math.abs(hisab.netHisab), lang)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = netColor
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = netColor.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Assessment,
                        contentDescription = "Total Hisab",
                        tint = netColor,
                        modifier = Modifier.padding(10.dp).size(26.dp)
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HisabMiniStat(
                    label = AppStrings.tr(lang, "Send Money (Approved)", "সেন্ড মানি (অ্যাপ্রুভড)"),
                    amount = "+${formatTk(hisab.approvedDepositTotal, lang)}",
                    sub = "${hisab.approvedDepositCount} OK • ${hisab.pendingDepositCount} Pending",
                    color = expo.success,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpTab(ReportSubTab.SEND_MONEY) }
                )
                HisabMiniStat(
                    label = AppStrings.tr(lang, "Withdraw (Paid)", "উইথড্র (পেইড)"),
                    amount = "-${formatTk(hisab.paidWithdrawTotal, lang)}",
                    sub = "${hisab.paidWithdrawCount} Paid • ${hisab.pendingWithdrawCount} Pending",
                    color = InfoBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpTab(ReportSubTab.WITHDRAW) }
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HisabMiniStat(
                    label = AppStrings.tr(lang, "Pending Queue", "পেন্ডিং হিসাব"),
                    amount = formatTk(hisab.pendingDepositTotal + hisab.pendingWithdrawTotal, lang),
                    sub = "In: ${formatTk(hisab.pendingDepositTotal, lang)} | Out: ${formatTk(hisab.pendingWithdrawTotal, lang)}",
                    color = expo.accentAmber,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpTab(ReportSubTab.SEND_MONEY) }
                )
                HisabMiniStat(
                    label = AppStrings.tr(lang, "Match & Room History", "ম্যাচ ও রুম হিস্ট্রি"),
                    amount = "${hisab.matchEndCount} / ${hisab.roomDeleteCount}",
                    sub = "Ended: ${hisab.matchEndCount} • Deleted: ${hisab.roomDeleteCount}",
                    color = expo.danger,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpTab(ReportSubTab.MATCH_END) }
                )
            }
        }
    }
}

@Composable
private fun HisabMiniStat(
    label: String,
    amount: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = expo.cardBg.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = expo.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(amount, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = expo.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MethodBreakdownCard(lang: AppLang, rows: List<MethodHisabRow>) {
    val expo = LocalExpoColors.current
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = AppStrings.tr(lang, "Payment Method Hisab", "পেমেন্ট মেথড অনুযায়ী হিসাব"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            rows.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(m.methodName, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        "+${formatTk(m.depositApprovedTotal, lang)} (${m.depositCount})",
                        color = expo.success,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "-${formatTk(m.withdrawPaidTotal, lang)} (${m.withdrawCount})",
                        color = InfoBlue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyHisabCard(
    lang: AppLang,
    row: DailyHisabRow,
    onSelectDay: () -> Unit
) {
    val expo = LocalExpoColors.current
    val netColor = if (row.netHisab >= 0) expo.success else expo.danger
    val prefix = if (row.netHisab >= 0) "+" else "-"
    ExpoCard(modifier = Modifier.fillMaxWidth(), onClick = onSelectDay) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(16.dp))
                    Text(row.displayDate, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "Net $prefix${formatTk(kotlin.math.abs(row.netHisab), lang)}",
                    color = netColor,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Send Money: +${formatTk(row.depositApprovedTotal, lang)} (${row.depositApprovedCount} ok, ${row.depositPendingCount} pend)",
                    style = MaterialTheme.typography.bodySmall,
                    color = expo.success
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Withdraw: -${formatTk(row.withdrawPaidTotal, lang)} (${row.withdrawPaidCount} paid, ${row.withdrawPendingCount} pend)",
                    style = MaterialTheme.typography.bodySmall,
                    color = InfoBlue
                )
            }
            if (row.matchEndCount > 0 || row.roomDeleteCount > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (row.matchEndCount > 0) {
                        Text("Ended Matches: ${row.matchEndCount}", style = MaterialTheme.typography.labelSmall, color = expo.accentAmber, fontWeight = FontWeight.SemiBold)
                    }
                    if (row.roomDeleteCount > 0) {
                        Text("Deleted Rooms: ${row.roomDeleteCount}", style = MaterialTheme.typography.labelSmall, color = expo.danger, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateGroupHeader(dateText: String, countText: String, amountText: String, accent: Color) {
    val expo = LocalExpoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.2f)) {
                Text(
                    dateText,
                    color = accent,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(countText, style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
        }
        if (amountText.isNotBlank()) {
            Text(amountText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
private fun SendMoneyReportCard(
    lang: AppLang,
    dep: DepositRequest,
    canApprove: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val expo = LocalExpoColors.current
    val ts = AdminReportsHelper.depositTimestampMillis(dep)
    val statusColor = when (dep.status.uppercase()) {
        "APPROVED" -> expo.success
        "REJECTED" -> expo.danger
        else -> expo.accentAmber
    }
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${dep.username} • ${dep.methodName}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatTk(dep.amount, lang), color = expo.success, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                "Invoice: ${dep.invoiceNumber.ifBlank { "-" }} • TrxID: ${dep.trxId.ifBlank { dep.flowType }} • From: ${dep.senderNumber.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                color = expo.mutedText
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(AdminReportsHelper.formatFullDateTime(ts), style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.16f)) {
                    Text(dep.status, color = statusColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
            if (dep.status.equals("PENDING", ignoreCase = true) && canApprove) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = expo.success),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Approve", color = Color.White) }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Reject", color = expo.danger) }
                }
            }
        }
    }
}

@Composable
private fun WithdrawReportCard(
    lang: AppLang,
    wd: WithdrawalRequest,
    canApprove: Boolean,
    onMarkPaid: () -> Unit,
    onReject: () -> Unit
) {
    val expo = LocalExpoColors.current
    val ts = AdminReportsHelper.withdrawalTimestampMillis(wd)
    val statusColor = when {
        AdminReportsHelper.isPaidWithdrawal(wd) -> InfoBlue
        wd.status.equals("REJECTED", ignoreCase = true) -> expo.danger
        else -> expo.accentAmber
    }
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${wd.username} • ${wd.methodName}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatTk(wd.amount, lang), color = InfoBlue, fontWeight = FontWeight.ExtraBold)
            }
            Text("Pay To: ${wd.mobileNumber.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
            if (wd.adminNote.isNotBlank()) {
                Text("Note: ${wd.adminNote}", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(AdminReportsHelper.formatFullDateTime(ts), style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.16f)) {
                    Text(wd.status, color = statusColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
            if (wd.status in listOf("PENDING", "APPROVED") && canApprove) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Button(
                        onClick = onMarkPaid,
                        colors = ButtonDefaults.buttonColors(containerColor = expo.success),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Mark Paid", color = Color.White) }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Reject & Refund", color = expo.danger) }
                }
            }
        }
    }
}

@Composable
private fun MatchEndHistoryCard(lang: AppLang, record: MatchEndRecord) {
    val expo = LocalExpoColors.current
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${record.matchNumber} • ${record.title}",
                    fontWeight = FontWeight.Bold,
                    color = expo.accentAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = RoundedCornerShape(50), color = expo.success.copy(alpha = 0.16f)) {
                    Text(record.statusLabel, color = expo.success, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
            Text(record.details, style = MaterialTheme.typography.bodySmall)
            if (record.joinedCount > 0L || record.prizePool > 0.0) {
                Text(
                    "Players: ${record.joinedCount} • Prize: ${formatTk(record.prizePool, lang)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expo.accentAmber
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("By ${record.actorEmail} (${record.actorRole})", style = MaterialTheme.typography.labelSmall, color = expo.mutedText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(AdminReportsHelper.formatTimeOnly(record.timestampMillis), style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
            }
        }
    }
}

@Composable
private fun RoomDeleteHistoryCard(record: RoomDeleteRecord) {
    val expo = LocalExpoColors.current
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${record.matchNumber} • ${record.roomTitle}",
                    fontWeight = FontWeight.Bold,
                    color = expo.danger,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = RoundedCornerShape(50), color = expo.danger.copy(alpha = 0.16f)) {
                    Text("DELETED", color = expo.danger, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
            Text(record.summary, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("By ${record.actorEmail} (${record.actorRole}) • Players: ${record.participantsText}", style = MaterialTheme.typography.labelSmall, color = expo.mutedText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(AdminReportsHelper.formatTimeOnly(record.timestampMillis), style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
            }
        }
    }
}

@Composable
private fun ReportCountBanner(icon: ImageVector, title: String, subtitle: String, accent: Color) {
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.16f)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(8.dp).size(22.dp))
            }
            Column {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = LocalExpoColors.current.mutedText)
            }
        }
    }
}

@Composable
private fun ReportEmptyCard(message: String) {
    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.EventBusy, contentDescription = null, tint = LocalExpoColors.current.mutedText, modifier = Modifier.size(32.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = LocalExpoColors.current.mutedText)
        }
    }
}

@Composable
private fun ReportRejectDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val expo = LocalExpoColors.current
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Rejection Note") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.ifBlank { "Invalid request" }) },
                colors = ButtonDefaults.buttonColors(containerColor = expo.danger)
            ) { Text("Reject", color = Color.White) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
