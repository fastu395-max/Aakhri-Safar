package com.example.game.data

import android.content.Context
import com.example.game.model.ChapterId

class CheckpointStore(context: Context) {
    private val prefs = context.getSharedPreferences("aakhri_safar_saves", Context.MODE_PRIVATE)

    fun saveCheckpoint(chapter: ChapterId) {
        val currentBest = getUnlockedChapterOrdinal()
        val edit = prefs.edit().putInt(KEY_SAVED_CHAPTER, chapter.ordinal)
        if (chapter.ordinal > currentBest) {
            edit.putInt(KEY_UNLOCKED_CHAPTER, chapter.ordinal)
        }
        edit.apply()
    }

    fun getSavedChapter(): ChapterId? {
        if (!prefs.contains(KEY_SAVED_CHAPTER)) return null
        val ord = prefs.getInt(KEY_SAVED_CHAPTER, 0)
        return ChapterId.entries.getOrNull(ord)
    }

    fun getUnlockedChapterOrdinal(): Int {
        return prefs.getInt(KEY_UNLOCKED_CHAPTER, ChapterId.CH1_NEW_DELHI.ordinal)
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)

    fun clearCheckpoint() {
        prefs.edit().remove(KEY_SAVED_CHAPTER).apply()
    }

    companion object {
        private const val KEY_SAVED_CHAPTER = "saved_chapter"
        private const val KEY_UNLOCKED_CHAPTER = "unlocked_chapter"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
    }
}
