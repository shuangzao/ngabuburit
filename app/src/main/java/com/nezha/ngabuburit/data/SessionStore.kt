package com.nezha.ngabuburit.data
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
private val Context.dataStore by preferencesDataStore("session")
@Singleton class SessionStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val tokenKey = stringPreferencesKey("token")
    val token: Flow<String?> = context.dataStore.data.map { it[tokenKey] }
    @Volatile var cachedToken: String? = null
    suspend fun save(token: String) { cachedToken = token; context.dataStore.edit { it[tokenKey] = token } }
    suspend fun clear() { cachedToken = null; context.dataStore.edit { it.remove(tokenKey) } }
}
