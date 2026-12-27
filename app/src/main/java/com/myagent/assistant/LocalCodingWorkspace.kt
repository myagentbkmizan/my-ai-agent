package com.myagent.assistant

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.BufferedReader
import java.io.InputStreamReader

/** Safe local project workspace based on Android's user-picked folder permissions (SAF). */
class LocalCodingWorkspace(private val context: Context) {
    fun listFiles(treeUri: Uri, maxFiles: Int = 200): List<String> {
        if (maxFiles !in 1..5000) return emptyList()
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        val output = mutableListOf<String>()
        fun walk(folder: DocumentFile, prefix: String, depth: Int) {
            if (depth > 5 || output.size >= maxFiles) return
            folder.listFiles().sortedBy { it.name?.lowercase().orEmpty() }.forEach { file ->
                val name = file.name ?: return@forEach
                if (!WorkspacePathPolicy.isValidRelativePath(name)) return@forEach
                val path = if (prefix.isBlank()) name else "$prefix/$name"
                if (file.isDirectory) walk(file, path, depth + 1) else output.add(path)
                if (output.size >= maxFiles) return
            }
        }
        walk(root, "", 0)
        return output
    }

    fun readText(treeUri: Uri, relativePath: String, maxChars: Int = 100000): String? {
        if (!WorkspacePathPolicy.isValidRelativePath(relativePath) ||
            !WorkspacePathPolicy.isValidReadLimit(maxChars)) return null
        val file = find(treeUri, relativePath) ?: return null
        if (!file.isFile || file.length() > 2_000_000) return null
        return runCatching {
            context.contentResolver.openInputStream(file.uri)?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText().take(maxChars)
            }
        }.getOrNull()
    }

    fun writeText(treeUri: Uri, relativePath: String, content: String): Boolean {
        if (!WorkspacePathPolicy.isValidRelativePath(relativePath) || content.length > 500000) return false
        val parts = relativePath.split("/")
        var folder = DocumentFile.fromTreeUri(context, treeUri) ?: return false
        for (part in parts.dropLast(1)) {
            folder = folder.findFile(part)?.takeIf { it.isDirectory } ?: folder.createDirectory(part) ?: return false
        }
        val name = parts.last()
        val existing = folder.findFile(name)
        val target = existing ?: folder.createFile("text/plain", name) ?: return false
        return runCatching {
            context.contentResolver.openOutputStream(target.uri, "wt")?.use { it.write(content.toByteArray(Charsets.UTF_8)) } ?: return false
            true
        }.getOrDefault(false)
    }

    private fun find(treeUri: Uri, path: String): DocumentFile? {
        if (!WorkspacePathPolicy.isValidRelativePath(path)) return null
        var current = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        path.split("/").forEach { part -> current = current.findFile(part) ?: return null }
        return current
    }
}
