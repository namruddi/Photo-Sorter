package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.ui.theme.MyApplicationTheme

// Premium Theme Colors
val ThemeBackground = Color(0xFF0F1013)
val ThemeCard = Color(0xFF161922)
val AccentGreen = Color(0xFF0ECA80)
val AccentRed = Color(0xFFFF4B60)
val AccentBlue = Color(0xFF00ADB5)
val StarGold = Color(0xFFFFC107)
val MutedSlate = Color(0xFF6E788B)
val LightGlass = Color(0x9E161922)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ThemeBackground
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        SorterScreen(viewModel = viewModel, onCloseApp = { finish() })
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                    viewModel.markDelete()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                    viewModel.markKeep()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> {
                    viewModel.goBack()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> {
                    finish()
                    return true
                }
                KeyEvent.KEYCODE_ESCAPE -> {
                    finish()
                    return true
                }
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    viewModel.applyChanges(this)
                    return true
                }
                KeyEvent.KEYCODE_1 -> {
                    viewModel.markKeepWithStars(1)
                    return true
                }
                KeyEvent.KEYCODE_2 -> {
                    viewModel.markKeepWithStars(2)
                    return true
                }
                KeyEvent.KEYCODE_3 -> {
                    viewModel.markKeepWithStars(3)
                    return true
                }
                KeyEvent.KEYCODE_4 -> {
                    viewModel.markKeepWithStars(4)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun SorterScreen(
    viewModel: MainViewModel,
    onCloseApp: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val openDirectoryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            viewModel.loadDirectory(context, it)
        }
    }

    when (val state = uiState) {
        is SorterUiState.Idle -> {
            IdleContent(
                onSelectFolder = { openDirectoryLauncher.launch(null) },
                onCloseApp = onCloseApp
            )
        }
        is SorterUiState.Organizing -> {
            LoadingContent(message = state.message)
        }
        is SorterUiState.Active -> {
            if (state.items.isEmpty()) {
                EmptyFolderContent(
                    folderName = state.folderName,
                    onSelectAnother = { viewModel.loadAnother() },
                    onCloseApp = onCloseApp
                )
            } else {
                ActiveSorterContent(
                    state = state,
                    viewModel = viewModel,
                    onCloseApp = onCloseApp
                )
            }
        }
        is SorterUiState.Processing -> {
            LoadingContent(message = state.progressMessage)
        }
        is SorterUiState.Finished -> {
            FinishedContent(
                deletedCount = state.deletedCount,
                renamedCount = state.renamedCount,
                onSelectAnother = { viewModel.loadAnother() },
                onCloseApp = onCloseApp
            )
        }
        is SorterUiState.Error -> {
            ErrorContent(
                message = state.message,
                onBack = { viewModel.loadAnother() }
            )
        }
    }
}

@Composable
fun IdleContent(
    onSelectFolder: () -> Unit,
    onCloseApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // App Header Brand
        Icon(
            imageVector = Icons.Default.FilterBAndW,
            contentDescription = "Logo",
            tint = AccentBlue,
            modifier = Modifier.size(72.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Photo Sorter",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        
        Text(
            text = "Умный и быстрый сортировщик фотографий",
            fontSize = 15.sp,
            color = MutedSlate,
            modifier = Modifier.padding(top = 4.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(36.dp))

        // Main CTA Area
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            colors = CardDefaults.cardColors(containerColor = ThemeCard),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Выберите целевую папку",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                
                Text(
                    text = "Приложение упорядочит файлы и запустит удобный интерфейс сравнения",
                    fontSize = 13.sp,
                    color = MutedSlate,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
                )

                Button(
                    onClick = onSelectFolder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Folder Icon",
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Выбрать папку",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Information Features Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF13151A)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Как работает автоматизация:",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MoveToInbox,
                        contentDescription = "Feature 1",
                        tint = AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Все GIF и видео автоматически перемещаются в папки \"Gif\" и \"Video\".",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = "Feature 2",
                        tint = AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Фотографии сортируются по типу: сначала форматы JPG, JPEG, PNG.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Feature 3",
                        tint = StarGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Рейтинг кнопками 1 - 4 сохраняет фото и добавляет ★ к названию.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = "Feature 4",
                        tint = AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Горячие клавиши: A / Лево -> Удалить, D / Право -> Сохранить, S / Вниз -> Назад.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        OutlinedButton(
            onClick = onCloseApp,
            modifier = Modifier.width(180.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MutedSlate),
            border = BorderStroke(1.dp, MutedSlate)
        ) {
            Text(text = "Закрыть", fontSize = 14.sp)
        }
    }
}

@Composable
fun LoadingContent(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = AccentBlue,
                modifier = Modifier.size(56.dp),
                strokeWidth = 4.dp
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = message,
                color = Color.White,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
fun EmptyFolderContent(
    folderName: String,
    onSelectAnother: () -> Unit,
    onCloseApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.FolderZip,
            contentDescription = "Empty",
            tint = MutedSlate,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Папка \"$folderName\" пуста",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "В ней не найдены совместимые фотографии (JPG, JPEG, PNG, WEBP, BMP).",
            fontSize = 14.sp,
            color = MutedSlate,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = onSelectAnother,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
            ) {
                Text("Выбрать другую")
            }
            OutlinedButton(
                onClick = onCloseApp,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray)
            ) {
                Text("Закрыть")
            }
        }
    }
}

