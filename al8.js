const fs = require('fs');
const p = 'docs/AUTO-LOG.md';
let d = fs.readFileSync(p, 'utf8');
d = d.replace('本轮次序号：10', '本轮次序号：11');
const add = `
- r158(夜间续) / 主题0 折叠分支验通 / 播种 5 相册×2 条进回收站（备份原 2 条后合并推送）→ 清空弹窗实测**折叠行正确**：「Camera · 2 项 / Download · 2 项 / **另有 5 个相册 · 8 项**」+ 30 天提示（截图）；数据已还原（477 字节），探针清理 / docs only`;
const anchor = '- r145 / 主题1 bug排查';
if (!d.includes(anchor)) { console.error('r155 line missing'); process.exit(1); }
d = d.replace(anchor, add + '\n' + anchor);
fs.writeFileSync(p, d, 'utf8');
console.log('autolog ok');
