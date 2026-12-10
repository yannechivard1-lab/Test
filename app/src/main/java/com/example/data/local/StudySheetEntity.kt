package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.BlankSentence
import com.example.data.ExerciseCategory
import com.example.data.ExerciseItem
import com.example.data.StudySheet
import com.example.data.VisualAid
import com.example.data.VisualAidKind
import com.example.data.VocabItem
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "study_sheets")
data class StudySheetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val sheetType: String,
    val gradeLevel: String,
    val subject: String,
    val curriculumNote: String,
    val estimatedPages: Long,
    val photoCount: Long,
    val missingElementsJson: String,
    val vocabularyJson: String,
    val fillInBlanksJson: String,
    val visualAidJson: String,
    val lessonSummary: String,
    val exercisesJson: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): StudySheet = StudySheet(
        id = id,
        title = title,
        sheetType = sheetType,
        gradeLevel = gradeLevel,
        subject = subject,
        curriculumNote = curriculumNote,
        estimatedPages = estimatedPages,
        photoCount = photoCount,
        missingElements = decodeStringList(missingElementsJson),
        vocabulary = decodeVocabulary(vocabularyJson),
        fillInBlanks = decodeBlanks(fillInBlanksJson),
        visualAid = decodeVisualAid(visualAidJson),
        lessonSummary = lessonSummary,
        exercises = decodeExercises(exercisesJson),
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(sheet: StudySheet): StudySheetEntity = StudySheetEntity(
            id = sheet.id,
            title = sheet.title,
            sheetType = sheet.resolvedSheetType().storageValue,
            gradeLevel = sheet.gradeLevel,
            subject = sheet.subject,
            curriculumNote = sheet.curriculumNote,
            estimatedPages = sheet.estimatedPages,
            photoCount = sheet.photoCount,
            missingElementsJson = JSONArray(sheet.missingElements).toString(),
            vocabularyJson = JSONArray().apply {
                sheet.vocabulary.forEach { item ->
                    put(
                        JSONObject().apply {
                            put("term", item.term)
                            put("definition", item.definition)
                        }
                    )
                }
            }.toString(),
            fillInBlanksJson = JSONArray().apply {
                sheet.fillInBlanks.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("textWithBlanks", b.textWithBlanks)
                            put("answerKey", b.answerKey)
                        }
                    )
                }
            }.toString(),
            visualAidJson = JSONObject().apply {
                put("kind", sheet.visualAid.resolvedKind().storageValue)
                put("title", sheet.visualAid.title)
                put("instructions", sheet.visualAid.instructions)
                put("documentText", sheet.visualAid.documentText)
                put("labelsToPlace", JSONArray(sheet.visualAid.labelsToPlace))
                put("correctionHint", sheet.visualAid.correctionHint)
            }.toString(),
            lessonSummary = sheet.lessonSummary,
            exercisesJson = JSONArray().apply {
                sheet.exercises.forEach { ex ->
                    put(
                        JSONObject().apply {
                            put("category", ex.resolvedCategory().storageValue)
                            put("title", ex.title)
                            put("prompt", ex.prompt)
                            put("correction", ex.correction)
                        }
                    )
                }
            }.toString(),
            createdAtMillis = sheet.createdAtMillis,
            updatedAtMillis = sheet.updatedAtMillis
        )

        private fun decodeStringList(raw: String): List<String> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun decodeVocabulary(raw: String): List<VocabItem> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    VocabItem(
                        term = obj.optString("term"),
                        definition = obj.optString("definition")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun decodeBlanks(raw: String): List<BlankSentence> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    BlankSentence(
                        textWithBlanks = obj.optString("textWithBlanks"),
                        answerKey = obj.optString("answerKey")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun decodeVisualAid(raw: String): VisualAid {
            return try {
                val obj = JSONObject(raw)
                val labelsArr = obj.optJSONArray("labelsToPlace") ?: JSONArray()
                val labels = (0 until labelsArr.length()).mapNotNull {
                    labelsArr.optString(it).takeIf { s -> s.isNotBlank() }
                }
                VisualAid(
                    kind = VisualAidKind.fromRaw(obj.optString("kind")).storageValue,
                    title = obj.optString("title"),
                    instructions = obj.optString("instructions"),
                    documentText = obj.optString("documentText"),
                    labelsToPlace = labels,
                    correctionHint = obj.optString("correctionHint")
                )
            } catch (_: Exception) {
                VisualAid()
            }
        }

        private fun decodeExercises(raw: String): List<ExerciseItem> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    ExerciseItem(
                        category = ExerciseCategory.fromRaw(obj.optString("category")).storageValue,
                        title = obj.optString("title"),
                        prompt = obj.optString("prompt"),
                        correction = obj.optString("correction")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