@Composable
fun ActiveSorterContent(
    state: SorterUiState.Active,
    viewModel: MainViewModel,
    onCloseApp: () -> Unit
) {
    val context = LocalContext.current
    val total = state.totalCount
    val isBypassedOrEnded = state.currentIndex >= total
    
    // Zoom State
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    // When the index changes, instantly reset zoom to exactly 100%
    LaunchedEffect(state.currentIndex) {
        scale = 1f
        offset = Offset.Zero
    }

    // Keep statistics
    val deletedCount = state.decisions.values.count { it is Decision.Delete }
    val keptCount = state.decisions.values.count { it is Decision.Keep }
    val decisionProgress = state.decisions.size.toFloat() / total.toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        
        // 1. Full-bleed background Preview with interactive zoom and pan
        if (!isBypassedOrEnded) {
            val currentItem = state.items[state.currentIndex]
            val transformableState = rememberTransformableState { zoomChange, offsetChange, _ ->
                scale = (scale * zoomChange).coerceIn(1f, 5f)
                if (scale > 1f) {
                    offset += offsetChange * scale
                } else {
                    offset = Offset.Zero
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { containerSize = it },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = rememberAsyncImagePainter(model = currentItem.uri),
                    contentDescription = currentItem.displayName,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                        .transformable(state = transformableState),
                    contentScale = ContentScale.Fit
                )
            }
        } else {
            // End of photos list view
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success Icon",
                        tint = AccentGreen,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Все фотографии просмотрены!",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Вы отметили к удалению: $deletedCount, к сохранению: $keptCount.",
                        fontSize = 14.sp,
                        color = MutedSlate,
                        modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
                    )
                    
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(
                            onClick = { viewModel.applyChanges(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Применить изменения (Enter)", fontWeight = FontWeight.Bold)
                        }
                        
                        OutlinedButton(
                            onClick = { viewModel.goBack() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Вернуться назад")
                        }
                    }
                }
            }
        }

        // 2. HUD Overlay Frame
        // Top Bar Information
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = state.folderName,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isBypassedOrEnded) {
                    val currentItem = state.items[state.currentIndex]
                    Text(
                        text = "${state.currentIndex + 1} из $total • ${currentItem.displayName} (${currentItem.extension.uppercase()})",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "$total из $total фотографии",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                }
            }

            // Quick Actions Close App
            IconButton(
                onClick = onCloseApp,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Instant Exit",
                    tint = Color.White
                )
            }
        }

        // Left Floating Info Bar (Semi-transparent dark canvas)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .width(180.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LightGlass)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ИНСТРУКЦИЯ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = AccentBlue,
                    letterSpacing = 1.sp
                )
                
                Divider(color = Color.White.copy(alpha = 0.15f))

                ControlKeyRow(keyText = "A / ◄", actionText = "Удалить")
                ControlKeyRow(keyText = "D / ►", actionText = "Сохранить")
                ControlKeyRow(keyText = "S / ▼", actionText = "Назад (Undo)")
                ControlKeyRow(keyText = "W / ▲", actionText = "Выйти")
                ControlKeyRow(keyText = "1 - 4", actionText = "Рейтинг ★")
                ControlKeyRow(keyText = "Enter", actionText = "Применить")
                ControlKeyRow(keyText = "Esc", actionText = "Отмена")

                Spacer(modifier = Modifier.height(4.dp))
                
                // Indicators inside panel
                Text(
                    text = "СТАТИСТИКА",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = AccentBlue,
                    letterSpacing = 1.sp
                )
                Divider(color = Color.White.copy(alpha = 0.15f))
                
                StatItem(label = "Удалено:", value = "$deletedCount", color = AccentRed)
                StatItem(label = "Сохранено:", value = "$keptCount", color = AccentGreen)
                StatItem(label = "Не решено:", value = "${total - state.decisions.size}", color = Color.White)
            }
        }

        // Right Floating Zoom and Rating Controls (Semi-transparent dark canvas)
        if (!isBypassedOrEnded) {
            val currentItem = state.items[state.currentIndex]
            val activeDecision = state.decisions[currentItem.documentId]

            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .width(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(LightGlass)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Zoom Label
                Text(
                    text = "МАСШТАБ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = AccentBlue,
                    letterSpacing = 1.sp
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { scale = (scale + 0.25f).coerceIn(1f, 5f) },
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    
                    IconButton(
                        onClick = { 
                            scale = (scale - 0.25f).coerceIn(1f, 5f)
                            if (scale <= 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }

                Text(
                    text = "${(scale * 100).toInt()}%",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                if (scale > 1f) {
                    OutlinedButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                    ) {
                        Text("Сброс 100%", fontSize = 10.sp, color = Color.White)
                    }
                }

                Divider(color = Color.White.copy(alpha = 0.15f))

                // Stars Rating
                Text(
                    text = "РЕЙТИНГ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = AccentBlue,
                    letterSpacing = 1.sp
                )

                // Render Star Button Choices
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    for (starsIndex in 1..4) {
                        val isSelected = activeDecision is Decision.Keep && activeDecision.stars == starsIndex
                        Button(
                            onClick = { viewModel.markKeepWithStars(starsIndex) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) StarGold else Color.White.copy(alpha = 0.1f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$starsIndex ",
                                    color = if (isSelected) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "$starsIndex Stars",
                                    tint = if (isSelected) Color.Black else StarGold,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Bottom Filmstrip / Thumbnails & Bottom Operations
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.95f))
                    )
                )
                .padding(bottom = 16.dp)
        ) {
            
            // Linear Progress Bar inside active flow
            LinearProgressIndicator(
                progress = decisionProgress,
                color = AccentBlue,
                trackColor = Color.White.copy(alpha = 0.15f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .height(3.dp)
            )

            // Dynamic Scrollable Filmstrip Preview
            val listState = rememberLazyListState()
            
            // Auto-scroll logic as active index shifts
            LaunchedEffect(state.currentIndex) {
                if (state.items.isNotEmpty()) {
                    val targetScrollIndex = (state.currentIndex - 3).coerceAtLeast(0)
                    listState.animateScrollToItem(targetScrollIndex)
                }
            }

            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(state.items) { idx, item ->
                    val decision = state.decisions[item.documentId]
                    val isSelected = idx == state.currentIndex
                    
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ThemeCard)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) AccentBlue else Color.White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.setIndex(idx) }
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(model = item.uri),
                            contentDescription = item.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        
                        // Decision status badge on thumbnails
                        if (decision != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        when (decision) {
                                            is Decision.Delete -> AccentRed.copy(alpha = 0.45f)
                                            is Decision.Keep -> AccentGreen.copy(alpha = 0.45f)
                                        }
                                    )
                            )

                            // Symbol indication
                            val isDelete = decision is Decision.Delete
                            val stars = if (decision is Decision.Keep) decision.stars else 0

                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .align(Alignment.TopEnd)
                                    .background(
                                        if (isDelete) AccentRed else AccentGreen,
                                        RoundedCornerShape(bottomStart = 8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDelete) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Pending delete",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    if (stars > 0) {
                                        Text(
                                            text = "$stars★",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Pending keep",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons underneath screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // DELETE Action Button
                Button(
                    onClick = { viewModel.markDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    contentPadding = PaddingValues(0.dp),
                    enabled = !isBypassedOrEnded
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("УДАЛИТЬ (A)", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.width(10.dp))

                // BACK / UNDO Action Button
                OutlinedButton(
                    onClick = { viewModel.goBack() },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White,
                        containerColor = Color.White.copy(alpha = 0.08f)
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp),
                    enabled = state.history.isNotEmpty()
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("НАЗАД (S)", fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.width(10.dp))

                // SAVE / KEEP Action Button
                Button(
                    onClick = { viewModel.markKeep() },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    contentPadding = PaddingValues(0.dp),
                    enabled = !isBypassedOrEnded
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Save", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("СОХРАНИТЬ (D)", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                }
            }

            // Apply modifications action bar on bottom
            if (state.decisions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.applyChanges(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(42.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = "Apply changes", tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Применить все отметки (${state.decisions.size} файлов) • Enter", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ControlKeyRow(keyText: String, actionText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = keyText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = actionText,
            color = Color.LightGray,
            fontSize = 11.sp
        )
    }
}

@Composable
fun StatItem(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = Color.LightGray, fontSize = 11.sp)
        Text(text = value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FinishedContent(
    deletedCount: Int,
    renamedCount: Int,
    onSelectAnother: () -> Unit,
    onCloseApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "Success",
            tint = AccentGreen,
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Сортировка завершена!",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "Результаты применения изменений:\nУдалено файлов: $deletedCount\nСохранено и упорядочено: $renamedCount",
            fontSize = 15.sp,
            color = Color.LightGray,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 36.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = onSelectAnother,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Сортировать еще папку", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(16.dp))
            OutlinedButton(
                onClick = onCloseApp,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Закрыть")
            }
        }
    }
}

@Composable
fun ErrorContent(
    message: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = "Error",
            tint = AccentRed,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Произошла ошибка",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = message,
            fontSize = 14.sp,
            color = Color.LightGray,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
        )

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
        ) {
            Text("Вернуться")
        }
    }
}
