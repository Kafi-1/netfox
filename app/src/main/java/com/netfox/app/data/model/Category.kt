package com.netfox.app.data.model

data class Category(
    val name: String,
    val contents: List<Content>,
    val totalCount: Int = contents.size
)
