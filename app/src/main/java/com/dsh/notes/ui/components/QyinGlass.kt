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
 */
@Composable
fun rememberQyinGlassStyle(
    liquid: Boolean,
    accent: Int,
    foreground: Int
): GlassStyle = remember(liquid, accent, foreground) {
    GlassStyle().apply {
        reflection = GlassStyle.Reflection.SOFT
        appearance = GlassStyle.Appearance.PERSISTENT
        quality = GlassStyle.Quality.AUTO
        this.accent = accent
        this.foreground = foreground
        if (liquid) {
            thickness = 1f
            refraction = 1f
            frost = 1f
            opacity = 1f
        } else {
            thickness = 0.9f
            refraction = 0.45f
            frost = 1.35f
            opacity = 1f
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
