// r90：彻底删除方式设置项迁移 + BottomSheet 对齐 + 文案写清两层流程（临时脚本）
const fs = require('fs');
const p = 'app/src/main/java/com/tabula/v3/ui/screens/SettingsScreen.kt';
let d = fs.readFileSync(p, 'utf8');

// 1. 状态改名 showDeleteModeDialog → showDeleteModeSheet
d = d.replaceAll('showDeleteModeDialog', 'showDeleteModeSheet');

// 2. 删除旧的 AlertDialog 块（从注释到 dlgAnchor 前面）
const dlgStart = d.indexOf('            // ========== 回收站「彻底删除方式」选择弹窗 ==========');
const dlgEnd = d.indexOf('            Spacer(modifier = Modifier.height(28.dp))\n\n            // ========== 关于与支持 ==========');
if (dlgStart < 0 || dlgEnd < 0 || dlgEnd < dlgStart) { console.log('DLG BLOCK MISS'); process.exit(1); }
d = d.slice(0, dlgStart) + d.slice(dlgEnd);

// 3. 删除"数据统计"组里的设置项（含它前面的 Divider）
const oldItem = [
  '',
  '                    Divider(isDarkTheme)',
  '',
  '                    // 彻底删除方式：直接删 / 先进系统「最近删除」多一层保险',
  '                    SettingsItem(',
  '                        icon = Icons.Outlined.DeleteSweep,',
  '                        iconTint = Color(0xFF0A84FF),',
  '                        title = "彻底删除方式",',
  '                        value = if (preferences.isRecycleDeleteViaSystem) "经系统最近删除" else "直接删除",',
  '                        textColor = textColor,',
  '                        secondaryTextColor = secondaryTextColor,',
  '                        onClick = { showDeleteModeSheet = true }',
  '                    )'
].join('\n');
if (!d.includes(oldItem)) { console.log('OLD ITEM MISS'); process.exit(1); }
d = d.replace(oldItem, '');

// 4. 在"浏览体验"组"推荐模式"SettingsItem 后插入新设置项
//    找推荐模式 SettingsItem 的结尾（onClick = { showRecommendModeSheet = true } 后的 )\n                    ）
const recAnchor = '                        onClick = { showRecommendModeSheet = true }\n                    )';
if (!d.includes(recAnchor)) { console.log('REC ANCHOR MISS'); process.exit(1); }
const newItem = [
  recAnchor,
  '',
  '                    Divider(isDarkTheme)',
  '',
  '                    // 彻底删除方式：两层回收站的最后一层怎么删',
  '                    SettingsItem(',
  '                        icon = Icons.Outlined.DeleteSweep,',
  '                        iconTint = Color(0xFF0A84FF),',
  '                        title = "彻底删除方式",',
  '                        value = if (preferences.isRecycleDeleteViaSystem) "经系统最近删除" else "直接删除",',
  '                        textColor = textColor,',
  '                        secondaryTextColor = secondaryTextColor,',
  '                        onClick = { showDeleteModeSheet = true }',
  '                    )'
].join('\n');
d = d.replace(recAnchor, newItem);

// 5. 新 BottomSheet（在推荐模式 sheet 的 if 块后插入）——找推荐模式 sheet 的收尾（"由小到大" OptionItem 块结束后）
//    直接在 showRecommendModeSheet 的 if 块完整结束后插入；用它的最后一个 OptionItem 子串定位
const tailAnchor = '                    preferences.recommendMode = RecommendMode.SIZE_ASC\n                    onRecommendModeChange()\n                    showRecommendModeSheet = false\n                }';
if (!d.includes(tailAnchor)) { console.log('SHEET TAIL MISS'); process.exit(1); }
// 找 tailAnchor 之后的第一个 "\n            }\n        }" 作为 if 块结束
const tailIdx = d.indexOf(tailAnchor);
const closeIdx = d.indexOf('\n            }\n        }', tailIdx);
if (closeIdx < 0) { console.log('CLOSE MISS'); process.exit(1); }
const insertPos = closeIdx + '\n            }\n        }'.length;
const sheet = [
  '',
  '        if (showDeleteModeSheet) {',
  '            CustomBottomSheet(',
  '                title = "彻底删除方式",',
  '                onDismiss = { showDeleteModeSheet = false },',
  '                containerColor = cardColor,',
  '                textColor = textColor',
  '            ) {',
  '                OptionItem(',
  '                    title = "直接删除",',
  '                    subtitle = "照片先进 App 回收站；在回收站点「彻底删除」后直接删掉，不可恢复",',
  '                    isSelected = deleteMode == "direct",',
  '                    accentColor = accentColor,',
  '                    textColor = textColor',
  '                ) {',
  '                    deleteMode = "direct"',
  '                    preferences.recycleDeleteMode = "direct"',
  '                    showDeleteModeSheet = false',
  '                }',
  '                OptionItem(',
  '                    title = "经系统最近删除",',
  '                    subtitle = "照片先进 App 回收站；在回收站点「彻底删除」后移入系统相册的「最近删除」，30 天内还能在系统相册捞回",',
  '                    isSelected = deleteMode == "system",',
  '                    accentColor = accentColor,',
  '                    textColor = textColor',
  '                ) {',
  '                    deleteMode = "system"',
  '                    preferences.recycleDeleteMode = "system"',
  '                    showDeleteModeSheet = false',
  '                }',
  '            }',
  '        }'
].join('\n');
d = d.slice(0, insertPos) + sheet + d.slice(insertPos);
fs.writeFileSync(p, d, 'utf8');
console.log('all patched');
