# 夜间自动推进日志（2026-11-04 凌晨，接手自 r154 基线）

> 每轮一行：轮次 / 主题 / 结果 / 出货包。主题轮换：序号 % 4 → 1=bug 排查，2=UI/交互统一，3=代码结构，0=待验项模拟器验证。
> 07:00 后第一轮整理验收清单并暂停任务。

本轮次序号：**r229**（2026-11-06；回收站「关于删除」入口下线，203/0.53.55 已出货。⚠️ 设备目视仍一项没做到——模拟器已完全起不来，欠账见 HANDOFF §0.2 G 组；A4 已销账，剩 G7 真机两条目视）
> ⚠️ **换手先读 HANDOFF §0.2「未完成项总表」**：等拍板 A1–A3 / 等真机 B1–B4 / 模拟器可验 C1–C2 / 死链 D1–D3 / 环境 E。
> ⚠️ **G 组 = r226/r227 欠的设备证据**：G1 先修模拟器（qemu 活着但 adb 恒 offline，reconnect/kill-server/轮询都无效，**不要 -wipe-data**）→ G2 六项逐条目视深浅 → G3 选月卡顿 gfxinfo 前后对比 → G4 DeckScreen 两个 pool 留专项 → G5 类型折叠条是否并成一条等拍板。

