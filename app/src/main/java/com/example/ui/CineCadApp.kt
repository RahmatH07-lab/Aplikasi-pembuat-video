package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.remote.ThirdPartyRenderRepository
import com.example.data.repository.AiVideoDirectorRepository
import com.example.data.repository.VideoProjectRepository
import com.example.firebase.authStateFlow
import com.example.firebase.signOut
import com.example.media.Mp4VideoExportEngine
import com.example.ui.theme.CadCyan
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_STUDIO = "studio"
const val ROUTE_EDITOR = "editor"
const val ROUTE_LIBRARY = "library"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val Destinations = listOf(
    NavDestination(ROUTE_STUDIO, "Studio AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavDestination(ROUTE_EDITOR, "Editor", Icons.Rounded.Tune, Icons.Outlined.Tune),
    NavDestination(ROUTE_LIBRARY, "Cloud", Icons.Rounded.CloudQueue, Icons.Outlined.CloudQueue)
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            MainStudioScaffold(currentUserId = user.uid, user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainStudioScaffold(
    currentUserId: String,
    user: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = remember(currentUserId) {
            val app = context.applicationContext
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            StudioViewModel.provideFactory(
                projectRepository = VideoProjectRepository(db),
                aiDirector = AiVideoDirectorRepository(app),
                thirdPartyRender = ThirdPartyRenderRepository(),
                mp4Exporter = Mp4VideoExportEngine(app),
                currentUserId = currentUserId
            )
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(generationState) {
        if (generationState is GenerationUiState.Success) {
            snackbarHostState.showSnackbar((generationState as GenerationUiState.Success).message)
            viewModel.clearGenerationStatus()
        }
    }

    var showAccountDialog by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_STUDIO

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.cinecad_icon_fg),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "CineCAD AI",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAccountDialog = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Akun & Keluar",
                                tint = CadCyan
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_STUDIO
                    ) {
                        composable(ROUTE_STUDIO) {
                            StudioScreen(
                                generationState = generationState,
                                isThirdPartyKeyConfigured = viewModel.isThirdPartyKeyConfigured(),
                                onGenerateClick = { prompt, dim, style, engine, autoDur, autoMus, targetSec ->
                                    viewModel.generateVideoFromPrompt(
                                        prompt = prompt,
                                        dimension = dim,
                                        style = style,
                                        renderEngine = engine,
                                        autoDuration = autoDur,
                                        autoMusic = autoMus,
                                        targetDurationSec = targetSec,
                                        onNavigateToEditor = { navigateTo(ROUTE_EDITOR) }
                                    )
                                }
                            )
                        }

                        composable(ROUTE_EDITOR) {
                            EditorScreen(
                                project = activeProject,
                                exportState = exportState,
                                onAutoOptimizeDuration = { sec ->
                                    viewModel.autoOptimizeActiveProject(sec)
                                },
                                onSceneDurationChange = { idx, sec ->
                                    viewModel.updateSceneDuration(idx, sec)
                                },
                                onMusicSettingsChange = { trackId, vol, auto ->
                                    viewModel.updateMusicSettings(trackId, vol, auto)
                                },
                                onVisualControlsChange = { trans, cad, dim ->
                                    viewModel.updateVisualControls(trans, cad, dim)
                                },
                                onRegenerateScene = { idx ->
                                    viewModel.regenerateSceneFrame(idx)
                                },
                                onExportMp4 = {
                                    viewModel.exportCurrentProjectToMp4()
                                },
                                onSaveToGallery = {
                                    viewModel.saveToGallery()
                                },
                                onShareMp4 = {
                                    val shareIntent = viewModel.buildShareIntent()
                                    if (shareIntent != null) {
                                        context.startActivity(
                                            android.content.Intent.createChooser(shareIntent, "Bagikan Video CineCAD AI")
                                        )
                                    }
                                },
                                onNavigateToStudio = { navigateTo(ROUTE_STUDIO) }
                            )
                        }

                        composable(ROUTE_LIBRARY) {
                            LibraryScreen(
                                projectsState = projectsState,
                                onOpenProject = { proj ->
                                    viewModel.selectProject(proj)
                                    navigateTo(ROUTE_EDITOR)
                                },
                                onDeleteProject = { id ->
                                    viewModel.deleteProject(id)
                                },
                                onNavigateToStudio = { navigateTo(ROUTE_STUDIO) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("Akun Cloud Studio") },
            text = {
                Text(
                    "Masuk sebagai: ${user.displayName ?: user.email ?: user.uid}\n" +
                        "Semua proyek video & skenario AutoCAD Anda tersinkronisasi ke Cloud Firestore."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountDialog = false
                        signOut(credentialManager = credentialManager, scope = scope)
                    }
                ) {
                    Text("Keluar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}
