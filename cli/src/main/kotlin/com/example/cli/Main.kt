package com.example.cli

import com.example.sdk.OdorikClient
import com.example.sdk.OdorikConfig
import com.example.sdk.model.Call
import com.example.sdk.model.CallDirection
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val today: LocalDate = LocalDate.now()
private val lastWeek: LocalDate = today.minusDays(7)
private val lastMonth: LocalDate = today.minusDays(30)

private val FMT_SHORT = DateTimeFormatter.ofPattern("dd.MM HH:mm")
private val FMT_DAY = DateTimeFormatter.ofPattern("dd.MM")

fun main() {
    val user = System.getenv("ODORIK_USER")
        ?: System.getProperty("odorik.user")
        ?: prompt("Uživatelské číslo")
    val password = System.getenv("ODORIK_PASSWORD")
        ?: System.getProperty("odorik.password")
        ?: prompt("Heslo")

    val client = OdorikClient(OdorikConfig(user = user, password = password))
    try {
        runBlocking { menu(client) }
    } finally {
        client.close()
    }
}

private fun prompt(label: String): String {
    print("$label: ")
    return readLine().orEmpty()
}

private suspend fun menu(client: OdorikClient) {
    while (true) {
        println()
        println("┌──────────────────────────────┐")
        println("│        Odorik Manager        │")
        println("├──────────────────────────────┤")
        println("│  1  Zůstatek                 │")
        println("│  2  Hovory (posl. 7 dní)     │")
        println("│  3  Statistiky (posl. 30 dní)│")
        println("│  4  Po destinacích           │")
        println("│  5  Zmeškané (posl. 30 dní)  │")
        println("│  6  Aktivní hovory           │")
        println("│  0  Konec                    │")
        println("└──────────────────────────────┘")
        print("Volba: ")

        val choice = readLine()?.trim()
        println()
        try {
            when (choice) {
                "1" -> showBalance(client)
                "2" -> showCalls(client)
                "3" -> showStatistics(client)
                "4" -> showStatsByDestination(client)
                "5" -> showMissedCalls(client)
                "6" -> showActiveCalls(client)
                "0" -> return
                else -> println("Neznámá volba.")
            }
        } catch (e: Exception) {
            println("Chyba: ${e.message}")
        }
    }
}

// ── Balance ──────────────────────────────────────────────────────────────────

private suspend fun showBalance(client: OdorikClient) {
    val balance = client.balance.getBalance()
    println("Zůstatek: $balance Kč")
}

// ── Calls ────────────────────────────────────────────────────────────────────

private suspend fun showCalls(client: OdorikClient) {
    val from = lastWeek
    val to = today
    println("Hovory  ${from.format(FMT_DAY)} – ${to.format(FMT_DAY)}")
    val calls = client.calls.getCalls(from, to).toList()
    if (calls.isEmpty()) {
        println("Žádné hovory.")
        return
    }
    printCallsTable(calls)
    println("─".repeat(58))
    println("Celkem: ${calls.size} hovorů,  %.2f Kč".format(calls.sumOf { it.price }))
}

private suspend fun showMissedCalls(client: OdorikClient) {
    val from = lastMonth
    val to = today
    println("Zmeškané  ${from.format(FMT_DAY)} – ${to.format(FMT_DAY)}")
    val calls = client.calls.getMissedCalls(from, to)
    if (calls.isEmpty()) {
        println("Žádné zmeškané hovory.")
        return
    }
    println("%-20s  %s".format("Číslo", "Počet"))
    println("─".repeat(30))
    calls.forEach { call ->
        println("%-20s  %d".format(call.callerNumber.trunc(20), call.count))
    }
    println("Celkem: ${calls.size} čísel")
}

private fun printCallsTable(calls: List<Call>) {
    println("%-13s  %-18s  %s  %7s  %8s".format("Datum", "Číslo", "Sm", "Délka", "Cena"))
    println("─".repeat(58))
    calls.forEach { call ->
        val number = when (call.direction) {
            CallDirection.INCOMING -> call.callerNumber
            CallDirection.OUTGOING, CallDirection.REDIRECTED -> call.calledNumber
        }.trunc(18)
        println(
            "%-13s  %-18s  %s  %7s  %7.2f Kč".format(
                formatDate(call.date),
                number,
                call.direction.arrow(),
                formatDuration(call.duration),
                call.price,
            )
        )
    }
}

// ── Statistics ───────────────────────────────────────────────────────────────

private suspend fun showStatistics(client: OdorikClient) {
    val from = lastMonth
    val to = today
    println("Statistiky  ${from.format(FMT_DAY)} – ${to.format(FMT_DAY)}")
    val stats = client.calls.getStatistics(from, to)
    if (stats.isEmpty()) {
        println("Žádné statistiky.")
        return
    }
    println("%-16s  %6s  %9s  %10s".format("Směr", "Počet", "Délka", "Cena"))
    println("─".repeat(48))
    stats.forEach { s ->
        println(
            "%-16s  %6d  %9s  %8.2f Kč".format(
                s.direction.trunc(16), s.count, formatDuration(s.totalDuration), s.totalPrice,
            )
        )
    }
}

private suspend fun showStatsByDestination(client: OdorikClient) {
    val from = lastMonth
    val to = today
    println("Po destinacích  ${from.format(FMT_DAY)} – ${to.format(FMT_DAY)}")
    val stats = client.calls.getStatisticsByDestination(from, to)
    if (stats.isEmpty()) {
        println("Žádné statistiky.")
        return
    }
    println("%-22s  %6s  %9s  %10s".format("Destinace", "Počet", "Délka", "Cena"))
    println("─".repeat(54))
    stats.take(25).forEach { s ->
        println(
            "%-22s  %6d  %9s  %8.2f Kč".format(
                s.destination.trunc(22), s.count, formatDuration(s.totalDuration), s.totalPrice,
            )
        )
    }
    if (stats.size > 25) println("  … a ${stats.size - 25} dalších")
}

// ── Active calls ─────────────────────────────────────────────────────────────

private suspend fun showActiveCalls(client: OdorikClient) {
    println("Aktivní hovory")
    val calls = client.calls.getActiveCalls()
    if (calls.isEmpty()) {
        println("Žádné aktivní hovory.")
        return
    }
    println("%-18s  %-18s  %s  %s".format("Od", "Na", "Sm", "Délka"))
    println("─".repeat(48))
    calls.forEach { call ->
        println(
            "%-18s  %-18s  %s  %s".format(
                call.callerNumber.trunc(18),
                call.calledNumber.trunc(18),
                call.direction.arrow(),
                formatDuration(call.duration),
            )
        )
    }
}

// ── Helpers ──────────────────────────────────────────────────────────────────

private fun CallDirection.arrow() = when (this) {
    CallDirection.INCOMING -> "←"
    CallDirection.OUTGOING -> "→"
    CallDirection.REDIRECTED -> "↔"
}

private fun formatDate(instant: Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(FMT_SHORT)

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun String.trunc(max: Int): String =
    if (length <= max) this else take(max - 1) + "…"