## 日志
- r253(日间) / 用户拍板按推荐 / **A1+A2 双项落地**：A1=FilterChipMenu 未激活只显示维度名（一处构件改动，四清单+相册详情全部受益），五 chip 平铺第一屏、分组不再藏横滑第二屏（模拟器 NAS 独有清单目视 ✓）；A2=GalleryGrouping.labelOf 加 1971 守卫（归一后年份<1971 → 未知时间，DAY/MONTH/YEAR 同归，坏数据相邻自动并组）+3 单测。**两个挂了很久的待拍板项清零**。GATE **836/0/0/8**、aapt2 **225/0.53.77** / 两清-r253-拍板双项-0.53.77.apk（versionCode 225）
- r252(日间) / §0.4 #5 v1 / **NAS 内重复文件只读报告**：NasDuplicatePolicy（同字节 ≥1MB ≥2 份成组、wasted=(n−1)×单份降序）+4 纯单测；数据源=nas_dir_snapshot_file（r199 B′ 快照副产物，零额外请求，时点数据如实标注）；NasSyncViewModel.loadNasDuplicates + NasSyncScreen NasDuplicateReportRow（TailProbeRow 同款，组路径展开+红线文案「NAS 侧只读」）。**边界**：手机↔NAS 已对齐副本也会成组（本该同步管，报告不替用户决定）；NAS 红线全程只读。**UI 目视未成**（导航遇 r215 恢复态叠影+误退桌面），4 单测+编译背书，挂账下轮。GATE **833/0/0/8**、aapt2 **224/0.53.76** / 两清-r252-NAS内重复报告-0.53.76.apk（versionCode 224）
- r251(日间) / §0.4 #4 v1 / **视频重复查重**：VideoDuplicatePolicy 保守口径（时长秒级+分辨率+大小±2% 三要素，转码副本故意不抓；≥1MB 门槛防探针噪音；组内贪心聚簇、按可释放空间降序）+6 单测；重复清单「照片/视频」模式切换，视频模式=报告式组列表（首帧+成员逐个移入回收站+建议保留最大+可释放汇总）。**教训**：批量文本补丁里两个 replace 共用一个写盘——前一个 assert 失败会连累已成功的 replace 不落盘，拆开跑。GATE **829/0/0/8**、aapt2 **223/0.53.75**；模拟器视频模式组卡实测（探针同规格致组偏大，命中率待真机）/ 两清-r251-视频重复查重-0.53.75.apk（versionCode 223）
- r250(日间) / §0.4 #8 / **回收站自动过期**：RecycleExpirePolicy 纯策略（deletedAt ∈ [1,cutoff) 左闭右开、30 天整不算、遗留 0 不猜）+4 单测；AppPreferences.recycleAutoExpireEnabled 默认开；触发点=打开回收站页（非冷启，系统批量删除确认不突袭）单次守卫；走 commitTrashDelete 既有链路（去向跟随既定 recycleDeleteMode）+Toast 可见；回收站页顶栏下紧凑 Switch。**取舍**：默认开（用户拍板）但系统确认框行为待真机目视。单测 +4（首轮抓 Uri 需 Robolectric/缺参/边界差一）。GATE **823/0/0/8**、aapt2 **221/0.53.73** / 两清-r250-回收站自动过期-0.53.73.apk（versionCode 221）
- r249(日间) / §0.4 #2 / **清理战果统计**：CleanupStatsStore（prefs 只增不减）累加点在 softDeleteToRecycleBin 尾端（全 App 软删一条链一处累加）；重复清单空态两行「累计清理 N 张·X MB」「回收站现存 M 张·待释放 Y MB」（recycleSnapshot 由 deletedImages 现算传入，彻底删除后下降）。单测 +2。GATE **819/0/0/8**、aapt2 **220/0.53.72** / 两清-r249-清理战果统计-0.53.72.apk（versionCode 220）
- r248(日间) / 用户追问恢复通道后拍板方案 A / **已处理记录持久化（跳过/保留不再复活+可恢复）**：新 DuplicateHandledStore（独立 prefs，skip=组 id/keep=pairId 两键排序拼接，删除不进存储——回收站过滤天然管）；DuplicateListScreen handledRecords 单一事实源、keepBoth/skipGroup 写入、反馈区右侧「已处理 N」入口、EmptyState 恢复按钮；新 HandledRecordsDialog（缩略图+决定徽标+重新处理+全部重置带确认，失效记录置灰）。单测 +5。**端到端**：跳过→prefs skip→force-stop 重开 9→4 对+入口→恢复页→重新处理→prefs 空数组+组回队列 9 对。GATE **817/0/0/8**、aapt2 **219/0.53.71**；真机 218/219 均未装（tls 掉线挂账）/ 两清-r248-已处理持久化-0.53.71.apk（versionCode 219）
- r247(日间) / 用户三报 / **重复清单：组复活根因修复 + 1× 水平切组 + 全屏换统一查看器**：①「整理过的组再次出现」实锤=MainActivity:2024 传未过滤 allImages（软删照片仍在查重池，r114 过滤在本页漏网）→ 改 visibleImages，实测 12→10 对不再复活；②PairZoomPolicy 加 horizontalSwitch 纯函数（+2 单测，阈值 90px 与删除 180 分离），ZoomWindow Initial-pass 水平主导消费+收尾报方向，父级 cursorIndex 翻看游标（切组不处理、处理后原位、夹回界内）——实测左滑 zz-b2→zz-b3、右滑首组钳位；③删自绘 FullScreenCompare+PairInfoBar（-165 行）换 **SwipeableViewerOverlay**（信息胶囊/缩放/上滑删除提示与全 App 同套），删除→关查看器+deleteOne 软删链路，实测上滑删 10→8 对+撤销条。GATE **812/0/0/8**、aapt2 **218/0.53.70**；真机 217 已装、218 未装（tls 息屏掉线；X4-50 是 TV 项目设备别装）/ 两清-r247-重复清单切组与查看器统一-0.53.70.apk（versionCode 218）
- r246(日间) / 用户三处反馈 / **重复清单排版三修**：①信息条文件名 maxLines 2→1（叠底条+全屏 PairInfoBar 同步）②渐变内边距 20/8→10/6 收窄 ③底部 Row 加 navigationBarsPadding + spacedBy/Spacer 左聚改 **SpaceEvenly 均匀居中** + CapsuleAction 加大（Body 字号/16×12 内边距/圆角 20）。**版本插曲**：首轮误沿用 r245 的 216/0.53.68，已抬 217/0.53.69 重出。GATE **810/0/0/8**、aapt2 **217/0.53.69**；模拟器深浅各一遍（文件名一行/渐变贴字/三胶囊均匀居中抬离手势条，crash 0）。真机手势条观感与超长文件名截断未验 / 两清-r246-重复清单排版优化-0.53.69.apk（versionCode 217）
- r229(日间) / bug 排查（用户报障）/ **回收站「关于删除」入口下线**：他问「右上角那个『关于』是不是可以删掉了，里面说法有问题」—— 判断对了。帮助文案写「从回收站删除的照片会被直接删除，**不会经过系统相册的「最近删除」**」，而**同一个屏**的清空确认框写「把这 N 项**移入系统相册的「最近删除」**…30 天内还能恢复」、单张删除框标题就是「移入系统最近删除」，Activity 层真链路也是 pendingTrashChoice → commitTrashDelete(targets, TrashDestination.SYSTEM)（MainActivity.kt:2043-2066）。**同一种操作在同一屏两种说法** = §10 第 13 条那类病，只是这次错的是文案不是代码。**选删不选改**（理由留档）：正确去向已经在每个动作弹窗自己里写清了，这条常驻入口不承载独有信息、只承载过期复述，第二段"OPPO 云同步灰色占位图"还是上游 Tabula 场景（本机没有云相册）—— 改正=留一个会漂移的第二真源，删=少一处。删干净：按钮+HelpOutline import+onHelp 参数与调用点+showHelpDialog 状态+整个对话框，grep 四类关键词 0 命中；另查 不会经过系统相册|会被直接删除|灰色占位图|OPPO 云服务 全 main 0 命中（假话没有第二个副本）。RecycleBinScreen 1081→**1056 行**。GATE **748/0/0/8**（无新增单测：删的是静态文案与入口，去向一致性由既有 RecycleClearSummaryTest 与 r185 文案链路守着）、dex 最高 **232**、aapt2 **203/0.53.55** / 两清-r229-回收站关于删除入口下线-0.53.55.apk（versionCode 203）。⚠️ **唯一需要目视的**：顶栏 SpaceBetween，去掉一枚 IconButton 后**分组/清空按钮位置会跟着挪**，模拟器仍起不来 → 没看过，已并入 §0.2 G7。**工具坑入库**：用 python 逐行改文档时在 `for i,L in enumerate(lines)` 里 insert → 条件再次命中同一行 → **无限循环烧到 CPU 180s+ 才杀掉**（文件没写坏，写盘在循环之后）。改文档一律用字符串 replace，或先算好下标再改，**不要在遍历中插行**
- r228(日间) / 用户「那就锁竖屏」/ **横屏方案①：锁定竖屏（Manifest 一行）**：A4 定案销账。改动只有 .MainActivity 加 android:screenOrientation="portrait" —— 以前清单里只有 configChanges、没有任何方向声明，Activity 跟传感器转，这就是"横屏基本不可用"的根因。**横屏看视频那条路刻意保住**：LandscapeFullscreenEffect(MediaInfoSheet.kt:649-668) 在运行时写 activity.requestedOrientation=SENSOR_LANDSCAPE，**运行时值覆盖清单初值**，退出时按 originalOrientation 恢复；锁 portrait 后那个原值就是 PORTRAIT，所以「全屏看横屏视频→退出回竖屏」不受影响，configChanges 保留（那条通路不该重建 Activity）。**证据走打包产物而不是读代码**（清单属性没法在 JVM 单测断言、又没设备）：aapt2 dump xmltree --file AndroidManifest.xml 在成品包里读到 android:screenOrientation(0x0101001e)=1（1=SCREEN_ORIENTATION_PORTRAIT）挂在 com.tabula.v3.MainActivity 上、configChanges=0xda0 仍在。本轮**零 Kotlin 改动**，寄存器实测仍 232/222/215。GATE **748/0/0/8**（无新增单测，理由如上）、aapt2 **202/0.53.54** / 两清-r228-锁定竖屏-0.53.54.apk（versionCode 202）。⚠️ **真机两条目视未做（§0.2 G7）**：① 转横屏 App 不再跟转 ② 查看器「全屏」看横屏视频仍能横、退出回竖屏 —— 第②条是本轮唯一有回归风险的点（originalOrientation 现在读到 PORTRAIT 而不是 UNSPECIFIED），代码推理没问题但**没在任何设备上看过**，所以"视频全屏仍能横屏"目前只是代码级承诺。模拟器仍完全起不来（qemu 在、adb 恒 offline；重启后 qemu 直接退出、日志无 error）
- r227(日间) / 用户两点改动 + 一个大方向 / **图集·时间·NAS 三段筛选统一成一条折叠条 + 分段控件补图标 + 横屏摸底**：①改前三个 Tab 三种形态（图集与 NAS 是「时间行+类型行」两排 chip 全展开；时间是 r222 快筛条 + r226 类型条**两条**折叠条）→ 现在每个 Tab 只有同一条「筛选 ⚙」，展开后内部才是「时间」组+「类型」组；收起时条上回写生效筛选（「筛选 ⚙ 时间：今天 · 类型：实况 ▼」，时间 Tab 多段写「时间：2 段」），收起来也看得见当前范围。参数收口：删掉 skipTimeRow/foldTypeRow 两个开关换成一个 monthMode，时间预设点选语义改由调用方给（onPickTimePreset）——**顺带修掉他没说但同源的隐患**：时间 Tab 里点「今天/往年今日/随机一天」以前不会清掉已选的段（只有「全部」清），「段+预设」两套并存谁赢说不清；现在一律清段并写 cleanup_periods=null。扫描那一行**刻意留在折叠条外**（它不是筛选，收进去会让"扫不扫"变成点两下才找到）。②图集=Icons.Outlined.Image（全 App 照片/图集词汇：在图库中查看/图集标签管理/NAS 清单都是它）、时间=DateRange（History 已被 r198 同步历史报告占了，同一枚图标不该表示两件事）；文件里那枚 CalendarMonth 只活在零调用点死 UI（D1），不算在用词汇。四段现在都有图标。③**横屏只摸底、代码一行没动**（开放需求要先摊方案 + 新交互先出效果图）：AndroidManifest.xml:61 只有 configChanges、**没有任何 screenOrientation** → 全 App 跟传感器转，而全仓只有 3 个文件知道横屏（MediaInfoSheet/SwipeableViewerOverlay/ViewerOverlay），LandscapeFullscreenEffect 是给视频全屏主动请求横屏的、不等于页面适配；已定位撞车点 ViewerInfoSheetHeight=380dp 固定高（横屏可视高约 360–420dp，抽屉一开盖住整屏）+ CardStack.kt:285-300 三个按屏高百分比的滑动阈值（横屏屏短→阈值变小→上滑删除/下滑归类更易误触）。三方案摊进 §0.2 A4（①锁竖屏 ②只修关键页 ③全 App 响应式）。GATE **748/0/0/8**（本轮无新增单测，改动全在 Composable 布局层）、dex 最高 **232**/222/215/214、aapt2 **201/0.53.53** / 两清-r227-筛选统一折叠条与Tab图标-0.53.53.apk（versionCode 201）。⚠️ **设备目视仍一项没做到**：模拟器已**完全起不来**（上轮 qemu 活着但 adb 恒 offline；杀掉重启 headless 后 qemu 直接退出、日志停在 INFO 无 error 行；本轮 adb devices 列不到任何设备）→ ①②零截图、横屏只有代码级证据。**在这台机器修好模拟器之前，任何 UI 轮次都只能交"代码+门禁"，不许写"已验证"**；修不好的话验收要挪到真机（现停 189/0.53.41，落后 12 个版本）
- r226(日间) / 用户一次报的六项打磨 / **整理范围：NAS 说明换行 + 时间 Tab 改名/折叠/页边距/chips 一行/日历辨识度 + 选月卡顿**：①NAS 段「（只读，不动任何文件）」拆两行（同字号 Caption，不做二级字号装饰）②分段控件「月份」→「时间」（全仓仅此一处用户可见字面量）③类型行收进折叠条（外观与 r222 快筛条一致；chip 本体抽成一份 typeChips lambda 两处共用；收起时条上回写当前类型）④时间 Tab LazyColumn contentPadding=24dp 与固定区齐平（以前贴屏幕两边；空态文案自带 24dp 同步去掉免叠成 48dp）⑤卡顿三处确定性削减：CleanupScopeFilter 把段起止毫秒提出内层循环（以前**每条目 × 每段 × 2 个 Calendar**）、daysInMonth 换 java.time.YearMonth、非图集 Tab 不再派生 scopedCountByBucket/displayAlbums（全库 groupingBy+排序）⑥chips 从每段一行改成一行 horizontalScroll ⑦日历日期=白字粗体+深色胶囊、张数=accent 胶囊带「张」（以前两个都是裸数字）。**+4 条多段筛选单测**（这条分支以前筛选层零覆盖，而本轮改的恰好是它）。GATE **748/0/0/8**、dex 最高 **232**、aapt2 **200/0.53.52** / 两清-r226-时间Tab五项打磨-0.53.52.apk（versionCode 200）。⚠️ **设备目视一项没做到**：emulator-5554 全程 offline（qemu 进程活着 341MB、adb reconnect/kill-server/15 次轮询 boot_completed 全无效、三份 adb 版本一致排除打架）→ ①–⑦ 无截图、卡顿无 A/B 数字，**不许写"已验证"**；DeckScreen cleanupPool/deckPool 两处主线程全库筛选本轮没动（改异步会破坏「面板张数与进牌堆同源」，留 G4）
- r225(日间) / 死链拆除 / **月份单选通路退役（DeckScreen 死状态清理）**：删 startMonthCleanup 整函数（95 行零调用）+ selectedCleanupMonth/isMonthCleanupMode 状态与全部响应分支（两个 LaunchedEffect 双分支/下一批/完成态/albumCleanupName/三处重置行，grep 零残留）。DeckScreen **2224→2102 行**，月份整理语义单一路径=periods 虚拟图集。**退役后端到端复验一致**（首卡 11/4、批次 11 张、crash 0）。GATE **744/0/0/8**、dex 242→**232**、aapt2 **199/0.53.51** / 两清-r225-月份单选通路退役-0.53.51.apk（versionCode 199）
- r224(日间) / r222 第 3 轮 / **三级下钻端到端收官（docs only）**：开始整理进牌堆 ✓（虚拟图集「范围 11/1–11/4、11/6–11/30 等 2 段」、首卡段内 11/4、批次图片 11 张）；chip ✕ 单删 ✓（「11/1–11/4」消失留「11/6–11/30」）；清空回归 ✓（chips 全消+prefs 0 条+按钮消失）。浅色月 Tab 截图未拍成（切主题时机落牌堆页），组件全参数化背书如实记。遗留：DeckScreen 死状态（selectedCleanupMonth 单选通路无入口）留专项、buildMonthInfos 保留等反馈、真机 198 补装+人手手感。**r222 三轮全部完成** / docs only
- r223(日间) / r222 第 2 轮 / **月份 Tab 三级下钻 UI 落地**：新 MonthDrilldownPicker（年横条+12柱分布/月 4×3 沉浸封面网格/日热力日历，点月卡多选整月、点日拆段、长按拖选重设、G1 chips 单删、G3 一次聚合+Coil 降采样）；固定区精简（月份 Tab 隐藏时间行+快筛折叠条）；DeckScreen 换 onStartPeriodsCleanup 虚拟图集+启动恢复 prefs（决策④闭环）。**实测**：年行柱状/点卡选中 128 张同源/点 5 日拆段 127 张/重启恢复两 chips+127 张全过。**教训**：「网格消失」三轮误判=注入坐标忘 ×1.187+prefs 恢复推低布局——持久化会改变布局，注入前必须重截基准帧。GATE **744/0/0/8**、dex 242→233/215、aapt2 **198/0.53.50** / 两清-r222b-三级下钻UI-0.53.50.apk（versionCode 198）。第 3 轮=开始整理进牌堆端到端+chip单删+双主题+死状态清理
- r222(日间) / 用户拍板开工 / **月份 Tab 三级下钻第 1 轮：时间段数据层**：设计原型三轮迭代定稿（年横条+12柱/月沉浸网格/日热力+标签回显+空月沉底+G3），五决策点按推荐。新 `TimePeriod`（统一日区间表示，整月=1..月末；normalize 同月合并；serialize `y|m|lo|hi;…`）；CleanupScope 加 periods（非空时 RANGE 按多段并集，空退回单区间）；AppPreferences 加 cleanup_periods 持久化（重开恢复）。单测 8 条（首轮抓 deserialize 未钳制/Robolectric 两处）。GATE **744/0/0/8**、dex 242、aapt2 **197/0.53.49**；冒烟 0 崩溃。第 2 轮=三级下钻 UI+G3 / 两清-r222-时间段数据层-0.53.49.apk（versionCode 197）
- r221(定时) / 主题1 bug 排查 / **浅色底栏补验未成（注入时序），App 无 bug（docs only）**：两次尝试均未达——①fling 打到导航栏回桌面（浅色切换器 y=2157）；②tap「图库」落在冷启动恢复动画期间的桌面上把焦点切走（topResumed=launcher 且 crash buffer/main log 无 FATAL——非 App bug）。浅色与深色同代码路径（r210 深色已实锤），浅色留真机目视或 scrcpy 类工具。新时序教训：注入前先截一帧确认页面就绪（冷启动就绪时间波动 16–24s+）。深色已恢复 / docs only
- r218(定时) / 主题2 UI 统一 / **「叠影现象族」终版定案——非 bug，专项关闭（docs only）**：代码证据当场找到——回收站是 **StaggeredGrid 瀑布流**（:304），瓦片 aspectRatio=(width/height).coerceIn(0.5,2)（:655），w1.png（1080×2400）钳到 0.5 → 1:2 高瓦片≈2 格，与 r217 bounds 量测完全吻合。r210-r217 全部观察=瀑布流里一张 2023 界面截图素材的正常竖图渲染+视觉错位感。**五轮误判根因：没第一时间读布局模型代码**。教训终版入库：UI 观感异常先查布局模型再看数据 / docs only
- r217(定时) / 主题1 bug 排查 / **叠影排查再收敛（docs only）**：r215「dump 实锤双层叠影」勘误——该 dump 仅 11KB 且「2026 Nov」与同时刻截图矛盾，系 **uiautomator 幻影缓存老坑第三次重演**。真现象收敛：回收站网格里 w1.png（2023 界面截图素材）的**竖长瓦片跨 2 行**（bounds 量测：宽 1 格高 683px≈2 格），若非 span 设计即为低危视觉 bug——日间结合网格实现专项，夜间不碰。教训：dump 与截图矛盾时两者都不可单独采信；同一现象三轮误判后整体转日间 / docs only
- r216(定时) / 主题0 待验项验证 / **r196 探针自检 + r163 眼睛开关双销账（docs only）**：NAS 同步页点「抽样检测实况（200 项）」→ 回执「没有需要测的项：命名规则已认出全部实况或没有够大 jpg 可测」——稳态闭环（已测结论持久化不重测+命名优先+回执如实），r196 两缺口全销。顺带：图集标签管理点 Camera 行眼睛→行变暗+闭眼（r163 挂账销，拖动手势接管后眼睛可点实锤），已复原。环境：模拟器又崩溃重启一次（data 完好）；叠影本轮未复现（间歇性）；冷启自动扫描 22:02 正常。**坑再犯：截图坐标忘 ×1.187 两次点错行** / docs only
- r215(定时) / 主题3 代码结构 / **探针图清理 + 冷启动双层叠影实锤（docs only）**：根目录无 bucket 图像 24→1（保留回收站引用的 w1），r172/r208d 等连拍残留全清。**模拟器中途崩溃重启**（AVD 冷启恢复，mock 三 node 存活）。**冷启动叠影实锤**：重启+重装+force-stop 后冷启动仍现「回收站页+牌堆页」叠加（dump 两层文本共存：回收站/5 项待处理 + 2026 Nov）——勘误 r213 第二版（查看器解释只覆盖 2/5 帧），**真 bug：导航状态恢复层叠**，数据源里 2023-10-12 卡与「剩余 2125」仍未定位，日间专项、夜间不碰。**请用户真机留意同类叠影并截图报障** / docs only
- r214(定时) / 主题2 UI 统一 / **「隔离区牌堆混叠」最终定案（docs only）**：r213 破案被推翻（s*.png 删后画面仍在）→ **pull w1.png 看内容定案**：回收站第 4 项 w1.png（829KB）内容=「NAS·隔离区」牌堆界面的完整截图（2023-10-12 顶栏/2125 张/上滑提示 1:1）——回收站查看器全屏显示这张「旧界面截图」素材（r125-r132 时代测试用真机截图，当时真机隔离区恰 2125 项，与历史 2126 差 1 吻合）。**零 bug 零幽灵数据**；勘误链终版 r210 未定位→r213 s 系列（方向对归因不全）→r214 w1 pull 闭环。**教训终版：pull 文件看内容是唯一定案手段，别靠 grep 反推**。r196 自检按钮再顺延 / docs only
- r213(定时) / 主题1 bug 排查 / **「NAS·隔离区 2125」破案（docs only）**：决定性证据=三个字符串（剩余 N 张待整理/上滑放回原位/NAS·隔离区）在渲染代码 0 命中——「隔离区牌堆」实为**查看器里打开的 2023 年历史截图 PNG**（MediaStore 根目录 s.png~sx.png 共 10 张 1080×2400 探针素材，内容=当年真机隔离区界面，2125 是截图像素；与真实 UI 1:1 肉眼难辨）。**勘误 r210/r212**：无幽灵数据、无三源不一致，App 隔离数据链全程自洽；r212「池子=mock QA」亦勘误（页码 5 是截图批次）。**教训：截图 PNG 当测试素材会与实机 UI 混淆——dump 与截图不一致正是破案线索（dump 读真实 UI 树）**。s 系列 10 行+文件已清；根目录尚有 z1/nas1/v1 等探针 PNG 留下轮清 / docs only
- r212(定时) / 主题0 待验项验证 / **「NAS·隔离区 2125」深挖（docs only）**：新证据页码「2/5」与「剩余 2125 张」同屏——**三源不一致 bug 实锤**（页码池 5 / 计数池 2126 / 卡片内容 2023 PNG 三者互斥）。池子实锤=mock QA（PROPFIND 实测 4 个 mp4，第 5 疑为历史会话 MOVE 遗留）；排除清单：quarantine_count=0、无 QUARANTINE 行、快照表 mock 228、ListCache TTL 30s、logcat 无痕。未查：NasDeckScreen 内部 index/计数绑定的 state 分歧。全程零写操作 / docs only
- r211(定时) / 主题3 代码结构 / **AlbumUsageTracker 类型撒谎修复 + 挂账考古**：r207 保留清单里唯一真隐患销掉——`optString("sessionId", null)` 把 null 塞非空参数（编译器推 Nothing?），运行时行为其实对；改 `optString().ifEmpty { null }` 严格等价（写侧 null 不写键，缺键/空串⇔null，推理留档注释）。挂账考古：r187 死弹窗 r199 已清（1318 行留档，现存 showHideConfirm 是活代码别误删）。GATE **736/0/0/8**、dex 242、aapt2 **196/0.53.48**；模拟器冒烟正常 / 两清-r211-类型警告修复-0.53.48.apk（versionCode 196）
- r210(定时) / 主题2 UI 统一 / **mock NAS 数据解锁五项历史待验 + 失实文案修正**：r190/r173/r174/r196/r195 当年全卡「模拟器清单为空」，实际 r197 起 mock NAS 就有 228 项数据没人回头验。补验：Live 角标 ✓（228 项全带）、实况筛选「103/228」✓、多选底栏浮层 ✓（深色；浅色注入错位未拍成如实记）、NAS 段头 ✓；**r190 分组 chip 藏在横滑第二屏**（发现性问题记待拍板）。**文案修正**：CollectionScreen:435「NAS 侧判不了筛不出来」是 r195 旧文案，与 r196 后行为矛盾（实测筛出 103）——如实化。**未定位转下轮**：误入「NAS·隔离区」牌堆见 2125 张（2023 年 PNG），但 quarantine_count=0/无 QUARANTINE 行/快照表干净/PROPFIND QA 404/数据源实时无缓存——来源未定位，全程零写操作。GATE **736/0/0/8**、dex 242、aapt2 **195/0.53.47** / 两清-r210-四清单验证与文案如实-0.53.47.apk（versionCode 195）
- r209(定时) / 主题1 bug 排查 / **年月选择器年份下限修真机可达性**：审查 r204 新代码发现年份横滑写死 thisYear-10（最远 2016）——真机更早老照片选不到，且 ‹ › 切到更早年份后当前年不在年份行里。修：下限放宽 thisYear-30 + viewYear 动态含进列表（当前年任何情况可见可选）。GATE **736/0/0/8**、dex 242/160、aapt2 **194/0.53.46**；模拟器实测 1996 行首/动态包含/回位。顺带排查记录非 bug：11/6 角标 1→13 与库 13339→13351 系 mock NAS 刷新探针 mtime；牌堆「2026 Oct 14 张」= 日期模式顶栏+未归档池，正常 / 两清-r209-年份下限放宽-0.53.46.apk（versionCode 194）
- r208(定时) / 主题0 待验项验证 / **「扫描中」进度帧目视达成（docs only）**：先定量证明连拍法不可达（模拟器扫描窗口 331–519ms、exec-out 截图 ~400ms/张、冷启动交互 ~15s，37 张连拍全错过）→ 换**设备端连拍**（tap & sleep 0.15 + 设备内 for screencap，~330ms/张）命中 331ms 窗口：帧 0 =「正在扫描 2000 / 13339 （14%）」+ 进度条 14%，帧 1 = 扫完回执——r201 挂账的进度反馈端到端目视闭环（实际文案比 spec 201 记的更详细）。chip 的「扫描中 N%」小字 hint（仅首次安装首扫出现）如实留白不抢拍。scan_meta 缓存在 media_features.db（run-as+sqlite3 可清）入备忘 / docs only
- r207(定时) / 主题3 代码结构 / **编译警告清仓（主源码 20→15，余下全为有意保留）**：考古更正——r161 的 6 死符号 r199 已清完（留有标记注释）、r187 死弹窗代码中已不存在，别重复清理。清掉：恒真判空 3 处（onUpdateAlbum 非空参数直通、isXxxCompleted 条件顺序）、多余 !!/?. 11 处（DeckScreen 3/CardStack 2/SystemAlbumSyncManager 8/NasSyncScreen/CalendarRangePicker）、AutoMirrored 图标 7 处。**教训：警告清单要 --rerun-tasks 全量编译才报全，增量只报部分文件**。保留 15 处行为风险类（Room 迁移/EXIF 旧 API/BitmapFactory/AlbumMapping 标记/AlbumUsageTracker Nothing? 待专项）。GATE **736/0/0/8**、dex 242/160/175、aapt2 **193/0.53.45**；模拟器冒烟启动正常 / 两清-r207-编译警告清理-0.53.45.apk（versionCode 193）
- r206(定时) / 主题2 UI 统一 / **月份文案对齐全 App 标准 + 模拟器探针清理**：r204 新代码 UI 走查（字号/蓝色/角标 scrim/色板全合规），唯一实锤=月历头「2026 年 11 月」带空格，而 GalleryGrouping 组头与 MonthInfo.displayName 全是「2026年11月」——统一为无空格（月历头+年月选择器格子），纯文案零行为。顺手清 r205 挂账的根目录 4 条无 bucket 探针视频（MediaStore 复查 0 残留，库 13343→13339、月历角标/本月张数自洽）。GATE **736/0/0/8**、dex 242/160、aapt2 **192/0.53.44**；模拟器深色确认新文案（纯文案按口径不跑双主题）/ 两清-r206-月份文案统一-0.53.44.apk（versionCode 192）
- r205(定时) / 主题1 bug 排查 / **r204 影响面回归巡检 + spec 断档误判更正（docs only 零代码）**：crash buffer 0 条、last-crash 停在 11-02 旧版；图集 Tab RANGE=11/4 过滤与月历角标同源（9 张）✓、11/3 空态查实=4 条历史探针视频 bucket=NULL 在根目录（非 bug）；NAS Tab RANGE chip+四清单过滤 ✓；月份 Tab scope 高亮恢复/「开始整理 · 9 张」同源/空月下月历仍在 ✓。**更正 r203 的错误记载**：「spec 断档 r197–r202」是误判（当时只凭交接快照没核实，六条全在档）——教训：写「缺档」结论前先 grep 原文。模拟器根目录 4 条无 bucket 遗留视频留待后续轮清理 / docs only
- r204(日间) / 用户报月历四问题+要求整合 / **月历并入月份 Tab（用户三选一拍板 A）+ 体验四修**：删 r203 全屏 Dialog，`MonthCalendarCard` 内联月份 Tab 顶部（缩略图撑满格子/无底部留白/点标题就地选年月）；**手势三态**=点一下单日、长按拖框范围、普通滑动滚列表（r203 版从月历起手滚列表会误写 scope，实测踩中 11/11-11/18）；框选立即写回 scope，未点整月也能「开始整理」整个范围（DeckScreen 虚拟图集 imagesOverride 同路合批）；时间行 RANGE 显示可清 chip；**封面两修**=视频 URI 过不了 BitmapFactory（r194 混排副产物，TimeItem 加 isVideo 只取图做封面）+ 纯视频天角标独立显示；范围筛空时月历仍在（能直接换日期）。GATE **736/0/0/8**（+6）、dex DeckScreen 242 / MonthCalendarCard 242→**157**（拆 YearMonthPicker/CalendarDayCell）/ ScopePage 175、aapt2 **191/0.53.43**。模拟器深浅双主题全链路：点选/清除/年月跳转/记住上次/开始整理进牌堆（4 张、首张 2026-11-03）全过。**坑**：adb input swipe/draganddrop 长按确认时已滑过格边界，注入起点恒偏一格——tap 与 drag 同 dayAt 已验，真机人手无此问题 / 两清-r204-月历并入月份Tab-0.53.43.apk（versionCode 191）
- r203(日间) / 用户回归「先把时间日历做了」/ **时间日历页（方案 A 月历网格）——收上一任 r203 半成品**：上一任已写 `CalendarRangePolicy`（纯函数+13 单测）、`CalendarRangePicker`（全屏 Dialog 月历拖选/封面/张数/切月/记住上次）、`AppPreferences.calendarSelectionRaw`、`AlbumCleanupScopePage`「选日期」chip，缺 RANGE 过滤分支+门禁+验证+提交。本轮：`NasBacklogCountsCalc.timeOk` 补 `TimePreset.RANGE`（带 rangeStart/End>0 防御）→ NAS 四清单与本机同口径；GATE **730/0/0/8**（+13）、dex `DeckScreen` 242 不变 / `CalendarRangePickerDialog` 58、aapt2 **190/0.53.42**。模拟器深色全链路实测：拖选 3→5 号（中途「已选 2 天 · 13 张」→松手 3 天 13 张）、应用后 chip「11/3 – 11/5」图集过滤生效；force-stop 重启后月历记住 2026年11月+3/4/5 高亮（scope 回「全部」与其他预设一致，非回归）。**坑**：截图坐标×1.2 换算忘了一次点偏。~~spec 断档 r197–r202~~（r205 更正：**误判**——当时只凭交接快照没核实，spec 197–202 其实齐全，见 205 轮巡检）。浅色截图+真机 190 补装待做 / 两清-r203-时间日历月历网格-0.53.42.apk（versionCode 190）
- r200(日间) / 用户「把Nas批次还没有做完的一起弄了」/ **NAS 批次收官：⑤系统通知 + ④后台周期扫描 + ⑥断点续传**：按 §10 第 8 条先摊 4 问，用户拍板只做 ⑤④⑥，④ 选 **WorkManager 真后台周期**（不是轻量条件开关），⑤ 扫描完成+大批差异且后台才发可关，⑥ 手动「继续上次」。落地：加 `work-runtime-ktx:2.9.1`（本机缓存已有）、`NasBackgroundScanWorker` **只调 scanAndPlan 只读扫描**（绝不 apply/execute/rebase/cleanBacklog）、`NasScheduleManager` 唯一周期任务（6/12/24h + 可选充电/非计费网络）、`NasSchedulePolicy.isWithinWindow` 跨午夜时段二次判；`NasNotifier` 建 `liangqing_nas_scan` 渠道发两条通知（≥50 差异才发第二条）、Android 13+ 打开开关时请求 POST_NOTIFICATIONS；`SyncExecutor` 加 `onActionDone` 逐身份记键，只存「已完成键+总数+起始时刻」不序列化旧计划，续时**重扫再跳过**，24h TTL，默认不动。**设备实测**：开关打开 → `JOB #u0a218/0 / Requires: charging=true` 排期；`cmd jobscheduler run -f` 强制跑 → `Worker result SUCCESS`、`nas_scan_report` 4→5 行、通知「NAS 后台扫描完成」+「发现 2791 项差异待核对」、全程零写操作；断点卡片按 §11 注入显示「上次执行到 3/8」后还原（checkpoint 0 / 开关关 / 凭据临时文件删）；深浅各两张截图。GATE **691/0/0/8**（+17）· 全 dex `DeckScreen` 242 不变 · aapt2 **187/0.53.39** · 两清-r200-NAS批次收官-0.53.39.apk。⚠️ **真机收尾掉线未装 187**（仍是 186），真机后台准时性/通知观感/真实中断续传未验；②冲突策略可视化、⑨格式白名单当时未点名，若用户说「全部」要先问。
- r199(日间) / 用户「回来了，仔细阅读 docs，接着干，不清楚多问我」/ **⑧ 目录健康检查（用户拍板：挂历史明细展开 + 显式 Migration 3→4）**：按 §10 第 8 条先摊方向+提问再动手，两轮共 6 问无一处代选。落地：`nas_scan_report` 加 `prunedDirs/problemItems` 两列、库 3→4 写 `MIGRATION_3_4` 两条 ALTER（`fallbackToDestructiveMigration` 保留但显式迁移优先，旧历史不清）、`recordScanReport()` 落 `prunedDirectories/scanProblems`、`NasHistoryScreen` 明细二级展开「目录核对」。**迁移物证**：装前手工插 1 行旧 v3 报告 → 装后 `user_version 3→4`、装前 3 行全保住、新列空串不编造、冷启动新增行写入 `Camera` 与中文 `相机` 两目录；探针行验后删除。**设备实测抓到文案缺陷并补正**：「读不出来的项（0 项）」被误标「旧记录没有名单」→ 只有「数量>0 却没名单」才标，补反面单测并重跑全量门禁。附带：修 HANDOFF 文档漂移（§0.1 停在 r196/657/643、§12 写 608、§8 留「补装 181」）全对齐 r199；清代码卫生（r187 不可达确认弹窗+参数链、4 文件 6 零引用符号、连锁 AGSL 常量/imports）；评估 `history-drift-ux.md` —— 设计稿「大小不同不存在」「白名单缺」两条前提已被 `SizeMismatchItem`/`ignoredIdentities` 推翻，仍缺的是「一次核对会话」新交互大改，需单独拍板，本轮零代码。GATE **674/0/0/8**（+6）· 全 dex `DeckScreen` 242 不变 · aapt2 **186/0.53.38** · 深浅各截图 · 真机已装 186（前台知乎，只 install 未点 UI）/ 两清-r199-目录健康检查-0.53.38.apk（versionCode 186）。**未验**：真机 ⑧ 界面与 r175–r198 大批待验项（用户手动）。
- r198(日间) / 用户「那就按照A来，弄完了然后写交接文档」/ **③ 同步报告/历史（方案 A 纯历史列表 + 明细）**：他从我摊开的三条里拍 A（不做趋势折线 B、不做同步页内嵌卡 C）。落地：liangqing-nas-cache.db 新增 nas_scan_report（版本 2→3，留最近 200 条、界面读 120 条；⚠️ 这个库配了破坏性迁移，以后改表结构会连历史清掉，已写进注释），每轮 scanAndPlan 的 withClient{} **之后**落一行（放后面是因为 withClient 把异常吞成 Failed，失败那轮 proposed 还是上一轮的，采数字就是造假，只留原因）。定性收口到纯函数 NasScanReport.outcomeOf(plan.abort, backlog.block, scanProblems) —— **设备实测抓到设计漏洞**：mock 这轮 plan.abort=null（没有可执行动作引擎不叫熔断）但 backlog.block=MATCH_RATE_TOO_LOW、匹配率 0%，第一版只看 abort 把「两侧从未对齐的一轮」记成 OK（DB id=1），加 block 后同一轮记 BREAKER_SCALE（id=2），反面单测已补。三态照旧：quarantineCount 的 -1 = 还没数过，界面写「隔离 未知」，不写 0 也不写 -1。UI：NasHistoryScreen 复用 SettingsGroup/SettingsItem/LqFont/现有配色，列表行=时间(到分钟)+结论主句+四类差异副句、点开展标签-值明细；入口在 NAS 同步页「清单与隔离区」右侧直接显示「N 轮」；路由 AppScreen.NAS_HISTORY，parent=NAS_SYNC、背景=nasSyncContent。设备实测（mock NAS 8645，只读）：冷启动自动扫描落 2 行，id=2 BREAKER_SCALE / nasTotal=228 / phoneTotal=2563 / aligned=0 / nasOnly=228 / phoneOnly=2563 / dirsVisited=1 / dirsPruned=2；**深色+浅色各截图**（列表页、展开明细页、入口行）都正常。GATE 668/0/0/8（+8 条 NasScanReportTest）+ 全 dex DeckScreen 242 不变 + aapt2 185/0.53.37 / 两清-r198-同步历史报告-0.53.37.apk（versionCode 185）。**未做**：⑧ 目录健康检查（只存了三个目录计数，逐目录可展开核对还没做）、⑤⑥ 按批次排；真机未验。交接文档已同步 §4/§8/§13 与 spec 198。
- r197(日间) / 用户批准「模拟器启用 NAS 同步测试」/ **探针键契约修正 + 落库回执 + 本地 mock NAS**：启用后点扫描报「还没配好地址/账号/共享路径」，查 prefs 只有 nas_enabled 一个键 —— 这台模拟器**没有凭据**，真 NAS 连不上。为把 r196 那条链真跑一遍，补 tools/mock-nas/server.mjs（纯内存虚拟树，Basic + Depth:1 PROPFIND + Range 206 + MOVE/MKCOL/DELETE，本轮没点任何写操作）+ 232 项合成素材（MVIMG_ 40 / 尾部有 MP4 的大 jpg 60 / 尾部干净 80 / <1MB 20 / png 10 / 录屏 mp4 4 / Camera 12 / 中文子目录 相机 6），**全假凭据**。实测：扫描 NAS 232、新索引 228、跳过 2 个未变目录、中文目录逐级列举通过；探针 **已测 146/146 · 命中 63 · 拉不到 0**（Range 206 与尾部判定全通）—— 43% 是我造数据造出来的，**不代表真 NAS**，C1/C4 继续押后。**修一条 r196 静默失效**：写侧存**裸 URL**、读侧查 nasurl|<url>，两边各自都"成功"却永远对不上（库里 147 条全是裸 URL；手工按前缀插一条并重启后探针仍当它"没测过"，wrote=146 而非 145）→ 每次开机重拉 146 段尾部字节。改：写侧统一 nasFeatureKey、recordNasVerdicts 写后读回条数、自检文案加「已入库 N 条」（少于测出数就明说没写进去）、一行 NasProbe 日志（wrote/stored/db 路径）、新增 NasFeatureKeyContractTest 3 条含反面用例。复验 wrote=146 stored=146、key 全带前缀、命中 63。**未验**：「重启后不再重复测」目视没做到 —— 收尾时模拟器输入彻底失联（截图 8:08→8:12 画面不变，三次点按钮无响应），读侧只有代码+数据论证（键已与库里对齐、warmUp 在 MainActivity:499 无条件调）。**另一条查不实**：r196 两次全新进程跑完后 nas_content_feature 都 0 行且 WAL 从未被碰（主库 06:26 / wal 0 字节 06:26），本轮同数据写进 146 行；差异只有那条 COUNT 读回与我手工插过一次触发的 checkpoint，都不能排除 → **根因未定位**，回执正是为这种情况准备的。GATE 660/0/0/8（+3）+ 全 dex DeckScreen 242 不变 + aapt2 184/0.53.36 / 两清-r197-探针结论键对齐与落库回执-0.53.36.apk（versionCode 184）
- r196(日间) / 用户提问引出的一整轮 / **NAS 侧「实况/屏幕录制」识别（A 全量接线 + 尾部探针 + 抽样自检）**：用户问「扫描 NAS 能连 NAS 里的实况一起扫吗」。查清：判定主信号本来就是命名/目录（burst_id 列实测不存在），但清单页只按本机 URI 查 → NAS 独有整批 null，哪怕文件叫 MVIMG_*.jpg。只读查自己的 NAS 快照表量级：30259 项里命名立刻认出 **10183 张 MVIMG_\\***、命名判不出的 jpg 18783（>1MB 10734）、同名图+视频配对 **0** → 方案 B 当场否决、C 必须有"先抽样"这道闸。落地：NasMediaFeatureRules（三态纯函数：命名命中优先于探针否定 / 候选未测=null / png·视频=否）、NasTailProbe（尾部 64KB、**只认 206**，服务器回 200 整份就放弃）、Room 新增 nas_content_feature（版本 2→3，这张**要存"测过但不是"**，否则每次浏览重拉同一批尾部；键=下载 URL）、三处清单 entries 改「本机结论优先再命名/内容」，角标与筛选自动跟随、NAS 同步页加「抽样检测实况（200 项）」按钮。③ 的边界查清：NAS 条目进牌堆按清单类筛、不按媒体类型筛（既有行为），实况筛选落在四清单页那一层。**未验**：模拟器 NAS 同步处于关闭态，设置页只渲染启用那一行 → 探针按钮根本不出现，要验得启用+跑 30k 项扫描（连的是真 NAS，先问用户）；C1/C4 按约定等命中率。GATE 657/0/0/8（+14）+ aapt2 183/0.53.35 / 两清-r196-NAS实况识别-0.53.35.apk（versionCode 183）
- r195(日间) / 用户拍板方案 A 两条 / **查看器视频页整屏化 + 整理范围 NAS 段改真扫 NAS**：①视频页跳出照片比例框（Pager 与页内 box 两层都不套 graphicsLayer/clip —— SurfaceView 进带变换图层会黑屏，ViewerOverlay:506 定案），控制栏 bounds 竖屏 2168→2288、横屏 1462 成一块居中，「1/N」按要求保留，深浅各截图；②NAS 段那颗「重新扫描」实锤调的是 scanMediaFeatures()（本机深扫），换成「扫描 NAS」→ scanAndPlan（只读 PROPFIND+对账），深扫行退回图集/月份段；落地发现 NAS 段「实况/屏幕录制」chip 依赖本机深扫结论，按 A 拿掉按钮后无处可扫 → 置灰提示改成「需先在图集/月份段扫描」把路指对（没偷偷加回按钮，若要并排两颗是方案 C）。顺带：ViewerInfoSheetHeight 380/360 收成一份、牌堆大图补 onRequestFullscreen（fullscreen 状态早有却没接回调 → 全屏按钮从未渲染）。**未验**：NAS 段按钮（模拟器无 NAS 结论时段装控件不出现）、牌堆大图全屏（牌堆批次无视频卡）、照片页未重拍（else 分支未动）。GATE 643/0/0/8 + aapt2 182/0.53.34 / 两清-r195-查看器视频整屏与NAS段扫描-0.53.34.apk（versionCode 182）。**环境坑**：模拟器冷启动首帧 16s，期间 tap 被 NO_INPUT_CHANNEL 全丢；uiautomator dump 失败时 cat 给旧 xml（读到过期界面）—— 验证前必须核对 mCurrentFocus
- r194(日间) / 用户报障 / **图库查看器图视频混排真正落地（收口 r193 半成品）**：用户「依然不能混排」→ 根因是图集取条目那条查询 `getImagesByBucket` 只查 MediaStore.Images，r193 改的池子/渲染/计数全在它上游或旁路（那条计数合并首屏根本不经过）。改：①新增 `getMediaByBucket`（照片+视频按同列归并）接进相册详情页与系统相册页 ②计数收成纯函数 `BucketMedia.withVideoCounts`（两路径同规则；纯视频文件夹不冒成图集）③身份键全落 URI（distinctBy/存在性/筛选回表/两处 LazyGrid key/Coil 缓存键/弹窗封面）④`queryImageFromUri` 三处硬伤（视频表无 ORIENTATION 列整条被丢、不读 MIME 当照片画、DATE_MODIFIED 没乘 1000）⑤视频可归类（`mediaCollectionFor` 按类型选表 —— 实测系统拒绝把视频 MIME 插进 Images 集合；`getMimeType` 原把 .mp4 落到 image/jpeg；`getAllMedia()` 找 key）⑥`AlbumCountLabel` 文案 + `VideoTileFrame` 共用瓦片。实测（探针 DCIM/lqMix 2照+2视：2张/1 / 2 → 4张/1 / 4 双向翻页通；真实 Camera 1照+4视：「1 张照片 · 4 个视频」5/5↔4/5↔3/5；复制视频进 Videos 表新行、照片+视频一起移动弹「modify 2 items」且 _id 不变）深浅各截图，探针已删净。GATE 643/0/0/8（+15）+ aapt2 181/0.53.33；模拟器已装、真机离线未装。**未验：系统相册页（模拟器无入口）** / 两清-r194-查看器图视频混排-0.53.33.apk（versionCode 181）
- r193(日间) / 用户需求 / **视频照片混排落地**：①photosForAlbums 含视频（ID 同号顾虑已由 uri 基 key 化解）②PhotoGridItem 视频分支=Retriever 首帧+播放角标（复用回收站方案），视频不给「设为封面」③getAllBucketsWithInfo 合并视频表计数（提前堵「瓦片 N 张点进去 M 个」类报障）。视觉验证受限于模拟器 506 瓦片找不到含视频瓦片——真机任一含视频图集即可目视。**至此用户今日四需求+追加三项全部完成**：年份纠偏 r186/圆圈统一 r189/菜单合并 r187/NAS 分组 r190/手机独有手势 r188+归类 r192/混排 r193/弹窗文案 r185 / 两清-r193-视频照片混排-0.53.32.apk（versionCode 180）
- r192(日间) / 用户需求 / **手机独有查看器下滑归类打通**：onClassifyEntry → toRecycleImageFile（uri 同源）→ AlbumPickerDialog → copyImagesToAlbum（相册页同链路带 Toast）。新参数 onClassifyToAlbum/albums，MainActivity 接 shownAlbums。**待办剩：视频照片混排（相册页含视频+视频缩略图+计数口径）**。GATE fast 628/0/0/8 + aapt2 179/0.53.31；真机离线未装 / 两清-r192-手机独有下滑归类-0.53.31.apk（versionCode 179）
- r190(夜间) / 用户需求 / **NAS 四清单按天/月/年分组落地**：GalleryGrouping.groupByTime 通用分组（单位纠偏+null→未知时间+守恒，+4 单测 628）；BrowserItem.isHeader + MediaBrowser 宫格/列表双模式整行标题渲染；CollectionScreen「分组」chip（四清单一次全覆盖）。模拟器熔断进不了真数据——纯函数单测+MediaBrowser 编译背书，真机 340 项手机独有由用户手验。**教训：测试类追加代码块两次落进类外（cat >> 到文件尾），类闭合 brace 位置要跟最后一次追加联动** / 两清-r190-NAS清单分组-0.53.30.apk（versionCode 178）
- r188(日间) / 用户需求 / **手机独有清单查看器手势（上滑=软删）**：组件层加 onDeleteEntry/onClassifyEntry（RemoteViewerEntry 版，按当前页本地/远端分流）；手机独有接线 onDeleteBatch 同款软删 + viewerRemovedKeys 立即摘除。下滑归类未接（四清单归类通路待建，与清单分组同批）。NAS 独有/大小不同不接（镜像删除危险区）。GATE fast 624/0/0/8 + aapt2 176/0.53.28；真机离线未装 / 两清-r188-手机独有查看器手势-0.53.28.apk（versionCode 176）
- r187(日间) / 用户拍板落地 / **菜单合并**：相册 ⋮ 菜单删「从列表移除」（与「隐藏相册」同一 hideAlbum 调用），保留后者（确认弹窗+恢复提示）；已隐藏态只剩「取消隐藏」。其确认弹窗成死代码留手工清。真机离线未装 175 / 两清-r187-菜单合并-0.53.27.apk（versionCode 175）。**用户四问答复**：①D 清单已在明早验收段（本轮正文重列）；②删除弹窗文案已如实化（现文案即建议版）；③视频手势=Initial pass 已支持，可达性待「相册页含视频」落地；④NAS 清单手势待远端管线改造
- r186(日间) / 用户报障（真机截图） / **分组年份 58814 实锤修复：时间戳单位纠偏**：真机 Screenshots 6313 张按天分组出现「58814-03-18」——部分截图时间戳存微秒（2026 微秒 ≈1.79e15 当毫秒即 58814 年），年份问题第三变种（前两：r121 EXIF 天文数字/r188 epoch0）。GalleryGrouping.normalizeMillis 统一纠偏（<1971×1000 按秒/>2101÷1000 按微秒），+4 单测 620→624。卡片时间/信息面板如再报错年份同函数收口。**用户新下四任务**（回收站选中圆圈位置统一/NAS 清单查看器按年月日分组/NAS 查看器上下手势/查看器视频照片混排）待排——前两项与 r179 远端管线决定相关，见后续轮 / 两清-r186-分组年份单位纠偏-0.53.26.apk（versionCode 174）
- r190(夜间) / 任务G 终检 / **HEAD 终态确认**：GATE fast PASS 620/0/0/8 + 包内 173/0.53.25 与源码一致；真机整夜未重连（0.53.25 补装留给重连后）。**G 巡检至此收口**——已闭环 8 个专项（误诊修正/零崩溃巡检/手势回归/一致性审计/文案如实化/红线夜审/双主题补验/验证矩阵），无新增未记录问题。下一轮（06:30 后）整理最终验收清单 / docs only
- r189(夜间) / 任务G 验证矩阵补完 / **按月分组实测通过**：「2026年11月 · 4 张」+「1970年1月 · 1 张」双组渲染正确（1970 边缘在按月下同样原样显示，与 r188 发现一致）。分组验证矩阵至此完整：NONE ✓ 按天 ✓ 按月 ✓ 按年（单测+同代码路径）✓ / docs only
- r188(夜间) / 任务G 组合态验证 / **多组渲染实测通过 + 新边缘发现**：zzlqBBB 分组按天实测出两个组（2026-11-04·4 张 / 1970-01-21·1 张）——多组交织、标题计数、占满整行全部正确。**新边缘发现（转拍板）**：坏元数据文件（dateModified≈0 的探针）会原样显示「1970-01-21」组标题——r121 的 EXIF 1970-2100 守卫只管解析层，分组 labelOf 未设防；真实世界对应「无元数据文件」。可选处理：按天分组对 1970 显示「未知时间」/钳到当前日期/照实显示（当前行为），**等拍板** / docs only
- r187(夜间) / 任务G 双主题补验 / **r180/r181 的浅色主题验证补齐**：浅色下走完整链——图库/相册/宫格正常、查看器下滑归类弹窗以浅色渲染正常（弹窗白底黑字；查看器图片区恒为黑底与主题无关）。撤销操作未动数据，深色已恢复。r177–r181 全部 UI 改动的双主题至此闭环 / docs only
- r186(夜间) / 任务G 红线夜审 / **NAS 凭据入库审计：密码零泄漏**——对今晚全部提交做红线核查：真实密码字符串在仓库内 0 次出现（git grep 全仓计数，含今晚新增文件）✓；测试夹具/文档/AndroidManifest 注释里出现的用户名/共享名/局域网端点属低危 LAN 标识（个人私有仓库 + 红线只限密码），判定可接受不动。审计方法备查：从模拟器 prefs 取真实值 → git grep -c 全仓计数（输出只留文件名与计数，不回显值本身） / docs only
- r185(夜间) / 任务G 文案如实化 / **相册删除确认弹窗补完 r174 的尾巴**：r174 有意把多选删除改软删（可还原），弹窗文案没跟着改仍写「永久删除无法恢复」——按实际行为改为「移入回收站…可在回收站还原」（纯文案零行为改动）。模拟器弹窗截图验证新文案；GATE PASS 620/0/0/8 + aapt2 173/0.53.25；真机掉线未装 / 两清-r185-删除弹窗文案如实-0.53.25.apk（versionCode 173）
- r183(夜间) / 任务G 回归验证 / **r181 Initial pass 手写实现的全套回归通过**：装 172 包后实机验证——①上滑软删 ✓（提示条照常+回收站 4→5）②查看器列表摘除 ✓（1/5→2/4，删空自动关）③**水平翻页不受 Initial-pass 消费影响** ✓（2/4 正常显示）。此前只论证了等价性，本轮实测补齐。r179–r181 查看器手势链路至此全部实机验证闭环 / docs only
- r181(夜间续) / 任务G 视频手势 / **Initial pass 修复视频页手势失效 + 结构性发现**：视频页 AndroidView(PlayerView) 在 Main pass 吃事件→手势失效；改为 awaitEachGesture+Initial（祖先先见，垂直主导过半阈值才消费，播放器交互不受影响）。**结构性发现待拍板**：当前无用户路径能在手势查看器打开视频（相册页滤视频/纯视频桶无瓦片/牌堆自有查看器/手机独有走远端管线）——视频手势要真正可用需相册页显示视频或牌堆换统一查看器。探针 lqv178 已清（目录+MediaStore 行零残留）。**另：gate.sh 偶发 gradle 零输出（build_ok=0 stats 正常），重跑即过——疑似 daemon 瞬断，遇 PASS/FAIL 反常先重跑一次再排查** / 两清-r181-查看器手势视频修复-0.53.24.apk（versionCode 172）
- r182(夜间) / 任务G 夜间巡检 / **整晚测试零新增崩溃**：last-crash.txt 停在 2026-11-02（旧版 0.49.3/build 113 的 TopBar NPE，与现状无关）——今晚 r177–r181 全部改动（NAS 弹窗/相册过滤/查看器手势/分组）零崩溃零 ANR。另观察到图库相册现为平铺展示（手机图集 506 个，含 Camera/Pictures 等系统 bucket 直出），与 r157 时代的「其他相册聚合」形态不同——consolidateAlbums 逻辑仍在、调用未断，判定为 r162–r176 期间的**有意演化**（拖动排序/图集直出），非回归，不动；如与用户预期不符他会提。真机仍掉线；模拟器回收站 4 项探针数据留作 r178 验收样例 / docs only
- r181(夜间) / 任务G 复核 / **修正 r178 的「牌堆上滑未触发」误诊**：r178 验证时我执行的 swipe 800→1700 实为**下滑**（=归类），触发的正是当时的「已添加到」Toast——牌堆手势本身没问题。本轮真上滑（1500→600）实测：回收站 3→4，软删正常。**教训：验证手势类行为时，先在记录里写清 swipe 起止坐标的方向语义，别靠事后回忆定性**。模拟器回收站现 4 项均为 agent 播种/探针数据（lqb178×2+Camera×1+本次），可整批清掉也可留作验收样例；真机仍掉线（170/0.53.22 包与 171/0.53.23 待重连后按新规补装） / docs only
- r180(夜间) / 任务E收尾+任务F / **系统相册页手势接线 + 宫格按天/月/年分组**：①SystemAlbumViewScreen 接 onDeleteImages/onCopyToAlbum/albums 三参数（查看器手势同款，软删后 bucketTick 刷新），手机独有/NAS 独有/大小不同**不做手势定案**（RemoteViewerEntry 管线无 ImageFile，重排留日间）；②GalleryGrouping 纯函数（+6 单测，键取 dateTaken 退回 dateModified、不重排按输入切组、NONE 平铺）+ AlbumViewScreen「分组」chip（FilterChipMenu optionLabel 加 Period 分支）+ 宫格 GalleryCell 渲染（Header item span=GridItemSpan(gridColumns) 占满行，Tile 照旧；查看器批次仍传平铺 sortedImages）。模拟器验证：分组 chip→按天→「2026-11-04 · 5 张」横跨标题 ✓。**修自己测试断言错（2头+3瓦=5格非4）+ 实现错（流式 header 在组后，加缓冲改组前）**。GATE PASS 620/0/0/8 + aapt2 171/0.53.23 + 全 dex 无超 250；真机掉线未装 / 两清-r180-宫格按天月年分组-0.53.23.apk
- r179(夜间) / 任务E 单图查看器手势 / **上滑删除+下滑归类落地并双手势验证**：SwipeableViewerOverlay opt-in 双参数（onDeleteImage/onClassifyImage，不传零变化），根层 detectVerticalDragGestures（未缩放才启用+180px 阈值+垂直主导防斜滑），拖动中绿/蓝 pill 提示，动作所有权在调用方；手机图集接线（上滑=onDeleteImages 软删+查看器列表摘除，下滑=复用 AlbumPickerDialog+onCopyToAlbum 带 Toast）。模拟器验证：上滑中途绿提示截图+软删+查看器自动关（recycle_bin 3 项）✓、下滑弹窗+选 zzlqCC Toast「已复制 1 张」✓。**U5 护栏立功**：两处 13.sp 被 FontSizeTokenTest 拦截改 LqFont.Caption。NAS 清单/系统相册页接线留下一轮（机械活）。GATE PASS 614/0/0/8 + aapt2 170/0.53.22；真机掉线未装 / 两清-r179-查看器处置手势-0.53.22.apk
- r178(夜间) / 任务B 相册删空不消失 / **实锤修复 + 端到端验证**：galleryVisibleAlbums 纯函数（DeckAlbumOrdering.kt +6 单测）——回收站扣减后 0 张的系统 bucket 相册不再显示，Tabula 自建图集豁免（容器语义）；模拟器播种 lqb178 → 相册页删除 → recycle_bin.json 恰 2 项 → 瓦片消失（508→507 A/B）。**连带实锤转任务 G**：相册页删除弹窗写「永久删除」实际软删（文案失实+零反馈）；牌堆上滑一次疑似未触发待复现。GATE fast 614/0/0/8 + aapt2 169/0.53.21；真机掉线未装 169 / 两清-r178-相册删空自动消失-0.53.21.apk

