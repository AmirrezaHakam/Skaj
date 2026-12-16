package org.example.project

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

data class ExportResult(
    val success: Boolean,
    val message: String,
    val path: String? = null,
)

expect suspend fun saveExportFile(fileName: String, content: String): ExportResult
