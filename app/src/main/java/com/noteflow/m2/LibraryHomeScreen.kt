package com.noteflow.m2

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint as AndroidPaint
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * GoodNotes 6 / iPadOS-inspired Documents Library Home Screen:
 * - Crisp Light Mode by default (warm #F5F6F9 gallery canvas + pure white elevated surfaces) with 1-tap Light/Dark toggle
 * - Iconic dashed "+ New..." tile right on the shelf (Notebook, Folder, Import PDF)
 * - Authentic layered iPadOS folder silhouettes with custom color support
 * - Portrait notebook & PDF covers with subtle book-spine binding, soft drop shadows, and live Page-1 previews
 * - Direct Drive Sync All & Restore mirroring folders into Drive/Student Notes/Exports/
 */
@Composable
fun LibraryHomeScreen(
    libraryManifest: LibraryManifest,
    libraryStore: LibraryStore,
    openTabs: List<LibraryNotebookEntry> = emptyList(),
    onSelectTab: (String) -> Unit = {},
    onCloseTab: (String) -> Unit = {},
    onLibraryChanged: (LibraryManifest) -> Unit,
    onOpenNotebook: (LibraryNotebookEntry) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val driveSyncManager = remember(context) { DriveSyncManager(context) }

    val darkMode = libraryManifest.darkMode

    var currentFolderId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }
    var syncStatusText by remember { mutableStateOf("Last sync: ${driveSyncManager.formatLastSyncTime()}") }
    var pendingSyncAction by remember { mutableStateOf<String?>(null) }

    // Dialog & menu states
    var showNewItemMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewNotebookDialog by remember { mutableStateOf(false) }
    var coloringFolder by remember { mutableStateOf<LibraryFolder?>(null) }
    var renamingFolder by remember { mutableStateOf<LibraryFolder?>(null) }
    var renamingNotebook by remember { mutableStateOf<LibraryNotebookEntry?>(null) }
    var movingNotebook by remember { mutableStateOf<LibraryNotebookEntry?>(null) }

    fun executeDriveAction(token: String, action: String) {
        scope.launch {
            isSyncing = true
            runCatching {
                when {
                    action == "sync_all" -> {
                        val updated = driveSyncManager.syncWholeLibraryToDrive(
                            accessToken = token,
                            libraryStore = libraryStore,
                            libraryManifest = libraryManifest,
                            onProgress = { msg -> syncStatusText = msg },
                        )
                        onLibraryChanged(updated)
                        "Synced ${updated.folders.size} folder(s) & ${updated.notebooks.size} PDF(s) to Drive/Student Notes/Exports"
                    }
                    action == "restore_all" -> {
                        val restored = driveSyncManager.restoreWholeLibraryFromDrive(
                            accessToken = token,
                            libraryStore = libraryStore,
                            onProgress = { msg -> syncStatusText = msg },
                        )
                        onLibraryChanged(restored)
                        "Restored ${restored.folders.size} folder(s) & ${restored.notebooks.size} notebook(s) from Drive"
                    }
                    action.startsWith("sync_one:") -> {
                        val nbId = action.removePrefix("sync_one:")
                        val entry = libraryManifest.notebooks.firstOrNull { it.id == nbId }
                            ?: error("Notebook not found")
                        val nbStore = NotebookStore(context, entry.id)
                        val nbCache = PageBitmapCache(nbStore)
                        try {
                            val nbManifest = nbStore.loadManifest().copy(title = entry.title)
                            val segments = libraryStore.folderPathSegments(libraryManifest, entry.folderId)
                            val msg = driveSyncManager.syncNotebookAndPdfToDrive(
                                accessToken = token,
                                manifest = nbManifest,
                                store = nbStore,
                                bitmapCache = nbCache,
                                alsoExportPdf = true,
                                folderPathSegments = segments,
                                notebookTitleOverride = entry.title,
                            )
                            val now = System.currentTimeMillis()
                            val updated = libraryManifest.copy(
                                notebooks = libraryManifest.notebooks.map {
                                    if (it.id == entry.id) it.copy(lastSyncedAtMs = now) else it
                                },
                            )
                            libraryStore.saveLibrary(updated)
                            onLibraryChanged(updated)
                            msg
                        } finally {
                            nbCache.closeAll()
                        }
                    }
                    else -> "Sync complete"
                }
            }.onSuccess { msg ->
                isSyncing = false
                syncStatusText = "Last sync: ${driveSyncManager.formatLastSyncTime()}"
                snackbarHostState.showSnackbar(msg)
            }.onFailure { err ->
                isSyncing = false
                syncStatusText = "Sync error"
                snackbarHostState.showSnackbar("Drive sync failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        val action = pendingSyncAction ?: "sync_all"
        pendingSyncAction = null
        if (res.resultCode == Activity.RESULT_OK) {
            driveSyncManager.extractTokenFromConsentResult(res.data)
                .onSuccess { token -> executeDriveAction(token, action) }
                .onFailure { err ->
                    scope.launch { snackbarHostState.showSnackbar(err.localizedMessage ?: "Drive consent failed") }
                }
        } else {
            scope.launch { snackbarHostState.showSnackbar("Google Drive sign-in cancelled") }
        }
    }

    fun triggerDriveAction(action: String) {
        if (isSyncing) return
        scope.launch {
            when (val outcome = driveSyncManager.requestDriveAuthorization()) {
                is DriveSyncManager.AuthOutcome.Token -> executeDriveAction(outcome.accessToken, action)
                is DriveSyncManager.AuthOutcome.NeedsConsent -> {
                    pendingSyncAction = action
                    driveConsentLauncher.launch(IntentSenderRequest.Builder(outcome.pendingIntent).build())
                }
                is DriveSyncManager.AuthOutcome.Failure -> {
                    snackbarHostState.showSnackbar(outcome.message)
                }
            }
        }
    }

    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val displayName = queryDisplayName(context, uri)
                    .removeSuffix(".pdf")
                    .removeSuffix(".PDF")
                    .ifBlank { "Imported PDF" }
                val newEntry = LibraryNotebookEntry(
                    title = displayName,
                    folderId = currentFolderId,
                    isPdfNotebook = true,
                    coverColorArgb = 0xFF007AFF.toInt(),
                )
                val nbStore = NotebookStore(context, newEntry.id)
                val importer = ImportConverter(context, nbStore)
                val importedPages = importer.importPdf(uri)
                if (importedPages.isEmpty()) error("PDF has no readable pages")
                val nbManifest = NotebookManifest(
                    title = displayName,
                    activePageIndex = 0,
                    pages = importedPages,
                )
                nbStore.saveManifest(nbManifest)
                val nextLib = libraryManifest.copy(notebooks = libraryManifest.notebooks + newEntry)
                libraryStore.saveLibrary(nextLib)
                onLibraryChanged(nextLib)
                newEntry
            }.onSuccess { entry ->
                snackbarHostState.showSnackbar("Imported PDF '${entry.title}'")
                onOpenNotebook(entry)
            }.onFailure { err ->
                snackbarHostState.showSnackbar("Could not import PDF: ${err.localizedMessage ?: "Unsupported PDF"}")
            }
        }
    }

    val queryNorm = searchQuery.trim().lowercase()
    val childFolders = remember(libraryManifest, currentFolderId, queryNorm) {
        libraryManifest.folders
            .filter { f ->
                if (queryNorm.isNotEmpty()) f.name.lowercase().contains(queryNorm)
                else f.parentFolderId == currentFolderId
            }
            .sortedBy { it.name.lowercase() }
    }
    val childNotebooks = remember(libraryManifest, currentFolderId, queryNorm) {
        libraryManifest.notebooks
            .filter { nb ->
                if (queryNorm.isNotEmpty()) nb.title.lowercase().contains(queryNorm)
                else nb.folderId == currentFolderId
            }
            .sortedByDescending { it.updatedAtMs }
    }
    val breadcrumbs = remember(libraryManifest, currentFolderId) {
        libraryStore.breadcrumbFolders(libraryManifest, currentFolderId)
    }
    val currentTitle = breadcrumbs.lastOrNull()?.name ?: "Documents"

    val bgColor = if (darkMode) Color(0xFF0F1014) else Color(0xFFF5F6F9)
    val headerBg = if (darkMode) Color(0xFF18191F) else Color(0xFFFFFFFF)
    val primaryText = if (darkMode) Color(0xFFFFFFFF) else Color(0xFF1C1C1E)
    val secondaryText = if (darkMode) Color(0xFF98989F) else Color(0xFF6E6E73)
    val accentBlue = if (darkMode) IosColors.AccentBlueDark else IosColors.AccentBlueLight

    val scheme = if (darkMode) {
        darkColorScheme(
            background = bgColor,
            surface = headerBg,
            surfaceVariant = IosColors.DarkNested,
            primary = accentBlue,
            onPrimary = Color.White,
        )
    } else {
        lightColorScheme(
            background = bgColor,
            surface = headerBg,
            surfaceVariant = Color(0xFFEEEEF3),
            primary = accentBlue,
            onPrimary = Color.White,
            onBackground = primaryText,
            onSurface = primaryText,
        )
    }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = bgColor,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .statusBarsPadding(),
                ) {
                    if (openTabs.isNotEmpty()) {
                        OpenNotebookTabBar(
                            openTabs = openTabs,
                            activeNotebookId = null,
                            darkMode = darkMode,
                            onSelectTab = onSelectTab,
                            onCloseTab = onCloseTab,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        if (currentFolderId != null) {
                            IconButton(
                                onClick = {
                                    performIosTick(view)
                                    val parent = libraryManifest.folders.firstOrNull { it.id == currentFolderId }?.parentFolderId
                                    currentFolderId = parent
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (darkMode) IosColors.DarkNested else Color(0xFFF2F2F7)),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = primaryText,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(end = 10.dp)) {
                            Text(
                                text = currentTitle,
                                fontSize = 28.sp,
                                letterSpacing = (-0.025).em,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                            )
                            Text(
                                text = "Student Notes • $syncStatusText",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText,
                            )
                        }

                        // Compact iOS Search Pill
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search documents...", fontSize = 13.sp, color = secondaryText) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = secondaryText,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(220.dp),
                        )

                        // Quick Sync All Pill
                        Button(
                            enabled = !isSyncing,
                            onClick = {
                                performIosTick(view)
                                triggerDriveAction("sync_all")
                            },
                            shape = SquircleShape(14.dp),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSyncing) "Syncing..." else "Sync Drive")
                        }

                        OutlinedButton(
                            enabled = !isSyncing,
                            onClick = {
                                performIosTick(view)
                                triggerDriveAction("restore_all")
                            },
                            shape = SquircleShape(14.dp),
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }

                        // Light / Dark Library Theme Toggle
                        IconButton(
                            onClick = {
                                performIosTick(view)
                                scope.launch {
                                    val next = libraryManifest.copy(darkMode = !darkMode)
                                    libraryStore.saveLibrary(next)
                                    onLibraryChanged(next)
                                }
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (darkMode) IosColors.DarkNested else Color(0xFFF2F2F7)),
                        ) {
                            Icon(
                                imageVector = if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle Light/Dark Library Theme",
                                tint = primaryText,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // Breadcrumb trail (shown when inside a folder)
                    if (breadcrumbs.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                        ) {
                            Text(
                                text = "Documents",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = accentBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        performIosTick(view)
                                        currentFolderId = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            breadcrumbs.forEach { crumb ->
                                Text("›", color = secondaryText, fontSize = 15.sp)
                                val isHere = crumb.id == currentFolderId
                                Text(
                                    text = crumb.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isHere) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isHere) primaryText else accentBlue,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            performIosTick(view)
                                            currentFolderId = crumb.id
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    IosHorizontalHairline(darkMode = darkMode, modifier = Modifier.fillMaxWidth())
                }
            },
        ) { innerPadding ->
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 178.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Iconic GoodNotes "+ New..." Dashed Card (first item on the shelf!)
                item(key = "goodnotes_new_card") {
                    Box {
                        GoodNotesNewCard(
                            darkMode = darkMode,
                            accentBlue = accentBlue,
                            onClick = {
                                performIosTick(view)
                                showNewItemMenu = true
                            },
                        )
                        DropdownMenu(
                            expanded = showNewItemMenu,
                            onDismissRequest = { showNewItemMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Notebook", fontWeight = FontWeight.Medium) },
                                leadingIcon = { Icon(Icons.Default.NoteAdd, contentDescription = null, tint = accentBlue) },
                                onClick = {
                                    showNewItemMenu = false
                                    showNewNotebookDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Folder", fontWeight = FontWeight.Medium) },
                                leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color(0xFFFF9500)) },
                                onClick = {
                                    showNewItemMenu = false
                                    showNewFolderDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Import PDF", fontWeight = FontWeight.Medium) },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color(0xFFFF3B30)) },
                                onClick = {
                                    showNewItemMenu = false
                                    importPdfLauncher.launch(arrayOf("application/pdf"))
                                },
                            )
                        }
                    }
                }

                // GoodNotes-style Layered Folder Silhouettes right on the main shelf
                items(childFolders, key = { "folder_${it.id}" }) { folder ->
                    val subCount = libraryManifest.folders.count { it.parentFolderId == folder.id } +
                        libraryManifest.notebooks.count { it.folderId == folder.id }
                    GoodNotesFolderTile(
                        folder = folder,
                        itemCount = subCount,
                        darkMode = darkMode,
                        onClick = { currentFolderId = folder.id },
                        onColorClick = { coloringFolder = folder },
                        onRenameClick = { renamingFolder = folder },
                        onDeleteClick = {
                            scope.launch {
                                val nextFolders = libraryManifest.folders
                                    .filterNot { it.id == folder.id }
                                    .map { if (it.parentFolderId == folder.id) it.copy(parentFolderId = folder.parentFolderId) else it }
                                val nextNotebooks = libraryManifest.notebooks.map {
                                    if (it.folderId == folder.id) it.copy(folderId = folder.parentFolderId) else it
                                }
                                val next = libraryManifest.copy(folders = nextFolders, notebooks = nextNotebooks)
                                libraryStore.saveLibrary(next)
                                onLibraryChanged(next)
                                snackbarHostState.showSnackbar("Deleted folder '${folder.name}' (items moved up)")
                            }
                        },
                    )
                }

                // GoodNotes-style Portrait Notebook & PDF Cover Tiles with Live Page-1 Previews
                items(childNotebooks, key = { "nb_${it.id}" }) { nb ->
                    GoodNotesNotebookTile(
                        entry = nb,
                        darkMode = darkMode,
                        onOpen = { onOpenNotebook(nb) },
                        onSyncNow = { triggerDriveAction("sync_one:${nb.id}") },
                        onRename = { renamingNotebook = nb },
                        onMove = { movingNotebook = nb },
                        onDelete = {
                            if (nb.id == NotebookStore.DEFAULT_NOTEBOOK_ID && libraryManifest.notebooks.size <= 1) {
                                scope.launch { snackbarHostState.showSnackbar("Keep at least one notebook in your library") }
                            } else {
                                scope.launch {
                                    libraryStore.deleteNotebookFiles(nb.id)
                                    val next = libraryManifest.copy(
                                        notebooks = libraryManifest.notebooks.filterNot { it.id == nb.id },
                                    )
                                    libraryStore.saveLibrary(next)
                                    onLibraryChanged(next)
                                    snackbarHostState.showSnackbar("Deleted '${nb.title}'")
                                }
                            }
                        },
                    )
                }

                if (childFolders.isEmpty() && childNotebooks.isEmpty() && queryNorm.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "No folders or notebooks match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }

        // --- Dialog: Create Folder ---
        if (showNewFolderDialog) {
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showNewFolderDialog = false },
                title = { Text("New Folder") },
                text = {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Folder name (e.g., Electrical Machines)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val folder = LibraryFolder(
                                    name = name.trim(),
                                    parentFolderId = currentFolderId,
                                )
                                val next = libraryManifest.copy(folders = libraryManifest.folders + folder)
                                libraryStore.saveLibrary(next)
                                onLibraryChanged(next)
                                showNewFolderDialog = false
                            }
                        },
                    ) { Text("Create") }
                },
                dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } },
            )
        }

        // --- Dialog: Create Notebook with Default Page Template Picker ---
        if (showNewNotebookDialog) {
            var title by remember { mutableStateOf("") }
            var chosenTemplateId by remember { mutableStateOf(PageTemplateCatalog.DEFAULT_RULED_ID) }
            Dialog(onDismissRequest = { showNewNotebookDialog = false }) {
                Surface(
                    shape = SquircleShape(22.dp),
                    tonalElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .widthIn(max = 580.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "New Notebook",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Notebook title (e.g., Unit 1 Transformers)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Choose Default Page Template:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TemplatePickerGrid(
                            selectedTemplateId = chosenTemplateId,
                            onSelectTemplate = { chosenTemplateId = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TextButton(onClick = { showNewNotebookDialog = false }) { Text("Cancel") }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        val finalTitle = title.trim().ifBlank {
                                            "Note ${libraryManifest.notebooks.size + 1}"
                                        }
                                        val entry = LibraryNotebookEntry(
                                            title = finalTitle,
                                            folderId = currentFolderId,
                                            isPdfNotebook = false,
                                        )
                                        val nbStore = NotebookStore(context, entry.id)
                                        val firstPage = PageTemplateCatalog.createPageForTemplate(chosenTemplateId)
                                        nbStore.saveManifest(
                                            NotebookManifest(
                                                title = entry.title,
                                                pages = listOf(firstPage),
                                                defaultTemplateId = chosenTemplateId,
                                            ),
                                        )
                                        val next = libraryManifest.copy(notebooks = libraryManifest.notebooks + entry)
                                        libraryStore.saveLibrary(next)
                                        onLibraryChanged(next)
                                        showNewNotebookDialog = false
                                        onOpenNotebook(entry)
                                    }
                                },
                            ) { Text("Create & Open") }
                        }
                    }
                }
            }
        }

        // --- Dialog: Color Folder ---
        coloringFolder?.let { target ->
            var pickedColor by remember(target.id) { mutableStateOf(target.colorArgb) }
            Dialog(onDismissRequest = { coloringFolder = null }) {
                Surface(
                    shape = SquircleShape(22.dp),
                    tonalElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 440.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = Color(pickedColor),
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "Color Folder: ${target.name}",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        SharedGridSpectrumColorPicker(
                            selectedColorArgb = pickedColor,
                            onColorSelected = { pickedColor = it },
                        )

                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TextButton(onClick = { coloringFolder = null }) { Text("Cancel") }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        val next = libraryManifest.copy(
                                            folders = libraryManifest.folders.map {
                                                if (it.id == target.id) it.copy(colorArgb = pickedColor) else it
                                            },
                                        )
                                        libraryStore.saveLibrary(next)
                                        onLibraryChanged(next)
                                        coloringFolder = null
                                    }
                                },
                            ) { Text("Apply Color") }
                        }
                    }
                }
            }
        }

        // --- Dialog: Rename Folder ---
        renamingFolder?.let { target ->
            var newName by remember(target.id) { mutableStateOf(target.name) }
            AlertDialog(
                onDismissRequest = { renamingFolder = null },
                title = { Text("Rename Folder") },
                text = {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = newName.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val next = libraryManifest.copy(
                                    folders = libraryManifest.folders.map {
                                        if (it.id == target.id) it.copy(name = newName.trim()) else it
                                    },
                                )
                                libraryStore.saveLibrary(next)
                                onLibraryChanged(next)
                                renamingFolder = null
                            }
                        },
                    ) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { renamingFolder = null }) { Text("Cancel") } },
            )
        }

        // --- Dialog: Rename Notebook ---
        renamingNotebook?.let { target ->
            var newTitle by remember(target.id) { mutableStateOf(target.title) }
            AlertDialog(
                onDismissRequest = { renamingNotebook = null },
                title = { Text("Rename Notebook") },
                text = {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = newTitle.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val trimmed = newTitle.trim()
                                val nbStore = NotebookStore(context, target.id)
                                val m = nbStore.loadManifest()
                                nbStore.saveManifest(m.copy(title = trimmed))
                                val next = libraryManifest.copy(
                                    notebooks = libraryManifest.notebooks.map {
                                        if (it.id == target.id) it.copy(title = trimmed, updatedAtMs = System.currentTimeMillis()) else it
                                    },
                                )
                                libraryStore.saveLibrary(next)
                                onLibraryChanged(next)
                                renamingNotebook = null
                            }
                        },
                    ) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { renamingNotebook = null }) { Text("Cancel") } },
            )
        }

        // --- Dialog: Move Notebook to Folder ---
        movingNotebook?.let { target ->
            AlertDialog(
                onDismissRequest = { movingNotebook = null },
                title = { Text("Move '${target.title}' to Folder") },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        val next = libraryManifest.copy(
                                            notebooks = libraryManifest.notebooks.map {
                                                if (it.id == target.id) it.copy(folderId = null, updatedAtMs = System.currentTimeMillis()) else it
                                            },
                                        )
                                        libraryStore.saveLibrary(next)
                                        onLibraryChanged(next)
                                        movingNotebook = null
                                    }
                                },
                        ) {
                            Text("Documents (Root)", modifier = Modifier.padding(12.dp))
                        }
                        libraryManifest.folders.forEach { folder ->
                            val path = libraryStore.folderPathSegments(libraryManifest, folder.id).joinToString(" / ")
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            val next = libraryManifest.copy(
                                                notebooks = libraryManifest.notebooks.map {
                                                    if (it.id == target.id) it.copy(folderId = folder.id, updatedAtMs = System.currentTimeMillis()) else it
                                                },
                                            )
                                            libraryStore.saveLibrary(next)
                                            onLibraryChanged(next)
                                            movingNotebook = null
                                        }
                                    },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp),
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = Color(folder.colorArgb), modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(path)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { movingNotebook = null }) { Text("Cancel") } },
            )
        }
    }
}