- r177(日间) / 任务A NAS计数bug / **「选 13 显示 14」实锤修复：失效文件夹键可见化**：syncFolders 按 RELATIVE_PATH 前两段存键，文件夹被删/改名/媒体库重建后旧键残留——头部「已选 N 个」按选择集计数，弹窗列表只列现存文件夹 → 失效键被计数但不可见。模拟器注入「2 真实+1 失效」复现（头部 3、列表只亮 2）。修复=FolderPickerDialog 列表末尾新增「以下 N 个文件夹当前不在手机上（仍然计入范围，点一下可去掉）」段（可见可去除），**不自动清除**（媒体库重建会暂时消失，自动清会让勾选集缩水，清空=全部语义反转）。**装机新规首次执行**：真机连着就主动装了 r176 包（用户深夜改口径覆盖 r176「别主动装机」旧交接，HANDOFF 四处同步修正；168 包因真机掉线未装，重连后夜间轮补装）。gate.sh 修复：聚合用裸 python 撞商店 stub（退出码 49），加全路径回退。GATE PASS 608/0/0/8 + aapt2 168/0.53.20 + 全 dex 无函数超 250；模拟器 prefs 已还原 / 两清-r177-nas失效文件夹键可见化-0.53.20.apk

- r161(日间) / 死符号清仓 / **全 App 私有符号普查：净删 116 行**：11 个零引用 private 符号实锤，删 4 文件 8 个（AlbumManager undo 旧家族整条链 + AlbumMapping 连坐 PendingAlbumAction/AlbumActionType + AlbumDialogs ColorOption/EmojiOption + Theme 2 死色值），dex 复查确认死字节码清除。**GenieEffect 等 4 文件 6 个死符号未删**——脚本切割在嵌套大括号上两次切坏文件，止损回滚留 Edit 手工（教训：脚本切割只适用 KDoc-to-KDoc 锚或单行声明，"下一个顶层}"匹配不可靠；import 批量清理同样翻车一次，已回滚）。单测 555/0/8 + aapt2 154/0.53.6 / 两清-r161-死符号清仓-0.53.6.apk



