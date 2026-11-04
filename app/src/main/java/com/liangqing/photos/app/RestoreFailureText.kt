package com.liangqing.photos.app

/**
 * 放回失败的原因要能自助处理，不能只把 "HTTP 412" 原样甩给用户。
 *
 * `WebDavNasClient.move` 带 `Overwrite: F`：目标位置已有同名文件时服务器回 412，
 * 重试多少次都一样。文案必须说清"为什么"和"下一步"，否则用户只能反复点「还原」。
 */
fun restoreFailureText(error: String): String = when {
    error.contains("412") ->
        "原位置已经有同名文件，为不覆盖它，这次没有搬回去（WebDAV 返回 412）。" +
            "请先到备份目录处理同名文件，再用下面的「只重试失败项」。"
    error.contains("409") -> "目标目录不存在且没能自动新建（409）。确认备份根还在，再只重试失败项。"
    error.contains("403") -> "账号没有写入权限（403）。到「同步设置」核对账号与共享路径。"
    error.contains("404") -> "这个文件已不在隔离区（404），可能刚被别处移走；重扫一次隔离区即可。"
    else -> error
}
