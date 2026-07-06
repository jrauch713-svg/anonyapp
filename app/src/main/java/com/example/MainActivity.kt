package com.example

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto.CryptoHelper
import com.example.crypto.TorHelper
import com.example.crypto.TorResponse
import com.example.crypto.TorRoutingService
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.KeyPair
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.absoluteValue
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Callback
import okhttp3.Call
import okhttp3.Response
import java.io.IOException
import java.security.MessageDigest

fun sha256(input: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    val digest = md.digest(input.toByteArray(Charsets.UTF_8))
    return digest.fold("") { str, it -> str + "%02x".format(it) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize background Tor routing status daemon
        try {
            val serviceIntent = Intent(this, TorRoutingService::class.java).apply {
                action = TorRoutingService.ACTION_REFRESH_STATUS
            }
            startService(serviceIntent)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Failed to start TorRoutingService: ${e.message}")
        }

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.systemBars
                ) { innerPadding ->
                    AnonymityLabApp(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }
}

enum class ActiveTab(val title: String, val icon: ImageVector) {
    VIRTUAL_OS("Virtual OS", Icons.Default.Computer),
    PGP_CHAT("PGP Chat", Icons.Default.Chat),
    MONERO_HUB("Monero XMR", Icons.Default.Lock),
    PRIVACY_CONTRACT("ZK Contracts", Icons.Default.Done)
}

// ==========================================
// EDUCATIONAL INSIGHTS GLOSSARY DEFINITIONS
// ==========================================
data class CryptotermDefinition(
    val id: String,
    val term: String,
    val category: String,
    val shortDef: String,
    val longDef: String,
    val icon: ImageVector,
    val color: Color
)

val CryptotermRegistry = listOf(
    CryptotermDefinition(
        id = "ring_signatures",
        term = "Ring Signatures",
        category = "Privacy & Identity",
        shortDef = "Combines your signature with decoys to hide the sender.",
        longDef = "A type of digital signature that can be performed by any member of a group of users that each have keys. It makes it computationally impossible to determine which of the group's keys was used to produce the signature. This provides strong sender untraceability in networks like Monero.",
        icon = Icons.Default.Refresh,
        color = KryptonGreen
    ),
    CryptotermDefinition(
        id = "stealth_addresses",
        term = "Stealth Addresses",
        category = "Privacy & Destination",
        shortDef = "Generates one-time keys per transaction to hide the receiver.",
        longDef = "A privacy-enhancing technology that requires the sender to generate unique, one-time destination addresses for every transaction on behalf of the recipient. This prevents any external blockchain observer from linking multiple incoming transactions to a single public wallet address, hiding the recipient.",
        icon = Icons.Default.Lock,
        color = LaserCyan
    ),
    CryptotermDefinition(
        id = "ring_ct",
        term = "RingCT",
        category = "Privacy & Value",
        shortDef = "Conceals transaction values mathematically using zero-knowledge.",
        longDef = "Ring Confidential Transactions (RingCT) is the protocol upgrade used to hide transaction amounts. It uses cryptographic commitments (Pedersen Commitments) and range proofs (Bulletproofs) to mathematically prove that the sum of inputs equals the sum of outputs without revealing the actual values traded.",
        icon = Icons.Default.ShoppingCart,
        color = TerminalAmber
    ),
    CryptotermDefinition(
        id = "zkp",
        term = "Zero-Knowledge Proofs",
        category = "Advanced Cryptography",
        shortDef = "Proves mathematical statements without revealing underlying data.",
        longDef = "Zero-Knowledge Proofs (ZKPs) allow one party (the prover) to prove to another party (the verifier) that a statement is true, without revealing any info beyond the statement's validity. In privacy contracts, they ensure state transitions are authentic without exposing balance, address, or transaction parameters.",
        icon = Icons.Default.Done,
        color = KryptonGreen
    ),
    CryptotermDefinition(
        id = "pgp",
        term = "PGP Encryption",
        category = "Secure Messaging",
        shortDef = "Asymmetric encryption/signing program for secure messaging.",
        longDef = "Pretty Good Privacy (PGP) uses asymmetric public-key cryptography to encrypt, decrypt, and sign messaging payloads. It guarantees confidentiality (only the private key holder can read the payload) and authenticity (signatures verify who authored the payload without exposing key secrets).",
        icon = Icons.Default.VpnKey,
        color = KryptonGreen
    ),
    CryptotermDefinition(
        id = "tor_routing",
        term = "Onion Routing (Tor)",
        category = "Network Privacy",
        shortDef = "Bounces encrypted traffic through three nodes to mask IP location.",
        longDef = "Onion Routing encrypts and relays network packets through successive volunteer-run nodes. Each relay node only decrypts enough to know the next destination, ensuring that no single node knows both the origin and final destination of the connection, completely masking the user's IP address.",
        icon = Icons.Default.Router,
        color = LaserCyan
    )
)

@Composable
fun CryptotermTooltip(
    termId: String,
    termName: String,
    shortDef: String,
    color: Color,
    onOpenDrawerWithTerm: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isTapped by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .hoverable(interactionSource)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isTapped = !isTapped
            }
    ) {
        content()

        if (isHovered || isTapped) {
            Popup(
                alignment = Alignment.BottomCenter,
                onDismissRequest = { isTapped = false },
                offset = IntOffset(0, 15)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .width(220.dp)
                        .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .clickable {
                            isTapped = false
                            onOpenDrawerWithTerm(termId)
                        }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = termName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = color,
                                fontFamily = FontFamily.Monospace
                            )
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "More Info",
                                tint = color,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        Text(
                            text = shortDef,
                            fontSize = 10.sp,
                            color = TextWhite,
                            lineHeight = 12.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tap to view full insights ↗",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = color.copy(alpha = 0.8f),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AnonymityLabApp(modifier: Modifier = Modifier) {
    var currentTab by rememberSaveable { mutableStateOf(ActiveTab.VIRTUAL_OS) }
    val context = LocalContext.current
    val pgpViewModel: com.example.crypto.data.PgpKeyViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

    var showInsightsDrawer by remember { mutableStateOf(false) }
    var selectedInsightTerm by remember { mutableStateOf<String?>(null) }

    val openInsightsWithTerm = { termId: String ->
        selectedInsightTerm = termId
        showInsightsDrawer = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SpaceDark)
        ) {
            // App Header
            AppHeader(
                onResetKeys = {
                    pgpViewModel.generateAndSaveKeyPair(
                        alias = "Default Key " + (100..999).random(),
                        userName = "Operator",
                        email = "operator@tails.net",
                        keySize = 1024
                    ) { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                isGeneratingKeys = false,
                onOpenInsights = {
                    showInsightsDrawer = true
                }
            )

            // Main Screen Content based on selected Tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (currentTab) {
                    ActiveTab.VIRTUAL_OS -> VirtualOSScreen(onOpenInsightsWithTerm = openInsightsWithTerm)
                    ActiveTab.PGP_CHAT -> PgpChatScreen(pgpViewModel = pgpViewModel, onOpenInsightsWithTerm = openInsightsWithTerm)
                    ActiveTab.MONERO_HUB -> MoneroHubScreen(pgpViewModel = pgpViewModel, onOpenInsightsWithTerm = openInsightsWithTerm)
                    ActiveTab.PRIVACY_CONTRACT -> PrivacyContractScreen(pgpViewModel = pgpViewModel, onOpenInsightsWithTerm = openInsightsWithTerm)
                }
            }

            // Bottom Navigation Tab Bar
            NavigationBar(
                containerColor = SlateDeep,
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                ActiveTab.values().forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (selected) KryptonGreen else TextMuted
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) KryptonGreen else TextMuted
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = SlateDeep.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.testTag("tab_nav_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Custom Slide-out Educational Insights Drawer Overlay
        AnimatedVisibility(
            visible = showInsightsDrawer,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> fullWidth }
            ) + androidx.compose.animation.fadeIn(),
            exit = slideOutHorizontally(
                targetOffsetX = { fullWidth -> fullWidth }
            ) + androidx.compose.animation.fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        showInsightsDrawer = false
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(320.dp)
                        .align(Alignment.CenterEnd)
                        .background(SpaceDark)
                        .border(1.dp, LaserCyan.copy(alpha = 0.2f), RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                        .clickable(enabled = false) {} // Prevent clicking through to main content
                ) {
                    var searchQuery by remember { mutableStateOf("") }
                    val filteredTerms = CryptotermRegistry.filter {
                        it.term.contains(searchQuery, ignoreCase = true) ||
                        it.category.contains(searchQuery, ignoreCase = true) ||
                        it.shortDef.contains(searchQuery, ignoreCase = true)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Drawer Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "EDUCATIONAL GLOSSARY",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LaserCyan,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Cryptographic Definitions",
                                    fontSize = 10.sp,
                                    color = TextMuted
                                )
                            }
                            IconButton(
                                onClick = { showInsightsDrawer = false },
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(SlateDeep)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Insights",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search glossary...", fontSize = 11.sp, color = TextMuted) },
                            textStyle = TextStyle(fontSize = 11.sp, color = TextWhite),
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = "Search", tint = TextMuted, modifier = Modifier.size(16.dp))
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LaserCyan,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.3f),
                                unfocusedContainerColor = SlateDeep,
                                focusedContainerColor = SlateDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("insights_search_bar")
                        )

                        // Terms List
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            filteredTerms.forEach { term ->
                                val isSelected = term.id == selectedInsightTerm
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) term.color.copy(alpha = 0.12f) else SlateDeep
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) term.color else TextMuted.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            selectedInsightTerm = if (isSelected) null else term.id
                                        }
                                        .testTag("insight_term_${term.id}")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(term.color.copy(alpha = 0.15f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = term.icon,
                                                    contentDescription = term.term,
                                                    tint = term.color,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = term.term,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = term.color,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                                Text(
                                                    text = term.category.uppercase(),
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextMuted,
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = term.shortDef,
                                            fontSize = 10.sp,
                                            color = TextWhite,
                                            lineHeight = 13.sp
                                        )

                                        // Expanded Detailed Definition
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(1.dp)
                                                    .background(term.color.copy(alpha = 0.2f))
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = term.longDef,
                                                fontSize = 10.sp,
                                                color = TextMuted,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredTerms.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No matching privacy terms found.",
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppHeader(onResetKeys: () -> Unit, isGeneratingKeys: Boolean, onOpenInsights: () -> Unit) {
    Surface(
        color = SlateDeep,
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(KryptonGreen.copy(alpha = 0.15f))
                        .border(1.dp, KryptonGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Security Shield Logo",
                        tint = KryptonGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "ANONYMITY LAB",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = KryptonGreen,
                        letterSpacing = 1.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Cypherpunk Security Sandbox",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Educational Insights toggle
                IconButton(
                    onClick = onOpenInsights,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SlateDeep)
                        .border(1.dp, LaserCyan.copy(alpha = 0.4f), CircleShape)
                        .testTag("open_insights_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Educational Insights",
                        tint = LaserCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onResetKeys,
                    enabled = !isGeneratingKeys,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SlateDeep)
                        .border(1.dp, KryptonGreen.copy(alpha = 0.3f), CircleShape)
                        .testTag("reset_identities_button")
                ) {
                    if (isGeneratingKeys) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = KryptonGreen,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Regenerate Keys",
                            tint = KryptonGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// VIRTUALIZED OS SUITE SCREEN
// ==========================================
@Composable
fun VirtualOSScreen(onOpenInsightsWithTerm: ((String) -> Unit)? = null) {
    var activeOsSubTab by rememberSaveable { mutableStateOf(0) } // 0 = OS Simulation, 1 = Orbot Router

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceDark)
    ) {
        // Sub-Tabs for Simulation vs. Real Orbot Routing
        TabRow(
            selectedTabIndex = activeOsSubTab,
            containerColor = SlateDeep,
            contentColor = KryptonGreen
        ) {
            Tab(
                selected = activeOsSubTab == 0,
                onClick = { activeOsSubTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Computer,
                            contentDescription = "Sim",
                            modifier = Modifier.size(16.dp),
                            tint = if (activeOsSubTab == 0) KryptonGreen else TextMuted
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Amnesic Simulator",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (activeOsSubTab == 0) KryptonGreen else TextMuted
                        )
                    }
                },
                modifier = Modifier.testTag("os_subtab_simulator")
            )
            Tab(
                selected = activeOsSubTab == 1,
                onClick = { activeOsSubTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Router,
                            contentDescription = "Router",
                            modifier = Modifier.size(16.dp),
                            tint = if (activeOsSubTab == 1) KryptonGreen else TextMuted
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Real Tor & Orbot",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (activeOsSubTab == 1) KryptonGreen else TextMuted
                        )
                    }
                },
                modifier = Modifier.testTag("os_subtab_real_tor")
            )
        }

        if (activeOsSubTab == 0) {
            VirtualOSSimulationContent()
        } else {
            OrbotTorProxyRouterContent(onOpenInsightsWithTerm)
        }
    }
}

