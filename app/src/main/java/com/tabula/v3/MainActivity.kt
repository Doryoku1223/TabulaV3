package com.tabula.v3

import com.liangqing.photos.ui.toRecycleImageFile
import android.graphics.Color as AndroidColor
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
// task: shell-i18n
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.CardStyleMode
import com.tabula.v3.data.preferences.SnoozeEntry
import com.tabula.v3.data.preferences.SnoozeStore
import com.tabula.v3.data.preferences.SourceImageDeletionStrategy
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.data.repository.FileOperationManager
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.data.repository.RecycleBinManager
import com.tabula.v3.data.repository.RecommendationEngine
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.AlbumCleanupInfo
import com.tabula.v3.permission.MediaPermissionPolicy
import com.tabula.v3.ui.components.liquidGlassBackdrop
import com.tabula.v3.ui.components.UndoSnackbarBottom
import com.tabula.v3.ui.navigation.AppScreen
import com.tabula.v3.ui.navigation.PredictiveBackContainer
import com.tabula.v3.ui.screens.AboutScreen
import com.tabula.v3.ui.screens.DeckScreen
import com.tabula.v3.ui.screens.RecycleBinScreen
import com.tabula.v3.ui.screens.SettingsScreen
import com.tabula.v3.ui.screens.SettingsActions
import com.tabula.v3.ui.screens.SettingsDisplayState
import com.tabula.v3.ui.screens.SettingsIndexState
import com.tabula.v3.ui.screens.SupportScreen
import com.tabula.v3.ui.screens.VibrationSoundScreen
import com.tabula.v3.ui.screens.TagOrganizeScreen
import com.tabula.v3.ui.screens.DisplaySettingsScreen
import com.tabula.v3.ui.screens.OcrIndexScreen
import com.tabula.v3.ui.screens.TopLargeFilesScreen
// task: P1-1 大文件页接线 —— 统计页「最大 20 张照片」合计字节要与大文件页同一口径。
import com.tabula.v3.ui.screens.topLargeFiles
import com.tabula.v3.ui.screens.PhotoSearchScreen
import com.tabula.v3.ui.screens.ReminderSettingsActions
import com.tabula.v3.ui.screens.ReminderSettingsScreen
import com.tabula.v3.ui.screens.ReminderSettingsState
import com.tabula.v3.ui.screens.settingsColors
import com.tabula.v3.ui.screens.StatisticsScreen
import com.tabula.v3.ui.screens.AlbumViewScreen
import com.tabula.v3.ui.screens.OnboardingScreen
import com.tabula.v3.ui.screens.PersonalizationScreen
import com.tabula.v3.ui.screens.DisclaimerScreen
import com.tabula.v3.ui.screens.PrivacyPolicyScreen
import com.tabula.v3.ui.screens.TutorialScreen
import com.tabula.v3.ui.screens.OtherAlbumsScreen
import com.tabula.v3.data.repository.AlbumManager
import com.tabula.v3.data.model.Album
import androidx.compose.runtime.collectAsState
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.screens.AlbumTagManagementScreen
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.util.clearCardPlaceCache
import com.tabula.v3.ui.theme.TabulaTheme
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.service.FluidCloudService
import android.widget.Toast
import com.tabula.v3.ui.components.isBackdropLiquidGlassSupported
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.theme.LqColor

/**
 * MainActivity - Tabula 应用入口
 *
 * 核心功能：
 * 1. 沉浸式 Edge-to-Edge UI
 * 2. 权限管理（READ_MEDIA_IMAGES）
 * 3. 简单路由管理
 * 4. ColorOS 16 风格预测性返回
 */
class MainActivity : ComponentActivity() {

    private var hasPermission by mutableStateOf(false)

    /**
     * 权限结果到达后 +1。
     *
     * `hasPermission` 只看照片，刚授完视频权限时它常常没变，池子就不会重取 ——
     * 用户视角就是"我明明同意了授权，卡片还是空的"。
     */
    var permissionGrantTick by mutableIntStateOf(0)
        private set
    
    // 整理进度提醒：跟踪当前批次剩余数量（开关每次从 prefs 现读，见 onStop）
    private var currentBatchRemaining = 0

    // 权限请求
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grantResults ->
        val sdkInt = android.os.Build.VERSION.SDK_INT
        hasPermission = MediaPermissionPolicy.hasMediaReadPermission(sdkInt) { permission ->
            grantResults[permission] == true ||
                ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }

        if (!hasPermission) {
            val requestedPermissions = MediaPermissionPolicy.requiredPermissionsForSdk(sdkInt)
            val shouldShowRationale = requestedPermissions.any { permission ->
                shouldShowRequestPermissionRationale(permission)
            }
            if (!shouldShowRationale) {
                Log.w("MainActivity", "Permission permanently denied, user should enable it in settings")
            }
        }
        permissionGrantTick++
    }

    private lateinit var deletePermissionLauncher: ActivityResultLauncher<IntentSenderRequest>
    private var onDeletePermissionResult: ((Boolean) -> Unit)? = null

    /** 位置权限是否已经弹过：永久拒绝后再 launch 不会弹框，要改为把用户送去应用详情页。 */
    private var mediaLocationAsked = false

    /**
     * 按**已存的主题偏好**定窗口底色（在 super.onCreate 之前）。
     * 跟随系统时由 values-night 的 windowBackground 变体负责；用户在 App 里手动选了
     * 深色/浅色，就绕开系统昼夜状态直接定色，避免"系统浅色 + App 深色"仍闪白。
     */
    private fun applyWindowTheme() {
        val nightFlag = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val dark = when (AppPreferences(this).themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            else -> nightFlag == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        setTheme(if (dark) R.style.Theme_TabulaV3_Dark else R.style.Theme_TabulaV3_Light)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 冷启动首帧是系统按主题的 windowBackground 画的，Compose 主题要到 setContent 才生效 ——
        // 不先定底色，夜间模式下就会先白一下（r162）。
        applyWindowTheme()
        // 使用完全透明的导航栏样式，实现沉浸式体验
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)

        checkPermission()
        // 两次权限申请不能同时发起：先补视频，视频没发起时才补"照片位置"。
        if (!maybeAskForVideoPermission()) maybeAskForMediaLocationPermission()

        // 初始化删除权限启动器
        deletePermissionLauncher = registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->
            val success = result.resultCode == Activity.RESULT_OK
            onDeletePermissionResult?.invoke(success)
            onDeletePermissionResult = null
        }

        setContent {
            val context = LocalContext.current
            val preferences = remember { AppPreferences(context) }
            var currentTheme by remember { mutableStateOf(preferences.themeMode) }
            
            // 液态玻璃实验室功能（独立于主题）
            var liquidGlassLabEnabled by remember { mutableStateOf(preferences.liquidGlassLabEnabled) }
            // r451 / iOS 27：玻璃强度滑块（0 超清 / 50 默认 / 100 完全着色）。
            var glassIntensity by remember { mutableStateOf(preferences.liquidGlassIntensity) }

            // 根据设置决定深色模式
            val darkTheme = when (currentTheme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.LIQUID_GLASS -> false  // 兼容旧数据，降级为 SYSTEM 行为
            }
            
            // r792（真机实测 720dp + 浅色主题）：`enableEdgeToEdge(SystemBarStyle.auto(...))`
            // 是按**系统** uiMode 判定系统栏图标明暗的，而 App 支持「系统深色 + App 浅色」
            // 这种组合 —— 此时状态栏图标仍是白色，压在浅色顶栏上几乎看不见（时间/电量近乎消失）。
            // 系统栏图标明暗必须跟 **App 自己解析出来的 darkTheme** 走。
            val rootView = LocalView.current
            SideEffect {
                val window = (rootView.context as? Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, rootView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            // 是否启用液态玻璃效果（来自实验室设置，而非主题）。
            // AGSL RuntimeShader 从 API 33 起可用，与 isBackdropLiquidGlassSupported 对齐。
            val liquidGlassEnabled = liquidGlassLabEnabled && android.os.Build.VERSION.SDK_INT >= 33

            TabulaTheme(
                darkTheme = darkTheme,
                liquidGlassEnabled = liquidGlassEnabled,
                glassIntensity = glassIntensity,
                onGlassIntensityChange = { value ->
                    glassIntensity = value
                    preferences.liquidGlassIntensity = value
                }
            ) {
                if (hasPermission) {
                    TabulaApp(
                        preferences = preferences,
                        permissionGrantTick = permissionGrantTick,
                        onThemeChange = { theme ->
                            currentTheme = theme
                            preferences.themeMode = theme
                        },
                        onRequestDeletePermission = { intentSender, callback ->
                            onDeletePermissionResult = callback
                            deletePermissionLauncher.launch(
                                IntentSenderRequest.Builder(intentSender).build()
                            )
                        },
                        liquidGlassLabEnabled = liquidGlassLabEnabled,
                        onLiquidGlassLabEnabledChange = { enabled ->
                            liquidGlassLabEnabled = enabled
                            preferences.liquidGlassLabEnabled = enabled
                        }
                    )
                } else {
                    PermissionRequestScreen(
                        onRequestPermission = { requestPermission() }
                    )
                }
            }
        
        }
    }
    
    override fun onResume() {
        super.onResume()
        // 返回应用时重新检查权限（用户可能在系统设置中撤销了权限）
        checkPermission()
        // r592：回到前台 ⇒ 叫醒索引循环（onStop 里挂起过）。
        com.liangqing.photos.index.LocalIndexRunner.setAppForeground(true)
        // 返回应用时隐藏整理进度提醒
        FluidCloudService.hide(this)
    }
    
    override fun onStop() {
        super.onStop()
        // r592：App 整体退到后台 ⇒ 让索引循环挂起（否则满速推理会饿死主线程，
        // 实测 ANR 后被系统杀进程，索引反而断得更彻底）。
        com.liangqing.photos.index.LocalIndexRunner.setAppForeground(false)
        // 离开应用时，如果有未完成的批次，则显示整理进度提醒。
        // r382：开关状态不再依赖 DeckScreen 回调里带过来的旧值（在实验室刚打开时，
        // 那个回调要等批次下标变化才触发，isFluidCloudEnabled 会一直是 false），
        // 直接由 FluidCloudService.show 现读 prefs.fluidCloudEnabled。
        if (currentBatchRemaining > 0) {
            FluidCloudService.show(this, currentBatchRemaining)
        }
    }
    
    /**
     * 更新批次剩余数量（供 Composable 调用）
     */
    fun updateBatchRemaining(remaining: Int) {
        currentBatchRemaining = remaining
    }

    private fun checkPermission() {
        val sdkInt = android.os.Build.VERSION.SDK_INT
        hasPermission = MediaPermissionPolicy.hasMediaReadPermission(sdkInt) { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestPermission() {
        val permissions = MediaPermissionPolicy.requiredPermissionsForSdk(android.os.Build.VERSION.SDK_INT)
        permissionLauncher.launch(permissions)
    }

    /**
     * 从旧版本升级上来的用户：照片权限早就有，**视频权限从来没被问过** ——
     * `MediaStore.Video` 查询会安静地返回 0 行，表现就是「视频」永远是空的，
     * 而界面上没有任何东西提示"少了一项权限"。这里补问一次。
     *
     * 只问一次（`videoPermissionAsked`）：被永久拒绝后再弹就是骚扰，改为在「整理范围 → 类型」下说明。
     */
    private fun maybeAskForVideoPermission(): Boolean {
        val sdkInt = android.os.Build.VERSION.SDK_INT
        val granted = MediaPermissionPolicy.hasVideoReadPermission(sdkInt) { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) return false
        val prefs = AppPreferences(this)
        if (prefs.videoPermissionAsked) return false
        prefs.videoPermissionAsked = true
        permissionLauncher.launch(MediaPermissionPolicy.requiredPermissionsForSdk(sdkInt))
        return true
    }

    /**
     * 升级上来的用户：照片权限早就有，"照片位置"权限却从来没被问过 ——
     * 系统于是把 EXIF 里的 GPS 抹成 0，界面表现就是"地点开关打开了，却永远没有地点"。
     *
     * 只在地点开关已打开时补问一次（关着的人并不需要它），被拒绝后就靠设置页那行橙色提示。
     * 返回是否发起了申请。
     */
    private fun maybeAskForMediaLocationPermission(): Boolean {
        val sdkInt = android.os.Build.VERSION.SDK_INT
        val permission = MediaPermissionPolicy.mediaLocationPermissionForSdk(sdkInt) ?: return false
        val isGranted = { p: String ->
            ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
        }
        if (isGranted(permission)) return false
        // 还没有照片权限时先别问：那条链路正在引导页里处理，两条同时弹会互相顶掉。
        if (!MediaPermissionPolicy.hasMediaReadPermission(sdkInt, isGranted)) return false
        val prefs = AppPreferences(this)
        if (!prefs.showCardLocation || prefs.mediaLocationPermissionAsked) return false
        prefs.mediaLocationPermissionAsked = true
        mediaLocationAsked = true
        permissionLauncher.launch(arrayOf(permission))
        return true
    }

    /**
     * 申请「照片位置」权限（ACCESS_MEDIA_LOCATION）。
     *
     * 与读照片是两条独立权限：没有它照片照样能看，但 EXIF 里的 GPS 会被系统抹成 0。
     * 用户把「元数据里显示地点」打开、或点了设置页的授权提示时调用。
     *
     * 被永久拒绝后再 launch 不会弹任何东西，只能把用户送到应用详情页 —— 否则"点了没反应"，
     * 看起来就像应用坏了。
     */
    fun requestMediaLocationPermission() {
        val permission = MediaPermissionPolicy.mediaLocationPermissionForSdk(android.os.Build.VERSION.SDK_INT) ?: return
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) return
        if (mediaLocationAsked && !shouldShowRequestPermissionRationale(permission)) {
            startActivity(
                Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", packageName, null)
                )
            )
            return
        }
        mediaLocationAsked = true
        permissionLauncher.launch(arrayOf(permission))
    }

}

