package com.dsh.notes.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 音频转写走哪里 */
/** 录音落盘格式 */
enum class StorageFormat {
    /** m4a / AAC 32kbps，约 0.24MB/分钟。省空间，但拿不到 PCM，做不了实时上屏 */
    M4A,

    /** 16kHz 单声道 WAV，约 1.92MB/分钟。大 8 倍，但支持实时上屏与静音 */
    WAV;

    val label: String
        get() = when (this) {
            M4A -> "m4a（省空间）"
            WAV -> "WAV（支持实时上屏）"
        }

    val approximateBytesPerMinute: Long
        get() = when (this) {
            M4A -> 240_000L
            WAV -> 1_920_000L
        }
}

/** 深浅色模式。默认跟随系统，用户也可以在标题栏手动锁死一种 */
enum class ThemeMode {
    FOLLOW_SYSTEM,
    LIGHT,
    DARK;

    val label: String
        get() = when (this) {
            FOLLOW_SYSTEM -> "跟随系统"
            LIGHT -> "浅色"
            DARK -> "深色"
        }

    /** 点一下按钮轮到下一个 */
    fun next(): ThemeMode = when (this) {
        FOLLOW_SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> FOLLOW_SYSTEM
    }
}

/** 笔记页的显示方式 */
enum class NotesViewMode {
    /** 现在的列表式 */
    LIST,

    /** 图标式：大图标三四个一排，图标是标题首字 */
    GRID,

    /** 文件夹视图：先看文件夹，点进去看里面有什么 */
    FOLDERS;

    /** 点标题栏按钮轮到的下一个 */
    fun next(): NotesViewMode = when (this) {
        LIST -> GRID
        GRID -> FOLDERS
        FOLDERS -> LIST
    }

    val label: String
        get() = when (this) {
            LIST -> "列表式"
            GRID -> "图标式"
            FOLDERS -> "文件夹"
        }
}

enum class AsrEngine {
    /** 云端 OpenAI 兼容接口（Whisper / SenseVoice 等），准确率高，音频要上传 */
    CLOUD,

    /** 系统离线语音识别，音频不出手机，适合短句、网络差 */
    LOCAL;

    val label: String
        get() = when (this) {
            CLOUD -> "云端 API"
            LOCAL -> "系统离线识别"
        }
}

/** 朗读引擎 */
const val TTS_SYSTEM = "system"
const val TTS_PROVIDER_DEEPSEEK = "deepseek"
const val TTS_PROVIDER_CUSTOM = "custom"
const val LIVE_ASR_FOLLOW = "follow"
const val LIVE_ASR_DEEPSEEK = "deepseek"
const val DEEPSEEK_BASE_URL = "https://api.deepseek.com"
const val TTS_CLOUD = "cloud"
const val TTS_LOCAL = "local"

const val DEFAULT_TTS_MODEL = "tts-1"
const val DEFAULT_TTS_VOICE = "alloy"
const val DEFAULT_TTS_BASE_URL = "https://api.openai.com/v1"

/** 玻璃风格：毛玻璃（大模糊、无折射） */
const val GLASS_FROSTED = "frosted"
/** 玻璃风格：液态玻璃（折射 + 色散 + 高光） */
const val GLASS_LIQUID = "liquid"

/** 悬浮球图案槽位：闲置（c）/ 正在录音（a）/ 暂停录音（b）。a、b 没选时沿用 c。 */
enum class FloatingBallSlot {
    IDLE,
    RECORDING,
    PAUSED;

    val label: String
        get() = when (this) {
            IDLE -> "闲置（没有录音）"
            RECORDING -> "正在录音"
            PAUSED -> "暂停录音"
        }
}

