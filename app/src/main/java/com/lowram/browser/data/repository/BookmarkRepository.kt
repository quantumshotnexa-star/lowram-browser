package com.lowram.browser.data.repository

import com.lowram.browser.data.db.BookmarkDao
import com.lowram.browser.data.model.Bookmark
import kotlinx.coroutines.flow.Flow

class BookmarkRepository(private val dao: BookmarkDao) {
    fun all(): Flow<List<Bookmark>> = dao.getAll()
    suspend fun isBookmarked(url: String): Boolean = dao.findByUrl(url) != null
    suspend fun toggle(url: String, title: String) {
        val existing = dao.findByUrl(url)
        if (existing != null) dao.delete(existing) else dao.insert(Bookmark(url = url, title = title))
    }
    suspend fun remove(bookmark: Bookmark) = dao.delete(bookmark)
}
