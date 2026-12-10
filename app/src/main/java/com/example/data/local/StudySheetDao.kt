package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySheetDao {
    @Query("SELECT * FROM study_sheets ORDER BY createdAtMillis DESC")
    fun observeAllSheets(): Flow<List<StudySheetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSheet(sheet: StudySheetEntity)

    @Query(
        "UPDATE study_sheets SET title = :title, curriculumNote = :curriculumNote, lessonSummary = :lessonSummary, updatedAtMillis = :updatedAtMillis WHERE id = :id"
    )
    suspend fun updateSheetContent(
        id: String,
        title: String,
        curriculumNote: String,
        lessonSummary: String,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM study_sheets WHERE id = :id")
    suspend fun deleteSheetById(id: String)
}
