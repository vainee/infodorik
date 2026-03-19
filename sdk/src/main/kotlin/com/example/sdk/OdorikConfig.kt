package com.example.sdk

data class OdorikConfig(
    val user: String,
    val password: String,
    val baseUrl: String = "https://www.odorik.cz/api/v1/",
)
