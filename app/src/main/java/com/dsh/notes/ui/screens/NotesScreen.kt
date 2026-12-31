package com.dsh.notes.ui.screens

import com.dsh.notes.ui.theme.AppInnerShape
import com.dsh.notes.ui.theme.AppPillShape
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dsh.notes.R
import com.dsh.notes.data.Folder
import com.dsh.notes.data.Note
import com.dsh.notes.data.NotesViewMode
import com.dsh.notes.data.ThemeMode
import com.dsh.notes.ui.FolderFilter
import com.dsh.notes.ui.NoteCraftViewModelFactory
import com.dsh.notes.ui.NotesViewModel
import com.dsh.notes.ui.components.NoteCard
import com.dsh.notes.ui.components.ActivityBars
import com.dsh.notes.ui.components.SwipeAction
import com.dsh.notes.ui.components.SwipeActionRow
import com.dsh.notes.ui.components.ThemeToggleButton
import com.dsh.notes.util.NoteSharing

/**
 * 笔记列表。
 *
 * 搜索是「边打边筛」而不是打完再按回车：本地 SQLite 的 LIKE 查询在几千条量级
 * 完全跟得上打字速度，即时反馈比省那点 CPU 更值。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    viewModelFactory: NoteCraftViewModelFactory,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onOpenNote: (Long) -> Unit,
    /** 打开大肥鱼问答页。只从这里（导入音频上方的机器人球）能进 */
    onOpenFish: () -> Unit,
    sharedAudioUris: List<Uri> = emptyList(),
    onSharedAudioConsumed: () -> Unit = {},
    /** 浮起来的底部导航栏挡住的高度，按钮要抬到它上面 */
    bottomInset: Dp = 0.dp
) {
    val viewModel: NotesViewModel = viewModel(factory = viewModelFactory)
    val allNotes by viewModel.visibleNotes.collectAsStateWithLifecycle()
    /** 搜索后、但没按文件夹筛的列表：文件夹视图要拿它统计每个文件夹有几条 */
    val unfilteredNotes by viewModel.notes.collectAsStateWithLifecycle()
    val keyword by viewModel.keyword.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val queueState by viewModel.queueState.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val folderFilter by viewModel.folderFilter.collectAsStateWithLifecycle()
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()

    val notes = allNotes
    val context = LocalContext.current
    val insideFolder = viewMode != NotesViewMode.FOLDERS
    val currentFolderTitle = when (val filter = folderFilter) {
        is FolderFilter.In -> folders.firstOrNull { it.id == filter.id }?.name ?: "文件夹"
        is FolderFilter.Unfiled -> "未分类"
        is FolderFilter.All -> "我的笔记"
    }

    // 大肥鱼 / 导入音频入口：往下翻时收起，往上翻时展开
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val folderGridState = rememberLazyGridState()
    var fabExpanded by rememberSaveable { mutableStateOf(true) }

    // ---- 多选 ----
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    // 同一时刻只允许一行滑开
    var openRowId by remember { mutableStateOf<Long?>(null) }
    var moveTargetIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Note?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Note?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<Folder?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }

    fun exitSelection() {
        selectionMode = false
        selected = emptySet()
    }

    // 选择模式下按返回键 = 退出选择，而不是退出笔记页
    BackHandler(enabled = selectionMode) { exitSelection() }

    // 文件夹里面按系统返回键 = 回到文件夹总览（和左上角返回键一致）
    BackHandler(enabled = !selectionMode && insideFolder) { viewModel.backToFolders() }

    // 滚动方向决定底部入口显隐：内容向下滚动（手指上推）收起，向上滚动（手指下拉）展开
    LaunchedEffect(viewMode) {
        fabExpanded = true
        val positions = when (viewMode) {
            NotesViewMode.LIST -> snapshotFlow {
                listState.firstVisibleItemIndex * 100_000 + listState.firstVisibleItemScrollOffset
            }
            NotesViewMode.GRID -> snapshotFlow {
                gridState.firstVisibleItemIndex * 100_000 + gridState.firstVisibleItemScrollOffset
            }
            NotesViewMode.FOLDERS -> snapshotFlow {
                folderGridState.firstVisibleItemIndex * 100_000 +
                    folderGridState.firstVisibleItemScrollOffset
            }
        }
        var previous = -1
        positions.collect { position ->
            if (previous >= 0) {
                val delta = position - previous
                if (delta > 24) {
                    fabExpanded = false
                } else if (delta < -24) {
                    fabExpanded = true
                }
            }
            previous = position
        }
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    // 从系统「分享音频」进来时自动导入
    LaunchedEffect(sharedAudioUris) {
        if (sharedAudioUris.isNotEmpty()) {
            sharedAudioUris.forEach { uri -> viewModel.importAudio(uri) }
            onSharedAudioConsumed()
        }
    }

    // 导入完成并且产出了笔记时，直接跳进详情页
    LaunchedEffect(importState.noteId, importState.running) {
        if (!importState.running && importState.noteId > 0L && importState.error == null) {
            val target = importState.noteId
            viewModel.clearImportState()
            onOpenNote(target)
        }
    }

    val pickAudio = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importAudio(it) }
    }

    val pickMarkdownFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importMarkdownFile(it) }
    }

    val pickMarkdownTree = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { viewModel.importMarkdownTree(it) }
    }

    var showImportMenu by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = { Text("已选 ${selected.size} 条") },
                    navigationIcon = {
                        IconButton(onClick = { exitSelection() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "取消选择")
                        }
                    },
                    actions = {
                        // 保存（按各自文件夹分目录）
                        IconButton(
                            onClick = {
                                val ids = selected.toList()
                                exitSelection()
                                viewModel.exportMany(ids)
                            },
                            enabled = selected.isNotEmpty()
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = "保存为 Markdown")
                        }
                        IconButton(
                            onClick = {
                                moveTargetIds = selected.toList()
                            },
                            enabled = selected.isNotEmpty()
                        ) {
                            Icon(Icons.Outlined.DriveFileMove, contentDescription = "移到文件夹")
                        }
                        IconButton(
                            onClick = {
                                val ids = selected.toList()
                                // 合并会新建一条笔记，选完就退出多选，避免误操作
                                exitSelection()
                                viewModel.mergeNotes(ids) { newId -> onOpenNote(newId) }
                            },
                            enabled = selected.size >= 2 && mergeState == null
                        ) {
                            Icon(Icons.Outlined.MergeType, contentDescription = "合并整理")
                        }
                        IconButton(
                            onClick = { showBulkDeleteDialog = true },
                            enabled = selected.isNotEmpty()
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "删除所选")
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text(if (insideFolder) currentFolderTitle else "我的笔记") },
                    navigationIcon = {
                        if (insideFolder) {
                            IconButton(onClick = viewModel::backToFolders) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "返回文件夹"
                                )
                            }
                        }
                    },
                    actions = {
                        // 文件夹总览里不切列表 / 大图标；进入文件夹后这个按钮在两套布局间切换
                        if (insideFolder) {
                            IconButton(onClick = viewModel::toggleContentLayout) {
                                Icon(
                                    imageVector = if (viewMode == NotesViewMode.GRID) {
                                        Icons.Outlined.GridView
                                    } else {
                                        Icons.Outlined.ViewList
                                    },
                                    contentDescription = if (viewMode == NotesViewMode.GRID) {
                                        "显示方式：大图标式（点击切换为列表式）"
                                    } else {
                                        "显示方式：列表式（点击切换为大图标式）"
                                    }
                                )
                            }
                        }
                        ThemeToggleButton(themeMode = themeMode, onToggle = onToggleTheme)
                        Box {
                            IconButton(onClick = { showImportMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "导入 Markdown")
                            }
                            DropdownMenu(
                                expanded = showImportMenu,
                                onDismissRequest = { showImportMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("导入 Markdown 文件") },
                                    onClick = {
                                        showImportMenu = false
                                        pickMarkdownFile.launch(arrayOf("*/*"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("导入 Markdown 文件夹") },
                                    onClick = {
                                        showImportMenu = false
                                        pickMarkdownTree.launch(null)
                                    }
                                )
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode) {
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = fadeIn(tween(180)) + scaleIn(
                        animationSpec = tween(220),
                        initialScale = 0.85f,
                        transformOrigin = TransformOrigin(1f, 1f)
                    ),
                    exit = fadeOut(tween(140)) + scaleOut(
                        animationSpec = tween(180),
                        targetScale = 0.85f,
                        transformOrigin = TransformOrigin(1f, 1f)
                    ),
                    modifier = Modifier.padding(bottom = bottomInset)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 大肥鱼入口：导入音频上方的一个小圆球
                        SmallFloatingActionButton(
                            onClick = onOpenFish,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fish_robot),
                                contentDescription = "大肥鱼",
                                tint = androidx.compose.ui.graphics.Color.Unspecified,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        ExtendedFloatingActionButton(
                            onClick = { pickAudio.launch(arrayOf("audio/*")) },
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("导入音频") }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = keyword,
                onValueChange = viewModel::search,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("搜索标题或内容") },
                shape = AppPillShape,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (keyword.isNotEmpty()) {
                        IconButton(onClick = { viewModel.search("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true
            )

            // 文件夹视图里不需要筛选条（那一页本身就是文件夹列表）
            if (viewMode != NotesViewMode.FOLDERS) {
                FolderBar(
                    folders = folders,
                    filter = folderFilter,
                    onSelect = viewModel::selectFolder,
                    onNewFolder = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    },
                    onRequestDelete = { deleteFolderTarget = it }
                )
            }

            mergeState?.let { text ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActivityBars()
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (importState.running || importState.error != null) {
                ImportBanner(
                    running = importState.running,
                    fileName = importState.fileName,
                    message = importState.message,
                    error = importState.error,
                    onDismiss = viewModel::clearImportState
                )
            }

            when (viewMode) {
                NotesViewMode.LIST -> if (notes.isEmpty()) {
                    EmptyNotes(hasKeyword = keyword.isNotBlank())
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = notes, key = { it.id }) { note ->
                            val isOpen = openRowId == note.id
                            SwipeActionRow(
                                actions = swipeActionsFor(
                                    note = note,
                                    context = context,
                                    requestMove = { moveTargetIds = listOf(note.id) },
                                    requestRename = {
                                        renameDraft = note.title
                                        renameTarget = note
                                    },
                                    requestExport = { viewModel.exportMarkdown(note) },
                                    requestDelete = { deleteTarget = note },
                                    onError = viewModel::notify
                                ),
                                expanded = isOpen,
                                onExpandedChange = { openRowId = if (it) note.id else null }
                            ) {
                                NoteCard(
                                    note = note,
                                    onClick = {
                                        when {
                                            // 划开的状态下点卡片先收起来，避免误进详情
                                            isOpen -> openRowId = null
                                            selectionMode -> {
                                                selected = if (note.id in selected) {
                                                    selected - note.id
                                                } else {
                                                    selected + note.id
                                                }
                                            }

                                            else -> onOpenNote(note.id)
                                        }
                                    },
                                    modifier = Modifier.animateItem(),
                                    queued = note.id == queueState.currentNoteId ||
                                        note.id in queueState.waitingIds,
                                    selectionMode = selectionMode,
                                    selected = note.id in selected,
                                    onLongClick = {
                                        if (!selectionMode) {
                                            selectionMode = true
                                            selected = setOf(note.id)
                                        }
                                    }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(104.dp)) }
                    }
                }

                NotesViewMode.GRID -> if (notes.isEmpty()) {
                    EmptyNotes(hasKeyword = keyword.isNotBlank())
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = notes, key = { it.id }) { note ->
                            NoteTile(
                                note = note,
                                selectionMode = selectionMode,
                                selected = note.id in selected,
                                queued = note.id == queueState.currentNoteId ||
                                    note.id in queueState.waitingIds,
                                onClick = {
                                    if (selectionMode) {
                                        selected = if (note.id in selected) {
                                            selected - note.id
                                        } else {
                                            selected + note.id
                                        }
                                    } else {
                                        onOpenNote(note.id)
                                    }
                                },
                                onLongClick = {
                                    if (!selectionMode) {
                                        selectionMode = true
                                        selected = setOf(note.id)
                                    }
                                }
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(Modifier.height(104.dp))
                        }
                    }
                }

                NotesViewMode.FOLDERS -> {
                    val unfiledCount = unfilteredNotes.count { it.folderId == null }
                    LazyVerticalGrid(
                        state = folderGridState,
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FolderTile(
                                title = "未分类",
                                count = unfiledCount,
                                icon = Icons.Outlined.Inbox,
                                onClick = {
                                    viewModel.enterFolder(FolderFilter.Unfiled)
                                }
                            )
                        }
                        items(items = folders, key = { it.id }) { folder ->
                            FolderTile(
                                title = folder.name,
                                count = unfilteredNotes.count { it.folderId == folder.id },
                                icon = Icons.Outlined.Folder,
                                onClick = {
                                    viewModel.enterFolder(FolderFilter.In(folder.id))
                                },
                                onLongClick = { deleteFolderTarget = folder }
                            )
                        }
                        item {
                            FolderTile(
                                title = "新建文件夹",
                                count = -1,
                                icon = Icons.Outlined.Add,
                                onClick = {
                                    newFolderName = ""
                                    showNewFolderDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // 新建文件夹
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("新建文件夹") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("文件夹名") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFolder(newFolderName)
                        showNewFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("取消") }
            }
        )
    }

    // 移到文件夹（来自多选或单条右滑）
    if (moveTargetIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { moveTargetIds = emptyList() },
            title = {
                Text(
                    if (moveTargetIds.size == 1) "把这条笔记移到…" else "把 ${moveTargetIds.size} 条笔记移到…"
                )
            },
            text = {
                Column {
                    FolderPickRow("未分类") {
                        viewModel.moveToFolder(moveTargetIds, null)
                        moveTargetIds = emptyList()
                        exitSelection()
                    }
                    folders.forEach { folder ->
                        FolderPickRow(folder.name) {
                            viewModel.moveToFolder(moveTargetIds, folder.id)
                            moveTargetIds = emptyList()
                            exitSelection()
                        }
                    }
                    if (folders.isEmpty()) {
                        Text(
                            text = "还没有文件夹，先在上面点「新建」建一个。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTargetIds = emptyList() }) { Text("取消") }
            }
        )
    }

    // 删除文件夹（长按 chip / 长按文件夹视图里的格子）
    deleteFolderTarget?.let { folder ->
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text("删除文件夹「${folder.name}」？") },
            text = { Text("里面的笔记不会被删除，只会回到「未分类」。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteFolder(folder.id)
                    deleteFolderTarget = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteFolderTarget = null }) { Text("取消") }
            }
        )
    }

    // 多选批量删除确认
    if (showBulkDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = { Text("删除所选的 ${selected.size} 条笔记？") },
            text = { Text("笔记与录音都会被删除，不能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selected.toList()
                    showBulkDeleteDialog = false
                    exitSelection()
                    viewModel.deleteMany(ids)
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteDialog = false }) { Text("取消") }
            }
        )
    }

    // 改名
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名标题") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("标题") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(target, renameDraft)
                    renameTarget = null
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("取消") }
            }
        )
    }

    // 删除确认
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除这条笔记？") },
            text = { Text("笔记与录音都会被删除，不能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target)
                    deleteTarget = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

/** 右滑露出的五个操作。标签都压到两个字，五个刚好排得下 */
@Composable
private fun swipeActionsFor(
    note: Note,
    context: android.content.Context,
    requestMove: () -> Unit,
    requestRename: () -> Unit,
    requestExport: () -> Unit,
    requestDelete: () -> Unit,
    onError: (String) -> Unit
): List<SwipeAction> = listOf(
    SwipeAction(
        label = "分类",
        icon = Icons.Outlined.Folder,
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = requestMove
    ),
    SwipeAction(
        label = "改名",
        icon = Icons.Outlined.DriveFileRenameOutline,
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = requestRename
    ),
    SwipeAction(
        label = "保存",
        icon = Icons.Outlined.Save,
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = requestExport
    ),
    SwipeAction(
        label = "分享",
        icon = Icons.Outlined.Share,
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = { NoteSharing.shareAsFile(context, note)?.let(onError) }
    ),
    SwipeAction(
        label = "删除",
        icon = Icons.Outlined.Delete,
        container = MaterialTheme.colorScheme.errorContainer,
        content = MaterialTheme.colorScheme.onErrorContainer,
        onClick = requestDelete
    )
)

/** 文件夹筛选条：全部 / 新建 / 未分类 / 各文件夹。长按某个文件夹可以删除它 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderBar(
    folders: List<com.dsh.notes.data.Folder>,
    filter: FolderFilter,
    onSelect: (FolderFilter) -> Unit,
    onNewFolder: () -> Unit,
    onRequestDelete: (com.dsh.notes.data.Folder) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FolderChip(
                label = "全部",
                selected = filter is FolderFilter.All,
                onClick = { onSelect(FolderFilter.All) }
            )
        }
        // 「新建」放在未分类前面：新建是主动作，先够得着
        item {
            FolderChip(
                label = "新建",
                selected = false,
                onClick = onNewFolder,
                leadingIcon = Icons.Outlined.Add
            )
        }
        item {
            FolderChip(
                label = "未分类",
                selected = filter is FolderFilter.Unfiled,
                onClick = { onSelect(FolderFilter.Unfiled) }
            )
        }
        items(items = folders, key = { it.id }) { folder ->
            // 删除不在默认位置放叉：长按这个 chip 才弹删除确认，避免误触。
            // 注意不能拿 FilterChip 外面再包一层 combinedClickable ——
            // FilterChip 自带 clickable，会把指针事件吃掉，长按永远不触发。
            FolderChip(
                label = folder.name,
                selected = filter is FolderFilter.In && filter.id == folder.id,
                onClick = { onSelect(FolderFilter.In(folder.id)) },
                onLongClick = { onRequestDelete(folder) }
            )
        }
    }
}

/** 文件夹 chip：外观照 FilterChip 做，但自己接管手势，好支持长按删除 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        modifier = Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = { onLongClick?.invoke() }
        ),
        shape = AppPillShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            androidx.compose.ui.graphics.Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) {
                androidx.compose.ui.graphics.Color.Transparent
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(4.dp))
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** 图标式的一格：大图标是标题首字，下面一行标题 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteTile(
    note: Note,
    selectionMode: Boolean,
    selected: Boolean,
    queued: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    // 格子底色统一用中性表面：同一屏里不再按 id 轮换四种容器色
    val bg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            shape = AppInnerShape,
            colors = CardDefaults.cardColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    bg
                }
            )
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = note.title.firstOrNull()?.toString() ?: "·",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (selectionMode) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onClick() },
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
                if (queued) {
                    Text(
                        text = "排队中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                    )
                }
            }
        }
        Text(
            text = note.title.ifBlank { "未命名笔记" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
        )
    }
}

/** 文件夹视图里的一格：图标 + 名字 + 条数；长按可删 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTile(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = { onLongClick?.invoke() }),
        shape = AppInnerShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (count >= 0) {
                    Text(
                        text = "$count 条笔记",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderPickRow(name: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(name)
    }
}

@Composable
private fun ImportBanner(
    running: Boolean,
    fileName: String,
    message: String,
    error: String?,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (error != null) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            }
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (running) {
                    ActivityBars(color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.size(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            error != null -> "导入失败"
                            else -> "正在导入 ${fileName.take(28)}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (error != null) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                    Text(
                        text = error ?: message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (error != null) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }
                if (!running) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Clear, contentDescription = "关闭")
                    }
                }
            }
            if (running) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyNotes(hasKeyword: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = if (hasKeyword) Icons.Outlined.Search else Icons.Outlined.UploadFile,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (hasKeyword) "没有匹配的笔记" else "还没有笔记",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (hasKeyword) {
                    "换个关键词试试"
                } else {
                    "去「录音」页录一段，或者点右下角导入一个音频文件"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
