package com.dsh.notes.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dsh.notes.audio.FloatingBallService
import com.dsh.notes.data.AppSettings
import com.dsh.notes.data.AsrEngine
import com.dsh.notes.audio.TtsModelManager
import com.dsh.notes.data.ConfigArea
import com.dsh.notes.data.LIVE_ASR_DEEPSEEK
import com.dsh.notes.data.LIVE_ASR_FOLLOW
import com.dsh.notes.data.TTS_PROVIDER_CUSTOM
import com.dsh.notes.data.TTS_PROVIDER_DEEPSEEK
import com.dsh.notes.data.DEFAULT_TTS_BASE_URL
import com.dsh.notes.data.DEFAULT_TTS_MODEL
import com.dsh.notes.data.DEFAULT_TTS_VOICE
import com.dsh.notes.data.TTS_CLOUD
import com.dsh.notes.data.TTS_LOCAL
import com.dsh.notes.data.TTS_SYSTEM
import com.dsh.notes.data.ConfigField
import com.dsh.notes.data.ConfigValidator
import com.dsh.notes.data.FloatingBallSlot
import com.dsh.notes.data.GLASS_FROSTED
import com.dsh.notes.data.GLASS_LIQUID
import com.dsh.notes.data.StorageFormat
import com.dsh.notes.data.ThemeMode
import com.dsh.notes.ui.components.UpdateDialog
import com.dsh.notes.ui.NoteCraftViewModelFactory
import com.dsh.notes.ui.SettingsViewModel
import com.dsh.notes.ui.components.ThemeToggleButton
import com.dsh.notes.ui.theme.tabularNumbers
import com.dsh.notes.ui.theme.AppCardShape
import com.dsh.notes.ui.theme.AppInnerShape
import com.dsh.notes.ui.theme.AppPillShape
import com.dsh.notes.util.WebLinks
import com.dsh.notes.util.ellipsizeMiddle
import com.dsh.notes.util.formatSize
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 设置页。
 *
 * 每个输入框都做成「失焦/点保存才写库」：DataStore 是异步的，
 * 如果每敲一个字符就写一次，光标会跳、还会出现闪回旧值。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModelFactory: NoteCraftViewModelFactory,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    /** 从录音页被拦下时带过来的区块（deepseek / asr）；平时是空串 */
    focusArea: String = "",
    onOpenPrompts: (PromptSection) -> Unit,
    onOpenAbout: () -> Unit = {}
) {
    val viewModel: SettingsViewModel = viewModel(factory = viewModelFactory)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locationLabel by viewModel.locationLabel.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val cacheUsage by viewModel.cacheUsage.collectAsStateWithLifecycle()

    var showClearCacheDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val modelProgress by viewModel.ttsModelProgress.collectAsStateWithLifecycle()
    var showMeteredConfirm by remember { mutableStateOf(false) }
    var showPricing by remember { mutableStateOf(false) }
    val updateAvailable by viewModel.updateAvailable.collectAsStateWithLifecycle()

    // ---- 悬浮球 ----
    // 权限在系统设置里授予，用户回来时必须重新读一次，所以挂在 resume 上
    var hasOverlayPermission by remember { mutableStateOf(FloatingBallService.canShow(context)) }
    // 用户是先拨开关、再去授权的：授权回来要记得把开关真正打开
    var pendingEnable by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = object : androidx.lifecycle.LifecycleEventObserver {
            override fun onStateChanged(
                source: androidx.lifecycle.LifecycleOwner,
                event: androidx.lifecycle.Lifecycle.Event
            ) {
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    val granted = FloatingBallService.canShow(context)
                    hasOverlayPermission = granted
                    if (granted && pendingEnable) {
                        pendingEnable = false
                        viewModel.setFloatingBallEnabled(true)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestOverlayPermission() {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    // 相册选图回来要知道是给哪个状态选的
    var pendingIconSlot by remember { mutableStateOf(FloatingBallSlot.IDLE) }
    val pickBubbleIcon = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.setFloatingBallIcon(pendingIconSlot, it) }
    }

    // 配置体检：哪个框有问题就标红并说明原因。用的是和录音页同一份判定，
    // 所以用户改好一个字段，红标立刻消失，不会两边说法不一致。
    val problems = remember(settings, viewModel.localEngineAvailable) {
        ConfigValidator.validate(settings, localEngineUsable = viewModel.localEngineAvailable)
    }
    val problemsByField = remember(problems) { problems.associateBy { it.field } }

    fun fieldError(field: ConfigField): String? = problemsByField[field]?.message

    /*
     * 自动滚到出问题的那一节。
     *
     * 位置只在第一次布局时记一次（那时滚动量还是 0）：用「目标的顶 - 滚动容器的顶」
     * 得到它在内容里的偏移。之后滚动时这两个值会一起变，差值不变，所以不必反复更新。
     */
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var contentTop by remember { mutableStateOf(-1f) }
    var serviceTop by remember { mutableStateOf(-1f) }

    /** 当前选中哪个服务胶囊；页面内状态，随页面生命周期保存和恢复 */
    var serviceTabKey by rememberSaveable { mutableStateOf(ServiceTab.NOTES.name) }
    val serviceTab = runCatching { ServiceTab.valueOf(serviceTabKey) }
        .getOrDefault(ServiceTab.NOTES)

    /** 各胶囊里尚未提交的草稿：切走时按 key 留着，回来原样恢复，但不写盘 */
    val draftHolder = rememberSaveableStateHolder()

    /** 出问题的输入框在内容里的位置；拿它把用户直接送到那个框前面 */
    val fieldTops = remember { mutableStateMapOf<ConfigField, Float>() }

    fun anchor(field: ConfigField): Modifier = Modifier.onGloballyPositioned {
        if (!fieldTops.containsKey(field)) fieldTops[field] = it.positionInRoot().y
    }

    // 从录音页带过来的是哪一块，就先把对应胶囊打开
    LaunchedEffect(focusArea) {
        fieldTops.clear()
        when (focusArea) {
            ConfigArea.DEEPSEEK.routeKey -> serviceTabKey = ServiceTab.NOTES.name
            ConfigArea.ASR.routeKey -> serviceTabKey = ServiceTab.ASR.name
        }
    }

    var focusHandled by remember { mutableStateOf(false) }
    LaunchedEffect(focusArea) { focusHandled = false }

    LaunchedEffect(focusArea, serviceTab, contentTop, serviceTop, fieldTops.size) {
        if (focusArea.isBlank() || focusHandled || contentTop < 0f) return@LaunchedEffect
        val area = ConfigArea.entries.firstOrNull { it.routeKey == focusArea } ?: return@LaunchedEffect
        // 优先滚到具体出错的框；那一块没有可定位的框（比如引擎不可用）就滚到服务配置区
        val target = problems.firstOrNull { it.area == area }?.let { fieldTops[it.field] }
            ?: serviceTop
        if (target < 0f) return@LaunchedEffect
        focusHandled = true
        // 往上留一点余量，免得目标正好贴着标题栏
        val offset = (target - contentTop - 12f).coerceAtLeast(0f)
        scope.launch { scrollState.animateScrollTo(offset.toInt()) }
    }

    // 进设置页就把占用算一遍，让用户点之前心里有数
    LaunchedEffect(Unit) { viewModel.refreshCacheUsage() }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val pickDirectory = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(viewModel::onDirectoryPicked) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                actions = { ThemeToggleButton(themeMode = themeMode, onToggle = onToggleTheme) }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .onGloballyPositioned { if (contentTop < 0f) contentTop = it.positionInRoot().y }
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // ================= 服务配置 =================
            SettingsSection(
                icon = Icons.Outlined.Tune,
                title = "服务配置",
                subtitle = "笔记整理、音频转写、AI 问答、语音朗读",
                modifier = Modifier.onGloballyPositioned {
                    if (serviceTop < 0f) serviceTop = it.positionInRoot().y
                }
            ) {
                // 四个胶囊：小屏或字体放大时横向滚动，不会截断、不会挤出屏幕
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ServiceTab.entries.forEach { tab ->
                        FilterChip(
                            selected = serviceTab == tab,
                            onClick = { serviceTabKey = tab.name },
                            label = { Text(tab.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                /*
                 * 同一时刻只组合当前胶囊的内容。
                 * 切走时整块离开组合，未提交的草稿靠 SaveableStateProvider 按 key 留着，
                 * 切回来原样恢复 —— 恢复的是草稿，不是自动写盘。
                 */
                draftHolder.SaveableStateProvider(serviceTab.name) {
                    when (serviceTab) {
                        ServiceTab.NOTES -> {
                            CommittedTextField(
                                label = "API Key",
                                initial = settings.deepseekApiKey,
                                placeholder = "sk-…",
                                secret = true,
                                supporting = "只存在本机，用 Android Keystore 加密（${viewModel.describeKey(settings.deepseekApiKey)}）",
                                error = fieldError(ConfigField.DEEPSEEK_KEY),
                                modifier = anchor(ConfigField.DEEPSEEK_KEY),
                                onCommit = viewModel::setDeepseekApiKey
                            )
                            OutlinedButton(
                                onClick = { WebLinks.open(context, WebLinks.DEEPSEEK_API_KEYS) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text("去 DeepSeek 申请 API Key")
                            }
                            CommittedTextField(
                                label = "BaseURL",
                                initial = settings.deepseekBaseUrl,
                                placeholder = AppSettings.DEFAULT_DEEPSEEK_BASE_URL,
                                supporting = "官方就是 https://api.deepseek.com；填别的 OpenAI 兼容地址也能用",
                                error = fieldError(ConfigField.DEEPSEEK_BASE_URL),
                                modifier = anchor(ConfigField.DEEPSEEK_BASE_URL),
                                onCommit = viewModel::setDeepseekBaseUrl
                            )
                            CommittedTextField(
                                label = "模型",
                                initial = settings.deepseekModel,
                                placeholder = AppSettings.DEFAULT_DEEPSEEK_MODEL,
                                supporting = "deepseek-chat（通用）或 deepseek-reasoner（更强但更慢更贵）",
                                error = fieldError(ConfigField.DEEPSEEK_MODEL),
                                modifier = anchor(ConfigField.DEEPSEEK_MODEL),
                                onCommit = viewModel::setDeepseekModel
                            )

                            TemperatureRow(
                                value = settings.temperature,
                                onChange = viewModel::setTemperature
                            )

                            OutlinedButton(
                                onClick = { onOpenPrompts(PromptSection.NOTES) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text("自定义提示词与模板库")
                            }
                        }

                        ServiceTab.ASR -> {
                            Text(
                                text = "转写方式",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = anchor(ConfigField.ASR_ENGINE)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = settings.asrEngine == AsrEngine.CLOUD,
                                    onClick = { viewModel.setAsrEngine(AsrEngine.CLOUD) },
                                    label = { Text("云端 API（推荐）") }
                                )
                                FilterChip(
                                    selected = settings.asrEngine == AsrEngine.LOCAL,
                                    onClick = { viewModel.setAsrEngine(AsrEngine.LOCAL) },
                                    label = { Text("系统离线识别") }
                                )
                            }
                            // 引擎本身没有输入框：问题直接写在这排胶囊下面，别让用户到处找
                            fieldError(ConfigField.ASR_ENGINE)?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (settings.asrEngine == AsrEngine.LOCAL) {
                                InfoCard(
                                    text = buildString {
                                        appendLine("当前设备：${viewModel.localEngineLabel}")
                                        appendLine()
                                        if (viewModel.localEngineAvailable) {
                                            appendLine("· 识别在设备上完成，这一段音频不上传，不花钱。")
                                            appendLine("· 录音文件照常保存；但离线识别读不了这个文件，录完需要你对着手机再讲一遍。")
                                            appendLine("· 不能做「实时上屏」：识别要独占麦克风。")
                                            append("· 长句和方言的效果不如云端模型。")
                                        } else {
                                            append("这台设备没有可用的系统语音识别服务，请改用云端 API。")
                                        }
                                    }
                                )
                            } else {
                                CommittedTextField(
                                    label = "转写 API Key",
                                    initial = settings.asrApiKey,
                                    placeholder = "sk-…",
                                    secret = true,
                                    supporting = "硅基流动 / OpenAI / Groq 的 Key 都填这里（${viewModel.describeKey(settings.asrApiKey)}）",
                                    error = fieldError(ConfigField.ASR_KEY),
                                    modifier = anchor(ConfigField.ASR_KEY),
                                    onCommit = viewModel::setAsrApiKey
                                )
                                // 按填的 BaseURL 猜该去哪家申请；自建地址认不出来就干脆不显示，免得误导
                                WebLinks.asrKeyUrl(settings.asrBaseUrl)?.let { url ->
                                    OutlinedButton(
                                        onClick = { WebLinks.open(context, url) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text("去申请转写 API Key")
                                    }
                                }
                                CommittedTextField(
                                    label = "转写 BaseURL",
                                    initial = settings.asrBaseUrl,
                                    placeholder = AppSettings.DEFAULT_ASR_BASE_URL,
                                    supporting = "OpenAI 官方填 https://api.openai.com/v1",
                                    error = fieldError(ConfigField.ASR_BASE_URL),
                                    modifier = anchor(ConfigField.ASR_BASE_URL),
                                    onCommit = viewModel::setAsrBaseUrl
                                )
                                CommittedTextField(
                                    label = "转写模型",
                                    initial = settings.asrModel,
                                    placeholder = AppSettings.DEFAULT_ASR_MODEL,
                                    supporting = "whisper-1 / FunAudioLLM/SenseVoiceSmall 等",
                                    error = fieldError(ConfigField.ASR_MODEL),
                                    modifier = anchor(ConfigField.ASR_MODEL),
                                    onCommit = viewModel::setAsrModel
                                )
                            }

                            // 转写语言就放在这里，取代原来那个「识别语言」输入框 ——
                            // 同一个设置只在设置页出现一次，不再上下各写一套
                            Text(
                                text = "识别语言",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            val languagePreset = listOf("zh", "en", "")
                            val customLanguage = settings.cloudAsrLanguage !in languagePreset
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "中文" to "zh",
                                    "英文" to "en",
                                    "自动" to "",
                                    "其他" to "ja"
                                ).forEach { (label, code) ->
                                    FilterChip(
                                        selected = if (label == "其他") customLanguage
                                        else settings.cloudAsrLanguage == code,
                                        onClick = { viewModel.setCloudAsrLanguage(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            if (customLanguage) {
                                CommittedTextField(
                                    label = "语言代码",
                                    initial = settings.cloudAsrLanguage,
                                    placeholder = "如 ja、ko",
                                    supporting = "ISO-639-1 代码。本地离线识别仍按系统语言设置。",
                                    onCommit = viewModel::setCloudAsrLanguage
                                )
                            } else {
                                Text(
                                    text = if (settings.cloudAsrLanguage.isBlank()) {
                                        "自动：不发送语言参数，交给服务端判断。"
                                    } else {
                                        "当前发送 language=${settings.cloudAsrLanguage}。"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            SwitchRow(
                                title = "录音时实时上屏",
                                subtitle = when {
                                    !settings.liveCaptionEnabled -> "边录边出字。打开后录音会改存 WAV"
                                    settings.liveAsrProvider == LIVE_ASR_DEEPSEEK && settings.deepseekApiKey.isBlank() ->
                                        "选了 DeepSeek 识别，但还没填 DeepSeek Key"

                                    settings.liveAsrProvider != LIVE_ASR_DEEPSEEK && !settings.cloudAsrReady ->
                                        "还没配音频转写的 Key，暂时不会出字"

                                    else -> "边录边出字，每段音频会实时上传"
                                },
                                checked = settings.liveCaptionEnabled,
                                onCheckedChange = viewModel::setLiveCaption
                            )

                            if (settings.liveCaptionEnabled) {
                                ChoiceRow(
                                    title = "沿用音频转写的接口",
                                    subtitle = "用上面填的 Key、模型和地址",
                                    selected = settings.liveAsrProvider == LIVE_ASR_FOLLOW,
                                    onClick = { viewModel.setLiveAsrProvider(LIVE_ASR_FOLLOW) }
                                )
                                ChoiceRow(
                                    title = "改用 DeepSeek 识别",
                                    subtitle = if (settings.deepseekApiKey.isBlank()) {
                                        "需要先在「笔记整理」胶囊里填好 DeepSeek Key"
                                    } else {
                                        "按音频时长计费，一段两分钟以内"
                                    },
                                    selected = settings.liveAsrProvider == LIVE_ASR_DEEPSEEK,
                                    onClick = { viewModel.setLiveAsrProvider(LIVE_ASR_DEEPSEEK) }
                                )
                                SliceRow(
                                    title = "上屏切片长度：${settings.liveCaptionChunkMs / 1000} 秒",
                                    subtitle = "越短越实时，但请求次数和费用越高",
                                    value = settings.liveCaptionChunkMs.toFloat(),
                                    range = 4000f..20000f,
                                    steps = 3,
                                    onChange = { viewModel.setLiveCaptionChunk(it.toInt()) }
                                )
                            }

                            OutlinedButton(
                                onClick = { onOpenPrompts(PromptSection.ASR) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text("自定义提示词与模板库")
                            }
                        }

                        ServiceTab.FISH -> {
                            CommittedTextField(
                                label = "名字",
                                initial = settings.fishName,
                                supporting = "显示在问答页标题和每条回答前面",
                                onCommit = viewModel::setFishName
                            )
                            CommittedTextField(
                                label = "API Key",
                                initial = settings.fishApiKey,
                                placeholder = "留空 = 沿用「笔记整理」胶囊里那一套",
                                supporting = "想用别的服务商回答问题时填这里",
                                secret = true,
                                onCommit = viewModel::setFishApiKey
                            )
                            CommittedTextField(
                                label = "BaseURL",
                                initial = settings.fishBaseUrl,
                                placeholder = "留空 = 沿用「笔记整理」的地址",
                                onCommit = viewModel::setFishBaseUrl
                            )
                            CommittedTextField(
                                label = "模型",
                                initial = settings.fishModel,
                                placeholder = "留空 = 沿用「笔记整理」的模型",
                                onCommit = viewModel::setFishModel
                            )
                            Text(
                                text = "回答只基于你选中的笔记和模型自身的知识，拿不准的会直接说不知道。" +
                                    "需要查最新资料时，回答下方有「在浏览器里搜索」。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ServiceTab.TTS -> {
                            listOf(
                                Triple(TTS_SYSTEM, "系统语音", "手机自带引擎，不占空间，音色取决于机型"),
                                Triple(TTS_CLOUD, "云端语音", "需要 API Key，音色自然，按字数计费"),
                                Triple(TTS_LOCAL, "本地模型", "sherpa-onnx，完全离线，需要先下载模型")
                            ).forEach { (value, label, desc) ->
                                ChoiceRow(
                                    title = label,
                                    subtitle = desc,
                                    selected = settings.ttsEngine == value,
                                    onClick = { viewModel.setTtsEngine(value) }
                                )
                            }

                            if (settings.ttsEngine == TTS_CLOUD) {
                                Spacer(Modifier.height(8.dp))
                                ChoiceRow(
                                    title = "DeepSeek 语音合成",
                                    subtitle = if (settings.deepseekApiKey.isBlank()) {
                                        "用「笔记整理」胶囊里那把 Key，还没填"
                                    } else {
                                        "海星 / 暗潮两个音色，按字符计费"
                                    },
                                    selected = settings.ttsProvider == TTS_PROVIDER_DEEPSEEK,
                                    onClick = { viewModel.setTtsProvider(TTS_PROVIDER_DEEPSEEK) }
                                )
                                if (settings.ttsProvider == TTS_PROVIDER_DEEPSEEK) {
                                    Text(
                                        text = "音色",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            "stella" to "海星",
                                            "tide" to "暗潮"
                                        ).forEach { (id, label) ->
                                            FilterChip(
                                                selected = settings.ttsVoice == id,
                                                onClick = { viewModel.setTtsVoice(id) },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                    Text(
                                        text = "DeepSeek 不支持调节语速，朗读栏里的滑块对它不起作用。",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ChoiceRow(
                                    title = "自己填接口",
                                    subtitle = "任何 OpenAI 兼容的语音合成服务",
                                    selected = settings.ttsProvider == TTS_PROVIDER_CUSTOM,
                                    onClick = { viewModel.setTtsProvider(TTS_PROVIDER_CUSTOM) }
                                )
                            }

                            if (settings.ttsEngine == TTS_CLOUD && settings.ttsProvider == TTS_PROVIDER_CUSTOM) {
                                CommittedTextField(
                                    label = "TTS BaseURL",
                                    initial = settings.ttsBaseUrl.ifBlank { DEFAULT_TTS_BASE_URL },
                                    placeholder = DEFAULT_TTS_BASE_URL,
                                    supporting = "会在这个地址后面补 /audio/speech",
                                    onCommit = viewModel::setTtsBaseUrl
                                )
                                CommittedTextField(
                                    label = "TTS API Key",
                                    initial = settings.ttsApiKey,
                                    placeholder = "sk-...",
                                    supporting = "只存在本机，用 Android Keystore 加密",
                                    onCommit = viewModel::setTtsApiKey
                                )
                                OutlinedButton(
                                    onClick = { uriHandler.openUri("https://platform.openai.com/api-keys") },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text("去申请 API Key")
                                }
                                CommittedTextField(
                                    label = "模型",
                                    initial = settings.ttsModel,
                                    placeholder = DEFAULT_TTS_MODEL,
                                    supporting = "例如 tts-1，或中转站提供的同名模型",
                                    onCommit = viewModel::setTtsModel
                                )
                                CommittedTextField(
                                    label = "音色",
                                    initial = settings.ttsVoice,
                                    placeholder = DEFAULT_TTS_VOICE,
                                    supporting = "例如 alloy、nova、shimmer",
                                    onCommit = viewModel::setTtsVoice
                                )
                            }

                            if (settings.ttsEngine == TTS_LOCAL) {
                                Spacer(Modifier.height(8.dp))
                                val installed = settings.ttsLocalModel.isNotBlank()
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "Kokoro 中英混合",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (installed) "已安装" else "约 127 MB · Apache-2.0 许可",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (modelProgress.phase == TtsModelManager.Phase.DOWNLOADING ||
                                            modelProgress.phase == TtsModelManager.Phase.VERIFYING ||
                                            modelProgress.phase == TtsModelManager.Phase.EXTRACTING
                                        ) {
                                            Spacer(Modifier.height(8.dp))
                                            LinearProgressIndicator(
                                                progress = { modelProgress.percent / 100f },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = modelProgress.message,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        if (modelProgress.phase == TtsModelManager.Phase.ERROR) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = modelProgress.message,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        Row {
                                            TextButton(
                                                onClick = {
                                                    if (viewModel.ttsDownloadIsMetered()) {
                                                        showMeteredConfirm = true
                                                    } else {
                                                        viewModel.downloadTtsModel()
                                                    }
                                                }
                                            ) {
                                                Text(if (installed) "重新下载" else "下载")
                                            }
                                            if (installed) {
                                                TextButton(onClick = { viewModel.deleteTtsModel() }) {
                                                    Text("删除模型")
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    uriHandler.openUri(
                                                        "https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models"
                                                    )
                                                }
                                            ) {
                                                Text("其他模型")
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "其他模型（VITS、Piper 等）许可各不相同，不随本应用分发，" +
                                        "请从上面的官方列表自行获取。当前网络：${viewModel.ttsNetworkLabel()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // ================= 录音与处理 =================
            SettingsSection(
                icon = Icons.Outlined.Save,
                title = "录音与处理",
                subtitle = "录完自动做什么"
            ) {
                SwitchRow(
                    title = "录完自动转写并整理",
                    subtitle = "关闭后录音只落盘，需要手动在详情页点「转写 + 整理」",
                    checked = settings.autoProcess,
                    onCheckedChange = viewModel::setAutoProcess
                )

                Text(
                    text = "录音格式",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (settings.liveCaptionEnabled) {
                        "实时上屏开着，录音存 WAV（约 1.9MB/分钟）。关掉实时上屏会自动改回 M4A。"
                    } else {
                        "实时上屏关着，录音存 M4A（约 0.24MB/分钟）。打开实时上屏会自动改成 WAV。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SwitchRow(
                    title = "云转写失败时回落离线识别",
                    subtitle = "更稳，但离线识别需要你对着手机再讲一遍",
                    checked = settings.autoFallbackToLocal,
                    onCheckedChange = viewModel::setAutoFallback
                )
                CommittedTextField(
                    label = "采样率",
                    initial = settings.sampleRate.toString(),
                    placeholder = "16000",
                    supporting = "16000 是语音识别的最佳选择，不要随便调高（文件会大三倍）",
                    onCommit = { text -> text.toIntOrNull()?.let(viewModel::setSampleRate) }
                )
            }

            // ================= Markdown 存放位置 =================
            SettingsSection(
                icon = Icons.Outlined.Folder,
                title = "Markdown 存放位置",
                subtitle = "选一个文件夹，之后导出的 .md 都放进去"
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "当前：${locationLabel.ifBlank { "未设置" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.exportTreeUri.ellipsizeMiddle(60).ifBlank { "（还没有授权任何目录）" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pickDirectory.launch(null) }) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("选择文件夹")
                    }
                    if (settings.hasExportDir) {
                        OutlinedButton(onClick = viewModel::clearExportDir) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("清除")
                        }
                    }
                }
                CommittedTextField(
                    label = "子目录名",
                    initial = settings.exportSubDir,
                    placeholder = "NoteCraft",
                    supporting = "会在你选的目录下再建这层子目录，避免文件散落",
                    onCommit = viewModel::setExportSubDir
                )
                CommittedTextField(
                    label = "文件名模板",
                    initial = settings.fileNamePattern,
                    placeholder = "{date}-{time}-{title}",
                    supporting = "可用占位符：{date} {time} {datetime} {title} {id}",
                    onCommit = viewModel::setFileNamePattern
                )
                SwitchRow(
                    title = "处理完自动导出",
                    subtitle = "每次转写整理完成后直接写入 .md，不用手动点",
                    checked = settings.autoExport,
                    onCheckedChange = viewModel::setAutoExport
                )
            }

            // ================= 悬浮球 =================
            SettingsSection(
                icon = Icons.Outlined.RadioButtonChecked,
                title = "悬浮球",
                subtitle = "在任何界面一键开始 / 暂停 / 结束录音"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "显示悬浮球",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasOverlayPermission) {
                                "轻点展开操作，拖动可以挪位置"
                            } else {
                                "需要「显示在其他应用上层」权限"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasOverlayPermission) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    Switch(
                        checked = settings.floatingBallEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !hasOverlayPermission) {
                                pendingEnable = true
                                requestOverlayPermission()
                            } else {
                                viewModel.setFloatingBallEnabled(enabled)
                            }
                        }
                    )
                }

                if (settings.floatingBallEnabled) {
                    Spacer(Modifier.height(12.dp))

                    /*
                     * 滑块用本地状态驱动，而不是直接绑 DataStore 里的值。
                     * 绑设置值的话，每一帧都要「写盘 → 读回 → 重组」，
                     * 手指已经走了滑块还在追，就是那种不跟手的感觉。
                     * 这里：拖动只改本地值 + 通知悬浮窗预览，松手才落盘。
                     */
                    var sizePreview by remember(settings.floatingBallSizeDp) {
                        mutableStateOf(settings.floatingBallSizeDp.toFloat())
                    }
                    var lastPreviewSize by remember(settings.floatingBallSizeDp) {
                        mutableStateOf(settings.floatingBallSizeDp)
                    }
                    var alphaPreview by remember(settings.floatingBallAlpha) {
                        mutableStateOf(settings.floatingBallAlpha)
                    }
                    var lastPreviewAlpha by remember(settings.floatingBallAlpha) {
                        mutableStateOf(settings.floatingBallAlpha)
                    }

                    // 大小
                    Text(
                        text = "大小：${sizePreview.roundToInt()} dp",
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = sizePreview,
                        onValueChange = { value ->
                            sizePreview = value
                            val rounded = value.roundToInt()
                            if (rounded != lastPreviewSize) {
                                lastPreviewSize = rounded
                                viewModel.previewFloatingBall(sizeDp = rounded)
                            }
                        },
                        onValueChangeFinished = {
                            viewModel.setFloatingBallSize(sizePreview.roundToInt())
                        },
                        valueRange = 32f..76f,
                        steps = 6
                    )

                    // 透明度
                    Text(
                        text = "不透明度：${(alphaPreview * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = alphaPreview,
                        onValueChange = { value ->
                            // 吸附到 5% 一档，避免一像素一条 IPC
                            val snapped = (value * 20).roundToInt() / 20f
                            alphaPreview = snapped
                            if (snapped != lastPreviewAlpha) {
                                lastPreviewAlpha = snapped
                                viewModel.previewFloatingBall(alpha = snapped)
                            }
                        },
                        onValueChangeFinished = {
                            viewModel.setFloatingBallAlpha(alphaPreview)
                        },
                        valueRange = 0.3f..1f
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "从相册选图案",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "用别人的图时，必须先给「闲置」选一张；「正在录音」「暂停录音」没选会自动沿用闲置那张。" +
                            "不选图时用内置纹理：录音=红底麦克风，暂停=红底右向三角，闲置=绿底麦克风。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                    )
                    val idleCustomSet = settings.floatingBallIconPath.isNotBlank()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppInnerShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                            FloatingBallSlot.entries.forEachIndexed { index, slot ->
                                val iconPath = when (slot) {
                                    FloatingBallSlot.IDLE -> settings.floatingBallIconPath
                                    FloatingBallSlot.RECORDING -> settings.floatingBallRecordingIconPath
                                    FloatingBallSlot.PAUSED -> settings.floatingBallPausedIconPath
                                }
                                val slotEnabled = slot == FloatingBallSlot.IDLE || idleCustomSet
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slot.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                iconPath.isNotBlank() -> "已选择"
                                                slot == FloatingBallSlot.IDLE ->
                                                    "未选择，使用内置绿底麦克风；自定义图案的必选基准"
                                                idleCustomSet ->
                                                    "未选择，沿用「闲置」图案"
                                                slot == FloatingBallSlot.RECORDING ->
                                                    "未选择，使用内置红底麦克风"
                                                else ->
                                                    "未选择，使用内置红底右向三角"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (iconPath.isNotBlank()) {
                                        TextButton(
                                            onClick = { viewModel.clearFloatingBallIcon(slot) }
                                        ) { Text("清除") }
                                    }
                                    TextButton(
                                        onClick = {
                                            pendingIconSlot = slot
                                            pickBubbleIcon.launch("image/*")
                                        },
                                        enabled = slotEnabled
                                    ) {
                                        Icon(
                                            Icons.Outlined.Image,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.size(4.dp))
                                        Text(if (iconPath.isBlank()) "选择" else "更换")
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "「恢复默认」会把图案、大小、不透明度一起还原。图案会被裁成圆形。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::resetFloatingBall) {
                            Text("恢复默认")
                        }
                    }
                }
            }

            if (showMeteredConfirm) {
                AlertDialog(
                    onDismissRequest = { showMeteredConfirm = false },
                    title = { Text("当前不是 Wi-Fi") },
                    text = {
                        Text(
                            "正在使用${viewModel.ttsNetworkLabel()}，下载本地朗读模型约需 127 MB 流量。" +
                                "确定要现在下载吗？"
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showMeteredConfirm = false
                            viewModel.downloadTtsModel()
                        }) { Text("继续下载") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showMeteredConfirm = false }) { Text("取消") }
                    }
                )
            }

            if (showPricing) {
                AlertDialog(
                    onDismissRequest = { showPricing = false },
                    title = { Text("价格预估") },
                    text = {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            Text(
                                "以下只列应用内置的预设接口。笔记整理和整段音频转写用的是你自己填的服务商，" +
                                    "费用按那边的账单走，这里不参与结算。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            PriceLine("DeepSeek 语音识别", "0.39 元 / 小时音频")
                            PriceLine("DeepSeek 语音合成", "1.5 元 / 万字符")
                            PriceLine("系统语音朗读", "免费")
                            PriceLine("本地 Kokoro 模型", "下载一次，之后免费")
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "计价说明：识别按音频时长，不足一秒按一秒算；合成里一个汉字算两个字符，" +
                                    "字母、数字、空格算一个。DeepSeek 目前是五折价，恢复原价后会翻倍。" +
                                    "长录音超过 55 分钟会被切成多段，转写费按总时长算，不会因为切段多收。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPricing = false }) { Text("知道了") }
                    }
                )
            }

            // ================= 视觉效果 =================
            SettingsSection(
                icon = Icons.Outlined.Science,
                title = "视觉效果",
                subtitle = ""
            ) {
                SwitchRow(
                    title = "特殊效果",
                    subtitle = "",
                    checked = settings.experimentalGlass,
                    onCheckedChange = viewModel::setExperimentalGlass
                )
                if (settings.experimentalGlass) {
                    ChoiceRow(
                        title = "类型 1",
                        subtitle = "",
                        selected = settings.glassStyle == GLASS_FROSTED,
                        onClick = { viewModel.setGlassStyle(GLASS_FROSTED) }
                    )
                    ChoiceRow(
                        title = "类型 2",
                        subtitle = "",
                        selected = settings.glassStyle == GLASS_LIQUID,
                        onClick = { viewModel.setGlassStyle(GLASS_LIQUID) }
                    )
                }
                SwitchRow(
                    title = "过渡特效",
                    subtitle = "页面切换加入淡入淡出",
                    checked = settings.experimentalMotion,
                    onCheckedChange = viewModel::setExperimentalMotion
                )
                SwitchRow(
                    title = "横划切换",
                    subtitle = "在底部导航栏上左右滑动，切换录音 / 笔记 / 设置",
                    checked = settings.experimentalSwipeTabs,
                    onCheckedChange = viewModel::setExperimentalSwipeTabs
                )
            }
            // ================= 存储与缓存 =================
            SettingsSection(
                icon = Icons.Outlined.CleaningServices,
                title = "存储与缓存",
                subtitle = "临时文件，以及已经没有笔记引用的音频"
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        UsageRow("临时文件", formatSize(cacheUsage.tempBytes))
                        Spacer(Modifier.height(8.dp))
                        UsageRow(
                            label = "无主音频",
                            value = if (cacheUsage.orphanCount == 0) {
                                "无"
                            } else {
                                "${cacheUsage.orphanCount} 个 · ${formatSize(cacheUsage.orphanBytes)}"
                            }
                        )
                    }
                }
                Text(
                    text = "「无主音频」是笔记已被删除、却没有跟着清掉的录音。" +
                        "仍被笔记引用的录音不会动 —— 那是你的数据，不是缓存。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
                )
                OutlinedButton(
                    onClick = { showClearCacheDialog = true },
                    enabled = !cacheUsage.isEmpty
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (cacheUsage.isEmpty) "没有可清除的缓存" else "清除缓存")
                }
            }

            // ================= 关于 =================
            SettingsSection(
                icon = Icons.Outlined.Info,
                title = "关于",
                subtitle = ""
            ) {
                OutlinedButton(
                    onClick = { showPricing = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Outlined.Paid,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("价格预估")
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenAbout,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("关于 NoteCraft")
                    }
                    if (updateAvailable) {
                        // 有新版本时在按钮右上角挂一个红色 NEW
                        Surface(
                            color = MaterialTheme.colorScheme.error,
                            shape = AppPillShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-6).dp)
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 底栏现在浮在内容之上，最后一项要留出它的高度，否则会被玻璃盖住
            Spacer(Modifier.height(120.dp))
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("清除缓存？") },
            text = {
                Text(
                    buildString {
                        appendLine("将要清掉：")
                        appendLine("· 临时文件 ${formatSize(cacheUsage.tempBytes)}")
                        appendLine(
                            "· 无主音频 ${cacheUsage.orphanCount} 个" +
                                "（${formatSize(cacheUsage.orphanBytes)}）"
                        )
                        appendLine()
                        append("笔记里还能播放的录音不会被删除。")
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearCacheDialog = false
                    viewModel.clearCache()
                }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = AppCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** 服务配置区顶部的四个胶囊：同一时刻只展示其中一个 */
private enum class ServiceTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    NOTES("笔记整理", Icons.Outlined.Psychology),
    ASR("音频转写", Icons.Outlined.Mic),
    FISH("AI 问答", Icons.Outlined.SmartToy),
    TTS("语音朗读", Icons.Outlined.VolumeUp)
}

/** 失焦或点「保存」才提交的文本框 */
@Composable
private fun CommittedTextField(
    label: String,
    initial: String,
    placeholder: String = "",
    supporting: String = "",
    /** 非空表示这个框当前有问题：框会标红，下面用红字说明原因 */
    error: String? = null,
    secret: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    modifier: Modifier = Modifier,
    onCommit: (String) -> Unit
) {
    // 草稿用 rememberSaveable：切走胶囊时整块离开组合，草稿要原样留着
    var text by rememberSaveable { mutableStateOf(initial) }
    var revealed by remember { mutableStateOf(false) }
    var dirty by rememberSaveable { mutableStateOf(false) }

    // 外部值变了（比如从云同步回来）就刷新；用户正在编辑时不打断
    LaunchedEffect(initial) {
        if (!dirty && initial != text) text = initial
    }

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            dirty = true
        },
        label = { Text(label) },
        placeholder = { if (placeholder.isNotBlank()) Text(placeholder) },
        shape = AppInnerShape,
        singleLine = singleLine,
        minLines = minLines,
        isError = error != null,
        visualTransformation = if (secret && !revealed) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = {
            if (secret) {
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(
                        imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (revealed) "隐藏" else "显示"
                    )
                }
            }
        },
        supportingText = if (error != null || supporting.isNotBlank()) {
            {
                Column {
                    // 颜色显式指定：isError 会把整块 supportingText 都染红，
                    // 但那行说明文字是中性提示，不该跟着变红
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (supporting.isNotBlank()) {
                        Text(
                            text = supporting,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    )

    if (dirty && text != initial) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = {
                text = initial
                dirty = false
            }) { Text("还原") }
            Button(onClick = {
                onCommit(text)
                dirty = false
            }) { Text("保存") }
        }
    }
}

@Composable
private fun UsageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** 价格行：左边名字，右边单价 */
@Composable
private fun PriceLine(name: String, price: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(name, style = MaterialTheme.typography.bodySmall)
        Text(
            text = price,
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/** 二选一的行（单选圆点）。缩进一点，视觉上挂在上面那个开关下面 */
@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SliceRow(
    title: String,
    subtitle: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    var local by remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) { local = value }

    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
            valueRange = range,
            steps = steps
        )
    }
}

@Composable
private fun TemperatureRow(value: Float, onChange: (Float) -> Unit) {
    var local by remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) { local = value }

    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = "整理温度：${"%.1f".format(local)}",
            style = MaterialTheme.typography.bodyLarge.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "越低越忠实原文，越高越会「发挥」。整理笔记建议 0.2~0.4",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
            valueRange = 0f..1f,
            steps = 9
        )
    }
}

@Composable
private fun InfoCard(text: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}
