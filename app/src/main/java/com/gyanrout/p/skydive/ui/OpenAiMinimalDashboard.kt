package com.gyanrout.p.skydive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gyanrout.p.skydive.data.AnimeVoicePreset
import com.gyanrout.p.skydive.data.ApiProviderPreset
import com.gyanrout.p.skydive.data.AutofillProfile
import com.gyanrout.p.skydive.data.PPreferences

@Composable
fun OpenAiMinimalDashboard(
    onSummon: () -> Unit,
    onTestVoice: () -> Unit,
    onRunCommand: (String) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit
) {
    val islandState by PPreferences.islandState.collectAsState()
    val logs by PPreferences.logs.collectAsState()

    var selectedProvider by remember { mutableStateOf(ApiProviderPreset.fromId(PPreferences.providerId)) }
    var apiBaseUrl by remember { mutableStateOf(PPreferences.apiBaseUrl) }
    var modelName by remember { mutableStateOf(PPreferences.modelName) }
    var apiKey by remember { mutableStateOf(PPreferences.apiKey) }
    var selectedVoice by remember { mutableStateOf(AnimeVoicePreset.fromId(PPreferences.voicePresetId)) }
    var command by remember { mutableStateOf("Flashlight on karo") }
    var soundOn by remember { mutableStateOf(PPreferences.soundEnabled) }
    var islandOn by remember { mutableStateOf(PPreferences.originIslandCapsuleEnabled) }

    val initProf = remember { PPreferences.getAutofillProfile() }
    var fullName by remember { mutableStateOf(initProf.fullName) }
    var email by remember { mutableStateOf(initProf.email) }
    var phone by remember { mutableStateOf(initProf.phone) }
    var city by remember { mutableStateOf(initProf.city) }

    val cardShape = RoundedCornerShape(20.dp)
    val surface = Color(0xFF141416)
    val hairline = Color(0x14FFFFFF)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0B))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal OpenAI Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surface)
                .border(1.dp, hairline, cardShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Py — Skydive × OpenDots", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Text("Status: ${islandState.label} • Wake Code: ${PPreferences.wakeCode}", color = Color(0xFFA1A1AA), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSummon,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Summon Py", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(onClick = onTestVoice, modifier = Modifier.weight(1f)) {
                    Text("Test Voice", color = Color.White)
                }
            }
        }

        // Permissions & Origin Island
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surface)
                .border(1.dp, hairline, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Permissions & Origin Island", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenAccessibility, modifier = Modifier.weight(1f)) { Text("Accessibility", fontSize = 12.sp) }
                OutlinedButton(onClick = onOpenOverlay, modifier = Modifier.weight(1f)) { Text("Overlay", fontSize = 12.sp) }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Cute Anime Voice & Chimes", color = Color(0xFFD4D4D8), fontSize = 13.sp)
                Switch(checked = soundOn, onCheckedChange = { soundOn = it; PPreferences.soundEnabled = it })
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Vivo Origin Island Capsule", color = Color(0xFFD4D4D8), fontSize = 13.sp)
                Switch(checked = islandOn, onCheckedChange = { islandOn = it; PPreferences.originIslandCapsuleEnabled = it })
            }
        }

        // Cute Anime Voice Selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surface)
                .border(1.dp, hairline, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Cute Anime Voice Selector", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimeVoicePreset.entries.forEach { preset ->
                    val isSel = selectedVoice == preset
                    Button(
                        onClick = {
                            selectedVoice = preset
                            PPreferences.voicePresetId = preset.id
                            onTestVoice()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSel) Color.White else Color(0xFF1C1C1F),
                            contentColor = if (isSel) Color.Black else Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(preset.displayName, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }

        // Free Multi-Provider API Hub
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surface)
                .border(1.dp, hairline, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Free API Hub (Gemini / OpenRouter / NVIDIA / Groq)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApiProviderPreset.entries.forEach { prov ->
                    val isSel = selectedProvider == prov
                    Button(
                        onClick = {
                            selectedProvider = prov
                            apiBaseUrl = prov.baseUrl
                            modelName = prov.defaultModel
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSel) Color.White else Color(0xFF1C1C1F),
                            contentColor = if (isSel) Color.Black else Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(prov.label.substringBefore(" "), fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            OutlinedTextField(value = apiBaseUrl, onValueChange = { apiBaseUrl = it }, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = modelName, onValueChange = { modelName = it }, label = { Text("Model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(
                onClick = {
                    PPreferences.providerId = selectedProvider.id
                    PPreferences.apiBaseUrl = apiBaseUrl
                    PPreferences.modelName = modelName
                    PPreferences.apiKey = apiKey
                    PPreferences.addLog("API", "Saved ${selectedProvider.label} ($modelName)")
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save API Config", fontWeight = FontWeight.SemiBold) }
        }

        // Quick Jarvis / Multitask Command
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surface)
                .border(1.dp, hairline, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Run Jarvis / Multitask Command", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("Command") }, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onRunCommand(command) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Execute with Skydive Arrow", fontWeight = FontWeight.SemiBold) }
        }

        // Autofill Profile
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surface)
                .border(1.dp, hairline, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Smart Form Autofill Profile", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / State") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(
                onClick = { PPreferences.saveAutofillProfile(AutofillProfile(fullName, email, phone, city)) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save Profile", fontWeight = FontWeight.SemiBold) }
        }

        // Live Command Console (Pro Preview Code & Action Trace inside Settings)
        val clipboardManager = LocalClipboardManager.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color(0xFF090B10))
                .border(1.dp, Color(0xFF272E3F), cardShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Live Command Console",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        "Real-time step & code execution trace",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val dump = logs.joinToString("\n") { "[${it.timestamp}] [${it.stage}] ${it.message}" }
                            clipboardManager.setText(AnnotatedString(dump))
                        }
                    ) { Text("Copy", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { PPreferences.clearLogs() }
                    ) { Text("Clear", fontSize = 11.sp) }
                }
            }

            if (logs.isEmpty()) {
                Text(
                    text = "[00:00:00] [PY] Waiting for command... Run any voice or text command to inspect live execution.",
                    color = Color(0xFF94A3B8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            } else {
                logs.take(40).forEach { entry ->
                    val tagColor = when (entry.stage.uppercase()) {
                        "HARDWARE", "VOICE" -> Color(0xFFFF5CA8)
                        "CHAIN", "SESSION", "STEP" -> Color(0xFFA855F7)
                        "ERROR" -> Color(0xFFF87171)
                        "DONE" -> Color(0xFF4ADE80)
                        else -> Color(0xFF60A5FA)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.timestamp,
                            color = Color(0xFF64748B),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp
                        )
                        Text(
                            text = "[${entry.stage}]",
                            color = tagColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                        Text(
                            text = entry.message,
                            color = Color(0xFFE2E8F0),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
        }
    }
}
