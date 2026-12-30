package com.quizmaker.android.ui.studio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.quizmaker.android.util.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
    back: () -> Unit,
    viewModel: TeachingToolsViewModel = hiltViewModel()
) {
    val repo = viewModel.repository
    val task = rememberStudioTask()
    val context = LocalContext.current
    var sharing by remember { mutableStateOf<TestShare?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(0) }

    var id by rememberSaveable { mutableStateOf(studioId()) }
    var title by rememberSaveable { mutableStateOf("") }
    var business by rememberSaveable { mutableStateOf("") }
    var gst by rememberSaveable { mutableStateOf("") }
    var mrp by rememberSaveable { mutableStateOf("") }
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
    var showReviews by rememberSaveable { mutableStateOf(false) }
    val drafts = remember(context) { context.getSharedPreferences("paid-test-drafts", android.content.Context.MODE_PRIVATE) }
    var draftOwner by remember { mutableStateOf("") }
    val paise = price.toPaise()
    val listPaise = if (mrp.isBlank()) paise else mrp.toPaise()
    val validPrice = paise != null && paise >= 100 && listPaise != null && listPaise >= paise
    val valid = title.isNotBlank() && business.isNotBlank() && validPrice && paid.isNotEmpty()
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
            mrp = draft.text("mrp")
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
    LaunchedEffect(loaded, id, title, business, gst, phone, template, mrp, price, certificate, chosen, paid, paymentText, step) {
        if (loaded && step in 1..5) {
            val entries = JsonArray(chosen.map { fields("id" to it).with("paid", it in paid) })
            val draft = fields("id" to id, "title" to title, "business" to business, "gst" to gst, "mrp" to mrp, "price" to price)
                .with("payment", payment).with("phone", phone).with("template", template).with("certificate", certificate).with("entries", entries)
            drafts.edit().putString(draftOwner, draft.toString()).apply()
        }
    }
    val previous: () -> Unit = {
        if (!task.busy) when (step) {
            0 -> back()
            6 -> {
                id = studioId()
                title = ""
                price = ""
                mrp = ""
                chosen = arrayListOf()
                paid = arrayListOf()
                query = ""
                libraryQuery = ""
                certificate = false
                paymentText = "{}"
                profileApplied = false
                loaded = false
                step = 0
                load()
            }
            else -> step--
        }
    }
    sharing?.let { TestShareSheet(it) { sharing = null } }
    BackHandler(step > 0, previous)
    val heading = listOf("YunoLMS", "Choose quizzes", "Series offer", "Publisher details", "Payment", "Review", "Published test")[step]
    StudioScreen(heading, previous, task, customBar = {
        FeatureBar(heading, previous) {
            if (step == 0 && published.isNotEmpty()) IconButton(onClick = {
                searching = !searching
                libraryQuery = ""
            }) { Icon(if (searching) Icons.Default.Close else Icons.Default.Search, "Search paid tests") }
        }
    }) {
        if (!loaded && !task.busy) OutlinedButton(onClick = ::load) { Text("Retry loading tests") }
        if (step in 1..5) com.quizmaker.android.ui.quizcreate.StepIndicator(step - 1,
            labels = listOf("Quizzes", "Offer", "Publisher", "Payment", "Review"),
            onPreviousStep = { index -> if (!task.busy) step = index + 1 })
        when (step) {
            0 -> {
                if (loaded) {
                    PassBanner {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Paid tests", style = MaterialTheme.typography.headlineMedium)
                                Text(if (published.isEmpty()) "Start your first series" else "${published.size} published series",
                                    color = Color(0xFFE3EBFF), style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { step = 1 }, shape = RoundedCornerShape(13.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = testBlue),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                                    Text(if (title.isNotBlank() || chosen.isNotEmpty()) "Continue draft" else "Create paid test")
                                }
                            }
                            PassTickets()
                        }
                    }
                    if (published.isNotEmpty()) {
                        Surface(onClick = {
                            showReviews = !showReviews
                            if (showReviews) task.run { reviews = repo.paymentReviews() }
                        }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = Color(0xFFFFF0D4), shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Default.ReceiptLong, null, Modifier.padding(9.dp), tint = Color(0xFF925300))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text("Payment reviews", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Text(if (showReviews) "Hide" else "${reviews.size} pending  ›")
                            }
                        }
                    }
                }
                if (loaded && published.isEmpty()) {
                    Text("Sample series", style = MaterialTheme.typography.titleMedium)
                    val sampleTitle = "CTET Paper II · Practice pack"
                    TestPassCard(sampleTitle, "249", 1, 2) {
                        listOf("Child development warm-up", "Mathematics & pedagogy", "Full-length mock test").forEachIndexed { index, name ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                AccessBadge(index > 0)
                            }
                        }
                        if (title.isBlank() && price.isBlank() && mrp.isBlank() && chosen.isEmpty()) {
                            FilledTonalButton(onClick = {
                                title = sampleTitle
                                price = "249"
                                step = 1
                            }, modifier = Modifier.fillMaxWidth()) { Text("Try this setup") }
                        }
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
                    if (searching) StudioField("Search paid tests", libraryQuery, { libraryQuery = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent tests", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        Text("Newest first", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val matching = published.filter { it.text("title").contains(libraryQuery.trim(), true) }
                    .sortedByDescending { it.text("created_at") }
                if (published.isNotEmpty() && matching.isEmpty()) Text("No tests match this name.")
                matching.forEach { item ->
                    val entries = item.items("quizzes")
                    val paidCount = entries.count { it.flag("paid") }
                    val amount = java.math.BigDecimal.valueOf(item.number("price_paise").toLong(), 2).stripTrailingZeros().toPlainString()
                    val target = TestShare(item.text("title"), "${BuildConfig.SHARE_BASE_URL}/quiz/tests/${item.text("id")}")
                    TestPassCard(target.title, amount, entries.size - paidCount, paidCount, item.text("created_at").take(10)) {
                        if (editSeries == item.text("id")) {
                            val editing = studioJson.parseToJsonElement(editPayment) as JsonObject
                            TestPaymentFields(editing, { editPayment = it.toString() }, { uri, done -> task.run { done(repo.paymentQr(uri)) } })
                            Button(enabled = validPayment(editing) && !task.busy, onClick = { task.run {
                                repo.setTestPayment(editSeries, editing)
                                published = repo.publishedTests()
                                editSeries = ""
                            } }) { Text("Save bank details") }
                            TextButton(onClick = { editSeries = "" }) { Text("Cancel") }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShareLinkButton(Modifier.weight(1f)) { sharing = target }
                                OutlinedButton(onClick = {
                                    editPayment = item.child("payment").toString()
                                    editSeries = item.text("id")
                                }, contentPadding = PaddingValues(8.dp), shape = RoundedCornerShape(12.dp)) { Text("Edit payment", style = MaterialTheme.typography.labelMedium) }
                                IconButton(onClick = { sharing = target.copy(qr = true) }) { Icon(Icons.Default.QrCode2, "Test link QR", tint = testBlue) }
                            }
                        }
                    }
                }
            }
            1 -> {
                OutlinedTextField(value = title, onValueChange = { title = it.take(120) },
                    label = { Text("Test name") }, placeholder = { Text("e.g. CTET Paper II practice series") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = testBlue),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = testBlue, focusedLabelColor = testBlue))
                Text("Choose quizzes", style = MaterialTheme.typography.titleLarge)
                Text("Select quizzes and choose Free or Paid for each. Their original sharing settings still apply.")
                StudioField("Find a quiz", query, { query = it })
                val visible = quizzes.filter { it.text("title").contains(query, ignoreCase = true) }
                if (loaded && visible.isEmpty()) Text(if (quizzes.isEmpty()) "No open quizzes with a sharing link yet." else "No matching quizzes.")
                if (loaded && quizzes.isEmpty()) OutlinedButton(onClick = onCreateQuiz) { Text("Create quiz") }
                val accessColors = FilterChipDefaults.filterChipColors(selectedContainerColor = testBlue, selectedLabelColor = Color.White)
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
                            FilterChip(quizId !in paid, onClick = { paid = ArrayList(paid - quizId) }, label = { Text("Free") }, modifier = Modifier.weight(1f), colors = accessColors)
                            FilterChip(quizId in paid, onClick = { if (quizId !in paid) paid = ArrayList(paid + quizId) }, label = { Text("Paid") }, modifier = Modifier.weight(1f), colors = accessColors)
                        }
                    }
                }
                Button(modifier = Modifier.fillMaxWidth(), onClick = { step = 2 }, enabled = title.isNotBlank() && paid.isNotEmpty()) { Text("Continue with ${chosen.size} selected") }
            }
            2 -> {
                Text("Set the series price", style = MaterialTheme.typography.titleLarge)
                StudioFormPanel {
                    StudioField("MRP (₹, optional)", mrp, { if (moneyInput.matches(it)) mrp = it })
                    StudioField("Selling price (₹)", price, { if (moneyInput.matches(it)) price = it })
                    when {
                        mrp.isNotBlank() && (listPaise == null || listPaise < 100) -> Text("Enter an MRP of ₹1 or more.", color = MaterialTheme.colorScheme.error)
                        price.isNotBlank() && (paise == null || paise < 100) -> Text("Enter a selling price of ₹1 or more.", color = MaterialTheme.colorScheme.error)
                        listPaise != null && paise != null && listPaise < paise -> Text("Selling price cannot exceed MRP.", color = MaterialTheme.colorScheme.error)
                        validPrice && mrp.isNotBlank() -> Surface(color = Color(0xFFE0F6EE), contentColor = Color(0xFF056143), shape = RoundedCornerShape(12.dp)) {
                            Text("${discountPercent(requireNotNull(listPaise), requireNotNull(paise))}% off · Learners pay ₹$price",
                                Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.titleSmall)
                        }
                    }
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
                Button(modifier = Modifier.fillMaxWidth(), enabled = title.isNotBlank() && validPrice, onClick = { step = 3 }) { Text("Continue to publisher") }
            }
            3 -> {
                Text("Confirm the publisher", style = MaterialTheme.typography.titleLarge)
                StudioFormPanel {
                    Text("Publisher details", style = MaterialTheme.typography.titleMedium)
                    Text("From your profile. Changes apply to this series.")
                    StudioField("Business name", business, { business = it.take(160) })
                    StudioField("Contact phone (optional)", phone, { phone = it.take(32) })
                    StudioField("GSTIN (optional)", gst, { gst = it.uppercase().trim().take(15) })
                }
                Button(modifier = Modifier.fillMaxWidth(), enabled = valid, onClick = { step = 4 }) { Text("Continue to payment") }
            }
            4 -> {
                Text("Payment instructions", style = MaterialTheme.typography.titleLarge)
                TestPaymentFields(payment, { paymentText = it.toString() }, { uri, done -> task.run { done(repo.paymentQr(uri)) } })
                Button(modifier = Modifier.fillMaxWidth(), enabled = valid && validPayment(payment) && !task.busy, onClick = { step = 5 }) { Text("Save bank details") }
            }
            5, 6 -> {
                val complete = step == 6
                val target = TestShare(title, link)
                if (complete) Text("✓  Test published", color = Color(0xFF087654), style = MaterialTheme.typography.titleMedium)
                PassBanner {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (complete) TestLinkQr(link, Modifier.size(88.dp).clickable { sharing = target.copy(qr = true) })
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleLarge)
                            Text(business, color = Color(0xFFE3EBFF))
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = .35f))
                    if (listPaise != null && paise != null && listPaise > paise) {
                        Text("MRP ₹$mrp   ·   ${discountPercent(listPaise, paise)}% off")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("One-time pass", Modifier.weight(1f))
                        Text("₹$price", style = MaterialTheme.typography.headlineMedium)
                    }
                }
                if (complete) StudioFormPanel {
                    Text("Test link", style = MaterialTheme.typography.labelLarge)
                    Text(link, color = testBlue)
                    TestActions(target) { sharing = it }
                }
                StudioFormPanel {
                    Text("Included in this pass", style = MaterialTheme.typography.titleMedium)
                    chosen.forEach { quizId ->
                        val quiz = quizzes.find { it.text("id") == quizId }
                        if (quiz != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(quiz.text("title"), Modifier.weight(1f))
                            AccessBadge(quizId in paid)
                        }
                    }
                    if (certificate) Text("$template completion certificate included")
                    if (phone.isNotBlank()) Text("Contact $phone")
                    if (gst.isNotBlank()) Text("GSTIN $gst")
                }
                if (!complete) SwipePublish(enabled = validPayment(payment) && loaded && valid && !task.busy, publish = {
                    task.run {
                        val entries = chosen.map { fields("id" to it).with("paid", it in paid) }
                        repo.publishTest(fields("p_id" to id, "p_title" to title, "p_business" to business, "p_gstin" to gst)
                            .with("p_mrp", requireNotNull(listPaise)).with("p_payment", payment).with("p_phone", phone).with("p_template", template).with("p_price", requireNotNull(paise)).with("p_certificate", certificate).with("p_quizzes", JsonArray(entries)))
                        drafts.edit().remove(draftOwner).apply()
                        step = 6
                    }
                })
                TextButton(onClick = previous, enabled = !task.busy) {
                    Text(if (complete) "My paid tests" else "Back to editing")
                }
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("qr" to "Upload Bank QR Code", "bank" to "Enter bank details").forEach { (method, label) ->
                val selected = payment.text("method") == method
                Surface(selected = selected, onClick = {
                    if (!selected) update(fields("method" to method, "remark" to payment.text("remark")))
                }, modifier = Modifier.weight(1f).heightIn(min = 64.dp), shape = RoundedCornerShape(12.dp),
                    color = if (selected) testBlue else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (method == "qr") Icons.Default.QrCode2 else Icons.Default.AccountBalance, null)
                        Spacer(Modifier.height(6.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        if (payment.text("method") == "qr") {
            Text(if (payment.text("qr").isBlank()) "Choose a bank QR code image" else "QR code image uploaded",
                style = MaterialTheme.typography.titleSmall)
            Text("PNG, JPG or WebP · Up to 3 MB", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AddPhotoAlternate, null)
                Spacer(Modifier.width(8.dp))
                Text(if (payment.text("qr").isBlank()) "Upload QR Code" else "Replace QR Code")
            }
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

private val testBlue = Color(0xFF164FDE)

@Composable
private fun PassBanner(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(
        Brush.linearGradient(listOf(Color(0xFF133ED3), Color(0xFF2467F8))), RoundedCornerShape(24.dp)
    ).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

@Composable
private fun PassTickets() {
    Box(Modifier.size(100.dp, 116.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.rotate(-10f).size(74.dp, 94.dp).background(Color(0xFF82B3FF), RoundedCornerShape(12.dp)))
        Column(Modifier.offset(x = 9.dp).rotate(13f).size(74.dp, 96.dp)
            .background(Color(0xFFEFF6FF), RoundedCornerShape(12.dp)),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
            Box(Modifier.size(40.dp).background(testBlue, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                Text("₹", style = MaterialTheme.typography.headlineSmall)
            }
            HorizontalDivider(color = Color(0xFFAAC6F8))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(14) { Box(Modifier.size(if (it % 3 == 0) 3.dp else 1.dp, 10.dp).background(Color(0xFF638CCD))) }
            }
        }
    }
}

@Composable
private fun AccessBadge(paid: Boolean, count: Int? = null) {
    Surface(shape = RoundedCornerShape(8.dp), color = if (paid) Color(0xFFE9F0FF) else Color(0xFFE6F6EF),
        contentColor = if (paid) testBlue else Color(0xFF087654)) {
        Text((count?.let { "$it " } ?: "") + if (paid) "PAID" else "FREE",
            Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun TestPassCard(name: String, amount: String, free: Int, paid: Int, date: String = "", actions: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, Modifier.weight(1f), color = testBlue, style = MaterialTheme.typography.titleMedium)
                Text("₹$amount", style = MaterialTheme.typography.titleLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AccessBadge(false, free)
                AccessBadge(true, paid)
                Spacer(Modifier.weight(1f))
                Text(date, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            actions()
        }
    }
}

private data class TestShare(val title: String, val link: String, val qr: Boolean = false)

@Composable
private fun TestLinkQr(link: String, modifier: Modifier) {
    val qr by produceState<ImageBitmap?>(null, link) {
        value = withContext(Dispatchers.Default) { QrCodeGenerator.generate(link).asImageBitmap() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        qr?.let { Image(it, "Scan to open the published test", Modifier.fillMaxSize()) }
    }
}

@Composable
private fun ShareLinkButton(modifier: Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(6.dp), colors = ButtonDefaults.buttonColors(containerColor = testBlue)) {
        Icon(Icons.Default.Share, null, Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Share link", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun TestActions(target: TestShare, show: (TestShare) -> Unit) {
    val uri = LocalUriHandler.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShareLinkButton(Modifier.weight(1f)) { show(target) }
        OutlinedButton(onClick = { uri.openUri(target.link) }) { Text("View") }
        IconButton(onClick = { show(target.copy(qr = true)) }) { Icon(Icons.Default.QrCode2, "Show QR code") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestShareSheet(target: TestShare, dismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var expanded by remember(target) { mutableStateOf(target.qr) }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(target.title, style = MaterialTheme.typography.titleLarge, color = testBlue)
            if (expanded) TestLinkQr(target.link, Modifier.align(Alignment.CenterHorizontally).size(216.dp))
            Text(target.link)
            ShareLinkButton(Modifier.fillMaxWidth()) { shareStudioLink(context, target.link) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { uri.openUri(target.link) }) { Text("View") }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide QR" else "QR code") }
                TextButton(onClick = { clipboard.setText(AnnotatedString(target.link)) }) { Text("Copy link") }
            }
        }
    }
}

@Composable
private fun SwipePublish(enabled: Boolean, publish: () -> Unit) {
    var progress by remember(enabled) { mutableFloatStateOf(0f) }
    Surface(color = if (enabled) testBlue else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth().semantics {
            if (enabled) onClick(label = "Publish test") { publish(); true }
        }) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(56.dp).padding(4.dp), contentAlignment = Alignment.Center) {
            val travel = (maxWidth - 48.dp).coerceAtLeast(1.dp)
            val travelPx = with(LocalDensity.current) { travel.toPx() }
            Text("Swipe to publish", color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(modifier = Modifier.align(Alignment.CenterStart).offset(x = travel * progress).size(48.dp)
                .draggable(rememberDraggableState { delta -> progress = (progress + delta / travelPx).coerceIn(0f, 1f) },
                    Orientation.Horizontal, enabled = enabled, onDragStopped = {
                        val complete = progress >= .9f
                        progress = 0f
                        if (complete) publish()
                    }), color = Color.White, shape = RoundedCornerShape(24.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("→", color = testBlue, style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
}

private val moneyInput = Regex("""[0-9]{0,8}(\.[0-9]{0,2})?""")

private fun String.toPaise(): Int? = toBigDecimalOrNull()?.movePointRight(2)?.let {
    runCatching { it.intValueExact() }.getOrNull()
}

private fun discountPercent(mrp: Int, selling: Int): String {
    val tenths = (mrp - selling) * 1000L / mrp
    if (tenths == 0L && mrp > selling) return "<0.1"
    return java.math.BigDecimal.valueOf(tenths, 1).stripTrailingZeros().toPlainString()
}