@Composable
fun VirtualOSSimulationContent() {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var terminalLogs by remember { mutableStateOf<List<String>>(listOf("SYSTEM READY. TAP AN ACTION BELOW TO SPOOL ENVIRONMENT SIMULATION.")) }
    var isSimulating by remember { mutableStateOf(false) }
    var showArchitectureDiagram by remember { mutableStateOf(false) }

    fun addLog(msg: String) {
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        val timestamp = sdf.format(Date())
        terminalLogs = terminalLogs + "[$timestamp] $msg"
    }

    fun clearLogs() {
        terminalLogs = listOf("TERMINAL FLUSHED. READY.")
    }

    fun runTailsBoot() {
        if (isSimulating) return
        isSimulating = true
        clearLogs()
        scope.launch {
            addLog("Tails OS: Initializing amnesic live environment spooling...")
            delay(600)
            addLog("Tails OS: Unmounting host writable directories...")
            delay(500)
            addLog("Tails OS: Spoofing system MAC address (random hash applied: 4F:9E:C1:...)")
            delay(700)
            addLog("Tails OS: Configuring ramdisk swap partition. Disabling secondary physical block storage write permissions...")
            delay(800)
            addLog("Tails OS: Opening cryptographically isolated Tor circuit...")
            delay(600)
            addLog("Tor Project: Establishing onion circuit hop-1 [GuardNode -> DE]")
            delay(500)
            addLog("Tor Project: Establishing onion circuit hop-2 [MiddleNode -> IS]")
            delay(500)
            addLog("Tor Project: Establishing onion circuit hop-3 [ExitNode -> CH]")
            delay(700)
            addLog("Tails OS: Network successfully routed through Tor. Host IP fully concealed.")
            delay(400)
            addLog("SYSTEM BOOT COMPLETED. Tails desktop loaded inside volatile RAM-only layer.")
            isSimulating = false
        }
    }

    fun runTailsPanic() {
        if (isSimulating) return
        isSimulating = true
        scope.launch {
            addLog("!!! PANIC PROTOCOL TRIGGERED !!!")
            delay(400)
            addLog("Tails OS: Flushing temporary filesystem cache...")
            delay(400)
            addLog("Tails OS: Actively overwriting volatile RAM allocations with cryptographically random zeros...")
            delay(700)
            addLog("Tails OS: Detaching physical memory blocks. Halting processor.")
            delay(500)
            addLog("SYSTEM STATE WIPED. ZERO TRAIL REMAINS ON DEVICE DRIVES.")
            isSimulating = false
        }
    }

    fun runWhonixLink() {
        if (isSimulating) return
        isSimulating = true
        clearLogs()
        scope.launch {
            addLog("Whonix OS: Initializing Dual-VM sandbox isolation...")
            delay(500)
            addLog("Whonix: Spooling Gateway VM [Tor Service Controller]")
            delay(600)
            addLog("Whonix: Spooling Workstation VM [Completely Isolated OS Desktop]")
            delay(700)
            addLog("Whonix-Gateway: Connecting to local Tor daemon...")
            delay(500)
            addLog("Whonix-Workstation: Establishing private internal network host link to Gateway...")
            delay(600)
            addLog("Whonix-Workstation: Disabling standard ethernet configuration. Forcing all DNS requests to resolve via Whonix-Gateway local Tor socket.")
            delay(800)
            addLog("Whonix Security Audit: Workstation has no direct access to host network drivers. Local IP leakages are physically impossible!")
            delay(400)
            addLog("DUAL-VM SECURE LINK COMPLETED. Sandbox operational.")
            isSimulating = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Explanatory Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateDeep),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Computer,
                        contentDescription = "System Simulation",
                        tint = KryptonGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Amnesic & Isolated OS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Android sandboxes prevent launching full x86 virtual machines (like Tails or Whonix) natively without complex root configurations and performance loss. However, you can study and simulate their extreme routing principles below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    lineHeight = 20.sp
                )
            }
        }

        // Action controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { runTailsBoot() },
                enabled = !isSimulating,
                colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tails_boot_button"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Tails Boot", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Button(
                onClick = { runWhonixLink() },
                enabled = !isSimulating,
                colors = ButtonDefaults.buttonColors(containerColor = LaserCyan, contentColor = SpaceDark),
                modifier = Modifier
                    .weight(1f)
                    .testTag("whonix_boot_button"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Whonix Link", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Button(
                onClick = { runTailsPanic() },
                enabled = !isSimulating,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = TextWhite),
                modifier = Modifier
                    .weight(1f)
                    .testTag("panic_wipe_button"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Panic Wipe", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Terminal Console output
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, KryptonGreen.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .background(Color.Black)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isSimulating) KryptonGreen else TextMuted)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ANONYMOUS KERNEL SIMULATOR",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = KryptonGreen
                    )
                }

                Text(
                    text = "CLEAR",
                    modifier = Modifier
                        .clickable { clearLogs() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                terminalLogs.forEach { log ->
                    Text(
                        text = log,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = if (log.contains("PANIC") || log.contains("!!!")) ErrorRed else if (log.contains("COMPLETED") || log.contains("Network")) KryptonGreen else TextWhite,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Diagram Expansion Button
        Button(
            onClick = { showArchitectureDiagram = !showArchitectureDiagram },
            colors = ButtonDefaults.buttonColors(containerColor = SlateDeep, contentColor = TextWhite),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, TextMuted.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(
                imageVector = if (showArchitectureDiagram) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = "Toggle Diagram"
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (showArchitectureDiagram) "Hide Isolation Diagram" else "Show Whonix Isolation Diagram")
        }

        AnimatedVisibility(visible = showArchitectureDiagram) {
            WhonixIsolationDiagram()
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun OrbotTorProxyRouterContent(onOpenInsightsWithTerm: ((String) -> Unit)? = null) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Observe service state
    val serviceState by TorRoutingService.serviceState.collectAsState()

    // Diagnostic state mapped from Service State
    val socksPortAlive = serviceState.isSocksPortOpen
    val httpPortAlive = serviceState.isHttpPortOpen
    val isProbing = serviceState.isCheckingIp

    // Routing configuration
    var selectedProxyType by remember { mutableStateOf("SOCKS") } // SOCKS, HTTP, DIRECT
    var customPortString by remember { mutableStateOf(serviceState.socksPort.toString()) }
    var targetUrl by remember { mutableStateOf("https://check.torproject.org/api/ip") }

    // Request execution state
    var isFetching by remember { mutableStateOf(false) }
    var torResponse by remember { mutableStateOf<TorResponse?>(null) }

    // Update SOCKS port input when service changes it
    LaunchedEffect(serviceState.socksPort) {
        customPortString = serviceState.socksPort.toString()
    }

    fun triggerProbe() {
        val serviceIntent = Intent(context, TorRoutingService::class.java).apply {
            action = TorRoutingService.ACTION_REFRESH_STATUS
        }
        context.startService(serviceIntent)
        Toast.makeText(context, "Triggering routing service health check...", Toast.LENGTH_SHORT).show()
    }

    fun triggerTorFetch() {
        if (targetUrl.isEmpty()) {
            Toast.makeText(context, "Enter a destination URL", Toast.LENGTH_SHORT).show()
            return
        }
        isFetching = true
        torResponse = null
        scope.launch {
            val port = if (selectedProxyType == "SOCKS") {
                customPortString.toIntOrNull() ?: serviceState.socksPort
            } else {
                serviceState.httpPort
            }
            torResponse = TorHelper.fetchUrlViaTor(
                urlStr = targetUrl,
                proxyType = selectedProxyType,
                proxyPort = port
            )
            isFetching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Tor Core concept
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateDeep),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Router,
                        contentDescription = "Tor Router",
                        tint = KryptonGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Orbot Proxy Integration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column {
                    Text(
                        text = "Android sandboxes prevent running standard Tor binary processes natively without system-wide overhead and battery-drain. This console integrates with Orbot (the official Tor Client for Android), routing outbound sandbox traffic through local ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (onOpenInsightsWithTerm != null) {
                        CryptotermTooltip(
                            termId = "tor_routing",
                            termName = "Onion Routing (Tor)",
                            shortDef = "Bounces encrypted traffic through three nodes to mask IP location.",
                            color = LaserCyan,
                            onOpenDrawerWithTerm = onOpenInsightsWithTerm
                        ) {
                            Text(
                                text = "Onion Routing / Tor SOCKS5 and HTTP proxy daemons ↗",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LaserCyan,
                                fontWeight = FontWeight.Bold,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                lineHeight = 18.sp
                            )
                        }
                    } else {
                        Text(
                            text = "local Tor SOCKS5 and HTTP proxy daemons.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // Live Port Diagnostics Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateDeep),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "LOCAL TOR DAEMON DIAGNOSTICS",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = KryptonGreen
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // SOCKS5 Status Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .border(0.5.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "SOCKS5 Proxy",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Port ${customPortString}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (socksPortAlive) {
                                            true -> KryptonGreen
                                            false -> ErrorRed
                                            null -> TextMuted
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (socksPortAlive) {
                                    true -> "Active"
                                    false -> "Offline"
                                    null -> "Testing..."
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (socksPortAlive) {
                                    true -> KryptonGreen
                                    false -> ErrorRed
                                    null -> TextMuted
                                }
                            )
                        }
                    }

                    // HTTP Proxy Status Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .border(0.5.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "HTTP Proxy",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Port 8118",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (httpPortAlive) {
                                            true -> KryptonGreen
                                            false -> ErrorRed
                                            null -> TextMuted
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (httpPortAlive) {
                                    true -> "Active"
                                    false -> "Offline"
                                    null -> "Testing..."
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (httpPortAlive) {
                                    true -> KryptonGreen
                                    false -> ErrorRed
                                    null -> TextMuted
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Optional Custom SOCKS Port text field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedTextField(
                        value = customPortString,
                        onValueChange = { customPortString = it },
                        label = { Text("Custom SOCKS Port", fontSize = 10.sp, color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite,
                            focusedBorderColor = KryptonGreen,
                            unfocusedBorderColor = TextMuted.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier
                            .width(140.dp)
                            .height(50.dp)
                            .testTag("custom_socks_port_input"),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    )

                    Button(
                        onClick = { triggerProbe() },
                        enabled = !isProbing,
                        colors = ButtonDefaults.buttonColors(containerColor = SlateDeep, contentColor = TextWhite),
                        modifier = Modifier
                            .border(1.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .height(40.dp)
                            .testTag("probe_ports_button")
                    ) {
                        if (isProbing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = TextWhite, strokeWidth = 1.5.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Ports", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Re-Probe Ports", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Orbot Controls Launcher Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateDeep),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "ORBOT DAEMON CONTROLLER (ACTIVE SERVICE)",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = LaserCyan
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "A dedicated Android service controls local Tor traffic tunneling. Tap Boot to dispatch the startup intent via the background service, or Shutdown to sever connections.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 15.sp
                )
                
                Spacer(modifier = Modifier.height(12.dp))

                // Service Status Display
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Service Connection State:",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (serviceState.connectionState) {
                                            "CONNECTED" -> KryptonGreen
                                            "CONNECTING" -> TerminalAmber
                                            else -> ErrorRed
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = serviceState.connectionState,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (serviceState.connectionState) {
                                    "CONNECTED" -> KryptonGreen
                                    "CONNECTING" -> TerminalAmber
                                    else -> ErrorRed
                                }
                            )
                        }
                    }

                    if (serviceState.currentTorIp != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Verified Tor Tunnel IP:",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = "Secured",
                                    tint = KryptonGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = serviceState.currentTorIp ?: "",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = KryptonGreen
                                )
                            }
                        }
                    }

                    Text(
                        text = "Diagnostics: ${serviceState.lastMessage}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = LaserCyan,
                        lineHeight = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val serviceIntent = Intent(context, TorRoutingService::class.java).apply {
                                action = TorRoutingService.ACTION_START_ROUTING
                            }
                            context.startService(serviceIntent)
                            Toast.makeText(context, "Booting Tor Routing Service...", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LaserCyan, contentColor = SpaceDark),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("orbot_start_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Boot", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Boot Tor", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val serviceIntent = Intent(context, TorRoutingService::class.java).apply {
                                action = TorRoutingService.ACTION_STOP_ROUTING
                            }
                            context.startService(serviceIntent)
                            Toast.makeText(context, "Stopping Tor Routing Service...", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = TextWhite),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("orbot_stop_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop Tor", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            try {
                                context.startActivity(TorHelper.getPlayStoreIntent())
                            } catch (e: Exception) {
                                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://orbot.app/en/download/"))
                                context.startActivity(webIntent)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SlateDeep, contentColor = TextWhite),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .testTag("orbot_install_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Install", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Install", fontSize = 12.sp)
                    }
                }
            }
        }

        // Interactive Routing Sandbox Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateDeep),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "TOR PROXY ROUTER SANDBOX",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = KryptonGreen
                )

                // Select Route Type
                Column {
                    Text(
                        text = "OUTBOUND TRAFFIC GATEWAY MODE:",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("SOCKS" to "SOCKS5 Node", "HTTP" to "HTTP Proxy", "DIRECT" to "Direct (Bypass)").forEach { (mode, label) ->
                            val isSelected = selectedProxyType == mode
                            Button(
                                onClick = { selectedProxyType = mode },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) KryptonGreen else SlateDeep.copy(alpha = 0.3f),
                                    contentColor = if (isSelected) SpaceDark else TextWhite
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .border(1.dp, if (isSelected) KryptonGreen else TextMuted.copy(alpha = 0.15f), RoundedCornerShape(6.dp)),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(text = label, fontSize = 10.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }

                // Target URL Input
                OutlinedTextField(
                    value = targetUrl,
                    onValueChange = { targetUrl = it },
                    label = { Text("Proxy Request Destination URL", color = TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedBorderColor = KryptonGreen,
                        unfocusedBorderColor = TextMuted.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_url_input"),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                )

                // Quick preset URL buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = { targetUrl = "https://check.torproject.org/api/ip" },
                        label = { Text("Tor IP Check", fontSize = 10.sp, color = TextWhite) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, TextMuted.copy(alpha = 0.2f))
                    )
                    AssistChip(
                        onClick = { targetUrl = "https://api.ipify.org?format=json" },
                        label = { Text("Normal IP Check", fontSize = 10.sp, color = TextWhite) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, TextMuted.copy(alpha = 0.2f))
                    )
                    AssistChip(
                        onClick = { targetUrl = "http://duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion" },
                        label = { Text("DuckDuckGo Onion", fontSize = 10.sp, color = TextWhite) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, TextMuted.copy(alpha = 0.2f))
                    )
                }

                // Execute firewall route button
                Button(
                    onClick = { triggerTorFetch() },
                    enabled = !isFetching,
                    colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("tor_fetch_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SpaceDark, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Routing outbound connection...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = "Security", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enforce Firewall Rules & Query URL", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // RESPONSE OUTPUT CONSOLE
                if (torResponse != null) {
                    val resp = torResponse!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (resp.success) KryptonGreen.copy(alpha = 0.3f) else ErrorRed.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .background(Color.Black)
                            .padding(12.dp)
                    ) {
                        // Response Status Header Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PROXY RESPONSE LOGS",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (resp.success) KryptonGreen else ErrorRed,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${resp.latencyMs}ms latency",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = TextMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // HTTP status badge
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Status: ",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = TextMuted
                            )
                            Text(
                                text = if (resp.statusCode > 0) "${resp.statusCode} ${resp.message}" else "NETWORK ERROR",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (resp.success) KryptonGreen else ErrorRed,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // ACTIVE TOR CONFIRMATION BADGE!
                        if (resp.isTorConfirmed) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(KryptonGreen.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                    .border(1.dp, KryptonGreen, RoundedCornerShape(4.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Tor Success", tint = KryptonGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ANONYMITY CONFIRMED: Traffic successfully verified on official Tor Exit Node!",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KryptonGreen,
                                    lineHeight = 14.sp
                                )
                            }
                        } else if (resp.success && selectedProxyType == "DIRECT") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ErrorRed.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                    .border(1.dp, ErrorRed, RoundedCornerShape(4.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = "Tor Bypass Warning", tint = ErrorRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SECURITY WARN: Connection bypassed Tor. Outbound IP is fully public!",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ErrorRed,
                                    lineHeight = 14.sp
                                )
                            }
                        } else if (resp.success) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TerminalAmber.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                    .border(1.dp, TerminalAmber, RoundedCornerShape(4.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, contentDescription = "Tor Info", tint = TerminalAmber, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ROUTED: Query succeeded. Anonymity unconfirmed (Target did not provide exit node headers).",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TerminalAmber,
                                    lineHeight = 14.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "RESPONSE BODY:",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        SelectionContainer {
                            Text(
                                text = resp.body,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TextWhite,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .verticalScroll(rememberScrollState())
                                    .background(Color.Black)
                                    .border(0.5.dp, TextMuted.copy(alpha = 0.15f))
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Cypherpunk Briefing on Tor Security Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "SECURITY AUDIT: PREVENTING DNS LEAKS",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TerminalAmber
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "SOCKS5 Proxy routing differs from standard HTTP. In typical HTTP proxies, the host performs local DNS lookups (leaking the target onion domains to local ISPs). This sandbox prevents DNS leaks by passing unresolved domain names directly to the SOCKS proxy socket. Tor's remote Exit Node then resolves the domain anonymously.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun WhonixIsolationDiagram() {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateDeep),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Whonix Dual-VM Security Architecture",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = KryptonGreen,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "By separating your application execution environment (Workstation VM) entirely from your network interface (Gateway VM), even if your user applications are compromised by severe malware, they cannot extract your real external IP or network address.",
                fontSize = 11.sp,
                color = TextMuted,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Canvas Drawing representing the Dual VM Isolation flow
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val canvasWidth = size.width
                val canvasHeight = size.height

                // Draw Workstation Box
                val wsLeft = 10f
                val wsTop = 10f
                val boxWidth = canvasWidth * 0.35f
                val boxHeight = 80f

                drawRoundRect(
                    color = LaserCyan,
                    topLeft = Offset(wsLeft, wsTop),
                    size = androidx.compose.ui.geometry.Size(boxWidth, boxHeight),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                )

                // Draw Gateway Box
                val gwLeft = canvasWidth * 0.55f
                val gwTop = 10f

                drawRoundRect(
                    color = KryptonGreen,
                    topLeft = Offset(gwLeft, gwTop),
                    size = androidx.compose.ui.geometry.Size(boxWidth, boxHeight),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                )

                // Draw Link line
                val linkStart = Offset(wsLeft + boxWidth, wsTop + boxHeight / 2)
                val linkEnd = Offset(gwLeft, gwTop + boxHeight / 2)
                drawLine(
                    color = TextWhite,
                    start = linkStart,
                    end = linkEnd,
                    strokeWidth = 3f
                )

                // Draw Exit node cloud
                val exitCenter = Offset(canvasWidth - 50f, gwTop + boxHeight / 2)

                // Draw Tor Connection arrow
                drawLine(
                    color = TerminalAmber,
                    start = Offset(gwLeft + boxWidth, gwTop + boxHeight / 2),
                    end = Offset(canvasWidth - 80f, gwTop + boxHeight / 2),
                    strokeWidth = 3f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Whonix-Workstation\n- IP is: 10.152.152.50\n- Runs chat client\n- Standard OS hidden",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = LaserCyan
                )
                Text(
                    text = "Whonix-Gateway\n- Routes all via Tor\n- Strict IPtables\n- Forces onion routing",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = KryptonGreen
                )
            }
        }
    }
}


// ==========================================
// PGP ENCRYPTED CHAT SCREEN (WITH DATABASE KEY RING)
// ==========================================
@Composable
fun PgpChatScreen(
    pgpViewModel: com.example.crypto.data.PgpKeyViewModel,
    onOpenInsightsWithTerm: ((String) -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allKeys by pgpViewModel.allKeys.collectAsState()
    val activeKey by pgpViewModel.activeKey.collectAsState()

    // Screen sub-tabs: 0 = Key Ring Manager, 1 = Secure Chat
    var activeSubTab by rememberSaveable { mutableStateOf(0) }

    // Generation inputs
    var newAlias by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var selectedKeySize by remember { mutableStateOf(1024) }
    var isGenerating by remember { mutableStateOf(false) }

    // Import inputs
    var importAlias by remember { mutableStateOf("") }
    var importName by remember { mutableStateOf("") }
    var importEmail by remember { mutableStateOf("") }
    var importPublicKeyText by remember { mutableStateOf("") }

    // Encryption inputs
    var recipientPublicKey by remember { mutableStateOf("") }
    var encryptPlaintext by remember { mutableStateOf("") }
    var encryptedArmoredMessage by remember { mutableStateOf("") }

    // Decryption inputs
    var ciphertextInput by remember { mutableStateOf("") }
    var decryptedMessageOutput by remember { mutableStateOf("") }

    // Automatically set recipient text if we tap a peer chip
    fun selectRecipient(key: com.example.crypto.data.PgpKeyEntity) {
        recipientPublicKey = key.publicKeyArmored
        Toast.makeText(context, "Loaded recipient public key: ${key.alias}", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceDark)
    ) {
        // Tab indicator header
        TabRow(
            selectedTabIndex = activeSubTab,
            containerColor = SlateDeep,
            contentColor = KryptonGreen
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VpnKey, contentDescription = "Keys", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Key Ring Manager", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Chat, contentDescription = "Messaging", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Secure Messaging", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (activeSubTab == 0) {
                // ==========================================
                // SUB-TAB 0: KEY RING MANAGER
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Key Ring",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Local Key Ring Database",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column {
                            Text(
                                text = "Generate and save multiple RSA-based ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                lineHeight = 18.sp
                            )
                            if (onOpenInsightsWithTerm != null) {
                                CryptotermTooltip(
                                    termId = "pgp",
                                    termName = "PGP Encryption",
                                    shortDef = "Asymmetric encryption/signing program for secure messaging.",
                                    color = KryptonGreen,
                                    onOpenDrawerWithTerm = onOpenInsightsWithTerm
                                ) {
                                    Text(
                                        text = "PGP (Pretty Good Privacy) identity keypairs ↗",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = KryptonGreen,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                        lineHeight = 18.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = "PGP cryptographic identity keypairs locally.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    lineHeight = 18.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "locally. Tapping 'Make Active' configures that keypair's private key to be the default decryptor for the secure messaging console.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                // ACTIVE CRYPTOGRAPHIC ID BADGE
                if (activeKey != null) {
                    val ak = activeKey!!
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, KryptonGreen, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = "Active & Ready",
                                        tint = KryptonGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ACTIVE & READY FOR MESSAGING",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KryptonGreen
                                    )
                                }
                                Text(
                                    text = "RSA-${ak.keySize}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KryptonGreen,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .background(KryptonGreen.copy(alpha = 0.15f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = ak.alias,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextWhite
                            )
                            Text(
                                text = "User: ${ak.userName} (${ak.email})",
                                fontSize = 13.sp,
                                color = TextMuted,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Fingerprint: SHA256-${ak.publicKeyArmored.hashCode().absoluteValue.toString(16)}",
                                fontSize = 11.sp,
                                color = TextMuted.copy(alpha = 0.7f),
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ErrorRed.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "No Keys", tint = ErrorRed, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No Active Decryption Key Loaded",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = ErrorRed
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Generate or import a key below to run local educational PGP operations.",
                                fontSize = 11.sp,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // SAVED KEYS LIST
                Text(
                    text = "SAVED KEY RING (${allKeys.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = KryptonGreen,
                    fontFamily = FontFamily.Monospace
                )

                if (allKeys.isEmpty()) {
                    Text(
                        text = "Your local vault is empty. Generate a key pair below to start.",
                        fontSize = 12.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                } else {
                    allKeys.forEach { key ->
                        val isCurrentActive = key.isActive
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateDeep),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isCurrentActive) 1.dp else 0.5.dp,
                                    color = if (isCurrentActive) KryptonGreen else TextMuted.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = key.alias,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = TextWhite
                                            )
                                            if (isCurrentActive) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "ACTIVE",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SpaceDark,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier
                                                        .background(KryptonGreen)
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (key.privateKeyArmored.isEmpty()) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "PEER PUB",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SpaceDark,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier
                                                        .background(LaserCyan)
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${key.userName} (${key.email})",
                                            fontSize = 11.sp,
                                            color = TextMuted,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = if (key.keySize > 0) "RSA-${key.keySize}-bit key" else "Imported Public Key",
                                            fontSize = 10.sp,
                                            color = TextMuted.copy(alpha = 0.7f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isCurrentActive) {
                                                Icon(
                                                    imageVector = Icons.Default.VerifiedUser,
                                                    contentDescription = "Active & Ready",
                                                    tint = KryptonGreen,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Active & Ready for messaging",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KryptonGreen,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            } else if (key.privateKeyArmored.isEmpty()) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Peer Public Key Only",
                                                    tint = LaserCyan,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Peer Key (Encryption Only)",
                                                    fontSize = 10.sp,
                                                    color = LaserCyan,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Key,
                                                    contentDescription = "Inactive Key Pair",
                                                    tint = TextMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Inactive (Ready to activate)",
                                                    fontSize = 10.sp,
                                                    color = TextMuted,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                    }

                                    // Delete key action
                                    IconButton(
                                        onClick = { pgpViewModel.deleteKey(key.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete key",
                                            tint = ErrorRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Copy Public Key Button
                                    Button(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(key.publicKeyArmored))
                                            Toast.makeText(context, "Copied Public Key: ${key.alias}", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SlateDeep, contentColor = TextWhite),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(1.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                            .height(36.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Pub Key", modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Public Key", fontSize = 11.sp)
                                    }

                                    // Copy Private Key Button (if exists)
                                    if (key.privateKeyArmored.isNotEmpty()) {
                                        Button(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(key.privateKeyArmored))
                                                Toast.makeText(context, "Copied Private Key: ${key.alias}", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SlateDeep, contentColor = TextWhite),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(1.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                .height(36.dp),
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(Icons.Default.VpnKey, contentDescription = "Copy Private Key", modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Private Key", fontSize = 11.sp)
                                        }
                                    }

                                    // Set as Active Button
                                    if (!isCurrentActive && key.privateKeyArmored.isNotEmpty()) {
                                        Button(
                                            onClick = { pgpViewModel.selectActiveKey(key.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp),
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = "Make Active", modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Make Active", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // GENERATE KEY PAIR FORM
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = "Create", tint = KryptonGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "GENERATE SECURE KEYPAIR",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = KryptonGreen,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        OutlinedTextField(
                            value = newAlias,
                            onValueChange = { newAlias = it },
                            label = { Text("Key Alias / Name", color = TextMuted) },
                            placeholder = { Text("e.g., Personal Vault Key") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("User Identity Name", color = TextMuted) },
                            placeholder = { Text("e.g., Alice Cypher") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it },
                            label = { Text("Identity Email", color = TextMuted) },
                            placeholder = { Text("e.g., alice@tails.net") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Key Size Slider Selector
                        Column {
                            Text(
                                text = "RSA Key Strength: $selectedKeySize bits",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextMuted,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(1024, 2048, 4096).forEach { size ->
                                    val isSelected = selectedKeySize == size
                                    Button(
                                        onClick = { selectedKeySize = size },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSelected) KryptonGreen else SlateDeep.copy(alpha = 0.3f),
                                            contentColor = if (isSelected) SpaceDark else TextWhite
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(1.dp, if (isSelected) KryptonGreen else TextMuted.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(
                                            text = "$size-bit",
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (newAlias.isEmpty() || newName.isEmpty() || newEmail.isEmpty()) {
                                    Toast.makeText(context, "Please complete all identity fields!", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isGenerating = true
                                pgpViewModel.generateAndSaveKeyPair(
                                    alias = newAlias,
                                    userName = newName,
                                    email = newEmail,
                                    keySize = selectedKeySize
                                ) { success, msg ->
                                    isGenerating = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    if (success) {
                                        newAlias = ""
                                        newName = ""
                                        newEmail = ""
                                    }
                                }
                            },
                            enabled = !isGenerating,
                            colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SpaceDark, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating Cryptography (Takes seconds)...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("Generate New RSA Keypair", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // IMPORT PUBLIC KEY FORM
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = "Import", tint = LaserCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "IMPORT PEER PUBLIC KEY",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = LaserCyan,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        OutlinedTextField(
                            value = importAlias,
                            onValueChange = { importAlias = it },
                            label = { Text("Peer Name / Key Alias", color = TextMuted) },
                            placeholder = { Text("e.g., Bob's Vault Key") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LaserCyan,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = importName,
                                onValueChange = { importName = it },
                                label = { Text("Owner Name", color = TextMuted) },
                                placeholder = { Text("e.g., Bob") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LaserCyan),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = importEmail,
                                onValueChange = { importEmail = it },
                                label = { Text("Owner Email", color = TextMuted) },
                                placeholder = { Text("e.g., bob@tails.org") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LaserCyan),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = importPublicKeyText,
                            onValueChange = { importPublicKeyText = it },
                            label = { Text("Armored Public Key Block", color = TextMuted) },
                            placeholder = { Text("Paste -----BEGIN PGP PUBLIC KEY BLOCK----- ...") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LaserCyan,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        )

                        Button(
                            onClick = {
                                if (importAlias.isEmpty() || importPublicKeyText.isEmpty() || importName.isEmpty()) {
                                    Toast.makeText(context, "Alias, Name, and Armored Block are required!", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                pgpViewModel.importPublicKey(
                                    alias = importAlias,
                                    userName = importName,
                                    email = importEmail,
                                    armoredPublicKey = importPublicKeyText
                                ) { success, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    if (success) {
                                        importAlias = ""
                                        importName = ""
                                        importEmail = ""
                                        importPublicKeyText = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LaserCyan, contentColor = SpaceDark),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Import Public Key", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // ==========================================
                // SUB-TAB 1: SECURE CHAT / CRYPTO MESSAGING
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Chat,
                                contentDescription = "Secure Chat",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Secure Messaging Console",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Draft local confidential messages encrypted using a contact's public key from your database, or decrypt incoming armored ciphertext using your Active private key.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            lineHeight = 18.sp
                        )
                    }
                }

                // CHIPS FOR SELECTABLE RECIPIENTS (QUICK-AUTOFill CONTACTS)
                if (allKeys.isNotEmpty()) {
                    Column {
                        Text(
                            text = "SELECT RECIPIENT FROM KEY RING",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = LaserCyan,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allKeys.forEach { key ->
                                AssistChip(
                                    onClick = { selectRecipient(key) },
                                    label = { Text(key.alias, fontSize = 11.sp, color = TextWhite) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (key.privateKeyArmored.isNotEmpty()) Icons.Default.VpnKey else Icons.Default.Person,
                                            contentDescription = key.alias,
                                            modifier = Modifier.size(14.dp),
                                            tint = if (key.privateKeyArmored.isNotEmpty()) KryptonGreen else LaserCyan
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = SlateDeep.copy(alpha = 0.5f)
                                    ),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (recipientPublicKey == key.publicKeyArmored) KryptonGreen else TextMuted.copy(alpha = 0.2f)
                                    )
                                )
                            }
                        }
                    }
                }

                // ENCRYPT MESSAGE PANEL
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "1. ENCRYPT MESSAGE (SENDING)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = KryptonGreen,
                            fontFamily = FontFamily.Monospace
                        )

                        OutlinedTextField(
                            value = recipientPublicKey,
                            onValueChange = { recipientPublicKey = it },
                            label = { Text("Recipient's Public Key Block", color = TextMuted) },
                            placeholder = { Text("Paste -----BEGIN PGP PUBLIC KEY BLOCK----- or select from Key Ring above") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recipient_public_key_input"),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        )

                        OutlinedTextField(
                            value = encryptPlaintext,
                            onValueChange = { encryptPlaintext = it },
                            label = { Text("Plaintext Message to Encrypt", color = TextMuted) },
                            placeholder = { Text("Type highly confidential message...") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("encrypt_plaintext_input"),
                            textStyle = TextStyle(fontSize = 13.sp)
                        )

                        Button(
                            onClick = {
                                try {
                                    if (encryptPlaintext.isEmpty()) {
                                        Toast.makeText(context, "Please enter text to encrypt!", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (recipientPublicKey.trim().isEmpty()) {
                                        // Try using active key public key if none provided
                                        if (activeKey != null) {
                                            recipientPublicKey = activeKey!!.publicKeyArmored
                                        } else {
                                            Toast.makeText(context, "No recipient public key provided!", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                    }

                                    val parsedKey = CryptoHelper.parsePublicKey(recipientPublicKey)
                                    val cipherText = CryptoHelper.encrypt(encryptPlaintext, parsedKey)
                                    encryptedArmoredMessage = "-----BEGIN PGP MESSAGE-----\n\n$cipherText\n-----END PGP MESSAGE-----"
                                    Toast.makeText(context, "Encryption successful!", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Cryptographic Error: Ensure public key is valid.", Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("encrypt_message_button"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Secure PGP Encrypt", fontWeight = FontWeight.Bold)
                        }

                        if (encryptedArmoredMessage.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "ARMORED PGP CIPHERTEXT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TerminalAmber,
                                fontFamily = FontFamily.Monospace
                            )
                            SelectionContainer {
                                Text(
                                    text = encryptedArmoredMessage,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = TerminalAmber,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black)
                                        .border(1.dp, TerminalAmber.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            clipboardManager.setText(AnnotatedString(encryptedArmoredMessage))
                                            Toast.makeText(context, "Copied ciphertext block!", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(10.dp)
                                        .height(110.dp)
                                        .verticalScroll(rememberScrollState())
                                )
                            }
                            Text(
                                text = "Tap the armored box above to copy and send this cryptographically secure cipher block to your peer.",
                                fontSize = 10.sp,
                                color = TextMuted,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }

                // DECRYPT MESSAGE PANEL
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "2. DECRYPT MESSAGE (RECEIVING)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = LaserCyan,
                            fontFamily = FontFamily.Monospace
                        )

                        if (activeKey != null && activeKey!!.privateKeyArmored.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(KryptonGreen.copy(alpha = 0.08f))
                                    .padding(8.dp)
                                    .border(0.5.dp, KryptonGreen.copy(alpha = 0.2f), RoundedCornerShape(4.dp)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "Active & Ready",
                                    tint = KryptonGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Decrypting using active identity: ${activeKey!!.alias}",
                                    fontSize = 11.sp,
                                    color = KryptonGreen,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ErrorRed.copy(alpha = 0.08f))
                                    .padding(8.dp)
                                    .border(0.5.dp, ErrorRed.copy(alpha = 0.2f), RoundedCornerShape(4.dp)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Warning",
                                    tint = ErrorRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ALERT: No active decryption key pair loaded.",
                                    fontSize = 11.sp,
                                    color = ErrorRed,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ciphertextInput,
                            onValueChange = { ciphertextInput = it },
                            label = { Text("Paste Encrypted Armored PGP Block", color = TextMuted) },
                            placeholder = { Text("Paste -----BEGIN PGP MESSAGE----- ...") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LaserCyan,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ciphertext_input"),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        )

                        Button(
                            onClick = {
                                try {
                                    if (ciphertextInput.isEmpty()) {
                                        Toast.makeText(context, "Please paste an encrypted armored block!", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (activeKey == null || activeKey!!.privateKeyArmored.isEmpty()) {
                                        Toast.makeText(context, "No active private key loaded to perform decryption!", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }

                                    val cleanCipher = ciphertextInput
                                        .replace("-----BEGIN PGP MESSAGE-----", "")
                                        .replace("-----END PGP MESSAGE-----", "")
                                        .replace("\n", "")
                                        .trim()

                                    val parsedPrivKey = CryptoHelper.parsePrivateKey(activeKey!!.privateKeyArmored)
                                    val decryptedBytes = CryptoHelper.decrypt(cleanCipher, parsedPrivKey)
                                    decryptedMessageOutput = decryptedBytes
                                    Toast.makeText(context, "Decryption Successful!", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Decryption Failed: Message is not encrypted with your active public key.", Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LaserCyan, contentColor = SpaceDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("decrypt_message_button"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Secure PGP Decrypt", fontWeight = FontWeight.Bold)
                        }

                        if (decryptedMessageOutput.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "DECRYPTED PLAINTEXT MESSAGE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = KryptonGreen,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = decryptedMessageOutput,
                                fontSize = 14.sp,
                                color = TextWhite,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SlateDeep.copy(alpha = 0.5f))
                                    .border(1.dp, KryptonGreen.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}


data class ExchangeOrder(
    val orderId: String,
    val direction: String,
    val amount: String,
    val rate: String,
    val paymentMethod: String,
    val signedPayload: String,
    val gateway: String,
    val status: String,
    val timestamp: String
)

@Composable
fun MoneroHubScreen(
    pgpViewModel: com.example.crypto.data.PgpKeyViewModel,
    onOpenInsightsWithTerm: ((String) -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    // Tabs inside Monero Screen: 0 = Mixer & Info, 1 = Exchange Desk (Buy/Sell)
    var activeSubTab by rememberSaveable { mutableStateOf(0) }

    // MIXER STATES
    var xmrAmount by remember { mutableStateOf("1.5") }
    var ringSize by remember { mutableStateOf(11f) }
    var isSimulatingTransaction by remember { mutableStateOf(false) }
    var txHashOutput by remember { mutableStateOf("") }
    var ringDecoyList by remember { mutableStateOf<List<String>>(emptyList()) }

    // EXCHANGE DESK STATES
    var exchangeRate by remember { mutableStateOf("160.25") }
    var isFetchingPrice by remember { mutableStateOf(false) }
    var priceLastUpdated by remember { mutableStateOf("Never") }
    var tradeDirection by remember { mutableStateOf("BUY") } // BUY/SELL
    var tradeAmount by remember { mutableStateOf("2.5") }
    var tradeRate by remember { mutableStateOf("160.25") }
    var tradePaymentMethod by remember { mutableStateOf("SEPA Transfer") }
    var tradePayoutAddress by remember { mutableStateOf("44AFFq5kSiGbU8e..." + (1000..9999).random().toString()) }
    var gatewayUrl by remember { mutableStateOf("https://httpbin.org/post") }
    var signWithPgp by remember { mutableStateOf(true) }
    var isSubmittingOrder by remember { mutableStateOf(false) }
    var submissionResult by remember { mutableStateOf("") }
    var activeOrdersList by remember { mutableStateOf<List<ExchangeOrder>>(emptyList()) }

    val activeKey by pgpViewModel.activeKey.collectAsState()

    fun runMoneroTransaction() {
        if (isSimulatingTransaction) return
        val amount = xmrAmount.toDoubleOrNull()
        if (amount == null || amount <= 0) {
            Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
            return
        }

        isSimulatingTransaction = true
        txHashOutput = ""
        ringDecoyList = emptyList()

        scope.launch {
            val size = ringSize.toInt()
            val tempDecoys = mutableListOf<String>()
            for (i in 1..size) {
                val randBytes = (1..6).map { ('a'..'f').random() }.joinToString("")
                tempDecoys.add("0x${randBytes}...[UTXO #${(1000..9999).random()}]")
            }
            ringDecoyList = tempDecoys

            delay(1200)
            val txBytes = (1..16).map { ('0'..'9').random() }.joinToString("")
            txHashOutput = "tx_hash_xmr_${txBytes}a879d72c83b1bc"
            isSimulatingTransaction = false
            Toast.makeText(context, "Confidential RingCT transaction successfully constructed!", Toast.LENGTH_SHORT).show()
        }
    }

    fun fetchXmrPrice() {
        isFetchingPrice = true
        val client = OkHttpClient()
        val request = Request.Builder()
            .url("https://api.kraken.com/0/public/Ticker?pair=XXMRZUSD")
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                scope.launch {
                    isFetchingPrice = false
                    Toast.makeText(context, "Failed to fetch live price: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                scope.launch {
                    isFetchingPrice = false
                    try {
                        val regex = """"c":\["([\d.]+)"""".toRegex()
                        val match = regex.find(body)
                        if (match != null) {
                            val price = match.groupValues[1]
                            exchangeRate = price
                            tradeRate = price
                            val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            priceLastUpdated = sdf.format(Date())
                            Toast.makeText(context, "Updated XMR/USD price: $$price", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not parse API response", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Parse Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
    }

    fun submitOrder() {
        val amt = tradeAmount.toDoubleOrNull()
        val rt = tradeRate.toDoubleOrNull()
        if (amt == null || amt <= 0) {
            Toast.makeText(context, "Please enter a valid trade amount", Toast.LENGTH_SHORT).show()
            return
        }
        if (rt == null || rt <= 0) {
            Toast.makeText(context, "Please enter a valid exchange rate", Toast.LENGTH_SHORT).show()
            return
        }
        if (tradePayoutAddress.trim().isEmpty()) {
            Toast.makeText(context, "Please enter a payout/refund address", Toast.LENGTH_SHORT).show()
            return
        }

        if (signWithPgp && activeKey == null) {
            Toast.makeText(context, "No active PGP key selected to sign order!", Toast.LENGTH_LONG).show()
            return
        }

        isSubmittingOrder = true
        submissionResult = ""

        val orderId = "XMR-ORD-" + (10000..99999).random()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val timestampStr = sdf.format(Date())

        val rawJson = """
        {
          "order_id": "$orderId",
          "direction": "$tradeDirection",
          "pair": "XMR/USD",
          "amount": "$tradeAmount",
          "rate": "$tradeRate",
          "total": "${(amt * rt)}",
          "payment_method": "$tradePaymentMethod",
          "payout_address": "$tradePayoutAddress",
          "timestamp": "$timestampStr",
          "sender_identity": "${activeKey?.alias ?: "Anonymous"}"
        }
        """.trimIndent()

        var finalPayload = rawJson
        if (signWithPgp && activeKey != null) {
            try {
                val privKey = CryptoHelper.parsePrivateKey(activeKey!!.privateKeyArmored)
                val signature = CryptoHelper.sign(rawJson, privKey)
                finalPayload = """
                -----BEGIN PGP SIGNED MESSAGE-----
                Hash: SHA256

                $rawJson
                -----BEGIN PGP SIGNATURE-----
                Version: AnonymityLab V1.0

                $signature
                -----END PGP SIGNATURE-----
                """.trimIndent()
            } catch (e: Exception) {
                Toast.makeText(context, "Signature generation failed: ${e.message}", Toast.LENGTH_SHORT).show()
                isSubmittingOrder = false
                return
            }
        }

        val url = gatewayUrl.trim()
        if (url.startsWith("http")) {
            val client = OkHttpClient()
            val mediaType = "text/plain".toMediaTypeOrNull()
            val requestBody = finalPayload.toRequestBody(mediaType)
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .addHeader("User-Agent", "AnonymityLab/1.0 TorBrowser/11.5")
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    scope.launch {
                        isSubmittingOrder = false
                        submissionResult = "ERROR submitting order: ${e.message}\n\nLocal Offline Copy Saved."
                        val order = ExchangeOrder(
                            orderId = orderId,
                            direction = tradeDirection,
                            amount = tradeAmount,
                            rate = tradeRate,
                            paymentMethod = tradePaymentMethod,
                            signedPayload = finalPayload,
                            gateway = url,
                            status = "Offline Saved (No Network)",
                            timestamp = timestampStr
                        )
                        activeOrdersList = listOf(order) + activeOrdersList
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val code = response.code
                    val body = response.body?.string() ?: ""
                    scope.launch {
                        isSubmittingOrder = false
                        submissionResult = "SUCCESS (HTTP $code) transmitted to exchange!\n\nResponse:\n$body"
                        val order = ExchangeOrder(
                            orderId = orderId,
                            direction = tradeDirection,
                            amount = tradeAmount,
                            rate = tradeRate,
                            paymentMethod = tradePaymentMethod,
                            signedPayload = finalPayload,
                            gateway = url,
                            status = "Transmitted (HTTP $code)",
                            timestamp = timestampStr
                        )
                        activeOrdersList = listOf(order) + activeOrdersList
                        Toast.makeText(context, "Order published to exchange!", Toast.LENGTH_SHORT).show()
                    }
                }
            })
        } else {
            isSubmittingOrder = false
            submissionResult = "Local generation successful. No HTTP gateway specified."
            val order = ExchangeOrder(
                orderId = orderId,
                direction = tradeDirection,
                amount = tradeAmount,
                rate = tradeRate,
                paymentMethod = tradePaymentMethod,
                signedPayload = finalPayload,
                gateway = "None",
                status = "Local Completed",
                timestamp = timestampStr
            )
            activeOrdersList = listOf(order) + activeOrdersList
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceDark)
    ) {
        // Tab indicator header
        TabRow(
            selectedTabIndex = activeSubTab,
            containerColor = SlateDeep,
            contentColor = KryptonGreen
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = "Mixer", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("On-Chain Mixer", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.TrendingUp, contentDescription = "Exchange", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exchange Order Desk", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (activeSubTab == 0) {
                // ==========================================
                // SUB-TAB 0: ON-CHAIN MIXER & PILLARS (ORIGINAL)
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Monero Privacy",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Monero (XMR) Cryptography",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Unlike transparent blockchains (e.g. Bitcoin, Ethereum) where transactions, holdings, and addresses are completely public, Monero provides absolute, untraceable confidentiality using cryptographic primitives by default.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            lineHeight = 20.sp
                        )
                    }
                }

                Text(
                    text = "THE THREE CORE PRIVACY PILLARS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = KryptonGreen,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, KryptonGreen.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            if (onOpenInsightsWithTerm != null) {
                                CryptotermTooltip(
                                    termId = "ring_signatures",
                                    termName = "Ring Signatures",
                                    shortDef = "Combines your signature with decoys to hide the sender.",
                                    color = KryptonGreen,
                                    onOpenDrawerWithTerm = onOpenInsightsWithTerm
                                ) {
                                    Text(
                                        text = "Ring Signatures ↗",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = KryptonGreen,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                    )
                                }
                            } else {
                                Text("Ring Signatures", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = KryptonGreen)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Combines your transaction inputs with other decoy inputs to mask the sender.", fontSize = 10.sp, color = TextMuted, lineHeight = 13.sp)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, LaserCyan.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            if (onOpenInsightsWithTerm != null) {
                                CryptotermTooltip(
                                    termId = "stealth_addresses",
                                    termName = "Stealth Addresses",
                                    shortDef = "Generates one-time keys per transaction to hide the receiver.",
                                    color = LaserCyan,
                                    onOpenDrawerWithTerm = onOpenInsightsWithTerm
                                ) {
                                    Text(
                                        text = "Stealth Addresses ↗",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = LaserCyan,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                    )
                                }
                            } else {
                                Text("Stealth Addresses", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = LaserCyan)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Generates unique, one-time destination keys for every transaction to hide receiver.", fontSize = 10.sp, color = TextMuted, lineHeight = 13.sp)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, TerminalAmber.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            if (onOpenInsightsWithTerm != null) {
                                CryptotermTooltip(
                                    termId = "ring_ct",
                                    termName = "RingCT",
                                    shortDef = "Conceals transaction values mathematically using zero-knowledge.",
                                    color = TerminalAmber,
                                    onOpenDrawerWithTerm = onOpenInsightsWithTerm
                                ) {
                                    Text(
                                        text = "RingCT ↗",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = TerminalAmber,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                    )
                                }
                            } else {
                                Text("RingCT", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TerminalAmber)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Conceals transaction values mathematically using zero-knowledge proofs.", fontSize = 10.sp, color = TextMuted, lineHeight = 13.sp)
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SAFE MONERO PURCHASE PATHWAY",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TerminalAmber,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "1. Avoid KYC Exchanges: Direct purchase on centralized platforms associates your real identity with a specific UTXO.\n\n" +
                                    "2. Recommended P2P / Non-KYC swap: Buy a standard asset (e.g., LTC) locally, then perform an on-chain cross-chain swap to XMR via non-custodial tools.\n\n" +
                                    "3. Churn Process: Immediately send Monero to yourself twice. The Stealth Address mechanism breaks any remaining linking heuristics completely.",
                            fontSize = 11.sp,
                            color = TextWhite,
                            lineHeight = 17.sp
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "RINGCT TRANSACTION BUILDER",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = KryptonGreen,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = xmrAmount,
                            onValueChange = { xmrAmount = it },
                            label = { Text("Transfer Amount (XMR)", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedLabelColor = KryptonGreen,
                                unfocusedLabelColor = TextMuted,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xmr_amount_input"),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Anonymity Set / Decoy Size: ${ringSize.toInt() + 1} Members",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TextWhite
                        )
                        Slider(
                            value = ringSize,
                            onValueChange = { ringSize = it },
                            valueRange = 5f..16f,
                            colors = SliderDefaults.colors(
                                thumbColor = KryptonGreen,
                                activeTrackColor = KryptonGreen,
                                inactiveTrackColor = TextMuted.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.testTag("ring_size_slider")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { runMoneroTransaction() },
                            enabled = !isSimulatingTransaction,
                            colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("send_xmr_button"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            if (isSimulatingTransaction) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SpaceDark, strokeWidth = 2.dp)
                            } else {
                                Text("Construct & Mix Transaction", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isSimulatingTransaction) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Mixing inputs on-chain using stealth rings...",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = LaserCyan,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (ringDecoyList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "CONSTRUCTED RING MEMBERS (SENDER HIDDEN)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = LaserCyan,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black)
                                    .border(1.dp, LaserCyan.copy(alpha = 0.3f))
                                    .padding(8.dp)
                            ) {
                                ringDecoyList.forEachIndexed { idx, decoy ->
                                    val isUser = idx == 3
                                    Text(
                                        text = "${idx + 1}. [DECOY] $decoy",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isUser) KryptonGreen.copy(alpha = 0.8f) else TextWhite.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            Text(
                                text = "An observer looking at the block can see all the inputs above, but mathematically has no way to determine which input actually authorized the transfer.",
                                fontSize = 10.sp,
                                color = TextMuted,
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (txHashOutput.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "CONFIDENTIAL ON-CHAIN TX HASH",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = KryptonGreen,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = txHashOutput,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = KryptonGreen,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SlateDeep.copy(alpha = 0.5f))
                                    .border(1.dp, KryptonGreen.copy(alpha = 0.3f))
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            } else {
                // ==========================================
                // SUB-TAB 1: EXCHANGE ORDER DESK
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.TrendingUp,
                                contentDescription = "Exchange Desk",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "P2P Exchange & Order Desk",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Formulate cryptographically signed Purchase or Sales requests and dispatch them directly to decentralized OTC trading partners or third-party non-custodial exchanges.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            lineHeight = 18.sp
                        )
                    }
                }

                // PUBLIC MARKET TICKER CARD (REAL KRAKEN API INTEGRATION)
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LaserCyan.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "LIVE MONERO MARKET DATA",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LaserCyan,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$$exchangeRate",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp,
                                        color = TextWhite,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "USD/XMR",
                                        fontSize = 11.sp,
                                        color = TextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Last Live Sync: $priceLastUpdated",
                                    fontSize = 10.sp,
                                    color = TextMuted,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            Button(
                                onClick = { fetchXmrPrice() },
                                colors = ButtonDefaults.buttonColors(containerColor = LaserCyan.copy(alpha = 0.2f), contentColor = LaserCyan),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                enabled = !isFetchingPrice,
                                modifier = Modifier.height(36.dp)
                            ) {
                                if (isFetchingPrice) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = LaserCyan, strokeWidth = 1.5.dp)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Sync", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Fetch Rate", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // EXCHANGE ORDER CREATION FORM
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "CREATE TRADE DISPATCH ORDER",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = KryptonGreen,
                            fontFamily = FontFamily.Monospace
                        )

                        // Trade Direction selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("BUY", "SELL").forEach { dir ->
                                val selected = tradeDirection == dir
                                val activeColor = if (dir == "BUY") KryptonGreen else ErrorRed
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) activeColor.copy(alpha = 0.15f) else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (selected) activeColor else TextMuted.copy(alpha = 0.3f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { tradeDirection = dir }
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (dir == "BUY") Icons.Default.ShoppingCart else Icons.Default.Sell,
                                            contentDescription = dir,
                                            tint = if (selected) activeColor else TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (dir == "BUY") "Purchase (BUY)" else "Sales (SELL)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (selected) TextWhite else TextMuted
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = tradeAmount,
                                onValueChange = { tradeAmount = it },
                                label = { Text("Amount (XMR)", color = TextMuted) },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                                modifier = Modifier.weight(1f),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            )

                            OutlinedTextField(
                                value = tradeRate,
                                onValueChange = { tradeRate = it },
                                label = { Text("Rate (USD)", color = TextMuted) },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                                modifier = Modifier.weight(1f),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            )
                        }

                        OutlinedTextField(
                            value = tradePaymentMethod,
                            onValueChange = { tradePaymentMethod = it },
                            label = { Text("Preferred Payment Method", color = TextMuted) },
                            placeholder = { Text("e.g. SEPA, Cash, Revolut, LTC Swap") },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = tradePayoutAddress,
                            onValueChange = { tradePayoutAddress = it },
                            label = { Text("Your Monero Address (Payout/Refund)", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        )

                        OutlinedTextField(
                            value = gatewayUrl,
                            onValueChange = { gatewayUrl = it },
                            label = { Text("Exchange Server / Router URL", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LaserCyan),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        )

                        // Signature toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SlateDeep.copy(alpha = 0.3f))
                                .clickable { signWithPgp = !signWithPgp }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "Signature",
                                    tint = if (signWithPgp) KryptonGreen else TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Sign Order with Active PGP Key",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = if (activeKey != null) "Active Key: ${activeKey!!.alias}" else "No active key loaded",
                                        fontSize = 10.sp,
                                        color = TextMuted,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Checkbox(
                                checked = signWithPgp,
                                onCheckedChange = { signWithPgp = it },
                                colors = CheckboxDefaults.colors(checkedColor = KryptonGreen)
                            )
                        }

                        Button(
                            onClick = { submitOrder() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (tradeDirection == "BUY") KryptonGreen else ErrorRed,
                                contentColor = SpaceDark
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSubmittingOrder
                        ) {
                            if (isSubmittingOrder) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = SpaceDark, strokeWidth = 2.dp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = "Send",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Generate & Dispatch Trade Request",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        if (submissionResult.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "EXCHANGE API GATEWAY FEEDBACK",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TerminalAmber,
                                fontFamily = FontFamily.Monospace
                            )
                            SelectionContainer {
                                Text(
                                    text = submissionResult,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = TerminalAmber,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black)
                                        .border(1.dp, TerminalAmber.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .padding(10.dp)
                                        .heightIn(max = 140.dp)
                                        .verticalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }

                // RECENT ORDER HISTORY
                Text(
                    text = "SENT P2P ORDER BOOK LOGS (${activeOrdersList.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = LaserCyan,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp)
                )

                if (activeOrdersList.isEmpty()) {
                    Text(
                        text = "No active purchase or sales requests logged. Craft an order above.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                } else {
                    activeOrdersList.forEach { ord ->
                        val isBuy = ord.direction == "BUY"
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = ord.direction,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = SpaceDark,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier
                                                .background(if (isBuy) KryptonGreen else ErrorRed, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = ord.orderId,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = TextWhite,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }

                                    Text(
                                        text = ord.status,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (ord.status.contains("Transmitted")) KryptonGreen else LaserCyan,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Amount: ${ord.amount} XMR @ $${ord.rate}",
                                        fontSize = 12.sp,
                                        color = TextWhite,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "Total: $${ord.amount.toDoubleOrNull()?.let { a -> ord.rate.toDoubleOrNull()?.let { r -> (a*r) } } ?: 0.0}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Payment: ${ord.paymentMethod} • Gateway: ${ord.gateway}",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                                Text(
                                    text = "Timestamp: ${ord.timestamp}",
                                    fontSize = 10.sp,
                                    color = TextMuted.copy(alpha = 0.7f),
                                    fontFamily = FontFamily.Monospace
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                var showDetails by remember { mutableStateOf(false) }
                                Button(
                                    onClick = { showDetails = !showDetails },
                                    colors = ButtonDefaults.buttonColors(containerColor = SlateDeep, contentColor = LaserCyan),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(2.dp)
                                ) {
                                    Text(
                                        text = if (showDetails) "Hide Cryptographic Payload" else "Show PGP Signed Payload",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (showDetails) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    SelectionContainer {
                                        Text(
                                            text = ord.signedPayload,
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = TerminalAmber,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color.Black)
                                                .border(0.5.dp, TerminalAmber.copy(alpha = 0.2f))
                                                .padding(6.dp)
                                                .height(110.dp)
                                                .verticalScroll(rememberScrollState())
                                                .clickable {
                                                    clipboardManager.setText(AnnotatedString(ord.signedPayload))
                                                    Toast.makeText(context, "Copied order payload!", Toast.LENGTH_SHORT).show()
                                                }
                                        )
                                    }
                                    Text(
                                        text = "Tapping the payload block copies the secure signed order.",
                                        fontSize = 9.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}


data class RegisteredDoc(
    val docId: String,
    val title: String,
    val contentHash: String,
    val signature: String,
    val txHash: String,
    val status: String,
    val timestamp: String
)

data class DeployedPrivateContract(
    val contractId: String,
    val name: String,
    val type: String,
    val compiler: String,
    val address: String,
    val txHash: String,
    val timestamp: String,
    val parameters: Map<String, String>,
    val encryptedLedgerLogs: List<String>
)

@Composable
fun PrivacyContractScreen(
    pgpViewModel: com.example.crypto.data.PgpKeyViewModel,
    onOpenInsightsWithTerm: ((String) -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    // Active sub-tab: 0 = Zero-Knowledge Contracts, 1 = Blockchain Document Anchoring, 2 = Deploy Contract
    var activeSubTab by rememberSaveable { mutableStateOf(0) }

    // CONTRACT STATES (TAB 0)
    var confidentialChoice by remember { mutableStateOf("PROPOSAL_X") }
    var privateKeyPhrase by remember { mutableStateOf("secret-passphrase-hash") }
    var isCompilingZKProof by remember { mutableStateOf(false) }
    var generatedZKProof by remember { mutableStateOf("") }
    var contractTransactionReceipt by remember { mutableStateOf("") }

    // DOCUMENT STATES (TAB 1)
    var documentTitle by remember { mutableStateOf("affidavit_of_clean_funds.pdf") }
    var documentContent by remember { mutableStateOf("I hereby attest that the digital asset transactions performed are sourced strictly from legitimate personal holdings, verified offline via local cold storage devices.") }
    var docHash by remember { mutableStateOf("") }
    var docSignature by remember { mutableStateOf("") }
    var isSigningDoc by remember { mutableStateOf(false) }
    var isRegisteringDoc by remember { mutableStateOf(false) }
    var docSubmissionResult by remember { mutableStateOf("") }
    var docGatewayUrl by remember { mutableStateOf("https://httpbin.org/post") }
    var registeredDocsList by remember { mutableStateOf<List<RegisteredDoc>>(emptyList()) }

    // DEPLOYER STATES (TAB 2)
    var selectedContractType by remember { mutableStateOf("Confidential Token (zks-ERC20)") }
    var selectedCompiler by remember { mutableStateOf("Aztec Noir VM") }
    var contractTokenName by remember { mutableStateOf("zks-USDT") }
    var contractInitialSupply by remember { mutableStateOf("1000000") }
    var contractStateEncryptionKey by remember { mutableStateOf("0x3f9ab2c7d91e0a29c6158e80bc8d1672322a36d24f0c8227") }
    var deploymentSalt by remember { mutableStateOf("0x7f4b82d90a") }
    var deploymentGasLimit by remember { mutableStateOf("8500000") }
    var expandedContractId by remember { mutableStateOf<String?>(null) }

    var isDeployingContract by remember { mutableStateOf(false) }
    var contractDeploymentLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var deployedContractsList by remember { mutableStateOf<List<DeployedPrivateContract>>(
        listOf(
            DeployedPrivateContract(
                contractId = "CON-84729",
                name = "zks-USDT",
                type = "Confidential Token (zks-ERC20)",
                compiler = "Aztec Noir VM",
                address = "0x8fa37b192cd9d3e8a10b17182749e5d283c1aa93",
                txHash = "0xde43ab8972f6a5b1cd92f8a1052739ea019a71be7ff",
                timestamp = "2026-07-04 03:00:15",
                parameters = mapOf(
                    "Token Name" to "zks-USDT",
                    "Supply" to "1,000,000",
                    "Encryption Key" to "0x3f9ab2c7...",
                    "Salt" to "0x7f4b82d90a",
                    "Gas" to "8500000"
                ),
                encryptedLedgerLogs = listOf(
                    "[03:00:10] Initializing contract source template: Confidential Token (zks-ERC20)",
                    "[03:00:11] Preparing state compiler VM target: Aztec Noir VM",
                    "[03:00:11] Analyzing code integrity & constructor parameters...",
                    "[03:00:12] Generating client-side ZK-SNARK execution proof (Groth16 setup)...",
                    "[03:00:13] Encrypting initial state variable values using Key: 0x3f9ab2c7...",
                    "[03:00:14] Routing encrypted payload through secure Tor circuit socks port...",
                    "[03:00:14] Broadcasting transaction to private RPC Gateway with Gas Limit: 8500000...",
                    "[03:00:15] SUCCESS: Transaction mined on L2 private ledger.",
                    "[03:00:15] ----------------------------------------------------------------------",
                    "[03:00:15] Contract Address: 0x8fa37b192cd9d3e8a10b17182749e5d283c1aa93",
                    "[03:00:15] Transaction Hash: 0xde43ab8972f6a5b1cd92f8a1052739ea019a71be7ff",
                    "[03:00:15] Decrypted State: NULL (Confidential)",
                    "[03:00:15] ENCRYPTED LEDGER ENTRY: 0xf83a21bc0849de71ab523de7bc128913ac87216a...",
                    "[03:00:15] ----------------------------------------------------------------------",
                    "[03:00:15] Deployment complete. Contract is active and ready."
                )
            )
        )
    ) }

    val activeKey by pgpViewModel.activeKey.collectAsState()

    fun deployPrivateContract() {
        if (isDeployingContract) return
        isDeployingContract = true
        contractDeploymentLogs = emptyList()

        scope.launch {
            val sdf = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            val dateSdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())

            fun addLog(msg: String) {
                val time = sdf.format(java.util.Date())
                contractDeploymentLogs = contractDeploymentLogs + "[$time] $msg"
            }

            addLog("Initializing contract source template: $selectedContractType")
            delay(500)
            addLog("Preparing state compiler VM target: $selectedCompiler")
            delay(500)
            addLog("Analyzing code integrity & constructor parameters...")
            delay(600)
            addLog("Generating client-side ZK-SNARK execution proof (Groth16 setup)...")
            delay(800)
            addLog("Encrypting initial state variable values using Key: ${contractStateEncryptionKey.take(16)}...")
            delay(700)
            val signer = activeKey?.alias ?: "Anonymous PGP Creator"
            addLog("Signing contract deployment commitment via identity: $signer")
            delay(500)
            addLog("Routing encrypted payload through secure Tor circuit socks port...")
            delay(600)
            addLog("Broadcasting transaction to private RPC Gateway with Gas Limit: $deploymentGasLimit...")
            delay(800)

            val charPool = ('0'..'9') + ('a'..'f')
            val randHex = (1..16).map { charPool.random() }.joinToString("")
            val contractAddress = "0x$randHex" + (1000..9999).random()
            val txHash = "0x" + (1..32).map { charPool.random() }.joinToString("")

            addLog("SUCCESS: Transaction mined on L2 private ledger.")
            addLog("----------------------------------------------------------------------")
            addLog("Contract Address: $contractAddress")
            addLog("Transaction Hash: $txHash")
            addLog("Decrypted State: NULL (Confidential)")
            val cipher = (1..64).map { charPool.random() }.joinToString("")
            addLog("ENCRYPTED LEDGER ENTRY: 0x${cipher.take(48)}...")
            addLog("----------------------------------------------------------------------")
            addLog("Deployment complete. Contract is active and ready.")

            val newContract = DeployedPrivateContract(
                contractId = "CON-" + (10000..99999).random(),
                name = if (selectedContractType.contains("Token")) contractTokenName else selectedContractType.split(" ").first(),
                type = selectedContractType,
                compiler = selectedCompiler,
                address = contractAddress,
                txHash = txHash,
                timestamp = dateSdf.format(java.util.Date()),
                parameters = mapOf(
                    "Token Name" to contractTokenName,
                    "Supply" to contractInitialSupply,
                    "Encryption Key" to contractStateEncryptionKey.take(12) + "...",
                    "Salt" to deploymentSalt,
                    "Gas" to deploymentGasLimit
                ),
                encryptedLedgerLogs = contractDeploymentLogs
            )

            deployedContractsList = listOf(newContract) + deployedContractsList
            isDeployingContract = false
            Toast.makeText(context, "Private Smart Contract Deployed!", Toast.LENGTH_SHORT).show()
        }
    }

    fun runPrivateContract() {
        if (isCompilingZKProof) return
        if (privateKeyPhrase.trim().isEmpty()) {
            Toast.makeText(context, "Please enter your secret voting hash/passphrase!", Toast.LENGTH_SHORT).show()
            return
        }

        isCompilingZKProof = true
        generatedZKProof = ""
        contractTransactionReceipt = ""

        scope.launch {
            delay(1500) // Simulating ZK prover (Groth16 / Plonk prover executing)
            val randomProofHex = (1..32).map { ('a'..'f').random() }.joinToString("")
            generatedZKProof = "Proof_Groth16_NoirL2_[0x${randomProofHex.take(12)}...]"
            delay(1000) // Submitting and verifying on smart contract
            contractTransactionReceipt = "ZK_TX_RECEIPT:\n- Proof Validated: TRUE\n- Commitment Stored: 0x${(10000..99999).random()}\n- State tally increased without choice leakage."
            isCompilingZKProof = false
            Toast.makeText(context, "Private Smart Contract Executed!", Toast.LENGTH_SHORT).show()
        }
    }

    fun signDocument() {
        val activeKeyVal = activeKey
        if (activeKeyVal == null) {
            Toast.makeText(context, "No active PGP key selected to sign document!", Toast.LENGTH_LONG).show()
            return
        }
        if (documentContent.trim().isEmpty()) {
            Toast.makeText(context, "Please enter document content to sign", Toast.LENGTH_SHORT).show()
            return
        }

        isSigningDoc = true
        scope.launch {
            delay(600)
            try {
                val hash = sha256(documentContent)
                val privKey = CryptoHelper.parsePrivateKey(activeKeyVal.privateKeyArmored)
                val sig = CryptoHelper.sign(hash, privKey)

                docHash = hash
                docSignature = sig
                isSigningDoc = false
                Toast.makeText(context, "Document hashed and cryptographically signed!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                isSigningDoc = false
                Toast.makeText(context, "Signing failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun registerDocumentOnBlockchain() {
        if (docHash.isEmpty() || docSignature.isEmpty()) {
            Toast.makeText(context, "Please hash and sign the document first!", Toast.LENGTH_SHORT).show()
            return
        }

        isRegisteringDoc = true
        docSubmissionResult = ""

        val activeKeyVal = activeKey
        val docId = "DOC-" + (10000..99999).random()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val timestampStr = sdf.format(Date())
        val txHash = "0x" + (1..24).map { ('0'..'9').random() }.joinToString("") + "7fce"

        val payload = """
        {
          "transaction_type": "DOCUMENT_ANCHOR",
          "doc_id": "$docId",
          "title": "$documentTitle",
          "content_hash": "$docHash",
          "signature": "$docSignature",
          "signer_alias": "${activeKeyVal?.alias ?: "Anonymous"}",
          "signer_pubkey_fingerprint": "${activeKeyVal?.email ?: ""}",
          "anchored_tx": "$txHash",
          "timestamp": "$timestampStr"
        }
        """.trimIndent()

        val url = docGatewayUrl.trim()
        if (url.startsWith("http")) {
            val client = OkHttpClient()
            val mediaType = "application/json".toMediaTypeOrNull()
            val requestBody = payload.toRequestBody(mediaType)
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .addHeader("User-Agent", "AnonymityLab/1.0 TorBrowser/11.5")
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    scope.launch {
                        isRegisteringDoc = false
                        docSubmissionResult = "RPC Gateway Error: ${e.message}\n\nLocal Blockchain State Saved."
                        val newDoc = RegisteredDoc(
                            docId = docId,
                            title = documentTitle,
                            contentHash = docHash,
                            signature = docSignature,
                            txHash = txHash,
                            status = "Pending (Offline Saved)",
                            timestamp = timestampStr
                        )
                        registeredDocsList = listOf(newDoc) + registeredDocsList
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val code = response.code
                    val body = response.body?.string() ?: ""
                    scope.launch {
                        isRegisteringDoc = false
                        docSubmissionResult = "VALIDATED & ANCHORED IN BLOCK!\nHTTP Status: $code\nTxHash: $txHash\n\nRPC Node Response:\n$body"
                        val newDoc = RegisteredDoc(
                            docId = docId,
                            title = documentTitle,
                            contentHash = docHash,
                            signature = docSignature,
                            txHash = txHash,
                            status = "Confirmed on L2 Blockchain",
                            timestamp = timestampStr
                        )
                        registeredDocsList = listOf(newDoc) + registeredDocsList
                        Toast.makeText(context, "Document anchored on blockchain!", Toast.LENGTH_SHORT).show()
                    }
                }
            })
        } else {
            isRegisteringDoc = false
            docSubmissionResult = "Successfully anchored to local virtual ledger.\nTxHash: $txHash"
            val newDoc = RegisteredDoc(
                docId = docId,
                title = documentTitle,
                contentHash = docHash,
                signature = docSignature,
                txHash = txHash,
                status = "Confirmed (Local)",
                timestamp = timestampStr
            )
            registeredDocsList = listOf(newDoc) + registeredDocsList
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceDark)
    ) {
        // Tab indicator header
        TabRow(
            selectedTabIndex = activeSubTab,
            containerColor = SlateDeep,
            contentColor = KryptonGreen
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Done, contentDescription = "ZK Contracts", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Zero-Knowledge", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = "Doc Anchor", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Blockchain Docs", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
            Tab(
                selected = activeSubTab == 2,
                onClick = { activeSubTab = 2 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VpnKey, contentDescription = "Deploy Contract", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Deploy Contract", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                selectedContentColor = KryptonGreen,
                unselectedContentColor = TextMuted
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (activeSubTab == 0) {
                // ==========================================
                // SUB-TAB 0: ZERO-KNOWLEDGE CONTRACTS (ORIGINAL)
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Done,
                                contentDescription = "ZK Contracts",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Confidential Smart Contracts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Column {
                            Text(
                                text = "Most blockchains run transparent code. In a Confidential Contract (such as Aztec or Secret Network), you generate a client-side ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                lineHeight = 20.sp
                            )
                            if (onOpenInsightsWithTerm != null) {
                                CryptotermTooltip(
                                    termId = "zkp",
                                    termName = "Zero-Knowledge Proofs",
                                    shortDef = "Proves mathematical statements without revealing underlying data.",
                                    color = KryptonGreen,
                                    onOpenDrawerWithTerm = onOpenInsightsWithTerm
                                ) {
                                    Text(
                                        text = "Zero-Knowledge Proof (zk-SNARK) ↗",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = KryptonGreen,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                        lineHeight = 20.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = "Zero-Knowledge Proof (zk-SNARK)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    lineHeight = 20.sp
                                )
                            }
                            Text(
                                text = " confirming your transaction's math is correct, and only submit the proof. The network updates the contract state without seeing your actual input values.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ZK-SNARK VOTING SIMULATOR",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = KryptonGreen,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Select Confidential Choice (Private Input):",
                            fontSize = 11.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("PROPOSAL_X", "PROPOSAL_Y").forEach { option ->
                                val selected = confidentialChoice == option
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) KryptonGreen else SlateDeep.copy(alpha = 0.5f))
                                        .border(1.dp, if (selected) KryptonGreen else TextMuted.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .clickable { confidentialChoice = option }
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = option,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (selected) SpaceDark else TextWhite
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = privateKeyPhrase,
                            onValueChange = { privateKeyPhrase = it },
                            label = { Text("Private Passphrase (Secret Input)", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = KryptonGreen,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedLabelColor = KryptonGreen,
                                unfocusedLabelColor = TextMuted,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("private_passphrase_input"),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { runPrivateContract() },
                            enabled = !isCompilingZKProof,
                            colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compile_zk_contract_button"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            if (isCompilingZKProof) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SpaceDark, strokeWidth = 2.dp)
                            } else {
                                Text("Generate Proof & Execute Contract", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isCompilingZKProof) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Running Noir compiler client-side to generate zero-knowledge proof...",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = LaserCyan,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (generatedZKProof.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "COMPILATION RESULT: ZK-SNARK PROOF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = LaserCyan,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = generatedZKProof,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = LaserCyan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black)
                                    .border(1.dp, LaserCyan.copy(alpha = 0.3f))
                                    .padding(8.dp)
                            )
                        }

                        if (contractTransactionReceipt.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "ON-CHAIN PRIVATE RECEIPT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = KryptonGreen,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = contractTransactionReceipt,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = KryptonGreen,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SlateDeep.copy(alpha = 0.5f))
                                    .border(1.dp, KryptonGreen.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            } else if (activeSubTab == 1) {
                // ==========================================
                // SUB-TAB 1: BLOCKCHAIN DOCUMENT TRANSFER & ANCHORING
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Blockchain Docs",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Secure Document Transfer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Anchor digital contracts, transaction receipts, or agreements onto the decentralized ledger. Generates an immutable cryptographic commitment hash signed with your private PGP identity.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            lineHeight = 18.sp
                        )
                    }
                }

                // DOCUMENT ANCHORING FORM
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "DOCUMENT COMMITMENT GENERATOR",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = KryptonGreen,
                            fontFamily = FontFamily.Monospace
                        )

                        OutlinedTextField(
                            value = documentTitle,
                            onValueChange = { documentTitle = it },
                            label = { Text("Document File Name / Title", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        )

                        OutlinedTextField(
                            value = documentContent,
                            onValueChange = { documentContent = it },
                            label = { Text("Document Payload / Plaintext Data", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 6,
                            textStyle = TextStyle(fontSize = 12.sp)
                        )

                        OutlinedTextField(
                            value = docGatewayUrl,
                            onValueChange = { docGatewayUrl = it },
                            label = { Text("Blockchain RPC Gateway URL", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LaserCyan),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        )

                        // ACTIVE KEY BANNER
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SlateDeep.copy(alpha = 0.3f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Active Key",
                                tint = if (activeKey != null) KryptonGreen else ErrorRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (activeKey != null) "Signing Identity: ${activeKey!!.alias}" else "No active signing key",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextWhite
                                )
                                Text(
                                    text = if (activeKey != null) activeKey!!.email else "Go to PGP Tab to generate a key",
                                    fontSize = 10.sp,
                                    color = TextMuted,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // ACTIONS ROW
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { signDocument() },
                                colors = ButtonDefaults.buttonColors(containerColor = LaserCyan, contentColor = SpaceDark),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                enabled = !isSigningDoc && activeKey != null
                            ) {
                                if (isSigningDoc) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = SpaceDark, strokeWidth = 1.5.dp)
                                } else {
                                    Text("Sign & Hash", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }

                            Button(
                                onClick = { registerDocumentOnBlockchain() },
                                colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                                modifier = Modifier.weight(1.2f),
                                shape = RoundedCornerShape(8.dp),
                                enabled = !isRegisteringDoc && docHash.isNotEmpty()
                            ) {
                                if (isRegisteringDoc) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = SpaceDark, strokeWidth = 1.5.dp)
                                } else {
                                    Text("Anchor on Chain", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }

                        if (docHash.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "GENERATED SHA-256 DOCUMENT HASH",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LaserCyan,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = docHash,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = LaserCyan,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black)
                                        .border(0.5.dp, LaserCyan.copy(alpha = 0.3f))
                                        .padding(8.dp)
                                )

                                Text(
                                    text = "CRYPTOGRAPHIC SIGNATURE (PROOF OF SENDER)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KryptonGreen,
                                    fontFamily = FontFamily.Monospace
                                )
                                SelectionContainer {
                                    Text(
                                        text = docSignature,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = KryptonGreen,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.Black)
                                            .border(0.5.dp, KryptonGreen.copy(alpha = 0.3f))
                                            .padding(8.dp)
                                            .height(110.dp)
                                            .verticalScroll(rememberScrollState())
                                            .clickable {
                                                clipboardManager.setText(AnnotatedString(docSignature))
                                                Toast.makeText(context, "Copied document signature!", Toast.LENGTH_SHORT).show()
                                            }
                                    )
                                }
                                Text(
                                    text = "Tapping the signature block copies the armored digital proof.",
                                    fontSize = 9.sp,
                                    color = TextMuted
                                )
                            }
                        }

                        if (docSubmissionResult.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "BLOCKCHAIN LEDGER BROADCAST STATUS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TerminalAmber,
                                fontFamily = FontFamily.Monospace
                            )
                            SelectionContainer {
                                Text(
                                    text = docSubmissionResult,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = TerminalAmber,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black)
                                        .border(1.dp, TerminalAmber.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .padding(10.dp)
                                        .heightIn(max = 140.dp)
                                        .verticalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }

                // REGISTERED DOCUMENT LEDGER RECORD INDEX
                Text(
                    text = "BLOCKCHAIN LEDGER ANCHOR RECORDS (${registeredDocsList.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = LaserCyan,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp)
                )

                if (registeredDocsList.isEmpty()) {
                    Text(
                        text = "No immutable document records registered to the ledger yet.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                } else {
                    registeredDocsList.forEach { doc ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = doc.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = TextWhite,
                                        fontFamily = FontFamily.Monospace
                                    )

                                    Text(
                                        text = doc.status,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (doc.status.contains("L2")) KryptonGreen else LaserCyan,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                Text(
                                    text = "Doc Hash (SHA-256): ${doc.contentHash}",
                                    fontSize = 11.sp,
                                    color = LaserCyan,
                                    fontFamily = FontFamily.Monospace
                                )

                                Text(
                                    text = "On-Chain Commit Tx: ${doc.txHash}",
                                    fontSize = 11.sp,
                                    color = TerminalAmber,
                                    fontFamily = FontFamily.Monospace
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ID: ${doc.docId}",
                                        fontSize = 11.sp,
                                        color = TextMuted,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = doc.timestamp,
                                        fontSize = 10.sp,
                                        color = TextMuted,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // ==========================================
                // SUB-TAB 2: PRIVATE SMART CONTRACT DEPLOYER (NEW)
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = "Private Deployment",
                                tint = KryptonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Private Contract Deployer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Compile and deploy privacy-preserving smart contracts on a virtual decentralized ledger. Zero-Knowledge state storage protects transaction and identity inputs from public inspection while confirming execution correctness.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            lineHeight = 18.sp
                        )
                    }
                }

                // DEPLOYMENT PARAMETERS FORM
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "DEFINE TRANSACTION PARAMETERS",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = KryptonGreen,
                            fontFamily = FontFamily.Monospace
                        )

                        // Contract Type Dropdown-like Selector
                        Text(
                            text = "Contract Template:",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val templates = listOf("Confidential Token (zks-ERC20)", "Private DAO Voting", "Darkpool Exchange")
                            templates.forEach { type ->
                                val selected = selectedContractType == type
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) KryptonGreen else SlateDeep.copy(alpha = 0.5f))
                                        .border(1.dp, if (selected) KryptonGreen else TextMuted.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .clickable { selectedContractType = type }
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when(type) {
                                            "Confidential Token (zks-ERC20)" -> "Token"
                                            "Private DAO Voting" -> "DAO"
                                            else -> "Darkpool"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) SpaceDark else TextWhite
                                    )
                                }
                            }
                        }

                        // Compiler/VM Target Selector
                        Text(
                            text = "Target Prover / VM:",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val vms = listOf("Aztec Noir VM", "Secret WASM", "Aleo Leo-VM")
                            vms.forEach { vm ->
                                val selected = selectedCompiler == vm
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) LaserCyan else SlateDeep.copy(alpha = 0.5f))
                                        .border(1.dp, if (selected) LaserCyan else TextMuted.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .clickable { selectedCompiler = vm }
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = vm,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) SpaceDark else TextWhite
                                    )
                                }
                            }
                        }

                        // Conditional Token inputs
                        if (selectedContractType == "Confidential Token (zks-ERC20)") {
                            OutlinedTextField(
                                value = contractTokenName,
                                onValueChange = { contractTokenName = it },
                                label = { Text("Token Symbol", color = TextMuted) },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            )

                            OutlinedTextField(
                                value = contractInitialSupply,
                                onValueChange = { contractInitialSupply = it },
                                label = { Text("Initial Private Supply", color = TextMuted) },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            )
                        }

                        OutlinedTextField(
                            value = contractStateEncryptionKey,
                            onValueChange = { contractStateEncryptionKey = it },
                            label = { Text("State Encryption Private Key", color = TextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = KryptonGreen),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = deploymentSalt,
                                onValueChange = { deploymentSalt = it },
                                label = { Text("Salt (Entropy)", color = TextMuted) },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LaserCyan),
                                modifier = Modifier.weight(1f),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            )

                            OutlinedTextField(
                                value = deploymentGasLimit,
                                onValueChange = { deploymentGasLimit = it },
                                label = { Text("Gas Limit", color = TextMuted) },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LaserCyan),
                                modifier = Modifier.weight(1f),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            )
                        }

                        // ACTIVE KEY BANNER
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SlateDeep.copy(alpha = 0.3f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Active Identity",
                                tint = if (activeKey != null) KryptonGreen else TerminalAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (activeKey != null) "Deployer Signature Identity: ${activeKey!!.alias}" else "No active PGP key selected",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextWhite
                                )
                                Text(
                                    text = if (activeKey != null) "Using email: ${activeKey!!.email}" else "Will deploy anonymously",
                                    fontSize = 10.sp,
                                    color = TextMuted,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // Actions Row
                        Button(
                            onClick = { deployPrivateContract() },
                            colors = ButtonDefaults.buttonColors(containerColor = KryptonGreen, contentColor = SpaceDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("deploy_private_contract_button"),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isDeployingContract
                        ) {
                            if (isDeployingContract) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = SpaceDark, strokeWidth = 1.5.dp)
                            } else {
                                Text("Compile, Sign & Deploy Private Contract", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // LIVE LOG TERMINAL
                if (isDeployingContract || contractDeploymentLogs.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LaserCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isDeployingContract) TerminalAmber else KryptonGreen)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isDeployingContract) "COMPILING & GENERATING PROOF..." else "ENCRYPTED LEDGER EMISSION LOGS",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = LaserCyan,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                if (isDeployingContract) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        color = LaserCyan,
                                        strokeWidth = 1.5.dp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    contractDeploymentLogs.forEach { log ->
                                        Text(
                                            text = log,
                                            color = if (log.contains("SUCCESS") || log.contains("Contract Address") || log.contains("Transaction Hash")) KryptonGreen else LaserCyan,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // DEPLOYED CONTRACTS INDEX
                Text(
                    text = "PRIVATE LEDGER CONTRACT DEPLOYMENTS (${deployedContractsList.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = LaserCyan,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp)
                )

                if (deployedContractsList.isEmpty()) {
                    Text(
                        text = "No private smart contracts deployed to the virtual ledger yet.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                } else {
                    deployedContractsList.forEach { contract ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateDeep.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, TextMuted.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = contract.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = TextWhite,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = contract.type,
                                            fontSize = 10.sp,
                                            color = TextMuted
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(KryptonGreen.copy(alpha = 0.15f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "DEPLOYED",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KryptonGreen,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }

                                Text(
                                    text = "Contract Address: ${contract.address}",
                                    fontSize = 11.sp,
                                    color = LaserCyan,
                                    fontFamily = FontFamily.Monospace
                                )

                                Text(
                                    text = "Deployment Tx: ${contract.txHash}",
                                    fontSize = 11.sp,
                                    color = TerminalAmber,
                                    fontFamily = FontFamily.Monospace
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ID: ${contract.contractId} | ${contract.compiler}",
                                        fontSize = 11.sp,
                                        color = TextMuted,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = contract.timestamp,
                                        fontSize = 10.sp,
                                        color = TextMuted,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                // Constructor parameters display
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    contract.parameters.forEach { (key, value) ->
                                        Text(
                                            text = "$key: $value",
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = TextMuted
                                        )
                                    }
                                }

                                val isExpanded = expandedContractId == contract.contractId
                                Button(
                                    onClick = {
                                        expandedContractId = if (isExpanded) null else contract.contractId
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isExpanded) ErrorRed.copy(alpha = 0.2f) else LaserCyan.copy(alpha = 0.15f),
                                        contentColor = if (isExpanded) ErrorRed else LaserCyan
                                    ),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Toggle logs",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isExpanded) "Hide Encrypted Ledger Logs" else "View Encrypted Ledger Logs",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (isExpanded) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color.Black),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, LaserCyan.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .heightIn(max = 160.dp)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            contract.encryptedLedgerLogs.forEach { log ->
                                                Text(
                                                    text = log,
                                                    color = if (log.contains("SUCCESS") || log.contains("Contract Address") || log.contains("Transaction Hash")) KryptonGreen else LaserCyan,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
