package com.netfox.app.data.model

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val pin: String = "",
    val plan: String = "free",
    val expiryDate: String = "",
    val deviceIds: List<String> = emptyList(),
    val deviceLimit: Int = 2,
    val favorites: List<String> = emptyList(),
    val apps: List<String> = emptyList()
)
