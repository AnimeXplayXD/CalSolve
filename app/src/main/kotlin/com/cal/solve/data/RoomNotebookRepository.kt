package com.cal.solve.data

import android.content.Context
import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.Notebook
import com.cal.solve.contracts.NotebookEntry
import com.cal.solve.contracts.NotebookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID

class RoomNotebookRepository(
    private val context: Context,
    private val dao: CalSolveDao,
) : NotebookRepository {

    val defaultNotebookId: String = "default-history"

    fun observeAllEntries(): Flow<List<NotebookEntry>> =
        dao.observeAllEntries().map { rows -> rows.map { it.toDomain() } }

    suspend fun ensureDefaultNotebook() {
        val existing = dao.listNotebooks()
        if (existing.none { it.id == defaultNotebookId }) {
            val now = System.currentTimeMillis()
            dao.upsertNotebook(
                NotebookEntity(
                    id = defaultNotebookId,
                    title = "Workspace",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
            )
        }
    }

    override suspend fun listNotebooks(): List<Notebook> =
        dao.listNotebooks().map {
            Notebook(it.id, it.title, it.createdAtEpochMs, it.updatedAtEpochMs)
        }

    override suspend fun createNotebook(title: String): Notebook {
        val now = System.currentTimeMillis()
        val nb = Notebook(UUID.randomUUID().toString(), title, now, now)
        dao.upsertNotebook(NotebookEntity(nb.id, nb.title, nb.createdAtEpochMs, nb.updatedAtEpochMs))
        return nb
    }

    override suspend fun listEntries(notebookId: String): List<NotebookEntry> =
        dao.listEntries(notebookId).map { it.toDomain() }

    override suspend fun saveEntry(entry: NotebookEntry) {
        ensureDefaultNotebook()
        dao.upsertEntry(entry.toEntity())
    }

    override suspend fun deleteEntry(entryId: String) {
        val row = dao.getEntryById(entryId)
        row?.privateImageRelativePath?.let { rel ->
            File(context.filesDir, rel).delete()
        }
        row?.inkStrokeMeshRelativePath?.let { rel ->
            File(context.filesDir, rel).delete()
        }
        dao.deleteEntry(entryId)
    }

    suspend fun clearHistory() {
        File(context.filesDir, "notebooks").deleteRecursively()
        dao.clearAllEntries()
    }

    /**
     * Writes a cropped scan image strictly inside app-private internal storage
     * (invisible to Gallery / Google Photos / MediaStore).
     */
    fun savePrivateImage(notebookId: String, entryId: String, bytes: ByteArray, ext: String = "webp"): String {
        val dir = File(context.filesDir, "notebooks/$notebookId").apply { mkdirs() }
        val file = File(dir, "$entryId.$ext")
        file.writeBytes(bytes)
        return "notebooks/$notebookId/$entryId.$ext"
    }

    private fun NotebookEntryEntity.toDomain(): NotebookEntry = NotebookEntry(
        id = id,
        notebookId = notebookId,
        mode = runCatching { CalculatorMode.valueOf(mode) }.getOrDefault(CalculatorMode.SIMPLE),
        inputSource = runCatching { InputSource.valueOf(inputSource) }.getOrDefault(InputSource.KEYPAD),
        rawInputText = rawInputText,
        canonicalLatex = canonicalLatex,
        finalAnswerPlain = finalAnswerPlain,
        finalAnswerLatex = finalAnswerLatex,
        decimalApprox = decimalApprox,
        serializedStepsJson = serializedStepsJson,
        requiresScientificToggle = requiresScientificToggle,
        requiresConverterToggle = requiresConverterToggle,
        inkStrokeMeshRelativePath = inkStrokeMeshRelativePath,
        privateImageRelativePath = privateImageRelativePath,
        rateAsOfDate = rateAsOfDate,
        createdAtEpochMs = createdAtEpochMs,
    )

    private fun NotebookEntry.toEntity(): NotebookEntryEntity = NotebookEntryEntity(
        id = id,
        notebookId = notebookId,
        mode = mode.name,
        inputSource = inputSource.name,
        rawInputText = rawInputText,
        canonicalLatex = canonicalLatex,
        finalAnswerPlain = finalAnswerPlain,
        finalAnswerLatex = finalAnswerLatex,
        decimalApprox = decimalApprox,
        serializedStepsJson = serializedStepsJson,
        requiresScientificToggle = requiresScientificToggle,
        requiresConverterToggle = requiresConverterToggle,
        inkStrokeMeshRelativePath = inkStrokeMeshRelativePath,
        privateImageRelativePath = privateImageRelativePath,
        rateAsOfDate = rateAsOfDate,
        createdAtEpochMs = createdAtEpochMs,
    )
}
