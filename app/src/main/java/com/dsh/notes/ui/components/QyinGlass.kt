package com.dsh.notes.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.qyin.liquidglass.GlassLens
import com.qyin.liquidglass.GlassStyle

/**
 * 青音液态玻璃（Qyin Liquid Glass 2.0，MIT）的 Compose 接入层。
 *
 * 只引入 MIT 许可的 GlassLens / GlassShader / GlassStyle：
 * Android 13+ 走 AGSL 运行时着色器（边缘折射 + 高光 + 环境取样），
 * 旧系统由 GlassLens 自己退回 Canvas 网格形变。许可证在
 * THIRD_PARTY_LICENSES/qyin-liquid-glass-LICENSE-MIT.txt。
 */

/** 每块玻璃各持一份，释放其离屏位图和着色器 */
@Composable
fun rememberQyinGlassLens(): GlassLens {
    val lens = remember { GlassLens() }
    DisposableEffect(lens) {
        onDispose { lens.release() }
    }
    return lens
}

/**
 * 主题配色 + 两种玻璃风格。
 *
 * liquid = true 对应「类型 2」：默认厚度、清晰折射；
 * liquid = false 对应「类型 1」：雾化更重、折射收弱，看起来更接近磨砂。
 *
 * 玻璃参数刻意比青音默认值更透：默认 frost=1/opacity=1 会在深色页面上
 * 把底栏叠成一整块雾白的胶囊（多层模糊 + 染色 + 高光全开），
 * 这里把雾化、染色和高光都降低，让背景内容仍能透出来。
 */
@Composable
fun rememberQyinGlassStyle(
    liquid: Boolean,
    dark: Boolean,
    accent: Int,
    foreground: Int,
    forBall: Boolean = false
): GlassStyle = remember(liquid, dark, accent, foreground, forBall) {
    GlassStyle().apply {
        appearance = GlassStyle.Appearance.PERSISTENT
        quality = GlassStyle.Quality.AUTO
        this.accent = accent
        this.foreground = foreground
        reduceMotion = false
        play = false
        when {
            forBall -> if (liquid) {
                // 类型 2 的拖动球：苹果液态玻璃。厚边缘 + 高折射，THUMB 着色器
                // 自带的棱镜散射（button/thumb 分支里的 spectral 采样）会显出
                // 底部边缘的明显畸变与红/蓝光学色散。
                reflection = GlassStyle.Reflection.CRYSTAL
                thickness = 1.35f
                refraction = 1.8f
                frost = 0.04f
                opacity = 0.88f
            } else {
                // 类型 1 的拖动球：安卓毛玻璃球，圆润但只有较浅的畸变；
                // 高雾化 + 低折射，不出现液态玻璃的强折射色散。
                reflection = GlassStyle.Reflection.SOFT
                thickness = 0.85f
                refraction = 0.65f
                frost = 1f
                opacity = 0.95f
            }

            liquid -> {
                // 类型 2：苹果式液态玻璃——低雾化、保持背景清晰，靠边缘折射和亮边出效果
                reflection = GlassStyle.Reflection.SOFT
                thickness = 1.15f
                refraction = 1.05f
                frost = if (dark) 0.14f else 0.18f
                opacity = if (dark) 0.8f else 0.85f
            }

            else -> {
                // 仅作兜底；类型 1 已走 androidFrostedGlass（RenderEffect 实时模糊）
                reflection = GlassStyle.Reflection.SOFT
                thickness = 1f
                refraction = 0.8f
                frost = 0.35f
                opacity = 0.75f
            }
        }
    }
}

/**
 * 把 [BackdropState] 里截到的页面画面按屏幕坐标画进镜片的局部坐标。
 *
 * GlassLens 传进来的 local 原点就是组件自己；originX/originY 是组件在
 * 根坐标里的位置（positionInRoot），根画面是整屏截图，所以平移回去再画。
 */
