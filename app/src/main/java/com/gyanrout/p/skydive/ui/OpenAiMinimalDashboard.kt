package com.gyanrout.p.skydive.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PauseCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hexagon
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.gyanrout.p.skydive.agent.NocaPlannerClient
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.ApiProvider
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.PyState
import com.gyanrout.p.skydive.data.RouteMode
import com.gyanrout.p.skydive.service.PAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val ElectricBlue = Color(0xFF1E90FF)
private val DeepBlue = Color(0xFF0057FF)
private val SkyText = Color(0xFF7DB9FF)
private val MutedText = Color(0xFF9AA3B2)
private val SheetBg = Color(0xFF12141C)

private enum class PySheet { TASKS, SCAN, BRAIN, QUICK, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PyFlagshipScreen(
    onListen: () -> Unit,
    onRunCommand: (String) -> Unit,
    onStop: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val context = LocalContext.current
    val state by PPreferences.state.collectAsState()
    val detail by PPreferences.detail.collectAsState()
    val progress by PPreferences.progress.collectAsState()
    val chime by PPreferences.chime.collectAsState()

    var sheet by remember { mutableStateOf<PySheet?>(null) }
    var dockIndex by remember { mutableIntStateOf(0) }
    var askText by remember { mutableStateOf("") }
    var islandExpanded by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(!PPreferences.onboardingDone) }
    var chimeVisible by remember { mutableStateOf(false) }
    var chimeText by remember { mutableStateOf("Py!") }

    LaunchedEffect(chime) {
        val c = chime ?: return@LaunchedEffect
        chimeText = c.first
        chimeVisible = true
        delay(1700L)
        chimeVisible = false
    }
    LaunchedEffect(state) {
        if (state == PyState.WORKING || state == PyState.PAUSED) islandExpanded = true
        if (state == PyState.IDLE || state == PyState.DONE) {
            delay(1600L)
            islandExpanded = false
        }
    }

    fun submitAsk() {
        val cmd = askText.trim()
        if (cmd.isBlank()) return
        askText = ""
        sheet = null
        onRunCommand(cmd)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        BottomGlow()

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                IslandCapsule(
                    state = state,
                    progress = progress,
                    expanded = islandExpanded,
                    onTap = { islandExpanded = !islandExpanded },
                    onStop = onStop
                )
                AnimatedVisibility(
                    visible = chimeVisible,
                    enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.85f),
                    exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.9f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 44.dp, end = 18.dp)
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xE0141A28))
                            .border(1.dp, Color(0xFF6EBEFF).copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(chimeText, color = Color(0xFFBFE4FF), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }

            Spacer(Modifier.height(34.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PyOrb(state = state, onTap = {
                    if (state == PyState.LISTENING) {
                        // second tap: keep listening; voice result runs the task
                        PyChime.listening()
                    } else {
                        onListen()
                    }
                })
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = when (state) {
                    PyState.IDLE -> "TAP THE ORB · SAY \"PY\""
                    PyState.LISTENING -> "LISTENING. GO AHEAD, GYAN."
                    PyState.THINKING -> "PY IS THINKING"
                    PyState.WORKING -> "PY IS WORKING"
                    PyState.PAUSED -> "PAUSED FOR YOU"
                    PyState.DONE -> "DONE"
                    PyState.ERROR -> "NEEDS ATTENTION"
                },
                color = SkyText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.4.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.weight(1f))
            Text(
                "Hello Gyan",
                color = MutedText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "How can I help\nyou today?",
                color = Color.White,
                fontSize = 31.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 37.sp,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (state != PyState.IDLE && detail.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    detail,
                    color = SkyText.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                )
            }
            Spacer(Modifier.weight(1f))

            ChatBar(
                text = askText,
                onTextChange = { askText = it },
                listening = state == PyState.LISTENING,
                onWaveTap = onListen,
                onSend = { submitAsk() }
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LensDock(
                    selected = dockIndex,
                    onSelect = { i ->
                        dockIndex = i
                        sheet = when (i) {
                            1 -> PySheet.TASKS
                            2 -> PySheet.SCAN
                            3 -> PySheet.BRAIN
                            else -> null
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color(0xB816161C))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .combinedClickable(
                            onClick = { sheet = PySheet.QUICK },
                            onLongClick = { sheet = PySheet.SETTINGS }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Quick command. Long press for Settings", tint = Color.White, modifier = Modifier.size(27.dp))
                }
            }
            Spacer(Modifier.height(26.dp))
        }

        if (showOnboarding) {
            OnboardingCard(
                onOpenAccessibility = onOpenAccessibility,
                onOpenOverlay = onOpenOverlay,
                onRequestMic = onRequestMic,
                onRequestNotifications = onRequestNotifications,
                onOpenBrain = { sheet = PySheet.BRAIN },
                onDone = {
                    PPreferences.onboardingDone = true
                    showOnboarding = false
                }
            )
        }
    }

    val currentSheet = sheet
    if (currentSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                sheet = null
                if (dockIndex != 0) dockIndex = 0
            },
            sheetState = sheetState,
            containerColor = SheetBg,
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            dragHandle = {
                Box(
                    Modifier.padding(top = 12.dp, bottom = 4.dp)
                        .size(width = 44.dp, height = 5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.3f))
                )
            }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp)
            ) {
                when (currentSheet) {
                    PySheet.TASKS -> TasksSheet()
                    PySheet.SCAN -> ScanSheet(
                        onOpenAccessibility = onOpenAccessibility,
                        onAskScreen = {
                            sheet = null
                            dockIndex = 0
                            onRunCommand("Look at this screen and tell me what is here and what I can tap. Do not tap anything yet.")
                        }
                    )
                    PySheet.BRAIN -> BrainSheet()
                    PySheet.QUICK -> QuickSheet { cmd ->
                        sheet = null
                        dockIndex = 0
                        onRunCommand(cmd)
                    }
                    PySheet.SETTINGS -> SettingsSheet(
                        onOpenAccessibility = onOpenAccessibility,
                        onOpenOverlay = onOpenOverlay,
                        onRequestMic = onRequestMic,
                        onOpenBrain = { sheet = PySheet.BRAIN },
                        onReplayOnboarding = {
                            sheet = null
                            showOnboarding = true
                        }
                    )
                }
            }
        }
    }
}

