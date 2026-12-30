package com.example

import com.example.data.remote.MeshJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeshJsonParserBillingTest {

    @Test
    fun extractAccountContext_doesNotFallbackContractIdToContingentGuid() {
        val raw = """
            {
              "profile": {"id": 99001, "type": "student"},
              "children": [
                {
                  "id": 12345,
                  "contingent_guid": "00000000-1111-2222-3333-444444444444",
                  "first_name": "Иван",
                  "last_name": "Петров"
                }
              ]
            }
        """.trimIndent()

        val ctx = MeshJsonParser.extractAccountContext(raw)
        assertEquals("00000000-1111-2222-3333-444444444444", ctx.contingentGuidByStudentId["12345"])
        assertNull(ctx.contractIdByStudentId["12345"])
    }

    @Test
    fun parseBilling_supportsStatusStudentsKopecks() {
        val raw = """
            {
              "students": [
                {
                  "id": "12345",
                  "contract_id": "777888999",
                  "balance": 145600
                }
              ]
            }
        """.trimIndent()

        val parsed = MeshJsonParser.parseBilling(raw, assumeKopecks = true, targetIds = setOf("12345"))
        assertEquals(1456, parsed.balanceRub)
        assertEquals(listOf("777888999"), parsed.discoveredContractIds)
    }

    @Test
    fun parseBilling_supportsMealsClientsNestedAccountsAndClientId() {
        val raw = """
            [
              {
                "client_id": "cli_42",
                "person_id": "guid-1",
                "accounts": [
                  {
                    "contract_id": "900123",
                    "balance_kopecks": 54000
                  }
                ]
              }
            ]
        """.trimIndent()

        val parsed = MeshJsonParser.parseBilling(raw, assumeKopecks = true, targetIds = setOf("guid-1"))
        assertEquals(540, parsed.balanceRub)
        assertEquals(listOf("cli_42"), parsed.discoveredClientIds)
        assertEquals(listOf("900123"), parsed.discoveredContractIds)
    }

    @Test
    fun parseBilling_supportsNestedBalanceObjectAndNegativeBalance() {
        val raw = """
            {
              "payload": {
                "ispp": {
                  "balance": {
                    "current": -7500
                  }
                }
              }
            }
        """.trimIndent()

        val parsed = MeshJsonParser.parseBilling(raw, assumeKopecks = true)
        assertEquals(-75, parsed.balanceRub)
    }

    @Test
    fun parseBilling_returnsNullOnEmptyPayloadWithoutInventingZero() {
        val parsed = MeshJsonParser.parseBilling("{}", assumeKopecks = true)
        assertNull(parsed.balanceRub)
        assertEquals("{}", MeshJsonParser.summarizeJsonStructure("{}"))
    }

    @Test
    fun parseMeals_supportsMultiDayMenuWithCategoriesKopecksAndDeduplication() {
        val raw = """
            {
              "days": [
                {
                  "date": "2026-09-07T00:00:00+03:00",
                  "breakfast": {
                    "dishes": [
                      {"name": "Каша овсяная молочная", "price_kopeck": 9500, "calories": 240, "weight": 200},
                      {"name": "Чай с лимоном", "price": 25, "calories": "45 ккал"}
                    ]
                  },
                  "lunch": {
                    "items": [
                      {"title": "Борщ со сметаной", "price_kopeck": 14500, "calories": 310, "weight": "250 г"}
                    ]
                  }
                },
                {
                  "date": "2026-09-08",
                  "breakfast": {
                    "dishes": [
                      {"name": "Каша овсяная молочная", "price_kopeck": 9500, "calories": 240, "weight": 200}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = MeshJsonParser.parseMeals(raw, fallbackDateIso = "2026-09-07")
        assertEquals(4, parsed.size)
        assertEquals("2026-09-07", parsed[0].dateIso)
        assertEquals("Завтрак", parsed[0].category)
        assertEquals("Каша овсяная молочная", parsed[0].title)
        assertEquals(95, parsed[0].priceRub)
        assertEquals(240, parsed[0].caloriesKcal)
        assertEquals("200 г", parsed[0].weightLabel)

        assertEquals(25, parsed[1].priceRub)
        assertEquals(45, parsed[1].caloriesKcal)

        assertEquals("Обед", parsed[2].category)
        assertEquals(145, parsed[2].priceRub)

        // Same dish on a different day is kept separately
        assertEquals("2026-09-08", parsed[3].dateIso)
        assertEquals("Каша овсяная молочная", parsed[3].title)
    }
}
