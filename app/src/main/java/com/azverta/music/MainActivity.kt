package com.azverta.music

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

private val Night = Color(0xFF080910)
private val Panel = Color(0xFF171827)
private val Violet = Color(0xFF9B7BFF)
private val Muted = Color(0xFF9B9BAD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AzvertaApp() }
    }
}

@Composable
private fun AzvertaApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val tracks = remember { mutableStateListOf<Track>() }
    var currentIndex by remember { mutableStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf("Главная") }
    var liked by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = player.currentMediaItemIndex
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringAfterLast(':')
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.ifBlank { "Без названия" }
                ?: "Без названия"
            if (tracks.none { it.uri == uri }) tracks.add(Track(name, uri))
        }
        if (currentIndex == -1 && tracks.isNotEmpty()) {
            currentIndex = 0
            player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) })
            player.prepare()
        } else if (tracks.isNotEmpty()) {
            player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) })
            player.prepare()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            background = Night,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Night) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF211A3D), Night, Color(0xFF090A12))
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp)
                ) {
                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "AZVERTA",
                                color = Color.White,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 3.sp
                            )
                            Text(
                                "YOUR SOUND. YOUR SPACE.",
                                color = Violet,
                                fontSize = 9.sp,
                                letterSpacing = 2.4.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0x332D244B))
                                .border(1.dp, Color(0x557F68C8), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("A", color = Violet, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        }
                    }

                    Spacer(Modifier.height(34.dp))
                    Text("Твоя музыка", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                    Text("Включай настроение.", color = Muted, fontSize = 14.sp)

                    Spacer(Modifier.height(24.dp))
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ТВОЯ МЕДИАТЕКА", color = Violet, fontSize = 10.sp, letterSpacing = 2.sp)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    if (tracks.isEmpty()) "Музыка ждёт тебя"
                                    else "${tracks.size} трек(ов) добавлено",
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text("Добавь аудиофайлы с устройства", color = Muted, fontSize = 12.sp)
                            }
                            Text("♫", color = Violet, fontSize = 42.sp)
                        }
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { picker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Violet),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("+  Добавить музыку", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Недавно добавлено", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("ВСЕГО ${tracks.size}", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.height(12.dp))

                    if (tracks.isEmpty()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("♫", color = Violet, fontSize = 30.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("Здесь появятся твои треки", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Нажми «Добавить музыку», чтобы начать.", color = Muted, fontSize = 12.sp)
                        }
                    } else {
                        tracks.take(5).forEachIndexed { index, track ->
                            TrackRow(
                                track = track,
                                selected = index == currentIndex,
                                onClick = {
                                    currentIndex = index
                                    player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, index, 0L)
                                    player.prepare()
                                    player.play()
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    if (currentIndex in tracks.indices) {
                        MiniPlayer(
                            title = tracks[currentIndex].title,
                            isPlaying = isPlaying,
                            onPlayPause = {
                                if (player.isPlaying) player.pause()
                                else {
                                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                                    player.play()
                                }
                            },
                            onNext = { if (player.hasNextMediaItem()) player.seekToNextMediaItem() }
                        )
                        Spacer(Modifier.height(12.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xDD171827))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(22.dp))
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("⌂" to "Главная", "⌕" to "Поиск", "♫" to "Медиатека").forEach { (icon, label) ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { activeTab = label }
                                    .padding(horizontal = 17.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(icon, color = if (activeTab == label) Violet else Muted, fontSize = 20.sp)
                                Text(label, color = if (activeTab == label) Color.White else Muted, fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private data class Track(val title: String, val uri: Uri)

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xCC29253F), Color(0xCC171827))
                )
            )
            .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(26.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun TrackRow(track: Track, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(if (selected) Color(0x442D2450) else Color(0x66171927))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF29233D)),
            contentAlignment = Alignment.Center
        ) {
            Text("♫", color = Violet, fontSize = 22.sp)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            track.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(if (selected) "♫" else "···", color = Violet, fontSize = 19.sp)
    }
}

@Composable
private fun MiniPlayer(
    title: String,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xEE252238))
            .border(1.dp, Color(0x447F68C8), RoundedCornerShape(20.dp))
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .scale(if (isPlaying) pulse else 1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF393052)),
            contentAlignment = Alignment.Center
        ) {
            Text("♫", color = Violet, fontSize = 22.sp)
        }
        Spacer(Modifier.width(11.dp))
        Text(title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(
            if (isPlaying) "Ⅱ" else "▶",
            color = Color.White,
            fontSize = 19.sp,
            modifier = Modifier.clickable(onClick = onPlayPause).padding(8.dp)
        )
        Text("»", color = Violet, fontSize = 23.sp, modifier = Modifier.clickable(onClick = onNext).padding(6.dp))
    }
}
