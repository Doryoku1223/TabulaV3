# 两清（LiangQing）release 变体的额外 ProGuard/R8 规则。
#
# P0-2 复核（r892）：本工程**没有任何 JSON 反射库** —— 全仓 org.json 手工解析
# （AlbumManager / AlbumUsageTracker 等），没有 Gson / Moshi / kotlinx.serialization；
# `Class.forName` 只有 XmlPullParserFactory 这一处（框架自带规则覆盖）。
# 因此这里只保留真正的反射面，其余交给各库自带的 consumer rules：
#   - androidx.compose.*  各 artifact 均带 consumer rules（原 `-keep class androidx.compose.**` 纯属多余，
#                        它把整个 Compose 运行时钉死，是 R8 缩不下来的主因之一）
#   - coil-kt 2.7.0      带 consumer rules（同上，原 `-keep class coil.**` 删除）
#   - androidx.room 2.7   带 consumer rules（KSP 生成的 `_Impl` 直接访问字段，不走反射）
#   - AGP 默认保留 manifest 里声明的四大组件 / 自定义 Application / View 的构造器

# —— ML Kit：官方不提供 consumer rules，内部有 JNI 回调 + 反射注册，必须整包保留 ——
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.internal.mlkit_vision_face.** { *; }
-dontwarn com.google.android.gms.internal.mlkit_vision_face.**
-keep class com.google.android.gms.internal.mlkit_vision_text.** { *; }
-dontwarn com.google.android.gms.internal.mlkit_vision_text.**

# —— 旧包路径的数据模型：历史遗留 keep，暂留（删它要单独一轮 + release 冒烟）——
-keep class com.tabula.v3.data.model.** { *; }

# release 里剥掉调试日志（只删调用，不改语义）。
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
