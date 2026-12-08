package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.ExportQuality
import com.example.domain.model.ExportResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.studioPrefsDataStore by preferencesDataStore(name = "clipforge_settings")

data class StudioSettings(
    val onboardingSeen: Boolean = false,
    val defaultResolution: ExportResolution = ExportResolution.FHD_1080,
    val defaultFps: Int = 30,
    val defaultQuality: ExportQuality = ExportQuality.HIGH,
    val magneticSnap: Boolean = true,
    val showWaveforms: Boolean = true,
    val autoSaveEnabled: Boolean = true
)

class ProjectRepository(private val projectDao: ProjectDao) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val projectsFlow: Flow<List<ProjectSummary>> = projectDao.observeAllProjects().map { list ->
        list.map { entity ->
            ProjectSummary(
                id = entity.id,
                name = entity.name,
                aspectRatioLabel = entity.aspectRatioName,
                clipCount = entity.clipCount,
                totalDurationMs = entity.totalDurationMs,
                thumbnailPath = entity.thumbnailPath,
                updatedAtMs = entity.updatedAtMs
            )
        }
    }

    suspend fun getProject(id: String): ClipForgeProject? {
        val entity = projectDao.getProjectById(id) ?: return null
        return runCatching { json.decodeFromString<ClipForgeProject>(entity.projectJson) }.getOrNull()
    }

    suspend fun saveProject(project: ClipForgeProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val serialized = json.encodeToString(updated)
        val thumb = updated.mainClips.firstOrNull()?.thumbnailPaths?.firstOrNull()
            ?: updated.mainClips.firstOrNull()?.takeIf { it.isImage }?.uriString
        projectDao.upsertProject(
            ProjectEntity(
                id = updated.id,
                name = updated.name,
                aspectRatioName = updated.aspectRatio.label,
                clipCount = updated.mainClips.size,
                totalDurationMs = updated.totalDurationMs(),
                thumbnailPath = thumb,
                updatedAtMs = updated.updatedAtMs,
                createdAtMs = updated.createdAtMs,
                projectJson = serialized
            )
        )
    }

    suspend fun createNewProject(name: String): ClipForgeProject {
        val project = ClipForgeProject(name = name)
        saveProject(project)
        return project
    }

    suspend fun renameProject(id: String, newName: String) {
        val existing = getProject(id) ?: return
        val renamed = existing.copy(name = newName.trim().ifEmpty { "Untitled Project" }, updatedAtMs = System.currentTimeMillis())
        saveProject(renamed)
    }

    suspend fun duplicateProject(id: String) {
        val existing = getProject(id) ?: return
        val copy = existing.copy(
            id = UUID.randomUUID().toString(),
            name = "${existing.name} (Copy)",
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        saveProject(copy)
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteProjectById(id)
    }
}

data class ProjectSummary(
    val id: String,
    val name: String,
    val aspectRatioLabel: String,
    val clipCount: Int,
    val totalDurationMs: Long,
    val thumbnailPath: String?,
    val updatedAtMs: Long
)

class StudioSettingsRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val DEFAULT_RES = stringPreferencesKey("default_res")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val MAGNETIC_SNAP = booleanPreferencesKey("magnetic_snap")
        val SHOW_WAVEFORMS = booleanPreferencesKey("show_waveforms")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioPrefsDataStore.data.map { prefs ->
        StudioSettings(
            onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false,
            defaultResolution = prefs[Keys.DEFAULT_RES]?.let {
                runCatching { ExportResolution.valueOf(it) }.getOrNull()
            } ?: ExportResolution.FHD_1080,
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            defaultQuality = prefs[Keys.DEFAULT_QUALITY]?.let {
                runCatching { ExportQuality.valueOf(it) }.getOrNull()
            } ?: ExportQuality.HIGH,
            magneticSnap = prefs[Keys.MAGNETIC_SNAP] ?: true,
            showWaveforms = prefs[Keys.SHOW_WAVEFORMS] ?: true,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true
        )
    }

    suspend fun markOnboardingSeen() {
        context.studioPrefsDataStore.edit { it[Keys.ONBOARDING_SEEN] = true }
    }

    suspend fun updateDefaultResolution(res: ExportResolution) {
        context.studioPrefsDataStore.edit { it[Keys.DEFAULT_RES] = res.name }
    }

    suspend fun updateDefaultFps(fps: Int) {
        context.studioPrefsDataStore.edit { it[Keys.DEFAULT_FPS] = fps }
    }

    suspend fun updateDefaultQuality(quality: ExportQuality) {
        context.studioPrefsDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.name }
    }

    suspend fun updateMagneticSnap(enabled: Boolean) {
        context.studioPrefsDataStore.edit { it[Keys.MAGNETIC_SNAP] = enabled }
    }

    suspend fun updateShowWaveforms(enabled: Boolean) {
        context.studioPrefsDataStore.edit { it[Keys.SHOW_WAVEFORMS] = enabled }
    }

    suspend fun updateAutoSave(enabled: Boolean) {
        context.studioPrefsDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }
}
