package com.gridaveli.wordsearch.data

import android.util.AtomicFile
import android.util.Log
import com.gridaveli.wordsearch.core.GameState
import com.gridaveli.wordsearch.core.Language
import com.gridaveli.wordsearch.core.LanguageProgress
import com.gridaveli.wordsearch.core.PlayerProfile
import com.gridaveli.wordsearch.core.SaveCodec
import java.io.File

/**
 * Local, offline save storage in the app's private files directory.
 * Every write goes through [AtomicFile], so a crash or process kill mid-write
 * leaves the previous save intact. Files:
 *   active_<lang>.json    – the puzzle in progress for that puzzle language
 *   progress_<lang>.json  – level, hint balance and score for that language
 *   profile.json          – player-wide totals, achievements and sync state
 */
class SaveStore(private val dir: File) {

    fun loadGame(language: Language): GameState? = read("active_${language.code}.json")?.let {
        runCatching { SaveCodec.decodeGame(it) }.onFailure { e -> Log.w(TAG, "Bad game save", e) }.getOrNull()
    }

    fun saveGame(state: GameState) = write("active_${state.puzzle.language.code}.json", SaveCodec.encodeGame(state))

    fun clearGame(language: Language) {
        AtomicFile(File(dir, "active_${language.code}.json")).delete()
    }

    fun loadProgress(language: Language): LanguageProgress = read("progress_${language.code}.json")?.let {
        runCatching { SaveCodec.decodeProgress(it) }.getOrNull()
    } ?: LanguageProgress(language)

    fun saveProgress(p: LanguageProgress) = write("progress_${p.language.code}.json", SaveCodec.encodeProgress(p))

    fun loadProfile(): PlayerProfile = read("profile.json")?.let {
        runCatching { SaveCodec.decodeProfile(it) }.getOrNull()
    } ?: PlayerProfile()

    fun saveProfile(p: PlayerProfile) = write("profile.json", SaveCodec.encodeProfile(p))

    private fun read(name: String): String? {
        val f = AtomicFile(File(dir, name))
        return if (f.baseFile.exists()) runCatching { String(f.readFully(), Charsets.UTF_8) }.getOrNull() else null
    }

    private fun write(name: String, text: String) {
        val f = AtomicFile(File(dir, name))
        val out = f.startWrite()
        try {
            out.write(text.toByteArray(Charsets.UTF_8))
            f.finishWrite(out) // fsyncs and renames
        } catch (e: Exception) {
            f.failWrite(out)
            Log.e(TAG, "Save failed for $name", e)
        }
    }

    private companion object { const val TAG = "SaveStore" }
}
