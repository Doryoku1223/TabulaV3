package com.tabula.v3.ui.screens

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.BuildConfig
import com.tabula.v3.R
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.theme.LqColor

/**
 * 关于 Tabula 页面
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val cardColor = if (isDarkTheme) TabulaColors.CatBlackLight.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.9f)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText(isDarkTheme)
    val accentColor = TabulaColors.EyeGold
    // r520：scope 从未读取（更新检查链路 r508 挂账保留，下载走 DownloadManager 直调），删除。
    val downloadManager = remember {
        context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var pendingDownloadId by remember { mutableStateOf<Long?>(null) }
    var updateDialogState by remember { mutableStateOf<UpdateDialogState?>(null) }
    val prefs = remember {
        context.getSharedPreferences("tabula_update_prefs", android.content.Context.MODE_PRIVATE)
    }
    val storedDownloadId = remember { prefs.getLong(KEY_PENDING_DOWNLOAD_ID, -1L) }

    DisposableEffect(pendingDownloadId) {
        if (pendingDownloadId == null) {
            return@DisposableEffect onDispose { }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId != pendingDownloadId) return
                isDownloading = false
                pendingDownloadId = null
                prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor = downloadManager.query(query)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            val uri = downloadManager.getUriForDownloadedFile(downloadId)
                            if (uri != null) {
                                updateDialogState = UpdateDialogState.InstallReady(uri)
                            } else {
                                updateDialogState = UpdateDialogState.Error("安装文件不可用，请重试下载")
                            }
                            return
                        }
                        if (status == DownloadManager.STATUS_FAILED) {
                            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                            updateDialogState = UpdateDialogState.Error(mapDownloadError(reason))
                            return
                        }
                    }
                }
                updateDialogState = UpdateDialogState.Error("下载状态未知，请稍后重试")
                prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        androidx.core.content.ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
                // ignore
            }
        }
    }

    /**
     * 上游的关于页会去 GitHub 拉取 `Doryoku1223/TabulaV3` 的最新版 APK 并直接安装 ——
     * 那是**原版 Tabula**，不是本衍生版。在唯一入口处掐断，使下载与安装路径不可达。
     *
     * 相关的下载/安装代码暂不删除：它已不可达，而本机模拟器不稳定，无法验证大范围删除后
     * 这个 1000 行文件仍然正常；等能在真机上验收关于页时一并清理。
     */
    fun startUpdateCheck() {
        isCheckingUpdate = false
        updateDialogState = UpdateDialogState.Error(
            "本衍生版本不提供在线更新通道（上游发布的是原版 Tabula，装上会与本应用并存或冲突）。"
        )
    }

    // 启动时恢复下载状态，并验证下载是否仍在进行
    LaunchedEffect(Unit) {
        if (storedDownloadId > 0 && pendingDownloadId == null) {
            // 先查询实际的下载状态
            val status = queryDownloadStatus(downloadManager, storedDownloadId)
            when (status) {
                is DownloadStatus.Running, is DownloadStatus.Paused -> {
                    // 下载仍在进行，恢复状态
                    pendingDownloadId = storedDownloadId
                    isDownloading = true
                }
                is DownloadStatus.Completed -> {
                    // 下载已完成，显示安装对话框
                    prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                    if (status.uri != null) {
                        updateDialogState = UpdateDialogState.InstallReady(status.uri)
                    }
                }
                is DownloadStatus.Failed -> {
                    // 下载失败，清理状态
                    prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                    updateDialogState = UpdateDialogState.Error(mapDownloadError(status.reason))
                }
                is DownloadStatus.NotFound -> {
                    // 下载任务不存在（被用户取消或系统清理），清理状态
                    prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                    // 不显示错误，静默恢复到可下载状态
                }
            }
        }
    }

    // 定期轮询下载状态，防止广播丢失或用户取消下载导致状态不同步
    LaunchedEffect(isDownloading, pendingDownloadId) {
        if (!isDownloading || pendingDownloadId == null) return@LaunchedEffect
        
        while (isDownloading && pendingDownloadId != null) {
            delay(3000) // 每3秒检查一次
            
            val currentId = pendingDownloadId ?: break
            val status = queryDownloadStatus(downloadManager, currentId)
            
            when (status) {
                is DownloadStatus.Running, is DownloadStatus.Paused -> {
                    // 下载仍在进行，继续等待
                }
                is DownloadStatus.Completed -> {
                    // 下载完成（广播可能丢失），手动处理
                    isDownloading = false
                    pendingDownloadId = null
                    prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                    if (status.uri != null) {
                        updateDialogState = UpdateDialogState.InstallReady(status.uri)
                    } else {
                        updateDialogState = UpdateDialogState.Error("安装文件不可用，请重试下载")
                    }
                }
                is DownloadStatus.Failed -> {
                    // 下载失败
                    isDownloading = false
                    pendingDownloadId = null
                    prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                    updateDialogState = UpdateDialogState.Error(mapDownloadError(status.reason))
                }
                is DownloadStatus.NotFound -> {
                    // 下载被取消或不存在，静默恢复
                    isDownloading = false
                    pendingDownloadId = null
                    prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply()
                    // 不显示错误，让用户可以重新下载
                }
            }
        }
    }

    fun startDownload(info: UpdateInfo) {
        updateDialogState = null
        val fileName = "Tabula-${info.versionName.ifBlank { "latest" }}.apk"
        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("Tabula ${info.versionName}")
            .setDescription("正在后台下载更新")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        try {
            pendingDownloadId = downloadManager.enqueue(request)
            isDownloading = true
            prefs.edit().putLong(KEY_PENDING_DOWNLOAD_ID, pendingDownloadId ?: -1L).apply()
        } catch (_: Exception) {
            updateDialogState = UpdateDialogState.Error("无法开始下载，请稍后重试")
        }
    }

    fun launchInstall(uri: Uri?) {
        if (uri == null) {
            updateDialogState = UpdateDialogState.Error("安装文件不可用")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canInstall = context.packageManager.canRequestPackageInstalls()
            if (!canInstall) {
                val settingsIntent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(settingsIntent)
                } catch (_: Exception) {
                    updateDialogState = UpdateDialogState.Error("请在系统设置中允许应用安装更新")
                }
                return
            }
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            updateDialogState = UpdateDialogState.Error("无法打开安装器，请手动安装")
        }
    }
    
    updateDialogState?.let { state ->
        UpdateDialog(
            state = state,
            accentColor = accentColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onDismiss = { updateDialogState = null },
            onConfirm = { action ->
                when (action) {
                    is UpdateDialogAction.StartDownload -> startDownload(action.info)
                    is UpdateDialogAction.Install -> launchInstall(action.uri)
                    UpdateDialogAction.Dismiss -> updateDialogState = null
                }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // 背景图片
        Image(
            painter = painterResource(id = R.drawable.about_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        
        // 半透明遮罩
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isDarkTheme) Color.Black.copy(alpha = 0.5f)
                    else Color.White.copy(alpha = 0.3f)
                )
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                // navigationBarsPadding 移到滚动内容底部，实现沉浸式效果
        ) {
            // 顶部导航栏
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onNavigateBack()
                    },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = textColor
                    )
                }
                Text(
                    text = "关于",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            
            // 内容
            // 使用 rememberSaveable 保存滚动位置
            val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(32.dp))
                
                // Logo
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "两清",
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // 应用名称
                Text(
                    text = "两清",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Display
                    ),
                    color = textColor
                )
                
                // 版本号
                Text(
                    text = "版本 ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = secondaryTextColor
                )

                Text(
                    text = "手机与 NAS 两清",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor.copy(alpha = 0.8f)
                )
                
                Spacer(modifier = Modifier.height(32.dp))

                // 衍生作品署名（上游自定义协议第 2 条的硬性要求）
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "本应用是 Tabula V3 的衍生作品",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "原项目名称：Tabula V3\n" +
                                "原项目地址：https://github.com/Doryoku1223/TabulaV3\n" +
                                "原作者：Tabula V3 开发团队\n" +
                                "本衍生版在其基础上新增手机与 NAS 之间的删除同步，仅供个人/家庭使用，不作任何商业用途；" +
                                "上游 LICENSE 文件随本应用一并保留。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 隐私说明：本衍生版会联网，与上游"完全不联网"的承诺不同，必须如实标注
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "关于联网与隐私",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "为实现 NAS 同步，本应用会联网，但范围严格受限：\n" +
                                "· 只传输文件名、大小、修改时间等元数据，不上传任何照片或视频内容；\n" +
                                "· 只连接你自己局域网内的 NAS，不经任何第三方服务器；\n" +
                                "· 无遥测、无广告、不收集行为数据；NAS 地址与账号密码只存本机。\n" +
                                "删除动作默认双侧可撤销：手机进系统回收站、NAS 进 _liangqing_quarantine 隔离区。\n" +
                                "例外：若在「显示设置」里打开「元数据里显示地点」，照片的 GPS 坐标会交给系统定位服务" +
                                "解析成地名，多数机型下这一步会连到厂商/地图服务器。默认关闭。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 崩溃与诊断：本项目反复出现"只有真机才暴露"的缺陷，而 adb 经常不可用，
                // 所以把最后一次未捕获异常留在应用内，可一键复制出来定位问题。
                var recordedCrash by remember {
                    mutableStateOf(com.liangqing.photos.app.CrashLog.read(context))
                }
                recordedCrash?.let { crash ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardColor),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = "上次异常退出",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = crash.lineSequence()
                                    .filter { it.isNotBlank() }
                                    .take(14)
                                    .joinToString("\n"),
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryTextColor
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = {
                                com.liangqing.photos.app.CrashLog.clear(context)
                                recordedCrash = null
                            }) { Text("清除记录") }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "诊断信息",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "包含版本、机型、NAS 连接配置（不含密码）与上次异常退出的堆栈，" +
                                "用于定位问题。复制后直接发给对方即可。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = {
                            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            manager.setPrimaryClip(
                                android.content.ClipData.newPlainText(
                                    "两清诊断信息",
                                    com.liangqing.photos.app.CrashLog.diagnostics(context)
                                )
                            )
                            android.widget.Toast.makeText(context, "诊断信息已复制（不含密码）", android.widget.Toast.LENGTH_LONG).show()
                        }) { Text("复制诊断信息") }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "崩溃日志文件（App 打不开时用文件管理器直接拷这个）：\n" +
                                com.liangqing.photos.app.CrashLog.externalLogPath(context),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 介绍卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "简介",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = textColor
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = "两清在 Tabula V3 的卡片式整理之上，增加了手机与 NAS 之间的双向删除同步：手机上删掉的，NAS 备份同步进隔离区；NAS 上删掉的，手机同步进回收站。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor,
                            lineHeight = 22.sp
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = "✨ 设计理念",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = textColor
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "• 简洁高效的卡片式交互\n• 优雅流畅的动画体验\n• 照片内容只留在本机与你自己的局域网\n• 无广告、无遥测、不收集行为数据",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor,
                            lineHeight = 24.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))

                // 隐私声明卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "🔒 隐私保护",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = textColor
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "照片与视频始终只留在您的手机和 NAS 上：本应用不上传任何影像内容，不经第三方服务器，无遥测、无广告；NAS 地址与账号密码只存本机。除同步所需的元数据外，所有处理都在本地完成。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor,
                            lineHeight = 22.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 联系作者卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "联系作者",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = textColor
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // 邮箱
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(
                                        android.content.ClipData.newPlainText(
                                            "email",
                                            "2922147939@qq.com"
                                        )
                                    )
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = "邮箱",
                                tint = textColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "作者邮箱",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryTextColor
                                )
                                Text(
                                    text = "2922147939@qq.com",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // GitHub
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://github.com/Doryoku1223/TabulaV3")
                                    ).also { context.startActivity(it) }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MarkEmailRead,
                                contentDescription = "GitHub",
                                tint = textColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "GitHub 仓库",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryTextColor
                                )
                                Text(
                                    text = "github.com/Doryoku1223/TabulaV3",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // QQ 交流群
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(
                                        android.content.ClipData.newPlainText(
                                            "QQ群号",
                                            "1082340405"
                                        )
                                    )
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "QQ群",
                                tint = textColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "QQ 交流群",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryTextColor
                                )
                                Text(
                                    text = "1082340405",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 底部提示文字
                        Text(
                            text = "欢迎提交 issue 来帮助改进完善两清!",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor.copy(alpha = 0.8f),
                            fontStyle = FontStyle.Italic
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = {
                        HapticFeedback.lightTap(context)
                        startUpdateCheck()
                    },
                    enabled = !isCheckingUpdate && !isDownloading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = TabulaColors.CatBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            color = TabulaColors.CatBlack,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "\u68c0\u67e5\u66f4\u65b0\u4e2d…")
                    } else {
                        Text(text = "\u68c0\u67e5\u66f4\u65b0")
                    }
                }

                if (isDownloading) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "\u6b63\u5728\u540e\u53f0\u4e0b\u8f7d\u66f4\u65b0\uff0c\u5b8c\u6210\u540e\u5c06\u63d0\u793a\u5b89\u88c5",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 底部留出导航栏空间，实现沉浸式效果
                Spacer(modifier = Modifier.height(32.dp).navigationBarsPadding())
            }
        }
    }
}