---

# ✅ 最终验收清单（2026-11-05 06:08 收官 · 七任务队列 A–G 全部完成）

## 一、出货包（根目录，按序安装最新即可覆盖全部）

`两清-r181-查看器手势视频修复-0.53.24.apk`（172）→ **最新：`两清-r185-删除弹窗文案如实-0.53.25.apk`（173）**
⚠️ 真机整夜未重连，仍装 r165；重连后请装 **0.53.25**（含 177–185 全部改动）。

## 二、七任务逐项

| 任务 | 结果 | 验法（装 0.53.25 后） |
|---|---|---|
| **A 选13显示14** | ✅ r177 修复 | NAS 同步 → 备份范围 → 弹窗**滚到底**：多出的文件夹在「以下 N 个文件夹当前不在手机上」段可见，点一下可去掉 |
| **B 相册删空不消失** | ✅ r178 修复 | 把某相册照片全删（软删）→ 回图库看瓦片消失；回收站恢复一张 → 瓦片回来。自建图集删空仍保留（容器语义） |
| **C 三功能梳理** | 📋 等拍板 | 「隐藏相册」≡「从列表移除」**同一后端调用两个菜单入口**（r174 造成）；「屏蔽图集」语义独立建议改名。精简方案见下文明早验收段 |
| **D NAS 优化清单** | 📋 等拍板 | 9 条方向（增量同步/冲突策略/同步报告/断点续传/通知等）每条带价值与量级，见明早验收段 |
| **E 查看器手势** | ✅ r179–r181 | 相册点开任意图：**上滑=移入回收站**（拖动中有绿提示，松手进回收站自动翻下一张）、**下滑=归类到图集**（蓝提示→弹窗选择）、左右翻页照旧。放大图片时不触发（防误触） |
| **F 按天/月/年分组** | ✅ r180 | 相册详情筛选行「分组」chip：无/按天/按月/按年，组标题「2026-11-04 · 5 张」占满整行；与排序正交 |
| **G 通用排查** | ✅ 8 专项闭环 | 详见 AUTO-LOG r181–r190：误诊修正/零崩溃/手势回归/一致性审计/删除弹窗文案如实化(r185)/红线夜审/双主题补验/分组验证矩阵 |