/** Back-compat name from the previous dashboard. */
@Composable
fun OpenAiMinimalDashboard(
    onSummon: () -> Unit,
    onTestVoice: () -> Unit,
    onRunCommand: (String) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit
) {
    PyFlagshipScreen(
        onListen = onSummon,
        onRunCommand = onRunCommand,
        onStop = {},
        onOpenAccessibility = onOpenAccessibility,
        onOpenOverlay = onOpenOverlay,
        onRequestMic = onTestVoice,
        onRequestNotifications = {}
    )
}

@Composable
private fun BottomGlow() {
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            t = (System.currentTimeMillis() - start) / 1000f
            delay(50L)
        }
    }
    val pulse = 0.88f + 0.12f * sin(t * 1.25f)
    Canvas(Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height + size.height * 0.10f
        val r = size.width * 1.05f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF0066FF).copy(alpha = 0.72f * pulse),
                    Color(0xFF0046DC).copy(alpha = 0.38f * pulse),
                    Color(0xFF001E8C).copy(alpha = 0.14f * pulse),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r
            ),
            radius = r,
            center = Offset(cx, cy)
        )
    }
}

@Composable
private fun IslandCapsule(
    state: PyState,
    progress: Float,
    expanded: Boolean,
    onTap: () -> Unit,
    onStop: () -> Unit
) {
    val busy = state == PyState.LISTENING || state == PyState.THINKING ||
        state == PyState.WORKING || state == PyState.PAUSED
    val targetWidth = when {
        expanded && busy -> 348.dp
        busy -> 262.dp
        expanded -> 220.dp
        else -> 88.dp
    }
    val width by animateDpAsState(targetWidth, spring(dampingRatio = 0.72f, stiffness = 320f), label = "islandWidth")
    Box(
        Modifier
            .width(width)
            .height(42.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF0A0A0C))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onTap() }
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArrowMark(Modifier.size(18.dp), Color(0xFF3D9BFF))
            Spacer(Modifier.width(9.dp))
            Box(Modifier.size(11.dp).clip(CircleShape).background(Color(0xFF1A1A20)))
            if (busy || expanded) {
                Spacer(Modifier.width(10.dp))
                Text(
                    when (state) {
                        PyState.LISTENING -> "Py is listening"
                        PyState.THINKING -> "Py is thinking"
                        PyState.WORKING -> "Py is working"
                        PyState.PAUSED -> "Paused for you"
                        PyState.DONE -> "Done"
                        PyState.ERROR -> "Needs attention"
                        PyState.IDLE -> "Py is ready"
                    },
                    color = Color(0xFFCFE6FF),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (busy) {
                    Spacer(Modifier.width(10.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0.04f, 1f) },
                        modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)),
                        color = Color(0xFF4DD8FF),
                        trackColor = Color.White.copy(alpha = 0.16f)
                    )
                }
                if (expanded && busy) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFFF3B30))
                            .clickable { onStop() }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text("Stop / Take Over", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun ArrowMark(modifier: Modifier = Modifier, color: Color = Color(0xFF3D9BFF)) {
    Canvas(modifier) {
        val s = size.minDimension / 100f
        val path = Path().apply {
            moveTo(22f * s, 8f * s)
            quadraticBezierTo(22f * s, 2f * s, 30f * s, 6f * s)
            lineTo(86f * s, 44f * s)
            quadraticBezierTo(94f * s, 50f * s, 86f * s, 56f * s)
            lineTo(58f * s, 66f * s)
            quadraticBezierTo(50f * s, 69f * s, 44f * s, 76f * s)
            lineTo(34f * s, 90f * s)
            quadraticBezierTo(28f * s, 97f * s, 24f * s, 89f * s)
            lineTo(20f * s, 16f * s)
            quadraticBezierTo(19f * s, 11f * s, 22f * s, 8f * s)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
private fun ChatBar(
    text: String,
    onTextChange: (String) -> Unit,
    listening: Boolean,
    onWaveTap: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x661E3C82), Color(0x800A46DC))
                )
            )
            .border(1.dp, Color(0xFF8CCDFF).copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(start = 22.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text("Ask anything...", color = Color(0xFFAEBDD2), fontSize = 16.5.sp)
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.5.sp),
                cursorBrush = SolidColor(Color(0xFF8FD0FF)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        AnimatedVisibility(visible = text.isNotBlank()) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(ElectricBlue, DeepBlue)))
                    .clickable { onSend() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        WaveBars(listening = listening, onTap = onWaveTap)
    }
}