private sealed class UpdateDialogState {
    data class NewVersion(val info: UpdateInfo) : UpdateDialogState()
    data class UpToDate(val currentVersion: String) : UpdateDialogState()
    data class Error(val message: String) : UpdateDialogState()
    data class InstallReady(val uri: Uri) : UpdateDialogState()
}

private sealed class UpdateDialogAction {
    data class StartDownload(val info: UpdateInfo) : UpdateDialogAction()
    data class Install(val uri: Uri) : UpdateDialogAction()
    object Dismiss : UpdateDialogAction()
}

@Composable
private fun UpdateDialog(
    state: UpdateDialogState,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (UpdateDialogAction) -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    // 液态玻璃模式下使用更不透明的背景
    val backgroundColor = when {
        isLiquidGlass -> if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFF2F2F7).copy(alpha = 0.98f)
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val iconTint = when (state) {
        is UpdateDialogState.Error -> TabulaColors.DangerRed
        is UpdateDialogState.UpToDate -> TabulaColors.SuccessGreen
        else -> accentColor
    }
    val title = when (state) {
        is UpdateDialogState.NewVersion -> "\u53d1\u73b0\u65b0\u7248\u672c"
        is UpdateDialogState.UpToDate -> "\u5df2\u662f\u6700\u65b0\u7248\u672c"
        is UpdateDialogState.Error -> "\u66f4\u65b0\u5f02\u5e38"
        is UpdateDialogState.InstallReady -> "\u4e0b\u8f7d\u5b8c\u6210"
    }
    val message = when (state) {
        is UpdateDialogState.NewVersion ->
            "\u5f53\u524d\u7248\u672c ${BuildConfig.VERSION_NAME}\uff0c\u6700\u65b0\u7248\u672c ${state.info.versionName}\n\u662f\u5426\u7acb\u5373\u66f4\u65b0\uff1f"
        is UpdateDialogState.UpToDate ->
            "\u5f53\u524d\u5df2\u662f\u6700\u65b0\u7248\u672c\uff0c\u65e0\u9700\u66f4\u65b0\u3002"
        is UpdateDialogState.Error ->
            state.message
        is UpdateDialogState.InstallReady ->
            "\u66f4\u65b0\u5df2\u4e0b\u8f7d\u5b8c\u6210\uff0c\u662f\u5426\u7acb\u5373\u5b89\u88c5\uff1f"
    }
    val confirmText = when (state) {
        is UpdateDialogState.NewVersion -> "\u66f4\u65b0"
        is UpdateDialogState.InstallReady -> "\u5b89\u88c5"
        else -> "\u77e5\u9053\u4e86"
    }
    val dismissText = when (state) {
        is UpdateDialogState.NewVersion -> "\u53d6\u6d88"
        is UpdateDialogState.InstallReady -> "\u7a0d\u540e"
        is UpdateDialogState.Error -> null
        is UpdateDialogState.UpToDate -> null
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = backgroundColor,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(iconTint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Title
                    ),
                    textAlign = TextAlign.Center,
                    color = textColor
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = LqFont.Body,
                        lineHeight = 22.sp
                    ),
                    textAlign = TextAlign.Center,
                    color = secondaryTextColor
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (dismissText != null) {
                        Button(
                            onClick = { onConfirm(UpdateDialogAction.Dismiss) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LqColor.fillOnCard(isDarkTheme),
                                contentColor = textColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                        ) {
                            Text(text = dismissText, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Button(
                        onClick = {
                            when (state) {
                                is UpdateDialogState.NewVersion ->
                                    onConfirm(UpdateDialogAction.StartDownload(state.info))
                                is UpdateDialogState.InstallReady ->
                                    onConfirm(UpdateDialogAction.Install(state.uri))
                                else -> onConfirm(UpdateDialogAction.Dismiss)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = iconTint,
                            contentColor = if (state is UpdateDialogState.Error) Color.White else TabulaColors.CatBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                    ) {
                        Text(text = confirmText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class UpdateInfo(
    val versionName: String,
    val apkUrl: String
)

private sealed class UpdateFetchResult {
    data class Success(val info: UpdateInfo) : UpdateFetchResult()
    data class Error(val message: String) : UpdateFetchResult()
}

private fun parseVersionParts(version: String): List<Int> {
    return Regex("\\d+").findAll(version).mapNotNull { it.value.toIntOrNull() }.toList()
}

// r532：r508 挂账保留的更新检查链路（API 演进后暂无调用点），detekt 抑制留证
@Suppress("UnusedPrivateMember")
private fun isNewerVersion(latest: String, current: String): Boolean {
    val latestParts = parseVersionParts(latest)
    val currentParts = parseVersionParts(current)
    val maxSize = maxOf(latestParts.size, currentParts.size)
    for (index in 0 until maxSize) {
        val latestValue = latestParts.getOrElse(index) { 0 }
        val currentValue = currentParts.getOrElse(index) { 0 }
        if (latestValue != currentValue) {
            return latestValue > currentValue
        }
    }
    return false
}

@Suppress("UnusedPrivateMember")
private fun fetchLatestRelease(): UpdateFetchResult {
    val url = java.net.URL("https://api.github.com/repos/Doryoku1223/TabulaV3/releases/latest")
    val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
        connectTimeout = 6000
        readTimeout = 6000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "Tabula")
    }
    return try {
        val code = connection.responseCode
        when (code) {
            403, 429 -> return UpdateFetchResult.Error("\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u518d\u8bd5")
            404 -> return UpdateFetchResult.Error("\u672a\u627e\u5230\u66f4\u65b0\u4fe1\u606f")
        }
        if (code !in 200..299) {
            return UpdateFetchResult.Error("\u66f4\u65b0\u670d\u52a1\u5f02\u5e38 ($code)")
        }
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val json = org.json.JSONObject(body)
        val tagName = json.optString("tag_name", "")
        val releaseName = json.optString("name", "")
        val versionName = (if (tagName.isNotBlank()) tagName else releaseName).trim()
        if (versionName.isBlank()) {
            return UpdateFetchResult.Error("\u672a\u83b7\u53d6\u5230\u7248\u672c\u4fe1\u606f")
        }
        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val urlString = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && urlString.isNotBlank()) {
                    apkUrl = urlString
                    break
                }
            }
        }
        if (apkUrl.isNullOrBlank()) {
            return UpdateFetchResult.Error("\u672a\u627e\u5230\u66f4\u65b0\u5b89\u88c5\u5305")
        }
        UpdateFetchResult.Success(UpdateInfo(versionName = versionName, apkUrl = apkUrl))
    } catch (_: java.net.UnknownHostException) {
        UpdateFetchResult.Error("\u7f51\u7edc\u4e0d\u53ef\u7528\uff0c\u8bf7\u68c0\u67e5\u8fde\u63a5")
    } catch (_: java.net.SocketTimeoutException) {
        UpdateFetchResult.Error("\u8bf7\u6c42\u8d85\u65f6\uff0c\u8bf7\u7a0d\u540e\u518d\u8bd5")
    } catch (_: Exception) {
        UpdateFetchResult.Error("\u68c0\u67e5\u66f4\u65b0\u5931\u8d25\uff0c\u8bf7\u7a0d\u540e\u518d\u8bd5")
    } finally {
        connection.disconnect()
    }
}

private fun mapDownloadError(reason: Int): String {
    return when (reason) {
        DownloadManager.ERROR_CANNOT_RESUME -> "\u65e0\u6cd5\u7ee7\u7eed\u4e0b\u8f7d\uff0c\u8bf7\u91cd\u8bd5"
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "\u5b58\u50a8\u4e0d\u53ef\u7528\uff0c\u8bf7\u68c0\u67e5\u7a7a\u95f4"
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "\u6587\u4ef6\u5df2\u5b58\u5728\uff0c\u8bf7\u79fb\u9664\u540e\u91cd\u8bd5"
        DownloadManager.ERROR_FILE_ERROR -> "\u6587\u4ef6\u5199\u5165\u5931\u8d25\uff0c\u8bf7\u91cd\u8bd5"
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "\u4e0b\u8f7d\u6570\u636e\u5f02\u5e38\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5"
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "\u7a7a\u95f4\u4e0d\u8db3\uff0c\u8bf7\u6e05\u7406\u5b58\u50a8\u7a7a\u95f4"
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "\u4e0b\u8f7d\u5730\u5740\u8df3\u8f6c\u8fc7\u591a\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5"
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "\u4e0b\u8f7d\u94fe\u63a5\u5f02\u5e38\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5"
        DownloadManager.ERROR_UNKNOWN -> "\u672a\u77e5\u4e0b\u8f7d\u9519\u8bef\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5"
        else -> "\u4e0b\u8f7d\u5931\u8d25\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5"
    }
}

private const val KEY_PENDING_DOWNLOAD_ID = "pending_download_id"

/**
 * 下载状态枚举
 */
private sealed class DownloadStatus {
    /** 下载正在进行中 */
    object Running : DownloadStatus()
    /** 下载已暂停 */
    object Paused : DownloadStatus()
    /** 下载成功完成 */
    data class Completed(val uri: Uri?) : DownloadStatus()
    /** 下载失败 */
    data class Failed(val reason: Int) : DownloadStatus()
    /** 下载任务不存在（已被取消或清理） */
    object NotFound : DownloadStatus()
}

/**
 * 查询下载任务的当前状态
 * @param downloadManager DownloadManager 实例
 * @param downloadId 下载任务ID
 * @return 下载状态
 */
private fun queryDownloadStatus(downloadManager: DownloadManager, downloadId: Long): DownloadStatus {
    val query = DownloadManager.Query().setFilterById(downloadId)
    val cursor = downloadManager.query(query)
    return cursor?.use {
        if (!it.moveToFirst()) {
            // 下载任务不存在
            DownloadStatus.NotFound
        } else {
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            when (status) {
                DownloadManager.STATUS_RUNNING -> DownloadStatus.Running
                DownloadManager.STATUS_PENDING -> DownloadStatus.Running
                DownloadManager.STATUS_PAUSED -> DownloadStatus.Paused
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val uri = downloadManager.getUriForDownloadedFile(downloadId)
                    DownloadStatus.Completed(uri)
                }
                DownloadManager.STATUS_FAILED -> {
                    val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    DownloadStatus.Failed(reason)
                }
                else -> DownloadStatus.NotFound
            }
        }
    } ?: DownloadStatus.NotFound
}
