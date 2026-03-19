package com.example.sdk.api

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMAT = DateTimeFormatter.ISO_OFFSET_DATE_TIME

internal fun LocalDate.toApiString() =
    atStartOfDay(ZoneId.systemDefault()).format(DATE_FORMAT)
