package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.editor.EditorScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ClipForgeTheme
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.ProjectsViewModel
import kotlinx.serialization.Serializable

@Serializable
object ProjectsRoute

@Serializable
data class EditorRoute(val projectId: String)

@Serializable
object SettingsRoute

@Serializable
object HelpRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ClipForgeTheme {
                val navController = rememberNavController()
                val projectsVm: ProjectsViewModel = viewModel()
                val projects by projectsVm.projects.collectAsStateWithLifecycle()
                val settings by projectsVm.settings.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = ProjectsRoute
                ) {
                    composable<ProjectsRoute> {
                        ProjectsScreen(
                            projects = projects,
                            onCreateProject = { name ->
                                projectsVm.createProject(name) { createdId ->
                                    navController.navigate(EditorRoute(createdId))
                                }
                            },
                            onOpenProject = { id ->
                                navController.navigate(EditorRoute(id))
                            },
                            onRenameProject = { id, newName -> projectsVm.renameProject(id, newName) },
                            onDuplicateProject = { id -> projectsVm.duplicateProject(id) },
                            onDeleteProject = { id -> projectsVm.deleteProject(id) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenHelp = { navController.navigate(HelpRoute) }
                        )
                    }

                    composable<EditorRoute> { backStackEntry ->
                        val route: EditorRoute = backStackEntry.toRoute()
                        val editorVm: EditorViewModel = viewModel()
                        EditorScreen(
                            projectId = route.projectId,
                            viewModel = editorVm,
                            showWaveforms = settings.showWaveforms,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onSetResolution = { projectsVm.setDefaultResolution(it) },
                            onSetFps = { projectsVm.setDefaultFps(it) },
                            onSetQuality = { projectsVm.setDefaultQuality(it) },
                            onSetMagneticSnap = { projectsVm.setMagneticSnap(it) },
                            onSetShowWaveforms = { projectsVm.setShowWaveforms(it) },
                            onSetAutoSave = { projectsVm.setAutoSave(it) }
                        )
                    }

                    composable<HelpRoute> {
                        HelpScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
