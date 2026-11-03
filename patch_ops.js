const fs = require('fs');
const p = 'app/src/main/java/com/tabula/v3/ui/screens/DeckScreen.kt';
let d = fs.readFileSync(p, 'utf8');

// 1) 签名：5 散参 → albumOps
const sigOld = `    onSyncClick: () -> Unit = {},
    lastAlbumActionName: String? = null,
    onHideAlbum: ((Album) -> Unit)? = null,  // 隐藏图集
    onExcludeAlbum: ((Album, Boolean) -> Unit)? = null,  // 屏蔽/取消屏蔽图集
    isAlbumExcluded: ((Album) -> Boolean)? = null,  // 检查图集是否被屏蔽`;
if (!d.includes(sigOld)) { console.error('sig anchor missing'); process.exit(1); }
d = d.replace(sigOld, '    albumOps: DeckAlbumOpsArgs = DeckAlbumOpsArgs(),');

// 2) 体内引用（ AlbumsGridContent 实参 4 行 + AlbumsGridContent 尾部 onSyncClick? 需查）
const reps = [
  ['                    onHideAlbum = onHideAlbum,', '                    onHideAlbum = albumOps.onHideAlbum,'],
  ['                    onExcludeAlbum = onExcludeAlbum,', '                    onExcludeAlbum = albumOps.onExcludeAlbum,'],
  ['                    isAlbumExcluded = isAlbumExcluded,', '                    isAlbumExcluded = albumOps.isAlbumExcluded,'],
  ['                    onSyncClick = onSyncClick,', '                    onSyncClick = albumOps.onSyncClick,']
];
let fail = [];
reps.forEach(([o, n]) => {
  if (!d.includes(o)) { fail.push(o.trim()); return; }
  // 只替换第一处（体内 AlbumsGridContent 调用），避免误伤
  d = d.replace(o, n);
});
if (fail.length) { console.error('body anchors missing:', JSON.stringify(fail)); process.exit(1); }
fs.writeFileSync(p, d, 'utf8');
console.log('sig+body ok');
