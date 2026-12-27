package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentCapabilityRegistryTest {
    @Test
    fun capabilityIdsAreUniqueAndStable() {
        val ids = AgentCapabilityRegistry.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.containsAll(listOf("personal_brain", "android_control", "voice", "automation")))
    }

    @Test
    fun permissionGatedCapabilitiesAreExplicitlyMarked() {
        val android = AgentCapabilityRegistry.all.firstOrNull { it.id == "android_control" }
        val voice = AgentCapabilityRegistry.all.firstOrNull { it.id == "voice" }
        val brain = AgentCapabilityRegistry.all.firstOrNull { it.id == "personal_brain" }
        assertNotNull(android)
        assertNotNull(voice)
        assertNotNull(brain)
        assertTrue(android!!.requiresPermission)
        assertTrue(voice!!.requiresPermission)
        assertEquals(false, brain!!.requiresPermission)
    }

    @Test
    fun everyCapabilityHasUserFacingDescription() {
        assertTrue(AgentCapabilityRegistry.all.isNotEmpty())
        assertTrue(AgentCapabilityRegistry.all.all {
            it.title.isNotBlank() && it.mode.isNotBlank() && it.note.isNotBlank()
        })
    }
}