/** 录音 / 转写 / 整理的全部可调项 */
data class AppSettings(
    // ---------- DeepSeek（笔记整理） ----------
    val deepseekBaseUrl: String = DEFAULT_DEEPSEEK_BASE_URL,
    val deepseekApiKey: String = "",
    val deepseekModel: String = DEFAULT_DEEPSEEK_MODEL,
    val temperature: Float = 0.3f,
    /** 整理提示词：空串表示用内置默认那套 */
    val customSystemPrompt: String = "",

    /** 用户从模板库里选的那套；为空表示没选，直接用内置默认或自定义 */
    val activePromptTemplate: String = "",

    // ---------- 音频转写 ----------
    val asrEngine: AsrEngine = AsrEngine.CLOUD,
    val asrBaseUrl: String = DEFAULT_ASR_BASE_URL,
    val asrApiKey: String = "",
    val asrModel: String = DEFAULT_ASR_MODEL,
    val localAsrLanguage: String = "zh-CN",

    /**
     * 传给转写接口的 prompt：不是给人看的指令，而是「术语表 / 上下文线索」，
     * Whisper 一类模型会用它来减少专有名词的听错率（有的服务商忽略这个参数）。
     */
    val asrPrompt: String = "",

    // ---------- 录音 ----------
    val sampleRate: Int = 16000,

    /** 落盘格式。实时上屏开着时会被强制成 WAV（切片需要 PCM） */
    val storageFormat: StorageFormat = StorageFormat.M4A,
    /** 实时上屏总开关 */
    val liveCaptionEnabled: Boolean = true,
    val liveCaptionChunkMs: Int = 8000,
    /** 录音结束后自动跑「转写 + 整理」 */
    val autoProcess: Boolean = true,
    /** 云转写失败时自动回落系统离线识别 */
    val autoFallbackToLocal: Boolean = true,

    // ---------- 导出 ----------
    val exportTreeUri: String = "",
    val exportSubDir: String = "NoteCraft",
    val autoExport: Boolean = false,
    val fileNamePattern: String = "{date}-{time}-{title}",

    // ---------- 外观 ----------
    /** 深浅色：默认跟随系统，标题栏右上角的按钮可以手动锁定 */
    val themeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,

    /** 笔记页的显示方式：默认文件夹式 */
    val notesViewMode: NotesViewMode = NotesViewMode.FOLDERS,

    // ---------- 悬浮球 ----------
    /** 是否显示悬浮球（需要「显示在其他应用上层」权限） */
    val floatingBallEnabled: Boolean = false,

    /** 悬浮球直径（dp）。相较初版整体缩到 80%，范围 32~76，默认 45 */
    val floatingBallSizeDp: Int = 45,

    /** 悬浮球不透明度 0.3 ~ 1.0 */
    val floatingBallAlpha: Float = 0.9f,

    /** 闲置状态的自定义图案；空表示用内置麦克风图标 */
    val floatingBallIconPath: String = "",

    /** 正在录音状态（a）的自定义图案；空表示沿用闲置图案 c，c 也为空时用内置红底麦克风 */
    val floatingBallRecordingIconPath: String = "",

    /** 暂停录音状态（b）的自定义图案；空表示沿用闲置图案 c，c 也为空时用内置红底右向三角 */
    val floatingBallPausedIconPath: String = "",

    /** 云端转写的语言代码：zh / en / …；留空表示不发送该参数，交给服务端判断 */
    val cloudAsrLanguage: String = "zh",

    // ---------- 实验性功能 ----------
    /** 磨砂玻璃：顶栏/底栏改成半透明 */
    val experimentalGlass: Boolean = true,

    /** 过渡动效：页面切换加淡入淡出 */
    val experimentalMotion: Boolean = true,

    /** 横滑切换三个主 tab */
    val experimentalSwipeTabs: Boolean = true,

    /** 玻璃风格：frosted = 毛玻璃，liquid = 液态玻璃 */
    val glassStyle: String = GLASS_LIQUID,

    // ---------- 朗读（TTS）----------
    /** 用哪个引擎念：system / cloud / local */
    val ttsEngine: String = TTS_SYSTEM,
    /** 云端朗读走哪家：deepseek / custom */
    val ttsProvider: String = TTS_PROVIDER_DEEPSEEK,
    val ttsBaseUrl: String = "",
    val ttsApiKey: String = "",
    val ttsModel: String = DEFAULT_TTS_MODEL,
    val ttsVoice: String = DEFAULT_TTS_VOICE,
    /** 已下载的本地模型目录名；空表示没下 */
    val ttsLocalModel: String = "",

    /** 实时上屏用哪套识别接口：follow = 跟随音频转写配置，deepseek = DeepSeek 接口 */
    val liveAsrProvider: String = LIVE_ASR_FOLLOW,

    /** 启动和回到前台时自动查更新 */
    val autoCheckUpdate: Boolean = true,

    // ---------- 大肥鱼（AI 问答）----------
    /** 助手名字，默认「大肥鱼」 */
    val fishName: String = "大肥鱼",

    /** 下面三项留空 = 沿用「笔记整理」那一套配置 */
    val fishBaseUrl: String = "",
    val fishApiKey: String = "",
    val fishModel: String = "",

    // ---------- 更新 ----------
    /** 上次检查更新的时间戳；自动检查靠它限流，免得每次开 App 都打一次 GitHub */
    val lastUpdateCheckAt: Long = 0L,

    /** 用户点了「稍后」的那个版本；同一个版本不再反复弹窗 */
    val ignoredUpdateVersion: String = ""
) {
    val cloudAsrReady: Boolean
        get() = asrApiKey.isNotBlank() && asrBaseUrl.isNotBlank() && asrModel.isNotBlank()

    val hasExportDir: Boolean
        get() = exportTreeUri.isNotBlank()

    /** 当前引擎是否具备转写条件 */
    val canTranscribe: Boolean
        get() = when (asrEngine) {
            AsrEngine.CLOUD -> cloudAsrReady
            AsrEngine.LOCAL -> true
        }

    /** 实时上屏只能靠云接口：本地识别要独占麦克风，无法与录音并行 */
    val canLiveCaption: Boolean
        get() = liveCaptionEnabled && cloudAsrReady

    companion object {
        const val DEFAULT_DEEPSEEK_BASE_URL = "https://api.deepseek.com"
        const val DEFAULT_DEEPSEEK_MODEL = "deepseek-chat"

        /**
         * 默认走硅基流动的 SenseVoice：国内可直连、便宜、中文准。
         * 换成 OpenAI 官方就是 https://api.openai.com/v1 + whisper-1。
         */
        const val DEFAULT_ASR_BASE_URL = "https://api.siliconflow.cn/v1"
        const val DEFAULT_ASR_MODEL = "FunAudioLLM/SenseVoiceSmall"
    }
}