## 三、等你拍板的 5 项（不动手做不了主）

1. **C 精简**：「隐藏相册」与「从列表移除」合并为一项？屏蔽图集改叫「不整理这个图集」？
2. **D NAS 优化**：9 条里挑哪些做？
3. **删除弹窗文案**：已按实际行为如实化（软删可还原）——若你本意是硬删，需要改回链路（不只是文案）
4. **视频手势入口**：视频手势代码已就绪但**无用户路径可达**——相册页显示视频 / 牌堆换统一查看器 / 不做？
5. **分组 1970 边缘**：坏元数据文件显示「1970-01-21」组标题——显示「未知时间」/钳当前日期/照实显示？

## 四、健康状态

单测 **620/0/0/8**（+12）· 全 dex 无函数超 250（DeckScreen 242）· aapt2 173/0.53.25 全链一致
· 真机密码零泄漏审计通过 · 整夜零新增崩溃 · 双主题闭环 · 工作区干净 · spec 至 182 条


## 项目知识积累（跨轮记忆，新发现的坑/规律/依赖关系记录在此）

- **死代码切割安全法（r161 血泪）**：脚本按"下一个顶层 `}`"找函数结束在含嵌套 lambda/异常缩进的文件上不可靠（GenieEffect 切进函数体中间、AlbumDialogs 两轮错切）——**可靠锚只有两种**：①KDoc 起点到下一个同级 KDoc；②单行声明。切完必须立即编译，坏了就地 git checkout 单文件重来。import 批量清理（机械判断 unused）误伤率高（委托 getValue/setValue 假阳性+未知名原因误删），**不值得做**——未用 import 只是美观问题。
- **Windows python 别名陷阱**：`python` 命令可能解析到 WindowsApps 商店占位 stub（退出码 49 无输出），用全路径 `C:\Users\Xingcong\AppData\Local\Programs\Python\Python312\python.exe`。

