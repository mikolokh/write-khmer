package org.khmerkb.android.data

import android.content.Context
import android.content.SharedPreferences
import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.suggest.WordHistory
import org.khmerkb.core.theme.Theme
import org.khmerkb.core.theme.ThemeCodec
import java.io.File

/**
 * Settings and custom themes, shared by the app and the IME (same process / same app sandbox).
 * Stored in credential-encrypted storage, so the keyboard is not offered before the first unlock after boot;
 * Android falls back to another keyboard on the lock screen until then.
 */
class SettingsStore(context: Context) {
    private val app = context.applicationContext
    val prefs: SharedPreferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val themesDir = File(app.filesDir, "themes").apply { mkdirs() }

    fun load(): KeyboardSettings = KeyboardSettings.fromJson(prefs.getString(KEY_SETTINGS, null))

    fun save(s: KeyboardSettings) {
        prefs.edit().putString(KEY_SETTINGS, s.sanitized().toJson()).apply()
    }

    inline fun update(block: (KeyboardSettings) -> KeyboardSettings) = save(block(load()))

    fun customThemes(): List<Theme> =
        themesDir.listFiles { f -> f.extension == ThemeCodec.FILE_EXTENSION }.orEmpty()
            .sortedBy { it.name }
            .mapNotNull { runCatching { ThemeCodec.fromJson(it.readText()) }.getOrNull() }

    fun allThemes(): List<Theme> = BuiltIn.themes + customThemes()

    fun saveTheme(t: Theme) {
        File(themesDir, "${t.id}.${ThemeCodec.FILE_EXTENSION}").writeText(ThemeCodec.toJson(t))
        bumpThemes()
    }

    fun deleteTheme(id: String) {
        File(themesDir, "$id.${ThemeCodec.FILE_EXTENSION}").delete()
        bumpThemes()
    }

    /** The keyboard's learned words and word pairs (see WordHistory). */
    val historyFile: File get() = File(app.filesDir, HISTORY_FILE)

    /**
     * Deletes the learned words. The running keyboard keeps a copy in memory, so it is told through the
     * preference listener to drop it too (otherwise it would write the words back on its next save).
     */
    fun clearLearnedWords() {
        historyFile.delete()
        prefs.edit().putLong(KEY_CLEAR_WORDS, System.currentTimeMillis()).apply()
    }

    /** Learned words as last saved by the keyboard (it saves when it closes and every few words). */
    fun loadLearnedWords(): WordHistory = WordHistory().apply {
        runCatching { if (historyFile.exists()) load(historyFile.readText()) }
    }

    /**
     * Removes one learned word (and the word pairs it is part of) from the saved file, and tells the running
     * keyboard to drop it from memory too.
     */
    fun forgetLearnedWord(word: String) {
        val h = loadLearnedWords()
        h.forget(word)
        if (h.dirty) runCatching {
            val tmp = File(app.filesDir, "$HISTORY_FILE.app.tmp")
            tmp.writeText(h.serialize())
            if (!tmp.renameTo(historyFile)) { historyFile.delete(); tmp.renameTo(historyFile) }
        }
        // the timestamp makes repeated removals of the same word still count as a change
        prefs.edit().putString(KEY_FORGET_WORD, word + FORGET_SEPARATOR + System.currentTimeMillis()).apply()
    }

    /** Lets the IME notice theme file changes through the preference listener. */
    private fun bumpThemes() {
        prefs.edit().putLong(KEY_THEMES_VERSION, System.currentTimeMillis()).apply()
    }

    companion object {
        const val PREFS = "khmerkb"
        const val KEY_SETTINGS = "settings"
        const val KEY_THEMES_VERSION = "themesVersion"
        const val KEY_CLEAR_WORDS = "clearWordsAt"
        const val KEY_FORGET_WORD = "forgetWord"
        const val FORGET_SEPARATOR = '\t'
        const val HISTORY_FILE = "words.tsv"
    }
}
