package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiSheetGenerator
import com.example.data.GradeLevel
import com.example.data.SheetType
import com.example.data.StudySheet
import com.example.data.StudySheetRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(val statusLabel: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

enum class MainTab {
    CREATE,
    LIBRARY
}

class StudySheetViewModel(
    private val repository: StudySheetRepository,
    private val generator: GeminiSheetGenerator
) : ViewModel() {

    val sheetsState: StateFlow<UiState<List<StudySheet>>> = repository.observeSheets()
        .map<List<StudySheet>, UiState<List<StudySheet>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing study sheets", error)
            emit(UiState.Error(error.message ?: "Impossible de charger vos fiches."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedTab = MutableStateFlow(MainTab.CREATE)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedPhotoUris = MutableStateFlow<List<Uri>>(emptyList())
    val selectedPhotoUris: StateFlow<List<Uri>> = _selectedPhotoUris.asStateFlow()

    private val _selectedGrade = MutableStateFlow(GradeLevel.QUATRIEME)
    val selectedGrade: StateFlow<GradeLevel> = _selectedGrade.asStateFlow()

    private val _selectedSheetType = MutableStateFlow(SheetType.REVISION)
    val selectedSheetType: StateFlow<SheetType> = _selectedSheetType.asStateFlow()

    private val _subjectHint = MutableStateFlow("")
    val subjectHint: StateFlow<String> = _subjectHint.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _activeSheet = MutableStateFlow<StudySheet?>(null)
    val activeSheet: StateFlow<StudySheet?> = _activeSheet.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private var hasUserChangedGrade = false

    init {
        viewModelScope.launch {
            repository.observePreferredGrade()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing preferred grade", error)
                }
                .collect { savedGrade ->
                    if (!hasUserChangedGrade && !savedGrade.isNullOrBlank()) {
                        _selectedGrade.value = GradeLevel.fromLabel(savedGrade)
                    }
                }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val merged = (_selectedPhotoUris.value + uris).distinct().take(12)
        _selectedPhotoUris.value = merged
    }

    fun removePhoto(uri: Uri) {
        _selectedPhotoUris.value = _selectedPhotoUris.value.filterNot { it == uri }
    }

    fun clearPhotos() {
        _selectedPhotoUris.value = emptyList()
    }

    fun selectGrade(grade: GradeLevel) {
        hasUserChangedGrade = true
        _selectedGrade.value = grade
        viewModelScope.launch {
            repository.savePreferredGrade(grade.labelFr)
        }
    }

    fun selectSheetType(type: SheetType) {
        _selectedSheetType.value = type
    }

    fun updateSubjectHint(hint: String) {
        _subjectHint.value = hint.take(80)
    }

    fun clearGenerationError() {
        if (_generationState.value is GenerationUiState.Error) {
            _generationState.value = GenerationUiState.Idle
        }
    }

    fun consumeActionMessage() {
        _actionMessage.value = null
    }

    fun openSheet(sheet: StudySheet) {
        _activeSheet.value = sheet
    }

    fun closeActiveSheet() {
        _activeSheet.value = null
    }

    fun generateStudySheet(context: Context) {
        val photos = _selectedPhotoUris.value
        if (photos.isEmpty()) {
            _generationState.value = GenerationUiState.Error(
                "Ajoutez au moins une photo (appareil photo ou galerie) avant de générer."
            )
            return
        }
        if (_generationState.value is GenerationUiState.Loading) return

        val grade = _selectedGrade.value
        val type = _selectedSheetType.value
        val hint = _subjectHint.value

        viewModelScope.launch {
            _generationState.value = GenerationUiState.Loading(
                "Analyse des ${photos.size} photo(s) selon le programme de ${grade.labelFr}..."
            )
            try {
                val generated = generator.generateStudySheet(
                    context = context.applicationContext,
                    photoUris = photos,
                    gradeLevel = grade,
                    sheetType = type,
                    subjectHint = hint
                )
                val saveResult = repository.saveSheet(generated)
                val finalSheet = saveResult.fold(
                    onSuccess = { docId -> generated.copy(id = docId) },
                    onFailure = { error ->
                        _actionMessage.value = "Fiche générée, mais sauvegarde locale impossible : ${error.localizedMessage ?: "erreur"}"
                        generated
                    }
                )
                _generationState.value = GenerationUiState.Idle
                _activeSheet.value = finalSheet
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Study sheet generation timed out", e)
                _generationState.value = GenerationUiState.Error(
                    "La génération a pris trop de temps. Réessayez avec des photos plus nettes ou moins nombreuses."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study sheet generation failed", e)
                _generationState.value = GenerationUiState.Error(
                    e.localizedMessage ?: "Impossible de générer la fiche."
                )
            }
        }
    }

    fun updateActiveSheet(title: String, curriculumNote: String, lessonSummary: String) {
        val current = _activeSheet.value ?: return
        val updatedLocal = current.copy(
            title = title.trim().ifBlank { current.title }.take(200),
            curriculumNote = curriculumNote.trim().take(2000),
            lessonSummary = lessonSummary.trim().take(12000)
        )
        _activeSheet.value = updatedLocal
        if (current.id.isBlank()) return
        viewModelScope.launch {
            repository.updateSheetContent(
                sheetId = current.id,
                title = updatedLocal.title,
                curriculumNote = updatedLocal.curriculumNote,
                lessonSummary = updatedLocal.lessonSummary
            ).fold(
                onSuccess = { _actionMessage.value = "Modifications enregistrées." },
                onFailure = { err -> _actionMessage.value = err.localizedMessage ?: "Erreur lors de la mise à jour." }
            )
        }
    }

    fun deleteSheet(sheet: StudySheet) {
        if (sheet.id.isBlank()) return
        viewModelScope.launch {
            repository.deleteSheet(sheet.id).fold(
                onSuccess = {
                    if (_activeSheet.value?.id == sheet.id) {
                        _activeSheet.value = null
                    }
                    _actionMessage.value = "Fiche supprimée."
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Suppression impossible."
                }
            )
        }
    }

    private companion object {
        const val TAG = "StudySheetVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
