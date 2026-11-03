const fs = require('fs');
const p = 'app/src/main/java/com/tabula/v3/MainActivity.kt';
const lines = fs.readFileSync(p, 'utf8').split('\n');
// 行 1145-1151（1-based）= index 1144..1150：quickActionEnabled 到 preferences.quickActionButtonY = y
if (!lines[1144].includes('quickActionEnabled')) { console.error('L1145 unexpected:', lines[1144]); process.exit(1); }
if (!lines[1150].includes('preferences.quickActionButtonY')) { console.error('L1151 unexpected:', lines[1150]); process.exit(1); }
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
lines.splice(1144, 1151 - 1144 + 1, ...replacement);
fs.writeFileSync(p, lines.join('\n'), 'utf8');
console.log('replaced 8 lines with 11');
