package me.yuuhi39.shiika.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shiika_reader_prefs",
)

@Singleton
class ReaderPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val WRITING_MODE = stringPreferencesKey("global_writing_mode")
        val SCRIPT_MODE = stringPreferencesKey("global_script_mode")
        val READER_THEME = stringPreferencesKey("global_reader_theme")
        val FONT_SIZE_SP = floatPreferencesKey("global_font_size_sp")
        val LINE_HEIGHT_MULTIPLIER = floatPreferencesKey("global_line_height_multiplier")
        val LETTER_SPACING_EM = floatPreferencesKey("global_letter_spacing_em")
        val PAGE_PADDING_DP = intPreferencesKey("global_page_padding_dp")
        val FONT_ID = stringPreferencesKey("global_font_id")
        val SHOW_PING_ZE = booleanPreferencesKey("global_show_ping_ze")
        val SHOW_RHYME = booleanPreferencesKey("global_show_rhyme")
        val ONLINE_WIKI_CONSENT = booleanPreferencesKey("privacy_online_wiki_consent")

        fun poemOverride(poemId: String) = stringPreferencesKey("poem_override_$poemId")
    }

    val globalAppearance: Flow<GlobalAppearance> = context.readerPrefsDataStore.data.map { prefs ->
        val defaults = GlobalAppearance()
        GlobalAppearance(
            writingMode = prefs[Keys.WRITING_MODE]
                ?.let { runCatching { WritingMode.valueOf(it) }.getOrNull() }
                ?: defaults.writingMode,
            scriptMode = prefs[Keys.SCRIPT_MODE]
                ?.let { runCatching { ScriptMode.valueOf(it) }.getOrNull() }
                ?: defaults.scriptMode,
            readerTheme = prefs[Keys.READER_THEME]
                ?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() }
                ?: defaults.readerTheme,
            fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: defaults.fontSizeSp,
            lineHeightMultiplier = prefs[Keys.LINE_HEIGHT_MULTIPLIER] ?: defaults.lineHeightMultiplier,
            letterSpacingEm = prefs[Keys.LETTER_SPACING_EM] ?: defaults.letterSpacingEm,
            pagePaddingDp = prefs[Keys.PAGE_PADDING_DP] ?: defaults.pagePaddingDp,
            fontId = prefs[Keys.FONT_ID]?.takeIf { it.isNotBlank() } ?: defaults.fontId,
            showPingZe = prefs[Keys.SHOW_PING_ZE] ?: defaults.showPingZe,
            showRhyme = prefs[Keys.SHOW_RHYME] ?: defaults.showRhyme,
        )
    }

    suspend fun setFontId(fontId: String) {
        context.readerPrefsDataStore.edit { prefs ->
            prefs[Keys.FONT_ID] = fontId.ifBlank { "default" }
        }
    }

    val onlineWikiConsent: Flow<Boolean> = context.readerPrefsDataStore.data.map { prefs ->
        prefs[Keys.ONLINE_WIKI_CONSENT] ?: false
    }

    suspend fun setOnlineWikiConsent(allowed: Boolean) {
        context.readerPrefsDataStore.edit { prefs ->
            prefs[Keys.ONLINE_WIKI_CONSENT] = allowed
        }
    }

    fun poemOverride(poemId: String): Flow<PoemAppearanceOverride> =
        context.readerPrefsDataStore.data.map { prefs ->
            PoemAppearanceOverride.fromSparseJson(prefs[Keys.poemOverride(poemId)])
        }

    suspend fun toggleGlobalScript() {
        context.readerPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.SCRIPT_MODE]
                ?.let { runCatching { ScriptMode.valueOf(it) }.getOrNull() }
                ?: ScriptMode.SIMP
            prefs[Keys.SCRIPT_MODE] = if (current == ScriptMode.SIMP) {
                ScriptMode.TRAD.name
            } else {
                ScriptMode.SIMP.name
            }
        }
    }

    suspend fun updateGlobal(transform: (GlobalAppearance) -> GlobalAppearance) {
        context.readerPrefsDataStore.edit { prefs ->
            val defaults = GlobalAppearance()
            val current = GlobalAppearance(
                writingMode = prefs[Keys.WRITING_MODE]
                    ?.let { runCatching { WritingMode.valueOf(it) }.getOrNull() }
                    ?: defaults.writingMode,
                scriptMode = prefs[Keys.SCRIPT_MODE]
                    ?.let { runCatching { ScriptMode.valueOf(it) }.getOrNull() }
                    ?: defaults.scriptMode,
                readerTheme = prefs[Keys.READER_THEME]
                    ?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() }
                    ?: defaults.readerTheme,
                fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: defaults.fontSizeSp,
                lineHeightMultiplier = prefs[Keys.LINE_HEIGHT_MULTIPLIER] ?: defaults.lineHeightMultiplier,
                letterSpacingEm = prefs[Keys.LETTER_SPACING_EM] ?: defaults.letterSpacingEm,
                pagePaddingDp = prefs[Keys.PAGE_PADDING_DP] ?: defaults.pagePaddingDp,
                fontId = prefs[Keys.FONT_ID]?.takeIf { it.isNotBlank() } ?: defaults.fontId,
                showPingZe = prefs[Keys.SHOW_PING_ZE] ?: defaults.showPingZe,
                showRhyme = prefs[Keys.SHOW_RHYME] ?: defaults.showRhyme,
            )
            val updated = transform(current)
            prefs[Keys.WRITING_MODE] = updated.writingMode.name
            prefs[Keys.SCRIPT_MODE] = updated.scriptMode.name
            prefs[Keys.READER_THEME] = updated.readerTheme.name
            prefs[Keys.FONT_SIZE_SP] = updated.fontSizeSp.coerceIn(14f, 36f)
            prefs[Keys.LINE_HEIGHT_MULTIPLIER] = updated.lineHeightMultiplier.coerceIn(1.2f, 2.8f)
            prefs[Keys.LETTER_SPACING_EM] = updated.letterSpacingEm.coerceIn(0f, 0.35f)
            prefs[Keys.PAGE_PADDING_DP] = updated.pagePaddingDp.coerceIn(8, 48)
            prefs[Keys.FONT_ID] = updated.fontId.ifBlank { "default" }
            prefs[Keys.SHOW_PING_ZE] = updated.showPingZe
            prefs[Keys.SHOW_RHYME] = updated.showRhyme
        }
    }

    suspend fun updatePoemOverride(
        poemId: String,
        transform: (PoemAppearanceOverride) -> PoemAppearanceOverride,
    ) {
        val key = Keys.poemOverride(poemId)
        context.readerPrefsDataStore.edit { prefs ->
            val current = PoemAppearanceOverride.fromSparseJson(prefs[key])
            val updated = transform(current)
            if (updated.hasOverrides) {
                prefs[key] = updated.toSparseJson()
            } else {
                prefs.remove(key)
            }
        }
    }

    suspend fun resetPoemOverride(poemId: String) {
        context.readerPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.poemOverride(poemId))
        }
    }
}