/**
 * Iconic GoodNotes dashed "+ New..." card right at the front of the Documents shelf.
 */
@Composable
private fun GoodNotesNewCard(
    darkMode: Boolean,
    accentBlue: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val fillBg = if (darkMode) Color(0xFF1A1C24) else Color(0xFFFFFFFF)
    val labelColor = if (darkMode) Color(0xFFFFFFFF) else Color(0xFF1C1C1E)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .iosPressScale(interactionSource, pressedScale = 0.96f)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .clip(SquircleShape(16.dp))
                .background(fillBg),
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                drawRoundRect(
                    color = accentBlue.copy(alpha = 0.45f),
                    cornerRadius = CornerRadius(34f, 34f),
                    style = Stroke(
                        width = 3.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f),
                    ),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(accentBlue.copy(alpha = 0.14f)),
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "New Document or Folder",
                        tint = accentBlue,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Text(
                    text = "New...",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentBlue,
                )
            }
        }
        Text(
            text = "Notebook, Folder, PDF",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor.copy(alpha = 0.55f),
            maxLines = 1,
        )
    }
}

/**
 * Authentic GoodNotes / iPadOS layered Folder silhouette with custom color, soft sheen, and clean label below.
 */
@Composable
private fun GoodNotesFolderTile(
    folder: LibraryFolder,
    itemCount: Int,
    darkMode: Boolean,
    onClick: () -> Unit,
    onColorClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val tint = Color(folder.colorArgb)
    val interactionSource = remember { MutableInteractionSource() }
    val view = LocalView.current
    val primaryText = if (darkMode) Color.White else Color(0xFF1C1C1E)
    val secondaryText = if (darkMode) Color(0xFF98989F) else Color(0xFF6E6E73)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .iosPressScale(interactionSource, pressedScale = 0.96f)
            .clickable(interactionSource = interactionSource, indication = null) {
                performIosTick(view)
                onClick()
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp),
        ) {
            // Custom iPadOS / GoodNotes layered folder graphic
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(156.dp),
            ) {
                val w = size.width
                val h = size.height
                val tabW = w * 0.40f
                val tabH = h * 0.16f
                val r = 26f

                // Back folder silhouette (slightly darker tint)
                val backColor = Color(
                    red = (tint.red * 0.78f).coerceIn(0f, 1f),
                    green = (tint.green * 0.78f).coerceIn(0f, 1f),
                    blue = (tint.blue * 0.78f).coerceIn(0f, 1f),
                    alpha = 1f,
                )
                val backPath = Path().apply {
                    moveTo(r, 0f)
                    lineTo(tabW - r * 0.6f, 0f)
                    quadraticTo(tabW, 0f, tabW + r * 0.45f, tabH * 0.65f)
                    lineTo(tabW + r * 0.8f, tabH)
                    lineTo(w - r, tabH)
                    quadraticTo(w, tabH, w, tabH + r)
                    lineTo(w, h - r)
                    quadraticTo(w, h, w - r, h)
                    lineTo(r, h)
                    quadraticTo(0f, h, 0f, h - r)
                    lineTo(0f, r)
                    quadraticTo(0f, 0f, r, 0f)
                    close()
                }
                drawPath(backPath, color = backColor)

                // Peek of crisp white paper tucked inside the folder
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.90f),
                    topLeft = Offset(w * 0.06f, tabH * 0.85f),
                    size = Size(w * 0.88f, h * 0.22f),
                    cornerRadius = CornerRadius(12f, 12f),
                )

                // Front folder pocket with soft top-lit gradient
                val frontTop = tabH + h * 0.06f
                val frontBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(
                            red = (tint.red * 1.08f).coerceIn(0f, 1f),
                            green = (tint.green * 1.08f).coerceIn(0f, 1f),
                            blue = (tint.blue * 1.08f).coerceIn(0f, 1f),
                            alpha = 1f,
                        ),
                        tint,
                    ),
                    startY = frontTop,
                    endY = h,
                )
                drawRoundRect(
                    brush = frontBrush,
                    topLeft = Offset(0f, frontTop),
                    size = Size(w, h - frontTop),
                    cornerRadius = CornerRadius(r, r),
                )
                // Delicate top specular highlight line
                drawLine(
                    color = Color.White.copy(alpha = 0.35f),
                    start = Offset(r, frontTop + 2f),
                    end = Offset(w - r, frontTop + 2f),
                    strokeWidth = 2f,
                )
            }

            // Subtle corner options button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 6.dp),
            ) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (darkMode) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.85f)),
                ) {
                    Icon(
                        Icons.Default.MoreHoriz,
                        contentDescription = "Folder Options",
                        tint = primaryText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Color Folder") },
                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, tint = tint) },
                        onClick = {
                            menuExpanded = false
                            onColorClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Rename Folder") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRenameClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Folder") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        },
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$itemCount item${if (itemCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryText,
            )
        }
    }
}

