package app.leadfinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExporterTest {
    @Test fun escapesCommasQuotesNewlines() {
        assertEquals("\"ООО \"\"А, Б\"\"\nстрока\"", Exporter.cell("ООО \"А, Б\"\nстрока", ','))
        assertEquals("\"a;b\"", Exporter.cell("a;b", ';'))
        assertEquals("plain", Exporter.cell("plain", ';'))
    }

    @Test fun formulaGuardSkipsPhones() {
        assertEquals("'=cmd", Exporter.cell("=cmd", ';'))
        assertEquals("+7 912 345-67-89", Exporter.cell("+7 912 345-67-89", ';', guard = false))
    }

    @Test fun csvStartsWithBomAndCrlf() {
        val lead = Lead("Тест", "ул. Ленина, 1", 55.1, 49.2, listOf("+7 843 111-22-33"), "Стоматология", 4.7, 12, emptyList(), listOf(SourceRef(Source.GIS, "1", "https://2gis.ru/firm/1")))
        val s = Exporter.csv(listOf(lead), ';')
        assertTrue(s.startsWith("\uFEFF"))
        assertTrue(s.contains("\r\n"))
        assertTrue(s.contains("4,7"))
    }
}