- r160(日间) / U6 恢复（用户拍板） / **三模式归类标签带「已在该图集」勾标**：alreadyInAlbumIds（当前图 bucket ↔ 图集路径末段）传 AlbumDropTarget/FixedTagBar/AlbumSelectionSheet，可选参数零侵入。模拟器验证：63 探针播种 07-51-00 + 推荐模式临时「由新到旧」置顶探针卡 → 弹层行勾+常驻条 chip 勾（dump=1+截图双证），SWIPE_AUTO 同组件编译背书；验证后设置已恢复。**教训：compile ≠ APK——装机验证前必须 assembleDebug**（第一次验证无效的根因）。单测 555/0/8 + DeckScreen 242 不变 + aapt2 153/0.53.5 / 两清-r160-u6归类勾标-0.53.5.apk。系统相册区不做（用户拍板：手机图集可见文件夹已够）、NAS 备份提示不做（无备份功能，伪需求）

- r160(日间) / 主题3 寄存器优化 / **全 App 寄存器普查 + 撤销条抽取实测证伪回滚**：普查（全量 dex，≥200 计）仅 3 函数——DeckScreen 242/AlbumsGridContent 226/SettingsScreen 202（新上榜），无一超 250。尝试把主函数最后一块大 UI 子树（撤销 Snackbar ~109 行，捕捉 13 个状态）按 r141 配方抽出 DeckUndoBar.kt：**直构造 15 参变体 242→253（+11 破线）、remember 持 args 变体 254（更差）**——大捕获集参数打包的构造峰值反超 lambda 省量，与 r141「本来就是散参数打包才有效」情形不同。整体回滚至 242 基线 / docs only（代码零残留）

