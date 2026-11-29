package com.vidlingo.core.subtitle

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.util.Locale

/** 同目录候选字幕。 */
data class SubtitleCandidate(val uri: Uri, val displayName: String)

/**
 * 按文件名自动匹配同目录字幕。
 *
 * 仅使用 Android framework 的 DocumentsContract / ContentResolver 访问 SAF 文档，
 * 不接受文件系统绝对路径；任何异常都降级为空列表。
 */
object SubtitleAutoMatcher {

    /**
     * 视频去掉扩展名后，匹配 base.srt / base.zh.srt / base.en.srt / base.vtt / base.ass。
     * 大小写不敏感，要求文件名完全相等。
     */
    fun matchFileName(videoName: String, candidateName: String): Boolean {
        val base = videoName.trim().substringBeforeLast('.')
        if (base.isEmpty()) return false
        val candidate = candidateName.trim().lowercase(Locale.ROOT)
        val lowerBase = base.lowercase(Locale.ROOT)
        return listOf(
            "$lowerBase.srt",
            "$lowerBase.zh.srt",
            "$lowerBase.en.srt",
            "$lowerBase.vtt",
            "$lowerBase.ass",
        ).any { it == candidate }
    }

    /**
     * 尽力查找与视频同目录的字幕。best-effort：解析 documentId / parentDocumentId，
     * 查询父目录子文档并筛选文件名匹配项。任何异常均返回空列表。
     *
     * 注意：ContentResolver 查询是同步 I/O，调用方应放到非主线程（如 Dispatchers.IO）。
     */
    fun findSiblingSubtitles(
        context: Context,
        videoUri: Uri,
        videoDisplayName: String,
        treeUri: Uri? = null,
    ): List<SubtitleCandidate> {
        return try {
            // v2.5：优先用已授权的目录树查询兄弟文档；单文件授权不足以列目录。
            val baseUri = treeUri ?: videoUri
            val isTree = DocumentsContract.isTreeUri(baseUri)
            val documentId = DocumentsContract.getDocumentId(videoUri)
            val parentId = parentDocumentId(documentId)

            val childrenUri = if (isTree) {
                DocumentsContract.buildChildDocumentsUriUsingTree(baseUri, parentId)
            } else {
                DocumentsContract.buildChildDocumentsUri(baseUri.authority, parentId)
            }

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
            val cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: return emptyList()

            cursor.use { c ->
                val idIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val result = mutableListOf<SubtitleCandidate>()
                while (c.moveToNext()) {
                    if (nameIndex < 0 || idIndex < 0) break
                    val name = c.getString(nameIndex) ?: continue
                    if (!matchFileName(videoDisplayName, name)) continue
                    val childId = c.getString(idIndex) ?: continue
                    val childUri = if (isTree) {
                        DocumentsContract.buildDocumentUriUsingTree(baseUri, childId)
                    } else {
                        DocumentsContract.buildDocumentUri(baseUri.authority, childId)
                    }
                    result.add(SubtitleCandidate(childUri, name))
                }
                result
            }
        } catch (t: Throwable) {
            emptyList()
        }
    }

    /** 从 "<root>:<path>" 形式 documentId 推导父 documentId；无法推导时原样返回，交由上层降级。 */
    private fun parentDocumentId(documentId: String): String {
        val colon = documentId.indexOf(':')
        if (colon < 0) return documentId
        val root = documentId.substring(0, colon + 1)
        val path = documentId.substring(colon + 1)
        val slash = path.lastIndexOf('/')
        return if (slash >= 0) root + path.substring(0, slash) else root
    }
}
