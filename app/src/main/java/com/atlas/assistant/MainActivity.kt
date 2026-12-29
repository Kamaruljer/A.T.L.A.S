
package com.atlas.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

import kotlinx.coroutines.launch

private val Bg = Color(0xFF050B14)
private val Panel = Color(0xFF0B1726)
private val Cyan = Color(0xFF38D9FF)
private val Muted = Color(0xFF8AA6B8)

data class ChatMessage(
    val text: String,
    val fromUser: Boolean
)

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

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                "Sistem ATLAS Core dimulakan. Saya sedia menerima arahan.",
                false
            )
        )
    }

    val scope = rememberCoroutineScope()

    val model = remember {
        Firebase.ai(
            backend = GenerativeBackend.googleAI()
        ).generativeModel("gemini-3.5-flash-lite")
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

            Row(verticalAlignment = Alignment.CenterVertically) {

                Column(modifier = Modifier.weight(1f)) {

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
                        if (isLoading) "● THINKING" else "● CORE ONLINE",
                        color = Cyan,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 7.dp
                        )
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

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
                    "A T L A S   /   READY",
                    color = Muted,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            Text(
                "CONVERSATION",
                color = Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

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

                items(messages) { message ->

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (message.fromUser)
                            Alignment.End else Alignment.Start
                    ) {

                        Text(
                            if (message.fromUser) "YOU" else "ATLAS",
                            color = if (message.fromUser)
                                Color(0xFFB9C8D2) else Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Surface(
                            color = if (message.fromUser)
                                Color(0xFF12364A) else Color(0xFF102132),
                            shape = RoundedCornerShape(12.dp)
                        ) {

                            Text(
                                message.text,
                                color = Color.White,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(11.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text("Tulis arahan...", color = Muted)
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

                            messages.add(ChatMessage(text, true))
                            input = ""
                            isLoading = true

                            scope.launch {

                                try {

                                    val response =
                                        model.generateContent(text)

                                    val answer = response.text
                                        ?: "Tiada jawapan diterima."

                                    messages.add(
                                        ChatMessage(answer, false)
                                    )

                                } catch (e: Exception) {

                                    messages.add(
                                        ChatMessage(
                                            "Ralat Gemini: ${
                                                e.localizedMessage
                                                    ?: "Sambungan gagal"
                                            }",
                                            false
                                        )
                                    )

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
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