private class BitmapBackdrop(
    private val bitmap: Bitmap,
    private val rootWidth: Float,
    private val rootHeight: Float,
    private val originX: Float,
    private val originY: Float
) : GlassLens.Backdrop {
    // 直接 SRC 覆盖：即便上一次离屏缓存有残留，也绝不会叠到新画面上
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }
    private val dst = RectF()

    override fun draw(local: Canvas) {
        val saved = local.save()
        try {
            local.translate(-originX, -originY)
            dst.set(0f, 0f, rootWidth, rootHeight)
            local.drawBitmap(bitmap, null, dst, paint)
        } finally {
            local.restoreToCount(saved)
        }
    }
}

/**
 * 用当帧快照生成 backdrop；还没截到首帧时返回 null，GlassLens 会退回分层光影。
 */
@Composable
fun rememberQyinBackdrop(
    state: BackdropState,
    originX: Float,
    originY: Float
): GlassLens.Backdrop? {
    val bitmap = state.bitmap
    val size = state.sizePx
    val scale = state.scale
    return remember(bitmap, size, scale, originX, originY) {
        if (bitmap == null || size.width <= 0 || size.height <= 0 || scale <= 0f) {
            null
        } else {
            BitmapBackdrop(
                bitmap = bitmap.asAndroidBitmap(),
                rootWidth = size.width / scale,
                rootHeight = size.height / scale,
                originX = originX,
                originY = originY
            )
        }
    }
}

/**
 * 在组件自己范围内画一块玻璃（作为背景，画在内容下面）。
 *
 * @param kind GlassLens.BASE（底栏）/ PILL / THUMB（拖动球）/ BUTTON
 * @param power 出现/按压力度 0..1；THUMB 同时控制放大倍率
 */
fun Modifier.qyinGlassSurface(
    lens: GlassLens,
    style: GlassStyle,
    kind: Int,
    backdrop: GlassLens.Backdrop?,
    power: Float = 1f,
    pulse: Float = 0f
): Modifier = drawBehind {
    val localBackdrop = backdrop
    runCatching {
        lens.draw(
            drawContext.canvas.nativeCanvas,
            size.width / 2f,
            size.height / 2f,
            size.width,
            size.height,
            1f,
            1f,
            power,
            0f,
            0f,
            pulse,
            kind,
            style,
            density,
            localBackdrop
        )
    }.onFailure {
        android.util.Log.w("QyinGlass", "绘制失败", it)
    }
}

/**
 * 类型 1：「安卓毛玻璃」。
 *
 * 与液态玻璃不同，这里**完全不截图、不读回位图**：把已经录进 GraphicsLayer
 * 的页面内容直接挂一层 GPU 高斯模糊（RenderEffect），再叠较厚的主题色纱、
 * 顶部受光和细亮边。每帧都从同一份实时图层重新计算，没有旧图缓存，
 * 不会出现反复截图叠上一层导致的浑浊；背景被磨得像磨砂玻璃，但没有水珠折射。
 *
 * Android 12 以下没有 RenderEffect，自动退回半透明主题色底。
 */
fun Modifier.androidFrostedGlass(
    state: BackdropState,
    originX: Float,
    originY: Float,
    blurPx: Float,
    tint: Color,
    fallback: Color,
    edge: Color,
    cornerRadiusPx: Float,
    specular: Color = Color.White
): Modifier = drawBehind {
    val layer = state.layer
    var blurred = false
    if (layer.size.width > 0 && layer.size.height > 0) {
        runCatching {
            layer.renderEffect = BlurEffect(
                radiusX = blurPx,
                radiusY = blurPx,
                edgeTreatment = TileMode.Clamp
            )
            translate(left = -originX, top = -originY) {
                drawLayer(layer)
            }
            blurred = true
        }
        // 图层是页面内容共用的：画完后必须立刻摘掉效果，之后其它地方用的是清晰原图
        runCatching { layer.renderEffect = null }
    }
    if (!blurred) {
        drawRect(fallback)
    }
    // 厚纱：把磨砂后的背景染成一层有自身颜色的雾面
    drawRect(tint)
    // 上缘受光、下缘略暗，给毛玻璃一点厚度
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                specular.copy(alpha = 0.10f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.07f)
            )
        ),
        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
    )
    // 一圈细亮边
    drawRoundRect(
        color = edge,
        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
        style = Stroke(width = 1.dp.toPx())
    )
}
