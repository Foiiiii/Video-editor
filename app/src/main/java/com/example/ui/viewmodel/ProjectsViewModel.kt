package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectRepository
import com.example.data.local.ProjectSummary
import com.example.data.local.StudioSettings
import com.example.data.local.StudioSettingsRepository
import com.example.domain.model.ExportQuality
import com.example.domain.model.ExportResolution
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val projectRepo = ProjectRepository(db.projectDao())
    private val settingsRepo = StudioSettingsRepository(application)

    val projects: StateFlow<List<ProjectSummary>> = projectRepo.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<StudioSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    fun createProject(name: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val currentSettings = settings.value
            val created = projectRepo.createNewProject(name.trim().ifEmpty { "Studio Edit" }).copy(
                exportResolution = currentSettings.defaultResolution,
                exportFps = currentSettings.defaultFps,
                exportQuality = currentSettings.defaultQuality
            )
            projectRepo.saveProject(created)
            onCreated(created.id)
        }
    }

    fun renameProject(id: String, newName: String) {
        viewModelScope.launch { projectRepo.renameProject(id, newName) }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch { projectRepo.duplicateProject(id) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { projectRepo.deleteProject(id) }
    }

    fun markOnboardingSeen() {
        viewModelScope.launch { settingsRepo.markOnboardingSeen() }
    }

    fun setDefaultResolution(res: ExportResolution) {
        viewModelScope.launch { settingsRepo.updateDefaultResolution(res) }
    }

    fun setDefaultFps(fps: Int) {
        viewModelScope.launch { settingsRepo.updateDefaultFps(fps) }
    }

    fun setDefaultQuality(quality: ExportQuality) {
        viewModelScope.launch { settingsRepo.updateDefaultQuality(quality) }
    }

    fun setMagneticSnap(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateMagneticSnap(enabled) }
    }

    fun setShowWaveforms(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowWaveforms(enabled) }
    }

    fun setAutoSave(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAutoSave(enabled) }
    }
}
