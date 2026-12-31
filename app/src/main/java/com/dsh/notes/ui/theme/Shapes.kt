package com.dsh.notes.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 全应用统一圆角。
 *
 * 页面级大卡片用 [AppCardShape]，列表项、内嵌卡片与输入框用 [AppInnerShape]，
 * 标签、徽标与筛选控件用 [AppPillShape]；弹窗跟随系统大圆角 [AppDialogShape]。
 */
val AppCardShape = RoundedCornerShape(24.dp)
val AppInnerShape = RoundedCornerShape(16.dp)
val AppPillShape = RoundedCornerShape(50)
val AppDialogShape = RoundedCornerShape(28.dp)
val AppCodeShape = RoundedCornerShape(12.dp)

/** 让 Material 组件默认继承同一套圆角：输入框 / 菜单 / 卡片 / 胶囊 / 弹窗 */
val AppShapes = Shapes(
    extraSmall = AppInnerShape,
    small = AppPillShape,
    medium = AppInnerShape,
    large = AppCardShape,
    extraLarge = AppDialogShape
)
