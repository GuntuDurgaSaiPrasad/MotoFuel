package com.motofuel.tracker.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exports and restores complete MotoFuel backups as a single ZIP containing backup.json,
 * invoices folder, and documents folder. Also restores legacy plain .json backup files.
 */
object ZipBackupManager {

    private const val JSON_ENTRY = "backup.json"
    private const val INVOICES_PREFIX = "invoices/"
    private const val DOCS_PREFIX = "documents/"

    fun writeZipBackup(
        context: Context,
        outputStream: OutputStream,
        json: String,
        invoicePaths: List<String>,
        documentPaths: List<String> = emptyList()
    ) {
        ZipOutputStream(outputStream.buffered()).use { zos ->
            zos.putNextEntry(ZipEntry(JSON_ENTRY))
            zos.write(json.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            addFiles(zos, INVOICES_PREFIX, invoicePaths)
            addFiles(zos, DOCS_PREFIX, documentPaths)
        }
    }

    private fun addFiles(zos: ZipOutputStream, prefix: String, paths: List<String>) {
        val addedNames = mutableSetOf<String>()
        paths.forEach { path ->
            if (path.isBlank()) return@forEach
            val file = File(path)
            if (!file.exists() || !addedNames.add(file.name)) return@forEach
            zos.putNextEntry(ZipEntry("$prefix${file.name}"))
            file.inputStream().use { input -> input.copyTo(zos) }
            zos.closeEntry()
        }
    }

    fun readBackup(context: Context, uri: Uri): Result<BackupPayload> = runCatching {
        val rawFirstBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(2)
            val n = input.read(buf)
            if (n >= 2) buf else ByteArray(0)
        } ?: error("Cannot read file")

        val isZip = rawFirstBytes.size >= 2 && rawFirstBytes[0] == 0x50.toByte() && rawFirstBytes[1] == 0x4B.toByte()

        if (!isZip) {
            val rawJson = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot read backup JSON")
            val parsed = BackupManager.fromJson(rawJson).getOrThrow()
            return@runCatching parsed.copy(
                maintenanceEntries = parsed.maintenanceEntries.map { it.copy(invoicePath = "") },
                documents = parsed.documents.map { it.copy(filePath = "") }
            )
        }

        val tempRoot = File(context.cacheDir, "restore_tmp_${System.currentTimeMillis()}").apply { mkdirs() }
        val tempInvDir = File(tempRoot, "invoices").apply { mkdirs() }
        val tempDocsDir = File(tempRoot, "documents").apply { mkdirs() }
        val stagedInvoices = mutableMapOf<String, File>()
        val stagedDocs = mutableMapOf<String, File>()
        var jsonContent: String? = null

        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory) {
                            when {
                                name == JSON_ENTRY -> jsonContent = zis.bufferedReader(Charsets.UTF_8).readText()
                                name.startsWith(INVOICES_PREFIX) -> {
                                    val safeName = File(name).name
                                    if (safeName.isNotBlank() && !safeName.contains("..")) {
                                        val dest = File(tempInvDir, safeName)
                                        dest.outputStream().use { out -> zis.copyTo(out) }
                                        stagedInvoices[safeName] = dest
                                    }
                                }
                                name.startsWith(DOCS_PREFIX) -> {
                                    val safeName = File(name).name
                                    if (safeName.isNotBlank() && !safeName.contains("..")) {
                                        val dest = File(tempDocsDir, safeName)
                                        dest.outputStream().use { out -> zis.copyTo(out) }
                                        stagedDocs[safeName] = dest
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            // Validate backup.json BEFORE committing any files to internal storage
            val json = jsonContent ?: error("ZIP backup is missing backup.json")
            val parsed = BackupManager.fromJson(json).getOrThrow()

            val invoiceDir = File(context.filesDir, "invoices").apply { mkdirs() }
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val restoredInvoices = mutableMapOf<String, String>()
            val restoredDocs = mutableMapOf<String, String>()

            stagedInvoices.forEach { (safeName, src) ->
                val dest = File(invoiceDir, safeName)
                src.copyTo(dest, overwrite = true)
                restoredInvoices[safeName] = dest.absolutePath
            }
            stagedDocs.forEach { (safeName, src) ->
                val dest = File(docsDir, safeName)
                src.copyTo(dest, overwrite = true)
                restoredDocs[safeName] = dest.absolutePath
            }

            parsed.copy(
                maintenanceEntries = parsed.maintenanceEntries.map { m ->
                    m.copy(invoicePath = restoredInvoices[m.invoicePath] ?: "")
                },
                documents = parsed.documents.map { d ->
                    d.copy(filePath = restoredDocs[d.filePath] ?: "")
                }
            )
        } finally {
            runCatching { tempRoot.deleteRecursively() }
        }
    }
}
