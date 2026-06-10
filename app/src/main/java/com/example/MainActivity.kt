package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppDatabase
import com.example.data.ChatMessage
import com.example.data.PersonalMemory
import com.example.repository.MemoryBrainRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.AppTab
import com.example.viewmodel.MemoryBrainViewModel
import com.example.viewmodel.MemoryBrainViewModelFactory
import com.example.viewmodel.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize SQLite Room database & Repository
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = MemoryBrainRepository(
            database.chatMessageDao(),
            database.personalMemoryDao(),
            database.memoryLinkDao()
        )

        // Provide ViewModel
        val viewModel = ViewModelProvider(
            this,
            MemoryBrainViewModelFactory(repository)
        )[MemoryBrainViewModel::class.java]

        setContent {
            MyApplicationTheme {
                MainLayout(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainLayout(viewModel: MemoryBrainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Observe real-time newly extracted memories to show custom neural pop-up
    LaunchedEffect(uiState.latestExtractedMemory) {
        uiState.latestExtractedMemory?.let { memoryText ->
            delay(10) // Small yield before showing toast
            Toast.makeText(context, "🧠 Neural Synapse: Extracted memory! \n\"$memoryText\"", Toast.LENGTH_LONG).show()
            viewModel.dismissSavedMemoryToast()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            BrainBottomNavigation(
                activeTab = uiState.activeTab,
                onTabSelected = { viewModel.switchTab(it) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFFEF7FF))
        ) {
            // Elegant Brain-inspired Header Bar
            BrainHeader(
                activeTab = uiState.activeTab,
                memoryCount = uiState.filteredMemories.size,
                onClearChat = { viewModel.clearChatHistory() },
                onClearMemories = { viewModel.clearAllMemories() }
            )

            // Dynamic view switching with crossfade transition
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = uiState.activeTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith
                                fadeOut(animationSpec = tween(220))
                    },
                    label = "TabTransition"
                ) { targetTab ->
                    when (targetTab) {
                        AppTab.CHAT -> ChatScreen(viewModel = viewModel, uiState = uiState)
                        AppTab.BRAIN_MEMORIES -> MemoryCoreScreen(viewModel = viewModel, uiState = uiState)
                        AppTab.MEMORY_GRAPH -> MemoryGraphScreen(viewModel = viewModel, uiState = uiState)
                    }
                }
            }
        }
    }
}

// ==========================================
// HEADER COMPONENT (NEURAL INTERFACE)
// ==========================================
@Composable
fun BrainHeader(
    activeTab: AppTab,
    memoryCount: Int,
    onClearChat: () -> Unit,
    onClearMemories: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = Color(0xFFCAC4D0),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Elegant brand active synapse marker icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF6750A4), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = "Neural Brain",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column {
                Text(
                    text = "Synapse AI",
                    fontSize = 18.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D1B20),
                    modifier = Modifier.testTag("app_title")
                )
                Text(
                    text = if (activeTab == AppTab.CHAT) "Omni-Memory Active" else "Neural Memory Bank",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF49454F)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Memory Count Badge in Lavender/Indigo Theme
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFEADDFF),
                border = BorderStroke(1.dp, Color(0x336750A4)),
                modifier = Modifier.testTag("synapse_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = "Active Nodes",
                        tint = Color(0xFF21005D),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$memoryCount Nodes",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF21005D)
                    )
                }
            }

            // More Options Dropdown
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(40.dp).testTag("header_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options Menu",
                        tint = Color(0xFF1D1B20)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(Color(0xFFFEF7FF))
                ) {
                    DropdownMenuItem(
                        text = { Text("Clear Chat History", color = Color(0xFF1D1B20)) },
                        leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFF49454F)) },
                        onClick = {
                            onClearChat()
                            showMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Wipe Memory Core", color = Color.Red) },
                        leadingIcon = { Icon(Icons.Default.AutoDelete, contentDescription = null, tint = Color.Red) },
                        onClick = {
                            onClearMemories()
                            showMenu = false
                        }
                    )
                }
            }
        }
    }
}