private val Context.settingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notecraft_settings"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val deepseekBaseUrl = stringPreferencesKey("deepseek_base_url")
        val deepseekApiKey = stringPreferencesKey("deepseek_api_key_enc")
        val deepseekModel = stringPreferencesKey("deepseek_model")
        val temperature = stringPreferencesKey("temperature")
        val customSystemPrompt = stringPreferencesKey("custom_system_prompt")
        val activePromptTemplate = stringPreferencesKey("active_prompt_template")

        val asrEngine = stringPreferencesKey("asr_engine")
        val asrBaseUrl = stringPreferencesKey("asr_base_url")
        val asrApiKey = stringPreferencesKey("asr_api_key_enc")
        val asrModel = stringPreferencesKey("asr_model")
        val localAsrLanguage = stringPreferencesKey("local_asr_language")
        val asrPrompt = stringPreferencesKey("asr_prompt")

        val sampleRate = intPreferencesKey("sample_rate")
        val storageFormat = stringPreferencesKey("storage_format")
        val liveCaptionEnabled = booleanPreferencesKey("live_caption_enabled")
        val liveCaptionChunkMs = intPreferencesKey("live_caption_chunk_ms")
        val autoProcess = booleanPreferencesKey("auto_process")
        val autoFallbackToLocal = booleanPreferencesKey("auto_fallback_local")

        val exportTreeUri = stringPreferencesKey("export_tree_uri")
        val exportSubDir = stringPreferencesKey("export_sub_dir")
        val autoExport = booleanPreferencesKey("auto_export")
        val fileNamePattern = stringPreferencesKey("file_name_pattern")

        val themeMode = stringPreferencesKey("theme_mode")
        // v2：默认改为进入文件夹式，旧版本存下的「列表」不再沿用
        val notesViewMode = stringPreferencesKey("notes_view_mode_v2")
        val floatingBallEnabled = booleanPreferencesKey("floating_ball_enabled")
        // v2：整体缩到原来的 80%（32~76 dp），旧 key 里存的是旧刻度，不沿用
        val floatingBallSize = stringPreferencesKey("floating_ball_size_v2")
        val floatingBallAlpha = stringPreferencesKey("floating_ball_alpha")
        val floatingBallIconPath = stringPreferencesKey("floating_ball_icon_path")
        val floatingBallRecordingIconPath = stringPreferencesKey("floating_ball_icon_recording_path")
        val floatingBallPausedIconPath = stringPreferencesKey("floating_ball_icon_paused_path")
        val cloudAsrLanguage = stringPreferencesKey("cloud_asr_language")
        val experimentalGlass = booleanPreferencesKey("experimental_glass")
        val experimentalMotion = booleanPreferencesKey("experimental_motion")
        val experimentalSwipeTabs = booleanPreferencesKey("experimental_swipe_tabs")
        val glassStyle = stringPreferencesKey("glass_style")
        val ttsEngine = stringPreferencesKey("tts_engine")
        val ttsProvider = stringPreferencesKey("tts_provider")
        val liveAsrProvider = stringPreferencesKey("live_asr_provider")
        val autoCheckUpdate = booleanPreferencesKey("auto_check_update")
        val ttsBaseUrl = stringPreferencesKey("tts_base_url")
        val ttsApiKey = stringPreferencesKey("tts_api_key")
        val ttsModel = stringPreferencesKey("tts_model")
        val ttsVoice = stringPreferencesKey("tts_voice")
        val ttsLocalModel = stringPreferencesKey("tts_local_model")
        val fishName = stringPreferencesKey("fish_name")
        val fishBaseUrl = stringPreferencesKey("fish_base_url")
        val fishApiKey = stringPreferencesKey("fish_api_key_enc")
        val fishModel = stringPreferencesKey("fish_model")

        val lastUpdateCheckAt = stringPreferencesKey("last_update_check_at")
        val ignoredUpdateVersion = stringPreferencesKey("ignored_update_version")
    }

    val flow: Flow<AppSettings> = context.settingDataStore.data.map { prefs ->
        AppSettings(
            deepseekBaseUrl = prefs[Keys.deepseekBaseUrl] ?: AppSettings.DEFAULT_DEEPSEEK_BASE_URL,
            deepseekApiKey = CryptoUtils.decrypt(prefs[Keys.deepseekApiKey] ?: ""),
            deepseekModel = prefs[Keys.deepseekModel] ?: AppSettings.DEFAULT_DEEPSEEK_MODEL,
            temperature = (prefs[Keys.temperature] ?: "0.3").toFloatOrNull() ?: 0.3f,
            customSystemPrompt = prefs[Keys.customSystemPrompt] ?: "",
            activePromptTemplate = prefs[Keys.activePromptTemplate] ?: "",
            asrEngine = runCatching {
                AsrEngine.valueOf(prefs[Keys.asrEngine] ?: AsrEngine.CLOUD.name)
            }.getOrDefault(AsrEngine.CLOUD),
            asrBaseUrl = prefs[Keys.asrBaseUrl] ?: AppSettings.DEFAULT_ASR_BASE_URL,
            asrApiKey = CryptoUtils.decrypt(prefs[Keys.asrApiKey] ?: ""),
            asrModel = prefs[Keys.asrModel] ?: AppSettings.DEFAULT_ASR_MODEL,
            localAsrLanguage = prefs[Keys.localAsrLanguage] ?: "zh-CN",
            asrPrompt = prefs[Keys.asrPrompt] ?: "",
            sampleRate = prefs[Keys.sampleRate] ?: 16000,
            storageFormat = runCatching {
                StorageFormat.valueOf(prefs[Keys.storageFormat] ?: StorageFormat.M4A.name)
            }.getOrDefault(StorageFormat.M4A),
            liveCaptionEnabled = prefs[Keys.liveCaptionEnabled] ?: true,
            liveCaptionChunkMs = prefs[Keys.liveCaptionChunkMs] ?: 8000,
            autoProcess = prefs[Keys.autoProcess] ?: true,
            autoFallbackToLocal = prefs[Keys.autoFallbackToLocal] ?: true,
            exportTreeUri = prefs[Keys.exportTreeUri] ?: "",
            exportSubDir = prefs[Keys.exportSubDir] ?: "NoteCraft",
            autoExport = prefs[Keys.autoExport] ?: false,
            fileNamePattern = prefs[Keys.fileNamePattern] ?: "{date}-{time}-{title}",
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.themeMode] ?: ThemeMode.FOLLOW_SYSTEM.name)
            }.getOrDefault(ThemeMode.FOLLOW_SYSTEM),
            notesViewMode = runCatching {
                NotesViewMode.valueOf(prefs[Keys.notesViewMode] ?: NotesViewMode.FOLDERS.name)
            }.getOrDefault(NotesViewMode.FOLDERS),
            floatingBallEnabled = prefs[Keys.floatingBallEnabled] ?: false,
            floatingBallSizeDp = (prefs[Keys.floatingBallSize] ?: "45").toIntOrNull() ?: 45,
            floatingBallAlpha = (prefs[Keys.floatingBallAlpha] ?: "0.9").toFloatOrNull() ?: 0.9f,
            floatingBallIconPath = prefs[Keys.floatingBallIconPath] ?: "",
            floatingBallRecordingIconPath = prefs[Keys.floatingBallRecordingIconPath] ?: "",
            floatingBallPausedIconPath = prefs[Keys.floatingBallPausedIconPath] ?: "",
            cloudAsrLanguage = prefs[Keys.cloudAsrLanguage] ?: "zh",
            experimentalGlass = prefs[Keys.experimentalGlass] ?: true,
            experimentalMotion = prefs[Keys.experimentalMotion] ?: true,
            experimentalSwipeTabs = prefs[Keys.experimentalSwipeTabs] ?: true,
            glassStyle = prefs[Keys.glassStyle] ?: GLASS_LIQUID,
            ttsEngine = prefs[Keys.ttsEngine] ?: TTS_SYSTEM,
            ttsBaseUrl = prefs[Keys.ttsBaseUrl] ?: "",
            ttsApiKey = CryptoUtils.decrypt(prefs[Keys.ttsApiKey] ?: ""),
            ttsModel = prefs[Keys.ttsModel] ?: DEFAULT_TTS_MODEL,
            ttsVoice = prefs[Keys.ttsVoice] ?: DEFAULT_TTS_VOICE,
            ttsProvider = prefs[Keys.ttsProvider] ?: TTS_PROVIDER_DEEPSEEK,
            liveAsrProvider = prefs[Keys.liveAsrProvider] ?: LIVE_ASR_FOLLOW,
            autoCheckUpdate = prefs[Keys.autoCheckUpdate] ?: true,
            ttsLocalModel = prefs[Keys.ttsLocalModel] ?: "",
            fishName = prefs[Keys.fishName]?.takeIf { it.isNotBlank() } ?: "大肥鱼",
            fishBaseUrl = prefs[Keys.fishBaseUrl] ?: "",
            fishApiKey = CryptoUtils.decrypt(prefs[Keys.fishApiKey] ?: ""),
            fishModel = prefs[Keys.fishModel] ?: "",
            lastUpdateCheckAt = (prefs[Keys.lastUpdateCheckAt] ?: "0").toLongOrNull() ?: 0L,
            ignoredUpdateVersion = prefs[Keys.ignoredUpdateVersion] ?: ""
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun setDeepseekBaseUrl(value: String) = put(Keys.deepseekBaseUrl, value.trim())

    suspend fun setDeepseekApiKey(value: String) =
        put(Keys.deepseekApiKey, CryptoUtils.encrypt(value.trim()))

    suspend fun setDeepseekModel(value: String) = put(Keys.deepseekModel, value.trim())

    suspend fun setTemperature(value: Float) = put(Keys.temperature, value.toString())

    suspend fun setCustomSystemPrompt(value: String) = put(Keys.customSystemPrompt, value)

    suspend fun setAsrEngine(value: AsrEngine) = put(Keys.asrEngine, value.name)

    suspend fun setAsrBaseUrl(value: String) = put(Keys.asrBaseUrl, value.trim())

    suspend fun setAsrApiKey(value: String) = put(Keys.asrApiKey, CryptoUtils.encrypt(value.trim()))

    suspend fun setAsrModel(value: String) = put(Keys.asrModel, value.trim())

    suspend fun setLocalAsrLanguage(value: String) = put(Keys.localAsrLanguage, value.trim())

    suspend fun setAsrPrompt(value: String) = put(Keys.asrPrompt, value)

    suspend fun setStorageFormat(value: StorageFormat) = put(Keys.storageFormat, value.name)

    suspend fun setActivePromptTemplate(value: String) = put(Keys.activePromptTemplate, value)

    suspend fun setSampleRate(value: Int) = put(Keys.sampleRate, value)

    suspend fun setLiveCaptionEnabled(value: Boolean) = put(Keys.liveCaptionEnabled, value)

    suspend fun setLiveCaptionChunkMs(value: Int) = put(Keys.liveCaptionChunkMs, value)

    suspend fun setAutoProcess(value: Boolean) = put(Keys.autoProcess, value)

    suspend fun setAutoFallbackToLocal(value: Boolean) = put(Keys.autoFallbackToLocal, value)

    suspend fun setExportTreeUri(value: String) = put(Keys.exportTreeUri, value)

    suspend fun setExportSubDir(value: String) = put(Keys.exportSubDir, value.trim())

    suspend fun setAutoExport(value: Boolean) = put(Keys.autoExport, value)

    suspend fun setFileNamePattern(value: String) = put(Keys.fileNamePattern, value.trim())

    suspend fun setThemeMode(value: ThemeMode) = put(Keys.themeMode, value.name)

    suspend fun setNotesViewMode(value: NotesViewMode) = put(Keys.notesViewMode, value.name)

    suspend fun setFloatingBallEnabled(value: Boolean) = put(Keys.floatingBallEnabled, value)

    suspend fun setFloatingBallSize(dp: Int) = put(Keys.floatingBallSize, dp.toString())

    suspend fun setFloatingBallAlpha(alpha: Float) = put(Keys.floatingBallAlpha, alpha.toString())

    suspend fun setFloatingBallIconPath(slot: FloatingBallSlot, path: String) = put(
        when (slot) {
            FloatingBallSlot.IDLE -> Keys.floatingBallIconPath
            FloatingBallSlot.RECORDING -> Keys.floatingBallRecordingIconPath
            FloatingBallSlot.PAUSED -> Keys.floatingBallPausedIconPath
        },
        path
    )

    suspend fun setCloudAsrLanguage(value: String) = put(Keys.cloudAsrLanguage, value.trim())

    suspend fun setExperimentalGlass(value: Boolean) = put(Keys.experimentalGlass, value)

    suspend fun setExperimentalMotion(value: Boolean) = put(Keys.experimentalMotion, value)

    suspend fun setExperimentalSwipeTabs(value: Boolean) = put(Keys.experimentalSwipeTabs, value)

    suspend fun setGlassStyle(value: String) = put(Keys.glassStyle, value)

    // ---------------------------------------------------------------- 朗读

    suspend fun setTtsEngine(value: String) = put(Keys.ttsEngine, value)
    suspend fun setTtsBaseUrl(value: String) = put(Keys.ttsBaseUrl, value.trim())
    suspend fun setTtsApiKey(value: String) = put(Keys.ttsApiKey, CryptoUtils.encrypt(value.trim()))
    suspend fun setTtsModel(value: String) = put(Keys.ttsModel, value.trim())
    suspend fun setTtsVoice(value: String) = put(Keys.ttsVoice, value.trim())
    suspend fun setTtsLocalModel(value: String) = put(Keys.ttsLocalModel, value)
    suspend fun setTtsProvider(value: String) = put(Keys.ttsProvider, value)
    suspend fun setLiveAsrProvider(value: String) = put(Keys.liveAsrProvider, value)
    suspend fun setAutoCheckUpdate(value: Boolean) = put(Keys.autoCheckUpdate, value)

    suspend fun setFishName(value: String) = put(Keys.fishName, value.trim().ifBlank { "大肥鱼" })

    suspend fun setFishBaseUrl(value: String) = put(Keys.fishBaseUrl, value.trim())

    suspend fun setFishApiKey(value: String) = put(Keys.fishApiKey, CryptoUtils.encrypt(value.trim()))

    suspend fun setFishModel(value: String) = put(Keys.fishModel, value.trim())

    suspend fun setLastUpdateCheckAt(value: Long) = put(Keys.lastUpdateCheckAt, value.toString())

    suspend fun setIgnoredUpdateVersion(value: String) = put(Keys.ignoredUpdateVersion, value)

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        context.settingDataStore.edit { it[key] = value }
    }
}
