package com.dsh.notes.ui.screens

import com.dsh.notes.ui.theme.AppPillShape
import com.dsh.notes.ui.theme.AppInnerShape
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.res.painterResource
import com.dsh.notes.R
import com.dsh.notes.ui.FishReference
import com.dsh.notes.ui.screens.FishAiScreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dsh.notes.audio.SpeechReader
import com.dsh.notes.data.AudioSource
import com.dsh.notes.data.tags
import com.dsh.notes.pipeline.AudioFileState
import com.dsh.notes.ui.NoteCraftViewModelFactory
import com.dsh.notes.ui.NoteDetailViewModel
import com.dsh.notes.ui.Suspect
import com.dsh.notes.ui.components.KeepScreenOn
import com.dsh.notes.ui.components.StatusChip
import com.dsh.notes.ui.components.WaveformView
import com.dsh.notes.ui.markdown.MarkdownBody
import com.dsh.notes.ui.theme.tabularNumbers
import com.dsh.notes.util.NoteSharing
import com.dsh.notes.util.copyToClipboard
import com.dsh.notes.util.formatDateTime
import com.dsh.notes.util.formatDuration
import com.dsh.notes.util.formatSize
import kotlinx.coroutines.delay

/**
 * 笔记详情页：波形播放 + 正文（Markdown 渲染）+ 三种重跑操作。
 *
 * 「保存位置」在这一页可以临时改：导出时弹一次目录选择器，
 * 用户既可以选择「只这一次」，也可以勾选「设为默认」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(
    noteId: Long,
    viewModelFactory: NoteCraftViewModelFactory,
    onBack: () -> Unit,
    /** 半屏问答里点「全屏继续」时用 */
    onOpenFishFull: () -> Unit = {}
) {
    val viewModel: NoteDetailViewModel = viewModel(
        factory = viewModelFactory.forNote(noteId),
        key = "note-$noteId"
    )
    val note by viewModel.note.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val peaks by viewModel.peaks.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val exportedPath by viewModel.exportedPath.collectAsStateWithLifecycle()
    val speech by viewModel.speech.collectAsStateWithLifecycle()
    val suspects by viewModel.suspects.collectAsStateWithLifecycle()
    val checking by viewModel.checking.collectAsStateWithLifecycle()
    val askReorganize by viewModel.askReorganize.collectAsStateWithLifecycle()

    // 与大肥鱼全屏页共用同一个 ViewModel（同一个会话）
    val fishViewModel: com.dsh.notes.ui.FishAiViewModel = viewModel(factory = viewModelFactory)
    var showFishSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    // 朗读时别息屏：听长篇时屏幕老黑掉很烦
    KeepScreenOn(speech.playing)

    var editing by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var bodyDraft by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDeleteAudioDialog by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var pendingTreeUri by remember { mutableStateOf<String?>(null) }
    var showTranscript by remember { mutableStateOf(false) }

    // ---- 音频播放（状态放在页面层，组件重组不会丢） ----
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var progressRatio by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
        }
    }

    LaunchedEffect(playing, player) {
        val current = player
        if (!playing || current == null) return@LaunchedEffect
        while (playing) {
            runCatching {
                val total = current.duration
                if (total > 0) {
                    progressRatio = (current.currentPosition.toFloat() / total).coerceIn(0f, 1f)
                }
                if (!current.isPlaying) {
                    playing = false
                    progressRatio = 0f
                }
            }
            delay(200)
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(exportedPath) {
        exportedPath?.let {
            snackbar.showSnackbar("已保存到 $it")
            viewModel.clearExported()
        }
    }

    val pickDirectory = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { pendingTreeUri = it.toString() } }

    // 导出音频是「一次性动作」，不用问要不要设成默认位置，所以它单独用一个选择器
    val pickAudioDirectory = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { viewModel.exportAudioTo(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = note?.title?.ifBlank { "未命名笔记" } ?: "笔记",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val current = note ?: return@IconButton
                        if (editing) {
                            editing = false
                        } else {
                            titleDraft = current.title
                            bodyDraft = current.displayBody
                            editing = true
                        }
                    }) {
                        Icon(
                            imageVector = if (editing) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                            contentDescription = if (editing) "预览" else "编辑"
                        )
                    }
                    IconButton(onClick = {
                        val state = speech
                        when {
                            state.playing -> viewModel.pauseSpeech()
                            state.paused -> viewModel.resumeSpeech()
                            else -> viewModel.speakBody()
                        }
                    }) {
                        Icon(
                            imageVector = when {
                                speech.playing -> Icons.Outlined.PauseCircle
                                speech.paused -> Icons.Outlined.PlayCircle
                                else -> Icons.Outlined.VolumeUp
                            },
                            contentDescription = if (speech.playing) "暂停朗读" else "朗读笔记"
                        )
                    }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "更多")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        // 常用：整理 / 转写
                        DropdownMenuItem(
                            text = { Text("重新整理（用 DeepSeek）") },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                viewModel.summarize()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("重新转写音频") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                viewModel.transcribe()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("转写 + 整理全流程") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                viewModel.processAll()
                            }
                        )
                        // 常用：保存
                        DropdownMenuItem(
                            text = { Text("保存为 Markdown") },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                viewModel.exportToDefault()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("另存到其他位置…") },
                            leadingIcon = { Icon(Icons.Outlined.UploadFile, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                pickDirectory.launch(null)
                            }
                        )
                        // 不常用的收进二级，但删除必须留在外面
                        DropdownMenuItem(
                            text = { Text("更多工具") },
                            leadingIcon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showToolsDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("删除这条笔记") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            // 整篇提问：把这条笔记当成参考，起一个半屏问答
            SmallFloatingActionButton(
                onClick = {
                    // 从这条笔记进来的对话是独立的：不继承上一次的上下文
                    fishViewModel.startFreshWith(FishReference(noteIds = setOf(noteId)))
                    showFishSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fish_robot),
                    contentDescription = "问大肥鱼",
                    tint = androidx.compose.ui.graphics.Color.Unspecified,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    ) { padding ->
        val current = note
        if (current == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // ---- 朗读控制条（开始念之后才出现） ----
            if (speech.total > 0 || speech.error != null) {
                SpeechBar(
                    state = speech,
                    onPause = viewModel::pauseSpeech,
                    onResume = viewModel::resumeSpeech,
                    onStop = viewModel::stopSpeech,
                    onSpeed = viewModel::setSpeechSpeed
                )
                Spacer(Modifier.height(8.dp))
            }

            // ---- 元信息 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(status = current.status)
                Spacer(Modifier.size(8.dp))
                Text(
                    text = formatDateTime(current.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (current.audioDurationMs > 0) {
                    Text(
                        text = " · ${formatDuration(current.audioDurationMs)}",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            current.errorMessage?.takeIf { it.isNotBlank() }?.let { error ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    )
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // ---- 音频播放 ----
            if (audioState is AudioFileState.Available) {
                AudioSection(
                    filePath = current.audioPath,
                    peaks = peaks,
                    sizeBytes = (audioState as AudioFileState.Available).sizeBytes,
                    durationMs = current.audioDurationMs,
                    playing = playing,
                    progressRatio = progressRatio,
                    onToggle = {
                        val path = current.audioPath
                        if (path.isNullOrBlank()) return@AudioSection
                        if (playing) {
                            runCatching { player?.pause() }
                            playing = false
                        } else {
                            var active = player
                            if (active == null) {
                                active = runCatching {
                                    MediaPlayer().apply {
                                        setDataSource(path)
                                        prepare()
                                    }
                                }.getOrNull()
                                player = active
                            }
                            active?.let {
                                runCatching { it.start() }
                                playing = true
                            }
                        }
                    }
                )
            } else if (current.audioSource == AudioSource.RECORDED) {
                Text(
                    text = "录音文件已不在（可能被清理过），但转写文字仍然保留。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            if (progress?.isWorking == true) {
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = progress?.message.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (current.tags().isNotEmpty()) {
                TagRow(tags = current.tags())
            }

            Spacer(Modifier.height(12.dp))

            // ---- 正文 / 编辑 ----
            if (editing) {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bodyDraft,
                    onValueChange = { bodyDraft = it },
                    label = { Text("正文（Markdown）") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        viewModel.updateTitle(titleDraft.trim())
                        viewModel.updateBody(bodyDraft)
                        editing = false
                    }) { Text("保存") }
                    TextButton(onClick = { editing = false }) { Text("取消") }
                }
            } else {
                val body = current.displayBody
                if (body.isBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "这条笔记还没有内容",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "点右上角菜单里的「转写 + 整理全流程」试试",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    if (current.refinedMarkdown.isBlank() && current.transcript.isNotBlank()) {
                        Text(
                            text = "原始转写（尚未整理）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    MarkdownBody(
                        markdown = body,
                        modifier = Modifier.fillMaxWidth(),
                        onAskSelection = { text ->
                            fishViewModel.prefillInput(text)
                            showFishSheet = true
                        }
                    )
                }

                // 整理结果之外，把原始转写折叠起来备查
                if (current.refinedMarkdown.isNotBlank() && current.transcript.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { showTranscript = !showTranscript }) {
                        Icon(Icons.Outlined.Description, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(if (showTranscript) "收起原始转写" else "查看原始转写")
                    }
                    if (showTranscript) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            )
                        ) {
                            Text(
                                text = current.transcript,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }

            // 模型与引擎来源，方便回看「这条是怎么来的」
            val provenance = buildString {
                current.asrEngine?.takeIf { it.isNotBlank() }?.let { append("转写：$it") }
                current.llmModel?.takeIf { it.isNotBlank() }?.let {
                    if (isNotEmpty()) append(" · ")
                    append("整理：$it")
                }
                if (current.exportRelativePath != null) {
                    if (isNotEmpty()) append(" · ")
                    append("已导出：${current.exportRelativePath}")
                }
            }
            if (provenance.isNotBlank()) {
                Text(
                    text = provenance,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除这条笔记？") },
            text = { Text("笔记与录音都会被删除，不能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete { onBack() }
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }

    pendingTreeUri?.let { uriText ->
        AlertDialog(
            onDismissRequest = { pendingTreeUri = null },
            title = { Text("保存到选择的位置") },
            text = { Text("要不要把这个位置设为以后所有笔记的默认保存位置？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.exportTo(Uri.parse(uriText), saveAsDefault = true)
                    pendingTreeUri = null
                }) { Text("设为默认并保存") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.exportTo(Uri.parse(uriText), saveAsDefault = false)
                    pendingTreeUri = null
                }) { Text("只这一次") }
            }
        )
    }

    // ---- 二级菜单：不常用的工具 ----
    if (showToolsDialog) {
        AlertDialog(
            onDismissRequest = { showToolsDialog = false },
            title = { Text("更多工具") },
            text = {
                Column {
                    ToolRow("重拟标题", Icons.Outlined.AutoAwesome) {
                        showToolsDialog = false
                        viewModel.regenerateTitle()
                    }
                    ToolRow("复制正文", Icons.Outlined.ContentCopy) {
                        showToolsDialog = false
                        note?.let { copyToClipboard(context, "笔记", it.displayBody) }
                    }
                    ToolRow("复制摘要 + 待办", Icons.Outlined.Checklist) {
                        showToolsDialog = false
                        note?.let {
                            copyToClipboard(context, "摘要 + 待办", NoteSharing.summaryAndTodo(it))
                        }
                    }
                    ToolRow("导出音频文件…", Icons.Outlined.GraphicEq) {
                        showToolsDialog = false
                        pickAudioDirectory.launch(null)
                    }
                    ToolRow("检查疑似错误", Icons.Outlined.Spellcheck) {
                        showToolsDialog = false
                        viewModel.checkSuspects()
                    }
                    ToolRow("删除音频文件…", Icons.Outlined.GraphicEq) {
                        showToolsDialog = false
                        showDeleteAudioDialog = true
                    }
                    if (checking) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "正在检查…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showToolsDialog = false }) { Text("关闭") }
            }
        )
    }

    // ---- 可疑词逐条确认 ----
    if (suspects.isNotEmpty()) {
        SuspectsDialog(
            suspects = suspects,
            onApply = viewModel::applyCorrection,
            onKeep = viewModel::dismissSuspect,
            onClose = viewModel::clearSuspects
        )
    }

    // 半屏问答：同一个会话，可升全屏
    if (showFishSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFishSheet = false },
            sheetState = sheetState
        ) {
            Box(modifier = Modifier.fillMaxHeight(0.88f)) {
                FishAiScreen(
                    viewModel = fishViewModel,
                    onClose = { showFishSheet = false },
                    onExpand = {
                        showFishSheet = false
                        onOpenFishFull()
                    },
                    compact = true
                )
            }
        }
    }
    // 可疑词全部确认完了：问一句要不要用改过的文本重新整理
    if (askReorganize) {
        AlertDialog(
            onDismissRequest = viewModel::dismissReorganize,
            title = { Text("用新文本重新整理？") },
            text = { Text("可疑词已替换。重新整理会让正文按修正后的文字重写一遍。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissReorganize()
                    viewModel.summarize()
                }) { Text("重新整理") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissReorganize) { Text("暂不") }
            }
        )
    }

    // 删除音频二次确认
    if (showDeleteAudioDialog) {        AlertDialog(
            onDismissRequest = { showDeleteAudioDialog = false },
            title = { Text("删除音频文件？") },
            text = { Text("只删除录音，笔记正文与转写文字保留。此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAudioDialog = false
                    viewModel.deleteAudio()
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAudioDialog = false }) { Text("取消") }
            }
        )
    }
}

/** 二级菜单里的一行 */
@Composable
private fun ToolRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(label)
    }
}

/** 朗读控制条：播放/暂停、停止、调速 */
@Composable
private fun SpeechBar(
    state: com.dsh.notes.audio.SpeechReader.State,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onSpeed: (Float) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppInnerShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        state.error != null -> state.error
                        state.paused -> "已暂停"
                        state.synthesizing ->
                            "正在转语音${if (state.total > 1) " ${state.index + 1}/${state.total}" else ""}"
                        state.playing ->
                            "正在朗读${if (state.source.isNotBlank()) " · ${state.source}" else ""}"
                        else -> "朗读结束"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.error != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f)
                )
                if (state.total > 0) {
                    Text(
                        text = "${(state.index + 1).coerceAtMost(state.total)}/${state.total}",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.error != null) {
                    // 引擎没配好时给一条出路，而不是只报错
                    val ctx = LocalContext.current
                    TextButton(onClick = { SpeechReader.openEngineSettings(ctx) }) {
                        Text("去设置")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(onClick = { if (state.playing) onPause() else onResume() }) {
                    Icon(
                        imageVector = if (state.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (state.playing) "暂停" else "继续"
                    )
                }
                Spacer(Modifier.size(8.dp))
                FilledIconButton(
                    onClick = onStop,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = "停止")
                }
                Spacer(Modifier.weight(1f))
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                    FilterChip(
                        selected = kotlin.math.abs(state.speed - speed) < 0.01f,
                        onClick = { onSpeed(speed) },
                        label = { Text("${speed}x") },
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

/** 可疑词逐条确认：点候选即替换，也可以自己填，点「保留」就跳过 */
@Composable
private fun SuspectsDialog(
    suspects: List<Suspect>,
    onApply: (String, String) -> Unit,
    onKeep: (String) -> Unit,
    onClose: () -> Unit
) {
    // 每个可疑词各自的「自己填写」草稿
    var drafts by remember { mutableStateOf(mapOf<String, String>()) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("检查疑似错误") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "下面这些词在上下文里可能听错了。点候选即可替换，也可以自己填；" +
                        "候选多的话左右滑一下就能看全。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                suspects.forEach { suspect ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = suspect.word,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    if (suspect.reason.isNotBlank()) {
                        Text(
                            text = suspect.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))

                    // 候选区可横向滚动，「保留」固定在右边 —— 候选再长也挤不掉它
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(items = suspect.suggestions) { candidate ->
                                AssistChip(
                                    onClick = { onApply(suspect.word, candidate) },
                                    label = { Text(candidate) }
                                )
                            }
                            if (suspect.suggestions.isEmpty()) {
                                item {
                                    Text(
                                        text = "没有候选，可以直接在下面填写",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.size(4.dp))
                        TextButton(onClick = { onKeep(suspect.word) }) { Text("保留") }
                    }

                    // 自己填写：输入框 + 替换
                    val draft = drafts[suspect.word].orEmpty()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { drafts = drafts + (suspect.word to it) },
                            placeholder = { Text("自己填写正确的写法") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onApply(suspect.word, draft)
                                drafts = drafts - suspect.word
                            },
                            enabled = draft.isNotBlank() && draft != suspect.word
                        ) { Text("替换") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("完成") }
        }
    )
}

/**
 * 播放器 + 波形。
 *
 * 用最基础的 MediaPlayer：这里只需要「播放/暂停 + 进度」，
 * 引入 Media3/ExoPlayer 会让冷启动和体积都变大，不划算。
 */
@Composable
private fun AudioSection(
    filePath: String?,
    peaks: List<Float>,
    sizeBytes: Long,
    durationMs: Long,
    playing: Boolean,
    progressRatio: Float,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = AppInnerShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = onToggle,
                enabled = !filePath.isNullOrBlank()
            ) {
                Icon(
                    imageVector = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (playing) "暂停" else "播放"
                )
            }

            Column(modifier = Modifier.padding(start = 12.dp)) {
                WaveformView(peaks = peaks, progress = progressRatio)
                Text(
                    text = "${formatDuration(durationMs)} · ${formatSize(sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 标签行。
 *
 * 以前是普通 Row：标签一多放不下就挤压子项，最后一个 chip 被压成一条、
 * 里面的文字被迫折行，于是高度参差不齐。这里改成可换行的 FlowRow，
 * 并强制标签单行显示，所有标签高度一致。
 *
 * 标签只是标记、不可点，所以用普通表面而不是带点击反馈的 chip。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TagRow(tags: List<String>) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tags.forEach { tag ->
            Surface(
                shape = AppPillShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}
