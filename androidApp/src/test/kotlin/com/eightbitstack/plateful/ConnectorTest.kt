package com.eightbitstack.plateful

import org.json.JSONArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConnectorTest {
    private val storage = MemoryStorage()
    private val repo = PlatefulRepository(storage)
    private val log = AppliedLog(storage)

    private fun JSONArray.messages() = (0 until length()).map { getJSONObject(it).getString("message") }
    private fun JSONArray.ids() = (0 until length()).map { getJSONObject(it).getLong("id") }

    @Test
    fun appliesOnce() {
        val commands = JSONArray("""[{"id":1767000000000,"command":{"do":"add","type":"shopping","name":"Limes","qty":"3"}}]""")
        assertEquals(1, applyAll(repo, commands, log))
        val reopened = AppliedLog(storage)
        assertEquals(0, applyAll(repo, commands, reopened))
        assertEquals("3", repo.state.shoppingList.single { it.name == "Limes" }.qty)
        assertEquals(1767000000000, reopened.lastId)
        assertEquals(listOf(1767000000000), reopened.unsent().ids())
        assertTrue(reopened.unsent().messages().single().startsWith("ok: "))
    }

    @Test
    fun appliesInOrder() {
        applyAll(repo, JSONArray("""[
            {"id":1,"command":{"do":"add","type":"recipe","name":"Dal"}},
            {"id":2,"command":{"do":"plan","recipe":"Dal","date":"2027-01-05","slot":"dinner"}}
        ]"""), log)
        assertEquals(repo.state.recipes.last().id, repo.state.mealPlan.single { it.date == "2027-01-05" }.recipeId)
    }

    @Test
    fun oneBadCommandDoesNotBlockOthers() {
        applyAll(repo, JSONArray("""[
            {"id":1,"command":{"do":"add","type":"shopping","name":""}},
            {"id":2,"command":"nonsense"},
            {"command":{"do":"add","type":"shopping","name":"No id"}},
            {"id":3,"command":{"do":"add","type":"shopping","name":"Limes"}}
        ]"""), log)
        assertEquals(listOf("error", "error", "ok"), log.unsent().messages().map { it.substringBefore(":") })
        assertEquals("Limes", repo.state.shoppingList.last().name)
    }

    @Test
    fun knowsTailscaleAddresses() {
        fun check(address: String) = isTailscaleAddress(java.net.InetAddress.getByName(address))
        listOf("100.64.0.1", "100.100.5.6", "100.127.255.254").forEach { assertTrue(check(it), it) }
        listOf("100.63.255.255", "100.128.0.1", "10.8.0.2", "192.168.1.5", "fe80::1").forEach { assertTrue(!check(it), it) }
    }

    @Test
    fun clearSentKeepsNewer() {
        log.record(1, "ok: first")
        val sent = log.unsent()
        log.record(2, "ok: second")
        log.clearSent(sent)
        assertEquals(listOf(2L), AppliedLog(storage).unsent().ids())
        assertEquals(2, AppliedLog(storage).lastId)
    }
}
