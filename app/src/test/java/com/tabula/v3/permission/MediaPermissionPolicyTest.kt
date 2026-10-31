package com.tabula.v3.permission

import android.Manifest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPermissionPolicyTest {

    @Test
    fun requiredPermissions_sdk34_includesPartialAccessPermission() {
        val permissions = MediaPermissionPolicy.requiredPermissionsForSdk(34)
        assertArrayEquals(
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ),
            permissions
        )
    }

    @Test
    fun hasMediaReadPermission_sdk34_trueWhenOnlySelectedPhotosGranted() {
        val result = MediaPermissionPolicy.hasMediaReadPermission(34) { permission ->
            permission == Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        }

        assertTrue(result)
    }

    @Test
    fun hasMediaReadPermission_sdk33_requiresReadMediaImages() {
        val granted = MediaPermissionPolicy.hasMediaReadPermission(33) { permission ->
            permission == Manifest.permission.READ_MEDIA_IMAGES
        }
        val denied = MediaPermissionPolicy.hasMediaReadPermission(33) { _ -> false }

        assertTrue(granted)
        assertFalse(denied)
    }

    @Test
    fun isAnyRequestedPermissionGranted_returnsTrueWhenAtLeastOneGranted() {
        val result = MediaPermissionPolicy.isAnyRequestedPermissionGranted(
            mapOf(
                Manifest.permission.READ_MEDIA_IMAGES to false,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED to true
            )
        )

        assertTrue(result)
    }

    // ---------- 视频权限 ----------

    /** 视频并入整理池后，默认申请集必须自带 READ_MEDIA_VIDEO，否则视频那一侧永远是空的。 */
    @Test
    fun defaultRequestAsksForPhotosAndVideosTogether() {
        assertTrue(
            MediaPermissionPolicy.requiredPermissionsForSdk(34)
                .contains(Manifest.permission.READ_MEDIA_VIDEO)
        )
        assertTrue(
            MediaPermissionPolicy.requiredPermissionsForSdk(33)
                .contains(Manifest.permission.READ_MEDIA_VIDEO)
        )
    }

    /** 33 以下 READ_EXTERNAL_STORAGE 一次涵盖照片与视频，多申请反而吓人。 */
    @Test
    fun legacySdkDoesNotNeedAVideoPermission() {
        val permissions = MediaPermissionPolicy.requiredPermissionsForSdk(32)

        assertArrayEquals(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), permissions)
    }

    @Test
    fun videoReadPermission_requiresTheVideoGrantNotTheImageOne() {
        // 只给照片授权时视频池必然为空 —— 这正是真机上报的"没有找到照片"。
        val imagesOnly = MediaPermissionPolicy.hasVideoReadPermission(33) { permission ->
            permission == Manifest.permission.READ_MEDIA_IMAGES
        }
        val videosGranted = MediaPermissionPolicy.hasVideoReadPermission(33) { permission ->
            permission == Manifest.permission.READ_MEDIA_VIDEO
        }

        assertFalse(imagesOnly)
        assertTrue(videosGranted)
    }

    /** 「部分照片」授权读不到任何视频，不能因为照片能用就以为视频也能用。 */
    @Test
    fun partialPhotoAccessIsNotVideoAccess() {
        val partialPhotos = MediaPermissionPolicy.hasVideoReadPermission(34) { permission ->
            permission == Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        }

        assertFalse(partialPhotos)
    }

    // ---------- 照片位置权限 ----------

    /** 没有它照片照样能看，但系统会把 EXIF 里的 GPS 抹成 0 —— 必须单独判定。 */
    @Test
    fun mediaLocationPermissionIsNotImpliedByPhotoReadPermission() {
        val imagesOnly = MediaPermissionPolicy.hasMediaLocationPermission(33) { permission ->
            permission == Manifest.permission.READ_MEDIA_IMAGES
        }
        val granted = MediaPermissionPolicy.hasMediaLocationPermission(33) { permission ->
            permission == Manifest.permission.ACCESS_MEDIA_LOCATION
        }

        assertFalse(imagesOnly)
        assertTrue(granted)
    }

    /** API 29 以下不存在定位抹除，视为一直可用，别让设置页误报"未授权"。 */
    @Test
    fun mediaLocationPermissionIsAlwaysAvailableBelowAndroid10() {
        assertTrue(MediaPermissionPolicy.hasMediaLocationPermission(28) { _ -> false })
        assertTrue(MediaPermissionPolicy.mediaLocationPermissionForSdk(28) == null)
        assertTrue(
            MediaPermissionPolicy.mediaLocationPermissionForSdk(29) ==
                Manifest.permission.ACCESS_MEDIA_LOCATION
        )
    }
}
