package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseCategory
import com.example.data.ExerciseItem
import com.example.data.PdfSheetExporter
import com.example.data.StudySheet
import com.example.data.VisualAid
import com.example.data.VisualAidKind

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SheetDetailScreen(
    sheet: StudySheet,
    onBack: () -> Unit,
    onSaveEdit: (title: String, curriculumNote: String, lessonSummary: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showBlankAnswers by remember { mutableStateOf(false) }
    var showVisualHint by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    val expandedCorrections = remember(sheet.id) { mutableStateMapOf<Int, Boolean>() }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with Back, Edit, PDF & Print
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.height(44.dp).testTag("sheet_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Retour"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retour")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("sheet_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Modifier la fiche"
                        )
                    }
                    IconButton(
                        onClick = { PdfSheetExporter.printSheet(context, sheet) },
                        modifier = Modifier.testTag("sheet_print_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "Imprimer la fiche"
                        )
                    }
                    Button(
                        onClick = { PdfSheetExporter.sharePdf(context, sheet) },
                        modifier = Modifier.height(44.dp).testTag("sheet_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF")
                    }
                }
            }

            // Editorial Header Sheet Banner
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeaderChip(sheet.resolvedSheetType().titleFr)
                        HeaderChip("Classe : ${sheet.gradeLevel}")
                        HeaderChip(sheet.subject)
                        HeaderChip("${sheet.estimatedPages} page(s) max")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = sheet.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    if (sheet.curriculumNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sheet.curriculumNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }

            // Missing Elements Automatically Added
            if (sheet.missingElements.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Éléments manquants ajoutés (programme officiel)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        sheet.missingElements.forEach { item ->
                            Text(
                                text = "• $item",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Vocabulary & Definitions
            if (sheet.vocabulary.isNotEmpty()) {
                SheetSectionCard(title = "Vocabulaire & Définitions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        sheet.vocabulary.forEachIndexed { index, item ->
                            Column {
                                Text(
                                    text = item.term,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.definition,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (index < sheet.vocabulary.lastIndex) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }
                }
            }

            // Lesson & Trace écrite
            if (sheet.lessonSummary.isNotBlank()) {
                SheetSectionCard(title = "Leçon & Trace écrite à retenir") {
                    Text(
                        text = sheet.lessonSummary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Fill-in-the-blank trace écrite
            if (sheet.fillInBlanks.isNotEmpty()) {
                SheetSectionCard(
                    title = "Trace écrite à trous",
                    trailingAction = {
                        TextButton(
                            onClick = { showBlankAnswers = !showBlankAnswers },
                            modifier = Modifier.testTag("toggle_blanks_answers_button")
                        ) {
                            Icon(
                                imageVector = if (showBlankAnswers) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showBlankAnswers) "Masquer" else "Réponses")
                        }
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        sheet.fillInBlanks.forEachIndexed { idx, blank ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${idx + 1}. ${blank.textWithBlanks}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    AnimatedVisibility(visible = showBlankAnswers && blank.answerKey.isNotBlank()) {
                                        Text(
                                            text = "Réponse : ${blank.answerKey}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Visual Aid (Schéma à compléter, Fond de carte, ou Analyse de document)
            val visual = sheet.visualAid
            if (visual.resolvedKind() != VisualAidKind.NONE &&
                (visual.title.isNotBlank() || visual.instructions.isNotBlank() || visual.documentText.isNotBlank())
            ) {
                VisualAidCard(
                    visualAid = visual,
                    showHint = showVisualHint,
                    onToggleHint = { showVisualHint = !showVisualHint }
                )
            }

            // Exercises (Similar & Complementary)
            if (sheet.exercises.isNotEmpty()) {
                val similar = sheet.exercises.filter { it.resolvedCategory() == ExerciseCategory.SIMILAR }
                val complementary = sheet.exercises.filter { it.resolvedCategory() == ExerciseCategory.COMPLEMENTARY }

                if (similar.isNotEmpty()) {
                    SheetSectionCard(title = "Exercices similaires (${similar.size})") {
                        ExerciseListBlock(
                            exercises = similar,
                            indexOffset = 0,
                            expandedMap = expandedCorrections
                        )
                    }
                }
                if (complementary.isNotEmpty()) {
                    SheetSectionCard(title = "Exercices complémentaires (${complementary.size})") {
                        ExerciseListBlock(
                            exercises = complementary,
                            indexOffset = 100,
                            expandedMap = expandedCorrections
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (showEditDialog) {
        EditSheetDialog(
            sheet = sheet,
            onDismiss = { showEditDialog = false },
            onConfirm = { newTitle, newNote, newSummary ->
                onSaveEdit(newTitle, newNote, newSummary)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun HeaderChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SheetSectionCard(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                trailingAction?.invoke()
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualAidCard(
    visualAid: VisualAid,
    showHint: Boolean,
    onToggleHint: () -> Unit
) {
    val kind = visualAid.resolvedKind()
    val icon = when (kind) {
        VisualAidKind.MAP -> Icons.Rounded.Map
        VisualAidKind.DOCUMENT -> Icons.Rounded.Description
        else -> Icons.Rounded.AccountTree
    }

    SheetSectionCard(
        title = kind.labelFr,
        trailingAction = {
            if (visualAid.correctionHint.isNotBlank()) {
                TextButton(onClick = onToggleHint) {
                    Text(if (showHint) "Masquer repères" else "Corrigé")
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = visualAid.title.ifBlank { kind.labelFr },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (visualAid.instructions.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = visualAid.instructions,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (visualAid.documentText.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = visualAid.documentText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (kind == VisualAidKind.DOCUMENT) FontStyle.Italic else FontStyle.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (kind == VisualAidKind.MAP || kind == VisualAidKind.SCHEMA) {
            Spacer(modifier = Modifier.height(10.dp))
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            val accentColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 28.dp.toPx()
                    var x = step
                    while (x < size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                    drawRect(
                        color = accentColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }
                Text(
                    text = if (kind == VisualAidKind.MAP) {
                        "Zone fond de carte (imprimable en PDF A4)"
                    } else {
                        "Zone schéma à compléter (imprimable en PDF A4)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        if (visualAid.labelsToPlace.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (kind == VisualAidKind.DOCUMENT) "Questions d'analyse :" else "Étiquettes / repères à placer :",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (kind == VisualAidKind.DOCUMENT) {
                visualAid.labelsToPlace.forEachIndexed { idx, q ->
                    Text(
                        text = "${idx + 1}. $q",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visualAid.labelsToPlace.forEach { label ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showHint && visualAid.correctionHint.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Text(
                    text = "Corrigé / Repères : ${visualAid.correctionHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun ExerciseListBlock(
    exercises: List<ExerciseItem>,
    indexOffset: Int,
    expandedMap: MutableMap<Int, Boolean>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        exercises.forEachIndexed { idx, exercise ->
            val key = indexOffset + idx
            val expanded = expandedMap[key] == true
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = exercise.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = exercise.prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (exercise.correction.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { expandedMap[key] = !expanded },
                            modifier = Modifier.testTag("toggle_correction_$key")
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (expanded) "Masquer le corrigé" else "Voir le corrigé")
                        }
                        AnimatedVisibility(visible = expanded) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = exercise.correction,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditSheetDialog(
    sheet: StudySheet,
    onDismiss: () -> Unit,
    onConfirm: (title: String, curriculumNote: String, lessonSummary: String) -> Unit
) {
    var title by remember { mutableStateOf(sheet.title) }
    var curriculumNote by remember { mutableStateOf(sheet.curriculumNote) }
    var lessonSummary by remember { mutableStateOf(sheet.lessonSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier la fiche") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(200) },
                    label = { Text("Titre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = curriculumNote,
                    onValueChange = { curriculumNote = it.take(2000) },
                    label = { Text("Note de programme") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lessonSummary,
                    onValueChange = { lessonSummary = it.take(12000) },
                    label = { Text("Leçon & Trace écrite") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, curriculumNote, lessonSummary) }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
