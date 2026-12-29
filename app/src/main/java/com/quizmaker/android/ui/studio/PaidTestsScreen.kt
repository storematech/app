package com.quizmaker.android.ui.studio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.repository.*
import com.quizmaker.android.ui.common.FeatureBar
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

@Composable
internal fun PaidTestsScreen(
    createdQuizId: String?, onQuizHandled: () -> Unit, onCreateQuiz: () -> Unit,
    onCreateWithAi: () -> Unit, onOpenPricing: () -> Unit, back: () -> Unit,
    viewModel: TeachingToolsViewModel = hiltViewModel()
) {
    val repo = viewModel.repository
    val task = rememberStudioTask()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var previewFrom by rememberSaveable { mutableIntStateOf(2) }
    var id by rememberSaveable { mutableStateOf(studioId()) }
    var title by rememberSaveable { mutableStateOf("") }
    var business by rememberSaveable { mutableStateOf("") }
    var gst by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var template by rememberSaveable { mutableStateOf("Traditional") }
    var certificate by rememberSaveable { mutableStateOf(false) }
    var profileApplied by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var paid by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var quizzes by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var published by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var paymentText by rememberSaveable { mutableStateOf("{}") }
    val payment = remember(paymentText) { studioJson.parseToJsonElement(paymentText) as JsonObject }
    var editSeries by rememberSaveable { mutableStateOf("") }
    var editPayment by rememberSaveable { mutableStateOf("{}") }
    var reviews by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All tests") }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    var showReviews by rememberSaveable { mutableStateOf(false) }
    val drafts = remember(context) { context.getSharedPreferences("paid-test-drafts", android.content.Context.MODE_PRIVATE) }
    var draftOwner by remember { mutableStateOf("") }
    val paise = price.toBigDecimalOrNull()?.movePointRight(2)?.let { runCatching { it.intValueExact() }.getOrNull() }
    val valid = title.isNotBlank() && business.isNotBlank() && (paise ?: 0) >= 100 && paid.isNotEmpty()
    val link = "${BuildConfig.SHARE_BASE_URL}/quiz/tests/$id"
    fun load() = task.run {

        val profile = repo.testPublisher()
        quizzes = repo.testQuizzes()
        published = repo.publishedTests()
        if (!profileApplied) {
            business = profile?.text("business_name").orEmpty().ifBlank { profile?.text("name").orEmpty() }
            gst = profile?.text("gst_number").orEmpty()
            phone = profile?.text("letterhead_phone").orEmpty()
            profileApplied = true
        }
        draftOwner = repo.testDraftOwner()
        val draft = drafts.getString(draftOwner, null)?.let {
            runCatching { studioJson.parseToJsonElement(it) as JsonObject }.getOrNull()
        }
        if (draft != null && step != 5 && published.none { it.text("id") == draft.text("id") }) {
            id = draft.text("id")
            paymentText = draft.child("payment").toString()
            title = draft.text("title")
            business = draft.text("business")
            gst = draft.text("gst")
            price = draft.text("price")
            phone = draft.text("phone").ifBlank { if ("phone" in draft) "" else phone }
            template = draft.text("template").ifBlank { "Traditional" }
            certificate = draft.flag("certificate")
            val available = quizzes.map { it.text("id") }.toSet()
            chosen = ArrayList(draft.items("entries").map { it.text("id") }.filter { it in available })
            paid = ArrayList(draft.items("entries").filter { it.flag("paid") }.map { it.text("id") }.filter { it in available })
        }
        loaded = true
        reviews = repo.paymentReviews()
    }
    LaunchedEffect(Unit) { load() }
    LaunchedEffect(loaded, createdQuizId) {
        val newId = createdQuizId ?: return@LaunchedEffect
        if (loaded) {
            if (quizzes.any { it.text("id") == newId }) {
                chosen = ArrayList((chosen + newId).distinct())
                paid = ArrayList((paid + newId).distinct())
                query = ""
            }
            onQuizHandled()
        }
    }
    LaunchedEffect(loaded, id, title, business, gst, phone, template, price, certificate, chosen, paid, paymentText, step) {
        if (loaded && step in 1..5) {
            val entries = JsonArray(chosen.map { fields("id" to it).with("paid", it in paid) })
            val draft = fields("id" to id, "title" to title, "business" to business, "gst" to gst, "price" to price)
                .with("payment", payment).with("phone", phone).with("template", template).with("certificate", certificate).with("entries", entries)
            drafts.edit().putString(draftOwner, draft.toString()).apply()
        }
    }
    val previous: () -> Unit = {
        if (!task.busy) when (step) {
            0 -> back()
            5 -> step = previewFrom
            6 -> back()
            else -> step--
        }
    }
    BackHandler(step > 0, previous)
    val heading = listOf("Launch paid test", "Choose quizzes", "Series offer", "Publisher details", "Payment", "Learner preview", "Test link")[step]
    StudioScreen(heading, previous, task, customBar = {
        FeatureBar(heading, previous) {
            if (step in 1..4) TextButton(onClick = { previewFrom = step; step = 5 }) { Text("Preview") }
        }
    }) {
        if (!loaded && !task.busy) OutlinedButton(onClick = ::load) { Text("Retry loading tests") }
        if (step in 1..5) com.quizmaker.android.ui.quizcreate.StepIndicator(step - 1,
            labels = listOf("Quizzes", "Offer", "Publisher", "Payment", "Review"))
        when (step) {
            0 -> {
                if (loaded && published.isEmpty()) Surface(color = Color(0xFFE8EFFF), contentColor = Color(0xFF142F55), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("YunoLMS · Paid tests", style = MaterialTheme.typography.labelLarge)
                        Text("Your quizzes,\none test pass.", style = MaterialTheme.typography.displaySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif)
                        Text("Give learners a free starting point. Set one price for the full series.")
                        Surface(color = Color(0xFF163B82), contentColor = Color.White, shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Sample learner pass", style = MaterialTheme.typography.labelMedium)
                                Text("Biology exam series", style = MaterialTheme.typography.titleLarge)
                                HorizontalDivider(color = Color.White.copy(alpha = .4f))
                                Text("3 quizzes   ·   ₹299")
                            }
                        }
                    }
                }
                if (published.isNotEmpty()) Text("My paid tests", style = MaterialTheme.typography.headlineMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { step = 1 }, enabled = loaded, modifier = Modifier.weight(1f)) {
                        Text(if (title.isNotBlank() || chosen.isNotEmpty()) "Continue draft" else "Create paid test")
                    }
                    if (published.isNotEmpty()) OutlinedButton(onClick = { step = 1; onCreateQuiz() }) {
                        Text("Create quiz")
                    }
                }
                if (loaded) {
                    OutlinedButton(onClick = { showReviews = !showReviews; if (showReviews) task.run { reviews = repo.paymentReviews() } }) {
                        Text("Payment reviews · ${reviews.size}")
                    }
                }
                if (loaded && showReviews) {
                    TextButton(onClick = { task.run { reviews = repo.paymentReviews() } }) { Text("Refresh reviews") }
                    if (reviews.isEmpty()) Text("No payments awaiting review.")
                    val openUri = androidx.compose.ui.platform.LocalUriHandler.current
                    reviews.forEach { row ->
                        StudioFormPanel {
                            Text(published.find { it.text("id") == row.text("series_id") }?.text("title").orEmpty())
                            Text(row.text("name") + " · " + row.text("phone"))
                            Text(row.text("email"))
                            val deadline = java.time.OffsetDateTime.parse(row.text("deadline")).toInstant()
                            Text("Review by " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date.from(deadline)))
                            TextButton(onClick = { task.run { openUri.openUri(repo.paymentProof(row.text("proof_path"))) } }) { Text("View proof") }
                            Row {
                                listOf("Approve" to "approved", "Deny" to "denied").forEach { (label, decision) ->
                                    TextButton(enabled = !task.busy, onClick = { task.run {
                                        repo.reviewPayment(row.text("id"), decision)
                                        reviews = repo.paymentReviews()
                                    } }) { Text(label) }
                                }
                            }
                        }
                    }
                }
                if (published.isNotEmpty()) {
                    StudioField("Search paid tests", libraryQuery, { libraryQuery = it })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All tests", "With certificate", "Awaiting review").forEach { option ->
                            FilterChip(filter == option, { filter = option }, label = { Text(option) })
                        }
                    }
                    TextButton(onClick = { alphabetical = !alphabetical }) {
                        Text(if (alphabetical) "Sort · Title A–Z" else "Sort · Newest first")
                    }
                }
                val matching = published.filter { test ->
                    test.text("title").contains(libraryQuery.trim(), true) && when (filter) {
                        "With certificate" -> test.flag("certificate")
                        "Awaiting review" -> reviews.any { it.text("series_id") == test.text("id") }
                        else -> true
                    }
                }
                if (published.isNotEmpty() && matching.isEmpty()) Text("No tests match your filters.")
                val ordered = if (alphabetical) matching.sortedBy { it.text("title").lowercase() } else matching.sortedByDescending { it.text("created_at") }
                ordered.forEach { item ->
                    StudioFormPanel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(Modifier.size(60.dp).clip(RoundedCornerShape(14.dp))) {
                                com.quizmaker.android.ui.quizlist.QuizArt(MaterialTheme.colorScheme.primary, false)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(item.text("title"), style = MaterialTheme.typography.titleMedium)
                                val amount = java.math.BigDecimal.valueOf(item.number("price_paise").toLong(), 2).stripTrailingZeros().toPlainString()
                                Text("₹$amount  ·  ${item.items("quizzes").size} quizzes", style = MaterialTheme.typography.bodyMedium)
                                Text("Created ${item.text("created_at").take(10)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (editSeries == item.text("id")) {
                            val editing = studioJson.parseToJsonElement(editPayment) as JsonObject
                            TestPaymentFields(editing, { editPayment = it.toString() }, { uri, done -> task.run { done(repo.paymentQr(uri)) } })
                            Button(enabled = validPayment(editing) && !task.busy, onClick = { task.run {
                                repo.setTestPayment(editSeries, editing)
                                published = repo.publishedTests()
                                editSeries = ""
                            } }) { Text("Save payment details") }
                            TextButton(onClick = { editSeries = "" }) { Text("Cancel") }
                        } else TextButton(onClick = {
                            editPayment = item.child("payment").toString()
                            editSeries = item.text("id")
                        }) { Text("Edit payment details") }
                        TextButton(onClick = { shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/quiz/tests/${item.text("id")}") }) {
                            Text("Share test link")
                        }
                    }
                }
            }
            1 -> {
                Text("1 of 4 · Choose the lineup", style = MaterialTheme.typography.titleLarge)
                Text("Select quizzes and choose Free or Paid for each. Their original sharing settings still apply.")
                val bank: com.quizmaker.android.ui.questionbank.QuestionBankViewModel = hiltViewModel()
                val bankState by bank.uiState.collectAsState()
                StudioFormPanel {
                    Text(if (loaded && quizzes.isEmpty()) "Create your first quiz" else "Add content",
                        style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onCreateQuiz) { Text("Create quiz") }
                    OutlinedButton(onClick = { bank.onOpenAiClick(onCreateWithAi) }) { Text("Create quiz with AI") }
                    TextButton(onClick = bank::onAddQuestionClick) { Text("Add question") }
                    Text("New questions go into your question bank. Choose them when creating a quiz.",
                        style = MaterialTheme.typography.bodySmall)
                }
                bankState.draft?.let { draft ->
                    com.quizmaker.android.ui.common.QuestionEditSheet(draft, bankState.isSaving, bankState.errorMessage,
                        bank::updateDraft, { bank.saveDraft(keepEditing = false) }, bank::dismissDraft)
                }
                if (bankState.showTrialPaywall) com.quizmaker.android.ui.common.TrialPaywallSheet(
                    onDismiss = bank::dismissTrialPaywall, onViewPlans = onOpenPricing)
                StudioField("Find a quiz", query, { query = it })
                val visible = quizzes.filter { it.text("title").contains(query, ignoreCase = true) }
                if (loaded && visible.isEmpty()) Text(if (quizzes.isEmpty()) "No open quizzes with a sharing link yet." else "No matching quizzes.")
                visible.forEach { quiz ->
                    val quizId = quiz.text("id")
                    StudioFormPanel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(quizId in chosen, onCheckedChange = { checked ->
                                if (checked) {
                                    chosen = ArrayList(chosen + quizId)
                                    paid = ArrayList(paid + quizId)
                                } else {
                                    chosen = ArrayList(chosen - quizId)
                                    paid = ArrayList(paid - quizId)
                                }
                            })
                            Text(quiz.text("title"))
                        }
                        if (quizId in chosen) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(quizId !in paid, onClick = { paid = ArrayList(paid - quizId) }, label = { Text("Free") })
                            FilterChip(quizId in paid, onClick = { if (quizId !in paid) paid = ArrayList(paid + quizId) }, label = { Text("Paid") })
                        }
                    }
                }
                Button(onClick = { step = 2 }, enabled = paid.isNotEmpty()) { Text("Continue with ${chosen.size} selected") }
            }
            2 -> {
                Text("2 of 4 · Shape your offer", style = MaterialTheme.typography.titleLarge)
                StudioFormPanel {
                    StudioField("Test series name", title, { title = it.take(120) })
                    StudioField("One-time series price (₹)", price, { if (it.matches(Regex("[0-9]{0,8}(\\.[0-9]{0,2})?"))) price = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(certificate, onCheckedChange = { certificate = it })
                        Text("Issue a completion certificate")
                    }
                }
                if (certificate) StudioFormPanel {
                    Text("Certificate template", style = MaterialTheme.typography.titleMedium)
                    listOf("Traditional", "Modern", "Elegant").forEach { name ->
                        FilterChip(selected = template == name, onClick = { template = name }, label = { Text(name) })
                    }
                    val ink = when (template) {
                        "Modern" -> Color(0xFF174EA6)
                        "Elegant" -> Color(0xFF865647)
                        else -> Color(0xFF706034)
                    }
                    Surface(color = ink.copy(alpha = .1f), contentColor = ink, shape = RoundedCornerShape(8.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(business)
                            Text("Certificate of completion", fontFamily = if (template == "Modern") androidx.compose.ui.text.font.FontFamily.SansSerif else androidx.compose.ui.text.font.FontFamily.Serif)
                            Text(title)
                        }
                    }
                }
                Button(enabled = title.isNotBlank() && (paise ?: 0) >= 100, onClick = { step = 3 }) { Text("Continue to publisher") }
            }
            3 -> {
                Text("3 of 4 · Confirm the publisher", style = MaterialTheme.typography.titleLarge)
                StudioFormPanel {
                    Text("Publisher details", style = MaterialTheme.typography.titleMedium)
                    Text("From your profile. Changes apply to this series.")
                    StudioField("Business name", business, { business = it.take(160) })
                    StudioField("Contact phone (optional)", phone, { phone = it.take(32) })
                    StudioField("GSTIN (optional)", gst, { gst = it.uppercase().trim().take(15) })
                }
                Button(enabled = valid, onClick = { step = 4 }) { Text("Continue to payment") }
            }
            4 -> {
                Text("4 of 4 · Payment", style = MaterialTheme.typography.titleLarge)
                TestPaymentFields(payment, { paymentText = it.toString() }, { uri, done -> task.run { done(repo.paymentQr(uri)) } })
                Button(enabled = valid && validPayment(payment) && !task.busy, onClick = { previewFrom = 4; step = 5 }) { Text("Preview test page") }
            }
            5 -> {
                StudioFormPanel {
                    Text(title.ifBlank { "Untitled test series" }, style = MaterialTheme.typography.headlineMedium)
                    Text("By " + business.ifBlank { "Your business" })
                    Text("₹${price.ifBlank { "—" }} · One-time series price")
                    chosen.forEach { quizId ->
                        val quiz = quizzes.find { it.text("id") == quizId }
                        if (quiz != null) Text(quiz.text("title") + if (quizId in paid) " · Paid" else " · Free")
                    }
                    when (payment.text("method")) {
                        "qr" -> Text("Learners pay by QR code")
                        "bank" -> Text("Bank transfer to " + payment.text("holder") + " · account ending " + payment.text("account").takeLast(4))
                    }
                    if (certificate) Text("$template completion certificate included")
                    if (phone.isNotBlank()) Text("Contact $phone")
                    if (gst.isNotBlank()) Text("GSTIN $gst")
                }
                if (previewFrom == 4) Button(enabled = validPayment(payment) && loaded && valid && !task.busy, onClick = {
                    task.run {
                        val entries = chosen.map { fields("id" to it).with("paid", it in paid) }
                        repo.publishTest(fields("p_id" to id, "p_title" to title, "p_business" to business, "p_gstin" to gst)
                            .with("p_payment", payment).with("p_phone", phone).with("p_template", template).with("p_price", requireNotNull(paise)).with("p_certificate", certificate).with("p_quizzes", JsonArray(entries)))
                        drafts.edit().remove(draftOwner).apply()
                        step = 6
                    }
                }) { Text("Publish & generate link") }
                TextButton(onClick = previous, enabled = !task.busy) { Text("Back to editing") }
            }
            6 -> StudioFormPanel {
                Text("Your test link is ready", style = MaterialTheme.typography.headlineSmall)
                Text(title)
                Text(link)
                Button(onClick = { shareStudioLink(context, link) }) { Text("Share test link") }
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(link)) }) { Text("Copy link") }
            }
        }
    }
}

