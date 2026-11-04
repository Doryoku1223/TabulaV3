package com.liangqing.photos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreFailureTextTest {

    @Test
    fun http412ExplainsTheExistingFileAndTheNextStep() {
        val text = restoreFailureText("HTTP 412 Precondition Failed")

        assertTrue(text.contains("同名文件"))
        assertTrue(text.contains("只重试失败项"))
    }

    @Test
    fun otherFatalCodesGetActionableChineseText() {
        assertTrue(restoreFailureText("MKCOL 409").contains("目录"))
        assertTrue(restoreFailureText("HTTP 403").contains("权限"))
        assertTrue(restoreFailureText("HTTP 404").contains("重扫"))
    }

    @Test
    fun unknownErrorIsPassedThroughUnchanged() {
        assertEquals("empty reply", restoreFailureText("empty reply"))
    }
}
