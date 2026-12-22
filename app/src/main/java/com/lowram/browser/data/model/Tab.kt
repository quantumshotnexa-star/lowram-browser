package com.lowram.browser.data.model

data class Tab(
    val id: String,
    val url: String,
    val title: String = "",
    val faviconUrl: String? = null,
    val isIncognito: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