// ==========================================
// CHAT SCREEN LAYOUT
// ==========================================
@Composable
fun ChatScreen(viewModel: MemoryBrainViewModel, uiState: UiState) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var userMsgInput by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Suggestions shown in top row
    val suggestions = listOf(
        "What do you remember about me? 🤔",
        "Review my favorite things ⚡",
        "Who are my connections? 👥",
        "Summarize my short-term goals 💡"
    )

    // Scroll to bottom when a new message arrives
    LaunchedEffect(uiState.chatMessages.size, uiState.isGenerating) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Chat List
        if (uiState.chatMessages.isEmpty()) {
            // Emptystate Welcome
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.widthIn(max = 340.dp)
                ) {
                    // Neural Brain Glowing core - Soft Pastel Purple/Pink
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .drawBehind {
                                drawCircle(
                                    color = Color(0x33CAC4D0),
                                    radius = size.width / 1.4f
                                )
                                drawCircle(
                                    color = Color(0x55EADDFF),
                                    radius = size.width / 1.8f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = "Synaptic Pulse",
                            tint = Color(0xFF6750A4),
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Text(
                        text = "I am " + "Synapse AI",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D1B20),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "A personal chatbot equipped with a persistent memory database. Ask me to remember facts, personal tags, favorites, goals, or schedule items. Over time I develop perfect recall on who you are!",
                        fontSize = 13.sp,
                        color = Color(0xFF49454F),
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Tap a spark sample to start syncing:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6750A4)
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        suggestions.forEach { prompt ->
                            Card(
                                onClick = {
                                    viewModel.sendMessage(prompt)
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFCAC4D0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, tint = Color(0xFF6750A4), modifier = Modifier.size(16.dp))
                                    Text(text = prompt, color = Color(0xFF1D1B20), fontSize = 13.sp, fontWeight = FontWeight.Bold, overflow = TextOverflow.Ellipsis, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.chatMessages) { message ->
                    ChatMessageRow(msg = message)
                }

                // AI Generating state indicator
                if (uiState.isGenerating) {
                    item {
                        GeneratingMindIndicator()
                    }
                }
            }
        }

        // Suggestions sparks row (visible above input when active chat exists)
        if (uiState.chatMessages.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestions) { prompt ->
                    Surface(
                        onClick = { viewModel.sendMessage(prompt) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF3EDF7),
                        border = BorderStroke(1.dp, Color(0xFFCAC4D0))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, "Spark", tint = Color(0xFF6750A4), modifier = Modifier.size(12.dp))
                            Text(text = prompt.replace(" 🤔", "").replace(" ⚡", "").replace(" 👥", "").replace(" 💡", ""), color = Color(0xFF1D1B20), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Bottom Input Container - Rounded bar following HTML spec
        Surface(
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(56.dp)
                    .background(Color(0xFFF3EDF7), RoundedCornerShape(28.dp))
                    .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(28.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { /* Optional placeholder addition action */ },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add node",
                        tint = Color(0xFF49454F)
                    )
                }

                TextField(
                    value = userMsgInput,
                    onValueChange = { userMsgInput = it },
                    placeholder = { Text("What do you remember about...", color = Color(0x9949454F), fontSize = 14.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF1D1B20),
                        unfocusedTextColor = Color(0xFF1D1B20),
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (userMsgInput.isNotBlank()) {
                                viewModel.sendMessage(userMsgInput)
                                userMsgInput = ""
                                keyboardController?.hide()
                            }
                        }
                    ),
                    singleLine = true
                )

                Surface(
                    onClick = {
                        if (userMsgInput.isNotBlank()) {
                            viewModel.sendMessage(userMsgInput)
                            userMsgInput = ""
                            keyboardController?.hide()
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("submit_button"),
                    shape = CircleShape,
                    color = Color(0xFF6750A4),
                    shadowElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Send Message",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// INDIVIDUAL MESSAGE ITEM ROW
// ==========================================
@Composable
fun ChatMessageRow(msg: ChatMessage) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = when {
            msg.isStatusMessage -> Alignment.Center
            msg.isUser -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    ) {
        if (msg.isStatusMessage) {
            // Memory Extraction real-time logs - Proactive Recall Styled
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFF3EDF7),
                border = BorderStroke(1.dp, Color(0xFFE7E0EC)),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Brain Saved Memory",
                        tint = Color(0xFF6750A4),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = msg.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6750A4),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // General Message Balloon
            val bubbleShape = if (msg.isUser) {
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
            } else {
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
            }

            val containerColor = if (msg.isUser) {
                Color(0xFF6750A4) // Brand purple primary
            } else {
                Color(0xFFF3EDF7) // Soft lavendar/grey secondary
            }

            val textColor = if (msg.isUser) {
                Color.White
            } else {
                Color(0xFF1D1B20)
            }

            val subColor = if (msg.isUser) {
                Color(0xB3FFFFFF)
            } else {
                Color(0x991D1B20)
            }

            Surface(
                shape = bubbleShape,
                color = containerColor,
                shadowElevation = 1.dp,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = msg.text,
                        color = textColor,
                        fontSize = 14.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    val sentimentEmoji = when (msg.emotionalTone.lowercase()) {
                        "happy" -> "😊"
                        "sad" -> "😢"
                        "frustrated" -> "😤"
                        "excited" -> "🔥"
                        else -> ""
                    }
                    
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (msg.isUser && sentimentEmoji.isNotEmpty()) {
                            Text(
                                text = "$sentimentEmoji ${msg.emotionalTone}",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = subColor
                            )
                        }
                        Text(
                            text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(msg.timestamp)),
                            fontSize = 9.sp,
                            color = subColor
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// ACTIVE THINKING PROCESS INDICATOR
// ==========================================
@Composable
fun GeneratingMindIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "Pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Pulse"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Glowing thinking synapse core - Pastel style
        Box(
            modifier = Modifier
                .size(34.dp)
                .drawBehind {
                    drawCircle(
                        color = Color(0x33CAC4D0),
                        radius = (size.width / 2f) * scale
                    )
                }
                .background(Color(0xFFFEF7FF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Psychology,
                contentDescription = null,
                tint = Color(0xFF6750A4),
                modifier = Modifier.size(18.dp)
            )
        }

        Card(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF3EDF7)),
            modifier = Modifier.widthIn(max = 200.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Reflexing synapses...",
                    color = Color(0xCC1D1B20),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                DotPulsingAnimation()
            }
        }
    }
}

@Composable
fun DotPulsingAnimation() {
    val transition = rememberInfiniteTransition(label = "Dots")
    val dotCount = 3
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until dotCount) {
            val alpha by transition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 600,
                        delayMillis = i * 150,
                        easing = LinearEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "Dot-$i"
            )
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(Color(0xFF6750A4).copy(alpha = alpha), CircleShape)
            )
        }
    }
}

