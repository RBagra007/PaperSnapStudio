package com.papersnap.studio.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.OutputStream

/**
 * Writes files directly into a persisted SAF directory tree URI without launching a picker,
 * shared by both foreground exports/backups and background scheduled auto-backups.
 */
object SafFolderWriter {

    fun hasWritePermission(context: Context, treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
    }

    fun writeStreamToTree(
        context: Context,
        treeUriString: String,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Result<Uri> = runCatching {
        val treeUri = Uri.parse(treeUriString)
        val resolver = context.contentResolver
        val hasPerm = resolver.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }
        check(hasPerm) { "Default backup folder permission expired" }

        val parentUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val docUri = DocumentsContract.createDocument(resolver, parentUri, mimeType, fileName)
            ?: error("Could not create $fileName in default folder")

        try {
            val stream = resolver.openOutputStream(docUri)
                ?: error("Could not open output stream for $fileName")
            stream.use(writer)
        } catch (err: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, docUri) }
            throw err
        }
        docUri
    }
}
