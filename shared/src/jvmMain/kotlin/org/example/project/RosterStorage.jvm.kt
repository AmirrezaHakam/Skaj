package org.example.project

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal actual val platformRosterStorage: RosterStorage =
    FileRosterStorage(Path.of(System.getProperty("user.home"), ".skaj"))

internal class FileRosterStorage(private val directory: Path) : RosterStorage {
    private val file = directory.resolve("roster-v2.json")

    override fun read(): String? = if (Files.isRegularFile(file)) Files.readString(file) else null

    override fun write(json: String) {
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
    }
}
