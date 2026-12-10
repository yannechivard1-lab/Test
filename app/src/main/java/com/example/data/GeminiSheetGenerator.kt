package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "GeminiSheetGenerator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION_PX = 1280
private const val MAX_IMAGES_PER_REQUEST = 8

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiSheetGenerator {

    private val studySheetSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Titre court et clair de la fiche (max 100 caractères)"),
            "subject" to Schema.string(description = "Matière scolaire détectée (ex: Histoire-Géographie, Mathématiques, SVT, Français, Physique-Chimie, Anglais)"),
            "curriculumNote" to Schema.string(description = "Note brève expliquant l'adéquation avec le programme officiel en vigueur pour la classe demandée"),
            "estimatedPages" to Schema.integer(description = "Nombre de pages A4 estimé : 1 ou 2 maximum"),
            "missingElements" to Schema.array(
                items = Schema.string(),
                description = "Liste des éléments importants absents des photos (ex: trace écrite manquante, définitions oubliées, dates/formules du programme) ajoutés automatiquement"
            ),
            "vocabulary" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(description = "Mot-clé ou notion importante"),
                        "definition" to Schema.string(description = "Définition claire et adaptée au niveau de la classe")
                    )
                ),
                description = "Mots de vocabulaire clés et leurs définitions"
            ),
            "fillInBlanks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "textWithBlanks" to Schema.string(description = "Phrase de trace écrite avec des trous représentés par _____"),
                        "answerKey" to Schema.string(description = "Réponse(s) exacte(s) dans l'ordre séparées par des virgules")
                    )
                ),
                description = "Phrases de trace écrite à trous pour réviser (surtout pour la fiche de révision)"
            ),
            "visualAid" to Schema.obj(
                properties = mapOf(
                    "kind" to Schema.enumeration(
                        values = listOf("NONE", "SCHEMA", "MAP", "DOCUMENT"),
                        description = "Type de support visuel adapté à la matière : SCHEMA, MAP (fond de carte), DOCUMENT (analyse de document), ou NONE"
                    ),
                    "title" to Schema.string(description = "Titre du schéma, du fond de carte ou du document"),
                    "instructions" to Schema.string(description = "Consignes précises pour compléter le schéma / la carte ou analyser le document"),
                    "documentText" to Schema.string(description = "Texte du document source à analyser, ou description structurée des zones du schéma / fond de carte"),
                    "labelsToPlace" to Schema.array(
                        items = Schema.string(),
                        description = "Étiquettes/repères à placer sur la carte ou le schéma, ou questions guidées pour l'analyse de document"
                    ),
                    "correctionHint" to Schema.string(description = "Éléments de correction attendus pour le support visuel")
                ),
                description = "Support visuel pédagogique (schéma, fond de carte ou analyse de document)"
            ),
            "lessonSummary" to Schema.string(description = "Synthèse de leçon structurée et trace écrite complète à retenir, claire et concise pour tenir sur 1 à 2 pages max"),
            "exercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.enumeration(
                            values = listOf("SIMILAR", "COMPLEMENTARY"),
                            description = "SIMILAR pour les 2-3 exercices similaires à ceux du cahier, COMPLEMENTARY pour les 2 exercices complémentaires"
                        ),
                        "title" to Schema.string(description = "Titre court de l'exercice"),
                        "prompt" to Schema.string(description = "Énoncé complet et clair de l'exercice"),
                        "correction" to Schema.string(description = "Corrigé rédigé et expliqué étape par étape")
                    )
                ),
                description = "Exercices d'entraînement : 2 ou 3 SIMILAR + 2 COMPLEMENTARY pour la fiche d'exercices (vide ou 1-2 rappels rapides pour les autres types)"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = studySheetSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            Tu es un professeur certifié de l'Éducation nationale en France, expert en pédagogie et en création de fiches de travail synthétiques (1 à 2 pages A4 maximum).
            À partir des photos de cahier fournies (traces écrites, leçons, exercices manuscrits ou imprimés) et de la CLASSE demandée par l'élève :
            1. Adapte strictement le vocabulaire, la rigueur, les notions et les attendus au PROGRAMME OFFICIEL EN VIGUEUR pour cette classe en France.
            2. Vérifie attentivement ce qui manque dans les photos : s'il n'y a pas de trace écrite claire, pas de définitions, pas de dates/formules ou notions clés attendues dans cette classe, signale-le dans `missingElements` et ajoute ces éléments indispensables dans la fiche.
            3. Respecte impérativement un format synthétique tenant sur 1 à 2 pages A4 maximum (`estimatedPages` = 1 ou 2). Sois dense, structuré, lisible, sans remplissage inutile.
            4. Adapte la structure au type de fiche demandé :
               - REVISION : vocabulaire clé + définitions précises, trace écrite à trous (`_____`) avec réponses, un schéma ou fond de carte à compléter (`visualAid.kind` = "SCHEMA" ou "MAP") selon la matière, et l'essentiel de la leçon.
               - EXERCICES : 2 ou 3 exercices similaires à ceux visibles dans le cahier (`category` = "SIMILAR") + 2 exercices complémentaires progressifs (`category` = "COMPLEMENTARY") avec corrigés détaillés. De plus, selon la matière détectée, propose dans `visualAid` un fond de carte (`MAP` en Histoire-Géo/EMC), un schéma à compléter (`SCHEMA` en SVT/Physique-Chimie/Maths/Techno), ou une analyse de document (`DOCUMENT` avec extrait/données + questions en Français/Histoire/SES/Langues/Philo).
               - DEVOIR : vocabulaire important, définitions rigoureuses, leçon complète structurée et trace écrite à connaître par cœur pour le contrôle, avec conseils de méthode.
            Réponds uniquement en français, au format JSON strict conforme au schéma.
            """.trimIndent()
        )
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateStudySheet(
        context: Context,
        photoUris: List<Uri>,
        gradeLevel: GradeLevel,
        sheetType: SheetType,
        subjectHint: String
    ): StudySheet {
        require(photoUris.isNotEmpty()) { "Au moins une photo est requise." }
        val limitedUris = photoUris.take(MAX_IMAGES_PER_REQUEST)
        val bitmaps = withContext(Dispatchers.IO) {
            limitedUris.mapNotNull { uri -> loadScaledBitmap(context, uri) }
        }
        require(bitmaps.isNotEmpty()) { "Impossible de lire les photos sélectionnées." }

        val instructionText = buildString {
            appendLine("Classe de l'élève : ${gradeLevel.labelFr} (${gradeLevel.cycle.labelFr} — ${gradeLevel.programContext}).")
            appendLine("Type de fiche demandé : ${sheetType.titleFr} (${sheetType.storageValue}).")
            if (subjectHint.isNotBlank()) {
                appendLine("Précision matière indiquée par l'élève : ${subjectHint.trim()}.")
            }
            appendLine("Nombre de photos de cahier fournies : ${bitmaps.size}.")
            appendLine("Contrainte stricte : La fiche doit tenir sur 1 à 2 pages maximum (estimatedPages = 1 ou 2).")
            when (sheetType) {
                SheetType.REVISION -> appendLine(
                    "Génère une fiche de révision complète : vocabulaire, définitions, trace écrite à trous (fillInBlanks), schéma ou carte à compléter (visualAid), et rappels des éléments importants manquants."
                )
                SheetType.EXERCICES -> appendLine(
                    "Génère une fiche pour s'exercer : 2 ou 3 exercices similaires (category='SIMILAR') + 2 exercices complémentaires (category='COMPLEMENTARY'), et un support visuel adapté à la matière dans visualAid (MAP fond de carte, SCHEMA à compléter, ou DOCUMENT pour analyse de document)."
                )
                SheetType.DEVOIR -> appendLine(
                    "Génère une fiche pour préparer un devoir : vocabulaire important, définitions exactes, leçon complète et trace écrite structurée (lessonSummary), plus rappel des éléments manquants du programme."
                )
            }
        }

        val prompt = content {
            bitmaps.forEach { bitmap -> image(bitmap) }
            text(instructionText)
        }

        val jsonString = try {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Le modèle a retourné une réponse vide.")
        }

        return parseStudySheetJson(
            rawJson = jsonString,
            gradeLevel = gradeLevel,
            sheetType = sheetType,
            photoCount = limitedUris.size
        )
    }

    private fun parseStudySheetJson(
        rawJson: String,
        gradeLevel: GradeLevel,
        sheetType: SheetType,
        photoCount: Int
    ): StudySheet {
        val root = JSONObject(rawJson)
        val missing = root.optJSONArray("missingElements").toStringList()

        val vocabList = mutableListOf<VocabItem>()
        val vocabArr = root.optJSONArray("vocabulary") ?: JSONArray()
        for (i in 0 until vocabArr.length()) {
            val obj = vocabArr.optJSONObject(i) ?: continue
            val term = obj.optString("term").trim()
            val def = obj.optString("definition").trim()
            if (term.isNotEmpty() || def.isNotEmpty()) {
                vocabList.add(VocabItem(term = term, definition = def))
            }
        }

        val blanksList = mutableListOf<BlankSentence>()
        val blanksArr = root.optJSONArray("fillInBlanks") ?: JSONArray()
        for (i in 0 until blanksArr.length()) {
            val obj = blanksArr.optJSONObject(i) ?: continue
            val sentence = obj.optString("textWithBlanks").trim()
            val answer = obj.optString("answerKey").trim()
            if (sentence.isNotEmpty()) {
                blanksList.add(BlankSentence(textWithBlanks = sentence, answerKey = answer))
            }
        }

        val visualObj = root.optJSONObject("visualAid")
        val visualAid = if (visualObj != null) {
            VisualAid(
                kind = VisualAidKind.fromRaw(visualObj.optString("kind")).storageValue,
                title = visualObj.optString("title").trim(),
                instructions = visualObj.optString("instructions").trim(),
                documentText = visualObj.optString("documentText").trim(),
                labelsToPlace = visualObj.optJSONArray("labelsToPlace").toStringList(),
                correctionHint = visualObj.optString("correctionHint").trim()
            )
        } else {
            VisualAid()
        }

        val exercisesList = mutableListOf<ExerciseItem>()
        val exArr = root.optJSONArray("exercises") ?: JSONArray()
        for (i in 0 until exArr.length()) {
            val obj = exArr.optJSONObject(i) ?: continue
            val promptText = obj.optString("prompt").trim()
            if (promptText.isNotEmpty()) {
                exercisesList.add(
                    ExerciseItem(
                        category = ExerciseCategory.fromRaw(obj.optString("category")).storageValue,
                        title = obj.optString("title").trim().ifBlank { "Exercice ${i + 1}" },
                        prompt = promptText,
                        correction = obj.optString("correction").trim()
                    )
                )
            }
        }

        return StudySheet(
            title = root.optString("title").trim().ifBlank { "${sheetType.shortBadge} — ${gradeLevel.labelFr}" },
            sheetType = sheetType.storageValue,
            gradeLevel = gradeLevel.labelFr,
            subject = root.optString("subject").trim().ifBlank { "Matière générale" },
            curriculumNote = root.optString("curriculumNote").trim(),
            estimatedPages = root.optLong("estimatedPages", 1L).coerceIn(1L, 2L),
            photoCount = photoCount.toLong().coerceIn(1L, 30L),
            missingElements = missing,
            vocabulary = vocabList,
            fillInBlanks = blanksList,
            visualAid = visualAid,
            lessonSummary = root.optString("lessonSummary").trim(),
            exercises = exercisesList
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length())
            .mapNotNull { optString(it).trim().takeIf { s -> s.isNotEmpty() } }
    }

    private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > MAX_IMAGE_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            val largest = max(decoded.width, decoded.height)
            val scale = if (largest > MAX_IMAGE_DIMENSION_PX) {
                MAX_IMAGE_DIMENSION_PX.toFloat() / largest.toFloat()
            } else {
                1f
            }

            if (rotationDegrees == 0f && scale >= 0.99f) {
                decoded
            } else {
                val matrix = Matrix().apply {
                    if (scale < 0.99f) postScale(scale, scale)
                    if (rotationDegrees != 0f) postRotate(rotationDegrees)
                }
                val transformed = Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true
                )
                if (transformed !== decoded) {
                    decoded.recycle()
                }
                transformed
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode photo URI: $uri", e)
            null
        }
    }
}
