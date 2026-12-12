package com.liangqing.photos.ui

// task: split-nassync-folder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.liangqing.photos.phone.PhoneFolder
import com.tabula.v3.R
import com.tabula.v3.ui.screens.Divider
import com.tabula.v3.ui.screens.SectionHeader
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius
import kotlin.math.roundToInt

/**
 * 备份范围选择。默认(空集合) = 全部文件夹；只要勾了至少一个，就只统计勾中的那些。
 *
 * 用"勾选"而不是"排除"：用户脑子里想的是"我只备份了这几类"，而不是"我要排除其余全部"。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun FolderPickerDialog(
    // r797：叶子/页内私有签名吃不可变集合，调用点 toImmutableList/Set() 转换，不动 VM 状态类型。
    folders: kotlinx.collections.immutable.ImmutableList<PhoneFolder>,
    loading: Boolean,
    // r797：这一项**保持 Set** —— 弹层内部用它当 draft 的可变初始值（全选/清空/逐项勾选都在改它），
    // 改成 ImmutableSet 会把本地状态与 5 处 draft 赋值一起拖下水，收益不抵改动面。
    selected: Set<String>,
    textColor: Color,
    secondaryTextColor: Color,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(folders) { mutableStateOf(selected) }
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = com.tabula.v3.ui.components.lqCardColor(isDarkTheme)
    // r800：这一页是**整页式弹窗**（`Dialog` + `fillMaxSize`），不是 `*Screen.kt`，
    // 所以 r796 那条按 `*Screen.kt` 枚举的宽屏护栏扫不到它 —— 720dp 上文件夹行原来铺满整宽
    // （左缘 16dp / 右缘 16dp）。补白与「已处理记录」弹窗同口径：加在左右内边距上。
    val gutter = com.tabula.v3.ui.components.LqResponsive.wideSideGutter()

    // 用整页而不是 AlertDialog：一是与其余页面同一种外壳（返回箭头 + 居中标题 + 右上确定），
    // 二是弹窗高度受限时列表会被裁掉（实测只看得见五六行，几百个文件夹根本翻不完）。
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .statusBarsPadding()
        ) {
            // r754：观感统一到 LqTopBar；右侧「确定」走 trailing 槽
            com.tabula.v3.ui.components.LqTopBar(
                title = stringResource(R.string.nas_sync_folder_picker_title),
                textColor = textColor,
                onBack = onDismiss,
                trailing = {
                    TextButton(onClick = { onConfirm(draft) }) {
                        Text(stringResource(R.string.nas_sync_confirm), color = LqColor.AccentBlue, fontWeight = FontWeight.Bold)
                    }
                }
            )

            // 分区标题有自己的左缩（`SettingsSpacing.HeaderStart`），套一层带补白的 Box 才能
            // 与下面加过 gutter 的行左缘对齐（r800）。
            Box(Modifier.fillMaxWidth().padding(horizontal = gutter)) {
                SectionHeader(stringResource(R.string.nas_sync_section_scope), textColor)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp + gutter, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (draft.isEmpty()) stringResource(R.string.nas_sync_folder_picker_all, folders.size)
                    else stringResource(R.string.nas_sync_folder_picker_selected, draft.size, folders.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor
                )
                Box(Modifier.weight(1f))
                Text(
                    stringResource(R.string.nas_sync_select_all),
                    color = LqColor.AccentBlue,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { draft = folders.mapTo(HashSet()) { it.relativePath } }
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    stringResource(R.string.nas_sync_clear),
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { draft = emptySet() }
                )
            }

            when {
                loading -> Text(
                    stringResource(R.string.nas_sync_folders_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(16.dp).padding(horizontal = gutter)
                )
                folders.isEmpty() -> Text(
                    stringResource(R.string.nas_sync_folders_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(16.dp).padding(horizontal = gutter)
                )
                else -> androidx.compose.foundation.lazy.LazyColumn(
                    // 卡片外壳与设置页的 SettingsGroup 一致。
                    // 底部留白是独立的：弹窗窗口里 navigationBarsPadding 实测拿不到手势条高度，
                    // 只靠它的话最后一行会被手势条压住 —— 也就是"名字显示不全"。
                    Modifier
                        .weight(1f)
                        .padding(start = 16.dp + gutter, end = 16.dp + gutter, top = 4.dp, bottom = 12.dp)
                        .navigationBarsPadding()
                        .clip(RoundedCornerShape(LqRadius.Card))
                        .background(cardColor),
                    contentPadding = PaddingValues(bottom = PICKER_BOTTOM_CLEARANCE)
                ) {
                    itemsIndexed(folders, key = { _, folder -> folder.relativePath }) { index, folder ->
                        val checked = folder.relativePath in draft
                        FolderRow(
                            title = folderName(folder.relativePath),
                            subtitle = if (folder.hasVideo)
                                stringResource(
                                    R.string.nas_sync_folder_subtitle_items_video,
                                    folderParent(folder.relativePath), folder.itemCount
                                )
                            else
                                stringResource(
                                    R.string.nas_sync_folder_subtitle_items,
                                    folderParent(folder.relativePath), folder.itemCount
                                ),
                            checked = checked,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor
                        ) {
                            draft = if (checked) draft - folder.relativePath else draft + folder.relativePath
                        }
                        if (index != folders.lastIndex) Divider(isDarkTheme)
                    }
                    // r177：选择集里可能有"已不在手机上"的残留键（文件夹被删/改名、媒体库重建后
                    // 路径变了）。此前它们被计入"已选 N 个"却不出现在列表里 —— 用户勾了 13 个
                    // 看到的却是 14。列出来让人看得见、可取消；**不自动清除**：媒体库重建时文件夹
                    // 会暂时消失，自动清会让勾选集悄悄缩水（清空了更糟：空集合 = 全部）。
                    val currentKeys = folders.mapTo(HashSet()) { it.relativePath }
                    val staleKeys = draft.filterNot { it in currentKeys }.sorted()
                    if (staleKeys.isNotEmpty()) {
                        item(key = "stale_header") {
                            Text(
                                stringResource(R.string.nas_sync_stale_folders_header, staleKeys.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryTextColor,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                            Divider(isDarkTheme)
                        }
                        itemsIndexed(staleKeys, key = { _, key -> key }) { index, key ->
                            val checked = key in draft
                            FolderRow(
                                title = folderName(key),
                                subtitle = stringResource(R.string.nas_sync_folder_subtitle_stale, folderParent(key)),
                                checked = checked,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor
                            ) {
                                draft = if (checked) draft - key else draft + key
                            }
                            if (index != staleKeys.lastIndex) Divider(isDarkTheme)
                        }
                    }
                }
            }
        }
    }
}

// 搬出 NasSyncScreen.kt 后，detekt-baseline 里按文件记的点击/事件参数条目就管不到这个文件了；
// 签名又不许动（参数名/顺序是调用契约），所以就地抑制，语义等价。
/** 设置页每一行都是"标题 + 次级说明"，这里照搬：标题只放最后一段，父路径放说明里。 */
@Suppress("ModifierMissing", "ComposeModifierMissing", "LambdaParameterEventTrailing")
@Composable
internal fun FolderRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (checked) LqColor.AccentBlue.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(LqRadius.Inset))
                .background(LqColor.AccentBlue.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = LqColor.AccentBlue, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = textColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        if (checked) {
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.nas_sync_checked),
                tint = LqColor.AccentBlue,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** 只取最后一段当标题：整条路径塞一行必然被截断，而人认文件夹靠的就是最后那个名字。 */
internal fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/')

/** 父路径放在说明行里 —— 同名的 Camera 有很多个，得能分清是哪个父目录下的。 */
// task: nassync-widgetguide-service-i18n
@Composable
internal fun folderParent(path: String): String {
    val parent = path.trimEnd('/').substringBeforeLast('/', missingDelimiterValue = "")
    return parent.ifEmpty { stringResource(R.string.nss_root_folder) }
}

internal fun percent(rate: Float): String = "${(rate * 100).roundToInt()}%"

/** 文件夹列表末尾的留白，让最后一行能滚到手势条上方。 */
private val PICKER_BOTTOM_CLEARANCE = 48.dp
