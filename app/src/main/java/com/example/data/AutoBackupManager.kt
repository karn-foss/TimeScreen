package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface AutoBackupResult {
    data class Success(val count: Int, val format: BackupFormat, val fileName: String) : AutoBackupResult
    data object NoFolder : AutoBackupResult
    data object Empty : AutoBackupResult
    data class Failure(val reason: String) : AutoBackupResult
}

/**
 * Writes a rolling JSON or CSV backup file into a user-selected SAF directory
 * using persisted tree URI permissions (zero broad storage permissions required).
 */
object AutoBackupManager {

    private const val FILE_PREFIX = "timecheck_autobackup"

    fun extractFolderLabel(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrNull()
            .orEmpty()
        if (docId.isBlank()) return "Backup Folder"
        val afterColon = docId.substringAfter(':', docId)
        val trimmed = afterColon.trimEnd('/')
        val segment = trimmed.substringAfterLast('/', trimmed)
        return when {
            segment.isBlank() || segment.equals("primary", ignoreCase = true) -> "Internal Storage"
            else -> segment.take(40)
        }
    }

    suspend fun runBackupToDirectory(
        context: Context,
        prefs: ReceiptPreferences,
        historyRepo: UsageHistoryRepository,
    ): AutoBackupResult = withContext(Dispatchers.IO) {
        val uriString = prefs.autoBackupTreeUri ?: return@withContext AutoBackupResult.NoFolder
        val treeUri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext AutoBackupResult.NoFolder

        val format = prefs.autoBackupFormat
        val fileName = "$FILE_PREFIX.${format.extension}"

        val entities = historyRepo.getAll()
        if (entities.isEmpty()) {
            return@withContext AutoBackupResult.Empty
        }

        val summaries = entities.map { entity ->
            LedgerDaySummary(
                dateKey = entity.dateKey,
                dateMillis = entity.dateMillis,
                checkNumber = entity.checkNumber,
                totalTimeMs = entity.totalTimeMs,
                itemCount = entity.itemCount,
                pickupCount = entity.pickupCount,
                topAppName = entity.topAppName,
            )
        }

        try {
            val targetDocUri = findOrCreateBackupFile(context, treeUri, fileName, format.mimeType)
                ?: return@withContext AutoBackupResult.Failure("Folder unavailable")

            val exportedCount = HistoryBackupManager.exportToUri(
                context = context,
                uri = targetDocUri,
                format = format,
                records = summaries,
                dailyBudgetMinutes = prefs.dailyBudgetMinutes,
            )
            AutoBackupResult.Success(
                count = exportedCount,
                format = format,
                fileName = fileName,
            )
        } catch (se: SecurityException) {
            AutoBackupResult.Failure("Permission revoked")
        } catch (t: Throwable) {
            AutoBackupResult.Failure(t.message?.take(48) ?: "Write error")
        }
    }

    private fun findOrCreateBackupFile(
        context: Context,
        treeUri: Uri,
        fileName: String,
        mimeType: String,
    ): Uri? {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        val existingDocId: String? = runCatching {
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                var found: String? = null
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (name == fileName && idIdx >= 0) {
                        found = cursor.getString(idIdx)
                        break
                    }
                }
                found
            }
        }.getOrNull()

        return if (existingDocId != null) {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, existingDocId)
        } else {
            DocumentsContract.createDocument(resolver, parentDocUri, mimeType, fileName)
        }
    }
}
