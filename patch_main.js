const fs = require('fs');
const p = 'app/src/main/java/com/tabula/v3/MainActivity.kt';
let d = fs.readFileSync(p, 'utf8');
const old = `            onNavigateToOtherAlbums = { otherAlbumsList ->
                otherAlbumsForNavigation = otherAlbumsList
                currentScreen = AppScreen.OTHER_ALBUMS
            },
            // 原图清理
            pendingCleanupCount = pendingSourceImageUris.size,
            onCleanupSourceImages = {
                scope.launch {
                    // 重新获取最新的待清理原图（用户可能又归类了新照片）
                    val cleanableResult = albumManager.getCleanableUrisForAllAlbums()
                    if (!cleanableResult.isEmpty && cleanableResult.sourceUris.isNotEmpty()) {
                        pendingSourceImageUris = cleanableResult.sourceUris
                        showSourceImageDeletionDialog = true
                    } else {
                        pendingSourceImageUris = emptyList()
                        Toast.makeText(context, "没有需要清理的原图", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            pinnedRefreshKey = pinnedRefreshKey,`;
if (!d.includes(old)) { console.error('caller anchor missing'); process.exit(1); }
const next = `            navArgs = com.tabula.v3.ui.screens.DeckGalleryNavArgs(
                onNavigateToOtherAlbums = { otherAlbumsList ->
                    otherAlbumsForNavigation = otherAlbumsList
                    currentScreen = AppScreen.OTHER_ALBUMS
                },
                onCleanupSourceImages = {
                    scope.launch {
                        // 重新获取最新的待清理原图（用户可能又归类了新照片）
                        val cleanableResult = albumManager.getCleanableUrisForAllAlbums()
                        if (!cleanableResult.isEmpty && cleanableResult.sourceUris.isNotEmpty()) {
                            pendingSourceImageUris = cleanableResult.sourceUris
                            showSourceImageDeletionDialog = true
                        } else {
                            pendingSourceImageUris = emptyList()
                            Toast.makeText(context, "没有需要清理的原图", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                pinnedRefreshKey = pinnedRefreshKey,
                albumCleanupInfos = albumCleanupInfos
            ),
            pinnedRefreshKey = pinnedRefreshKey,`;
d = d.replace(old, next);
fs.writeFileSync(p, d, 'utf8');
console.log('caller ok');
