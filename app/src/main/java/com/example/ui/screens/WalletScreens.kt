package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun WalletScreen(
    lang: AppLang,
    wallet: Wallet,
    transactions: List<WalletTransaction>,
    deposits: List<DepositRequest>,
    withdrawals: List<WithdrawalRequest>,
    settings: AppSettings,
    tutorials: List<TutorialVideo> = emptyList(),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onAddMoney: () -> Unit,
    onWithdraw: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    var showAllHistory by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBackHeader(
            title = AppStrings.tr(lang, "My Wallet", "আমার ওয়ালেট"),
            onBack = onBack,
            trailing = {
                AnimatedReloadButton(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                    testTag = "wallet_reload_button"
                )
            }
        )

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Total Cash Card
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            AppStrings.tr(lang, "TOTAL CASH BALANCE", "মোট ক্যাশ ব্যালেন্স"),
                            style = MaterialTheme.typography.labelLarge,
                            color = expo.mutedText
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = formatTk(wallet.totalBalance, lang),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = expo.accentAmber
                        )
                    }
                }
            }

            // Winning Balance + Withdraw & Deposit Cash + Add More
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExpoCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                AppStrings.tr(lang, "Winning Balance", "উইনিং ব্যালেন্স"),
                                style = MaterialTheme.typography.labelMedium,
                                color = expo.mutedText
                            )
                            Text(
                                formatTk(wallet.winningBalance, lang),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = expo.success
                            )
                            Button(
                                onClick = onWithdraw,
                                colors = ButtonDefaults.buttonColors(containerColor = expo.success),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("wallet_withdraw_button")
                            ) {
                                Text(
                                    AppStrings.tr(lang, "WITHDRAW", "উইথড্র"),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    ExpoCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                AppStrings.tr(lang, "Deposit Balance", "ডিপোজিট ব্যালেন্স"),
                                style = MaterialTheme.typography.labelMedium,
                                color = expo.mutedText
                            )
                            Text(
                                formatTk(wallet.depositBalance, lang),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = InfoBlue
                            )
                            Button(
                                onClick = onAddMoney,
                                colors = ButtonDefaults.buttonColors(containerColor = InfoBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("wallet_add_more_button")
                            ) {
                                Text(
                                    AppStrings.tr(lang, "ADD MORE", "টাকা যোগ করুন"),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Transaction History Header
            item {
                ExpoCard(
                    onClick = { showAllHistory = !showAllHistory },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_history_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.History, null, tint = expo.accentAmber)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            AppStrings.tr(lang, "Transaction History", "লেনদেনের ইতিহাস"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (lang == AppLang.BN) AppStrings.toBengaliDigits("${transactions.size}") else "${transactions.size}",
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            if (showAllHistory) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            null,
                            tint = expo.mutedText
                        )
                    }
                }
            }

            // Pending Deposits / Withdrawals
            val pendingDeps = deposits.filter { it.status == "PENDING" }
            val pendingWds = withdrawals.filter { it.status == "PENDING" }
            if (pendingDeps.isNotEmpty() || pendingWds.isNotEmpty()) {
                item {
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                AppStrings.tr(lang, "Pending Requests", "অপেক্ষমান অনুরোধ"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            pendingDeps.forEach { d ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${d.methodName} (${d.invoiceNumber})", style = MaterialTheme.typography.bodySmall)
                                    Text(formatTk(d.amount, lang), color = expo.accentAmber, fontWeight = FontWeight.Bold)
                                }
                            }
                            pendingWds.forEach { w ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${w.methodName} (${w.mobileNumber})", style = MaterialTheme.typography.bodySmall)
                                    Text(formatTk(w.amount, lang), color = expo.success, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Transactions list
            val visibleTx = if (showAllHistory) transactions else transactions.take(5)
            if (visibleTx.isEmpty()) {
                item {
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            AppStrings.tr(lang, "No transactions yet.", "এখনো কোনো লেনদেন নেই।"),
                            color = expo.mutedText,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(visibleTx, key = { it.id }) { tx ->
                    val isCredit = tx.amount >= 0
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = (if (isCredit) expo.success else expo.danger).copy(alpha = 0.15f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isCredit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                        null,
                                        tint = if (isCredit) expo.success else expo.danger,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.type, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(tx.description, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (isCredit) "+" else "") + formatTk(tx.amount, lang),
                                    color = if (isCredit) expo.success else expo.danger,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    "Bal: ${formatTk(tx.balanceAfter, lang)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = expo.mutedText
                                )
                            }
                        }
                    }
                }
            }

            // Tutorial Video Links
            item {
                Text(
                    AppStrings.tr(lang, "How To Tutorials", "সহায়ক ভিডিও টিউটোরিয়াল"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                val activeTutorials = tutorials.filter { it.active }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeTutorials.isNotEmpty()) {
                        activeTutorials.forEach { tut ->
                            TutorialLinkCard(
                                title = if (lang == AppLang.BN) tut.titleBn else tut.titleEn,
                                onClick = { openExternalUrl(context, tut.youtubeUrl) }
                            )
                        }
                    } else {
                        TutorialLinkCard(
                            title = AppStrings.tr(lang, "How to Add Money?", "কিভাবে টাকা অ্যাড করবেন?"),
                            onClick = { openExternalUrl(context, settings.tutorialAddMoneyUrl) }
                        )
                        TutorialLinkCard(
                            title = AppStrings.tr(lang, "How to Collect Room ID?", "কিভাবে রুম আইডি সংগ্রহ করবেন?"),
                            onClick = { openExternalUrl(context, settings.tutorialRoomIdUrl) }
                        )
                        TutorialLinkCard(
                            title = AppStrings.tr(lang, "How to Join a Match?", "কিভাবে ম্যাচে জয়েন করবেন?"),
                            onClick = { openExternalUrl(context, settings.tutorialJoinMatchUrl) }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun TutorialLinkCard(title: String, onClick: () -> Unit) {
    val expo = LocalExpoColors.current
    ExpoCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.PlayCircleFilled, null, tint = expo.danger, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = expo.mutedText)
        }
    }
}

@Composable
fun AddMoneyScreen(
    lang: AppLang,
    user: UserProfile?,
    paymentMethods: List<PaymentMethod>,
    settings: AppSettings,
    isBusy: Boolean,
    onSubmitDeposit: (invoice: String, amount: Double, method: PaymentMethod, sender: String, trxId: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current

    var step by remember { mutableIntStateOf(1) }
    var amountText by remember { mutableStateOf("100") }
    var selectedMethod by remember { mutableStateOf<PaymentMethod?>(null) }
    var senderNumber by remember { mutableStateOf(user?.mobile ?: "") }
    var trxId by remember { mutableStateOf("") }
    var senderErr by remember { mutableStateOf<String?>(null) }
    var trxErr by remember { mutableStateOf<String?>(null) }
    var amountErr by remember { mutableStateOf<String?>(null) }

    val invoiceNumber = remember {
        val stamp = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
        "INV$stamp${(100..999).random()}"
    }

    val activeDepositMethods = remember(paymentMethods) {
        val raw = paymentMethods.filter { it.active && it.supportsDeposit }.ifEmpty {
            listOf(
                PaymentMethod("bkash", "bKash", "SEND_MONEY", "01711-000111", brandHex = "#E2136E"),
                PaymentMethod("nagad", "Nagad", "SEND_MONEY", "01811-222333", brandHex = "#F7941D"),
                PaymentMethod("rocket", "Rocket", "SEND_MONEY", "01911-444555", brandHex = "#8C3494"),
                PaymentMethod("upay", "Upay", "SEND_MONEY", "01611-666777", brandHex = "#005DAA"),
            )
        }
        raw.map { method ->
            if (method.flowType == "GATEWAY" && !method.instructions.contains("[GATEWAY_MODE]")) {
                method.copy(
                    flowType = "SEND_MONEY",
                    instructions = if (method.instructions.contains("Gateway", ignoreCase = true) || method.instructions.isBlank()) {
                        "Send Money to the number above, then enter your sender number and TrxID."
                    } else method.instructions,
                    instructionsBn = if (method.instructionsBn.contains("গেটওয়ে") || method.instructionsBn.isBlank()) {
                        "উপরের নম্বরে Send Money করে সেন্ডার নম্বর এবং TrxID দিন।"
                    } else method.instructionsBn
                )
            } else {
                method
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopBackHeader(
            title = AppStrings.tr(lang, "Payment", "পেমেন্ট"),
            onBack = { if (step > 1) step -= 1 else onBack() }
        )

        // 3-Step Indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StepPill(1, AppStrings.tr(lang, "1 Amount", "১ পরিমাণ"), step == 1, step > 1)
            HorizontalDivider(modifier = Modifier.weight(1f).padding(horizontal = 6.dp), color = expo.cardBorder)
            StepPill(2, AppStrings.tr(lang, "2 Method", "২ মেথড"), step == 2, step > 2)
            HorizontalDivider(modifier = Modifier.weight(1f).padding(horizontal = 6.dp), color = expo.cardBorder)
            StepPill(3, AppStrings.tr(lang, "3 Payment", "৩ পেমেন্ট"), step == 3, false)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (step) {
                1 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(expo.invoiceGradient)
                            .border(1.dp, expo.cardBorder, RoundedCornerShape(22.dp))
                            .padding(20.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                AppStrings.tr(lang, "How much do you want to add?", "কত টাকা যোগ করবেন?"),
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = {
                                    amountText = it.filter { ch -> ch.isDigit() }.take(5)
                                    amountErr = null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.displaySmall.copy(
                                    color = expo.accentAmber,
                                    textAlign = TextAlign.Center
                                ),
                                placeholder = { Text("0", color = Color.White.copy(alpha = 0.4f)) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = expo.accentAmber,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .width(200.dp)
                                    .testTag("add_money_amount_input")
                            )
                            Text(
                                AppStrings.tr(
                                    lang,
                                    "Min ${formatTk(settings.minDeposit, lang)} • Max ${formatTk(settings.maxDeposit, lang)}",
                                    "সর্বনিম্ন ${formatTk(settings.minDeposit, lang)} • সর্বোচ্চ ${formatTk(settings.maxDeposit, lang)}"
                                ),
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.bodySmall
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(100, 200, 500, 1000).forEach { chip ->
                                    val chipLabel = if (lang == AppLang.BN) "৳${AppStrings.toBengaliDigits(chip.toString())}" else "৳$chip"
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (amountText == chip.toString()) expo.accentAmber else Color.White.copy(alpha = 0.1f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clickable { amountText = chip.toString(); amountErr = null }
                                            .testTag("quick_amount_$chip")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                chipLabel,
                                                color = if (amountText == chip.toString()) NavyDeep else Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (amountErr != null) {
                                Text(amountErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall)
                            }

                            GradientCtaButton(
                                text = AppStrings.tr(lang, "View Payment Methods", "পেমেন্ট মেথড দেখুন"),
                                testTag = "add_money_next_step_button",
                                onClick = {
                                    val amt = amountText.toDoubleOrNull() ?: 0.0
                                    if (amt < settings.minDeposit || amt > settings.maxDeposit) {
                                        amountErr = "Amount must be between ${formatTk(settings.minDeposit, lang)} and ${formatTk(settings.maxDeposit, lang)}"
                                    } else {
                                        amountErr = null
                                        step = 2
                                    }
                                }
                            )
                        }
                    }
                }

                2 -> {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    // Invoice Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(expo.invoiceGradient)
                            .border(1.dp, expo.cardBorder, RoundedCornerShape(20.dp))
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = expo.accentAmber, modifier = Modifier.size(42.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            (user?.username?.firstOrNull() ?: 'E').uppercase(),
                                            color = NavyDeep,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(user?.username ?: "Gamer", color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(
                                        AppStrings.tr(lang, "Deposit Amount", "ডিপোজিটের পরিমাণ"),
                                        color = Color.White.copy(alpha = 0.7f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Text(
                                formatTk(amt, lang),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = expo.accentAmber
                            )
                            Text("Invoice: $invoiceNumber", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    TextButton(
                        onClick = { step = 1 },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            AppStrings.tr(lang, "Change Amount", "পরিমাণ পরিবর্তন করুন"),
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        "Mobile Banking",
                        color = expo.accentAmber,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider(color = expo.accentAmber, thickness = 2.dp, modifier = Modifier.width(120.dp))

                    activeDepositMethods.chunked(2).forEach { rowMethods ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowMethods.forEach { method ->
                                val brandColor = when (method.id.lowercase()) {
                                    "bkash" -> BkashPink
                                    "nagad" -> NagadOrange
                                    "rocket" -> RocketPurple
                                    else -> UpayBlue
                                }
                                ExpoCard(
                                    onClick = {
                                        selectedMethod = method
                                        senderErr = null
                                        trxErr = null
                                        step = 3
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("payment_method_${method.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = brandColor,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    method.name.take(2).uppercase(),
                                                    color = Color.White,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                        Text(method.name, fontWeight = FontWeight.Bold)
                                        val isGw = method.flowType == "GATEWAY"
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isGw) expo.success.copy(alpha = 0.16f) else expo.inputBg,
                                            border = BorderStroke(1.dp, if (isGw) expo.success else expo.cardBorder)
                                        ) {
                                            Text(
                                                text = if (isGw) "• Gateway" else "Send Money",
                                                color = if (isGw) expo.success else expo.mutedText,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowMethods.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = expo.success.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, expo.success.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.VerifiedUser, null, tint = expo.success, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                AppStrings.tr(lang, "Secure & Instant Payment Gateway", "সুরক্ষিত ও তাৎক্ষণিক পেমেন্ট গেটওয়ে"),
                                color = expo.success,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                3 -> {
                    val method = selectedMethod ?: activeDepositMethods.first()
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "${method.name} (${method.flowType})",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            Text("Invoice: $invoiceNumber • Amount: ${formatTk(amt, lang)}", fontWeight = FontWeight.SemiBold)

                            if (method.flowType == "SEND_MONEY") {
                                Surface(
                                    color = expo.inputBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Merchant / Personal Number", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                            Text(method.accountNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                        }
                                        IconButton(onClick = { copyToClipboard(context, method.name, method.accountNumber) }) {
                                            Icon(Icons.Filled.ContentCopy, "Copy Number", tint = expo.accentAmber)
                                        }
                                    }
                                }
                                Text(
                                    if (lang == AppLang.BN) method.instructionsBn else method.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = expo.mutedText
                                )
                                Column {
                                    OutlinedTextField(
                                        value = senderNumber,
                                        onValueChange = {
                                            val filtered = it.filter { ch -> ch.isDigit() }.take(11)
                                            senderNumber = filtered
                                            senderErr = if (filtered.length == 11) null else "Must be 11-digit sender mobile"
                                        },
                                        label = { Text(AppStrings.tr(lang, "Sender Mobile Number (01XXXXXXXXX)", "প্রেরকের মোবাইল নম্বর")) },
                                        singleLine = true,
                                        isError = senderErr != null,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier.fillMaxWidth().testTag("deposit_sender_input")
                                    )
                                    if (senderErr != null) {
                                        Text(senderErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall)
                                    }
                                }

                                Column {
                                    OutlinedTextField(
                                        value = trxId,
                                        onValueChange = {
                                            val filtered = it.trim().uppercase()
                                            trxId = filtered
                                            trxErr = if (filtered.length >= 4) null else "Enter valid TrxID"
                                        },
                                        label = { Text(AppStrings.tr(lang, "Transaction ID (TrxID)", "ট্রানজেকশন আইডি (TrxID)")) },
                                        singleLine = true,
                                        isError = trxErr != null,
                                        modifier = Modifier.fillMaxWidth().testTag("deposit_trx_input")
                                    )
                                    if (trxErr != null) {
                                        Text(trxErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            } else {
                                Text(
                                    AppStrings.tr(
                                        lang,
                                        "Gateway invoice will be registered for automatic webhook / admin verification.",
                                        "গেটওয়ে ইনভয়েস স্বয়ংক্রিয় ওয়েবহুক / অ্যাডমিন ভেরিফিকেশনের জন্য সাবমিট হবে।"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = expo.mutedText
                                )
                            }

                            GradientCtaButton(
                                text = if (isBusy) "Submitting..." else AppStrings.tr(lang, "Confirm & Submit Payment", "পেমেন্ট নিশ্চিত করুন"),
                                enabled = !isBusy,
                                isLoading = isBusy,
                                testTag = "deposit_submit_button",
                                onClick = {
                                    if (method.flowType == "SEND_MONEY") {
                                        var valid = true
                                        if (!AppStrings.isValidBdMobile(senderNumber)) {
                                            senderErr = "Enter valid 11-digit BD mobile (013..019)"
                                            valid = false
                                        }
                                        if (trxId.trim().length < 4) {
                                            trxErr = "Enter valid transaction TrxID"
                                            valid = false
                                        }
                                        if (!valid) return@GradientCtaButton
                                    }
                                    onSubmitDeposit(invoiceNumber, amt, method, senderNumber, trxId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPill(number: Int, label: String, active: Boolean, completed: Boolean) {
    val expo = LocalExpoColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = when {
            active -> expo.accentAmber
            completed -> expo.accentAmber.copy(alpha = 0.25f)
            else -> expo.cardBg
        },
        border = BorderStroke(1.dp, if (active || completed) expo.accentAmber else expo.cardBorder)
    ) {
        Text(
            text = label,
            color = if (active) NavyDeep else if (completed) expo.accentAmber else expo.mutedText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun WithdrawScreen(
    lang: AppLang,
    wallet: Wallet,
    withdrawals: List<WithdrawalRequest>,
    paymentMethods: List<PaymentMethod>,
    settings: AppSettings,
    isBusy: Boolean,
    onRequestWithdraw: (methodName: String, mobile: String, amount: Double) -> Unit,
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    val todayStart = System.currentTimeMillis() - 86_400_000L
    val usedToday = withdrawals.count { (it.createdAt?.toDate()?.time ?: 0L) >= todayStart && it.status != "REJECTED" }
    val remainingToday = (settings.dailyWithdrawLimitCount - usedToday).coerceAtLeast(0L)

    val methods = remember(paymentMethods) {
        paymentMethods.filter { it.active && it.supportsWithdraw }.map { it.name }.ifEmpty {
            listOf("bKash", "Nagad", "Rocket", "Upay")
        }
    }
    var selectedMethod by remember(methods) { mutableStateOf(methods.first()) }
    var mobile by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mobileErr by remember { mutableStateOf<String?>(null) }
    var amountErr by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopBackHeader(
            title = AppStrings.tr(lang, "Withdraw Money", "টাকা উত্তোলন"),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            AppStrings.tr(lang, "Available Winning Balance", "উইথড্রযোগ্য ব্যালেন্স"),
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText
                        )
                        Text(
                            formatTk(wallet.winningBalance, lang),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = expo.success
                        )
                    }
                    Icon(Icons.Filled.AccountBalanceWallet, null, tint = expo.success, modifier = Modifier.size(34.dp))
                }
            }

            // Today's Withdraw Limit Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(expo.withdrawLimitGradient)
                    .border(1.dp, expo.success.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        AppStrings.tr(lang, "Today's Withdraw Limit", "আজকের উইথড্র লিমিট"),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Remaining", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                            Text(if (lang == AppLang.BN) AppStrings.toBengaliDigits("$remainingToday") else "$remainingToday", color = expo.accentAmber, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        }
                        Column {
                            Text("Used", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                            Text(if (lang == AppLang.BN) AppStrings.toBengaliDigits("$usedToday") else "$usedToday", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Column {
                            Text("Per Day", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                            Text(if (lang == AppLang.BN) AppStrings.toBengaliDigits("${settings.dailyWithdrawLimitCount}") else "${settings.dailyWithdrawLimitCount}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Column {
                            Text("Min Amount", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                            Text(formatTk(settings.minWithdrawal, lang), color = expo.success, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }

            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        AppStrings.tr(lang, "Select Payment Method", "পেমেন্ট মেথড নির্বাচন করুন"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        methods.forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                label = { Text(method) }
                            )
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = {
                                val filtered = it.filter { ch -> ch.isDigit() }.take(11)
                                mobile = filtered
                                mobileErr = when {
                                    filtered.isEmpty() -> null
                                    filtered.length < 11 -> "Enter 11-digit mobile number"
                                    !AppStrings.isValidBdMobile(filtered) -> "Must be a valid BD number (013..019)"
                                    else -> null
                                }
                            },
                            label = { Text(AppStrings.tr(lang, "Receiver Mobile Number", "রিসিভার মোবাইল নম্বর")) },
                            singleLine = true,
                            isError = mobileErr != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth().testTag("withdraw_mobile_input")
                        )
                        if (mobileErr != null) {
                            Text(mobileErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { raw ->
                                val filtered = buildString {
                                    var seenDot = false
                                    raw.forEach { ch ->
                                        if (ch.isDigit()) append(ch)
                                        else if (ch == '.' && !seenDot) {
                                            seenDot = true
                                            append(ch)
                                        }
                                    }
                                }
                                amountText = filtered
                                val amt = filtered.toDoubleOrNull() ?: 0.0
                                amountErr = when {
                                    filtered.isEmpty() -> null
                                    !amt.isFinite() || amt < settings.minWithdrawal -> "Minimum withdrawal is ${formatTk(settings.minWithdrawal, lang)}"
                                    amt > wallet.winningBalance -> "Amount exceeds winning balance"
                                    else -> null
                                }
                            },
                            label = { Text(AppStrings.tr(lang, "Amount (BDT)", "টাকার পরিমাণ")) },
                            singleLine = true,
                            isError = amountErr != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input")
                        )
                        if (amountErr != null) {
                            Text(amountErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                        }
                    }

                    GradientCtaButton(
                        text = if (isBusy) "Processing..." else AppStrings.tr(lang, "Request Withdrawal", "উইথড্র রিকোয়েস্ট করুন"),
                        enabled = !isBusy && remainingToday > 0,
                        isLoading = isBusy,
                        disabledReason = if (remainingToday <= 0) "Daily withdrawal limit reached for today" else null,
                        testTag = "withdraw_submit_button",
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            var valid = true
                            if (!AppStrings.isValidBdMobile(mobile)) {
                                mobileErr = "Enter valid 11-digit BD mobile"
                                valid = false
                            }
                            if (amt < settings.minWithdrawal) {
                                amountErr = "Minimum withdrawal is ${formatTk(settings.minWithdrawal, lang)}"
                                valid = false
                            }
                            if (amt > wallet.winningBalance) {
                                amountErr = "Insufficient winning balance"
                                valid = false
                            }
                            if (!valid) return@GradientCtaButton
                            onRequestWithdraw(selectedMethod, mobile, amt)
                        }
                    )
                }
            }

            if (withdrawals.isNotEmpty()) {
                Text(AppStrings.tr(lang, "Withdrawal History", "উইথড্র হিস্ট্রি"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                withdrawals.take(10).forEach { w ->
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${w.methodName} • ${w.mobileNumber}", fontWeight = FontWeight.Bold)
                                if (w.adminNote.isNotBlank()) {
                                    Text(w.adminNote, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatTk(w.amount, lang), fontWeight = FontWeight.ExtraBold, color = expo.accentAmber)
                                Text(
                                    w.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (w.status) {
                                        "PAID", "APPROVED" -> expo.success
                                        "REJECTED" -> expo.danger
                                        else -> expo.accentAmber
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
