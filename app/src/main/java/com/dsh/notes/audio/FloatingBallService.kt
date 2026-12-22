package com.dsh.notes.audio

import android.animation.ObjectAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Outline
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.dsh.notes.MainActivity
import com.dsh.notes.NoteCraftApp
import com.dsh.notes.R
import com.dsh.notes.data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

/**
 * 悬浮球：在任何界面一键开始 / 暂停 / 结束录音。
 *
 * 球和操作条是**两个独立的悬浮窗**。
 * 早先把它们塞进同一个窗口里重排子视图，展开时窗口宽度变化会让球看起来跳一下，
 * 左边放不下时还得整体挪窗口 —— 又抽又容易误触。拆成两个窗口之后：
 * 球的位置只由它自己那个窗口决定，展开只是「在旁边多挂一个窗口」，球一点不动。
 */
class FloatingBallService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var stateJob: Job? = null
    private var visibilityJob: Job? = null

    private var windowManager: WindowManager? = null

    private var ball: ImageView? = null
    private var ballParams: WindowManager.LayoutParams? = null

    private var panel: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null

    private var btnPlay: ImageButton? = null
    private var btnPause: ImageButton? = null
    private var btnStop: ImageButton? = null

    private var expanded = false

    /**
     * 正在播「收回去」的动画。
     *
     * 这 170ms 里任何把 alpha/scale 恢复成展开态的刷新都要跳过，
     * 否则最后一帧会闪一下完整的面板 —— 看起来像收起来又蹦出来。
     */
    private var collapsing = false

    /**
     * 动画代次。
     *
     * 每发起一轮展开 / 收起 / 拆除就 +1，post 回调和 Animator 监听都先比代次：
     * 对不上说明这轮动画已经被更新的那一轮接管，过期回调既不能删面板，
     * 也不能再改它的 alpha、位置或裁剪。
     */
    private var animGen = 0

    /** 当前归属 animGen 的圆形揭开动画；新一轮开始前先取消它 */
    private var reveal: android.animation.Animator? = null

    /**
     * 展开动画还在排队（post 没跑）。
     *
     * 这时面板 alpha 是 0，任何刷新都不能把它顶回展开态，否则会在动画开始前
     * 画出完整面板。
     */
    private var revealPending = false

    /** 面板这次展开在哪一侧：收起的圆弧要从同一侧收回去 */
    private var panelOnRight = true

    /** 当前已经应用到视图上的值，预览时以它为基准，避免每次去磁盘读设置 */
    private var appliedSizeDp = 45
    private var appliedAlpha = 0.9f

    /** 三个状态的图案路径：闲置（c）/ 正在录音（a）/ 暂停录音（b） */
    private var idleIconPath = ""
    private var recordingIconPath = ""
    private var pausedIconPath = ""

    /**
     * 悬浮球实际画出来的大小，比设置里的数字小一圈。
     *
     * 设置范围 32~76 是旧范围 40~96 的 80%，实际直径上限 46 也约是旧上限
     * 57 的 80%。默认 45 时画出来是 40dp（原来 56 画 50dp）。
     */
    private fun scaledSizeDp(): Int =
        (appliedSizeDp.coerceIn(32, 76) * 0.9f).toInt().coerceAtMost(46).coerceAtLeast(28)

    /** 录音时的呼吸动画 */
    private var pulse: android.animation.ObjectAnimator? = null

    /** 当前加载的自定义图案路径与修改时间；path 为空表示当前是内置麦克风图标 */
    private var loadedIconPath = ""
    private var loadedIconStamp = 0L

    /** 当前内置图案用的底色 / 图标资源，避免状态没变时反复 set 资源 */
    private var builtInBackground = 0
    private var builtInIcon = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundSafely()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val command = intent
        if (command == null) {
            showBall()
            return START_STICKY
        }

        when (command.action) {
            ACTION_HIDE -> {
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_REFRESH -> {
                scope.launch {
                    val base = runCatching {
                        (application as NoteCraftApp).container.settings.current()
                    }.getOrNull() ?: AppSettings()
                    val size = command.getIntExtra(EXTRA_SIZE, -1).takeIf { it > 0 }
                        ?: base.floatingBallSizeDp
                    val alpha = if (command.hasExtra(EXTRA_ALPHA)) {
                        command.getFloatExtra(EXTRA_ALPHA, -1f).takeIf { it >= 0f }
                    } else {
                        null
                    } ?: base.floatingBallAlpha

                    if (ball == null) {
                        buildBall(base)
                    } else {
                        applyInPlace(size, alpha)
                    }
                    applyIconPaths(base)
                    // 图案或状态可能变了；按当前录音阶段挑对应状态的那张
                    applyIconFor(RecordingService.state.value)
                    if (expanded) expand()
                }
                return START_STICKY
            }

            else -> showBall()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        removeAll()
        stateJob?.cancel()
        visibilityJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- 悬浮窗

    private fun showBall() {
        if (ball != null) return
        if (!canDrawOverlays()) {
            stopSelf()
            return
        }
        scope.launch {
            val settings = runCatching {
                (application as NoteCraftApp).container.settings.current()
            }.getOrNull()
            buildBall(settings)
        }
    }

    private fun buildBall(settings: AppSettings?) {
        if (ball != null) return

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        appliedSizeDp = (settings?.floatingBallSizeDp ?: 45).coerceIn(32, 76)
        appliedAlpha = (settings?.floatingBallAlpha ?: 0.9f).coerceIn(0.3f, 1f)
        applyIconPaths(settings)

        val sizePx = dp(scaledSizeDp())
        val view = ImageView(this).apply {
            setBackgroundResource(R.drawable.bg_bubble)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "NoteCraft 悬浮球"
            setImageResource(R.drawable.ic_bubble_mic)
            alpha = appliedAlpha
        }

        val layoutParams = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // 默认放左侧：展开时操作条往右伸，球不用挪
            x = dp(12)
            y = resources.displayMetrics.heightPixels / 3
        }

        attachDrag(view)

        val added = runCatching {
            windowManager?.addView(view, layoutParams)
            true
        }.getOrDefault(false)

        if (!added) {
            stopSelf()
            return
        }

        ball = view
        ballParams = layoutParams

        // 先按当前录音阶段放上对应图案（闲置 / 录音 / 停止）
        applyIconFor(RecordingService.state.value)

        observeState()
        observeAppVisibility()
    }

    /** 操作条窗口：只在展开时挂上，位置由球的位置算 */
    private fun buildPanel(): LinearLayout {
        val actionSize = dp(ACTION_SIZE_DP)
        val margin = dp(ACTION_MARGIN_DP)

        val panelView = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_bubble_panel)
            val pad = dp(PANEL_PAD_DP)
            setPadding(pad, pad, pad, pad)
        }

        val play = actionButton(R.drawable.ic_bubble_play, "开始或继续", actionSize) {
            if (RecordingService.state.value.phase == RecorderPhase.PAUSED) {
                RecordingService.resume(this)
            } else {
                scope.launch {
                    val rate = runCatching {
                        (application as NoteCraftApp).container.settings.current().sampleRate
                    }.getOrDefault(16000)
                    RecordingService.start(this@FloatingBallService, rate)
                }
            }
        }
        val pause = actionButton(R.drawable.ic_bubble_pause, "暂停", actionSize) {
            RecordingService.pause(this)
        }
        val stop = actionButton(R.drawable.ic_bubble_stop, "结束", actionSize) {
            RecordingService.stop(this)
        }

        listOf(play, pause, stop).forEach { button ->
            panelView.addView(
                button,
                LinearLayout.LayoutParams(actionSize, actionSize).apply {
                    setMargins(margin, 0, margin, 0)
                }
            )
        }

        btnPlay = play
        btnPause = pause
        btnStop = stop
        applyStateToButtons(RecordingService.state.value)
        return panelView
    }

    private fun expand() {
        val ballView = ball ?: return
        val bp = ballParams ?: return
        val wm = windowManager ?: return

        val panelView = panel ?: buildPanel().also { panel = it }
        val panelW = panelWidthPx()
        val panelH = panelHeightPx()

        val metrics = resources.displayMetrics
        val ballW = ballView.width.coerceAtLeast(dp(40))
        val ballH = ballView.height.coerceAtLeast(dp(40))

        // 右边放得下就放右边，否则放左边 —— 无论哪种，球本身都不动
        val roomRight = metrics.widthPixels - (bp.x + ballW)
        val onRight = roomRight >= panelW + dp(6)
        panelOnRight = onRight

        val x = if (onRight) {
            bp.x + ballW + dp(6)
        } else {
            bp.x - panelW - dp(6)
        }.coerceIn(0, (metrics.widthPixels - panelW).coerceAtLeast(0))

        val y = (bp.y + ballH / 2 - panelH / 2)
            .coerceIn(0, (metrics.heightPixels - panelH).coerceAtLeast(0))

        /*
         * 这一轮展开独占面板：**先换代次，再取消上一轮还在跑的动画**。
         *
         * 顺序不能反 —— 取消会让旧动画的 onAnimationEnd 立刻回调，
         * 那时它已经对不上代次，只会被忽略，不会把刚挂上去的面板删掉。
         */
        val gen = ++animGen
        collapsing = false
        cancelReveal()
        panelView.animate().cancel()
        /*
         * 关键：**加进窗口之前**就要设成「缩到最小 + 全透明」。
         *
         * 之前是在 post{} 里设的，而 post 要等到下一帧布局之后才跑 ——
         * 中间那一帧面板是以完整尺寸、完整不透明度画出来的，
         * 就是你看到的「闪一下变成展开的样子」。
         */
        panelView.scaleX = 1f
        panelView.alpha = 0f
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

        if (panelView.parent == null) {
            runCatching { wm.addView(panelView, lp) }
            panelParams = lp
        } else {
            runCatching { wm.updateViewLayout(panelView, lp) }
            panelParams = lp
        }

        /*
         * 「伸出来」：圆形揭开。
         *
         * 圆点放在球贴着的那条边（贴右 → 左端，贴左 → 右端），半径 0 长到盖住整条，
         * 于是推进的边界天然是**一段圆弧**，视觉上就是从球里往右（或往左）擦出来。
         * 半径从 0 开始，意味着加进窗口的第一帧就是「什么都没有」——不会再闪。
         */
        revealPending = true
        panelView.post {
            // 排队期间可能已经被收起 / 拆除：这一轮作废，面板不归它管
            if (gen != animGen) return@post
            revealPending = false
            val w = panelView.width.takeIf { it > 0 } ?: panelW
            val h = panelView.height.takeIf { it > 0 } ?: panelH
            val cx = if (onRight) 0 else w
            val cy = h / 2
            val maxRadius = kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat()
            runCatching {
                panelView.alpha = appliedAlpha
                val anim = android.view.ViewAnimationUtils
                    .createCircularReveal(panelView, cx, cy, 0f, maxRadius)
                    .apply {
                        duration = 200
                        interpolator = android.view.animation.DecelerateInterpolator()
                    }
                reveal = anim
                anim.addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (gen != animGen) return
                        reveal = null
                    }
                })
                anim.start()
            }.onFailure {
                // 极少数机型不支持，退回直接显示；上一轮收起留下的圆形裁剪要一起清掉
                panelView.clipToOutline = false
                panelView.alpha = appliedAlpha
            }
        }
        expanded = true
    }

    /** 取消当前在跑的揭开动画；调用方必须已经换过代次，否则旧回调仍会生效 */
    private fun cancelReveal() {
        reveal?.cancel()
        reveal = null
        revealPending = false
    }

    /** 球被拖动时，把已经展开的条重新摆到球旁边（不重播动画） */
    private fun repositionPanel() {
        val panelView = panel ?: return
        val bp = ballParams ?: return
        val wm = windowManager ?: return
        if (panelView.parent == null) return
        val panelW = panelWidthPx()
        val panelH = panelHeightPx()
        val metrics = resources.displayMetrics
        val ballW = ball?.width?.coerceAtLeast(dp(40)) ?: dp(40)
        val ballH = ball?.height?.coerceAtLeast(dp(40)) ?: dp(40)
        val roomRight = metrics.widthPixels - (bp.x + ballW)
        val onRight = roomRight >= panelW + dp(6)
        panelOnRight = onRight
        val lp = (panelView.layoutParams as? WindowManager.LayoutParams
            ?: return).apply {
            x = (if (onRight) bp.x + ballW + dp(6) else bp.x - panelW - dp(6))
                .coerceIn(0, (metrics.widthPixels - panelW).coerceAtLeast(0))
            y = (bp.y + ballH / 2 - panelH / 2)
                .coerceIn(0, (metrics.heightPixels - panelH).coerceAtLeast(0))
        }
        runCatching { wm.updateViewLayout(panelView, lp) }
    }

    private fun collapse() {
        val panelView = panel ?: return
        expanded = false
        if (panelView.parent == null) {
            collapsing = false
            return
        }

        // 同样先换代次再取消：上一轮的展开动画可能还没播完
        val gen = ++animGen
        collapsing = true
        cancelReveal()

        val w = panelView.width
        val h = panelView.height
        val cx = if (panelOnRight) 0 else w
        val maxRadius = kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat()
        // 收回：圆形揭开倒放 —— 圆弧边界从右往左（或反方向）擦回去
        val started = runCatching {
            val anim = android.view.ViewAnimationUtils
                .createCircularReveal(panelView, cx, h / 2, maxRadius, 0f)
                .apply {
                    duration = 170
                    interpolator = android.view.animation.AccelerateInterpolator()
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            /*
                             * 只认自己这一代。
                             *
                             * 收起途中又被展开 / 再收起 / 服务要拆时，这里已经过期：
                             * 面板归新一轮管，旧回调既不能删它，也不能改它的状态。
                             * （cancel() 同样会触发 onAnimationEnd，所以代次检查是必须的。）
                             */
                            if (gen != animGen) return
                            reveal = null
                            collapsing = false
                            runCatching { windowManager?.removeView(panelView) }
                        }
                    })
                }
            reveal = anim
            anim.start()
        }.isSuccess
        if (!started) {
            reveal = null
            collapsing = false
            runCatching { windowManager?.removeView(panelView) }
        }
    }

    /** 录音时不再做「呼吸」脉动：球只是变红，保持静止 */
    private fun updatePulse(recording: Boolean) {
        val view = ball ?: return
        pulse?.cancel()
        pulse = null
        view.scaleX = 1f
        view.scaleY = 1f
        if (recording) view.alpha = 1f
    }

    private fun removeAll() {
        // 服务要拆了：作废所有在途回调，直接把面板摘掉，不再播收起动画
        animGen++
        cancelReveal()
        collapsing = false
        expanded = false
        panel?.let { view -> runCatching { windowManager?.removeView(view) } }
        ball?.let { view -> runCatching { windowManager?.removeView(view) } }
        pulse?.cancel()
        pulse = null
        ball = null
        ballParams = null
        panel = null
        panelParams = null
        loadedIconPath = ""
        loadedIconStamp = 0L
        builtInBackground = 0
        builtInIcon = 0
    }

    /** 拖动移动；轻点展开 / 收起操作条。只拖球那个窗口，操作条不会被拖着走 */
    private fun attachDrag(handle: View) {
        val slop = dp(6).toFloat()
        var startRawX = 0f
        var startRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        handle.setOnTouchListener { _, event ->
            val current = ballParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startX = current.x
                    startY = current.y
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) {
                        moved = true
                        // 注意：这里**不能**收起操作条。
                        // 用户要的是「拖着球，伸出来的条跟着一起走」，
                        // 收起会让整条闪一下消失，正是反馈里的那个坑。
                    }
                    if (moved) {
                        current.x = startX + dx.toInt()
                        current.y = startY + dy.toInt()
                        clampBall()
                        runCatching { ball?.let { windowManager?.updateViewLayout(it, current) } }
                        // 条跟着球走：只重新摆位置，不重播展开动画
                        if (expanded) repositionPanel()
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (expanded) collapse() else expand()
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun clampBall() {
        val current = ballParams ?: return
        val metrics = resources.displayMetrics
        val size = ball?.width ?: dp(scaledSizeDp())
        current.x = current.x.coerceIn(0, (metrics.widthPixels - size).coerceAtLeast(0))
        current.y = current.y.coerceIn(0, (metrics.heightPixels - size).coerceAtLeast(0))
    }

    private fun applyInPlace(sizeDp: Int, alpha: Float) {
        val ballView = ball ?: return
        appliedSizeDp = sizeDp.coerceIn(32, 76)
        appliedAlpha = alpha.coerceIn(0.3f, 1f)

        val sizePx = dp(scaledSizeDp())
        ballParams?.let { lp ->
            if (lp.width != sizePx || lp.height != sizePx) {
                lp.width = sizePx
                lp.height = sizePx
                runCatching { windowManager?.updateViewLayout(ballView, lp) }
            }
        }
        ballView.alpha = appliedAlpha
        // 收起中、或者展开动画还没开始播时，都别把面板的 alpha 顶回去，
        // 否则会画出完整面板
        if (!collapsing && !revealPending) panel?.alpha = appliedAlpha
    }

    private fun applyIconPaths(settings: AppSettings?) {
        idleIconPath = settings?.floatingBallIconPath.orEmpty()
        recordingIconPath = settings?.floatingBallRecordingIconPath.orEmpty()
        pausedIconPath = settings?.floatingBallPausedIconPath.orEmpty()
    }

    private fun observeState() {
        stateJob?.cancel()
        stateJob = scope.launch {
            RecordingService.state.collect { state ->
                applyStateToButtons(state)
                updatePulse(state.phase == RecorderPhase.RECORDING)
                applyIconFor(state)
            }
        }
    }

    /**
     * 按当前录音阶段换图。
     *
     * 自定义纹理必须先把闲置（c）设上；录音（a）/ 暂停（b）没选就沿用 c。
     * 没有任何自定义图时用内置三张纹理：
     *  · 正在录音 → 红底 + 麦克风
     *  · 暂停录音 → 红底 + 朝右的三角
     *  · 闲置（含停止后的转写整理）→ 绿底 + 麦克风
     */
    private fun applyIconFor(state: RecorderState) {
        val view = ball ?: return
        val phase = state.phase
        val basePath = idleIconPath.trim()
        val customAllowed = basePath.isNotBlank() && File(basePath).exists()
        val selectedPath = when (phase) {
            RecorderPhase.RECORDING -> recordingIconPath.trim().ifBlank { basePath }
            RecorderPhase.PAUSED -> pausedIconPath.trim().ifBlank { basePath }
            else -> basePath
        }
        if (customAllowed && selectedPath.isNotBlank()) {
            val stamp = File(selectedPath).lastModified()
            if (loadedIconPath == selectedPath && loadedIconStamp == stamp) return
            if (loadCustomIcon(selectedPath)) {
                builtInBackground = 0
                builtInIcon = 0
                loadedIconPath = selectedPath
                loadedIconStamp = stamp
                return
            }
        }

        val background = when (phase) {
            RecorderPhase.RECORDING, RecorderPhase.PAUSED -> R.drawable.bg_bubble_recording
            else -> R.drawable.bg_bubble
        }
        val icon = if (phase == RecorderPhase.PAUSED) {
            R.drawable.ic_bubble_play
        } else {
            R.drawable.ic_bubble_mic
        }
        if (loadedIconPath.isEmpty() && builtInBackground == background && builtInIcon == icon) return
        loadedIconPath = ""
        loadedIconStamp = 0L
        builtInBackground = background
        builtInIcon = icon
        view.setBackgroundResource(background)
        view.setImageResource(icon)
        view.scaleType = ImageView.ScaleType.CENTER_INSIDE
        view.clipToOutline = false
        view.outlineProvider = ViewOutlineProvider.BACKGROUND
    }

    private fun applyStateToButtons(state: RecorderState) {
        val idle = state.phase == RecorderPhase.IDLE || state.phase == RecorderPhase.PROCESSING
        val recording = state.phase == RecorderPhase.RECORDING
        val paused = state.phase == RecorderPhase.PAUSED

        btnPlay?.apply {
            isEnabled = idle || paused
            alpha = if (isEnabled) 1f else 0.35f
        }
        btnPause?.apply {
            isEnabled = recording
            alpha = if (isEnabled) 1f else 0.35f
        }
        btnStop?.apply {
            isEnabled = recording || paused
            alpha = if (isEnabled) 1f else 0.35f
        }
    }

    /** App 在前台就把球藏起来，切出去再显示 */
    private fun observeAppVisibility() {
        visibilityJob?.cancel()
        visibilityJob = scope.launch {
            AppVisibility.foreground.collect { foreground ->
                if (foreground && expanded) collapse()
                ball?.visibility = if (foreground) View.GONE else View.VISIBLE
            }
        }
    }

    private fun loadCustomIcon(path: String): Boolean {
        if (path.isBlank() || !File(path).exists()) return false
        val bitmap = decodeScaled(path, dp(scaledSizeDp()).coerceAtLeast(48)) ?: return false
        val view = ball ?: return false
        // 自定义纹理整张替换，不再叠内置底色，透明处也不漏出绿/红圈
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        view.setImageBitmap(bitmap)
        view.scaleType = ImageView.ScaleType.CENTER_CROP
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setOval(0, 0, v.width, v.height)
            }
        }
        return true
    }

    private fun decodeScaled(path: String, targetPx: Int): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(path, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx &&
            bounds.outHeight / (sample * 2) >= targetPx
        ) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
    }

    private fun actionButton(
        icon: Int,
        description: String,
        size: Int,
        onClick: () -> Unit
    ): ImageButton = ImageButton(this).apply {
        setImageResource(icon)
        setBackgroundResource(R.drawable.bg_bubble_action)
        contentDescription = description
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = dp(10)
        setPadding(pad, pad, pad, pad)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(size, size)
    }

    // ---------------------------------------------------------------- 通知

    private fun startForegroundSafely() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "悬浮球",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "保持悬浮球可用的常驻通知，已压到最低优先级"
                    setShowBadge(false)
                }
            )
        }

        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bubble_mic)
            .setContentTitle("悬浮球已开启")
            .setContentText("点击回到 NoteCraft")
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .build()

        runCatching { startForeground(NOTIFICATION_ID, notification) }
    }

    // ---------------------------------------------------------------- 工具

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun panelWidthPx(): Int =
        dp(3 * ACTION_SIZE_DP + 3 * 2 * ACTION_MARGIN_DP + 2 * PANEL_PAD_DP)

    private fun panelHeightPx(): Int =
        dp(ACTION_SIZE_DP + 2 * PANEL_PAD_DP)

    private fun overlayType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(this)

    companion object {
        private const val CHANNEL_ID = "notecraft_floating_ball"
        private const val NOTIFICATION_ID = 4102

        private const val ACTION_SIZE_DP = 44
        private const val ACTION_MARGIN_DP = 4
        private const val PANEL_PAD_DP = 6

        const val ACTION_SHOW = "com.dsh.notes.action.SHOW_BALL"
        const val ACTION_HIDE = "com.dsh.notes.action.HIDE_BALL"
        const val ACTION_REFRESH = "com.dsh.notes.action.REFRESH_BALL"
        const val EXTRA_SIZE = "extra_size_dp"
        const val EXTRA_ALPHA = "extra_alpha"

        fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun show(context: Context) {
            if (!canShow(context)) return
            val intent = Intent(context, FloatingBallService::class.java).setAction(ACTION_SHOW)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun hide(context: Context) {
            val intent = Intent(context, FloatingBallService::class.java).setAction(ACTION_HIDE)
            runCatching { context.startService(intent) }
        }

        fun refresh(context: Context, sizeDp: Int? = null, alpha: Float? = null) {
            if (!canShow(context)) return
            val intent = Intent(context, FloatingBallService::class.java).setAction(ACTION_REFRESH)
            if (sizeDp != null) intent.putExtra(EXTRA_SIZE, sizeDp)
            if (alpha != null) intent.putExtra(EXTRA_ALPHA, alpha)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }
}
