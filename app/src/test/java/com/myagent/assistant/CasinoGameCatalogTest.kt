package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CasinoGameCatalogTest {
    @Test fun catalogCoversCommonCasinoGameFamilies() {
        val ids = CasinoGameCatalog.all().map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf(
            "slots", "crash", "roulette", "blackjack",
            "poker", "teen_patti", "baccarat", "dice"
        )))
    }

    @Test fun variableGameOddsRequireExplicitRuleInputs() {
        listOf("crash", "blackjack", "poker", "teen_patti", "baccarat", "dice").forEach { id ->
            val game = CasinoGameCatalog.find(id)
            assertNotNull(game)
            assertTrue(game!!.requiredInputs.isNotEmpty())
        }
    }

    @Test fun lookupIsCaseInsensitiveAndRejectsUnknownGames() {
        assertEquals("roulette", CasinoGameCatalog.find("ROULETTE")?.id)
        assertNull(CasinoGameCatalog.find("unknown"))
    }
}
