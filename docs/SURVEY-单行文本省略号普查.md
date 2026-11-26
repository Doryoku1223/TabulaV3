# 单行文本「有 maxLines、没 overflow」普查清单（r860 前置，纯只读）

> 起因：r859（并行会话）在 `ImageCard.kt` 上发现 —— `maxLines = 1` 不给 `overflow` 时默认 `Clip`，
> 320dp + 字体 2.0 下第二行内容被硬裁、**没有省略号**。
> 本文是全仓同族普查：`grep maxLines = 1` 共 **70 处**，脚本筛出「同一 Text 调用里 8 行内没有 overflow」= **19 处**，
> 再逐处看上下文判定。**只读，未改任何代码。**
>
> 判定口径：只有「显示用户数据（文件名 / 自定义名 / 可变长文案）且宽度被父级约束」才需要省略号；
> 固定短语、徽章标签、测量用途、注释里写明"宁可被裁"的不动。

## A. 真问题（建议改，纯加法零观感变化）

| 文件:行 | 显示内容 | 为什么要加 | 风险 |
|---|---|---|---|
| `RecycleBinScreen.kt:767` | **`image.displayName`**（回收站列表主行文件名） | 长文件名 / 带扩展名的截图名在 320dp 下被硬裁，用户认不出是哪个文件 | 极低：`maxLines=1` 已有，只补 `overflow` |
| `AlbumDropTarget.kt:322` | 归类面板目标 chip 的**图集名** | 图集名用户自定义，chip 在固定槽宽里 | 极低 |
| `AlbumDropTarget.kt:379` | 同上（选中态那支） | 两处是同一组件的两个分支，**必须一起改**，否则选中前后省略行为不一致 | 极低 |
| `CollectionPages.kt:229` | 「上次隔离有 N 项失败（多为 NAS 上已被移走/改名）」 | 全仓最长的一条提示语，右侧还有 `TextButton` 挤宽度 ⇒ 320dp+1.3 必裁，正好吃掉解释原因的后半句 | 极低，`weight(1f)` 已在 |
| `CollectionPages.kt:251` | 「隔离中 N / M 项…」 | 同族提示条，数字位数多时裁尾巴 | 极低 |
| `QuarantineScreen.kt:238` | 「N 项待删除 · 提交后无法恢复」 | 同族；「无法恢复」是最关键的警告词，不能被裁 | 极低 |

**建议一次做完这 6 处**（3 个文件），每处只加一行 `overflow = TextOverflow.Ellipsis` + 补 import。
与 r859 的 `ImageCard.kt` 是同一族，可以合成一条「牌堆/列表单行文本省略号补齐」。

## B. 边缘（可改可不改）

| 文件:行 | 内容 | 说明 |
|---|---|---|
| `NasDuplicateGroupsScreen.kt:1000` | 「12.3 MB · 4032×3024」 | 结构固定但字符数偏多，2.0 字号下可能碰到边界；改了没有副作用 |
| `DuplicateListScreen.kt:1088` | 哈希回填进度「已补齐 N / M」 | 有 `weight(1f)` + 右侧按钮，位数多时会裁；改了没有副作用 |
| `RecycleBinScreen.kt:779` | 回收站副标题「大小 · 删除时间」 | 与 767 同一行组，建议顺手一起加，保持同组一致 |
| `FixedTagBar.kt:261`、`358` | 用户自定义**标签名** | chip 是 wrap-content，若外层是横向滚动条则不裁；**动手前先确认父级约束**，别盲改 |

## C. 判定不改（有理由，别重复讨论）

| 文件:行 | 理由 |
|---|---|
| `MediaInfoSheet.kt:139` | 注释写明「不许折行：宁可被裁也不拆字」，是刻意取舍（"详情"两个字，永远够） |
| `JustifiedNoteText.kt:90/124/151/160` | 文本测量（`measurer.measure`）用的，不是显示 |
| `PhotoSearchScreen.kt:493` | 占位符「搜索全部照片」固定 6 字，任何宽度都够 |
| `NasDuplicateGroupsScreen.kt:343` | 校验状态文案，最长那条也在 chip 允许宽度内；且它是 `Column` 内整宽，不挤 |
| `NasDuplicateGroupsScreen.kt:917` | 徽章 label（「内容相同」/「内容不同」）固定 4 字 |

## D. 复现命令

```bash
python -c "
import os
for root,d,fs in os.walk('app/src/main/java'):
    for f in fs:
        if not f.endswith('.kt'): continue
        p=os.path.join(root,f); L=open(p,encoding='utf-8').read().split('\n')
        for i,l in enumerate(L):
            if 'maxLines = 1' in l and 'overflow' not in l:
                if 'overflow' not in '\n'.join(L[i:i+8]):
                    print(f'{p}:{i+1}')
"
```

## E. 验收建议

- 源码守卫：仿 `CardMetadataOverflowTest`（r859 新增）写一条，**只钉 A 组 6 处**所在的函数体
  （按函数体切片断言 `overflow = TextOverflow.Ellipsis`），不要做"全仓不许出现无 overflow 的 maxLines"——
  那会把 C 组的刻意取舍一起判红。
- 目视：模拟器 `wm density 540`（320dp）+ `font_scale 1.3`，看回收站一行、归类面板 chip。