@Composable
private fun WaveBars(listening: Boolean, onTap: () -> Unit) {
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(listening) {
        if (!listening) return@LaunchedEffect
        val start = System.currentTimeMillis()
        while (true) {
            t = (System.currentTimeMillis() - start) / 1000f
            delay(40L)
        }
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .clickable { onTap() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val base = listOf(12f, 22f, 30f, 18f, 9f)
        base.forEachIndexed { i, h ->
            val height = if (listening) {
                (16f + 13f * sin(t * 9f + i * 1.15f)).coerceIn(6f, 32f)
            } else h
            Box(
                Modifier
                    .width(3.5.dp)
                    .height(height.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFDCECFF))
            )
        }
    }
}

/**
 * Two-part dock left pill with liquid-glass lens (R2 Music behaviour):
 * drag/slide the selected pill, it inflates, icons inside magnify/bend,
 * chromatic edge while dragging, spring settle on the nearest tab.
 */
@Composable
private fun LensDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val icons = listOf(
        Icons.Outlined.Home to "Home",
        Icons.Outlined.Inbox to "Tasks",
        Icons.Outlined.CenterFocusWeak to "Screen vision",
        Icons.Outlined.UnfoldMore to "AI Brain"
    )
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var nearIndex by remember { mutableIntStateOf(selected) }

    BoxWithConstraints(
        modifier
            .height(68.dp)
            .clip(RoundedCornerShape(50))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x852E3444), Color(0x9E10121A))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(8.dp)
    ) {
        val innerWidthDp = maxWidth
        val itemWidthDp = innerWidthDp / 4
        val itemWidthPx = with(density) { itemWidthDp.toPx() }
        val lensX = remember { Animatable(selected * itemWidthPx) }

        LaunchedEffect(selected, itemWidthPx) {
            if (!dragging) {
                lensX.animateTo(
                    selected * itemWidthPx,
                    spring(dampingRatio = 0.62f, stiffness = 420f)
                )
                nearIndex = selected
            }
        }

        val inflate by animateFloatAsState(
            if (dragging) 1.14f else 1f,
            spring(dampingRatio = 0.55f, stiffness = 520f),
            label = "lensInflate"
        )
        val inflateY by animateFloatAsState(
            if (dragging) 1.2f else 1f,
            spring(dampingRatio = 0.55f, stiffness = 520f),
            label = "lensInflateY"
        )

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(itemWidthPx) {
                    detectTapGestures { offset ->
                        val idx = (offset.x / itemWidthPx).toInt().coerceIn(0, 3)
                        nearIndex = idx
                        scope.launch {
                            lensX.animateTo(
                                idx * itemWidthPx,
                                spring(dampingRatio = 0.58f, stiffness = 460f)
                            )
                        }
                        onSelect(idx)
                    }
                }
                .pointerInput(itemWidthPx) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            val target = (offset.x - itemWidthPx / 2f)
                                .coerceIn(0f, itemWidthPx * 3f)
                            scope.launch { lensX.snapTo(target) }
                        },
                        onDragEnd = {
                            dragging = false
                            val idx = ((lensX.value + itemWidthPx / 2f) / itemWidthPx)
                                .toInt().coerceIn(0, 3)
                            nearIndex = idx
                            scope.launch {
                                lensX.animateTo(
                                    idx * itemWidthPx,
                                    spring(dampingRatio = 0.58f, stiffness = 460f)
                                )
                            }
                            onSelect(idx)
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch {
                                lensX.animateTo(
                                    selected * itemWidthPx,
                                    spring(dampingRatio = 0.58f, stiffness = 460f)
                                )
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val target = (lensX.value + dragAmount.x)
                                .coerceIn(0f, itemWidthPx * 3f)
                            scope.launch { lensX.snapTo(target) }
                            nearIndex = ((target + itemWidthPx / 2f) / itemWidthPx)
                                .toInt().coerceIn(0, 3)
                        }
                    )
                }
        ) {
            // Liquid glass lens
            Box(
                Modifier
                    .offset { IntOffset(lensX.value.roundToInt(), 0) }
                    .width(itemWidthDp)
                    .height(52.dp)
                    .graphicsLayer {
                        scaleX = inflate
                        scaleY = inflateY
                    }
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (dragging) 0.38f else 0.30f),
                                Color(0xFFA0D2FF).copy(alpha = 0.14f),
                                Color(0xFF286EFF).copy(alpha = 0.17f),
                                Color.White.copy(alpha = 0.10f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        if (dragging) Color(0xFFFF82DC).copy(alpha = 0.35f)
                        else Color.White.copy(alpha = 0.42f),
                        RoundedCornerShape(50)
                    )
            ) {
                // Magnified icons inside the lens (background bend feel)
                Row(
                    Modifier
                        .width(innerWidthDp)
                        .height(52.dp)
                        .graphicsLayer {
                            translationX = -lensX.value
                            scaleX = if (dragging) 1.18f else 1.1f
                            scaleY = if (dragging) 1.18f else 1.1f
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                                (lensX.value + itemWidthPx / 2f) / (itemWidthPx * 4f), 0.5f
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    icons.forEach { (icon, label) ->
                        Box(Modifier.width(itemWidthDp), contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(27.dp))
                        }
                    }
                }
                // Specular top highlight
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.5f), Color.Transparent)
                            )
                        )
                )
            }

            // Base icons row
            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                icons.forEachIndexed { i, (icon, label) ->
                    val scale by animateFloatAsState(
                        when {
                            dragging && nearIndex == i -> 1.24f
                            selected == i -> 1.07f
                            else -> 1f
                        },
                        spring(dampingRatio = 0.5f, stiffness = 520f),
                        label = "dockIconScale$i"
                    )
                    Box(
                        Modifier.width(itemWidthDp).height(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = Color.White.copy(alpha = if (abs(lensX.value - i * itemWidthPx) < itemWidthPx * 0.55f) 0f else 1f),
                            modifier = Modifier.size(26.dp).graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                        )
                    }
                }
            }
        }
    }
}

