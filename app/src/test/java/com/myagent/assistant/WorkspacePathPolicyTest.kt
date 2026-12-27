package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspacePathPolicyTest {
    @Test fun acceptsNestedRelativePaths() {
        assertTrue(WorkspacePathPolicy.isValidRelativePath("src/main/Agent.kt"))
        assertTrue(WorkspacePathPolicy.isValidRelativePath("README.md"))
    }

    @Test fun rejectsAbsoluteAndTraversalPaths() {
        listOf("/etc/passwd", "../secret.txt", "src/../../secret.txt", ".", "folder/..")
            .forEach { assertFalse("Expected rejection: $it", WorkspacePathPolicy.isValidRelativePath(it)) }
    }

    @Test fun rejectsWindowsSeparatorsAndControlCharacters() {
        assertFalse(WorkspacePathPolicy.isValidRelativePath("..\\secret.txt"))
        assertFalse(WorkspacePathPolicy.isValidRelativePath("folder\\file.txt"))
        assertFalse(WorkspacePathPolicy.isValidRelativePath("folder/line\nbreak.txt"))
    }

    @Test fun rejectsEmptyAndOverlongSegments() {
        assertFalse(WorkspacePathPolicy.isValidRelativePath(""))
        assertFalse(WorkspacePathPolicy.isValidRelativePath("folder//file.txt"))
        assertFalse(WorkspacePathPolicy.isValidRelativePath("a".repeat(256)))
        assertFalse(WorkspacePathPolicy.isValidRelativePath("a".repeat(1025)))
    }

    @Test fun validatesReadCharacterLimits() {
        assertFalse(WorkspacePathPolicy.isValidReadLimit(0))
        assertFalse(WorkspacePathPolicy.isValidReadLimit(-1))
        assertTrue(WorkspacePathPolicy.isValidReadLimit(1))
        assertTrue(WorkspacePathPolicy.isValidReadLimit(500_000))
        assertFalse(WorkspacePathPolicy.isValidReadLimit(500_001))
    }
}
