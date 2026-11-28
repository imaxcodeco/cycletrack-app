package com.seuapp.cycletrack.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Valida a aritmética de agendamento do ReminderScheduler (sem tocar o WorkManager).
 */
class ReminderSchedulerTest {

    private val utc = ZoneId.of("UTC")
    private val oneHourMs = 3_600_000L

    private fun millis(iso: String): Long = Instant.parse(iso).toEpochMilli()

    @Test
    fun `proxima ocorrencia diaria - horario ainda hoje`() {
        val now = millis("2026-01-01T08:00:00Z")
        val delay = ReminderScheduler.nextDailyDelayMillis(now, utc, LocalTime.of(9, 0))
        assertEquals(oneHourMs, delay) // 08:00 -> 09:00 do mesmo dia
    }

    @Test
    fun `proxima ocorrencia diaria - horario ja passou hoje vai para amanha`() {
        val now = millis("2026-01-01T10:00:00Z")
        val delay = ReminderScheduler.nextDailyDelayMillis(now, utc, LocalTime.of(9, 0))
        assertEquals(23 * oneHourMs, delay) // 10:00 -> 09:00 do dia seguinte = 23h
    }

    @Test
    fun `proxima ocorrencia diaria - no horario exato vai para amanha`() {
        val now = millis("2026-01-01T09:00:00Z")
        val delay = ReminderScheduler.nextDailyDelayMillis(now, utc, LocalTime.of(9, 0))
        assertEquals(24 * oneHourMs, delay)
    }

    @Test
    fun `delay ate data futura e positivo e correto`() {
        val now = millis("2026-01-01T08:00:00Z")
        val delay = ReminderScheduler.delayUntilDateMillis(
            now, utc, LocalDate.of(2026, 1, 3), LocalTime.of(9, 0),
        )
        assertEquals((2 * 24 + 1) * oneHourMs, delay) // 2 dias + 1h
    }

    @Test
    fun `delay ate data passada e negativo`() {
        val now = millis("2026-01-05T08:00:00Z")
        val delay = ReminderScheduler.delayUntilDateMillis(
            now, utc, LocalDate.of(2026, 1, 1), LocalTime.of(9, 0),
        )
        assertTrue(delay < 0)
    }

    @Test
    fun `parseTime invalido retorna null`() {
        assertEquals(null, ReminderScheduler.parseTime("25:99"))
        assertEquals(LocalTime.of(8, 0), ReminderScheduler.parseTime("08:00"))
    }
}