- r159 / 主题3 落地（日间） / **DeckGalleryGrid.kt 抽取一次成型**：按 runbook 迁三函数（376+44+126 行，含 KDoc）入新文件（internal），边界切片脚本带断言一次切准；runbook import 清单少 9 条小写符号（remember/dp/Checkbox/ModalBottomSheet 等），编译器点名补齐——**教训：符号溯源要收小写标识符**。DeckScreen 残留 import 机械核删 65 条（"全删→按编译错补回"，仅 getValue/setValue 是 by-remember 假阳性）。**DeckScreen.kt 2834→2224 行**，调用点零改动。单测 555/0/8 + dexdump 全量 226/27/33 + 主函数 242 不变 + aapt2 152/0.53.4 + 冒烟两页过 / 两清-r159-gallery抽取-0.53.4.apk
- r158(夜间续2) / 主题3 代码结构 / **抽取依赖图实测 + Runbook 产出（docs only）**：AlbumsGridContent 夜间两败（r146/r161）的教训是"没画图就动手"——本轮用脚本对三函数（AlbumsGridContent/CleanupCheckpointEffects/AlbumBulkActionSheet）做剔除注释的逐符号溯源：互依仅 1 条（随迁即消）、反向依赖为零、需 import 42 条已逐一核对存在、DeckListKind/NasGalleryRow 在源码里本就是全限定名免 import。产出 docs/DECK-GALLERY-GRID-PLAN.md runbook（步骤+门禁+import 清单），日间照单执行。零代码改动 / docs only
- r158(夜间续) / 主题2 UI审计 / **系统相册入口归因修正（docs only）**：8.1 表 r109 行「模拟器进不去系统相册页」的根因不是 AVD 无系统分区——`AlbumsGridContent` 调 `CategorizedAlbumsView(systemBuckets = null /* 简化：只显示 App 图集 */)` 有意关掉了系统相册区，SystemBucketRow 唯一入口不渲染（模拟器库实测有 500 张探针照片/500+ bucket，入口恢复即可验 r109 筛选栏）。HANDOFF 已修正。顺带验冷启动加载态：LoadingState 删除后「正在准备…」轻提示态 <1s 转瞬即逝未截到（纯文本渲染+编译已验+牌堆终态已验，不再追帧）。零代码改动 / docs only
- r158 / 主题1 bug排查 / **死链清仓 + 归类预选考古**：r157 后对全部 8 个 Deck*Args 做「构造点填充↔读取点」双向核对——DeckCleanupArgs/FeatureArgs/DisplayArgs/QuickActionArgs 全填全读 ✓（r157 类无漏网活缺陷）；发现三处死代码全删（DeckAlbumArgs.currentImageAlbumIds 死链 / loadingArgs+DeckLoadingArgs+LoadingState 全链 / lastAlbumActionName），零行为变化。**考古实锤**：currentImageAlbumIds 在 V3.1.1 曾高亮归类标签条上"该图已属图集"，V3.2.0 重构丢失——转 HANDOFF 8 节 U6 待用户拍板是否恢复，夜间不动交互。冒烟：牌堆/图库均正常（探针清理后 0 图集/502 相册）。单测 555/0/8 + dexdump 全量 DeckScreen 242/DeckContent 159 + aapt2 151/0.53.3 / 两清-r158-死链清仓-0.53.3.apk
- r157 / 主题0 待验项验证 / **P1 固定相册验通 + 实锤修复 DeckGalleryNavArgs 死字段回归**：播种 31 个 lq-pin-* 系统相册触发收纳 → 「其他图集→取出」持久化正确、重启生效，但**当场不刷新**——根因 r143 打包时 DeckGalleryNavArgs 的 pinnedRefreshKey/onReloadAlbums 调用方从不填充，DeckScreen 三处读点误读恒默认值拷贝（受害：取出不即时刷新/图库下拉刷新相册重读空转/进整理范围重读空转）。三处改回直参+删死字段；模拟器复验取出当场出现+计数即时扣减。单测 555/0/8 + dexdump 全量 DeckScreen 240/DeckContent 158 + aapt2 150/0.53.2 / 两清-r157-navargs死字段回归修复-0.53.2.apk。**探针事故记录**：清理时 root sed 改 tabula_prefs.xml 被 SharedPreferences 回写覆盖→UI 偏好重置（引导已重走，业务数据零损失）；31 探针相册文件+MediaStore 行+pin 记录已全清

## 日志（15 号轮及之前）

- r156 / 主题2 UI统一审计 / **r152 遗留项验通**：隔离区批量动作栏（长按勾选 → 顶栏"✕/已选 1 项/全选"+ 底栏"还原(绿)/删除(红)"图标纵排，与四清单/相册页同款，截图确认）；NAS 整理页入口定位遗留到下轮（"nas" 模式分支，切换入口待查）；零代码改动 / docs only

- r157(夜间续) / 主题0 待验项验证 / **使用教程页 dump 全过**（手势语义与 r114 软删一致：上滑标记=移入回收站可恢复）；实验室/关于页点击未生效（分组标题坐标滚动偏移，低频页面遗留下轮用 MCP describe 定位）；零代码改动 / docs only
- r146(夜间续) / 主题3 抽取尝试回滚 / AlbumsGridContent+AlbumBulkActionSheet（~600 行）抽 DeckGalleryGrid.kt——编译 145 错：CategorizedAlbumsView 里 AppAlbumCard/NasGalleryTile/OtherAlbumsCard/SystemBucketRow/SelectionIndicator/CreateAlbumCardHorizontal/NasRowRemoteThumb 7 构件全是 **private in file**，跨文件抽取需先批量改 internal（改动面超小步预期）。已回滚（git checkout），DeckScreen.kt 恢复 2833 行。**结论：DeckScreen 剩余拆分需要"改 7 构件可见性"前置步骤**，日间专项做，夜间不再尝试 / docs only

- r147(夜间续) / 主题1 月份多选合批走查 / 三路逻辑自洽：单选走 startMonthCleanup、多月造虚拟 Album（id="multi-month:"+ids 排序拼接，确定性——同组合再进命中断点；flatMap+distinctBy 跨月去重）、重置 forceReset=true 跳断点；空选有 Toast。无代码改动 / docs only

- r147(夜间续) / 主题2 UI审计(二) / 实验室页 dump 全过（液态玻璃/模拟流体云/标签收纳三选一/切换速度，确认 TagSelectionMode 设置入口在此）；**关于页全过**（版本 0.52.20 与 r154 一致、衍生作品声明/联网隐私声明完整）；零代码改动 / docs only

- r157(夜间续) / 主题0(二) / NAS 整理页审计**遗留**：入口是主函数 "nas" 模式分支（onStartNasCleanup 由整理范围页 NAS 段触发），模拟器结构性熔断下走不通；且"整理范围"页主入口考古未完成（三个触发都在清理模式内部，正常浏览态入口待真机确认用户实际路径）。模拟器可验项已全部覆盖，零代码改动 / docs only

- r158(夜间续) / 主题1 整理范围入口考古
- r160(夜间续) / 主题2 补充 / **牌堆页 dump 审计全过**（10 项形态齐：月份标题/卡片元数据两行/N 张待整理/卡片图库切换器，14 张与 r159 轮基线一致无漂移）——主题2 至此覆盖含牌堆在内的全部页面，二次确认无新异常 / docs only
- r159(夜间续) / 主题0 折叠分支验通 / 播种 5 相册×2 条进回收站（备份原 2 条后合并推送 12 条）→ 清空弹窗实测**折叠行正确**："Camera · 2 项 / Download · 2 项 / **另有 5 个相册 · 8 项**"+ 30 天提示（截图）；数据已还原（477 字节），探针清理 / docs only / **确认为长期已知限制非新 bug**（spec 107 时代起模拟器考古未果；牌堆浏览态无触发，三处触发都在清理模式内部/空态/回收站 onDismiss）。已转 HANDOFF 8.1 待验表：**请用户演示实际进入路径** / docs only
- r161(夜间续) / 主题3 抽取二试回滚 / AlbumsGridContent+AlbumBulkActionSheet+CleanupCheckpointEffects 三函数（~660 行）抽 DeckGalleryGrid.kt 二试——依赖梳理后仍 145+ 错（import 残片+7 构件可见性+CleanupCheckpointEffects 也在段内），**依赖网比预估深一个层级**，夜间不再试，留日间专项（先画依赖图再分批） / docs only
- r156 / 主题3(前置) / CategorizedAlbumsView 7 网格构件 private→internal（零逻辑改动），单测 555/0/8 + aapt2 149/0.53.1 核对一致；下一轮执行 AlbumsGridContent 抽取本体 / 两清-r156-网格构件internal化-0.53.1.apk
- r155 / 主题1 bug排查 / **实锤修复**：隔离区刷新圈未等 PROPFIND 结束（r150 第 6 处同款被漏）——QuarantineViewModel 新增 awaitSettled() + QuarantineScreen 接上；走查 actions 槽接线/快捷按钮持久化均无恙；单测 555/0/8 + aapt2 核对 148/0.53.0 / 两清-r155-隔离区刷新await-0.53.0.apk
- r163(夜间续) / 主题2 补完 / **实验室页与关于页导航验通+dump 全过**（实验室：液态玻璃/模拟流体云/标签收纳三选一；关于页：版本 0.53.1 与当前构建一致、衍生声明/隐私声明完整）——上轮遗留的导航问题清零（此前是滚动偏移坐标，本次 dump 后定点成功）。零代码改动 / docs only

