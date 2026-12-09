package com.vidlingo.core.storage

import java.io.Closeable

/** SAF 读授权探测：异常必须上报调用方，不能再静默当成“有效”。 */
internal object MediaUriAccess {
    fun isInvalid(
        uri: String,
        open: (String) -> Closeable?,
        onError: (String, Throwable) -> Unit,
    ): Boolean = runCatching {
        open(uri)?.use { false } ?: true
    }.getOrElse { error ->
        onError(uri, error)
        true
    }
}
