package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.appcheck.configureAppCheck
import com.example.data.GeminiSheetGenerator
import com.example.data.StudySheetRepository
import com.example.ui.CameraCaptureScreen
import com.example.ui.CreateSheetScreen
import com.example.ui.LibraryScreen
import com.example.ui.MainTab
import com.example.ui.SheetDetailScreen
import com.example.ui.StudySheetViewModel
import com.example.ui.createTempPhotoUri
import com.example.ui.theme.FicheCahierTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or Firebase AI operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FicheCahierTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: StudySheetViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                StudySheetViewModel(
                    repository = StudySheetRepository(app),
                    generator = GeminiSheetGenerator()
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedPhotos by viewModel.selectedPhotoUris.collectAsStateWithLifecycle()
    val selectedGrade by viewModel.selectedGrade.collectAsStateWithLifecycle()
    val selectedSheetType by viewModel.selectedSheetType.collectAsStateWithLifecycle()
    val subjectHint by viewModel.subjectHint.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val sheetsState by viewModel.sheetsState.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var isCameraOpen by rememberSaveable { mutableStateOf(false) }
    var pendingSystemCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val systemCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingSystemCameraUri
        if (success && uri != null) {
            viewModel.addPhotos(listOf(uri))
        }
        pendingSystemCameraUri = null
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeActionMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useNavRail && activeSheet == null && !isCameraOpen) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == MainTab.CREATE,
                                onClick = { viewModel.selectTab(MainTab.CREATE) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_create)) },
                                modifier = Modifier.testTag("nav_create_tab")
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.LIBRARY,
                                onClick = { viewModel.selectTab(MainTab.LIBRARY) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CollectionsBookmark,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_library)) },
                                modifier = Modifier.testTag("nav_library_tab")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail && activeSheet == null && !isCameraOpen) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            NavigationRailItem(
                                selected = selectedTab == MainTab.CREATE,
                                onClick = { viewModel.selectTab(MainTab.CREATE) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_create)) }
                            )
                            NavigationRailItem(
                                selected = selectedTab == MainTab.LIBRARY,
                                onClick = { viewModel.selectTab(MainTab.LIBRARY) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CollectionsBookmark,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_library)) }
                            )
                        }
                    }

                    val currentSheet = activeSheet
                    if (currentSheet != null) {
                        SheetDetailScreen(
                            sheet = currentSheet,
                            onBack = { viewModel.closeActiveSheet() },
                            onSaveEdit = { title, note, summary ->
                                viewModel.updateActiveSheet(title, note, summary)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        when (selectedTab) {
                            MainTab.CREATE -> CreateSheetScreen(
                                selectedPhotos = selectedPhotos,
                                selectedGrade = selectedGrade,
                                selectedSheetType = selectedSheetType,
                                subjectHint = subjectHint,
                                generationState = generationState,
                                onAddPhotos = viewModel::addPhotos,
                                onRemovePhoto = viewModel::removePhoto,
                                onClearPhotos = viewModel::clearPhotos,
                                onSelectGrade = viewModel::selectGrade,
                                onSelectSheetType = viewModel::selectSheetType,
                                onSubjectHintChange = viewModel::updateSubjectHint,
                                onOpenCamera = { isCameraOpen = true },
                                onGenerateClick = { viewModel.generateStudySheet(context) },
                                onDismissError = viewModel::clearGenerationError,
                                modifier = Modifier.weight(1f)
                            )
                            MainTab.LIBRARY -> LibraryScreen(
                                sheetsState = sheetsState,
                                onOpenSheet = viewModel::openSheet,
                                onDeleteSheet = viewModel::deleteSheet,
                                onGoToCreate = { viewModel.selectTab(MainTab.CREATE) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (isCameraOpen) {
            CameraCaptureScreen(
                onPhotoCaptured = { uri -> viewModel.addPhotos(listOf(uri)) },
                onLaunchSystemCameraFallback = {
                    isCameraOpen = false
                    val uri = createTempPhotoUri(context)
                    pendingSystemCameraUri = uri
                    try {
                        systemCameraLauncher.launch(uri)
                    } catch (_: Exception) {
                        pendingSystemCameraUri = null
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.error_no_camera_app)
                            )
                        }
                    }
                },
                onClose = { isCameraOpen = false }
            )
        }
    }
}
