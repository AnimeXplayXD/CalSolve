package com.cal.solve.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.TogglePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.calSolveDataStore by preferencesDataStore(name = "calsolve_prefs")

enum class AiBackendMode(val label: String) {
    CPU_SAFE("CPU (Safe)"),
    GPU_TEXT("GPU Text (Fast)"),
}

/**
 * Persists user toggle choices locally via DataStore.
 * `stepByStepEnabled` strictly defaults to `false` (answer-only, Apple Math Notes style).
 */
class PreferencesStore(private val context: Context) {

    private object Keys {
        val SCIENTIFIC_ENABLED = booleanPreferencesKey("scientific_enabled")
        val CONVERTER_ENABLED = booleanPreferencesKey("converter_enabled")
        val STEP_BY_STEP_ENABLED = booleanPreferencesKey("step_by_step_enabled")
        val ANGLE_MODE = stringPreferencesKey("angle_mode")
        val PREFER_EXACT_FRACTIONS = booleanPreferencesKey("prefer_exact_fractions")
        val AI_BACKEND_MODE = stringPreferencesKey("ai_backend_mode")
    }

    val preferences: Flow<TogglePreferences> = context.calSolveDataStore.data.map { prefs ->
        TogglePreferences(
            scientificEnabled = prefs[Keys.SCIENTIFIC_ENABLED] ?: false,
            converterEnabled = prefs[Keys.CONVERTER_ENABLED] ?: false,
            mathNotesEnabled = true,
            stepByStepEnabled = prefs[Keys.STEP_BY_STEP_ENABLED] ?: false,
            angleMode = runCatching { AngleMode.valueOf(prefs[Keys.ANGLE_MODE] ?: "DEG") }
                .getOrDefault(AngleMode.DEG),
            preferExactFractions = prefs[Keys.PREFER_EXACT_FRACTIONS] ?: true,
        )
    }

    val aiBackendMode: Flow<AiBackendMode> = context.calSolveDataStore.data.map { prefs ->
        runCatching { AiBackendMode.valueOf(prefs[Keys.AI_BACKEND_MODE] ?: AiBackendMode.CPU_SAFE.name) }
            .getOrDefault(AiBackendMode.CPU_SAFE)
    }

    suspend fun setAiBackendMode(mode: AiBackendMode) {
        context.calSolveDataStore.edit { prefs ->
            prefs[Keys.AI_BACKEND_MODE] = mode.name
        }
    }

    suspend fun update(transform: (TogglePreferences) -> TogglePreferences) {
        context.calSolveDataStore.edit { prefs ->
            val current = TogglePreferences(
                scientificEnabled = prefs[Keys.SCIENTIFIC_ENABLED] ?: false,
                converterEnabled = prefs[Keys.CONVERTER_ENABLED] ?: false,
                mathNotesEnabled = true,
                stepByStepEnabled = prefs[Keys.STEP_BY_STEP_ENABLED] ?: false,
                angleMode = runCatching { AngleMode.valueOf(prefs[Keys.ANGLE_MODE] ?: "DEG") }
                    .getOrDefault(AngleMode.DEG),
                preferExactFractions = prefs[Keys.PREFER_EXACT_FRACTIONS] ?: true,
            )
            val next = transform(current)
            prefs[Keys.SCIENTIFIC_ENABLED] = next.scientificEnabled
            prefs[Keys.CONVERTER_ENABLED] = next.converterEnabled
            prefs[Keys.STEP_BY_STEP_ENABLED] = next.stepByStepEnabled
            prefs[Keys.ANGLE_MODE] = next.angleMode.name
            prefs[Keys.PREFER_EXACT_FRACTIONS] = next.preferExactFractions
        }
    }
}
