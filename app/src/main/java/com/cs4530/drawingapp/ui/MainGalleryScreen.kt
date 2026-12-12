package com.cs4530.drawingapp.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.cs4530.drawingapp.ui.theme.BrandGradient
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.cs4530.drawingapp.ui.theme.Coral500
import com.cs4530.drawingapp.ui.theme.Indigo600
import com.cs4530.drawingapp.ui.theme.Teal500
import com.cs4530.drawingapp.ui.theme.Violet500
import com.cs4530.drawingapp.data.local.DrawingEntity
import com.cs4530.drawingapp.data.repository.DrawingRepository
import com.cs4530.drawingapp.viewmodel.CloudUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainGalleryScreen(
    drawings: List<DrawingEntity>,
    repository: DrawingRepository,
    onOpenDrawing: (Long) -> Unit,
    onNewDrawing: () -> Unit,
    onDeleteDrawing: (Long) -> Unit,
    cloudState: CloudUiState,
    onOpenCloud: () -> Unit,
    onBackupDrawing: (Long) -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val user = cloudState.user
    var menuOpen by remember { mutableStateOf(false) }
    val backedUpCount = if (user == null) 0 else drawings.count { it.cloudDocId != null && it.cloudOwnerId == user.uid }
    val greetingName = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email?.substringBefore('@')

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                GalleryHeader(
                    greetingName = greetingName,
                    drawingCount = drawings.size,
                    backedUpCount = backedUpCount,
                    signedIn = user != null,
                    onOpenCloud = onOpenCloud
                ) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.AccountCircle, contentDescription = "Account", tint = Color.White)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (user != null) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            user.displayName?.let { Text(it, fontWeight = FontWeight.Bold) }
                                            Text(user.email)
                                        }
                                    },
                                    onClick = {},
                                    enabled = false
                                )
                                DropdownMenuItem(
                                    text = { Text("Sign out") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                    onClick = { menuOpen = false; onSignOut() }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Sign in") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null) },
                                    onClick = { menuOpen = false; onSignIn() }
                                )
                            }
                        }
                    }
                }
                CloudOperationBar(cloudState)
            }
        },
        floatingActionButton = { GradientFab(onClick = onNewDrawing) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (drawings.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyCanvasState()
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(drawings, key = { _, d -> d.id }) { index, drawing ->
                        // Cards cascade in on first appearance.
                        var shown by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            delay(minOf(index, 8) * 70L)
                            shown = true
                        }
                        val appear by animateFloatAsState(
                            targetValue = if (shown) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
                            label = "cardAppear"
                        )
                        Box(
                            modifier = Modifier
                                .animateItem()
                                .graphicsLayer {
                                    alpha = appear.coerceIn(0f, 1f)
                                    translationY = (1f - appear) * 48.dp.toPx()
                                    scaleX = 0.92f + 0.08f * appear
                                    scaleY = 0.92f + 0.08f * appear
                                }
                        ) {
                            DrawingCard(
                                drawing = drawing,
                                repository = repository,
                                backedUp = user != null && drawing.cloudDocId != null && drawing.cloudOwnerId == user.uid,
                                canBackUp = user != null,
                                onClick = { onOpenDrawing(drawing.id) },
                                onDelete = { onDeleteDrawing(drawing.id) },
                                onBackup = { onBackupDrawing(drawing.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Gradient hero header with a greeting, the title and live stats. Runs under the status bar. */
@Composable
private fun GalleryHeader(
    greetingName: String?,
    drawingCount: Int,
    backedUpCount: Int,
    signedIn: Boolean,
    onOpenCloud: () -> Unit,
    accountMenu: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(rememberLivingGradient())
    ) {
        // Soft decorative bubbles for depth.
        Box(
            Modifier
                .offset(x = 250.dp, y = (-50).dp)
                .size(190.dp)
                .background(Color.White.copy(alpha = 0.10f), CircleShape)
        )
        Box(
            Modifier
                .offset(x = (-50).dp, y = 110.dp)
                .size(130.dp)
                .background(Color.White.copy(alpha = 0.07f), CircleShape)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 22.dp, end = 10.dp, top = 6.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (greetingName != null) "Hey, $greetingName \uD83D\uDC4B" else "Welcome, artist \uD83D\uDC4B",
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (signedIn) {
                    IconButton(onClick = onOpenCloud) {
                        Icon(Icons.Default.Cloud, contentDescription = "Cloud Gallery", tint = Color.White)
                    }
                }
                accountMenu()
            }
            Text(
                "My Drawings",
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip(
                    icon = Icons.Default.Brush,
                    label = "$drawingCount ${if (drawingCount == 1) "drawing" else "drawings"}"
                )
                StatChip(
                    icon = if (signedIn) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    label = if (signedIn) "$backedUpCount backed up" else "Offline mode"
                )
            }
        }
    }
}

@Composable
private fun StatChip(icon: ImageVector, label: String) {
    Row(
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

/** Pill-shaped New Drawing button filled with the brand gradient and a colored glow. */
@Composable
private fun GradientFab(onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .shadow(16.dp, shape, ambientColor = Indigo600, spotColor = Indigo600)
            .clip(shape)
            .background(BrandGradient)
            .springClick(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
        Text("New Drawing", color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

/** Empty gallery: a gently floating, tilting brush tile with a pulsing glow behind it. */
@Composable
private fun EmptyCanvasState() {
    val transition = rememberInfiniteTransition(label = "emptyState")
    val lift by transition.animateFloat(
        initialValue = 0f,
        targetValue = -14f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lift"
    )
    val tilt by transition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tilt"
    )
    val glow by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "glow"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
            Box(
                Modifier
                    .size(170.dp)
                    .graphicsLayer { scaleX = glow; scaleY = glow }
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(Violet500.copy(alpha = 0.30f), Color.Transparent)
                        ),
                        CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationY = lift.dp.toPx()
                        rotationZ = tilt
                    }
                    .shadow(24.dp, RoundedCornerShape(34.dp), ambientColor = Violet500, spotColor = Violet500)
                    .size(108.dp)
                    .background(BrandGradient, RoundedCornerShape(34.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Brush,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(54.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "Your canvas awaits",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Sketch your first masterpiece, then let AI tell you what it sees.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Indigo600, Violet500, Coral500, Teal500).forEach { c ->
                Box(Modifier.size(10.dp).background(c, CircleShape))
            }
        }
    }
}

@Composable
private fun DrawingCard(
    drawing: DrawingEntity,
    repository: DrawingRepository,
    backedUp: Boolean,
    canBackUp: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onBackup: () -> Unit
) {
    // Keyed on updatedAt too: a re-save rewrites the same file.
    val bitmap = remember(drawing.imageFileName, drawing.updatedAt) {
        val file = repository.getDrawingFile(drawing.imageFileName)
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)
        } else null
    }

    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()) }
    val formattedDate = remember(drawing.updatedAt) { dateFormat.format(Date(drawing.updatedAt)) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = drawing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Default.Brush,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, bottom = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = drawing.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (backedUp) {
                        Icon(
                            Icons.Default.CloudDone,
                            contentDescription = "Backed up to cloud",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else if (canBackUp) {
                        IconButton(onClick = onBackup, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Default.CloudUpload,
                                contentDescription = "Back up to cloud",
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Drawing",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
