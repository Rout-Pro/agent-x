package com.gyan.agentx.data.repository

import com.gyan.agentx.data.local.PreferencesStore
import com.gyan.agentx.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/** Settings access used by ViewModels. Backed by DataStore. */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setOnboardingDone(done: Boolean)
    suspend fun setGuestMode(enabled: Boolean)
    suspend fun setUserName(name: String)
    suspend fun setThemeMode(mode: String)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setSelectedModelId(modelId: String)
    suspend fun setIntegrationEnabled(id: String, enabled: Boolean)
    suspend fun addKnowledgeDoc(name: String)
    suspend fun removeKnowledgeDoc(name: String)
    suspend fun clearAll()
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val store: PreferencesStore
) : SettingsRepository {
    override val settings: Flow<AppSettings> = store.settings
    override suspend fun setOnboardingDone(done: Boolean) = store.setOnboardingDone(done)
    override suspend fun setGuestMode(enabled: Boolean) = store.setGuestMode(enabled)
    override suspend fun setUserName(name: String) = store.setUserName(name)
    override suspend fun setThemeMode(mode: String) = store.setThemeMode(mode)
    override suspend fun setNotificationsEnabled(enabled: Boolean) = store.setNotificationsEnabled(enabled)
    override suspend fun setSelectedModelId(modelId: String) = store.setSelectedModelId(modelId)
    override suspend fun setIntegrationEnabled(id: String, enabled: Boolean) = store.setIntegrationEnabled(id, enabled)
    override suspend fun addKnowledgeDoc(name: String) = store.addKnowledgeDoc(name)
    override suspend fun removeKnowledgeDoc(name: String) = store.removeKnowledgeDoc(name)
    override suspend fun clearAll() = store.clearAll()
}
