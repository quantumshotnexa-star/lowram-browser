package com.lowram.browser.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.lowram.browser.data.model.Bookmark
import com.lowram.browser.data.model.HistoryEntry

@Database(entities = [Bookmark::class, HistoryEntry::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
}
