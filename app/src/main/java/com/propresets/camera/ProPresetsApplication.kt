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

class ProPresetsApplication : Application() {
    val catalogUiState: CatalogUiState by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { CatalogUiState() }
    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startupScope.launch {
            try {
                val dao = ProfileDatabase.getInstance(this@ProPresetsApplication).profileDao()
                val repository = RoomProfileRepository(dao) { ManualCatalogV2Provider.load(this@ProPresetsApplication) }
                val inserted = repository.ensureFactoryProfiles()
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