// ==========================================
// MEMORY CORE SCREEN (NEURAL FACT STORAGE)
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryCoreScreen(viewModel: MemoryBrainViewModel, uiState: UiState) {
    var showAddDialog by remember { mutableStateOf(false) }
    var manualFactText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Facts") }
    var customCategoryText by remember { mutableStateOf("") }
    var selectedEmotionalTone by remember { mutableStateOf("Neutral") }

    val categories by viewModel.categoriesFlow.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        // Search and Add layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Search field
            TextField(
                value = uiState.searchText,
                onValueChange = { viewModel.updateSearchText(it) },
                placeholder = { Text("Search my memory bank...", color = Color(0x9949454F), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF49454F)) },
                trailingIcon = {
                    if (uiState.searchText.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchText("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color(0xFF49454F))
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFFF3EDF7), RoundedCornerShape(24.dp))
                    .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(24.dp))
                    .testTag("memory_search_field"),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF1D1B20),
                    unfocusedTextColor = Color(0xFF1D1B20),
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )

            // Direct Manual Memory Addition
            IconButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFF6750A4), RoundedCornerShape(24.dp))
                    .testTag("add_memory_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Insert Fact", tint = Color.White)
            }
        }

        // Horizontal Category Filter Slideshow
        Text("Filter by Category:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6750A4), modifier = Modifier.padding(bottom = 2.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { category ->
                val isSelected = category == uiState.activeFilterCategory
                val outlineColor = if (isSelected) Color(0xFF6750A4) else Color(0xFFCAC4D0)
                val bgColor = if (isSelected) Color(0xFFEADDFF) else Color.White

                Surface(
                    onClick = { viewModel.selectFilterCategory(category) },
                    shape = RoundedCornerShape(18.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, outlineColor),
                    modifier = Modifier.testTag("category_pill_$category")
                ) {
                    Text(
                        text = category,
                        color = if (isSelected) Color(0xFF21005D) else Color(0xFF49454F),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Horizontal Emotion Filter Slideshow
        Text("Filter by Feeling / Emotion:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6750A4), modifier = Modifier.padding(bottom = 2.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(viewModel.emotionsList) { emotion ->
                val isSelected = emotion == uiState.activeFilterEmotion
                val outlineColor = if (isSelected) Color(0xFF6750A4) else Color(0xFFCAC4D0)
                val bgColor = if (isSelected) Color(0xFFEADDFF) else Color.White

                val emoji = when (emotion.lowercase()) {
                    "happy" -> "😊"
                    "sad" -> "😢"
                    "frustrated" -> "😤"
                    "excited" -> "🔥"
                    "neutral" -> "😐"
                    else -> "💬"
                }

                Surface(
                    onClick = { viewModel.selectFilterEmotion(emotion) },
                    shape = RoundedCornerShape(18.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, outlineColor),
                    modifier = Modifier.testTag("emotion_pill_$emotion")
                ) {
                    Text(
                        text = "$emoji $emotion",
                        color = if (isSelected) Color(0xFF21005D) else Color(0xFF49454F),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Horizontal Period Filter Slideshow
        Text("Filter by Synapse Sync Date:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6750A4), modifier = Modifier.padding(bottom = 2.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(viewModel.periodsList) { period ->
                val isSelected = period == uiState.activeFilterPeriod
                val outlineColor = if (isSelected) Color(0xFF6750A4) else Color(0xFFCAC4D0)
                val bgColor = if (isSelected) Color(0xFFEADDFF) else Color.White

                val emoji = when (period.lowercase()) {
                    "today" -> "🕒"
                    "this week" -> "📆"
                    "this month" -> "🗓️"
                    "older" -> "⏳"
                    else -> "📅"
                }

                Surface(
                    onClick = { viewModel.selectFilterPeriod(period) },
                    shape = RoundedCornerShape(18.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, outlineColor),
                    modifier = Modifier.testTag("period_pill_$period")
                ) {
                    Text(
                        text = "$emoji $period",
                        color = if (isSelected) Color(0xFF21005D) else Color(0xFF49454F),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // List of Memories
        if (uiState.filteredMemories.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = Color(0xFFCAC4D0),
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = if (uiState.searchText.isNotEmpty()) "No memory matches found." else "The memory core is pristine.",
                        color = Color(0xFF49454F),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    if (uiState.searchText.isEmpty()) {
                        Text(
                            text = "Talk with me or tap '+' to insert a long-term fact!",
                            color = Color(0xFF49454F),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(uiState.filteredMemories, key = { it.id }) { memory ->
                    MemoryNodeCard(
                        memory = memory,
                        onDelete = { viewModel.deleteMemory(memory.id) }
                    )
                }
            }
        }
    }

    // Manual Addition Modal dialog - Light beautiful M3 Dialog
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = Color(0xFF6750A4), modifier = Modifier.size(24.dp))
                    Text("Inject Brain Fact", color = Color(0xFF1D1B20), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Manually record a persistent fact inside your companion memory database.",
                        fontSize = 12.sp,
                        color = Color(0xFF49454F)
                    )

                    // Text Field for Fact
                    TextField(
                        value = manualFactText,
                        onValueChange = { manualFactText = it },
                        placeholder = { Text("e.g., I have an allergy to almonds and walnuts", color = Color(0xFF49454F).copy(alpha = 0.6f), fontSize = 13.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF3EDF7), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(12.dp))
                            .testTag("dialog_fact_input"),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF1D1B20),
                            unfocusedTextColor = Color(0xFF1D1B20),
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        singleLine = false,
                        maxLines = 3
                    )

                    // Dropdown / Category Picker Label
                    Text("Brain Synapse Category:", fontSize = 12.sp, color = Color(0xFF1D1B20), fontWeight = FontWeight.SemiBold)

                    // Category Pill Chooser FlowRow
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("People", "Events", "Topics", "Facts", "Miscellaneous").forEach { cat ->
                            val isChosen = cat == selectedCategory && customCategoryText.isBlank()
                            val chipBg = if (isChosen) Color(0xFF6750A4) else Color(0xFFF3EDF7)
                            val chipText = if (isChosen) Color.White else Color(0xFF49454F)

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(chipBg)
                                    .clickable { 
                                        selectedCategory = cat 
                                        customCategoryText = "" 
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("dialog_category_pill_$cat")
                            ) {
                                Text(text = cat, color = chipText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Optional User Custom Category text box
                    TextField(
                        value = customCategoryText,
                        onValueChange = { customCategoryText = it },
                        placeholder = { Text("Or write a custom category name...", color = Color(0xFF49454F).copy(alpha = 0.6f), fontSize = 12.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF3EDF7), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(12.dp))
                            .testTag("dialog_custom_category_input"),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF1D1B20),
                            unfocusedTextColor = Color(0xFF1D1B20),
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        singleLine = true
                    )

                    // Dropdown / Sentiment picker Label
                    Text("Vibe / Emotional Sentiment:", fontSize = 12.sp, color = Color(0xFF1D1B20), fontWeight = FontWeight.SemiBold)

                    // Sentiment selection FlowRow
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Neutral", "Happy", "Sad", "Frustrated", "Excited").forEach { tone ->
                            val isChosen = tone == selectedEmotionalTone
                            val chipBg = if (isChosen) Color(0xFF6750A4) else Color(0xFFF3EDF7)
                            val chipText = if (isChosen) Color.White else Color(0xFF49454F)

                            val emoji = when (tone.lowercase()) {
                                "happy" -> "😊"
                                "sad" -> "😢"
                                "frustrated" -> "😤"
                                "excited" -> "🔥"
                                else -> "😐"
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(chipBg)
                                    .clickable { selectedEmotionalTone = tone }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("dialog_emotion_pill_$tone")
                            ) {
                                Text(text = "$emoji $tone", color = chipText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (manualFactText.isNotBlank()) {
                            val finalCategory = if (customCategoryText.isNotBlank()) customCategoryText.trim() else selectedCategory
                            viewModel.addManualMemory(manualFactText, finalCategory, selectedEmotionalTone)
                            manualFactText = ""
                            customCategoryText = ""
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6750A4), contentColor = Color.White),
                    modifier = Modifier.testTag("dialog_save_button")
                ) {
                    Text("Inject Fact", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        manualFactText = ""
                        customCategoryText = ""
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF6750A4))
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Color(0xFFFEF7FF),
            shape = RoundedCornerShape(16.dp)
        )
    }
}

// ==========================================
// INDIVIDUAL MEMORY CARD COMPONENT
// ==========================================
@Composable
fun MemoryNodeCard(memory: PersonalMemory, onDelete: () -> Unit) {
    // Dynamic color coding based on categories for light Sleek theme
    val (primaryColor, icon) = when (memory.category.lowercase().trim()) {
        "people" -> Pair(Color(0xFF006874), Icons.Default.People)
        "events" -> Pair(Color(0xFFBA1A1A), Icons.Default.Event)
        "topics" -> Pair(Color(0xFF7D5260), Icons.Default.Lightbulb)
        "facts" -> Pair(Color(0xFF1D1B20), Icons.Default.Bookmark)
        "miscellaneous" -> Pair(Color(0xFF381E72), Icons.Default.Memory)
        else -> {
            val colors = listOf(Color(0xFF565E73), Color(0xFF4C604F), Color(0xFF79533B), Color(0xFF6D5C31), Color(0xFF3C6478))
            val index = Math.abs(memory.category.hashCode()) % colors.size
            Pair(colors[index], Icons.Default.Folder)
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFCAC4D0)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_item_card_${memory.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Circular icon representing category
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(primaryColor.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = memory.category,
                        tint = primaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Fact text and descriptive relative date
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = memory.category,
                            color = primaryColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (memory.isUserAdded) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFEADDFF),
                                border = BorderStroke(1.dp, Color(0x446750A4))
                            ) {
                                Text(
                                    text = "MANUAL",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF21005D),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Emotional Sentiment badge!
                        val emoji = when (memory.emotionalTone.lowercase()) {
                            "happy" -> "😊"
                            "sad" -> "😢"
                            "frustrated" -> "😤"
                            "excited" -> "🔥"
                            else -> "😐"
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = primaryColor.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.18f))
                        ) {
                            Text(
                                text = "$emoji ${memory.emotionalTone.uppercase()}",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = memory.factText,
                        color = Color(0xFF1D1B20),
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    // Format relative learned time
                    val dateStr = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(Date(memory.timestamp))
                    Text(
                        text = "Node synced: $dateStr",
                        color = Color(0xFF49454F),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Delete trash option
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(32.dp)
                    .align(Alignment.CenterVertically)
                    .testTag("delete_memory_${memory.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete Memory Node",
                    tint = Color(0xFFBA1A1A),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ==========================================
// BOTTOM NAVIGATION BAR
// ==========================================
@Composable
fun BrainBottomNavigation(activeTab: AppTab, onTabSelected: (AppTab) -> Unit) {
    NavigationBar(
        containerColor = Color(0xFFFEF7FF),
        tonalElevation = 8.dp,
        windowInsets = WindowInsets.navigationBars, // Proper bottom safe area offset
        modifier = Modifier.drawBehind {
            drawLine(
                color = Color(0xFFCAC4D0),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx()
            )
        }
    ) {
        NavigationBarItem(
            selected = activeTab == AppTab.CHAT,
            onClick = { onTabSelected(AppTab.CHAT) },
            icon = {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = "Sync Consciousness Chat"
                )
            },
            label = { Text("Consciousness", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF21005D),
                selectedTextColor = Color(0xFF21005D),
                unselectedIconColor = Color(0xFF49454F),
                unselectedTextColor = Color(0xFF49454F),
                indicatorColor = Color(0xFFEADDFF)
            ),
            modifier = Modifier.testTag("tab_button_chat")
        )

        NavigationBarItem(
            selected = activeTab == AppTab.BRAIN_MEMORIES,
            onClick = { onTabSelected(AppTab.BRAIN_MEMORIES) },
            icon = {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = "Memory Core Brain Bank"
                )
            },
            label = { Text("Memory Core", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF21005D),
                selectedTextColor = Color(0xFF21005D),
                unselectedIconColor = Color(0xFF49454F),
                unselectedTextColor = Color(0xFF49454F),
                indicatorColor = Color(0xFFEADDFF)
            ),
            modifier = Modifier.testTag("tab_button_memory")
        )

        NavigationBarItem(
            selected = activeTab == AppTab.MEMORY_GRAPH,
            onClick = { onTabSelected(AppTab.MEMORY_GRAPH) },
            icon = {
                Icon(
                    imageVector = Icons.Default.Hub,
                    contentDescription = "Memory Synaptic Graph"
                )
            },
            label = { Text("Memory Graph", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF21005D),
                selectedTextColor = Color(0xFF21005D),
                unselectedIconColor = Color(0xFF49454F),
                unselectedTextColor = Color(0xFF49454F),
                indicatorColor = Color(0xFFEADDFF)
            ),
            modifier = Modifier.testTag("tab_button_graph")
        )
    }
}

// ==========================================
// INTERACTIVE SYNAPTIC GRAPH VIEW
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryGraphScreen(viewModel: MemoryBrainViewModel, uiState: UiState) {
    if (uiState.allMemories.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF3EDF7)),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                border = BorderStroke(1.dp, Color(0xFF6750A4).copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("🧠", fontSize = 48.sp)
                    Text(
                        text = "Your Synaptic Grid is Empty",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF21005D)
                    )
                    Text(
                        text = "Memory links require at least one stored memory. Speak to your bot, or add manual facts in the 'Memory Core' tab to spawn brand new neural nodes!",
                        fontSize = 13.sp,
                        color = Color(0xFF49454F),
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        }
        return
    }

    var focusedMemoryId by remember { mutableStateOf<Int?>(null) }
    
    // Auto-select first memory if null or if focused memory was deleted
    val focusedMemory = uiState.allMemories.find { it.id == focusedMemoryId } ?: uiState.allMemories.first().also {
        focusedMemoryId = it.id
    }

    var showCreateLinkDialog by remember { mutableStateOf(false) }

    // Dynamic color coding based on categories
    val (focusedPrimaryColor, focusedIcon) = when (focusedMemory.category.lowercase().trim()) {
        "people" -> Pair(Color(0xFF006874), Icons.Default.People)
        "events" -> Pair(Color(0xFFBA1A1A), Icons.Default.Event)
        "topics" -> Pair(Color(0xFF7D5260), Icons.Default.Lightbulb)
        "facts" -> Pair(Color(0xFF1D1B20), Icons.Default.Bookmark)
        "miscellaneous" -> Pair(Color(0xFF381E72), Icons.Default.Memory)
        else -> {
            val colors = listOf(Color(0xFF565E73), Color(0xFF4C604F), Color(0xFF79533B), Color(0xFF6D5C31), Color(0xFF3C6478))
            val index = Math.abs(focusedMemory.category.hashCode()) % colors.size
            Pair(colors[index], Icons.Default.Folder)
        }
    }

    // Neighbors: find direct connections
    val localLinks = uiState.memoryLinks.filter { it.sourceId == focusedMemory.id || it.targetId == focusedMemory.id }
    
    val neighbors = localLinks.mapNotNull { link ->
        val otherId = if (link.sourceId == focusedMemory.id) link.targetId else link.sourceId
        val otherMem = uiState.allMemories.find { it.id == otherId }
        if (otherMem != null) {
            Pair(link.connectionType, otherMem)
        } else {
            null
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 1: Focused Node Core Details
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = focusedPrimaryColor.copy(alpha = 0.05f)),
                border = BorderStroke(1.5.dp, focusedPrimaryColor.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth().testTag("focused_node_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = focusedPrimaryColor.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = focusedIcon,
                                    contentDescription = focusedMemory.category,
                                    tint = focusedPrimaryColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = focusedMemory.category.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = focusedPrimaryColor
                                )
                            }
                        }

                        // Sentiment
                        val emoji = when (focusedMemory.emotionalTone.lowercase()) {
                            "happy" -> "😊"
                            "sad" -> "😢"
                            "frustrated" -> "😤"
                            "excited" -> "🔥"
                            else -> "😐"
                        }
                        Text(
                            text = "$emoji ${focusedMemory.emotionalTone.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = focusedPrimaryColor
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = focusedMemory.factText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1D1B20)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateLinkDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6750A4)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).testTag("forge_synapse_button")
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Forge Link", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.deleteMemory(focusedMemory.id)
                            },
                            border = BorderStroke(1.dp, Color(0xFFBA1A1A)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFBA1A1A)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).testTag("delete_node_button")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Prune Fact", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section 2: Interactive Egocentric Vector Canvas Board
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF3EDF7).copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, Color(0xFFCAC4D0).copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .testTag("ego_canvas_board")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "Interactive Neural Tapestry",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6750A4),
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp)
                    )
                    Text(
                        text = "Tap any peripheral bubble to shift focus and trigger chain recall",
                        fontSize = 9.sp,
                        color = Color(0xFF49454F),
                        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        val density = LocalDensity.current
                        val widthDp = maxWidth
                        val heightDp = maxHeight
                        val cx = widthDp / 2
                        val cy = heightDp / 2

                        // Map node positions radial geometry
                        val radiusMap = 80.dp
                        val outerRadiusMap = 140.dp

                        val nodePositions = mutableListOf<NodePosition>()
                        nodePositions.add(NodePosition(focusedMemory, cx, cy, isFocused = true, isNeighbor = false))

                        neighbors.forEachIndexed { index, (relType, other) ->
                            val angle = index * (2 * Math.PI / neighbors.size)
                            val dx = radiusMap * cos(angle).toFloat()
                            val dy = radiusMap * sin(angle).toFloat()
                            nodePositions.add(
                                NodePosition(
                                    other,
                                    cx + dx,
                                    cy + dy,
                                    isFocused = false,
                                    isNeighbor = true,
                                    relationLabel = relType
                                )
                            )
                        }

                        // Put up to 4 unrelated memories in the outer shell
                        val neighborsIds = neighbors.map { it.second.id }.toSet()
                        val unrelated = uiState.allMemories.filter {
                            it.id != focusedMemory.id && !neighborsIds.contains(it.id)
                        }.take(4)

                        unrelated.forEachIndexed { index, other ->
                            val angle = index * (2 * Math.PI / unrelated.size) + (Math.PI / 4)
                            val dx = outerRadiusMap * cos(angle).toFloat()
                            val dy = outerRadiusMap * sin(angle).toFloat()
                            nodePositions.add(
                                NodePosition(
                                    other,
                                    cx + dx,
                                    cy + dy,
                                    isFocused = false,
                                    isNeighbor = false
                                )
                            )
                        }

                        // 1. Draw Axon Axolotl connector lines using core Canvas library
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            val cxPx = with(density) { cx.toPx() }
                            val cyPx = with(density) { cy.toPx() }

                            nodePositions.filter { it.isNeighbor }.forEach { pos ->
                                val targetXPx = with(density) { pos.x.toPx() }
                                val targetYPx = with(density) { pos.y.toPx() }

                                // Render dash effect connections
                                drawLine(
                                    color = Color(0xFF6750A4).copy(alpha = 0.45f),
                                    start = Offset(cxPx, cyPx),
                                    end = Offset(targetXPx, targetYPx),
                                    strokeWidth = 4f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                )
                            }
                        }

                        // 2. Draw relationship overlays in-between
                        nodePositions.filter { it.isNeighbor }.forEach { pos ->
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = (cx + pos.x) / 2 - 35.dp,
                                        y = (cy + pos.y) / 2 - 9.dp
                                    )
                                    .width(70.dp)
                                    .background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                                    .border(0.5.dp, Color(0xFF6750A4).copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                    .padding(vertical = 1.dp)
                            ) {
                                Text(
                                    text = pos.relationLabel,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6750A4),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // 3. Render Bubbles as beautifully styled custom M3 chips
                        nodePositions.forEach { pos ->
                            val bubbleBgColor = when {
                                pos.isFocused -> Color(0xFF6750A4)
                                pos.isNeighbor -> Color(0xFFEADDFF)
                                else -> Color(0xFFF3EDF7)
                            }
                            val textNodeColor = if (pos.isFocused) Color.White else Color(0xFF21005D)
                            val borderNodeStroke = if (pos.isFocused) {
                                BorderStroke(2.dp, Color(0xFF21005D))
                            } else {
                                BorderStroke(1.dp, Color(0xFFCAC4D0).copy(alpha = 0.7f))
                            }

                            val emojiSymbol = when (pos.memory.category.lowercase().trim()) {
                                "people" -> "👥"
                                "events" -> "📅"
                                "topics" -> "💡"
                                "facts" -> "📌"
                                else -> "🧠"
                            }

                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = pos.x - 45.dp,
                                        y = pos.y - 20.dp
                                    )
                                    .width(90.dp)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bubbleBgColor)
                                    .border(borderNodeStroke.width, borderNodeStroke.brush, RoundedCornerShape(10.dp))
                                    .clickable { focusedMemoryId = pos.memory.id }
                                    .padding(4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$emojiSymbol ${pos.memory.category.uppercase()}",
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textNodeColor.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = pos.memory.factText,
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = textNodeColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 8.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Detailed Associated Neighbors (Direct Synapses)
        item {
            Text(
                text = "Extended Recall Axons (${neighbors.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF6750A4),
                modifier = Modifier.padding(bottom = 2.dp)
            )

            if (neighbors.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .background(Color(0xFFF3EDF7), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No synaptic pathways built yet. Click 'Forge Link' to connect this core memory to other associated knowledge!",
                        fontSize = 11.sp,
                        color = Color(0xFF49454F),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    neighbors.forEach { (rel, other) ->
                        val (neighColor, neighIcon) = when (other.category.lowercase().trim()) {
                            "people" -> Pair(Color(0xFF006874), Icons.Default.People)
                            "events" -> Pair(Color(0xFFBA1A1A), Icons.Default.Event)
                            "topics" -> Pair(Color(0xFF7D5260), Icons.Default.Lightbulb)
                            "facts" -> Pair(Color(0xFF1D1B20), Icons.Default.Bookmark)
                            "miscellaneous" -> Pair(Color(0xFF381E72), Icons.Default.Memory)
                            else -> {
                                val colors = listOf(Color(0xFF565E73), Color(0xFF4C604F), Color(0xFF79533B), Color(0xFF6D5C31), Color(0xFF3C6478))
                                val idx = Math.abs(other.category.hashCode()) % colors.size
                                Pair(colors[idx], Icons.Default.Folder)
                            }
                        }

                        Card(
                            onClick = { focusedMemoryId = other.id },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, neighColor.copy(alpha = 0.2f)),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("neighbor_card_${other.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(neighColor.copy(alpha = 0.1f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = neighIcon,
                                        contentDescription = null,
                                        tint = neighColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = other.category.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = neighColor
                                        )
                                        Text(
                                            text = "• Axon label:",
                                            fontSize = 9.sp,
                                            color = Color(0xFF49454F)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFFEADDFF)
                                        ) {
                                            Text(
                                                text = rel.uppercase(),
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF21005D),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = other.factText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF1D1B20),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            viewModel.deleteMemoryLink(focusedMemory.id, other.id)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Sever Link",
                                            tint = Color(0xFFBA1A1A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color(0xFF49454F),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Link Creation Dialog
    if (showCreateLinkDialog) {
        // Find other candidate memories to construct pathways
        val currentConnectedIds = neighbors.map { it.second.id }.toSet()
        val linkCandidates = uiState.allMemories.filter {
            it.id != focusedMemory.id && !currentConnectedIds.contains(it.id)
        }

        var selectedTargetId by remember { mutableStateOf<Int?>(linkCandidates.firstOrNull()?.id) }
        var inputRelationType by remember { mutableStateOf("Associated") }

        AlertDialog(
            onDismissRequest = { showCreateLinkDialog = false },
            title = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFF6750A4))
                    Text("Forge Synaptic Axon", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Build a connection pathway from your active fact:\n\"${focusedMemory.factText}\"",
                        fontSize = 11.sp,
                        color = Color(0xFF49454F)
                    )

                    if (linkCandidates.isEmpty()) {
                        Text(
                            text = "No other memories are available to connect to. Please store another fact first!",
                            color = Color(0xFFBA1A1A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text("Connect with Memory Fact:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(8.dp))
                                .padding(4.dp)
                        ) {
                            LazyColumn {
                                items(linkCandidates) { cand ->
                                    val isSelected = cand.id == selectedTargetId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isSelected) Color(0xFFEADDFF) else Color.Transparent)
                                            .clickable { selectedTargetId = cand.id }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { selectedTargetId = cand.id }
                                        )
                                        Text(
                                            text = "[${cand.category}] ${cand.factText}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF1D1B20),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Text("Synaptic Association (e.g. Leads to, Related, Speaks of):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                        // Presets
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("Associated", "Related", "Detail of", "Triggers", "Co-occurrence").forEach { type ->
                                val isChosen = inputRelationType == type
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isChosen) Color(0xFF6750A4) else Color(0xFFF3EDF7))
                                        .clickable { inputRelationType = type }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = type,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isChosen) Color.White else Color(0xFF49454F)
                                    )
                                }
                            }
                        }

                        TextField(
                            value = inputRelationType,
                            onValueChange = { inputRelationType = it },
                            placeholder = { Text("Or type connection type...", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF3EDF7), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(8.dp)),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = selectedTargetId
                        if (target != null && inputRelationType.isNotBlank()) {
                            viewModel.addMemoryLink(focusedMemory.id, target, inputRelationType.trim())
                            showCreateLinkDialog = false
                        }
                    },
                    enabled = selectedTargetId != null,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6750A4)),
                    modifier = Modifier.testTag("dialog_forge_button")
                ) {
                    Text("Forge Axon", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateLinkDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF6750A4))
                ) {
                    Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

data class NodePosition(
    val memory: PersonalMemory,
    val x: androidx.compose.ui.unit.Dp,
    val y: androidx.compose.ui.unit.Dp,
    val isFocused: Boolean,
    val isNeighbor: Boolean,
    val relationLabel: String = ""
)
