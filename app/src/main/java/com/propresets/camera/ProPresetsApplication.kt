package com.propresets.camera

import android.app.Application
import android.util.Log
import com.propresets.camera.profiles.data.RoomProfileRepository
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.catalog.ManualCatalogV2Provider
import com.propresets.camera.profiles.ui.CatalogUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.onEach
import com.propresets.camera.profiles.model.PhotoProfile

class ProPresetsApplication : Application() {
    val catalogUiState: CatalogUiState by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val preferences = getSharedPreferences("profile_quality_preferences", 0)
        val variants = getSharedPreferences("profile_variant_selections", 0)
        val savedVariants = variants.all.mapNotNull { (key, value) ->
            (value as? String)?.let { key to it }
        }.toMap()
        CatalogUiState(savedVariants) { profileId, variantId ->
            variants.edit().putString(profileId, variantId).apply()
        }.apply {
            themeMode = com.propresets.camera.profiles.ui.AppThemeMode.entries.firstOrNull {
                it.name == preferences.getString("app_theme", "DARK")
            } ?: com.propresets.camera.profiles.ui.AppThemeMode.DARK
        }
    }
    val profileRepository: RoomProfileRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomProfileRepository(ProfileDatabase.getInstance(this).profileDao()) { ManualCatalogV2Provider.load(this) }
    }
    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** One Room observation for both windows. The overlay must not rematerialize the catalog. */
    val catalogProfiles by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        flow<List<PhotoProfile>> {
            profileRepository.ensureFactoryProfiles()
            profileRepository.observeProfiles().collect { emit(it) }
        }.onEach { catalogUiState.profiles = it }.stateIn(startupScope, SharingStarted.Eagerly, emptyList())
    }

    override fun onCreate() {
        super.onCreate()
        startupScope.launch {
            try {
                val dao = ProfileDatabase.getInstance(this@ProPresetsApplication).profileDao()
                val inserted = profileRepository.ensureFactoryProfiles()
                val total = dao.countProfiles()
                Log.i(TAG, "factory_seed inserted=$inserted total=$total")
            } catch (error: Exception) {
                Log.e(TAG, "factory_seed failed", error)
            }
        }
    }

    private companion object {
        const val TAG = "ProPresetsProfiles"
    }
}