private fun validPayment(payment: JsonObject) = when (payment.text("method")) {
    "qr" -> payment.text("qr").isNotBlank()
    "bank" -> payment.text("holder").isNotBlank() && payment.text("account").matches(Regex("[0-9]{6,34}")) &&
        payment.text("ifsc").matches(Regex("[A-Z]{4}0[A-Z0-9]{6}"))
    else -> false
}

@Composable
private fun TestPaymentFields(payment: JsonObject, update: (JsonObject) -> Unit,
    upload: (android.net.Uri, (String) -> Unit) -> Unit) {
    val latest by rememberUpdatedState(payment)
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) upload(uri) { url -> if (latest.text("method") == "qr") update(latest.with("qr", url)) } }
    StudioFormPanel {
        Text("How should learners pay you?", style = MaterialTheme.typography.titleMedium)
        listOf("qr" to "Upload QR code", "bank" to "Enter bank details").forEach { (method, label) ->
            FilterChip(selected = payment.text("method") == method, onClick = {
                if (payment.text("method") != method) update(fields("method" to method, "remark" to payment.text("remark")))
            }, label = { Text(label) })
        }
        if (payment.text("method") == "qr") {
            OutlinedButton(onClick = { picker.launch("image/*") }) {
                Text(if (payment.text("qr").isBlank()) "Choose payment QR image" else "Replace uploaded QR code")
            }
            if (payment.text("qr").isNotBlank()) coil.compose.AsyncImage(model = payment.text("qr"),
                contentDescription = "Payment QR code", modifier = Modifier.fillMaxWidth().height(160.dp))
        }
        if (payment.text("method") == "bank") {
            StudioField("Account holder name", payment.text("holder"), { update(payment.with("holder", it.take(120))) })
            StudioField("Account number", payment.text("account"), { update(payment.with("account", it.filter(Char::isDigit).take(34))) })
            StudioField("IFSC code", payment.text("ifsc"), { update(payment.with("ifsc", it.trim().uppercase().take(11))) })
        }
        StudioField("Additional remark (optional)", payment.text("remark"), { update(payment.with("remark", it.take(500))) })
        Text("Review each payment proof within 24 hours. If you neither approve nor deny it, the learner automatically gets access.")
    }
}
