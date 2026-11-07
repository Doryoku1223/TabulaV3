package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r258：真机图库里那枚 `camera · 0 张` 的僵尸瓦片。
 *
 * 元数据表里既有用户亲手建的图集，也有「拖动排序时被顺手记下来的系统文件夹名」，
 * 两者过去被同一句 `name !in systemBucketNames` 当成"空图集"恢复出来，
 * 再顶着伪造的 `Pictures/Tabula/` 路径躲过 r178 的"计数 0 就隐藏"，于是永久赖在图库里。
 */
class AlbumEmptyRecoveryPolicyTest {

    private fun meta(name: String, userCreated: Boolean = false) =
        AlbumManager.AlbumMetadata(name = name, isUserCreated = userCreated)

    @Test
    fun `消失的系统文件夹不恢复成空图集`() {
        val metadata = listOf(meta("Camera"), meta("camera"))
        val recovered = AlbumEmptyRecoveryPolicy.recoverable(metadata, setOf("Camera"))
        assertEquals(emptyList<String>(), recovered.map { it.name })
    }

    @Test
    fun `用户自建的空图集仍然恢复`() {
        val recovered = AlbumEmptyRecoveryPolicy.recoverable(listOf(meta("我的精选", userCreated = true)), setOf("Camera"))
        assertEquals(listOf("我的精选"), recovered.map { it.name })
    }

    @Test
    fun `当前还在 MediaStore 里的名字不需要恢复`() {
        val recovered = AlbumEmptyRecoveryPolicy.recoverable(listOf(meta("WeiXin", userCreated = true)), setOf("WeiXin"))
        assertEquals(emptyList<String>(), recovered.map { it.name })
    }

    @Test
    fun `老元数据没有来源字段时按系统 bucket 处理`() {
        assertEquals(false, AlbumManager.AlbumMetadata(name = "camera").isUserCreated)
    }
}