/**
 * Tabula 应用主体
 *
 * 包含路由管理和预测性返回动画
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun TabulaApp(
    preferences: AppPreferences,
    onThemeChange: (ThemeMode) -> Unit,
    onRequestDeletePermission: (android.content.IntentSender, (Boolean) -> Unit) -> Unit,
    liquidGlassLabEnabled: Boolean = false,
    onLiquidGlassLabEnabledChange: (Boolean) -> Unit = {},
    /** 权限结果计数；变化时重取媒体池（刚授完视频权限，池子必须重查一次）。 */
    permissionGrantTick: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    // ========== 使用前须知状态 ==========
    // 只在首次启动时显示，确认后不再弹出
    var showDisclaimer by rememberSaveable { mutableStateOf(!preferences.hasAcknowledgedDisclaimer) }

    // ========== 引导流程状态 ==========
    // 只在首次启动时显示引导流程
    // 使用 rememberSaveable 保存状态，避免配置变更时丢失
    var showOnboarding by rememberSaveable { mutableStateOf(!preferences.hasCompletedOnboarding) }
    
    // 监听 preferences.hasCompletedOnboarding 变化，保持状态同步
    LaunchedEffect(preferences.hasCompletedOnboarding) {
        if (preferences.hasCompletedOnboarding) {
            showOnboarding = false
        }
    }

    // ========== 设置 ==========
    var currentBatchSize by remember { mutableIntStateOf(preferences.batchSize) }
    var currentTopBarMode by remember { mutableStateOf(preferences.topBarDisplayMode) }
    var showDeleteConfirm by remember { mutableStateOf(preferences.showDeleteConfirm) }
    // r362：§0.4 #10 周提醒开关——必须是 Compose 状态（直读 prefs 不会触发重组，开关点了不动）。
    var weeklyReminderEnabled by remember { mutableStateOf(preferences.weeklyReminderEnabled) }
    var showHdrBadges by remember { mutableStateOf(preferences.showHdrBadges) }
    var showMotionBadges by remember { mutableStateOf(preferences.showMotionBadges) }
    var showCardMetadata by remember { mutableStateOf(preferences.showCardMetadata) }
    var showCardLocation by remember { mutableStateOf(preferences.showCardLocation) }
    var poolLoadedOnce by remember { mutableStateOf(false) }
    var cardStyleMode by remember { mutableStateOf(preferences.cardStyleMode) }
    var swipeStyle by remember { mutableStateOf(preferences.swipeStyle) }
    // 标签收纳设置
    var tagSelectionMode by remember { mutableStateOf(preferences.tagSelectionMode) }
    var tagSwitchSpeed by remember { mutableFloatStateOf(preferences.tagSwitchSpeed) }
    var tagsPerRow by remember { mutableIntStateOf(preferences.tagsPerRow) }
    var playMotionSound by remember { mutableStateOf(preferences.playMotionSound) }
    var motionSoundVolume by remember { mutableIntStateOf(preferences.motionSoundVolume) }
    var hapticEnabled by remember { mutableStateOf(preferences.hapticEnabled) }
    var hapticStrength by remember { mutableIntStateOf(preferences.hapticStrength) }
    var swipeHapticsEnabled by remember { mutableStateOf(preferences.swipeHapticsEnabled) }
    var fluidCloudEnabled by remember { mutableStateOf(preferences.fluidCloudEnabled) }
    
    // ========== 快捷操作按钮状态 ==========
    var quickActionEnabled by remember { mutableStateOf(preferences.quickActionButtonEnabled) }
    var quickActionButtonX by remember { mutableFloatStateOf(preferences.quickActionButtonX) }
    var quickActionButtonY by remember { mutableFloatStateOf(preferences.quickActionButtonY) }

    // ========== 路由状态 ==========
    // 启动顺序：引导页 -> 个性化设置 -> 使用前须知 -> 主界面
    var currentScreen by remember {
        mutableStateOf(
            when {
                showOnboarding -> AppScreen.ONBOARDING
                showDisclaimer -> AppScreen.DISCLAIMER
                else -> AppScreen.DECK
            }
        )
    }
    var selectedAlbumId by remember { mutableStateOf<String?>(null) }
    var isAlbumMode by remember { mutableStateOf(false) }
    // 「NAS 同步」页的图库入口每次点击都 +1：图库列表据此自动滚到「NAS 清单」段头
    var scrollToNasSignal by remember { mutableIntStateOf(0) }
    var showHiddenAlbums by remember { mutableStateOf(false) }
    var otherAlbumsForNavigation by remember { mutableStateOf<List<Album>>(emptyList()) }

    // ========== 媒体数据状态 ==========
    // 照片与视频混在同一个池子里 —— MediaStore 两张表的 _ID 各自自增，同号必然撞车，
    // 所以池内一律用 ImageFile.key（URI）辨认条目，绝不按裸 id 匹配。
    var allImages by remember { mutableStateOf<List<ImageFile>>(emptyList()) }    // 用于主界面卡片整理的媒体列表（排除已归类到 Tabula 图集的照片；视频不属于图集，全量进池）
    var imagesForSorting by remember { mutableStateOf<List<ImageFile>>(emptyList()) }
    var deletedImages by remember { mutableStateOf<List<ImageFile>>(emptyList()) }

    // r551：文字索引的进度（设置页「文字索引」条目显示「已索引 X / Y 张」）。
    // r555：分母从「只截图」扩到**全部照片**（不含视频），分子每次进设置页从库里重读 ——
    // OCR 页跑完返回时会刷新。
    val ocrIndexableCount = remember(allImages) {
        com.liangqing.photos.ocr.OcrIndexer.indexableCount(allImages)
    }
    var ocrIndexedCount by remember { mutableIntStateOf(0) }
    // r558：场景/物品识别（ML Kit 图像标签）的进度，与文字索引并列显示。
    val visionIndexableCount = remember(allImages) {
        com.liangqing.photos.vision.VisionIndexer.indexableCount(allImages)
    }
    var visionIndexedCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(currentScreen, allImages) {
        if (currentScreen == AppScreen.SETTINGS) {
            // r592（用户报障「场景 109%」）：分子的口径必须与分母一致。
            // 原来直接读 `indexedCount()`（整库行数），而分母是**当前图库**张数 ——
            // 库里只要残留几条已删照片的索引行（测试探针、用户删过的图），
            // 分子就大于分母，设置页显示「场景 109%」。
            // 现在分子改成「当前图库的 key 里，有多少条已索引」，与分母同源。
            val keys = allImages.mapTo(HashSet(allImages.size)) { it.key }
            ocrIndexedCount = withContext(Dispatchers.IO) {
                runCatching {
                    val repo = com.liangqing.photos.ocr.OcrIndexRepository.of(context)
                    repo.indexedKeys().count { it in keys }
                }.getOrDefault(0)
            }
            visionIndexedCount = withContext(Dispatchers.IO) {
                runCatching {
                    val repo = com.liangqing.photos.vision.VisionIndexRepository.of(context)
                    repo.indexedKeys().count { it in keys }
                }.getOrDefault(0)
            }
        }
    }

    // r232：软删后的一行撤销条；null = 没有待撤销的动作。
    var undoableSoftDelete by remember { mutableStateOf<List<ImageFile>?>(null) }

    // 软删的照片**文件仍在 MediaStore 里**，所以每个列表都必须先减掉回收站中的项 ——
    // 否则用户看到的就是"删了又回来了"。此前牌堆上滑只改内存、没有这层过滤，
    // 重启或刷新后照片会重新出现在牌堆和相册里（这次一起补上）。
    val recycledKeys = remember(deletedImages) {
        // r811：这一份要喂给 AlbumViewScreen（吃 ImmutableSet），在这里一次转好，两处调用都不用再转。
        com.liangqing.photos.recycle.RecycleVisibility.keysOf(deletedImages).toImmutableSet()
    }
    // r544 建立、r584 续跑、r592 彻底搬到进程级：
    // 索引的**后台续跑循环**（OCR 300 + 场景 200 一轮，追平后等相册变化）原来写在这里的
    // `LaunchedEffect(Unit)` 里 —— 它绑的是 Activity 的 composition，用户按返回键退出 App
    // 或系统回收 Activity，协程立刻被取消（真机日志实测「The coroutine scope left the
    // composition」）。这正是用户报的「不会自己在后台索引」的根子。
    //
    // 现在循环整个搬进 `LocalIndexRunner`（进程级 SupervisorJob），这里只做两件事：
    // ① 把最新图库推给它；② 确保循环活着（幂等，每次进 Activity 都调一次也无害）。
    LaunchedEffect(Unit) {
        com.liangqing.photos.index.LocalIndexRunner.ensureBackgroundLoop(context)
    }
    LaunchedEffect(allImages) {
        com.liangqing.photos.index.LocalIndexRunner.updatePool(allImages)
    }

    val visibleImages = remember(allImages, recycledKeys) {
        com.liangqing.photos.recycle.RecycleVisibility.hide(allImages, recycledKeys)
    }
    val visibleForSorting = remember(imagesForSorting, recycledKeys) {
        // r817：牌堆入口吃 ImmutableList —— 在既有 remember 里转，不新增局部量。
        com.liangqing.photos.recycle.RecycleVisibility.hide(imagesForSorting, recycledKeys).toImmutableList()
    }
    // 图集页的查找池：照片 + 视频同列（r193 起）。之所以能混：宫格与图集内容都改用 uri 基的
    // image.key 认人，两张表 _ID 同号不再串号。张数由 BucketMedia.withVideoCounts 与条目同源。
    // 视频不支持「设为封面」（PhotoGridItem 对视频不传 onSetCover）。
    // r797：OtherAlbumsScreen 的参数改吃 ImmutableList，这里一次性转（remember 住，不每帧复制）。
    val mediaForAlbums = remember(visibleImages) { visibleImages.toImmutableList() }
    var systemBuckets by remember { mutableStateOf<List<LocalImageRepository.SystemBucket>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    /**
     * 「这一轮相册重读还在跑」的标志位，专门给下拉刷新等收尾用（r167）。
     * 不复用 [isLoading]：那个会驱动整屏加载态，图库主页刷新时不该闪一下。
     */
    var albumReloadInFlight by remember { mutableStateOf(false) }
    // 视频在照片之后后台装载：装载期间牌堆底部给一句轻提示
    var videosLoading by remember { mutableStateOf(false) }

    // 管理器
    val fileOperationManager = remember { FileOperationManager(context) }
    val deletePipeline = remember { com.liangqing.photos.di.SyncGraph.deletePipeline(context) }
    // 深扫缓存：实况 / 屏幕录制没有系统列，只能扫一遍存下来
    val mediaFeatures = remember { com.tabula.v3.data.media.MediaFeatureRepository.get(context) }
    var featureScan by remember { mutableStateOf(com.tabula.v3.data.media.FeatureScanUiState()) }
    var featureVersion by remember { mutableIntStateOf(0) }
    /**
     * r201：全量媒体池就绪的代数。照片先到、视频后台补入，只有两段都落地才 +1 ——
     * 早半步触发自动深扫会把「屏幕录制」这类全视频类型整批漏掉。
     */
    var featurePoolVersion by remember { mutableIntStateOf(0) }
    /** 上一轮缓存的 meta 读完了，自动扫描才有依据（避免两个 effect 抢着写同一份 state）。 */
    var featureMetaReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // r243「一次性补存量」：冷启动排一次后台指纹补算。页面只读已有指纹立刻出结果，
        // 不再像 r242 那样在聚类前同步等 25 秒；重复排队由 Worker 的 running 标记挡住。
        com.liangqing.photos.hash.HashBackfillScheduler.enqueueIfNeeded(context)
        val meta = withContext(Dispatchers.IO) {
            mediaFeatures.warmUp()
            mediaFeatures.meta()
        }
        if (meta != null) {
            featureScan = featureScan.copy(
                scannedItems = meta.scannedItems,
                hits = meta.hits,
                scanVersion = featureScan.scanVersion + 1
            )
        }
        featureMetaReady = true
    }

    /** 手动按钮与冷启动自动扫描共用的主体；[auto] 只影响日志与提示文案。 */
    fun scanMediaFeatures(auto: Boolean = false) {
        if (featureScan.isScanning) return
        val pool = allImages
        if (pool.isEmpty()) {
            // 以前这里是静默 return：按钮点了没反应，用户分不清"没扫"还是"扫不了"。
            // task: shell-i18n
            featureScan = featureScan.copy(note = context.getString(R.string.shell_feature_scan_not_ready))
            return
        }
        android.util.Log.i(
            "FeatureAutoScan",
            "start auto=$auto items=${pool.size} cached=${featureScan.scannedItems}"
        )
        featureScan = featureScan.copy(
            isScanning = true,
            done = 0,
            total = pool.size,
            // task: shell-i18n
            note = if (auto) context.getString(R.string.shell_feature_scan_auto_note) else null
        )
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                mediaFeatures.scan(pool) { progress ->
                    featureScan = featureScan.copy(done = progress.done, total = progress.total)
                }
            }
            featureScan = featureScan.copy(
                isScanning = false,
                done = outcome.scanned,
                total = outcome.total,
                scannedItems = outcome.scanned,
                hits = outcome.hits,
                scanVersion = featureScan.scanVersion + 1,
                note = null
            )
            // 缓存变了，池子的筛选结果要重算
            featureVersion++
            android.util.Log.i(
                "FeatureAutoScan",
                "done auto=$auto items=${outcome.scanned} hits=${outcome.hits}"
            )
        }
    }

    // r201：一开 App 就在后台把本机全库扫一遍（缓存够新就跳过，纯本地、不联网）。
    // 触发点挂在"照片 + 视频都落地"的代数上，而不是 isLoading —— 照片就绪时视频还没进池。
    LaunchedEffect(featurePoolVersion, featureMetaReady) {
        if (featurePoolVersion == 0 || !featureMetaReady) return@LaunchedEffect
        val pool = allImages
        if (pool.isEmpty()) return@LaunchedEffect
        val meta = withContext(Dispatchers.IO) { mediaFeatures.meta() }
        val shouldScan = com.tabula.v3.data.media.MediaFeatureScanPolicy.shouldAutoScan(
            meta, pool.size, System.currentTimeMillis()
        )
        android.util.Log.i(
            "FeatureAutoScan",
            "cold-start pool=${pool.size} meta=${meta?.scannedItems ?: 0}@${meta?.scannedAt ?: 0} shouldScan=$shouldScan"
        )
        if (shouldScan) scanMediaFeatures(auto = true)
    }

    // 只登记"确认删掉了"的那些：权限分支里成功与否要等 verifyDeletion，提前记账会在用户拒绝授权时误删 NAS 副本。
    fun recordCullIntent(images: List<ImageFile>, deletedUris: Set<android.net.Uri>) {
        val confirmed = images.filter { deletedUris.contains(it.uri) }
        if (confirmed.isEmpty()) return
        scope.launch {
            deletePipeline.recordCull(
                confirmed.map { com.liangqing.photos.sync.DeletableMedia(it.uri.toString(), it.displayName, it.size) }
            )
        }
    }

    fun recordCullIntentByUris(deletedUris: Set<String>) {
        if (deletedUris.isEmpty()) return
        scope.launch { deletePipeline.recordCullByUris(deletedUris.toList()) }
    }
    val recycleBinManager = remember { RecycleBinManager.getInstance(context) }
    // r249：清理战果累计——全 App 所有软删路径共用一条链，在这里尾端累加一次即可全覆盖。
    val cleanupStatsStore = remember { com.tabula.v3.data.repository.CleanupStatsStore(context) }
    val albumManager = remember { AlbumManager.getInstance(context) }
    val recommendationEngine = remember { RecommendationEngine.getInstance(context) }
    val albumCleanupEngine = remember { AlbumCleanupEngine.getInstance(context) }
    val albums by albumManager.albums.collectAsState()

    // 图集卡与系统相册行上的「N 张」来自 MediaStore 聚合计数，不会自己减掉回收站里的项。
    // 软删之后不做这一步就会出现"点进去少一张、外面数字没变"—— 两处显示必须一起扣。
    // 相册 ↔ 系统目录的对应关系沿用既有的那套判断（路径末段等于 bucketDisplayName）。
    val recycledByBucket = remember(deletedImages) {
        com.liangqing.photos.recycle.RecycleVisibility.countByBucket(deletedImages)
    }
    val shownAlbums = remember(albums, recycledByBucket) {
        com.liangqing.photos.recycle.RecycleVisibility.adjustAlbumCounts(albums, recycledByBucket)
    }
    val shownBuckets = remember(systemBuckets, recycledByBucket) {
        com.liangqing.photos.recycle.RecycleVisibility.adjustBucketCounts(systemBuckets, recycledByBucket)
    }
    // r520（detekt 死码清理）：albumMappings 订阅后本组合从未读取——**保守保留**：
    // collectAsState 的订阅会让 mappings 变化触发本组合重组，可能存在隐式依赖
    // （r157 死字段教训：没考古把握不删）。detekt 抑制见声明行。
    @Suppress("UnusedPrivateProperty")
    val albumMappings by albumManager.mappings.collectAsState()
    val excludedAlbumCount by albumManager.excludedAlbumCount.collectAsState()
    val hiddenAlbumCount by albumManager.hiddenAlbumCount.collectAsState()
    
    // ========== 图集清理状态 ==========
    var albumCleanupInfos by remember { mutableStateOf<List<AlbumCleanupInfo>>(emptyList()) }
    
    // 图集清理模式状态（提升到 TabulaApp 级别，避免导航时丢失）
    var isAlbumCleanupMode by remember { mutableStateOf(false) }
    var selectedCleanupAlbum by remember { mutableStateOf<Album?>(null) }
    
    // 刷新图集清理信息的回调
    fun refreshAlbumCleanupInfos() {
        albumCleanupInfos = albums.map { album ->
            albumCleanupEngine.getAlbumCleanupInfo(album)
        }
    }

    // r776（用户拍板「那就复制，但是要有清理原图的选项」）：归档 = 复制，原图要另清。
    // 这个数字以前**只有图库顶栏**用（`pendingSourceImageUris.size`，且只在切到图集态时算一次），
    // 牌堆那条 `pendingCleanupCount` 参数从来没有实参 ⇒ 恒为 0 ⇒ 入口永远不显示。
    // 声明必须在这条 effect 之前（前向引用 Kotlin 不认）。
    var pendingCleanupCount by remember { mutableIntStateOf(0) }

    // 当 albums 变化时刷新清理信息
    LaunchedEffect(albums) {
        refreshAlbumCleanupInfos()
        // 图集一变（含「归类复制」后 imageCount 变化）就重算一次待清理原图张数。
        pendingCleanupCount = runCatching {
            albumManager.getCleanableUrisForAllAlbums().sourceUris.size
        }.getOrDefault(0)
    }

    // ========== 推荐模式刷新触发器 ==========
    // 用于在设置中切换推荐模式后，返回主页时刷新批次
    var recommendModeRefreshKey by remember { mutableIntStateOf(0) }
    // 专清批次也要按推荐模式排序，所以这里单独保留一份可观察的模式值
    var recommendMode by remember { mutableStateOf(preferences.recommendMode) }
    
    // ========== 原图删除提醒状态 ==========
    var showSourceImageDeletionDialog by remember { mutableStateOf(false) }
    // r883（真机 P1-1b）：点「稍后处理」只关窗、不记事，切回图库又弹（实测 2/2 都弹）。
    // 这里记住"用户已经推迟过的那批"，同一批不再自动弹；主动点「清理原图」入口仍然可用。
    // task: P1-2 snooze 落盘 —— 原来只活在这块 remember 里，杀进程/重启又弹，
    // 而弹窗旁边就是不可回头的「删除原图」；现在从 prefs 起手（SnoozeStore 编解码 + 清理）。
    var snoozedSourceUris by remember {
        val now = System.currentTimeMillis()
        val stored = SnoozeStore.decode(preferences.snoozedSourceEntries)
        // 此刻还没拿到 cleanableResult（要等下面那条 LaunchedEffect），所以先只按 7 天清：
        // 把自己当成 alive 传进去 = 「源文件是否还在」这条留到拿到当批源图后再判一次。
        val kept = SnoozeStore.pruneSnooze(stored, now, stored.mapTo(HashSet()) { it.uri })
        // 清理结果回写，别让过期条目一直堆在盘上（幂等的一次写，重复组合也只是写同样的值）。
        if (kept.size != stored.size) {
            preferences.snoozedSourceEntries = SnoozeStore.encode(kept)
        }
        mutableStateOf<Set<String>>(kept.mapTo(HashSet()) { it.uri })
    }
    var pendingSourceImageUris by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var sourceImageDeletionStrategy by remember { mutableStateOf(preferences.sourceImageDeletionStrategy) }
    
    // 监听图集模式切换，当切换到图集界面时检查是否需要提醒删除原图
    LaunchedEffect(isAlbumMode, sourceImageDeletionStrategy) {
        if (isAlbumMode) {
            // 获取所有待删除的原图
            val cleanableResult = albumManager.getCleanableUrisForAllAlbums()
            if (!cleanableResult.isEmpty && cleanableResult.sourceUris.isNotEmpty()) {
                pendingSourceImageUris = cleanableResult.sourceUris
                // task: P1-2 snooze 落盘 —— 拿到当批源图后按「源文件还在 + 未满 7 天」再清一次。
                // 上一步（remember）只做了时间清理；「源文件已删 / 已不再待清理」得靠这一份 alive 集合判。
                val aliveUris = cleanableResult.sourceUris.mapTo(HashSet()) { it.toString() }
                val snoozeNow = System.currentTimeMillis()
                val storedSnooze = SnoozeStore.decode(preferences.snoozedSourceEntries)
                val keptSnooze = SnoozeStore.pruneSnooze(storedSnooze, snoozeNow, aliveUris)
                if (keptSnooze.size != storedSnooze.size) {
                    preferences.snoozedSourceEntries = SnoozeStore.encode(keptSnooze)
                }
                snoozedSourceUris = snoozedSourceUris.intersect(keptSnooze.mapTo(HashSet()) { it.uri })
                // r883：同一批已被「稍后处理」过就不再自动弹（有新的一批才弹）。
                val hasFresh = cleanableResult.sourceUris.any { it.toString() !in snoozedSourceUris }
                // 仅在开启归档提醒时弹出对话框，关闭时只更新清理按钮计数
                if (sourceImageDeletionStrategy == SourceImageDeletionStrategy.ASK_EVERY_TIME && hasFresh) {
                    showSourceImageDeletionDialog = true
                }
            }
        }
    }

    // ========== 各页面的滚动状态（在 TabulaApp 级别保存，导航返回时保持位置） ==========
    val settingsScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    /**
     * 从系统设置页授权后回到 App，要能自己重查一次。
     *
     * App 内的授权框有 `permissionGrantTick` 兜住，但在「设置 → 应用 → 权限」里给权限时
     * 那个计数器不会动 —— 用户视角就是"我明明给了，还是说没有"。
     * 只在**池子是空的**且不是首次 resume 时才重查：29000 项的库全量重扫不便宜，
     * 而正常从相册页返回时池子必然非空，不会被误触发。
     */
    var resumeReloadTick by remember { mutableIntStateOf(0) }
    /** 图集内容重读信号：复制/移动成功后当前相册要真的少/多照片，不能只刷图集列表。 */
    var albumContentRefreshKey by remember { mutableIntStateOf(0) }
    /** pinned 集合的变更信号：偏好层是普通 SharedPreferences，没有变更通知，只能靠这里踢一脚。 */
    var pinnedRefreshKey by remember { mutableIntStateOf(0) }
    // 视频权限单独盯一份：在「设置 → 应用 → 权限」里补授予时 permissionGrantTick 不会动，
    // 而照片池非空也不会触发上面那条兜底 —— 结果就是视频要重启应用才出现。
    var canReadVideos by remember {
        mutableStateOf(
            MediaPermissionPolicy.hasVideoReadPermission(android.os.Build.VERSION.SDK_INT) { permission ->
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var firstResume by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (firstResume) {
                    firstResume = false
                } else {
                    if (allImages.isEmpty()) resumeReloadTick++
                    val nowGranted = MediaPermissionPolicy.hasVideoReadPermission(android.os.Build.VERSION.SDK_INT) { permission ->
                        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                    }
                    if (nowGranted != canReadVideos) canReadVideos = nowGranted
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 加载数据。以视频权限为 key：权限刚补上时必须重取，否则视频那一半要等重启才进池。
    // 照片先到先整理：照片查询比视频快得多（实测 2.8 万项 0.7s vs 2.5s），就绪一批放一批 ——
    // 用户不等第二段，视频随后在后台补进同一个池（池子本来就是照片+视频混着整理的）。
    LaunchedEffect(canReadVideos, permissionGrantTick, resumeReloadTick) {
        // 结束（含出异常）一定要收标志位 —— 下拉刷新的圈在等它。
        // 注意这里**不**置 true：这个 effect 也会被权限变更等路径触发，
        // 那样会让本来能用的界面闪一下加载态。要加载态由发起刷新的地方自己置。
        try {
        val repository = LocalImageRepository(context)
        videosLoading = canReadVideos
        val videosDeferred = async { if (canReadVideos) repository.loadVideos() else emptyList() }
        val loadResult = withContext(Dispatchers.IO) { repository.loadAllData() }
        // 回收站加载（与图集初始化无依赖，可并行）
        val deleted = withContext(Dispatchers.IO) { recycleBinManager.loadRecycleBin() }
        // 传入预加载的 bucket 数据，避免 AlbumManager 重复查询 MediaStore
        albumManager.initialize(preloadedBuckets = loadResult.systemBuckets)

        // 照片就绪：立即可以整理，不等视频
        allImages = loadResult.allImages
        imagesForSorting = loadResult.imagesExcludingTabula
        systemBuckets = loadResult.systemBuckets
        deletedImages = deleted
        isLoading = false

        // 换池子时 DeckScreen 只在当前批次空了以后才 refill，光靠 allImages 变化
        // 不会重取，所以催一次批次刷新 —— 和换推荐模式走同一条路。首次加载不催，避免开局闪一下。
        if (poolLoadedOnce) recommendModeRefreshKey++ else poolLoadedOnce = true

        // 视频后台补入。刻意不动 refreshKey：批次空了 DeckScreen 自己 refill，
        // 不打断用户正在整理的位置。
        val videos = videosDeferred.await()
        videosLoading = false
        if (videos.isNotEmpty()) {
            allImages = allImages + videos
            imagesForSorting = imagesForSorting + videos
            // 瓦片上的「N 张」必须和点进去的条目数同源：视频补进池子的同时把张数一起补上，
            // 否则外面写 2 张、点进去 4 个。首屏不等这一段（照片先到先整理），
            // 张数在视频落地那一刻对齐一次。
            val bucketsWithVideos = com.tabula.v3.data.repository.BucketMedia.withVideoCounts(
                loadResult.systemBuckets,
                videos.map { it.bucketDisplayName }
            )
            systemBuckets = bucketsWithVideos
            albumManager.refreshAlbumsFromSystem(bucketsWithVideos)
        }
        // r201：照片 + 视频都在池子里了，才允许冷启动自动深扫评估一次。
        // 放在 try 末尾而不是 finally：加载中途失败时不该拿半截池子去扫。
        featurePoolVersion++
        } finally {
            // 出异常也必须收掉标志位 —— 否则下拉刷新的圈会一直转下去。
            // 照片就绪时已经提前置过一次 false（视频是后台补入，不该让用户多等），
            // 这里只是兜底，语义不变。
            isLoading = false
            // 相册重读收尾：等这个位的是图库主页的刷新圈（r167），异常路径也必须收到。
            albumReloadInFlight = false
        }
    }

    /**
     * 执行删除操作
     */
    fun performDelete(image: ImageFile, onResult: (Boolean) -> Unit) {
        scope.launch {
            val result = fileOperationManager.deleteImage(image.uri)
            when (result) {
                is FileOperationManager.DeleteResult.Success -> {
                    val success = result.deleted.isNotEmpty()
                    Log.d("TabulaApp", "Deleted: ${image.displayName}, success=$success")
                    recordCullIntent(listOf(image), result.deleted)
                    // 相册页删除的照片也要进 App 内回收站——之前只有牌堆删除走这里，回收站因此空白
                    if (success) {
                        deletedImages = deletedImages + image.copy(deletedAt = System.currentTimeMillis())
                        recycleBinManager.addToRecycleBin(image)
                    }
                    onResult(success)
                }
                is FileOperationManager.DeleteResult.NeedsPermission -> {
                    onRequestDeletePermission(result.intentSender) { granted ->
                        if (granted) {
                            // 授权后验证实际删除结果
                            scope.launch {
                                val actuallyDeleted = fileOperationManager.verifyDeletion(result.pendingUris)
                                val success = actuallyDeleted.isNotEmpty()
                                Log.d("TabulaApp", "Delete permission granted for: ${image.displayName}, verified=$success")
                                recordCullIntent(listOf(image), actuallyDeleted)
                                if (success) {
                                    deletedImages = deletedImages + image.copy(deletedAt = System.currentTimeMillis())
                                    recycleBinManager.addToRecycleBin(image)
                                }
                                onResult(success)
                            }
                        } else {
                            Log.w("TabulaApp", "Delete permission denied for: ${image.displayName}")
                            onResult(false)
                        }
                    }
                }
                is FileOperationManager.DeleteResult.Error -> {
                    Log.e("TabulaApp", "Delete error: ${result.message}")
                    onResult(false)
                }
            }
        }
    }
    
    /**
     * Batch delete
     *
     * `recordToRecycleBin` 默认开：从相册页删要进 App 回收站。
     * 但**从回收站里「彻底删除」时必须关掉** —— 否则删完又把自己加回回收站，
     * 靠"调用方随后再移除"的先后顺序撑着，一改动就漏。
     */
    /**
     * 软删：文件留在原处，只记进 App 回收站，由回收站决定最终去向。
     * 相册页删除与手机独有清单删除共用这一个入口 —— r124 首版手机独有走的是
     * performDeleteBatch（createDeleteRequest 弹系统框 + 真动文件进 .globalTrash），
     * 与相册页"纯记账软删"不一致，用户报的就是这个。
     */
    fun softDeleteToRecycleBin(images: List<ImageFile>) {
        if (images.isEmpty()) return
        val now = System.currentTimeMillis()
        deletedImages = deletedImages + images.map { it.copy(deletedAt = now) }
        scope.launch { recycleBinManager.addAllToRecycleBin(images) }
        undoableSoftDelete = images
        // r249：清理战果累计——所有软删路径都过这里，一处累加全覆盖（只增不减）。
        cleanupStatsStore.addCleaned(images.size, images.sumOf { it.size })
    }

    /**
     * 把软删的项放回相册 —— 回收站的「还原」与删除后的「撤销」共用这一条，别长第二份。
     *
     * 软删只是记账（文件没动、MediaStore 没改），所以放回 = 摘掉 deletedImages 里那几条 +
     * 从回收站 json 删掉 + 把被过滤掉的池内列表补齐（是补缺不是重复添加）。
     * deletedAt 一律清 0：回收站里那份是带时间戳的副本，放回池子还留着时间戳就等于还在回收站。
     */
    fun restoreSoftDeleted(images: List<ImageFile>) {
        if (images.isEmpty()) return
        scope.launch {
            val keys = images.map { it.key }.toSet()
            // 放回前先验文件还在不在：老版本是「先真删再记回收站」的，那批遗留条目文件早没了，
            // 直接放回去只会多一张点不开的假照片。
            val stillThere = images.filter {
                com.liangqing.photos.recycle.RecycleVisibility.stillOnPhone(context.contentResolver, it)
            }
            if (stillThere.size != images.size) {
                val missing = images.size - stillThere.size
                Toast.makeText(
                    context,
                    // task: shell-i18n
                    if (stillThere.isEmpty()) context.getString(R.string.shell_restore_missing_all, missing)
                    else context.getString(R.string.shell_restore_missing_partial, missing, stillThere.size),
                    Toast.LENGTH_LONG
                ).show()
            }
            deletedImages = deletedImages.filterNot { it.key in keys }
            for (image in stillThere) {
                // r844（用户拍板 A）：还原 = 回到"还没整理过的状态" —— 连同「已看过」标记一起清掉。
                // 不清的话，还原回来的照片会被 r454 的"永久排除"挡住，用户在牌堆里**再也看不到它**，
                // 只会觉得"还原了但没回来"（r842 实测就撞到：图库 11 张齐全，待整理只有 2 张）。
                preferences.unmarkSeen(image.key)
                val back = image.copy(deletedAt = 0L)
                // 软删期间它一直留在 allImages 里（只是被过滤掉），所以这里只补缺、不重复加。
                if (allImages.none { it.key == back.key }) allImages = allImages + back
                // 恢复图片时也添加回待整理列表（如果不是 Tabula 图集内的照片）
                // 注意：这只是近似判断，更准确的需要查询 RELATIVE_PATH
                val isInTabulaAlbum = albums.any { album ->
                    album.systemAlbumPath?.trimEnd('/')?.substringAfterLast('/') == back.bucketDisplayName
                }
                if (!isInTabulaAlbum && imagesForSorting.none { it.key == back.key }) {
                    imagesForSorting = imagesForSorting + back
                }
            }
            recycleBinManager.removeAllFromRecycleBin(images)
        }
    }

    fun performDeleteBatch(
        images: List<ImageFile>,
        recordToRecycleBin: Boolean = true,
        onResult: (Boolean) -> Unit
    ) {
        if (images.isEmpty()) {
            onResult(true)
            return
        }
        
        scope.launch {
            val result = fileOperationManager.deleteImages(images.map { it.uri })
            when (result) {
                is FileOperationManager.DeleteResult.Success -> {
                    val success = result.deleted.size == images.size
                    Log.d("TabulaApp", "Deleted batch: ${result.deleted.size}/${images.size}")
                    recordCullIntent(images, result.deleted)
                    // 相册页批量删除的照片也要进 App 内回收站（修"回收站空白"bug）
                    val deletedSet = result.deleted
                    val deletedFiles = images.filter { deletedSet.contains(it.uri) }
                    if (recordToRecycleBin && deletedFiles.isNotEmpty()) {
                        deletedImages = deletedImages + deletedFiles.map { it.copy(deletedAt = System.currentTimeMillis()) }
                        scope.launch { recycleBinManager.addAllToRecycleBin(deletedFiles) }
                    }
                    onResult(success)
                }
                is FileOperationManager.DeleteResult.NeedsPermission -> {
                    onRequestDeletePermission(result.intentSender) { granted ->
                        if (granted) {
                            // 授权后验证实际删除结果
                            scope.launch {
                                val actuallyDeleted = fileOperationManager.verifyDeletion(result.pendingUris)
                                val success = actuallyDeleted.size == images.size
                                Log.d("TabulaApp", "Delete permission granted for batch: ${actuallyDeleted.size}/${images.size}")
                                recordCullIntent(images, actuallyDeleted)
                                val deletedSet = actuallyDeleted
                                val deletedFiles = images.filter { deletedSet.contains(it.uri) }
                                if (recordToRecycleBin && deletedFiles.isNotEmpty()) {
                                    deletedImages = deletedImages + deletedFiles.map { it.copy(deletedAt = System.currentTimeMillis()) }
                                    scope.launch { recycleBinManager.addAllToRecycleBin(deletedFiles) }
                                }
                                onResult(success)
                            }
                        } else {
                            Log.w("TabulaApp", "Delete permission denied for batch: ${images.size}")
                            onResult(false)
                        }
                    }
                }
                is FileOperationManager.DeleteResult.Error -> {
                    Log.e("TabulaApp", "Delete error: ${result.message}")
                    onResult(false)
                }
            }
        }
    }
    
    /**
     * 批量删除原图（清理功能）
     * 
     * @param uris 待删除的 URI 列表
     * @param onResult 回调，返回成功删除的 URI 列表
     */
    /**
     * 回收站的「彻底删除」：去向由**用户在回收站当场选**，不再只看设置里的开关。
     *
     * direct = 直接删（performDeleteBatch）；system = 移入系统「最近删除」（多一层保险，
     * 系统弹一次确认，30 天内还能从系统相册捞回）。成功后都从 App 内回收站移除。
     *
     * 设置页那个开关仍然生效，但降级为**弹窗里的默认高亮项**：它决定预选哪一个，
     * 不再替用户决定去向 —— 两处都能定去向会互相打架。
     */
    fun performTrashDelete(
        images: List<ImageFile>,
        via: TrashDestination = if (preferences.isRecycleDeleteViaSystem) TrashDestination.SYSTEM else TrashDestination.DIRECT,
        onResult: (Boolean) -> Unit = {}
    ) {
        if (images.isEmpty()) { onResult(true); return }
        if (via == TrashDestination.SYSTEM && com.liangqing.photos.recycle.SystemTrashStyle.deleteRequestLandsInGalleryTrash()) {
            // **小米/Redmi/POCO**：delete 请求才会被系统搬进 `/sdcard/DCIM/.globalTrash/`，
            // 那正是相册「最近删除」读的目录；用 createTrashRequest 只会在原目录改名 `.trashed-`，
            // 相册反而看不到（用户实测：两个按钮效果"相反"就是这个原因）。
            performDeleteBatch(images, recordToRecycleBin = false, onResult = onResult)
        } else if (via == TrashDestination.SYSTEM) {
            scope.launch {
                val result = fileOperationManager.moveImagesToTrash(images.map { it.uri })
                when (result) {
                    is FileOperationManager.DeleteResult.Success -> onResult(true)
                    is FileOperationManager.DeleteResult.NeedsPermission -> {
                        onRequestDeletePermission(result.intentSender) { granted ->
                            // createTrashRequest 授权后条目已进系统「最近删除」，
                            // verifyDeletion 对 trashed 文件不适用，直接视为成功。
                            onResult(granted)
                        }
                    }
                    else -> onResult(false)
                }
            }
        } else {
            // 从回收站里往外删：不要再把条目塞回回收站。
            performDeleteBatch(images, recordToRecycleBin = false, onResult = onResult)
        }
    }

    /**
     * 用户在弹窗里选定去向后的收尾：真删成功才把条目从回收站摘掉，
     * 失败要留在原地并说清楚 —— 静默消失是最糟的结果。
     */
    fun commitTrashDelete(targets: List<ImageFile>, via: TrashDestination) {
        scope.launch {
            // **先分清两类条目**：App 回收站里既有没有真删过的（文件还在，能交给系统回收站），
            // 也有老版本「先真删再记账」留下的遗留项（文件早没了）。后者再发 createTrashRequest
            // 只会把残留行抹掉 —— 用户看到的就是"清空后直接消失、系统最近删除里也没有"。
            val (alive, gone) = withContext(Dispatchers.IO) {
                com.liangqing.photos.recycle.RecycleVisibility.aliveSubset(context.contentResolver, targets)
            }
            if (gone.isNotEmpty()) {
                val goneKeys = gone.map { it.key }.toSet()
                deletedImages = deletedImages.filter { it.key !in goneKeys }
                allImages = allImages.filter { it.key !in goneKeys }
                imagesForSorting = imagesForSorting.filter { it.key !in goneKeys }
                recycleBinManager.removeAllFromRecycleBin(gone)
                Toast.makeText(
                    context,
                    // task: shell-i18n
                    context.getString(R.string.shell_legacy_gone_removed, gone.size),
                    Toast.LENGTH_LONG
                ).show()
            }
            if (alive.isEmpty()) return@launch

            // 只对"文件还在"的条目做系统回收站操作。
            val before = com.liangqing.photos.trash.SystemTrashCheck.count(context.contentResolver)
            performTrashDelete(alive, via) { success ->
                // 反馈契约见 TrashDeleteFeedback：成功静默（r175 删掉底部那条自检长条），
                // 失败必须说清楚，否则用户会以为删掉了、实际条目还在回收站。
                com.liangqing.photos.trash.TrashDeleteFeedback
                    .toastMessageOrNull(success = success, pendingCount = alive.size)
                    ?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                if (!success) return@performTrashDelete
                val keys = alive.map { it.key }.toSet()
                deletedImages = deletedImages.filter { it.key !in keys }
                allImages = allImages.filter { it.key !in keys }
                imagesForSorting = imagesForSorting.filter { it.key !in keys }
                scope.launch {
                    recycleBinManager.removeAllFromRecycleBin(alive)
                    // 直接删的那条路会真的动文件，图集计数需要重算
                    albumManager.refreshAlbumsFromSystem()
                    // 诊断数据仍然要记（CrashLog 的「诊断信息」导出读 lastAttempt），
                    // 但 r175 起不再把这份自检结论弹成屏幕下方的长条 Toast：用户反馈不实用。
                    // 系统回收站落库有一点延迟，稍等再数。
                    kotlinx.coroutines.delay(1200)
                    val after = com.liangqing.photos.trash.SystemTrashCheck.count(context.contentResolver)
                    com.liangqing.photos.trash.SystemTrashCheck.lastAttempt =
                        com.liangqing.photos.trash.SystemTrashCheck.TrashAttempt(
                            viaLabel = if (via == TrashDestination.SYSTEM) "移入系统最近删除" else "直接删除",
                            items = alive.size,
                            before = before,
                            after = after,
                            apiOk = true
                        )
                    // 成功静默：条目已从回收站移除，界面变化就是反馈。
                }
            }
        }
    }

    fun performDeleteUris(uris: List<android.net.Uri>, onResult: (Set<String>) -> Unit) {
        if (uris.isEmpty()) {
            onResult(emptySet())
            return
        }
        
        scope.launch {
            val result = fileOperationManager.deleteImages(uris)
            when (result) {
                is FileOperationManager.DeleteResult.Success -> {
                    val deletedUris = result.deleted.map { it.toString() }.toSet()
                    Log.d("TabulaApp", "Cleanup deleted: ${deletedUris.size}/${uris.size}")
                    recordCullIntentByUris(deletedUris)
                    onResult(deletedUris)
                }
                is FileOperationManager.DeleteResult.NeedsPermission -> {
                    onRequestDeletePermission(result.intentSender) { granted ->
                        if (granted) {
                            scope.launch {
                                val actuallyDeleted = fileOperationManager.verifyDeletion(result.pendingUris)
                                val deletedUris = actuallyDeleted.map { it.toString() }.toSet()
                                Log.d("TabulaApp", "Cleanup permission granted, deleted: ${deletedUris.size}/${uris.size}")
                                recordCullIntentByUris(deletedUris)
                                onResult(deletedUris)
                            }
                        } else {
                            Log.w("TabulaApp", "Cleanup permission denied for: ${uris.size} images")
                            onResult(emptySet())
                        }
                    }
                }
                is FileOperationManager.DeleteResult.Error -> {
                    Log.e("TabulaApp", "Cleanup error: ${result.message}")
                    onResult(emptySet())
                }
            }
        }
    }

    // ========== 屏幕内容定义 ==========
    LaunchedEffect(hapticEnabled, hapticStrength) {
        com.tabula.v3.ui.util.HapticFeedback.updateSettings(
            enabled = hapticEnabled,
            strength = hapticStrength
        )
    }

    val deckContent: @Composable () -> Unit = {
        DeckScreen(
            // 照片与视频合并在同一个整理池里（imagesForSorting：排除已归类到 Tabula 图集的照片 + 全部视频），
            // 具体整理哪一类由「整理范围 → 类型」决定，不再靠单独的「改整理视频」开关换池子。
            allImages = visibleForSorting,
            // r817：visibleImages 的 ImmutableList 版本早在 r797 就有了（mediaForAlbums），直接复用。
            allImagesForCleanup = mediaForAlbums,
            batchSize = currentBatchSize,
            pendingCleanupCount = pendingCleanupCount,
            isLoading = isLoading,
            videosLoading = videosLoading,
            topBarDisplayMode = currentTopBarMode,
            onKeep = { key ->
                preferences.totalReviewedCount++
                // r454：翻过去的照片永久排除，直到设置页「重置已看过的照片」。
                preferences.markSeen(key)
            },
            // r831（无障碍）：撤销上一张 —— 反向做一遍 onKeep，计数不跟着涨。
            onUndoKeep = { key ->
                preferences.unmarkSeen(key)
                if (preferences.totalReviewedCount > 0) preferences.totalReviewedCount--
            },
            onRemove = { image ->
                val newImages = allImages.toMutableList().apply { remove(image) }
                allImages = newImages
                // 同时从待整理列表中移除
                val newSortingImages = imagesForSorting.toMutableList().apply { remove(image) }
                imagesForSorting = newSortingImages
                deletedImages = deletedImages + image.copy(deletedAt = System.currentTimeMillis())
                
                preferences.totalReviewedCount++
                preferences.totalDeletedCount++
                
                // 清除相似组缓存（图片列表已变化）
                recommendationEngine.invalidateSimilarGroupCache()
                
                scope.launch {
                    recycleBinManager.addToRecycleBin(image)
                }
                Log.d("TabulaApp", "Moved to trash: ${image.displayName}")
            },
            onNavigateToTrash = {
                currentScreen = AppScreen.RECYCLE_BIN
            },
            onNavigateToSettings = {
                currentScreen = AppScreen.SETTINGS
            },
            onNavigateToAlbumDetail = { album ->
                selectedAlbumId = album.id
                currentScreen = AppScreen.ALBUM_VIEW
            },
            albumArgs = com.tabula.v3.ui.screens.DeckAlbumArgs(
            albums = shownAlbums,
            systemBuckets = shownBuckets,
            onAlbumSelect = { imageId, imageUri, albumId ->
                 scope.launch {
                     // 先提交之前的 pending action（如果有）
                     // 这样快速连续归档时，前一个会被自动提交
                     albumManager.getLastPendingArchive()?.let { 
                         albumManager.commitPendingArchive(it.id)
                     }
                     
                     // 加入新的 pending action（不立即复制）
                     val album = albums.find { it.id == albumId }
                     albumManager.queueImageToAlbum(imageId, imageUri, albumId, album?.name ?: albumId)
                 }
            },
            onCreateAlbum = { name, color, emoji ->
                scope.launch {
                    try {
                        albumManager.createAlbum(name, color, emoji)
                    } catch (e: Exception) {
                        Log.e("TabulaApp", "Failed to create album: $name", e)
                        withContext(Dispatchers.Main) {
                            // task: shell-i18n
                            Toast.makeText(
                                context,
                                context.getString(
                                    R.string.shell_create_album_failed,
                                    e.message ?: context.getString(R.string.shell_unknown_error)
                                ),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },
            onCreateAlbumAndClassify = { name, color, emoji, image ->
                scope.launch {
                    try {
                        // 先提交之前的 pending action（如果有）
                        albumManager.getLastPendingArchive()?.let { 
                            albumManager.commitPendingArchive(it.id)
                        }
                        
                        // 1. 创建图集
                        val newAlbum = albumManager.createAlbum(name, color, emoji)
                        // 2. 将图片加入待归档队列
                        albumManager.queueImageToAlbum(image.id, image.uri.toString(), newAlbum.id, newAlbum.name)
                    } catch (e: Exception) {
                        Log.e("TabulaApp", "Failed to create album and classify: $name", e)
                        withContext(Dispatchers.Main) {
                            // task: shell-i18n
                            Toast.makeText(
                                context,
                                context.getString(
                                    R.string.shell_create_album_failed,
                                    e.message ?: context.getString(R.string.shell_unknown_error)
                                ),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },
            onUndoAlbumAction = {
                scope.launch {
                    // 取消待执行的归档操作（图片还没被复制，所以无需删除）
                    albumManager.cancelLastPendingArchive()
                }
            },
            onCommitArchive = {
                scope.launch {
                    // Snackbar 消失时提交归档，执行真正的复制
                    albumManager.getLastPendingArchive()?.let { 
                        albumManager.commitPendingArchive(it.id)
                    }
                }
            },
            onReorderAlbums = { newOrder ->
                scope.launch {
                    albumManager.reorderAlbums(newOrder)
                }
            },
            // r302：系统相册段 r299 已整段不渲染，该页与路由已删；形参保留（与 r298 前 dormant 态一致），无跳转。
            onSystemBucketClick = { }
            ),
            // 推荐算法回调 - 使用 RecommendationEngine
            getRecommendedBatch = { images, size ->
                recommendationEngine.getRecommendedBatch(images, size)
            },
            // 推荐算法 / 深扫特征（打包成对象，理由见 DeckFeatureArgs）
            featureArgs = com.tabula.v3.ui.screens.DeckFeatureArgs(
                recommendModeRefreshKey = recommendModeRefreshKey,
                recommendMode = recommendMode,
                onRemoveFromCooldown = { imageKeys ->
                    recommendationEngine.removeFromCooldown(imageKeys)
                },
                onCleanupScopeChange = {
                    // 换整理范围 = 换池子，旧的扫库位置必须清零，否则新范围从中途开始
                    recommendationEngine.resetSweepCursor()
                },
                mediaFeatures = mediaFeatures.lookupInterface,
                featureScan = featureScan,
                featureVersion = featureVersion,
                onScanFeatures = { scanMediaFeatures() },
                videosBlockedByPermission = !canReadVideos,
                // r666：NAS 牌堆与手机牌堆共用「保留过的照片不再出现」名单（设置页可重置）。
                seenKeysProvider = { preferences.getSeenKeys() }
            ),
            // 刷新按钮回调（系统相册集成后，不需要同步，只需刷新）
                        // 卡片显示 / 手势 / 标签（打包成对象，理由见 DeckDisplayArgs）
            displayArgs = com.tabula.v3.ui.screens.DeckDisplayArgs(
                showHdrBadges = showHdrBadges,
                showMotionBadges = showMotionBadges,
                showCardMetadata = showCardMetadata,
                showCardLocation = showCardLocation,
                playMotionSound = playMotionSound,
                motionSoundVolume = motionSoundVolume,
                enableSwipeHaptics = swipeHapticsEnabled,
                isAdaptiveCardStyle = cardStyleMode == CardStyleMode.ADAPTIVE,
                swipeStyle = swipeStyle,
                tagSelectionMode = tagSelectionMode,
                tagsPerRow = tagsPerRow,
                tagSwitchSpeed = tagSwitchSpeed
            ),
            isAlbumMode = isAlbumMode,
            onModeChange = { isAlbumMode = it },
            // r883（真机 P0）：完成页的「回到图库」一直点了没反应 —— 这个回调从来没被 MainActivity 传过，
            // DeckScreen 侧默认空 lambda。语义与 NAS 同步页的 onOpenGallery 一致：切回 DECK 的图库 tab。
            onNavigateToAlbums = { isAlbumMode = true },
            scrollToNasSignal = scrollToNasSignal,
            // 图集操作回调
            albumOps = com.tabula.v3.ui.screens.DeckAlbumOpsArgs(
                onSyncClick = {
                    scope.launch {
                        Toast.makeText(context, context.getString(R.string.shell_refresh_loading), Toast.LENGTH_SHORT).show()
                        try {
                            // 刷新图集列表和图片列表
                            val repository = LocalImageRepository(context)
                            val refreshedData = withContext(Dispatchers.IO) {
                                val loadResult = repository.loadAllData()
                                albumManager.refreshAlbumsFromSystem(loadResult.systemBuckets)
                                val videos = if (canReadVideos) repository.loadVideos() else emptyList()
                                Pair(loadResult, videos)
                            }
                            systemBuckets = refreshedData.first.systemBuckets
                            allImages = refreshedData.first.allImages + refreshedData.second
                            imagesForSorting = refreshedData.first.imagesExcludingTabula + refreshedData.second
                            Toast.makeText(context, context.getString(R.string.shell_refresh_done), Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Log.e("TabulaApp", "Refresh failed", e)
                            Toast.makeText(context, context.getString(R.string.shell_refresh_failed, "${e.message}"), Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onHideAlbum = { album ->
                    scope.launch {
                        albumManager.hideAlbum(album.id)
                        Toast.makeText(context, context.getString(R.string.shell_album_hidden), Toast.LENGTH_SHORT).show()
                    }
                },
                onExcludeAlbum = { album, excluded ->
                    scope.launch {
                        albumManager.setAlbumExcludedFromRecommend(album.id, excluded)
                        // task: shell-i18n
                        val message = if (excluded) {
                            context.getString(R.string.shell_album_excluded)
                        } else {
                            context.getString(R.string.shell_album_unexcluded)
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                },
                isAlbumExcluded = { album ->
                    albumManager.isAlbumExcludedFromRecommend(album.id)
                }
            ),
            // 显示/隐藏 隐藏的图集
            showHiddenAlbums = showHiddenAlbums,
            onToggleShowHidden = { showHiddenAlbums = !showHiddenAlbums },
            onBatchRemainingChange = { remaining ->
                // 更新整理进度提醒的批次剩余数量
                (context as? MainActivity)?.updateBatchRemaining(remaining)
            },
            // 快捷操作按钮
            quickActionArgs = com.tabula.v3.ui.screens.DeckQuickActionArgs(
                quickActionEnabled = quickActionEnabled,
                leftHandButtonX = quickActionButtonX,
                leftHandButtonY = quickActionButtonY,
                onQuickActionPositionChanged = { _, x, y ->
                    quickActionButtonX = x
                    quickActionButtonY = y
                    preferences.quickActionButtonX = x
                    preferences.quickActionButtonY = y
                }
            ),
            // 图集清理模式
            albumCleanupEngine = albumCleanupEngine,
            // r817：这一处传给 DeckScreen（吃 ImmutableList）；图集级几十条，直接转。
            albumCleanupInfos = albumCleanupInfos.toImmutableList(),
            onRefreshAlbumCleanupInfos = { refreshAlbumCleanupInfos() },
            // 与"重启 App"等价的重载：loadAllData 由 resumeReloadTick 触发。
            // r167 改成挂起版，图库主页的刷新圈就等它：**先抢在 tick 之前置位**
            // （LaunchedEffect 下一帧才跑，不置位等待方会读到上一轮留下的 false，等于没等），
            // 再等收尾标志位翻回来。15 秒是保险丝 —— MediaStore 卡住时圈不能无限转，
            // 到点收圈、重读继续在后台跑（结果落地时列表自己更新）。
            onReloadAlbums = {
                albumReloadInFlight = true
                resumeReloadTick++
                withTimeoutOrNull(15_000) {
                    snapshotFlow { albumReloadInFlight }.first { !it }
                }
            },
            pinnedRefreshKey = pinnedRefreshKey,
            // 图集清理模式状态（提升到 TabulaApp 级别）
            isAlbumCleanupMode = isAlbumCleanupMode,
            onAlbumCleanupModeChange = { isAlbumCleanupMode = it },
            selectedCleanupAlbum = selectedCleanupAlbum,
            onSelectedCleanupAlbumChange = { selectedCleanupAlbum = it },
            navArgs = com.tabula.v3.ui.screens.DeckGalleryNavArgs(
                onNavigateToOtherAlbums = { otherAlbumsList ->
                    otherAlbumsForNavigation = otherAlbumsList
                    currentScreen = AppScreen.OTHER_ALBUMS
                },
                // r555：图库顶栏放大镜 → 全库照片搜索。
                onNavigateToSearch = { currentScreen = AppScreen.SEARCH },
            // r577：收藏瓦片（手机图集最后面）——虚拟相册 + 最新收藏做封面
            favoritesAlbum = com.tabula.v3.data.model.Album(
                id = com.tabula.v3.ui.screens.FAVORITES_ALBUM_ID,
                // task: shell-i18n
                name = stringResource(R.string.shell_favorites_album_name),
                emoji = "❤️",
                imageCount = preferences.favoriteImageIds.size
            ),
            favoritesCover = mediaForAlbums
                .filter { it.id.toString() in preferences.favoriteImageIds }
                .maxByOrNull { it.dateModified },
            onFavoritesClick = {
                selectedAlbumId = com.tabula.v3.ui.screens.FAVORITES_ALBUM_ID
                currentScreen = AppScreen.ALBUM_VIEW
            },
            // r578：往年今天条数（进牌堆重组时现算，纯内存过滤）
            memoriesCount = com.tabula.v3.ui.screens.memoriesOf(
                mediaForAlbums, System.currentTimeMillis()
            ).size,
            onMemoriesClick = {
                selectedAlbumId = com.tabula.v3.ui.screens.MEMORIES_ALBUM_ID
                currentScreen = AppScreen.ALBUM_VIEW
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
                            Toast.makeText(context, context.getString(R.string.shell_no_source_images), Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                albumCleanupInfos = albumCleanupInfos
            ),
            // 「图库 → NAS 清单」四行：四份清单与隔离区都在图库这一侧，
            // 点进去是与其它文件夹同一套浏览页。关掉 NAS 总开关时整段不出现。
            onNasGalleryRowClick = { kind ->
                currentScreen = when (kind) {
                    com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> AppScreen.NAS_ONLY
                    com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> AppScreen.PHONE_ONLY
                    com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> AppScreen.SIZE_MISMATCH
                    com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE -> AppScreen.NAS_DUPLICATE
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> AppScreen.QUARANTINE
                }
            },
            // NAS 整理页右上角的「隔离区」：上滑就是把 NAS 那份搬进去，用户常问"刚搬走的那几张在哪"。
            onNavigateToQuarantine = { currentScreen = AppScreen.QUARANTINE },
            // r233：顶栏「重复照片清理」入口（专项清理）。
            onNavigateToDuplicateList = { currentScreen = AppScreen.DUPLICATE_LIST }
        )
    }

    val albumViewContent: @Composable () -> Unit = {
        // 下拉刷新 = 真的重读 MediaStore（与"重启 App"同一条路径），不是把旧列表再画一遍。
        val albumRefresh = com.tabula.v3.ui.components.rememberRefreshAction {
            // 先抢在 tick 之前置位：LaunchedEffect 是下一帧才跑的，
            // 不置位的话等待方会读到上一轮留下的 false，等于没等。
            isLoading = true
            resumeReloadTick++
            snapshotFlow { isLoading }.first { !it }
        }
        AlbumViewScreen(
            // r811：图集列表几十条 ⇒ 直接转；allImages 用的 mediaForAlbums 早已是 ImmutableList（r797）。
            albums = remember(shownAlbums) { shownAlbums.toImmutableList() },
            // 图集内容按 URI 命中这个池子，所以视频也要在里面；封面项仍按照片 id 取。
            allImages = mediaForAlbums,
            // r311：相册页重建 albumImages 的两条路（DB 映射 + queryImageFromUri 直查）
            // 都会「看见」软删文件，必须带全量回收站 key 重过滤。
            recycledKeys = recycledKeys,
            getImagesForAlbum = { albumId -> albumManager.getImageIdsForAlbum(albumId) },
            getImageMappingsForAlbum = { albumId -> albumManager.getImageMappingsForAlbum(albumId) },
            featureLookup = mediaFeatures.lookupInterface,
            onRefresh = albumRefresh.second,
            refreshing = albumRefresh.first,
            contentRefreshKey = albumContentRefreshKey,
            onCreateAlbum = { name, color, emoji ->
                scope.launch {
                    try {
                        albumManager.createAlbum(name, color, emoji)
                    } catch (e: Exception) {
                        Log.e("TabulaApp", "Failed to create album in AlbumView: $name", e)
                        withContext(Dispatchers.Main) {
                            // task: shell-i18n
                            Toast.makeText(
                                context,
                                context.getString(
                                    R.string.shell_create_album_failed,
                                    e.message ?: context.getString(R.string.shell_unknown_error)
                                ),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },
            onUpdateAlbum = { album ->
                scope.launch { albumManager.updateAlbum(album) }
            },
            onDeleteAlbum = { albumId ->
                scope.launch { albumManager.deleteAlbum(albumId) }
            },
            onHideAlbum = { albumId ->
                scope.launch { 
                    albumManager.hideAlbum(albumId)
                    Toast.makeText(context, context.getString(R.string.shell_album_hidden), Toast.LENGTH_SHORT).show()
                }
            },
            onUnhideAlbum = { albumId ->
                scope.launch {
                    albumManager.unhideAlbum(albumId)
                    Toast.makeText(context, context.getString(R.string.shell_album_unhidden), Toast.LENGTH_SHORT).show()
                }
            },
            onExcludeFromRecommend = { albumId, excluded ->
                scope.launch {
                    albumManager.setAlbumExcludedFromRecommend(albumId, excluded)
                    // task: shell-i18n
                    val message = if (excluded) {
                        context.getString(R.string.shell_album_excluded)
                    } else {
                        context.getString(R.string.shell_album_unexcluded)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            isAlbumExcludedFromRecommend = { albumId ->
                albumManager.isAlbumExcludedFromRecommend(albumId)
            },
            onNavigateBack = { currentScreen = AppScreen.DECK },
            initialAlbumId = selectedAlbumId,
            showHdrBadges = showHdrBadges,
            showMotionBadges = showMotionBadges,
            playMotionSound = playMotionSound,
            motionSoundVolume = motionSoundVolume,
            onMoveToAlbum = { imageKeys, targetAlbumId ->
                scope.launch {
                    val uris = albumManager.urisForKeys(imageKeys)
                    if (uris.isEmpty()) {
                        Toast.makeText(context, context.getString(R.string.shell_move_photos_not_found), Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    // Android 11+ 改「不是本 App 创建」的系统照片需要写授权；先整批申请，
                    // 授权后才真的执行移动。复用删除链路的 StartIntentSenderForResult launcher，
                    // 不新造第二个授权入口。以前这里直接 update(RELATIVE_PATH)，
                    // 抛 RecoverableSecurityException 后被静默吞掉 —— 表现为「点了没反应」。
                    val sender = android.provider.MediaStore
                        .createWriteRequest(context.contentResolver, uris).intentSender
                    onRequestDeletePermission(sender) { granted ->
                        if (granted) {
                            scope.launch {
                                val result = albumManager.moveImagesToAlbum(
                                    imageKeys, selectedAlbumId.orEmpty(), targetAlbumId
                                )
                                Toast.makeText(context, result.message(context, false, targetAlbumId), Toast.LENGTH_SHORT).show()
                                if (result.succeeded > 0) albumContentRefreshKey++
                            }
                        } else {
                            Toast.makeText(context, context.getString(R.string.shell_move_cancelled), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onCopyToAlbum = { imageKeys, targetAlbumId ->
                scope.launch {
                    val result = albumManager.copyImagesToAlbum(imageKeys, targetAlbumId)
                    Toast.makeText(context, result.message(context, true, targetAlbumId), Toast.LENGTH_SHORT).show()
                    if (result.succeeded > 0) albumContentRefreshKey++
                }
            },
            onDeleteImages = { imageKeys ->
                // 找到对应的 ImageFile；软删语义见 softDeleteToRecycleBin 的注释。
                val imagesToDelete = allImages.filter { it.key in imageKeys }
                softDeleteToRecycleBin(imagesToDelete)
            }
        )
    }

    val otherAlbumsContent: @Composable () -> Unit = {
        OtherAlbumsScreen(
            albums = otherAlbumsForNavigation.toImmutableList(),
            allImages = mediaForAlbums,
            onAlbumClick = { album ->
                selectedAlbumId = album.id
                currentScreen = AppScreen.ALBUM_VIEW
            },
            onPinAlbum = { albumName ->
                // 「取出」= 把这个图集从「其他图集」里钉到主列表。
                // 偏好层早就有 pinAlbum/unpinAlbum（OtherAlbumsScreen 的「取出」一直在用），
                // 这里以前只弹一句 Toast，等于按钮是假的。
                com.tabula.v3.data.preferences.AppPreferences(context).pinAlbum(albumName)
                pinnedRefreshKey++
                Toast.makeText(context, context.getString(R.string.shell_album_pinned, albumName), Toast.LENGTH_SHORT).show()
                currentScreen = AppScreen.DECK
            },
            onNavigateBack = { currentScreen = AppScreen.DECK }
        )
    }

    // ========== 引导流程处理（全屏，独立于主导航） ==========
    if (currentScreen == AppScreen.ONBOARDING) {
        OnboardingScreen(
            onSkipToMain = {
                preferences.hasCompletedOnboarding = true
                showOnboarding = false
                // 跳过个性化，直接进入须知页
                currentScreen = AppScreen.DISCLAIMER
            },
            onPersonalize = {
                currentScreen = AppScreen.PERSONALIZATION
            }
        )
        return
    }
    
    if (currentScreen == AppScreen.PERSONALIZATION) {
        PersonalizationScreen(
            preferences = preferences,
            onComplete = {
                preferences.hasCompletedOnboarding = true
                showOnboarding = false
                // 从 preferences 刷新所有个性化设置到 UI 状态
                currentTopBarMode = preferences.topBarDisplayMode
                cardStyleMode = preferences.cardStyleMode
                swipeStyle = preferences.swipeStyle
                showHdrBadges = preferences.showHdrBadges
                showMotionBadges = preferences.showMotionBadges
                quickActionEnabled = preferences.quickActionButtonEnabled
                // 刷新推荐模式
                recommendModeRefreshKey++
                // 个性化完成后进入须知页
                currentScreen = AppScreen.DISCLAIMER
            },
            onSkip = {
                preferences.hasCompletedOnboarding = true
                showOnboarding = false
                // 从 preferences 刷新所有个性化设置到 UI 状态
                currentTopBarMode = preferences.topBarDisplayMode
                cardStyleMode = preferences.cardStyleMode
                swipeStyle = preferences.swipeStyle
                showHdrBadges = preferences.showHdrBadges
                showMotionBadges = preferences.showMotionBadges
                quickActionEnabled = preferences.quickActionButtonEnabled
                // 刷新推荐模式
                recommendModeRefreshKey++
                // 跳过个性化也进入须知页
                currentScreen = AppScreen.DISCLAIMER
            }
        )
        return
    }

    // ========== 使用前须知处理（全屏，个性化设置之后、进入主界面之前） ==========
    if (currentScreen == AppScreen.DISCLAIMER) {
        DisclaimerScreen(
            onAcknowledged = {
                preferences.hasAcknowledgedDisclaimer = true
                showDisclaimer = false
                currentScreen = AppScreen.DECK
            }
        )
        return
    }

    val nasSyncContent: @Composable () -> Unit = {
        com.liangqing.photos.ui.NasSyncScreen(
            onBack = { currentScreen = AppScreen.SETTINGS },
            // 清单与隔离区都在图库里：直接切到图库，不在同步设置里再放一份图片浏览。
            onOpenGallery = {
                currentScreen = AppScreen.DECK
                isAlbumMode = true
                scrollToNasSignal++
            },
            // 执行完若还有"待系统确认"的回收站项，必须在同步页就能一键发起，
            // 不能只报个数就没了下文。授权必须由 Activity 级 launcher 发起才收得到回调。
            onRequestTrashConsent = onRequestDeletePermission,
            onOpenHistory = { currentScreen = AppScreen.NAS_HISTORY }
        )
    }

    val nasHistoryContent: @Composable () -> Unit = {
        com.liangqing.photos.ui.NasHistoryScreen(onBack = { currentScreen = AppScreen.NAS_SYNC })
    }

    val nasOnlyContent: @Composable () -> Unit = {
        com.liangqing.photos.ui.NasOnlyCollectionScreen(
            onBack = { currentScreen = AppScreen.DECK },
            // r542：NAS 四清单的类型标注也要认「显示 Live 照片」开关
            showMotionBadges = showMotionBadges
        )
    }

    // r642：NAS 上的冗余副本——与四份清单同一套浏览器，只是数据源是上次扫描快照里的重复分组。
    val nasDuplicateContent: @Composable () -> Unit = {
        // r644：这一页按组对照（缩略图 / 全路径 / 大小 / 分辨率 / 保留选择），
        // 不再走四清单那套宫格浏览器，因此不需要类型标注开关。
        com.liangqing.photos.ui.NasDuplicateCollectionScreen(
            onBack = { currentScreen = AppScreen.DECK }
        )
    }

    val phoneOnlyContent: @Composable () -> Unit = {
        com.liangqing.photos.ui.PhoneOnlyCollectionScreen(
            onBack = { currentScreen = AppScreen.DECK },
            featureLookup = mediaFeatures.lookupInterface,
            // 复用「彻底删除」那条 Activity 级 launcher —— 只有它收得到确认回调。
            // 之前手机独有页自己 startIntentSenderForResult(REQUEST_TRASH_CONSENT)，
            // 全 App 没人接收那个请求码，所以"点了删除不起作用"。
            onRequestTrashConsent = onRequestDeletePermission,
            // 与相册页同一条软删链路：写 App 回收站 + createDeleteRequest。
            // 之前这页走 createTrashRequest 且不写回收站 —— 小米上文件只改名 .trashed-，
            // 相册「最近删除」看不到（spec 121），用户要求与相册保持一致。
            onDeleteBatch = { items ->
                // 构造规则抽成了纯函数（PhoneOnlyItem.toRecycleImageFile，有单测钉住
                // 相册名取段与坏 URI 跳过两个易错点）。
                val images = items.mapNotNull { it.toRecycleImageFile() }
                // 与相册页删除完全同一条软删路径：文件不动、只记账，不弹系统框。
                softDeleteToRecycleBin(images)
            },
            // 软删的文件还在 MediaStore，列表要按回收站过滤（与相册页同一规矩）。
            recycledKeys = recycledKeys,
            // r191：查看器下滑归类——复制进目标图集（与相册页「复制到图集」同一条链路）。
            onClassifyToAlbum = { imageKeys, targetAlbumId ->
                scope.launch {
                    val result = albumManager.copyImagesToAlbum(imageKeys, targetAlbumId)
                    Toast.makeText(context, result.message(context, true, targetAlbumId), Toast.LENGTH_SHORT).show()
                }
            },
            albums = shownAlbums,
            // r743（用户报障）：归类弹窗的封面与手机图集同源 —— 否则每行只有 emoji 没有缩略图。
            albumCoverPool = mediaForAlbums,
            showMotionBadges = showMotionBadges,
            // r744：大图 HDR 标注与手机图集同一个开关
            showHdrBadges = showHdrBadges
        )
    }

    val sizeMismatchContent: @Composable () -> Unit = {
        com.liangqing.photos.ui.SizeMismatchCollectionScreen(
            onBack = { currentScreen = AppScreen.DECK },
            featureLookup = mediaFeatures.lookupInterface,
            showMotionBadges = showMotionBadges
        )
    }

    val quarantineContent: @Composable () -> Unit = {
        com.liangqing.photos.ui.QuarantineScreen(
            onBack = { currentScreen = AppScreen.DECK },
            showMotionBadges = showMotionBadges
        )
    }

    // r233：重复/相似清单。删除只走 softDeleteToRecycleBin 那一条（可撤销、可还原），
    // 同时把牌堆那份相似组缓存作废 —— 否则牌堆还会把刚删掉的组再端出来一遍。
    // r247 修「整理过的组再次出现」：此前传的是未过滤的 allImages —— 软删进回收站的
    // 照片仍在查重池里，重进页面重新分组时刚删的组原样回来（r114「所有列表必须过
    // RecycleVisibility」在本页的漏网）。改传 visibleImages（已减回收站）。
    // r249：回收站实时快照（张数+字节）传给空态做「待释放」战果统计。
    val recycleSnapshot = remember(deletedImages) {
        deletedImages.size to deletedImages.sumOf { it.size }
    }
    val recycleBinContent: @Composable () -> Unit = {
        val recyclePrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
        RecycleBinScreen(
            // r807：页面入口吃 ImmutableList，这里转换（deletedImages 变化不频繁，成本可忽略）。
            deletedImages = deletedImages.toImmutableList(),
            autoExpireEnabled = recyclePrefs.recycleAutoExpireEnabled,
            onAutoExpireChange = { recyclePrefs.recycleAutoExpireEnabled = it },
            // r250：自动过期走既有「彻底删除」链路，去向跟随用户既定 recycleDeleteMode；
            // 自动清理必须可见，先 Toast 再提交（成功本身静默，回收站列表变化即反馈）。
            onAutoExpire = { expired ->
                Toast.makeText(
                    context,
                    // task: shell-i18n
                    context.getString(R.string.shell_auto_expire_done, expired.size),
                    Toast.LENGTH_LONG
                ).show()
                commitTrashDelete(
                    expired,
                    if (recyclePrefs.recycleDeleteMode == "system") TrashDestination.SYSTEM
                    else TrashDestination.DIRECT
                )
            },
            onRestore = { image ->
                // r232：与删除后的「撤销」同一条链路（原先这里自己写了一份回滚逻辑）。
                restoreSoftDeleted(listOf(image))
            },
            // r301：去向固定的场景（移入系统最近删除）原本还要在全局层再确认一次，与页面层
            // 重复；现改为三个入口各自在页面确认后直接进系统框（系统框是 Android 强制的）。
            onPermanentDelete = { image ->
                commitTrashDelete(listOf(image), TrashDestination.SYSTEM)
            },
            onPermanentDeleteBatch = { images ->
                commitTrashDelete(images, TrashDestination.SYSTEM)
            },
            onClearAll = {
                commitTrashDelete(deletedImages, TrashDestination.SYSTEM)
            },
            onNavigateBack = {
                currentScreen = AppScreen.DECK
            },
            showHdrBadges = showHdrBadges,
            showMotionBadges = showMotionBadges,
            playMotionSound = playMotionSound,
            motionSoundVolume = motionSoundVolume
        )
    }

    val settingsContent: @Composable () -> Unit = {
        SettingsScreen(
            preferences = preferences,
            display = SettingsDisplayState(
            // r454：设置页显示「已看过 N 张」并可重置（重置后重新抽一批）。
            seenPhotosCount = preferences.seenCount,
            imageCount = allImages.size,
            trashCount = deletedImages.size,
            showHdrBadges = showHdrBadges,
            showMotionBadges = showMotionBadges,
            playMotionSound = playMotionSound,
            motionSoundVolume = motionSoundVolume,
            hapticEnabled = hapticEnabled,
            hapticStrength = hapticStrength,
            swipeHapticsEnabled = swipeHapticsEnabled,
            fluidCloudEnabled = fluidCloudEnabled,
            // r595：实验室解散 —— 液态玻璃/标签收纳/进度提醒/小组件各自归位。
            liquidGlassLabEnabled = liquidGlassLabEnabled,
            tagSelectionMode = tagSelectionMode,
            quickActionEnabled = quickActionEnabled,
            excludedAlbumCount = excludedAlbumCount,
            hiddenAlbumCount = hiddenAlbumCount,
            ),
            index = SettingsIndexState(
            ocrIndexedCount = ocrIndexedCount,
            ocrIndexableCount = ocrIndexableCount,
            visionIndexedCount = visionIndexedCount,
            visionIndexableCount = visionIndexableCount,
            ),
            actions = SettingsActions(
            onResetSeenPhotos = {
                preferences.clearSeenKeys()
                recommendModeRefreshKey++
                Toast.makeText(context, context.getString(R.string.shell_seen_reset_done), Toast.LENGTH_SHORT).show()
            },
            onThemeChange = onThemeChange,
            // r705（用户报障「设置改 30 张一组，重启后组数又回到 15」）：同族排查发现
            // 本路由三个回调都只改内存不落盘（对照邻居 showHdrBadges 等均持久化）——
            // 重启后设置丢失。补齐：batchSize（用户报障）/ topBarMode / theme。
            onBatchSizeChange = { size ->
                currentBatchSize = size
                preferences.batchSize = size
            },
            onTopBarModeChange = { mode ->
                currentTopBarMode = mode
                preferences.topBarDisplayMode = mode
            },
            onShowHdrBadgesChange = { enabled ->
                showHdrBadges = enabled
                preferences.showHdrBadges = enabled
            },
            onShowMotionBadgesChange = { enabled ->
                showMotionBadges = enabled
                preferences.showMotionBadges = enabled
            },
            onPlayMotionSoundChange = { enabled ->
                playMotionSound = enabled
                preferences.playMotionSound = enabled
            },
            onMotionSoundVolumeChange = { volume ->
                motionSoundVolume = volume
                preferences.motionSoundVolume = volume
            },
            onHapticEnabledChange = { enabled ->
                hapticEnabled = enabled
                preferences.hapticEnabled = enabled
            },
            onHapticStrengthChange = { strength ->
                hapticStrength = strength
                preferences.hapticStrength = strength
            },
            onSwipeHapticsEnabledChange = { enabled ->
                swipeHapticsEnabled = enabled
                preferences.swipeHapticsEnabled = enabled
            },
            onNavigateToAbout = { currentScreen = AppScreen.ABOUT },
            onNavigateBack = { currentScreen = AppScreen.DECK },
            onNavigateToStatistics = { currentScreen = AppScreen.STATISTICS },
            // r661（用户要求）：设置 →「照片库」/「回收站」两行点了要能进对应页面。
            // 图库不是独立的 AppScreen —— 它是牌堆页的相册模式，与「NAS 同步」里的图库入口同一走法。
            onNavigateToGallery = {
                currentScreen = AppScreen.DECK
                isAlbumMode = true
            },
            onNavigateToRecycleBin = { currentScreen = AppScreen.RECYCLE_BIN },
            onRecommendModeChange = {
                // 切换推荐模式后，增加刷新触发器以刷新批次
                recommendMode = preferences.recommendMode
                recommendModeRefreshKey++
            },
            onFluidCloudEnabledChange = { enabled ->
                fluidCloudEnabled = enabled
                preferences.fluidCloudEnabled = enabled
            },
            onNavigateToVibrationSound = { currentScreen = AppScreen.VIBRATION_SOUND },
            onNavigateToDisplaySettings = { currentScreen = AppScreen.DISPLAY_SETTINGS },
            onNavigateToOcrIndex = { currentScreen = AppScreen.OCR_INDEX },
            onLiquidGlassLabEnabledChange = onLiquidGlassLabEnabledChange,
            onNavigateToTagOrganize = { currentScreen = AppScreen.TAG_ORGANIZE },
            onQuickActionEnabledChange = { enabled ->
                quickActionEnabled = enabled
                preferences.quickActionButtonEnabled = enabled
            },
            onResetButtonPosition = {
                preferences.resetQuickActionButtonPosition()
                quickActionButtonX = preferences.quickActionButtonX
                quickActionButtonY = preferences.quickActionButtonY
            },
            onNavigateToSupport = { currentScreen = AppScreen.SUPPORT },
            onNavigateToReminderSettings = { currentScreen = AppScreen.REMINDER_SETTINGS },
            onNavigateToHiddenAlbums = { currentScreen = AppScreen.HIDDEN_ALBUMS },
            onNavigateToNasSync = { currentScreen = AppScreen.NAS_SYNC },
            onNavigateToPrivacyPolicy = { currentScreen = AppScreen.PRIVACY_POLICY },
            onNavigateToTutorial = { currentScreen = AppScreen.TUTORIAL },
            onNavigateToOnboarding = { currentScreen = AppScreen.ONBOARDING },
            ),
            scrollState = settingsScrollState,
        )
    }
    
    // 使用教程页面
    val tutorialContent: @Composable () -> Unit = {
        TutorialScreen(
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    val vibrationSoundContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        VibrationSoundScreen(
            backgroundColor = LqColor.background(isDark),
            cardColor = com.tabula.v3.ui.components.lqCardColor(isDark),
            textColor = LqColor.primaryText(isDark),
            secondaryTextColor = LqColor.secondaryText(),
            accentColor = TabulaColors.EyeGold,
            showMotionBadges = showMotionBadges,
            playMotionSound = playMotionSound,
            motionSoundVolume = motionSoundVolume,
            hapticEnabled = hapticEnabled,
            hapticStrength = hapticStrength,
            swipeHapticsEnabled = swipeHapticsEnabled,
            onPlayMotionSoundChange = { enabled ->
                playMotionSound = enabled
                preferences.playMotionSound = enabled
            },
            onMotionSoundVolumeChange = { volume ->
                motionSoundVolume = volume
                preferences.motionSoundVolume = volume
            },
            onHapticEnabledChange = { enabled ->
                hapticEnabled = enabled
                preferences.hapticEnabled = enabled
                HapticFeedback.updateSettings(enabled, hapticStrength)
            },
            onHapticStrengthChange = { strength ->
                hapticStrength = strength
                preferences.hapticStrength = strength
                HapticFeedback.updateSettings(hapticEnabled, strength)
            },
            onSwipeHapticsEnabledChange = { enabled ->
                swipeHapticsEnabled = enabled
                preferences.swipeHapticsEnabled = enabled
            },
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    // r595：标签收纳独立成页（原实验室页里的 3 种收纳方式 + 2 个滑块）。
    val tagOrganizeContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        TagOrganizeScreen(
            backgroundColor = LqColor.background(isDark),
            cardColor = com.tabula.v3.ui.components.lqCardColor(isDark),
            textColor = LqColor.primaryText(isDark),
            secondaryTextColor = LqColor.secondaryText(),
            tagSelectionMode = tagSelectionMode,
            tagSwitchSpeed = tagSwitchSpeed,
            tagsPerRow = tagsPerRow,
            onTagSelectionModeChange = { mode ->
                tagSelectionMode = mode
                preferences.tagSelectionMode = mode
            },
            onTagSwitchSpeedChange = { speed ->
                tagSwitchSpeed = speed
                preferences.tagSwitchSpeed = speed
            },
            onTagsPerRowChange = { count ->
                tagsPerRow = count
                preferences.tagsPerRow = count
            },
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }
    
    // 提醒设置页面
    val reminderSettingsContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        val context = LocalContext.current
        ReminderSettingsScreen(
            colors = settingsColors(isDark),
            state = ReminderSettingsState(
                showDeleteConfirm = showDeleteConfirm,
                sourceImageDeletionStrategy = sourceImageDeletionStrategy,
                // r362：§0.4 #10 克制版周提醒（默认关）
                weeklyReminderEnabled = weeklyReminderEnabled
            ),
            actions = ReminderSettingsActions(
                onShowDeleteConfirmChange = { enabled ->
                    showDeleteConfirm = enabled
                    preferences.showDeleteConfirm = enabled
                },
                onSourceImageDeletionStrategyChange = { strategy ->
                    sourceImageDeletionStrategy = strategy
                    preferences.sourceImageDeletionStrategy = strategy
                    // task: shell-i18n
                    val message = if (strategy == SourceImageDeletionStrategy.ASK_EVERY_TIME) {
                        context.getString(R.string.shell_archive_reminder_on)
                    } else {
                        context.getString(R.string.shell_archive_reminder_off)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                // 开关一变即重排/取消唯一任务（默认关）。
                onWeeklyReminderEnabledChange = { enabled ->
                    weeklyReminderEnabled = enabled
                    preferences.weeklyReminderEnabled = enabled
                    com.tabula.v3.notify.WeeklyReminderScheduler.apply(context, enabled)
                    // task: shell-i18n
                    val message = if (enabled) {
                        context.getString(R.string.shell_weekly_reminder_on)
                    } else {
                        context.getString(R.string.shell_weekly_reminder_off)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                onNavigateBack = { currentScreen = AppScreen.SETTINGS }
            )
        )
    }
    
    // 隐藏与屏蔽图集管理页面
    // 隐藏与屏蔽图集管理页面 (实际上是图集标签管理)
    val hiddenAlbumsContent: @Composable () -> Unit = {
        // 使用 count 作为 key 触发列表刷新，实现响应式更新
        // 获取排除的相册 ID 集合
        val excludedIds = remember(excludedAlbumCount) {
             albumManager.getExcludedAlbumIds()
        }
        
        AlbumTagManagementScreen(
            // r814：图集级列表 remember 转；排除集合量小，直接转。
            albums = remember(shownAlbums) { shownAlbums.toImmutableList() },
            excludedAlbumIds = excludedIds.toImmutableSet(),
            preferences = preferences,
            onReorderAlbums = { newOrder ->
                scope.launch { albumManager.reorderAlbums(newOrder) }
            },
            onToggleAlbumHidden = { albumId, isHidden ->
                scope.launch {
                     if (isHidden) albumManager.hideAlbum(albumId) else albumManager.unhideAlbum(albumId)
                }
            },
            onToggleAlbumExcluded = { albumId, isExcluded ->
                scope.launch {
                    albumManager.setAlbumExcludedFromRecommend(albumId, isExcluded)
                }
            },
            onResetTagSorting = {
                // 以前这里只弹「排序已重置」，什么都没做（resetAlbumOrder 方法不存在）。
                scope.launch {
                    albumManager.resetAlbumOrder()
                    pinnedRefreshKey++
                    Toast.makeText(context, context.getString(R.string.shell_album_sort_restored), Toast.LENGTH_SHORT).show()
                }
            },
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }
    
    // 隐私政策页面
    val privacyPolicyContent: @Composable () -> Unit = {
        PrivacyPolicyScreen(
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    // 显示设置页面
    val displaySettingsContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        DisplaySettingsScreen(
            backgroundColor = LqColor.background(isDark),
            cardColor = com.tabula.v3.ui.components.lqCardColor(isDark),
            textColor = LqColor.primaryText(isDark),
            secondaryTextColor = LqColor.secondaryText(),
            accentColor = TabulaColors.EyeGold,
            batchSize = currentBatchSize,
            onBatchSizeChange = { size ->
                currentBatchSize = size
                preferences.batchSize = size
            },
            showHdrBadges = showHdrBadges,
            showMotionBadges = showMotionBadges,
            showCardMetadata = showCardMetadata,
            showCardLocation = showCardLocation,
            cardStyleMode = cardStyleMode,
            swipeStyle = swipeStyle,
            onShowHdrBadgesChange = { enabled ->
                showHdrBadges = enabled
                preferences.showHdrBadges = enabled
            },
            onShowMotionBadgesChange = { enabled ->
                showMotionBadges = enabled
                preferences.showMotionBadges = enabled
            },
            onShowCardMetadataChange = { enabled ->
                showCardMetadata = enabled
                preferences.showCardMetadata = enabled
            },
            onShowCardLocationChange = { enabled ->
                showCardLocation = enabled
                preferences.showCardLocation = enabled
                // 关掉地点时清掉已缓存的地名，避免旧结果继续显示在卡片上。
                // r590：地点分组的桶缓存同一语义，一起清。
                if (!enabled) {
                    clearCardPlaceCache()
                    com.tabula.v3.ui.screens.PlaceIndexBuilder.clearCache(context.applicationContext)
                }
            },
            onCardStyleModeChange = { mode ->
                cardStyleMode = mode
                preferences.cardStyleMode = mode
            },
            onSwipeStyleChange = { style ->
                swipeStyle = style
                preferences.swipeStyle = style
            },
            onRequestLocationPermission = {
                (context as? MainActivity)?.requestMediaLocationPermission()
            },
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    // r551：文字索引页（截图 OCR 的进度 / 全量建立 / 清空重建）。
    // images 直接传 allImages：页面只读它算总数、以及在 indexAll 里筛候选，不复制列表。
    // r555：全库照片搜索（图库顶栏放大镜进入）。搜索池用 visibleImages：回收站里的
    // 照片文件还在 MediaStore 里，进结果页等于让「已删」的东西又能被搜出来。
    val searchContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        PhotoSearchScreen(
            backgroundColor = LqColor.background(isDark),
            cardColor = com.tabula.v3.ui.components.lqCardColor(isDark),
            textColor = LqColor.primaryText(isDark),
            secondaryTextColor = LqColor.secondaryText(),
            accentColor = LqColor.AccentBlue,
            // r819：复用 mediaForAlbums（visibleImages 的不可变版本，r797 就有），零新增。
            images = mediaForAlbums,
            onNavigateBack = { currentScreen = AppScreen.DECK }
        )
    }

    val ocrIndexContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        OcrIndexScreen(
            backgroundColor = LqColor.background(isDark),
            cardColor = com.tabula.v3.ui.components.lqCardColor(isDark),
            textColor = LqColor.primaryText(isDark),
            secondaryTextColor = LqColor.secondaryText(),
            accentColor = LqColor.AccentBlue,
            images = allImages.toImmutableList(),
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    val topLargeFilesContent: @Composable () -> Unit = {
        val isDark = LocalIsDarkTheme.current
        TopLargeFilesScreen(
            backgroundColor = LqColor.background(isDark),
            textColor = LqColor.primaryText(isDark),
            secondaryTextColor = LqColor.secondaryText(),
            accentColor = LqColor.AccentBlue,
            images = mediaForAlbums,
            onNavigateBack = { currentScreen = AppScreen.STATISTICS }
        )
    }

    val aboutContent: @Composable () -> Unit = {
        AboutScreen(
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    val supportContent: @Composable () -> Unit = {
        SupportScreen(
            onNavigateBack = { currentScreen = AppScreen.SETTINGS }
        )
    }

    val statisticsContent: @Composable () -> Unit = {
        // r570：隔离区条数与 DeckScreen 同一个 Application 作用域 VM（viewModel() 同 owner
        // 同实例）——进页顺手刷一次，条数不会停留在上次翻牌堆时的旧值。
        val nasVm: com.liangqing.photos.app.NasSyncViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
            factory = androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(
                LocalContext.current.applicationContext as android.app.Application
            )
        )
        androidx.compose.runtime.LaunchedEffect(Unit) { nasVm.refreshQuarantineCount() }
        // r575：重复照片「一键清理」可释放字节——与查重页同一检测器（阈值不复制第二份），
        // 进页后台算一次（dHash 已缓存，纯比对在 Default 线程），算完前 hint 显示估算中。
        var duplicatePlanBytes by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(0L) }
        var duplicatePlanCount by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
        var duplicateComputing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            duplicateComputing = true
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching {
                    val photos = visibleImages.filterNot { it.isVideo }
                    val groups = com.tabula.v3.data.repository.SimilarGroupDetector(
                        com.tabula.v3.data.cache.ImageHashCache.getInstance(context)
                    ).detectSimilarGroups(photos)
                    // SimilarGroup → DupGroup：与查重页 toDupMember 同一映射（key/size/宽高/时间）
                    val dupGroups = groups.map { g ->
                        com.tabula.v3.data.repository.DupGroup(
                            g.id,
                            g.images.map {
                                com.tabula.v3.data.repository.DupMember(
                                    it.key, it.size, it.width, it.height, it.dateModified
                                )
                            }
                        )
                    }
                    val plan = com.tabula.v3.data.repository.DuplicateInventory.exactDeletePlan(dupGroups)
                    plan.size to com.tabula.v3.data.repository.DuplicateInventory.freedBytes(plan)
                }.getOrDefault(0 to 0L)
            }
            duplicatePlanCount = result.first
            duplicatePlanBytes = result.second
            duplicateComputing = false
        }
        StatisticsScreen(
            onBack = { currentScreen = AppScreen.SETTINGS },
            // task: P1-1 大文件页接线 —— 这里必须显式传，签名上的默认值已删除，漏传编译不过。
            // 口径与 TopLargeFilesScreen 同一个函数 [topLargeFiles]（排除视频、排除 0 字节、
            // 按大小降序取前 20），数据源就是下面 topLargeFilesContent 传的同一份 mediaForAlbums
            // （visibleImages 的不可变副本，已在 :583 remember 住），所以「合计」＝用户点进去看到的那些。
            // 用 remember 钉住入参，重排只在图库变化时发生一次，不在每次重组里重排。
            topLargeFilesBytes = remember(mediaForAlbums) {
                topLargeFiles(mediaForAlbums).sumOf { it.size }
            },
            onOpenTopLargeFiles = { currentScreen = AppScreen.TOP_LARGE_FILES },
            // r360 / §0.4 #7：软删记账是「约可释放」唯一现成的数据源；
            // 重复组没有可释放字节，只在统计页给直达入口、不计入估算。
            recycleBinBytes = deletedImages.sumOf { it.size },
            onOpenRecycleBin = { currentScreen = AppScreen.RECYCLE_BIN },
            onOpenDuplicates = { currentScreen = AppScreen.DUPLICATE_LIST },
            quarantineCount = nasVm.quarantineCount,
            onOpenQuarantine = { currentScreen = AppScreen.QUARANTINE },
            duplicateReleasableBytes = duplicatePlanBytes,
            duplicatePlanCount = duplicatePlanCount,
            duplicateComputing = duplicateComputing,
            // r651（用户要求）：点统计页的相册行 → 直接进图库里的同名相册浏览器。
            // 统计按 BUCKET_DISPLAY_NAME 分组，图库的系统相册同名（systemAlbumPath 末段也一致），
            // 先按名字匹配，再按路径末段兜底；找不到就如实提示，不假装跳转。
            onOpenAlbum = { bucketName ->
                val target = albums.firstOrNull { it.name == bucketName }
                    ?: albums.firstOrNull {
                        it.systemAlbumPath?.trimEnd('/')?.substringAfterLast('/') == bucketName
                    }
                if (target != null) {
                    selectedAlbumId = target.id
                    currentScreen = AppScreen.ALBUM_VIEW
                } else {
                    Toast.makeText(
                        context,
                        // task: shell-i18n
                        context.getString(R.string.shell_album_not_found, bucketName),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }


    val duplicateListContent: @Composable () -> Unit = {
        com.tabula.v3.ui.screens.DuplicateListScreen(
            // r255：视频查重下线（用户判定不实用）——只喂照片池。
            images = visibleImages.filterNot { it.isVideo }.toImmutableList(),
            recycleCount = recycleSnapshot.first,
            recycleBytes = recycleSnapshot.second,
            onBack = { currentScreen = AppScreen.DECK },
            onDeleteBatch = { victims ->
                softDeleteToRecycleBin(victims)
                com.tabula.v3.data.repository.RecommendationEngine.getInstance(context)
                    .invalidateSimilarGroupCache()
            }
        )
    }

    // 根据当前屏幕决定 前景 和 背景
    val (backgroundContent, foregroundContent) = when (currentScreen) {
        AppScreen.DISCLAIMER -> deckContent to null  // 不会到达这里，但需要完整的 when
        AppScreen.ONBOARDING -> deckContent to null  // 不会到达这里
        AppScreen.PERSONALIZATION -> deckContent to null  // 不会到达这里
        AppScreen.DECK -> deckContent to null
        AppScreen.RECYCLE_BIN -> deckContent to recycleBinContent
        AppScreen.SETTINGS -> deckContent to settingsContent
        AppScreen.ABOUT -> settingsContent to aboutContent
        AppScreen.SUPPORT -> settingsContent to supportContent
        AppScreen.STATISTICS -> settingsContent to statisticsContent
        AppScreen.ALBUM_VIEW -> deckContent to albumViewContent
        AppScreen.OTHER_ALBUMS -> deckContent to otherAlbumsContent
        AppScreen.VIBRATION_SOUND -> settingsContent to vibrationSoundContent
        AppScreen.DISPLAY_SETTINGS -> settingsContent to displaySettingsContent
        AppScreen.OCR_INDEX -> settingsContent to ocrIndexContent
        AppScreen.TOP_LARGE_FILES -> statisticsContent to topLargeFilesContent
        AppScreen.TAG_ORGANIZE -> settingsContent to tagOrganizeContent
        AppScreen.REMINDER_SETTINGS -> settingsContent to reminderSettingsContent
        AppScreen.HIDDEN_ALBUMS -> settingsContent to hiddenAlbumsContent
        AppScreen.NAS_SYNC -> settingsContent to nasSyncContent
        AppScreen.NAS_HISTORY -> nasSyncContent to nasHistoryContent
        // 四份 NAS 清单是从「图库」点进来的：背景就该是图库，返回与左滑动画才连贯。
        AppScreen.QUARANTINE -> deckContent to quarantineContent
        AppScreen.NAS_ONLY -> deckContent to nasOnlyContent
        AppScreen.PHONE_ONLY -> deckContent to phoneOnlyContent
        AppScreen.SIZE_MISMATCH -> deckContent to sizeMismatchContent
        AppScreen.NAS_DUPLICATE -> deckContent to nasDuplicateContent
        AppScreen.DUPLICATE_LIST -> deckContent to duplicateListContent
        AppScreen.SEARCH -> deckContent to searchContent
        AppScreen.PRIVACY_POLICY -> settingsContent to privacyPolicyContent
        AppScreen.TUTORIAL -> settingsContent to tutorialContent
    }
    
    // ========== 渲染容器 ==========
    // 液态玻璃效果现在由 AGSL 着色器在各个组件内部处理
    // 不再需要全局的 Backdrop Provider
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isLiquidGlass) {
                    Modifier.liquidGlassBackdrop(LocalIsDarkTheme.current)
                } else Modifier
            )
    ) {
        PredictiveBackContainer(
            currentScreen = currentScreen,
            onNavigateBack = {
                // 返回目标统一由 AppScreen.parent 给出（与入场动画共用同一份事实）。
                currentScreen.parent?.let { currentScreen = it }
            },
            backgroundContent = backgroundContent,
            foregroundContent = foregroundContent ?: {}
        )
        
        // ========== 原图删除提醒对话框 ==========
        if (showSourceImageDeletionDialog) {
            SourceImageDeletionDialog(
                imageCount = pendingSourceImageUris.size,
                onConfirm = {
                    showSourceImageDeletionDialog = false
                    val urisToDelete = pendingSourceImageUris
                    pendingSourceImageUris = emptyList()  // 立即清空，隐藏清理按钮
                    scope.launch {
                        Toast.makeText(context, context.getString(R.string.shell_deleting_originals, urisToDelete.size), Toast.LENGTH_SHORT).show()
                        
                        performDeleteUris(urisToDelete) { deletedUris ->
                            if (deletedUris.isNotEmpty()) {
                                scope.launch {
                                    albumManager.clearDeletedUris(deletedUris)
                                    allImages = allImages.filter { img -> 
                                        !deletedUris.contains(img.uri.toString())
                                    }
                                    // 同时从待整理列表中移除
                                    imagesForSorting = imagesForSorting.filter { img ->
                                        !deletedUris.contains(img.uri.toString())
                                    }
                                }
                                Toast.makeText(context, context.getString(R.string.shell_deleted_originals, deletedUris.size), Toast.LENGTH_SHORT).show()
                            } else {
                                // 删除失败或取消，恢复待清理列表
                                pendingSourceImageUris = urisToDelete
                                Toast.makeText(context, context.getString(R.string.shell_delete_failed_or_cancelled), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onDismiss = {
                    // r883：把这一批记下来，切回图库不再自动弹（主动入口不受影响）。
                    // task: P1-2 snooze 落盘 —— 同一份记忆同步写盘（带当前时间戳），杀进程后仍然生效。
                    val snoozeNow = System.currentTimeMillis()
                    val justSnoozed = pendingSourceImageUris.mapTo(HashSet()) { it.toString() }
                    snoozedSourceUris = snoozedSourceUris + justSnoozed
                    // 合并而不是覆盖：盘上可能还躺着别的批次的记录（它们还没过期）。
                    val merged = SnoozeStore.decode(preferences.snoozedSourceEntries)
                        .filter { it.uri !in justSnoozed } +
                        justSnoozed.map { SnoozeEntry(it, snoozeNow) }
                    preferences.snoozedSourceEntries = SnoozeStore.encode(merged)
                    showSourceImageDeletionDialog = false
                }
            )
        }
        // r232：软删后的一行撤销条（相册详情页 / 系统相册页 / 手机独有清单三处都走这条）。
        // 与牌堆那枚不冲突：牌堆删除走"延迟提交"，不经过 softDeleteToRecycleBin。
        // r742（用户报障）：以前这里是纯 align(BottomCenter) 贴底 —— 在大图查看器里正好压在
        // 「详情 / 收藏 / 分享」那一行上。落点改由 UndoSnackbarAnchor 统一（与手机牌堆同高），
        // 顺带与四清单、NAS 牌堆、牌堆共用一个数，不再各写各的。
        undoableSoftDelete?.let { pending ->
            UndoSnackbarBottom(
                visible = true,
                // task: shell-i18n
                message = context.getString(R.string.shell_moved_to_recycle_bin, pending.size),
                onUndo = {
                    restoreSoftDeleted(pending)
                    undoableSoftDelete = null
                },
                onDismiss = { undoableSoftDelete = null }
            )
        }

    }
}

/**
 * 原图删除提醒对话框
 */
/**
 * 原图删除提醒对话框
 *
 * r758：最后一处「自己 new AlertDialog」的警示框收进全 App 唯一的 LqConfirmDialog。
 * 标题图标走 `icon` 槽、那条「删除是安全的」警示块走 `content` 槽 —— 视觉仍是
 * 图标标题 + 橙色警示块，但边框/圆角/按钮尺寸与回收站、相册的确认框一致了。
 */
@Composable
private fun SourceImageDeletionDialog(
    imageCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val warningColor = Color(0xFFFF9F0A)
    val context = LocalContext.current
    com.tabula.v3.ui.components.LqConfirmDialog(
        // task: shell-i18n
        title = stringResource(R.string.shell_source_delete_title),
        text = stringResource(R.string.shell_source_delete_message, imageCount),
        confirmText = stringResource(R.string.shell_source_delete_confirm),
        cancelText = stringResource(R.string.shell_source_delete_later),
        isDestructive = true,
        icon = Icons.Outlined.Delete,
        iconTint = warningColor,
        onConfirm = {
            HapticFeedback.mediumTap(context)
            onConfirm()
        },
        onDismiss = {
            HapticFeedback.lightTap(context)
            onDismiss()
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(warningColor.copy(alpha = 0.1f))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = warningColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.shell_source_delete_safe_hint),
                    color = LqColor.secondaryText(LocalIsDarkTheme.current),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/**
 * 权限请求界面 - 黑猫风格
 */
@Composable
private fun PermissionRequestScreen(
    onRequestPermission: () -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val buttonBgColor = LqColor.actionSurface(isDarkTheme)
    val buttonTextColor = LqColor.onActionSurface(isDarkTheme)

    Box(
        modifier = Modifier
            .fillMaxSize()
            // r412：首启权限页玻璃化（用户勾选）
            .then(
                if (com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current)
                    Modifier.liquidGlassBackdrop(isDarkTheme)
                else Modifier.background(backgroundColor)
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            // Logo
            Image(
                painter = painterResource(id = R.drawable.logo),
                // task: shell-i18n
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(150.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.shell_permission_welcome),
                fontSize = LqFont.Display,
                fontWeight = FontWeight.Bold,
                color = textColor
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.shell_permission_subtitle),
                fontSize = LqFont.Callout,
                color = textColor.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .size(width = 200.dp, height = 56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonBgColor,
                    contentColor = buttonTextColor
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.shell_permission_grant),
                    fontSize = LqFont.Callout,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** 回收站「彻底删除」的去向。 */
enum class TrashDestination {
    /** 直接删掉，不留后路。 */
    DIRECT,

    /** 进系统「最近删除」，30 天内还能从系统相册捞回。 */
    SYSTEM
}
