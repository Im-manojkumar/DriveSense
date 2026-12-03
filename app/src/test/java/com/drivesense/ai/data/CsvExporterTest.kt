package com.drivesense.ai.data

import com.drivesense.ai.data.export.CsvExporter
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType
import com.drivesense.ai.domain.model.TripDetail
import com.drivesense.ai.domain.model.TripEvent
import com.drivesense.ai.domain.model.TripSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExporterTest {

    private fun summary(id: Long) = TripSummary(id, 0L, 65, 12, 48, 1, 0, 0, 1)

    @Test
    fun headerAndOneRowPerEventWithIsoUtcTimes() {
        val event = SafetyEvent(SafetyEventType.DROWSINESS, RiskLevel.WARNING, 1_000L, "Eyes closed")
        val csv = CsvExporter.build(listOf(TripDetail(summary(7), listOf(TripEvent(event, true)))))
        val lines = csv.trim().split("\r\n")
        assertEquals(CsvExporter.HEADER.joinToString(","), lines[0])
        assertEquals("7,1970-01-01T00:00:00Z,65,12,48,1,1970-01-01T00:00:01Z,DROWSINESS,WARNING,true,Eyes closed", lines[1])
        assertEquals(2, lines.size)
    }

    @Test
    fun tripWithoutEventsStillGetsOneRowWithEmptyEventColumns() {
        val csv = CsvExporter.build(listOf(TripDetail(summary(3), emptyList())))
        val row = csv.trim().split("\r\n")[1]
        assertEquals("3,1970-01-01T00:00:00Z,65,12,48,1,,,,,", row)
    }

    @Test
    fun valuesWithCommasQuotesAndNewlinesAreEscaped() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", CsvExporter.escape("line1\nline2"))
    }
}
