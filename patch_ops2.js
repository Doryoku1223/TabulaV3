const fs = require('fs');
const p = 'app/src/main/java/com/tabula/v3/MainActivity.kt';
const lines = fs.readFileSync(p, 'utf8').split('\n');
// 0-based：sync 块 1079..1100（onSyncClick 行 1079，尾 }, 行 1100）
if (!lines[1079].includes('onSyncClick')) { console.error('L1080 unexpected:', lines[1079]); process.exit(1); }
if (lines[1100].trim() !== '},') { console.error('L1101 unexpected:', lines[1100]); process.exit(1); }
// ops 块 1120..1135（onHideAlbum 行 1120，尾 }, 行 1135）
if (!lines[1120].includes('onHideAlbum')) { console.error('L1121 unexpected:', lines[1120]); process.exit(1); }
if (lines[1135].trim() !== '},') { console.error('L1136 unexpected:', lines[1135]); process.exit(1); }

// 从后往前替换：ops 块（1120..1135）
const opsBlock = [
  '            albumOps = com.tabula.v3.ui.screens.DeckAlbumOpsArgs(',
  '                onHideAlbum = { album ->',
  '                    scope.launch {',
  '                        albumManager.hideAlbum(album.id)',
  '                        Toast.makeText(context, "相册已隐藏", Toast.LENGTH_SHORT).show()',
  '                    }',
  '                },',
  '                onExcludeAlbum = { album, excluded ->',
  '                    scope.launch {',
  '                        albumManager.setAlbumExcludedFromRecommend(album.id, excluded)',
  '                        val message = if (excluded) "已屏蔽，不再推荐此图集的照片" else "已取消屏蔽"',
  '                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()',
  '                    }',
  '                },',
  '                isAlbumExcluded = { album ->',
  '                    albumManager.isAlbumExcludedFromRecommend(album.id)',
  '                }',
  '            ),'
];
lines.splice(1120, 1136 - 1120, ...opsBlock);

// sync 块（1079..1100）：原块保留 lambda 体但挪进 albumOps.copy(onSyncClick=...)
// albumOps 在 ops 块已构造——sync 块在前面，改为先构造 var albumOps 再 copy？
// 简单化：把 onSyncClick lambda 保存为局部变量，插入 ops 块后 copy。
// 但局部 lambda 体引用主函数众多变量，直接改为：sync 块原样保留在原位，
// 用 var albumOps 承接——不行，Composable 里 var + copy 会破坏稳定性。
//
// 最稳做法：把 onSyncClick 块留在原位（原样），但把它并进 albumOps 的方式改为：
// 先声明局部 onSyncLambda 变量再传入。为省事：直接在 ops 块构造里用主函数作用域的 lambda？
// 不行，ops 块在 sync 块之后。
//
// 决定：sync 块替换为「albumOps = DeckAlbumOpsArgs(onSyncClick = {原体})」，
// ops 块（后出现）改为「albumOps = albumOps.copy(onHideAlbum=..., ...)」。
const syncBlock = [
  '            val onSyncLambda: () -> Unit = {',
  '                scope.launch {',
  '                    Toast.makeText(context, "正在刷新图库...", Toast.LENGTH_SHORT).show()',
  '                    try {',
  '                        // 刷新图集列表和图片列表',
  '                        val repository = LocalImageRepository(context)',
  '                        val refreshedData = withContext(Dispatchers.IO) {',
  '                            val loadResult = repository.loadAllData()',
  '                            albumManager.refreshAlbumsFromSystem(loadResult.systemBuckets)',
  '                            val videos = if (canReadVideos) repository.loadVideos() else emptyList()',
  '                            Pair(loadResult, videos)',
  '                        }',
  '                        systemBuckets = refreshedData.first.systemBuckets',
  '                        allImages = refreshedData.first.allImages + refreshedData.second',
  '                        imagesForSorting = refreshedData.first.imagesExcludingTabula + refreshedData.second',
  '                        Toast.makeText(context, "刷新完成", Toast.LENGTH_SHORT).show()',
  '                    } catch (e: Exception) {',
  '                        Log.e("TabulaApp", "Refresh failed", e)',
  '                        Toast.makeText(context, "刷新失败: ${e.message}", Toast.LENGTH_SHORT).show()',
  '                    }',
  '                }',
  '            },',
  '            albumOps = com.tabula.v3.ui.screens.DeckAlbumOpsArgs(',
  '                onSyncClick = onSyncLambda'
];
lines.splice(1079, 1101 - 1079, ...syncBlock);
fs.writeFileSync(p, lines.join('\n'), 'utf8');
console.log('sync+ops done');
