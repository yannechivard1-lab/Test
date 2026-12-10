package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.AppDatabase
import com.example.data.local.StudySheetDao
import com.example.data.local.StudySheetEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fiche_cahier_prefs")

class StudySheetRepository(
    private val dao: StudySheetDao,
    private val context: Context
) {
    constructor(context: Context) : this(
        dao = AppDatabase.getInstance(context).studySheetDao(),
        context = context.applicationContext
    )

    private val preferredGradeKey = stringPreferencesKey("preferred_grade")

    fun observeSheets(): Flow<List<StudySheet>> =
        dao.observeAllSheets().map { entities ->
            entities.map { it.toDomain() }
        }

    fun observePreferredGrade(): Flow<String?> =
        context.dataStore.data.map { prefs -> prefs[preferredGradeKey] }

    suspend fun savePreferredGrade(gradeLabel: String): Result<Unit> {
        return try {
            val cleanGrade = gradeLabel.trim().take(50)
            require(cleanGrade.isNotEmpty()) { "La classe ne peut pas être vide." }
            context.dataStore.edit { prefs ->
                prefs[preferredGradeKey] = cleanGrade
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveSheet(sheet: StudySheet): Result<String> {
        return try {
            val sheetId = sheet.id.ifBlank { UUID.randomUUID().toString() }
            val now = System.currentTimeMillis()
            val normalized = sheet.copy(
                id = sheetId,
                title = sheet.title.trim().ifBlank { "Fiche de cours" }.take(200),
                createdAtMillis = if (sheet.createdAtMillis > 0L) sheet.createdAtMillis else now,
                updatedAtMillis = now
            )
            dao.insertSheet(StudySheetEntity.fromDomain(normalized))
            Result.success(sheetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateSheetContent(
        sheetId: String,
        title: String,
        curriculumNote: String,
        lessonSummary: String
    ): Result<Unit> {
        return try {
            require(sheetId.isNotBlank()) { "ID de fiche invalide." }
            dao.updateSheetContent(
                id = sheetId,
                title = title.trim().ifBlank { "Fiche de cours" }.take(200),
                curriculumNote = curriculumNote.trim().take(2000),
                lessonSummary = lessonSummary.trim().take(12000),
                updatedAtMillis = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSheet(sheetId: String): Result<Unit> {
        return try {
            require(sheetId.isNotBlank()) { "ID de fiche invalide." }
            dao.deleteSheetById(sheetId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