/**
 * GoodNotes 6-style Portrait Notebook / PDF Cover Tile:
 * - Soft paper shadow + subtle left book-binding spine + live Page-1 miniature thumbnail
 * - Clean title, sync indicator, and compact "..." menu tucked cleanly underneath
 */
@Composable
private fun GoodNotesNotebookTile(
    entry: LibraryNotebookEntry,
    darkMode: Boolean,
    onOpen: () -> Unit,
    onSyncNow: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isSynced = entry.lastSyncedAtMs >= entry.updatedAtMs && entry.lastSyncedAtMs > 0L
    val interactionSource = remember { MutableInteractionSource() }
    val view = LocalView.current
    val context = LocalContext.current

    val primaryText = if (darkMode) Color.White else Color(0xFF1C1C1E)
    val secondaryText = if (darkMode) Color(0xFF98989F) else Color(0xFF6E6E73)
    val spineColor = if (entry.isPdfNotebook) Color(0xFFFF3B30) else Color(entry.coverColorArgb)

    val thumbKey = "${entry.id}_${entry.updatedAtMs}"
    var previewBitmap by remember(thumbKey) { mutableStateOf<Bitmap?>(LibraryThumbnailCache.get(thumbKey)) }

    LaunchedEffect(thumbKey) {
        if (previewBitmap == null || previewBitmap?.isRecycled == true) {
            previewBitmap = LibraryThumbnailCache.loadOrRenderPage1(context, entry.id, thumbKey)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .iosPressScale(interactionSource, pressedScale = 0.96f)
            .clickable(interactionSource = interactionSource, indication = null) {
                performIosTick(view)
                onOpen()
            },
    ) {
        // Portrait Notebook Cover with Soft Paper Shadow + Subtle Spine
        val coverShape = SquircleShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .height(206.dp)
                .shadow(
                    elevation = if (darkMode) 10.dp else 8.dp,
                    shape = coverShape,
                    ambientColor = Color.Black.copy(alpha = if (darkMode) 0.55f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (darkMode) 0.65f else 0.18f),
                )
                .clip(coverShape)
                .background(Color.White)
                .border(
                    width = 0.5.dp,
                    color = if (darkMode) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                    shape = coverShape,
                ),
        ) {
            val bmp = previewBitmap?.takeIf { !it.isRecycled }
            if (bmp != null) {
                val imgBmp = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = imgBmp,
                    contentDescription = "Page 1 preview of ${entry.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(Color(0xFFFAFAFC)),
                ) {
                    Icon(
                        imageVector = if (entry.isPdfNotebook) Icons.Default.PictureAsPdf else Icons.Default.Description,
                        contentDescription = null,
                        tint = spineColor.copy(alpha = 0.55f),
                        modifier = Modifier.size(40.dp),
                    )
                }
            }

            // Subtle GoodNotes Book-Binding Spine Strip on Left Edge
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(9.dp)
                    .background(spineColor.copy(alpha = 0.85f)),
            )

            // Crisp PDF Badge in Top-Right for Imported PDFs
            if (entry.isPdfNotebook) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFF3B30).copy(alpha = 0.90f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "PDF",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        // Clean Title + Sync Dot + Options Menu Below Cover
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Column(
                horizontalAlignment = Alignment.Start,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isSynced) IosColors.AccentGreenLight else Color(0xFFFF9500)),
                    )
                    Text(
                        text = if (isSynced) "Synced" else "Local",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        Icons.Default.MoreHoriz,
                        contentDescription = "Notebook Options",
                        tint = secondaryText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Sync to Drive Now") },
                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSyncNow()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Move to Folder") },
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onMove()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "Imported_PDF"
}