## 项目知识积累（跨轮记忆，新发现的坑/规律/依赖关系记录在此）

- **寄存器优化的边界（r160 实测定案）**：DeckScreen 主函数 242 已是**当前结构的局部最优**——剩余 UI 子树（撤销条等）都捕捉十来个 MutableState，抽出去要走「state 对象 + 参数打包」，构造点 14-15 参同时存活的峰值比大 lambda 更贵（实测 253/254 两种变体均更差）。**除非有 >250 的实际压力，别再动主函数**；真超线时的第一手段仍是给**函数签名散参数**打包（r141 配方），不是抽 UI 子树。
- 全量寄存器普查法：dexdump 遍历 mergeProjectDexDebug 各 dex，grep registers ≥200 排序（census 脚本未入库，按此描述重写即可）。
- **跨文件抽取前先做"剔除注释的逐符号溯源"**：r146/r161 两败后，r158(夜间续2) 用脚本（strip 注释/字符串 → 每个标识符归到"DeckScreen import/文件内声明/同包/全限定名"四类）把依赖图量清楚，才发现实际依赖远比报错观感小（145 个编译错 ≠ 145 个依赖）。runbook 在 docs/DECK-GALLERY-GRID-PLAN.md。
- **「系统相册」在本 App 的实现**：MediaStore bucket → `AlbumManager.refreshAlbumsFromSystem` 全部映射成 Album（502 个"相册"就是 bucket）；图库页的独立「系统相册」区（SystemBucketRow → SystemAlbumViewScreen）被 `AlbumsGridContent` 的 `systemBuckets = null`（注释"简化"）有意关闭——**SystemAlbumViewScreen（r109 筛选栏所在页）当前无任何入口**。若用户想要这个区/页，需把该参数接回真数据。
- **参数打包回归模式（r157 教训，必守）**：把参数打包进 data class 时，"字段进了 data class"≠"调用方填了值"——打包后必须逐字段 rg 核对**构造点是否填充**；否则调用方读到恒默认值、真直参被遮蔽，且编译器不报错（默认值合法）。r143 的 DeckGalleryNavArgs 就这样静默断了三条链路。r158 补全审计另一半：**读取点也要逐字段核对是否真被使用**——"传下去但没人用"的参数链是重构丢失功能的常见掩体（currentImageAlbumIds 遮住了 V3.2.0 丢失的归类预选功能多个大版本）。
- **r158 考古方法论**：判断"死代码"前先 `git log -S <符号>` + 在旧 tag 上 grep——死链可能遮着一个被无声砍掉的功能（恢复与否交给用户拍板，不要夜里自作主张补功能）。
- **root 改 shared_prefs 会被回写覆盖**：进程活着时 sed prefs 无效；即使 force-stop 后改，若改出畸形 XML，下次启动解析失败→SharedPreferences 退化为空 map→首次写盘把整份偏好重置。改 prefs 必须先 force-stop，改完 `cat` 校验 XML 完整性，最好用 app 自己的 UI 改。
- **模拟器 MediaStore 播种/清理全套**：播种 = mkdir + push 文件 + `content call --uri content://media --method scan_file --arg <文件绝对路径>`（`cmd media_scanner` 服务不存在；`scan_volume` 会挂起）；清理 = 删文件后 `content delete --uri content://media/external/images/media --where "..."` 的 where 引号过不了两层 shell——把命令写进脚本 push 到 /data/local/tmp 再执行即可。MediaStore 库在 `com.google.android.providers.media.module/databases/external.db`（不是 com.android.*）。
- **模拟器验证 P1 类 UI 状态**：31 个 1 图系统相册即可跨过 OTHER_ALBUMS_TRIGGER_THRESHOLD=30 触发「其他图集」收纳（收纳对象=系统相册中 ≤5 图者）。
- DeckScreen 的 AlbumsGridContent 抽取前置：CategorizedAlbumsView 的 7 个网格构件全是 private in file，跨文件用需先改 internal（r156 已做）。
- node 的 fs.writeFileSync('/tmp/x') 在 Windows 解析为 C:\tmp\x（当前盘符根），不是 Git Bash 的 /tmp——跨 shell 传文件用工作区相对路径。
- 牌堆卡片堆的手势：上滑=标记（进回收站），下滑=归类到图集，左右=翻页（HANDOFF 0.1 与教程页一致）。
- 回收站过滤是所有列表的必经层：任何新增的照片列表都要过 RecycleVisibility.keysOf/hide，否则软删项重启后复活（r114 教训）。
- 熔断期 phoneOnly 强制空（Backlog.kt:118 设计）：四清单页面空≠数据丢失，瓦片数字来自缓存结论（r136 验证）。
- **非挂起的 ViewModel 动作 + 下拉刷新圈 = 必须配 awaitSettled**：refresh()/scanAndPlan() 内部 launch 不挂起，圈只靠 rememberRefreshAction 的 600ms 最短停留——新增任何刷新入口都要检查是否需要 await（已修：NAS 四清单 r150、隔离区 r155；全 App 刷新入口共 6 处已全部覆盖）。

---

# 🌅 夜间任务总结（2026-11-04 05:0x 收官，供 7 点验收）

## 本夜完成（r155–r156，13 轮）

| 类别 | 内容 |
|---|---|
| **实锤修复** | 隔离区刷新圈未等 PROPFIND 结束（第 6 处 await，r155）——此前圈只转 600ms 就消失 |
| **前置铺路** | CategorizedAlbumsView 7 网格构件 private→internal（r156）——为 DeckScreen 剩余拆分铺路 |
| **回归验证** | 回收站查看器 actions 槽（r153 改动后首次回归）✅、r147 折叠分支「另有 5 个相册 · 8 项」✅、牌堆页基线 ✅ |
| **审计收官** | 全部主要页面+低频页（使用教程/实验室/关于）dump 审计完成，零新异常 |
| **走查收官** | 主题 1 高风险区全部走查完毕（月份合批三路自洽、actions 槽、快捷按钮持久化），除 r155 一个实锤修复外全部自洽 |
| **考古定案** | 整理范围主入口=长期已知限制（spec 107 时代起模拟器未果）——**转 8.1 待验表请用户演示实际路径** |

## 当前健康状态

- 单测 **555/0/8**；dexdump 五大核心函数全部 <250（主函数 243/DeckContent 158）
- 模拟器装 0.53.1（versionCode 149）冒烟无异常；版本一致性全链核对通过
- **无回归、无未提交改动、无未记录问题**

## 明早验收建议（按序）

1. 手机独有软删全流程（真机，HANDOFF 8.1 表首行）
2. 回收站分组开关 + 清空弹窗分相册明细（真机）
3. 下拉刷新圈位置与时长手感（r150 定稿形态）
4. 字号八档观感（147 处漂移复核）
5. P4 上下文菜单拍板 / NAS 备份状态提示需求确认


---

# 🌅 明早验收段（2026-11-05 · 任务 C 梳理 + 任务 D 清单，均未动代码等拍板）

## 任务 C：相册页右上角 ⋮ 菜单三功能梳理（AlbumViewScreen）

| 菜单项 | 后端调用 | 实际效果 | 恢复方式 | 图库还看得到吗 |
|---|---|---|---|---|
| 屏蔽图集/取消屏蔽 | `setAlbumExcludedFromRecommend` | 只把该图集**从牌堆推荐池排除**，图库照常显示 | 同菜单「取消屏蔽」或 设置→隐藏与屏蔽图集管理 | ✅ 看得到 |
| 隐藏相册 | `hideAlbum` | `isHidden=true`，图库列表不显示（显示隐藏开关可见） | 图库「显示隐藏」开关 / 同菜单「取消隐藏」 | ❌ 看不到 |
| 从列表移除 | **`hideAlbum`（与上一条完全同一个调用）** | **与「隐藏相册」一模一样**，仅 Toast 文案不同 | 图库「显示隐藏」开关 | ❌ 看不到 |

**重合结论（比用户感觉的还重）**：「隐藏相册」和「从列表移除」是**同一后端调用的两个入口**（r174 把「删除相册」改成 hideAlbum 后造成的重复），非隐藏相册的菜单里**两个同时出现**；已隐藏相册的菜单里「取消隐藏」和「从列表移除」（再次隐藏=无意义操作）也会同时出现。

**精简建议（等拍板，未动代码）**：
1. **合并为一项**「隐藏相册」：文案带上恢复提示（吸收「从列表移除」的 Toast 优点），删掉重复项；已隐藏状态下只显示「取消隐藏」。
2. **「屏蔽图集」改名降误解**：它不隐藏任何东西、只影响牌堆推荐——建议改叫「不整理这个图集」（副文案：照片仍会在图库显示，只是不再出现在待整理卡里）。
3. 若担心有人习惯「从列表移除」这个叫法，可保留叫法但删另一个（两选一，效果无差）。

## 任务 D：NAS 同步还能优化什么（清单，等拍板）

r168–r172 已做：手机侧规模熔断、部分失败半状态、回收站授权整批、批量授权、安全三件套、四簇 15 条（MediaStore 查重、迁移提示等）。还没做的方向：

| # | 方向 | 一句话价值 | 量级 |
|---|---|---|---|
| 1 | **增量同步（mtime/指纹级）** | 现在每轮全库重扫对账（315 个目录剪枝只省 PROPFIND，对账仍全量），增量能让日常同步从分钟级到秒级 | 大 |
| 2 | **冲突策略可视化** | 同名同大小但内容不同的项现在怎么处理不可见，出问题难解释 | 中 |
| 3 | **同步报告/历史** | 每轮「动了什么」只进日志，App 内看不到历史记录 | 中 |
| 4 | **定时/时段同步** | 现在只有「打开 App 时自动扫描」四档；可加仅充电/WiFi 时自动跑 | 小 |
| 5 | **系统通知** | 扫描/同步完成、发现大批差异时发通知，不用开着 App 等 | 小 |
| 6 | **断点续传（执行层）** | 批量镜像/隔离执行到一半退出 App，只能整轮重来 | 中 |
| 7 | **选择性双向** | 现在 NAS→手机方向只有隔离；可加「NAS 删除→手机隐藏」软镜像 | 大 |
| 8 | **NAS 侧目录健康检查** | 备份目录被外部工具改名/移动时提前发现（现在靠匹配率暴跌被动发现） | 中 |
| 9 | **照片压缩/格式白名单** | RAW/动图等大文件是否同步做成显式开关 | 小 |

---

**任务 A/B 已出货**（r177 失效文件夹键可见化、r178 相册删空自动消失）；**任务 E/F（单图查看器手势与按天月年分组）下一轮开工**；任务 C/D 本文等拍板。