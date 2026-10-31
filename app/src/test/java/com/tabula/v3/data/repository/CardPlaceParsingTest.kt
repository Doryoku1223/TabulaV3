package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 地点这一行的两条纯计算。
 *
 * 其中 `parseLocationMetadata` 原来写的正则是 `([+-]d+(?:.d+)?)…` —— 少了反斜杠，
 * 实际匹配的是字母 d，这一层从未生效过；这里的用例专门锁住"数字必须能匹配"。
 */
@RunWith(RobolectricTestRunner::class)
class CardPlaceParsingTest {

    @Test
    fun parsesTheLocationStringMediaMetadataRetrieverReturns() {
        assertEquals(
            30.7659 to 104.1342,
            CardPlaceResolver.parseLocationMetadata("+30.7659+104.1342/")
        )
    }

    @Test
    fun parsesNegativeHemispheres() {
        assertEquals(
            -33.8688 to 151.2093,
            CardPlaceResolver.parseLocationMetadata("-33.8688+151.2093/")
        )
    }

    @Test
    fun lettersNeverMatchAsNumbers() {
        assertNull("旧正则把 \\d 写成 d，会让这种串误判", CardPlaceResolver.parseLocationMetadata("d+30.7d+104.1"))
        assertNull(CardPlaceResolver.parseLocationMetadata("unknown"))
        assertNull(CardPlaceResolver.parseLocationMetadata(""))
    }

    @Test
    fun zeroAndOutOfRangeAreNotUsable() {
        assertNull("0,0 是'没有定位'的常见写法", CardPlaceResolver.parseLocationMetadata("+0.0000+0.0000/"))
        assertFalse(CardPlaceResolver.isUsable(91.0, 20.0))
        assertFalse(CardPlaceResolver.isUsable(20.0, 181.0))
        assertFalse(CardPlaceResolver.isUsable(0.0, 0.0))
        assertTrue(CardPlaceResolver.isUsable(30.27, 120.15))
    }
}
