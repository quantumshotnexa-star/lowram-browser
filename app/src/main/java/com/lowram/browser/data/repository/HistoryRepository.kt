package com.lowram.browser.data.repository

import com.lowram.browser.data.db.HistoryDao
import com.lowram.browser.data.model.HistoryEntry
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {
    fun all(): Flow<List<HistoryEntry>> = dao.getAll()
    suspend fun add(url: String, title: String) {
        if (url.isBlank() || url == "about:blank") return
        dao.insert(HistoryEntry(url = url, title = title))
    }
    suspend fun clear() = dao.clearAll()
}
