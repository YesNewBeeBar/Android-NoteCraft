package com.dsh.notes.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dsh.notes.data.GLASS_LIQUID
import com.dsh.notes.ui.components.CaptureBackdropEffect
import com.dsh.notes.ui.components.UpdateDialog
import com.dsh.notes.ui.components.androidFrostedGlass
import com.dsh.notes.ui.components.captureBackdrop
import com.dsh.notes.ui.components.qyinGlassSurface
import com.dsh.notes.ui.components.rememberBackdropState
import com.dsh.notes.ui.components.rememberQyinBackdrop
import com.dsh.notes.ui.components.rememberQyinGlassLens
import com.dsh.notes.ui.components.rememberQyinGlassStyle
import com.qyin.liquidglass.GlassLens
import com.dsh.notes.ui.screens.FishAiScreen
import com.dsh.notes.ui.screens.NoteDetailScreen
import com.dsh.notes.ui.screens.NotesScreen
import com.dsh.notes.ui.screens.AboutScreen
import com.dsh.notes.ui.screens.PromptSection
import com.dsh.notes.ui.screens.PromptSettingsScreen
import com.dsh.notes.ui.screens.RecordingScreen
import com.dsh.notes.ui.screens.SettingsScreen
import com.dsh.notes.ui.theme.NoteCraftTheme
import com.dsh.notes.util.WebLinks

/** 提示词页：从哪个服务胶囊进来就只看那一组（notes / asr） */
private const val ROUTE_PROMPTS = "prompts/{section}"

/** 关于页；从设置页进入，独立整页 */
private const val ROUTE_ABOUT = "about"

private enum class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    RECORD("record", "录音", Icons.Outlined.Mic),
    NOTES("notes", "笔记", Icons.Outlined.Notes),
    SETTINGS("settings", "设置", Icons.Outlined.Settings)
}

