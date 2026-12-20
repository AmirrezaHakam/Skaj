package org.example.project

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val storageDirectory = Path.of(System.getProperty("user.home"), ".skaj")
internal actual val platformRosterStorage: RosterStorage = FileRosterStorage(storageDirectory)
internal actual fun platformScheduleStorage(key: String): RosterStorage =
    FileRosterStorage(storageDirectory, "$key.json")

internal class FileRosterStorage(private val directory: Path, fileName: String = "roster-v3.json") : RosterStorage {
    private val file = directory.resolve(fileName)

    override fun read(): String? = if (Files.isRegularFile(file)) Files.readString(file) else null

    override suspend fun <T> withWriteContext(action: () -> T): T =
        withContext(Dispatchers.IO) { action() }

    override fun write(json: String): Boolean {
        Files.createDirectories(directory)
        val temp = Files.createTempFile(directory, "roster-", ".tmp")
        try {
            Files.writeString(temp, json)
            try {
                Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, file, REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
        return true
    }
}
