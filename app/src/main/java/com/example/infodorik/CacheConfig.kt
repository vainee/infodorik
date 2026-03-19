package com.example.infodorik

import kotlin.time.Duration.Companion.minutes

object CacheConfig {
    /** Background refresh is skipped if cached data is younger than this (except on first launch). */
    val TTL = 15.minutes

    /** Calls/SMS: always re-fetch this many recent days, as items may still be finalised. */
    const val FRESH_DAYS = 2L
}
