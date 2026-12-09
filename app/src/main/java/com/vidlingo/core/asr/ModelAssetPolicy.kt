package com.vidlingo.core.asr

import java.io.File

/** 模型资产是否需要落盘。纯文件判断，便于单测。 */
object ModelAssetPolicy {
    fun needsCopy(dir: File, names: List<String>): Boolean =
        names.any { name ->
            val target = File(dir, name)
            !target.exists() || target.length() <= 0L
        }
}
