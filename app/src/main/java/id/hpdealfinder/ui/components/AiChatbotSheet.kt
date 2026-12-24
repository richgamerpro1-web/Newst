package id.hpdealfinder.ui.components

import id.hpdealfinder.ui.icons.MhIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import id.hpdealfinder.R
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.ai.ApkChatMessage
import id.hpdealfinder.data.ai.ChatbotUiState
import id.hpdealfinder.data.ai.CloudStatus
import id.hpdealfinder.data.ai.OfflineDigest
import id.hpdealfinder.ui.glasmio.GlasmioPillSurface
import id.hpdealfinder.ui.glasmio.GlasmioTheme
import id.hpdealfinder.ui.motion.CountdownRing
import id.hpdealfinder.ui.motion.TypewriterText
import id.hpdealfinder.ui.motion.TypingDots
import id.hpdealfinder.ui.motion.auraRing
import id.hpdealfinder.ui.motion.bubbleEntrance
import id.hpdealfinder.ui.motion.shakeOnChange
import id.hpdealfinder.ui.motion.spinning
import id.hpdealfinder.ui.theme.LocalMallHuntColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatbotSheet(
    messages: List<ApkChatMessage>,
    chatState: ChatbotUiState,
    totalApkItems: Int,
    aiItemsCount: Int,
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit,
    onResetChat: () -> Unit,
    onCancelWait: () -> Unit = {},
    cloudStatus: CloudStatus? = null,
    showFreeAiOffer: Boolean = false,
    onAcceptFreeAi: () -> Unit = {},
    onDismissFreeAi: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val glassColors = GlasmioTheme.colors
    val semantic = LocalMallHuntColors.current
    val listState = rememberLazyListState()
    var inputText by rememberSaveable { mutableStateOf("") }
    // Pesan yang sudah ada saat sheet dibuka tidak dianimasikan ulang.
    val initialMessageIds = remember { messages.map { it.id }.toSet() }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val isWaiting = chatState is ChatbotUiState.WaitingForFreeAi
    val isBusy = chatState is ChatbotUiState.Loading || chatState is ChatbotUiState.Streaming || isWaiting

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glassColors.groupedBackground,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .imePadding()
        ) {
            // Top Chatbot Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .auraRing(active = isBusy)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(glassColors.accent)
                    ) {
                        Icon(
                            imageVector = MhIcons.AutoAwesome,
                            contentDescription = "AI Chatbot",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Chatbot Ringkas APK",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glassColors.content
                        )
                        Text(
                            text = "Membahas $totalApkItems hasil APK ($aiItemsCount AI muncul) · AI cloud gratis saja",
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.secondaryContent
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onResetChat,
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_chat_reset")
                    ) {
                        Icon(
                            imageVector = MhIcons.Refresh,
                            contentDescription = "Ringkas Ulang Hasil APK",
                            tint = glassColors.content
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_chat_close")
                    ) {
                        Icon(
                            imageVector = MhIcons.Close,
                            contentDescription = "Tutup Chatbot",
                            tint = glassColors.content
                        )
                    }
                }
            }

            HorizontalDivider(color = semantic.hairline, thickness = 0.6.dp)

            cloudStatus?.takeUnless { showFreeAiOffer }?.let { CloudDegradedBanner(status = it, modifier = Modifier.padding(top = 4.dp)) }

            // Quick Prompt Pills scoped strictly to APK items
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // label → prompt. "Ringkasan 30 Hari" = gaya skill last30days, tetap jalan offline.
                val quickPrompts = listOf(
                    "📰 Ringkasan 30 Hari" to OfflineDigest.LAST30_PROMPT,
                    "Yang terbaru hari ini" to "Ringkas yang terbaru hari ini",
                    "Segera berakhir" to "Promo apa yang segera berakhir?",
                    "Promo makan" to "Promo makanan apa yang masih berlaku?",
                    "Berita AI" to "Apa berita AI terbaru?"
                )
                quickPrompts.forEachIndexed { idx, (label, prompt) ->
                    AssistChip(
                        onClick = { if (!isBusy) onSendMessage(prompt) },
                        enabled = !isBusy,
                        shape = CircleShape,
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag(if (idx == 0) "chip_chat_last30" else "chip_chat_prompt_${idx - 1}")
                    )
                }
            }

            // Dedicated unobstructed Avengers visual stage inside AI Chatbot (zero overlapping text)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = glassColors.elevatedBackground,
                border = BorderStroke(0.6.dp, semantic.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 6.dp)
                    .testTag("chatbot_avengers_banner")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.bg_avengers_heroes),
                        contentDescription = "Ilustrasi Hero AI Chatbot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    )
                }
            }

            // Conversation List
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty() && chatState is ChatbotUiState.Idle) {
                    item(key = "chat_intro") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = glassColors.elevatedBackground,
                            border = BorderStroke(0.6.dp, semantic.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Tanya apa saja tentang isi APK saat ini",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = glassColors.content
                                )
                                Text(
                                    text = "Jawabannya hanya dari $totalApkItems postingan di aplikasi, dan yang sudah lewat tidak direkomendasikan. Kalau yang kamu tanyakan belum ada, dicari dulu di Threads. Yang dipakai hanya AI gratis; kalau semuanya penuh, chatbot menunggu, bukan membayar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.secondaryContent
                                )
                            }
                        }
                    }
                }

                if (showFreeAiOffer) {
                    item(key = "chat_free_ai_offer") { FreeAiOfferCard(onAcceptFreeAi, onDismissFreeAi, startsOpen = true) }
                }

                items(items = messages, key = { it.id }) { msg ->
                    val isNew = msg.id !in initialMessageIds
                    // Jawaban utuh (bukan streaming) diketik ulang di layar; jawaban streaming sudah "mengetik" sendiri.
                    val typewriter = remember(msg.id) { isNew && !msg.isUser && !msg.isStreaming }
                    ChatMessageBubble(
                        message = msg,
                        animateEntrance = isNew,
                        typewriter = typewriter
                    )
                }

                if (chatState is ChatbotUiState.Loading) {
                    item(key = "chat_loading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .padding(vertical = 6.dp)
                                .bubbleEntrance(animate = true, fromEnd = false)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
                                color = glassColors.elevatedBackground,
                                border = BorderStroke(0.6.dp, semantic.hairline)
                            ) {
                                TypingDots(
                                    color = glassColors.accent,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                )
                            }
                            Text(
                                text = chatState.step.ifBlank { "Memilih postingan yang cocok, lalu menyusun jawaban..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = glassColors.secondaryContent
                            )
                        }
                    }
                }

                if (chatState is ChatbotUiState.WaitingForFreeAi) {
                    item(key = "chat_waiting_free") {
                        FreeAiWaitingCard(
                            state = chatState,
                            onCancel = onCancelWait
                        )
                    }
                }

                if (chatState is ChatbotUiState.Error) {
                    item(key = "chat_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .shakeOnChange(chatState)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = chatState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (!chatState.lastUserPrompt.isNullOrBlank()) {
                                    TextButton(
                                        onClick = { onSendMessage(chatState.lastUserPrompt) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Coba Kirim Ulang")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = semantic.hairline, thickness = 0.6.dp)

            // Bottom Chat Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Tanya atau minta ringkasan hasil APK...") },
                    maxLines = 3,
                    singleLine = false,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val trimmed = inputText.trim()
                            if (trimmed.isNotEmpty() && !isBusy) {
                                inputText = ""
                                onSendMessage(trimmed)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = glassColors.elevatedBackground,
                        unfocusedContainerColor = glassColors.elevatedBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_ai_chat")
                )

                GlasmioPillSurface(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty() && !isBusy) {
                            inputText = ""
                            onSendMessage(trimmed)
                        }
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    prominent = true,
                    tintColor = glassColors.accent,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_send_ai_chat")
                ) {
                    Icon(
                        imageVector = MhIcons.SendFilled,
                        contentDescription = "Kirim Pesan Chatbot",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
internal fun FreeAiWaitingCard(
    state: ChatbotUiState.WaitingForFreeAi,
    onCancel: () -> Unit
) {
    val glassColors = GlasmioTheme.colors
    val semantic = LocalMallHuntColors.current
    val amber = Color(0xFFFF9F0A)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = glassColors.elevatedBackground,
        border = BorderStroke(0.8.dp, amber.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .bubbleEntrance(animate = true, fromEnd = false)
            .testTag("chat_waiting_free_ai")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            CountdownRing(
                startMillis = state.startedAtMillis,
                untilMillis = state.untilMillis,
                color = amber,
                trackColor = semantic.hairline
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = MhIcons.Hourglass,
                        contentDescription = null,
                        tint = amber,
                        modifier = Modifier
                            .size(16.dp)
                            .spinning()
                    )
                    Text(
                        text = "Menunggu AI gratis",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glassColors.content
                    )
                }
                Text(
                    text = "Semua AI cloud gratis sedang penuh. Dicoba lagi otomatis — tanpa jalur berbayar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.secondaryContent
                )
                if (state.reason.isNotBlank()) {
                    Text(
                        text = state.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.secondaryContent,
                        maxLines = 2
                    )
                }
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("btn_chat_cancel_wait")
                ) {
                    Text("Batalkan menunggu")
                }
            }
        }
    }
}

private val CHAT_LINK = Regex("https?://[^\\s<>\"']+")
private val THREADS_AUTHOR = Regex("threads\\.(?:com|net)/(@[A-Za-z0-9._]+)/post/")

/** Alamat panjang di jawaban diganti "Buka postingan @akun" yang bisa diketuk. */
internal fun withTappableLinks(text: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
    val style = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold))
    var from = 0
    for (match in CHAT_LINK.findAll(text)) {
        val url = match.value.trimEnd('.', ',', ';', ')')
        append(text.substring(from, match.range.first))
        withLink(LinkAnnotation.Url(url, style)) {
            append(THREADS_AUTHOR.find(url)?.let { "Buka postingan ${it.groupValues[1]}" } ?: "Buka tautannya")
        }
        from = match.range.first + url.length
    }
    append(text.substring(from))
}

@Composable
internal fun ChatMessageBubble(
    message: ApkChatMessage,
    animateEntrance: Boolean,
    typewriter: Boolean
) {
    val glassColors = GlasmioTheme.colors
    val semantic = LocalMallHuntColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bubbleEntrance(animate = animateEntrance, fromEnd = message.isUser),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) glassColors.accent else glassColors.elevatedBackground,
            border = if (message.isUser) null else BorderStroke(0.6.dp, semantic.hairline),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val linkColor = glassColors.accent
                TypewriterText(
                    text = remember(message.text, linkColor) {
                        if (message.isUser) AnnotatedString(message.text) else withTappableLinks(message.text, linkColor)
                    },
                    animate = typewriter,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) MaterialTheme.colorScheme.onPrimary else glassColors.content
                )
                if (!message.isUser) {
                    val clock = MallHuntConstants.formatClockWib(message.timestampMillis)
                    val meta = buildString {
                        append(clock).append(" WIB")
                        message.modelUsed?.let { append(" · ").append(it) }
                        if (message.isStreaming) append(" · mengetik...")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.secondaryContent
                    )
                }
            }
        }
    }
}
