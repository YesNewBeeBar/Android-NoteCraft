package com.dsh.notes.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
            forBall -> {
                // 拖动的玻璃球：透明度最高、折射最强，轻轻一层就够了
                reflection = GlassStyle.Reflection.SOFT
                thickness = 0.85f
                refraction = 1f
                frost = 0.16f
                opacity = 0.5f
            }

            liquid -> {
                reflection = if (dark) GlassStyle.Reflection.SUBTLE else GlassStyle.Reflection.SOFT
                thickness = 0.85f
                refraction = 0.9f
                frost = if (dark) 0.28f else 0.38f
                opacity = if (dark) 0.42f else 0.6f
            }

            else -> {
                // 类型 1：磨砂更重、折射弱；但仍压低染色，避免糊成一块
                reflection = if (dark) GlassStyle.Reflection.SUBTLE else GlassStyle.Reflection.SOFT
                thickness = 0.8f
                refraction = 0.3f
                frost = if (dark) 0.72f else 0.9f
                opacity = if (dark) 0.5f else 0.65f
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
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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