private object LibraryThumbnailCache {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val thumbDispatcher = Dispatchers.IO.limitedParallelism(2)
    private val cache = object : LruCache<String, Bitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)?.takeIf { !it.isRecycled }

    suspend fun loadOrRenderPage1(
        context: android.content.Context,
        notebookId: String,
        cacheKey: String,
    ): Bitmap? = withContext(thumbDispatcher) {
        get(cacheKey)?.let { return@withContext it }
        runCatching {
            val nbStore = NotebookStore(context, notebookId)
            val nbCache = PageBitmapCache(nbStore)
            try {
                val manifest = nbStore.loadManifest()
                val firstPage = manifest.pages.firstOrNull() ?: return@runCatching null
                val strokes = nbStore.loadPageStrokes(firstPage.id)
                val outW = 280
                val outH = 360
                val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)

                val bgColor = if (manifest.darkMode) AndroidColor.rgb(24, 24, 28) else AndroidColor.WHITE
                canvas.drawColor(bgColor)

                val bgThumb = nbCache.renderThumbnail(firstPage, maxEdgePx = 360)
                if (bgThumb != null && !bgThumb.isRecycled) {
                    val dst = android.graphics.Rect(0, 0, outW, outH)
                    canvas.drawBitmap(bgThumb, null, dst, null)
                } else {
                    val linePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = if (manifest.darkMode) AndroidColor.argb(45, 255, 255, 255) else AndroidColor.argb(42, 30, 64, 175)
                        strokeWidth = 1.2f
                    }
                    var y = 36f
                    while (y < outH - 14f) {
                        canvas.drawLine(16f, y, outW - 14f, y, linePaint)
                        y += 22f
                    }
                }

                if (strokes.isNotEmpty()) {
                    val srcW = if (firstPage.coordWidth > 100f) firstPage.coordWidth else 1600f
                    val srcH = if (firstPage.coordHeight > 100f) firstPage.coordHeight else 2000f
                    val sx = outW / srcW
                    val sy = outH / srcH
                    val scale = kotlin.math.min(sx, sy)
                    val m = AndroidMatrix().apply { setScale(scale, scale) }
                    val renderer = CanvasStrokeRenderer.create()
                    strokes.take(120).forEach { st ->
                        val adapted = SmartColorInverter.adaptStrokeForTheme(st, manifest.darkMode)
                        runCatching { renderer.draw(canvas, adapted, m) }
                    }
                }

                cache.put(cacheKey, bmp)
                bmp
            } finally {
                nbCache.closeAll()
            }
        }.getOrNull()
    }
}
