package com.tabula.v3.permission

import android.Manifest

object MediaPermissionPolicy {

    /**
     * 默认申请集同时含照片与视频：整理池已经把两者合一，缺 `READ_MEDIA_VIDEO` 时
     * 视频查询会安静地返回 0 行，用户视角就是「类型=视频」永远是空的。
     */
    fun requiredPermissionsForSdk(sdkInt: Int): Array<String> {
        return when {
            sdkInt >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            sdkInt >= 33 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
            // 33 以下一条 READ_EXTERNAL_STORAGE 同时涵盖照片与视频，再拆就是多要权限。
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun hasMediaReadPermission(
        sdkInt: Int,
        isGranted: (permission: String) -> Boolean
    ): Boolean {
        return when {
            sdkInt >= 34 -> {
                isGranted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }
            sdkInt >= 33 -> isGranted(Manifest.permission.READ_MEDIA_IMAGES)
            else -> isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /**
     * 能不能读视频。与 [hasMediaReadPermission] 是**两回事**：
     * 只授予照片（甚至只是"部分照片"）时视频查询照样返回空。
     * 整理池已经混了两者，这一项单独为假不代表应用坏了，只意味着「类型=视频」会是空的 ——
     * 所以筛选面板拿它来决定视频选项是否可选，而不是让用户自己猜。
     */
    fun hasVideoReadPermission(
        sdkInt: Int,
        isGranted: (permission: String) -> Boolean
    ): Boolean {
        return when {
            sdkInt >= 33 -> isGranted(Manifest.permission.READ_MEDIA_VIDEO)
            else -> isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /**
     * 能不能读照片里的 GPS。
     *
     * 与读照片是两条独立权限：只有 READ_MEDIA_IMAGES 时系统照样能看到照片列表，
     * 但会把 EXIF 定位元数据抹成 0（见 `CardPlaceResolver` 注释），用户视角就是
     * "地点开关打开了、照片也在，就是没有地点"。
     */
    fun hasMediaLocationPermission(
        sdkInt: Int,
        isGranted: (permission: String) -> Boolean
    ): Boolean {
        return sdkInt < 29 || isGranted(Manifest.permission.ACCESS_MEDIA_LOCATION)
    }

    /** 需要单独申请的位置权限；API 29 以下没有这个概念。 */
    fun mediaLocationPermissionForSdk(sdkInt: Int): String? {
        return if (sdkInt >= 29) Manifest.permission.ACCESS_MEDIA_LOCATION else null
    }

    fun isAnyRequestedPermissionGranted(result: Map<String, Boolean>): Boolean {
        return result.values.any { granted -> granted }
    }
}