// ---------------- Sheets ----------------

@Composable
private fun SheetHeader(title: String, subtitle: String) {
    Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(4.dp))
    Text(subtitle, color = MutedText, fontSize = 13.5.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    end: @Composable () -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF0078FF).copy(alpha = 0.16f))
                .border(1.dp, Color(0xFF8CCDFF).copy(alpha = 0.18f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF8FD0FF), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MutedText, fontSize = 12.5.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        end()
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.07f)))
}

@Composable
private fun StatusPill(text: String, good: Boolean = true) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (good) Color(0xFF00C878).copy(alpha = 0.16f) else Color(0xFF008CFF).copy(alpha = 0.18f))
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            color = if (good) Color(0xFF4ADE80) else Color(0xFF6EC3FF),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TasksSheet() {
    val tasks by PPreferences.tasks.collectAsState()
    SheetHeader("Tasks", "Automation history")
    if (tasks.isEmpty()) {
        Text(
            "No tasks yet. Tap the orb or type a command and Py will work here. Finished, paused and failed tasks will appear in this list.",
            color = MutedText, fontSize = 14.sp, lineHeight = 20.sp
        )
        Spacer(Modifier.height(16.dp))
    } else {
        tasks.forEach { task ->
            val icon = when (task.status) {
                "Done" -> Icons.Filled.CheckCircle
                "Paused" -> Icons.Filled.PauseCircleFilled
                else -> Icons.Filled.ErrorOutline
            }
            SheetRow(icon, task.title, "${task.timeLabel} · ${task.detail}") {
                StatusPill(task.status, good = task.status == "Done")
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = { PPreferences.clearTasks() }) {
            Text("Clear history", color = Color.White)
        }
    }
}

@Composable
private fun ScanSheet(onOpenAccessibility: () -> Unit, onAskScreen: () -> Unit) {
    var refresh by remember { mutableIntStateOf(0) }
    ResumeRefresh { refresh++ }
    val accessibilityOn = remember(refresh) { PAccessibilityService.isConnected() }
    var scanResult by remember { mutableStateOf<String?>(null) }
    val hasVisionKey = ApiProvider.entries.any { it.vision && PPreferences.hasKey(it) }

    SheetHeader("Screen Vision", "Py reads the screen and finds the right control.")
    // Scan frame
    Box(
        Modifier.fillMaxWidth().height(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(190.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF0078FF).copy(alpha = 0.22f), Color.White.copy(alpha = 0.03f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(170.dp)) {
                val corner = 38.dp.toPx()
                val stroke = Stroke(width = 3.5.dp.toPx())
                val c = Color(0xFF4DD8FF)
                // four corners
                drawLine(c, Offset(0f, corner), Offset(0f, 14.dp.toPx()), stroke.width)
                drawLine(c, Offset(0f, 0f), Offset(corner, 0f), stroke.width)
                drawLine(c, Offset(size.width - corner, 0f), Offset(size.width, 0f), stroke.width)
                drawLine(c, Offset(size.width, 0f), Offset(size.width, corner), stroke.width)
                drawLine(c, Offset(0f, size.height - corner), Offset(0f, size.height), stroke.width)
                drawLine(c, Offset(0f, size.height), Offset(corner, size.height), stroke.width)
                drawLine(c, Offset(size.width - corner, size.height), Offset(size.width, size.height), stroke.width)
                drawLine(c, Offset(size.width, size.height - corner), Offset(size.width, size.height), stroke.width)
            }
            Icon(Icons.Outlined.CenterFocusWeak, contentDescription = null, tint = Color(0xFF4DD8FF), modifier = Modifier.size(44.dp))
        }
    }
    Spacer(Modifier.height(8.dp))
    SheetRow(
        Icons.Outlined.CenterFocusWeak,
        "Hybrid vision + UI tree",
        "Screenshot and UI hierarchy for accurate taps"
    ) {
        StatusPill(if (accessibilityOn) "Ready" else "Off", good = accessibilityOn)
    }
    SheetRow(
        Icons.Outlined.AutoAwesome,
        "Vision planner",
        if (hasVisionKey) "Gemini / OpenRouter key saved" else "NOT CONFIGURED — add a Gemini or OpenRouter key in AI Brain"
    ) {
        StatusPill(if (hasVisionKey) "Ready" else "NOT CONFIGURED", good = hasVisionKey)
    }
    scanResult?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, color = Color(0xFFCFE6FF), fontSize = 13.5.sp, lineHeight = 19.sp)
    }
    Spacer(Modifier.height(16.dp))
    if (!accessibilityOn) {
        Button(
            onClick = onOpenAccessibility,
            colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Turn on Py Screen Control", fontWeight = FontWeight.Bold) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val service = PAccessibilityService.instance
                    if (service == null) {
                        scanResult = "Py Screen Control is off. Turn it on in Accessibility settings."
                    } else {
                        val nodes = service.dumpUiTree()
                        val labels = nodes.map { it.text.ifBlank { it.contentDesc } }
                            .filter { it.isNotBlank() }.distinct().take(10)
                        scanResult = "Read ${nodes.size} controls on this screen." +
                            if (labels.isEmpty()) " No readable labels found."
                            else "\nVisible: " + labels.joinToString(", ")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
                modifier = Modifier.weight(1f).height(50.dp)
            ) { Text("Read screen now", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = onAskScreen,
                modifier = Modifier.weight(1f).height(50.dp)
            ) { Text("Ask Py about screen", color = Color.White) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrainSheet() {
    val scope = rememberCoroutineScope()
    val planner = remember { NocaPlannerClient() }
    var route by remember { mutableStateOf(PPreferences.routeMode) }
    var active by remember { mutableStateOf(PPreferences.activeProvider) }
    var refresh by remember { mutableIntStateOf(0) }
    val keyInputs = remember { mutableStateMapOf<String, String>() }
    val modelInputs = remember {
        mutableStateMapOf<String, String>().apply {
            ApiProvider.entries.forEach { put(it.id, PPreferences.modelFor(it)) }
        }
    }
    val latency = remember { mutableStateMapOf<String, String>() }
    val testing = remember { mutableStateMapOf<String, Boolean>() }
    var message by remember { mutableStateOf<String?>(null) }

    SheetHeader(
        "AI Brain · BYOK",
        "Add your own API key and switch providers at any time. Keys stay encrypted on this phone and are never shown again."
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RouteMode.entries.forEach { mode ->
            val selected = route == mode
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.05f))
                    .border(1.dp, if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .clickable {
                        route = mode
                        PPreferences.routeMode = mode
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(mode.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    message?.let {
        Text(it, color = Color(0xFFCFE6FF), fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(6.dp))
    }

    ApiProvider.entries.forEach { provider ->
        val hasKey = remember(refresh, provider) { PPreferences.hasKey(provider) }
        val icon = when (provider) {
            ApiProvider.GEMINI -> Icons.Outlined.AutoAwesome
            ApiProvider.GROQ -> Icons.Outlined.Bolt
            ApiProvider.OPENROUTER -> Icons.Outlined.Hexagon
        }
        SheetRow(icon, provider.label, provider.subtitle) {
            StatusPill(
                latency[provider.id] ?: if (hasKey) "Key saved" else "No key",
                good = hasKey
            )
        }
        // Model chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            provider.models.forEach { model ->
                val selected = modelInputs[provider.id] == model
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) DeepBlue.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .clickable {
                            modelInputs[provider.id] = model
                            PPreferences.setModel(provider, model)
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(model, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        // Custom model + key inputs
        GlassInput(
            value = modelInputs[provider.id].orEmpty(),
            onValueChange = { modelInputs[provider.id] = it },
            placeholder = "Custom model ID",
            password = false
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                GlassInput(
                    value = keyInputs[provider.id].orEmpty(),
                    onValueChange = { keyInputs[provider.id] = it },
                    placeholder = if (hasKey) "Key saved — paste to replace" else "Paste your ${provider.label} API key",
                    password = true
                )
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = {
                    val typed = keyInputs[provider.id].orEmpty()
                    if (typed.isNotBlank()) {
                        runCatching { PPreferences.saveKey(provider, typed) }
                            .onFailure { message = "Key could not be encrypted on this phone. Nothing was saved." }
                        keyInputs[provider.id] = ""
                        refresh++
                    }
                    PPreferences.setModel(provider, modelInputs[provider.id].orEmpty().ifBlank { provider.defaultModel })
                    active = provider
                    PPreferences.activeProvider = provider
                    testing[provider.id] = true
                    latency[provider.id] = "Testing"
                    scope.launch {
                        val result = planner.testConnection(provider, typed)
                        testing[provider.id] = false
                        latency[provider.id] = if (result.ok) "${result.latencyMs} ms" else "Failed"
                        message = result.message
                        refresh++
                    }
                },
                enabled = testing[provider.id] != true,
                colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (testing[provider.id] == true) "Testing" else "Save + Test", fontWeight = FontWeight.Bold)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (active == provider) "Active provider" else "Tap to make active",
                color = if (active == provider) Color(0xFF4ADE80) else MutedText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        active = provider
                        PPreferences.activeProvider = provider
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            Spacer(Modifier.weight(1f))
            if (hasKey) {
                Text(
                    "Remove key",
                    color = Color(0xFFFF8A80),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            PPreferences.clearKey(provider)
                            latency.remove(provider.id)
                            message = "${provider.label} key removed from this phone."
                            refresh++
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    Text(
        "Without any key the AI planner is NOT CONFIGURED. Local commands (open app, back, home, scroll, flashlight, volume) still work.",
        color = MutedText, fontSize = 12.5.sp, lineHeight = 17.sp
    )
}

@Composable
private fun GlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    password: Boolean
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = MutedText, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
            cursorBrush = SolidColor(Color(0xFF8FD0FF)),
            visualTransformation = if (password) PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSheet(onCommand: (String) -> Unit) {
    SheetHeader("Quick Command", "Start a task with one tap.")
    val commands = listOf(
        "Open WhatsApp",
        "Set an alarm for 7 AM",
        "Turn on Wi-Fi",
        "Take a photo",
        "Play music",
        "Lower the brightness",
        "Flashlight on",
        "Scroll down"
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        commands.forEach { cmd ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .clickable { onCommand(cmd) }
                    .padding(horizontal = 15.dp, vertical = 10.dp)
            ) {
                Text(cmd, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "Wi-Fi and brightness open the system panel — Android asks you to flip those switches yourself. Py never fakes them.",
        color = MutedText, fontSize = 12.5.sp, lineHeight = 17.sp
    )
}

@Composable
private fun SettingsSheet(
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenBrain: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    ResumeRefresh { refresh++ }
    val accessibilityOn = remember(refresh) { PAccessibilityService.isConnected() }
    val overlayOn = remember(refresh) { Settings.canDrawOverlays(context) }
    val micOn = remember(refresh) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    var sound by remember { mutableStateOf(PPreferences.soundEnabled) }
    var haptics by remember { mutableStateOf(PPreferences.hapticsEnabled) }
    var island by remember { mutableStateOf(PPreferences.islandEnabled) }

    SheetHeader("Settings", "Permissions · Sound · Wake word")
    SheetRow(Icons.Outlined.AccessibilityNew, "Accessibility Service", "Required for screen control") {
        if (accessibilityOn) StatusPill("On")
        else Button(
            onClick = onOpenAccessibility,
            colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Open", fontWeight = FontWeight.Bold) }
    }
    SheetRow(Icons.Outlined.Layers, "Display over apps", "Arrow cursor + Origin Island") {
        if (overlayOn) StatusPill("On")
        else Button(
            onClick = onOpenOverlay,
            colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Open", fontWeight = FontWeight.Bold) }
    }
    SheetRow(Icons.Outlined.Mic, "Microphone", "Tap-to-listen voice commands") {
        if (micOn) StatusPill("On")
        else Button(
            onClick = onRequestMic,
            colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Allow", fontWeight = FontWeight.Bold) }
    }
    SheetRow(
        Icons.Outlined.Mic,
        "Wake word \"Py\"",
        "NOT CONFIGURED — no free on-device wake engine is bundled. Tap the orb or waveform to listen."
    ) {
        StatusPill("NOT CONFIGURED", good = false)
    }
    SheetRow(Icons.Outlined.GraphicEq, "Py sounds", "Short chimes only. Py never speaks in sentences.") {
        Switch(
            checked = sound,
            onCheckedChange = {
                sound = it
                PPreferences.soundEnabled = it
                if (it) PyChime.wake()
            },
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF0A84FF))
        )
    }
    SheetRow(Icons.Outlined.Bolt, "Haptics", "Soft vibration with chimes and taps") {
        Switch(
            checked = haptics,
            onCheckedChange = {
                haptics = it
                PPreferences.hapticsEnabled = it
            },
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF0A84FF))
        )
    }
    SheetRow(Icons.Outlined.Layers, "Origin Island pill", "Live status pill over other apps") {
        Switch(
            checked = island,
            onCheckedChange = {
                island = it
                PPreferences.islandEnabled = it
            },
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF0A84FF))
        )
    }
    SheetRow(Icons.Outlined.VpnKey, "API Keys", "Gemini · Groq · OpenRouter") {
        Button(
            onClick = onOpenBrain,
            colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Open", fontWeight = FontWeight.Bold) }
    }
    Spacer(Modifier.height(14.dp))
    OutlinedButton(onClick = onReplayOnboarding, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("Replay setup guide", color = Color.White)
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "Py 3.0.0 · Developed by Gyan. Py pauses before payment, OTP, password and delete screens, every time.",
        color = MutedText, fontSize = 12.5.sp, lineHeight = 17.sp
    )
}

@Composable
private fun OnboardingCard(
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBrain: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    ResumeRefresh { refresh++ }
    val accessibilityOn = remember(refresh) { PAccessibilityService.isConnected() }
    val overlayOn = remember(refresh) { Settings.canDrawOverlays(context) }
    val micOn = remember(refresh) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(SheetBg.copy(alpha = 0.97f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(30.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally)
                    .size(width = 44.dp, height = 5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.3f))
            )
            Spacer(Modifier.height(14.dp))
            SheetHeader(
                "Set up Py",
                "Four quick steps. Py only acts when you give a command, and always pauses before payment, OTP or password screens."
            )
            SheetRow(Icons.Outlined.AccessibilityNew, "1 · Screen control", "Lets Py tap, scroll and type for you") {
                if (accessibilityOn) StatusPill("On")
                else Button(onClick = onOpenAccessibility, colors = ButtonDefaults.buttonColors(containerColor = DeepBlue), shape = RoundedCornerShape(12.dp)) {
                    Text("Open", fontWeight = FontWeight.Bold)
                }
            }
            SheetRow(Icons.Outlined.Layers, "2 · Display over apps", "Arrow cursor + Origin Island pill") {
                if (overlayOn) StatusPill("On")
                else Button(onClick = onOpenOverlay, colors = ButtonDefaults.buttonColors(containerColor = DeepBlue), shape = RoundedCornerShape(12.dp)) {
                    Text("Open", fontWeight = FontWeight.Bold)
                }
            }
            SheetRow(Icons.Outlined.Mic, "3 · Microphone", "Tap-to-listen voice commands") {
                if (micOn) StatusPill("On")
                else Button(onClick = onRequestMic, colors = ButtonDefaults.buttonColors(containerColor = DeepBlue), shape = RoundedCornerShape(12.dp)) {
                    Text("Allow", fontWeight = FontWeight.Bold)
                }
            }
            SheetRow(Icons.Outlined.VpnKey, "4 · AI Brain key (optional)", "Gemini, Groq or OpenRouter. Without a key, local commands still work.") {
                Button(onClick = onOpenBrain, colors = ButtonDefaults.buttonColors(containerColor = DeepBlue), shape = RoundedCornerShape(12.dp)) {
                    Text("Open", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onRequestNotifications()
                        onDone()
                    },
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Skip for now", color = Color.White) }
                Button(
                    onClick = {
                        onRequestNotifications()
                        onDone()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepBlue),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Done", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ResumeRefresh(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
