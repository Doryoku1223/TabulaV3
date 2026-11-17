# r587 收藏并入网格末尾 + 全页栅格统一（2026-11-17，已落地 432/0.55.84）

- 诉求：收藏瓦片孤行（r586 报障）。拍板：并入网格末尾；全页统一 12dp 边距/8dp 列距/圆角 12dp（含 NAS 段与段头）。
- 改法：CategorizedAlbumsView 双分支（Draggable/Simple）网格末尾画收藏格（weight(1f)+AppAlbumGridCard，不可拖/不可多选）；删独立 favorites item；nasHeaderIndex 不再 +1。
- 不变量：totalGridItems/maxGridIndex 仍按 orderedAlbums 算 ⇒ 收藏格永不是拖拽落点；手势代码零改动。
- NAS：GalleryTiles.spacing=8dp；四格 Row+weight+12dp padding；封面 aspectRatio(1f)+圆角12；段头 horizontal=12dp。memories 横幅卡保留 16dp（不在口径内）。
- 护栏：GalleryGridUnifiedTest 10 条（真渲染 bounds 几何 + 双分支签名/独立 item 已删/落点数学源码断言）。
- 验收：gate 1165/0/0/8、lint 0 Error、dex 224；模拟器浅+深像素 ✓（收藏与末图集同行同宽、列距 21px、段头左缘 32px）。
- 边界：NAS 四清单全 0 ⇒ 瓦片设备侧未渲染，几何靠 JVM 断言；长按拖拽 adb 注入复现不了（430/432 A/B 同失败 ⇒ 非回归），真机手感待手动验。
- 顺带：lq_ship.py 文件名版本硬校验（不符 exit 1 不复制），修 r585/r584 根包错标根因。