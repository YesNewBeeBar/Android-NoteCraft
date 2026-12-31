package com.dsh.notes.ui.screens

import com.dsh.notes.ui.theme.AppInnerShape
import com.dsh.notes.ui.theme.AppCardShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dsh.notes.ui.NoteCraftViewModelFactory
import com.dsh.notes.ui.SettingsViewModel
import com.dsh.notes.util.copyToClipboard

/** 自定义提示词页的两个入口分组：笔记整理 / 音频转写 */
enum class PromptSection(val title: String) {
    NOTES("笔记整理"),
    ASR("音频转写")
}

/**
 * 提示词页：从哪个胶囊进来就只看那一组。
 *
 * 这两套机制本来就不同：转写提示词是给识别模型的「术语线索」，
 * 整理提示词是决定笔记长什么样的系统指令。放在同一页时用户很容易
 * 把两者当成一回事，所以按入口拆开，各自只展示本组的设置。
 */
@Composable
fun PromptSettingsScreen(
    section: PromptSection,
    viewModelFactory: NoteCraftViewModelFactory,
    onBack: () -> Unit
) {
    val viewModel: SettingsViewModel = viewModel(factory = viewModelFactory)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val message by viewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = when (section) {
                    PromptSection.NOTES -> "笔记整理提示词"
                    PromptSection.ASR -> "音频转写提示词"
                },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when (section) {
                    PromptSection.NOTES -> "决定转写后的文字被整理成什么结构。只显示「笔记整理」这一组。"
                    PromptSection.ASR -> "给转写模型的术语线索，减少专有名词听错。只显示「音频转写」这一组。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            when (section) {
                PromptSection.ASR -> {
                    SectionCard(
                        icon = Icons.Outlined.Mic,
                        title = "转写提示词",
                        subtitle = "给转写模型的「术语线索」，不是命令。用来减少专有名词听错"
                    ) {
                        Text(
                            text = "怎么写才有用：列出这段录音里可能出现的专业词、人名、缩写、英文词，" +
                                "例如「涉及 Kotlin、Compose、Room、协程」。模型会把它当上下文参考。\n" +
                                "写「请认真转写」这类话没有作用。建议 50 字以内。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))

                        DraftTextField(
                            label = "术语线索（留空则用内置默认）",
                            placeholder = viewModel.defaultAsrPrompt,
                            externalValue = settings.asrPrompt,
                            minLines = 3,
                            onSave = viewModel::setAsrPrompt,
                            onFillDefault = { viewModel.setAsrPrompt("") }
                        )

                        InfoLine("内置默认：${viewModel.defaultAsrPrompt}")
                        InfoLine("不是所有转写服务商都支持这个参数，不支持的会直接忽略它（不影响转写本身）。")
                    }
                }

                PromptSection.NOTES -> {
                    SectionCard(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "整理提示词",
                        subtitle = "真正的系统指令，决定转写文字被整理成什么样子"
                    ) {
                        Text(
                            text = "当前生效：${viewModel.activePromptSource(settings)}\n" +
                                "优先级：你手写的内容 > 选中的模板 > 内置默认。\n" +
                                "无论写什么，App 都会自动附加 JSON 字段约定（标题/摘要/要点/待办/标签/正文），" +
                                "所以不用自己操心输出格式。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "模板库（点一下套用，再点一下取消）",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            viewModel.templates.take(2).forEach { template ->
                                FilterChip(
                                    selected = settings.activePromptTemplate == template.id,
                                    onClick = { viewModel.selectTemplate(template.id) },
                                    label = { Text(template.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            viewModel.templates.drop(2).forEach { template ->
                                FilterChip(
                                    selected = settings.activePromptTemplate == template.id,
                                    onClick = { viewModel.selectTemplate(template.id) },
                                    label = { Text(template.name) }
                                )
                            }
                        }

                        TemplateDetail(settings.activePromptTemplate, viewModel)

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(16.dp))

                        DraftTextField(
                            label = "自定义整理要求（留空则用模板或内置默认）",
                            placeholder = "例如：按课堂板书的结构整理；保留所有公式；用简体中文",
                            externalValue = settings.customSystemPrompt,
                            minLines = 8,
                            onSave = viewModel::setOrganizePrompt,
                            onFillDefault = { viewModel.setOrganizePrompt("") }
                        )

                        InfoLine("手写内容一旦保存就会覆盖模板选择；想回到模板，把这里清空再保存。")
                    }

                    SectionCard(
                        icon = Icons.Outlined.Restore,
                        title = "内置默认整理提示词（全文）",
                        subtitle = "想改就整段复制走，改成自己的版本"
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppInnerShape,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 2.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    val context = LocalContext.current
                                    TextButton(
                                        onClick = {
                                            copyToClipboard(context, "提示词", viewModel.defaultSystemPrompt)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Text(
                                    text = viewModel.defaultSystemPrompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { viewModel.setOrganizePrompt(viewModel.defaultSystemPrompt) }
                            ) { Text("用这份内置默认作为我的自定义") }
                        }
                    }
                }
            }

            Spacer(Modifier.height(40.dp))
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * 带「保存 / 还原」的草稿输入框。
 *
 * 关键点：外部值变化时**只在用户没有未保存修改的情况下**同步到草稿。
 * 上一版用 `remember(externalValue)` 会在点「填入默认」之后
 * 把用户正在输入的内容直接冲掉——这类 bug 在编辑器里最招人烦。
 */
@Composable
private fun DraftTextField(
    label: String,
    placeholder: String,
    externalValue: String,
    minLines: Int,
    onSave: (String) -> Unit,
    onFillDefault: () -> Unit
) {
    var text by remember { mutableStateOf(externalValue) }
    var dirty by remember { mutableStateOf(false) }

    LaunchedEffect(externalValue) {
        if (!dirty && text != externalValue) {
            text = externalValue
            dirty = false
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            dirty = true
        },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        minLines = minLines,
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = {
            onFillDefault()
            text = ""
            dirty = false
        }) {
            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("清空")
        }
        Spacer(Modifier.size(8.dp))
        Button(
            onClick = {
                onSave(text.trim())
                dirty = false
            },
            enabled = dirty
        ) { Text("保存") }
    }
}

/** 把选中模板的说明与正文摊开 */
@Composable
private fun TemplateDetail(templateId: String, viewModel: SettingsViewModel) {
    val template = viewModel.templates.firstOrNull { it.id == templateId } ?: return
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        shape = AppInnerShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${template.name} · ${template.description}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                val context = LocalContext.current
                TextButton(onClick = { copyToClipboard(context, "提示词", template.prompt) }) {
                    Text("复制", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = template.prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun SectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = AppCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun InfoLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp)
    )
}
