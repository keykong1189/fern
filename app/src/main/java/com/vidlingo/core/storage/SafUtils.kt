package com.vidlingo.core.storage

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SafUtils {
    fun displayName(context: Context, uri: Uri): String {
        val fallback = uri.lastPathSegment ?: "untitled"
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull() ?: fallback
    }

    fun persistReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalArgumentException("Cannot read SAF URI: $uri")
    }

    /** OpenDocumentTree 选中的目录下创建 JSON 文件；不写视频文件。 */
    suspend fun writeTextToTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        text: String,
    ): String = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
        val created = DocumentsContract.createDocument(
            context.contentResolver,
            parent,
            "application/json",
            fileName,
        ) ?: throw IllegalArgumentException("Cannot create backup file in $treeUri")
        context.contentResolver.openOutputStream(created)?.bufferedWriter()?.use { it.write(text) }
            ?: throw IllegalArgumentException("Cannot write SAF URI: $created")
        created.toString()
    }

    fun isPersisted(context: Context, uri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
}
