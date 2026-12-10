package com.example.data

import java.util.UUID

enum class SheetType(
    val storageValue: String,
    val titleFr: String,
    val subtitleFr: String,
    val shortBadge: String
) {
    REVISION(
        storageValue = "REVISION",
        titleFr = "Fiche de révision",
        subtitleFr = "Vocabulaire, définitions, trace écrite à trous, schéma ou carte à compléter",
        shortBadge = "Révision"
    ),
    EXERCICES(
        storageValue = "EXERCICES",
        titleFr = "Fiche pour s'exercer",
        subtitleFr = "2-3 exercices similaires + 2 complémentaires, fond de carte, schéma ou analyse de doc",
        shortBadge = "Exercices"
    ),
    DEVOIR(
        storageValue = "DEVOIR",
        titleFr = "Préparation de devoir",
        subtitleFr = "Vocabulaire important, définitions, leçon complète et trace écrite à retenir",
        shortBadge = "Devoir"
    );

    companion object {
        fun fromRaw(raw: String?): SheetType =
            entries.firstOrNull { it.storageValue == raw || it.name == raw } ?: REVISION
    }
}

enum class VisualAidKind(val storageValue: String, val labelFr: String) {
    NONE("NONE", "Aucun support visuel"),
    SCHEMA("SCHEMA", "Schéma à compléter"),
    MAP("MAP", "Fond de carte à compléter"),
    DOCUMENT("DOCUMENT", "Analyse de document");

    companion object {
        fun fromRaw(raw: String?): VisualAidKind =
            entries.firstOrNull { it.storageValue == raw || it.name == raw } ?: NONE
    }
}

enum class ExerciseCategory(val storageValue: String, val labelFr: String) {
    SIMILAR("SIMILAR", "Exercice similaire"),
    COMPLEMENTARY("COMPLEMENTARY", "Exercice complémentaire");

    companion object {
        fun fromRaw(raw: String?): ExerciseCategory =
            entries.firstOrNull { it.storageValue == raw || it.name == raw } ?: SIMILAR
    }
}

enum class SchoolCycle(val labelFr: String) {
    PRIMAIRE("Primaire"),
    COLLEGE("Collège"),
    LYCEE("Lycée")
}

enum class GradeLevel(val labelFr: String, val cycle: SchoolCycle, val programContext: String) {
    CP("CP", SchoolCycle.PRIMAIRE, "Cycle 2 (apprentissage fondamentaux, lecture, calcul)"),
    CE1("CE1", SchoolCycle.PRIMAIRE, "Cycle 2 (consolidation lecture, grammaire, nombres)"),
    CE2("CE2", SchoolCycle.PRIMAIRE, "Cycle 2 (fin de cycle 2, structuration des bases)"),
    CM1("CM1", SchoolCycle.PRIMAIRE, "Cycle 3 (consolidation français, maths, histoire-géo, sciences)"),
    CM2("CM2", SchoolCycle.PRIMAIRE, "Cycle 3 (préparation à l'entrée en 6e)"),
    SIXIEME("6e", SchoolCycle.COLLEGE, "Cycle 3 (fin de cycle 3, méthodologie collège)"),
    CINQUIEME("5e", SchoolCycle.COLLEGE, "Cycle 4 (début cycle 4, approfondissement disciplinaire)"),
    QUATRIEME("4e", SchoolCycle.COLLEGE, "Cycle 4 (milieu cycle 4, raisonnement et argumentation)"),
    TROISIEME("3e", SchoolCycle.COLLEGE, "Cycle 4 (préparation au Diplôme National du Brevet)"),
    SECONDE("Seconde", SchoolCycle.LYCEE, "Lycée général et technologique (tronc commun Seconde)"),
    PREMIERE("Première", SchoolCycle.LYCEE, "Cycle terminal Première (spécialités & tronc commun, bac de français)"),
    TERMINALE("Terminale", SchoolCycle.LYCEE, "Cycle terminal Terminale (préparation au Baccalauréat)");

    companion object {
        fun fromLabel(raw: String?): GradeLevel =
            entries.firstOrNull { it.labelFr.equals(raw, ignoreCase = true) || it.name == raw }
                ?: QUATRIEME
    }
}

data class VocabItem(
    val term: String = "",
    val definition: String = ""
)

data class BlankSentence(
    val textWithBlanks: String = "",
    val answerKey: String = ""
)

data class VisualAid(
    val kind: String = VisualAidKind.NONE.storageValue,
    val title: String = "",
    val instructions: String = "",
    val documentText: String = "",
    val labelsToPlace: List<String> = emptyList(),
    val correctionHint: String = ""
) {
    fun resolvedKind(): VisualAidKind = VisualAidKind.fromRaw(kind)
}

data class ExerciseItem(
    val category: String = ExerciseCategory.SIMILAR.storageValue,
    val title: String = "",
    val prompt: String = "",
    val correction: String = ""
) {
    fun resolvedCategory(): ExerciseCategory = ExerciseCategory.fromRaw(category)
}

data class StudySheet(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val sheetType: String = SheetType.REVISION.storageValue,
    val gradeLevel: String = GradeLevel.QUATRIEME.labelFr,
    val subject: String = "",
    val curriculumNote: String = "",
    val estimatedPages: Long = 1L,
    val photoCount: Long = 1L,
    val missingElements: List<String> = emptyList(),
    val vocabulary: List<VocabItem> = emptyList(),
    val fillInBlanks: List<BlankSentence> = emptyList(),
    val visualAid: VisualAid = VisualAid(),
    val lessonSummary: String = "",
    val exercises: List<ExerciseItem> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun resolvedSheetType(): SheetType = SheetType.fromRaw(sheetType)
}
