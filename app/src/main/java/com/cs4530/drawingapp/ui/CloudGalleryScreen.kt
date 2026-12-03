package com.cs4530.drawingapp.ui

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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cs4530.drawingapp.model.CloudDrawing
import com.cs4530.drawingapp.model.SharedDrawing
import com.cs4530.drawingapp.model.matchesSearch
import com.cs4530.drawingapp.viewmodel.CloudUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CloudTab(val label: String) { MINE("My Cloud"), SHARED_BY_ME("Shared by Me"), SHARED_WITH_ME("Shared with Me") }

/** Browses the user's backups and both directions of sharing. Tapping any image opens it in the canvas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudGalleryScreen(
    state: CloudUiState,
    onBack: () -> Unit,
    onOpenImage: (title: String, storagePath: String) -> Unit,
    onShare: (CloudDrawing, String) -> String?,
    onUnshare: (drawingDocId: String, receiverEmail: String) -> Unit,
    onDelete: (CloudDrawing) -> Unit,
    onRetry: () -> Unit,
    imageUrlFor: (storagePath: String) -> String
) {
    var tab by rememberSaveable { mutableStateOf(CloudTab.MINE) }
    var sharingId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<CloudDrawing?>(null) }
    var pendingUnshare by remember { mutableStateOf<SharedDrawing?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    // In the shared tabs, the other person's email is searchable too.
    val mine = state.myDrawings.filter { matchesSearch(query, it.title) }
    val byMe = state.sharedByMe.filter { matchesSearch(query, it.title, it.receiverEmail) }
    val withMe = state.sharedWithMe.filter { matchesSearch(query, it.title, it.senderEmail) }
    val noMatch = "No drawings match “${query.trim()}”."

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Cloud Gallery", fontWeight = FontWeight.Bold)
                            state.user?.let {
                                Text(it.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                CloudOperationBar(state)
                PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                    CloudTab.entries.forEach { t ->
                        val count = when (t) {
                            CloudTab.MINE -> mine.size
                            CloudTab.SHARED_BY_ME -> byMe.size
                            CloudTab.SHARED_WITH_ME -> withMe.size
                        }
                        Tab(
                            selected = tab == t,
                            onClick = { tab = t },
                            // Two lines so the count isn't clipped on narrow phones ("Shared by Me" / "(1)").
                            text = {
                                Text(
                                    if (count > 0) "${t.label}\n($count)" else t.label,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isOffline) {
                Banner(Icons.Default.CloudOff, "You're offline. Showing the last synced copy.")
            }
            if (state.user != null && !state.isLoading) {
                SearchField(query, onQueryChange = { query = it })
            }
            when {
                state.user == null -> CenteredMessage("Sign in to see your cloud drawings.")
                state.loadError != null && state.myDrawings.isEmpty() && state.sharedWithMe.isEmpty() ->
                    CenteredMessage(state.loadError, actionLabel = "Retry", onAction = onRetry)
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> when (tab) {
                    CloudTab.MINE -> ImageGrid(
                        items = mine,
                        key = { it.id },
                        empty = if (query.isNotBlank()) noMatch
                            else "Nothing is backed up yet. Save a drawing while signed in and it's uploaded automatically."
                    ) { drawing ->
                        CloudImageCard(
                            title = drawing.title,
                            subtitle = formatDate(drawing.timestamp),
                            imageUrl = imageUrlFor(drawing.storagePath),
                            cacheKey = "${drawing.storagePath}@${drawing.imageVersion}",
                            badge = if (drawing.isShared) "Shared · ${drawing.sharedWith.size}" else null,
                            onClick = { onOpenImage(drawing.title, drawing.storagePath) }
                        ) {
                            IconButton(onClick = { sharingId = drawing.id }) {
                                Icon(Icons.Default.Share, contentDescription = "Share ${drawing.title}", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { pendingDelete = drawing }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete ${drawing.title} from cloud", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    CloudTab.SHARED_BY_ME -> ImageGrid(
                        items = byMe,
                        key = { it.id },
                        empty = if (query.isNotBlank()) noMatch
                            else "You haven't shared anything yet. Use the share button on a drawing in My Cloud."
                    ) { share ->
                        CloudImageCard(
                            title = share.title,
                            subtitle = "To ${share.receiverEmail}",
                            imageUrl = imageUrlFor(share.storagePath),
                            cacheKey = "${share.storagePath}@${share.imageVersion}",
                            badge = "Shared",
                            onClick = { onOpenImage(share.title, share.storagePath) }
                        ) {
                            IconButton(onClick = { pendingUnshare = share }) {
                                Icon(Icons.Default.PersonRemove, contentDescription = "Unshare with ${share.receiverEmail}", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    CloudTab.SHARED_WITH_ME -> ImageGrid(
                        items = withMe,
                        key = { it.id },
                        empty = if (query.isNotBlank()) noMatch else "Nobody has shared a drawing with you yet."
                    ) { share ->
                        CloudImageCard(
                            title = share.title,
                            subtitle = "From ${share.senderEmail}",
                            imageUrl = imageUrlFor(share.storagePath),
                            cacheKey = "${share.storagePath}@${share.imageVersion}",
                            badge = "Shared with you",
                            onClick = { onOpenImage(share.title, share.storagePath) }
                        )
                    }
                }
            }
        }
    }

    // Looked up by id so the dialog reflects live changes to the recipient list.
    state.myDrawings.firstOrNull { it.id == sharingId }?.let { drawing ->
        ShareDialog(
            drawing = drawing,
            busy = state.operation != null,
            onShare = { email -> onShare(drawing, email) },
            onUnshare = { email -> onUnshare(drawing.id, email) },
            onDismiss = { sharingId = null }
        )
    }

    pendingDelete?.let { drawing ->
        ConfirmDialog(
            title = "Delete from cloud?",
            text = "“${drawing.title}” will be removed from the cloud" +
                (if (drawing.isShared) " and from everyone it's shared with" else "") +
                ". Copies saved on this device stay.",
            confirmLabel = "Delete",
            onConfirm = { onDelete(drawing); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }

    pendingUnshare?.let { share ->
        ConfirmDialog(
            title = "Stop sharing?",
            text = "${share.receiverEmail} will no longer see “${share.title}”.",
            confirmLabel = "Unshare",
            onConfirm = { onUnshare(share.drawingDocId, share.receiverEmail); pendingUnshare = null },
            onDismiss = { pendingUnshare = null }
        )
    }
}

/** Progress bar plus label for a running upload/download/share; shared with the local gallery. */
@Composable
fun CloudOperationBar(state: CloudUiState) {
    val op = state.operation ?: return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                op.label + (op.progress?.let { " ${(it * 100).toInt()}%" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            if (op.progress != null) {
                LinearProgressIndicator(progress = { op.progress }, modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search by title or email") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
    )
}

@Composable
private fun <T> ImageGrid(
    items: List<T>,
    key: (T) -> Any,
    empty: String,
    card: @Composable (T) -> Unit
) {
    if (items.isEmpty()) {
        CenteredMessage(empty)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = key) { card(it) }
    }
}

@Composable
private fun CloudImageCard(
    title: String,
    subtitle: String,
    imageUrl: String,
    cacheKey: String,
    badge: String?,
    onClick: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val request = remember(imageUrl, cacheKey) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            // The URL can stay the same when a drawing is re-uploaded; the version makes the cache refresh.
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(true)
            .build()
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Open in canvas", onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            SubcomposeAsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
                    }
                },
                error = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.BrokenImage, contentDescription = "Image failed to load", tint = MaterialTheme.colorScheme.outline)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            badge?.let {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(bottomEnd = 12.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(Modifier.size(4.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            actions()
        }
    }
}

@Composable
private fun ShareDialog(
    drawing: CloudDrawing,
    busy: Boolean,
    onShare: (String) -> String?,
    onUnshare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val submit = {
        error = onShare(email)
        if (error == null) email = ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share “${drawing.title}”") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; error = null },
                    label = { Text("Recipient's email") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.fillMaxWidth()
                )
                if (drawing.sharedWith.isNotEmpty()) {
                    Text("Shared with", style = MaterialTheme.typography.labelLarge)
                    drawing.sharedWith.forEach { recipient ->
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(recipient, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { onUnshare(recipient) }, enabled = !busy) {
                                Icon(Icons.Default.Close, contentDescription = "Unshare with $recipient")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = submit, enabled = !busy && email.isNotBlank()) { Text("Share") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun Banner(icon: ImageVector, text: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CenteredMessage(text: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge
            )
            if (actionLabel != null) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

private val dateFormat = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault())

private fun formatDate(millis: Long): String = dateFormat.format(Date(millis))
