
package com.atlas.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

import com.atlas.assistant.ai.FirebaseGeminiProvider
import com.atlas.assistant.data.AtlasDatabase
import com.atlas.assistant.data.ChatMessageEntity

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

import kotlinx.coroutines.launch

private val Bg = Color(0xFF050B14)
private val Panel = Color(0xFF0B1726)
private val Cyan = Color(0xFF38D9FF)
private val Muted = Color(0xFF8AA6B8)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.DEBUG) {
            FirebaseAppCheck.getInstance()
                .installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
        }

        setContent {
            AtlasApp()
        }
    }
}

@Composable
fun AtlasApp() {

    var input by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(false) }

    var voiceStatus by remember {
        mutableStateOf("Suara belum diaktifkan")
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val database = remember {
        AtlasDatabase.getDatabase(context)
    }

    val dao = remember {
        database.chatMessageDao()
    }

    val messages by dao.getAllMessages()
        .collectAsState(initial = emptyList())

    val sessionStartTime = remember {
        System.currentTimeMillis()
    }

    val visibleMessages = messages.filter {
        it.timestamp >= sessionStartTime
    }

    val aiProvider = remember {
        FirebaseGeminiProvider()
    }

    val latestMessages by rememberUpdatedState(messages)
    val latestLoading by rememberUpdatedState(isLoading)

    val voiceCoreReference = remember {
        mutableStateOf<AtlasVoiceCore?>(null)
    }

    val voiceCore = remember(context) {

        AtlasVoiceCore(
            context = context,

            onCommand = { command ->

                if (!latestLoading) {

                    scope.launch {

                        isLoading = true

                        try {

                            val history = latestMessages

                            dao.insertMessage(
                                ChatMessageEntity(
                                    message = command,
                                    fromUser = true
                                )
                            )

                            val answer = aiProvider.generateReply(
                                message = command,
                                history = history
                            )

                            dao.insertMessage(
                                ChatMessageEntity(
                                    message = answer,
                                    fromUser = false
                                )
                            )

                            voiceCoreReference.value?.speakReply(answer)

                        } catch (e: Exception) {

                            val errorMessage =
                                "Maaf, Tuan. Berlaku ralat: ${
                                    e.localizedMessage
                                        ?: "Sambungan gagal"
                                }"

                            dao.insertMessage(
                                ChatMessageEntity(
                                    message = errorMessage,
                                    fromUser = false
                                )
                            )

                            voiceCoreReference.value?.speakReply(
                                errorMessage
                            )

                        } finally {
                            isLoading = false
                        }
                    }
                }
            },

            onStatus = { status ->
                voiceStatus = status
            }
        )
    }

    voiceCoreReference.value = voiceCore

    // Kebenaran mikrofon

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                voiceEnabled = true
                voiceCore.start()
            } else {
                voiceEnabled = false
                voiceStatus = "Kebenaran mikrofon ditolak"
            }
        }

    // Kawalan pengaktifan suara

    fun enableVoice() {

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            voiceEnabled = true
            voiceCore.start()
        } else {
            permissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    fun disableVoice() {
        voiceEnabled = false
        voiceCore.stop()
    }

    // Lepaskan sumber apabila skrin ditutup

    DisposableEffect(voiceCore) {

        onDispose {
            voiceCore.release()
            voiceCoreReference.value = null
        }
    }

    // Pengaktifan pertama

    LaunchedEffect(Unit) {
        enableVoice()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg,
            surface = Panel,
            primary = Cyan,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A1C2D), Bg)
                    )
                )
                .padding(18.dp)
        ) {

            // HEADER

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        "A.T.L.A.S.",
                        color = Cyan,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "AUTONOMOUS ASSISTANT • CORE 1.0",
                        color = Muted,
                        fontSize = 10.sp
                    )
                }

                Surface(
                    color = Color(0xFF103344),
                    shape = RoundedCornerShape(20.dp)
                ) {

                    Text(
                        if (isLoading) "● THINKING"
                        else "● CORE ONLINE",
                        color = Cyan,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 7.dp
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // STATUS DAN KAWALAN SUARA

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    "VOICE: $voiceStatus",
                    color = Cyan,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = {
                        if (voiceEnabled) {
                            disableVoice()
                        } else {
                            enableVoice()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (voiceEnabled)
                            Color(0xFF8B3030)
                        else
                            Color(0xFF087FA0)
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 12.dp,
                        vertical = 7.dp
                    )
                ) {

                    Text(
                        if (voiceEnabled) "MATIKAN"
                        else "HIDUPKAN",
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ATLAS AVATAR

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                contentAlignment = Alignment.Center
            ) {

                Box(
                    modifier = Modifier
                        .size(156.dp)
                        .border(
                            1.dp,
                            Cyan.copy(alpha = 0.65f),
                            CircleShape
                        )
                        .padding(12.dp)
                        .border(
                            1.dp,
                            Cyan.copy(alpha = 0.35f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0xFF1C9FC5),
                                        Color(0xFF10283E),
                                        Bg
                                    )
                                ),
                                CircleShape
                            )
                            .border(1.dp, Cyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {

                        Image(
                            painter = painterResource(
                                id = R.drawable.atlas_logo
                            ),
                            contentDescription = "ATLAS Avatar",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Text(
                    "A T L A S / READY",
                    color = Muted,
                    fontSize = 9.sp,
                    modifier = Modifier.align(
                        Alignment.BottomCenter
                    )
                )
            }

            Text(
                "CONVERSATION",
                color = Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            // RUANG PERBUALAN

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        Panel.copy(alpha = 0.85f),
                        RoundedCornerShape(16.dp)
                    )
                    .border(
                        1.dp,
                        Cyan.copy(alpha = 0.16f),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                item {

                    if (visibleMessages.isEmpty()) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 8.dp,
                                    vertical = 30.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                "Salam, Tuan.",
                                color = Cyan,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(10.dp))

                            Text(
                                "Saya A.T.L.A.S.",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Spacer(Modifier.height(6.dp))

                            Text(
                                "Autonomous Technology, Learning & Assistance System.",
                                color = Muted,
                                fontSize = 11.sp
                            )

                            Spacer(Modifier.height(12.dp))

                            Text(
                                "Sistem sedia beroperasi. Apakah yang boleh saya bantu hari ini, Tuan?",
                                color = Muted,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                items(
                    items = visibleMessages,
                    key = { it.id }
                ) { message ->

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (message.fromUser)
                            Alignment.End
                        else
                            Alignment.Start
                    ) {

                        Text(
                            if (message.fromUser) "YOU" else "ATLAS",
                            color = if (message.fromUser)
                                Color(0xFFB9C8D2)
                            else Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Surface(
                            color = if (message.fromUser)
                                Color(0xFF12364A)
                            else Color(0xFF102132),
                            shape = RoundedCornerShape(12.dp)
                        ) {

                            Text(
                                message.message,
                                color = Color.White,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(11.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // INPUT TEKS

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            "Tulis arahan...",
                            color = Muted
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Cyan,
                        unfocusedBorderColor = Cyan.copy(alpha = 0.3f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Cyan
                    )
                )

                Spacer(Modifier.width(8.dp))

                Button(
                    enabled = !isLoading,
                    onClick = {

                        val text = input.trim()

                        if (text.isNotEmpty()) {

                            val history = messages

                            input = ""
                            isLoading = true

                            voiceCore.setProcessing(true)

                            scope.launch {

                                try {

                                    dao.insertMessage(
                                        ChatMessageEntity(
                                            message = text,
                                            fromUser = true
                                        )
                                    )

                                    val answer =
                                        aiProvider.generateReply(
                                            message = text,
                                            history = history
                                        )

                                    dao.insertMessage(
                                        ChatMessageEntity(
                                            message = answer,
                                            fromUser = false
                                        )
                                    )

                                    voiceCore.speakReply(answer)

                                } catch (e: Exception) {

                                    val errorMessage =
                                        "Ralat: ${
                                            e.localizedMessage
                                                ?: "Sambungan gagal"
                                        }"

                                    dao.insertMessage(
                                        ChatMessageEntity(
                                            message = errorMessage,
                                            fromUser = false
                                        )
                                    )

                                    voiceCore.speakReply(errorMessage)

                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF087FA0)
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 16.dp,
                        vertical = 17.dp
                    )
                ) {

                    Text(
                        if (isLoading) "..." else "SEND",
                        color = Color.White,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "FASA 01 • AI ARCHITECTURE",
                color = Muted,
                fontSize = 9.sp,
                modifier = Modifier.align(
                    Alignment.CenterHorizontally
                )
            )
        }
    }
}
