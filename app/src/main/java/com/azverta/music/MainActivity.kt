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
import androidx.compose.material3.Slider
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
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
import java.util.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import android.content.ComponentName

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
    var player by remember { mutableStateOf<MediaController?>(null) }
    var controllerFuture by remember { mutableStateOf<ListenableFuture<MediaController>?>(null) }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, AzvertaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { player = future.get() }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            MediaController.releaseFuture(future)
            player = null
        }
    }
    val tracks = remember { mutableStateListOf<Track>() }
    var currentIndex by remember { mutableStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf("Главная") }
    var liked by remember { mutableStateOf(false) }
    var showPlayerScreen by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(Player.REPEAT_MODE_OFF) }
    val importedSongs = remember { mutableStateListOf<ImportedSong>() }
    var importMessage by remember { mutableStateOf("Поддерживаются CSV, M3U и TXT-плейлисты") }

    LaunchedEffect(player) {
        while (true) {
            player?.let { controller ->
                positionMs = controller.currentPosition.coerceAtLeast(0L)
                durationMs = controller.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                currentIndex = controller.currentMediaItemIndex
            }
            delay(300)
        }
    }
    BackHandler(showPlayerScreen) { showPlayerScreen = false }

    DisposableEffect(player) {
        val activePlayer = player
        if (activePlayer != null) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    currentIndex = activePlayer.currentMediaItemIndex
                }
            }
            activePlayer.addListener(listener)
            onDispose { activePlayer.removeListener(listener) }
        } else {
            onDispose { }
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
            player?.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) })
            player?.prepare()
        } else if (tracks.isNotEmpty()) {
            player?.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) })
            player?.prepare()
        }
    }


    val playlistImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val result = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Не удалось прочитать файл")
            }
            result.onSuccess { content ->
                val parsed = parsePlaylist(content, uri.lastPathSegment.orEmpty())
                importedSongs.clear()
                importedSongs.addAll(parsed)
                importMessage = if (parsed.isEmpty()) {
                    "Не нашли треки. Проверь CSV/M3U/TXT или экспорт плейлиста."
                } else {
                    "Импортировано ${parsed.size} позиций. Теперь можно сопоставить их с аудиофайлами."
                }
            }.onFailure {
                importMessage = "Ошибка чтения файла: ${it.localizedMessage ?: "неизвестная ошибка"}"
            }
        }
    }

    val activePlayer = player
    if (activePlayer == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Night),
            contentAlignment = Alignment.Center
        ) {
            Text("Подключаем музыкальный движок Azverta…", color = Violet)
        }
        return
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

                    if (importedSongs.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("ИМПОРТИРОВАННЫЙ ПЛЕЙЛИСТ", color = Violet, fontSize = 10.sp, letterSpacing = 1.5.sp)
                            Text("${importedSongs.size} композиций", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            importedSongs.take(4).forEach { song ->
                                Text(
                                    "♫  ${song.title}" + if (song.artist.isNotBlank()) " — ${song.artist}" else "",
                                    color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (importedSongs.size > 4) Text("И ещё ${importedSongs.size - 4}…", color = Muted, fontSize = 11.sp)
                            Text("Это список-заготовка: для воспроизведения нужны совпавшие треки из файлов или легального каталога.", color = Muted, fontSize = 10.sp)
                        }
                    }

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

                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { playlistImporter.launch(arrayOf("text/*", "application/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF35304D)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("⇧  Импортировать плейлист", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Text(importMessage, color = Muted, fontSize = 11.sp)
                        Text("Spotify • YouTube Music • Apple Music • Deezer • Яндекс Музыка", color = Violet, fontSize = 10.sp)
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
                                    activePlayer.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, index, 0L)
                                    activePlayer.prepare()
                                    activePlayer.play()
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    if (currentIndex in tracks.indices) {
                        MiniPlayer(
                            title = tracks[currentIndex].title,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onExpand = { showPlayerScreen = true },
                            isPlaying = isPlaying,
                            onPlayPause = {
                                if (activePlayer.isPlaying) activePlayer.pause()
                                else {
                                    if (activePlayer.playbackState == Player.STATE_IDLE) activePlayer.prepare()
                                    activePlayer.play()
                                }
                            },
                            onPrevious = { if (activePlayer.hasPreviousMediaItem()) activePlayer.seekToPreviousMediaItem() },
                            onNext = { if (activePlayer.hasNextMediaItem()) activePlayer.seekToNextMediaItem() },
                            shuffleEnabled = shuffleEnabled,
                            onShuffle = {
                                shuffleEnabled = !shuffleEnabled
                                activePlayer.shuffleModeEnabled = shuffleEnabled
                            },
                            repeatMode = repeatMode,
                            onRepeat = {
                                repeatMode = when (repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                                activePlayer.repeatMode = repeatMode
                            }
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
                if (showPlayerScreen && currentIndex in tracks.indices) {
                    FullPlayerScreen(
                        title = tracks[currentIndex].title,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        liked = liked,
                        onLike = { liked = !liked },
                        onClose = { showPlayerScreen = false },
                        onPlayPause = { if (activePlayer.isPlaying) activePlayer.pause() else activePlayer.play() },
                        onPrevious = { if (activePlayer.hasPreviousMediaItem()) activePlayer.seekToPreviousMediaItem() },
                        onNext = { if (activePlayer.hasNextMediaItem()) activePlayer.seekToNextMediaItem() },
                        onSeek = { activePlayer.seekTo(it) }
                    )
                }
            }
        }
    }
}

private data class Track(val title: String, val uri: Uri)

private data class ImportedSong(val title: String, val artist: String = "")

private fun parsePlaylist(raw: String, fileName: String): List<ImportedSong> {
    val text = raw.removePrefix("\uFEFF").trim()
    if (text.isBlank()) return emptyList()
    val lowerName = fileName.lowercase(Locale.ROOT)
    val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lowerName.endsWith(".m3u") || lines.any { it.startsWith("#EXTINF", true) }) {
        val result = mutableListOf<ImportedSong>()
        var pendingTitle: String? = null
        lines.forEach { line ->
            if (line.startsWith("#EXTINF", true)) {
                pendingTitle = line.substringAfter(",", "").trim().takeIf { it.isNotBlank() }
            } else if (!line.startsWith("#")) {
                val label = pendingTitle ?: line.substringAfterLast('/').substringAfterLast('\\')
                val parts = label.split(" - ", limit = 2)
                result += if (parts.size == 2) ImportedSong(parts[1].trim(), parts[0].trim()) else ImportedSong(label)
                pendingTitle = null
            }
        }
        return result.distinctBy { (it.title + it.artist).lowercase(Locale.ROOT) }
    }
    if (lowerName.endsWith(".csv") || lines.first().contains(",")) {
        val rows = lines.map { parseCsvRow(it) }
        if (rows.isEmpty()) return emptyList()
        val headers = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        val titleIndex = headers.indexOfFirst { it in listOf("track name", "title", "name", "song", "track", "название", "трек") }
        val artistIndex = headers.indexOfFirst { it in listOf("artist name(s)", "artist", "artists", "artist name", "исполнитель", "исполнители") }
        val start = if (titleIndex >= 0) 1 else 0
        val ti = if (titleIndex >= 0) titleIndex else 0
        return rows.drop(start).mapNotNull { row ->
            val title = row.getOrNull(ti)?.trim().orEmpty()
            if (title.isBlank()) null else ImportedSong(
                title,
                if (artistIndex >= 0) row.getOrNull(artistIndex)?.trim().orEmpty() else row.getOrNull(1)?.trim().orEmpty()
            )
        }.distinctBy { (it.title + it.artist).lowercase(Locale.ROOT) }
    }
    return lines.filterNot { it.startsWith("#") }.map { line ->
        val parts = line.split(" - ", limit = 2)
        if (parts.size == 2) ImportedSong(parts[1].trim(), parts[0].trim()) else ImportedSong(line)
    }.distinctBy { (it.title + it.artist).lowercase(Locale.ROOT) }
}

private fun parseCsvRow(line: String): List<String> {
    val values = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        when {
            ch == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> { cell.append('"'); i++ }
            ch == '"' -> quoted = !quoted
            ch == ',' && !quoted -> { values += cell.toString(); cell.clear() }
            else -> cell.append(ch)
        }
        i++
    }
    values += cell.toString()
    return values
}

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
    positionMs: Long,
    durationMs: Long,
    onExpand: () -> Unit,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    shuffleEnabled: Boolean,
    onShuffle: () -> Unit,
    repeatMode: Int,
    onRepeat: () -> Unit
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
        Text(title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).clickable(onClick = onExpand))
        Text("«", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable(onClick = onPrevious).padding(5.dp))
        Text(
            if (isPlaying) "Ⅱ" else "▶",
            color = Color.White,
            fontSize = 19.sp,
            modifier = Modifier.clickable(onClick = onPlayPause).padding(7.dp)
        )
        Text("»", color = Violet, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onNext).padding(5.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (shuffleEnabled) "🔀" else "⇄",
                color = if (shuffleEnabled) Violet else Muted,
                fontSize = 15.sp,
                modifier = Modifier.clickable(onClick = onShuffle).padding(horizontal = 4.dp)
            )
            Text(
                when (repeatMode) {
                    Player.REPEAT_MODE_ALL -> "ALL"
                    Player.REPEAT_MODE_ONE -> "1"
                    else -> "OFF"
                },
                color = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Violet,
                fontSize = 8.sp,
                modifier = Modifier.clickable(onClick = onRepeat)
            )
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
            .background(Color(0xEE252238))
            .padding(start = 13.dp, end = 13.dp, bottom = 10.dp)
    ) {
        Slider(
            value = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs).toFloat() else 0f,
            onValueChange = { },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(positionMs), color = Muted, fontSize = 9.sp)
            Text(formatTime(durationMs), color = Muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun FullPlayerScreen(
    title: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    liked: Boolean,
    onLike: () -> Unit,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit
) {
    var sliderPosition by remember(positionMs) { mutableStateOf(positionMs.toFloat()) }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF30234F), Night, Color(0xFF080910))))
            .padding(horizontal = 26.dp, vertical = 22.dp)
    ) {
        Column(Modifier.fillMaxSize().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("⌄", color = Color.White, fontSize = 32.sp, modifier = Modifier.clickable(onClick = onClose))
                Spacer(Modifier.weight(1f))
                Text("NOW PLAYING", color = Violet, fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                Text("AZVERTA", color = Muted, fontSize = 10.sp)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(270.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF6D55A9), Color(0xFF252139), Color(0xFF090A10))))
                    .border(1.dp, Color(0x557F68C8), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.fillMaxSize(0.88f).border(1.dp, Color(0x33FFFFFF), CircleShape).padding(18.dp).border(1.dp, Color(0x33FFFFFF), CircleShape), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(86.dp).clip(CircleShape).background(Color(0xFFB6A1FF)), contentAlignment = Alignment.Center) {
                        Text("A", color = Night, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Локальная медиатека • Azverta", color = Muted, fontSize = 12.sp)
                }
                Text(if (liked) "♥" else "♡", color = if (liked) Violet else Muted, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onLike).padding(8.dp))
            }
            Spacer(Modifier.height(20.dp))
            Slider(
                value = if (durationMs > 0L) sliderPosition.coerceIn(0f, durationMs.toFloat()) else 0f,
                onValueChange = { sliderPosition = it },
                onValueChangeFinished = { onSeek(sliderPosition.toLong()) },
                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                enabled = durationMs > 0L
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(positionMs), color = Muted, fontSize = 11.sp)
                Text(formatTime(durationMs), color = Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Text("⇄", color = Muted, fontSize = 25.sp)
                Text("|◀", color = Color.White, fontSize = 27.sp, modifier = Modifier.clickable(onClick = onPrevious).padding(8.dp))
                Box(Modifier.size(76.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Violet, Color(0xFF6446B5)))), contentAlignment = Alignment.Center) {
                    Text(if (isPlaying) "Ⅱ" else "▶", color = Color.White, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onPlayPause))
                }
                Text("▶|", color = Color.White, fontSize = 27.sp, modifier = Modifier.clickable(onClick = onNext).padding(8.dp))
                Text("♡", color = Muted, fontSize = 25.sp)
            }
            Spacer(Modifier.height(34.dp))
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    if (milliseconds <= 0L) return "0:00"
    val totalSeconds = milliseconds / 1000
    return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
