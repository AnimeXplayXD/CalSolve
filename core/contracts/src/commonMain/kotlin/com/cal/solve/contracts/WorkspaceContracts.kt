package com.cal.solve.contracts

import kotlinx.serialization.Serializable

/**
 * Local offline Workspace / Notebook entities (backed by Room + app-private filesDir in Milestone 2).
 *
 * Privacy invariants enforced by schema:
 * - [privateImageRelativePath] points strictly inside app-private storage (never MediaStore/Gallery).
 * - There is intentionally NO audio file path field anywhere in this schema.
 *   Voice recordings remain RAM-only via [EphemeralAudioBuffer] and are wiped immediately after parsing.
 */
@Serializable
data class Notebook(
    val id: String,
    val title: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class NotebookEntry(
    val id: String,
    val notebookId: String,
    val mode: CalculatorMode,
    val inputSource: InputSource,
    val rawInputText: String,
    val canonicalLatex: String,
    val finalAnswerPlain: String,
    val finalAnswerLatex: String,
    val decimalApprox: String? = null,
    val serializedStepsJson: String,
    val requiresScientificToggle: Boolean = false,
    val requiresConverterToggle: Boolean = false,
    val inkStrokeMeshRelativePath: String? = null,
    val privateImageRelativePath: String? = null,
    val rateAsOfDate: String? = null,
    val createdAtEpochMs: Long,
)

interface NotebookRepository {
    suspend fun listNotebooks(): List<Notebook>
    suspend fun createNotebook(title: String): Notebook
    suspend fun listEntries(notebookId: String): List<NotebookEntry>
    suspend fun saveEntry(entry: NotebookEntry)
    suspend fun deleteEntry(entryId: String)
}
