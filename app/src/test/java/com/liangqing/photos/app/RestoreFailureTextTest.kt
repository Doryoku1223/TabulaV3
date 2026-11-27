package com.liangqing.photos.app

import com.tabula.v3.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: i18n-tail-3：文案迁进 `strings_i18n_tail2.xml` ⇒ 断言改成
 * 「资源键 + 读 XML 校验措辞」，原意保留：412 要说同名文件与只重试失败项、
 * 409/403/404 要各自给出可操作的下一步，认不出的错误原样透出。
 */
class RestoreFailureTextTest {

    /** 读取指定资源键的中文原文（避免断言里再抄一遍中文字面量）。 */
    private fun stringXml(name: String): String {
        val xml = File("src/main/res/values/strings_i18n_tail2.xml").readText()
        val match = Regex("<string name=\"$name\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)
        assertTrue("缺少资源键 $name", match != null)
        return match!!.groupValues[1]
    }

    @Test
    fun http412ExplainsTheExistingFileAndTheNextStep() {
        assertEquals(R.string.restore_fail_412, restoreFailureRes("HTTP 412 Precondition Failed"))

        val text = stringXml("restore_fail_412")
        assertTrue(text.contains("同名文件"))
        assertTrue(text.contains("只重试失败项"))
    }

    @Test
    fun otherFatalCodesGetActionableChineseText() {
        assertEquals(R.string.restore_fail_409, restoreFailureRes("MKCOL 409"))
        assertEquals(R.string.restore_fail_403, restoreFailureRes("HTTP 403"))
        assertEquals(R.string.restore_fail_404, restoreFailureRes("HTTP 404"))

        assertTrue(stringXml("restore_fail_409").contains("目录"))
        assertTrue(stringXml("restore_fail_403").contains("权限"))
        assertTrue(stringXml("restore_fail_404").contains("重扫"))
    }

    @Test
    fun unknownErrorIsPassedThroughUnchanged() {
        // null = 调用点原样透出服务器原文，不做翻译。
        assertNull(restoreFailureRes("empty reply"))
    }
}