@Composable
fun NoteCraftApp(
    viewModelFactory: NoteCraftViewModelFactory,
    sharedAudioUris: List<Uri> = emptyList(),
    onSharedAudioConsumed: () -> Unit = {}
) {
    // 主题模式是全局状态，所以放在这层读一次，再发给各个页面
    val mainViewModel: MainViewModel = viewModel(factory = viewModelFactory)
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val toast by mainViewModel.toast.collectAsStateWithLifecycle()
    val updateState by mainViewModel.updateState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(toast) {
        toast?.let {
            snackbar.showSnackbar(it)
            mainViewModel.clearToast()
        }
    }

    // 启动时查一次新版本；回到前台时也再查一次
    // （内部有 10 分钟限流，反复切前后台不会打光 GitHub 的配额）
    LaunchedEffect(Unit) { mainViewModel.checkForUpdate(manual = false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.checkForUpdate(manual = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val onToggleTheme: () -> Unit = { mainViewModel.cycleThemeMode() }

    // 更新窗挂在根上：不管当前在哪个页面，发现新版本都能弹出来
    UpdateDialog(
        state = updateState,
        onInstall = { mainViewModel.installUpdate() },
        onLater = { mainViewModel.postponeUpdate() },
        onSkipVersion = { mainViewModel.skipUpdateVersion() },
        onOpenRelease = { url -> WebLinks.open(context, url) }
    )

    NoteCraftTheme(themeMode = settings.themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        // 设置页的路由是 "settings?focus={focus}"，比之前先剥掉查询串
        val showBottomBar = Destination.entries.any { it.route == currentRoute?.substringBefore('?') }
        val topLevelIndex = Destination.entries.indexOfFirst { it.route == currentRoute?.substringBefore('?') }
        val fishOpen by mainViewModel.fishOpen.collectAsStateWithLifecycle()

        fun goTab(destination: Destination) {
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        /*
         * 两种玻璃，各用各的渲染方式：
         *  · 类型 1 安卓毛玻璃：直接对内容图层做 GPU BlurEffect + 厚纱，不截图；
         *  · 类型 2 苹果液态玻璃：青音 GlassLens（MIT），内容录进 GraphicsLayer
         *    后截成位图作为镜片的「背后场景」，AGSL 做边缘折射与高光。
         * 液态玻璃才需要维护快照；毛玻璃用实时图层，不需要 CaptureBackdropEffect。
         */
        val backdrop = rememberBackdropState()
        val liquidGlass = settings.glassStyle == GLASS_LIQUID

        // 拖动选择：按住底栏时出现一颗玻璃球跟着手指走，松手切到它罩住的 tab。
        // 这两个状态在截屏调度之前声明，拖动期间要暂停刷新快照。
        var lensIndex by remember { mutableIntStateOf(-1) }
        var lensX by remember { mutableFloatStateOf(0f) }
        val draggingLens = lensIndex >= 0

        // 两种玻璃的拖动球都用 GlassLens 取样快照：毛玻璃球用较浅的畸变，
        // 液态玻璃球用强折射 + 色散，所以两种模式下都需要维护内容快照。
        if (settings.experimentalGlass) {
            CaptureBackdropEffect(
                state = backdrop,
                key = settings.experimentalGlass to draggingLens,
                paused = draggingLens
            )
        }
        val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val barLens = rememberQyinGlassLens()
        val ballLens = rememberQyinGlassLens()
        val qyinStyle = rememberQyinGlassStyle(
            liquid = liquidGlass,
            dark = darkTheme,
            accent = MaterialTheme.colorScheme.primary.toArgb(),
            foreground = MaterialTheme.colorScheme.onSurface.toArgb()
        )
        val ballStyle = rememberQyinGlassStyle(
            liquid = liquidGlass,
            dark = darkTheme,
            accent = MaterialTheme.colorScheme.primary.toArgb(),
            foreground = MaterialTheme.colorScheme.onSurface.toArgb(),
            forBall = true
        )

        Box(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            // 特殊效果关闭时球仍然出现（它是横滑指示器），用这层对比色当实心圆
            val glassEdge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
            // 类型 1（安卓毛玻璃）的配色：厚纱 + 高光边
            val frostTint = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = if (darkTheme) 0.58f else 0.55f
            )
            val frostFallback = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
            val frostEdge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)

            // 底栏在快照里的位置和尺寸（像素）
            var barLeftPx by remember { mutableFloatStateOf(0f) }
            var barTopPx by remember { mutableFloatStateOf(0f) }
            var barSize by remember { mutableStateOf(Size.Zero) }
            val barShape = remember { RoundedCornerShape(50) }
            val barRadiusPx = if (barSize.height > 0f) {
                barSize.height / 2f
            } else {
                with(density) { 38.dp.toPx() }
            }
            val barBackdrop = rememberQyinBackdrop(backdrop, barLeftPx, barTopPx)

            // 拖动时那颗玻璃球：参数更「水」，边缘折射更强，罩住谁就切谁
            val lensRadiusPx = with(density) { 34.dp.toPx() }
            val lensCenterPx = if (barSize.width > 0f && lensIndex >= 0) {
                lensX.coerceIn(lensRadiusPx, barSize.width - lensRadiusPx)
            } else {
                0f
            }
            // 球要有「水珠」的手感：出现 / 消失用缩放（位置动画在球显示时才创建，
            // 这样每次按下都从手指的位置直接出现，不会从上一次的位置滑过来）
            val lensScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (lensIndex >= 0) 1f else 0f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.55f,
                    stiffness = 600f
                ),
                label = "lensScale"
            )

            /*
             * 截图只包住页面内容 —— **底栏必须在外面**。
             *
             * 之前整棵 Box 都被录进 GraphicsLayer，玻璃采样到的那块「背后」里
             * 正好有上一帧的底栏自己：一帧比一帧黑，最后就是一块黑板。
             * 现在录的是纯内容，玻璃才真的看到页面。
             */
            Box(modifier = Modifier.fillMaxSize().captureBackdrop(backdrop)) {
            Scaffold(
                snackbarHost = {
                    SnackbarHost(
                        snackbar,
                        modifier = Modifier.padding(bottom = if (showBottomBar) 96.dp else 0.dp)
                    )
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Destination.RECORD.route,
                    modifier = Modifier.padding(innerPadding),
                    enterTransition = {
                        if (settings.experimentalMotion) fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 6 } else EnterTransition.None
                    },
                    exitTransition = {
                        if (settings.experimentalMotion) fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 8 } else ExitTransition.None
                    },
                    popEnterTransition = {
                        if (settings.experimentalMotion) fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 6 } else EnterTransition.None
                    },
                    popExitTransition = {
                        if (settings.experimentalMotion) fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 8 } else ExitTransition.None
                    }
                ) {
                    composable(Destination.RECORD.route) {
                        RecordingScreen(
                            viewModelFactory = viewModelFactory,
                            themeMode = settings.themeMode,
                            onToggleTheme = onToggleTheme,
                            onOpenSettings = { problems ->
                                val first = problems.first()
                                mainViewModel.notify(
                                    if (problems.size == 1) {
                                        first.message
                                    } else {
                                        "${first.message}（一共 ${problems.size} 项待补）"
                                    }
                                )
                                navController.navigate("${Destination.SETTINGS.route}?focus=${first.area.routeKey}")
                            },
                            onOpenNote = { noteId ->
                                navController.navigate("note/$noteId")
                            }
                        )
                    }

                    composable(Destination.NOTES.route) {
                        NotesScreen(
                            viewModelFactory = viewModelFactory,
                            themeMode = settings.themeMode,
                            onToggleTheme = onToggleTheme,
                            onOpenNote = { noteId -> navController.navigate("note/$noteId") },
                            onOpenFish = { mainViewModel.openFish() },
                            sharedAudioUris = sharedAudioUris,
                            onSharedAudioConsumed = onSharedAudioConsumed,
                            // 底栏浮在内容之上，按钮要抬到它上面去，否则会被盖住
                            bottomInset = if (showBottomBar) 96.dp else 0.dp
                        )
                    }

                    // 设置页带一个 focus 参数：录音前被拦下时会带上出问题的那一块，
                    // 进去直接滑过去。平时从底部导航进就是空串，行为不变。
                    composable(
                        route = "${Destination.SETTINGS.route}?focus={focus}",
                        arguments = listOf(
                            navArgument("focus") {
                                type = NavType.StringType
                                defaultValue = ""
                            }
                        )
                    ) { entry ->
                        SettingsScreen(
                            viewModelFactory = viewModelFactory,
                            themeMode = settings.themeMode,
                            onToggleTheme = onToggleTheme,
                            focusArea = entry.arguments?.getString("focus").orEmpty(),
                            onOpenPrompts = { section ->
                                navController.navigate("prompts/${section.name}")
                            },
                            onOpenAbout = { navController.navigate(ROUTE_ABOUT) }
                        )
                    }

                    composable(
                        route = ROUTE_PROMPTS,
                        arguments = listOf(
                            navArgument("section") {
                                type = NavType.StringType
                                defaultValue = PromptSection.NOTES.name
                            }
                        )
                    ) { entry ->
                        val section = runCatching {
                            PromptSection.valueOf(entry.arguments?.getString("section").orEmpty())
                        }.getOrDefault(PromptSection.NOTES)
                        PromptSettingsScreen(
                            section = section,
                            viewModelFactory = viewModelFactory,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_ABOUT) {
                        AboutScreen(
                            viewModel = viewModel(factory = viewModelFactory),
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = "note/{noteId}",
                        arguments = listOf(navArgument("noteId") { type = NavType.LongType })
                    ) { entry ->
                        val noteId = entry.arguments?.getLong("noteId") ?: return@composable
                        NoteDetailScreen(
                            noteId = noteId,
                            viewModelFactory = viewModelFactory,
                            onBack = { navController.popBackStack() },
                            onOpenFishFull = { mainViewModel.openFish() }
                        )
                    }
                }
            }
            }

            /*
             * 液态玻璃底栏。
             *
             * 不再交给 Scaffold 的 bottomBar —— 那样 Scaffold 会给它预留空间，
             * 内容根本不会滚到底栏下面，玻璃也就「透」不出任何东西。
             * 这里改成浮在内容之上：页面滚到底时，文字会从玻璃后面穿过去。
             */
            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .pointerInput(settings.experimentalSwipeTabs) {
                                if (!settings.experimentalSwipeTabs) return@pointerInput
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var active = false
                                    val startX = down.position.x
                                    // 手指一按下，球就从按下处出现；此时还没越过拖动阈值，
                                    // 不消费事件，轻点仍由底下的 NavigationBarItem 处理
                                    if (size.width > 0) {
                                        val downX = startX.coerceIn(0f, size.width.toFloat())
                                        lensX = downX
                                        lensIndex = ((downX / size.width) * Destination.entries.size)
                                            .toInt()
                                            .coerceIn(0, Destination.entries.size - 1)
                                    }
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes
                                            .firstOrNull { it.id == down.id } ?: break
                                        val x = change.position.x
                                        // 先动一小段才算拖，轻点仍然走后面的点击
                                        if (!active && abs(x - startX) > 18.dp.toPx()) active = true
                                        if (active && size.width > 0) {
                                            lensX = x.coerceIn(0f, size.width.toFloat())
                                            lensIndex = ((x / size.width) * Destination.entries.size)
                                                .toInt()
                                                .coerceIn(0, Destination.entries.size - 1)
                                            change.consume()
                                        }
                                        if (!change.pressed) break
                                    }
                                    if (active) {
                                        Destination.entries.getOrNull(lensIndex)?.let { goTab(it) }
                                    }
                                    lensIndex = -1
                                }
                            }
                            .clip(barShape)
                            .onGloballyPositioned { coords ->
                                val position = coords.positionInRoot()
                                barLeftPx = position.x
                                barTopPx = position.y
                                barSize = Size(
                                    coords.size.width.toFloat(),
                                    coords.size.height.toFloat()
                                )
                            }
                            .then(
                                when {
                                    !settings.experimentalGlass ->
                                        Modifier.background(MaterialTheme.colorScheme.surface)

                                    liquidGlass -> Modifier.qyinGlassSurface(
                                        lens = barLens,
                                        style = qyinStyle,
                                        kind = GlassLens.BASE,
                                        backdrop = barBackdrop
                                    )

                                    else -> Modifier.androidFrostedGlass(
                                        state = backdrop,
                                        originX = barLeftPx,
                                        originY = barTopPx,
                                        blurPx = with(density) { 26.dp.toPx() },
                                        tint = frostTint,
                                        fallback = frostFallback,
                                        edge = frostEdge,
                                        cornerRadiusPx = barRadiusPx
                                    )
                                }
                            )
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            Destination.entries.forEach { destination ->
                                // 设置页带 focus 参数，destination.route 里会多一段查询串，比之前先剥掉
                                val selected = backStackEntry?.destination?.hierarchy
                                    ?.any { it.route?.substringBefore('?') == destination.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { goTab(destination) },
                                    // 不再画实心的选中胶囊：它叠在玻璃上会多出一层底色，
                                    // 看起来像玻璃被重复染色；选中态只靠图标和文字颜色区分
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = Color.Transparent,
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    icon = {
                                        Icon(destination.icon, contentDescription = destination.label)
                                    },
                                    label = { Text(destination.label) }
                                )
                            }
                        }

                    }

                    /*
                     * 玻璃球画在**胶囊外面**。
                     *
                     * 之前它和底栏在同一个被 clip 的 Box 里，圆角把它切掉一截 ——
                     * 看截图就是「露出右边一个边」。挪出来之后直径可以比底栏还高，
                     * 像参考视频里那样浮在胶囊上。
                     *
                     * 特殊效果关掉时球照样出现（它是横滑切换的指示器，不是装饰），
                     * 只是退化成一块实心圆。
                     */
                    if (lensIndex >= 0 && barSize.width > 0f) {
                        val radiusDp = with(density) { lensRadiusPx.toDp() }
                        // 位置弹簧只在球显示期间存在：每次按下时新建，
                        // 初始值就是按下位置的 lensX，不会从屏幕左边滑过来
                        val animatedLensX by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = lensCenterPx,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = 0.82f,
                                stiffness = 520f
                            ),
                            label = "lensX"
                        )
                        val ballOriginX = barLeftPx + animatedLensX - lensRadiusPx
                        val ballOriginY = barTopPx + barSize.height / 2f - lensRadiusPx
                        val ballBackdrop = rememberQyinBackdrop(
                            state = backdrop,
                            originX = ballOriginX,
                            originY = ballOriginY
                        )
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = 10.dp + with(density) { animatedLensX.toDp() } - radiusDp,
                                    y = 6.dp + with(density) { (barSize.height / 2f).toDp() } - radiusDp
                                )
                                .size(radiusDp * 2)
                                .graphicsLayer {
                                    scaleX = lensScale
                                    scaleY = lensScale
                                }
                                .clip(CircleShape)
                                .then(
                                    if (!settings.experimentalGlass) {
                                        // 特殊效果关掉时球照样出现（它是横滑指示器），
                                        // 退化成一块很淡的圆 + 细边
                                        Modifier
                                            .background(
                                                MaterialTheme.colorScheme.onSurface
                                                    .copy(alpha = 0.13f)
                                            )
                                            .border(1.5.dp, glassEdge, CircleShape)
                                    } else {
                                        // 毛玻璃球：PILL 分支（浅畸变、无棱镜色散、强雾化）；
                                        // 液态玻璃球：THUMB 分支（强折射 + 棱镜散射）
                                        Modifier.qyinGlassSurface(
                                            lens = ballLens,
                                            style = ballStyle,
                                            kind = if (liquidGlass) {
                                                GlassLens.THUMB
                                            } else {
                                                GlassLens.PILL
                                            },
                                            backdrop = ballBackdrop,
                                            power = lensScale
                                        )
                                    }
                                )
                        )
                    }
                }
            }

            /*
             * 大肥鱼覆盖层。
             *
             * 刻意不放进 NavHost：它只能从笔记页的机器人球进入，不是一个平级页面。
             * 盖在 Scaffold 外面，连底部导航一起挡住，视觉上才是真正的整页。
             * 进场从右下角（球的位置）扩散到全屏。
             */
            val fishViewModel: FishAiViewModel = viewModel(factory = viewModelFactory)
            BackHandler(enabled = fishOpen) { mainViewModel.closeFish() }

            AnimatedVisibility(
                visible = fishOpen,
                enter = scaleIn(
                    animationSpec = tween(260),
                    initialScale = 0.12f,
                    transformOrigin = TransformOrigin(0.84f, 0.86f)
                ) + fadeIn(tween(180)),
                exit = scaleOut(
                    animationSpec = tween(200),
                    targetScale = 0.12f,
                    transformOrigin = TransformOrigin(0.84f, 0.86f)
                ) + fadeOut(tween(140))
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FishAiScreen(
                        viewModel = fishViewModel,
                        onClose = { mainViewModel.closeFish() }
                    )
                }
            }
        }
    }
}
