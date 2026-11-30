package app.leadfinder

import org.junit.Assert.assertEquals
import org.junit.Test

class WebsiteClassifierTest {
    private fun c(vararg u: String?) = WebsiteClassifier.classify(u.toList())

    @Test fun emptyValues() {
        assertEquals(WebsiteStatus.NONE, c())
        assertEquals(WebsiteStatus.NONE, c(null))
        assertEquals(WebsiteStatus.NONE, c(""))
        assertEquals(WebsiteStatus.NONE, c("   "))
        assertEquals(WebsiteStatus.NONE, c("-", "нет", "null"))
        assertEquals(WebsiteStatus.NONE, c("нет сайта"))
    }

    @Test fun socialOnly() {
        assertEquals(WebsiteStatus.SOCIAL_ONLY, c("vk.com/club123"))
        assertEquals(WebsiteStatus.SOCIAL_ONLY, c("https://t.me/clinic, https://instagram.com/clinic"))
        assertEquals(WebsiteStatus.SOCIAL_ONLY, c("https://wa.me/79991112233"))
        assertEquals(WebsiteStatus.SOCIAL_ONLY, c("https://yandex.ru/maps/org/123"))
        assertEquals(WebsiteStatus.SOCIAL_ONLY, c("https://m.vk.com/id1", null))
    }

    @Test fun realSite() {
        assertEquals(WebsiteStatus.REAL, c("https://clinic.ru"))
        assertEquals(WebsiteStatus.REAL, c("notvk.com"))
        assertEquals(WebsiteStatus.REAL, c("стоматология-казань.рф"))
        assertEquals(WebsiteStatus.REAL, c("vk.com/club1", "https://clinic.ru/"))
    }
}
