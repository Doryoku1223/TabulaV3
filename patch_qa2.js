const fs = require('fs');
const p = 'app/src/main/java/com/tabula/v3/MainActivity.kt';
const lines = fs.readFileSync(p, 'utf8').split('\n');
// 行 1144(quickActionEnabled) 到 1153(            },) — 0-based 1143..1152
if (!lines[1143].includes('quickActionEnabled')) { console.error('L1144 unexpected:', lines[1143]); process.exit(1); }
if (lines[1152].trim() !== '},') { console.error('L1153 unexpected:', lines[1152]); process.exit(1); }
const replacement = [
  '            quickActionArgs = com.tabula.v3.ui.screens.DeckQuickActionArgs(',
  '                quickActionEnabled = quickActionEnabled,',
  '                leftHandButtonX = quickActionButtonX,',
  '                leftHandButtonY = quickActionButtonY,',
  '                onQuickActionPositionChanged = { _, x, y ->',
  '                    quickActionButtonX = x',
  '                    quickActionButtonY = y',
  '                    preferences.quickActionButtonX = x',
  '                    preferences.quickActionButtonY = y',
  '                }',
  '            ),'
];
lines.splice(1143, 1153 - 1143, ...replacement);
fs.writeFileSync(p, lines.join('\n'), 'utf8');
console.log('replaced', 1153 - 1143, 'lines with', replacement.length);
