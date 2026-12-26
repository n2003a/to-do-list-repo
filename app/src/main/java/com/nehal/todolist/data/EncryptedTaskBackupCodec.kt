package com.nehal.todolist.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class InvalidTaskBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)
class TaskBackupTooLargeException : IOException("Backup exceeds the maximum supported size")

/** Versioned password-encrypted task backup format. */
object EncryptedTaskBackupCodec {
    const val MIME_TYPE = "application/vnd.nehal.todolist.encrypted-backup"
    const val FILE_EXTENSION = "tdbackup"
    const val MIN_PASSWORD_LENGTH = 12
    const val MAX_BACKUP_BYTES = 32 * 1024 * 1024

    private const val FORMAT_VERSION = 1
    private const val PAYLOAD_VERSION = 1
    private const val PBKDF2_ITERATIONS = 600_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val TAG_BYTES = TAG_BITS / 8
    private const val HEADER_BYTES = 4 + 1 + 4 + SALT_BYTES + NONCE_BYTES + 4
    private const val MAX_TASKS = 100_000
    private const val MAX_TITLE_BYTES = 256 * 1024
    private const val MAX_INSTALLATION_ID_BYTES = 64
    private val MAGIC = byteArrayOf(0x54, 0x44, 0x42, 0x4b) // TDBK

    /** Consumes and clears [password] whether encryption succeeds or fails. */
    fun encrypt(backup: TaskBackup, password: CharArray): ByteArray {
        try {
            validatePassword(password)
            validateInstallationId(backup.sourceInstallationId)
            if (backup.tasks.size > MAX_TASKS) throw TaskBackupTooLargeException()

            val plaintext = encodePayload(backup)
            try {
                val encryptedLength = Math.addExact(plaintext.size, TAG_BYTES)
                val totalLength = Math.addExact(HEADER_BYTES, encryptedLength)
                if (totalLength > MAX_BACKUP_BYTES) throw TaskBackupTooLargeException()

                val random = SecureRandom()
                val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
                val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
                val header = encodeHeader(salt, nonce, encryptedLength)
                val keyBytes = deriveKey(password, salt)
                val ciphertext = try {
                    Cipher.getInstance("AES/GCM/NoPadding").run {
                        init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
                        updateAAD(header)
                        doFinal(plaintext)
                    }
                } finally {
                    keyBytes.fill(0)
                }
                return try {
                    ByteArrayOutputStream(totalLength).use { output ->
                        output.write(header)
                        output.write(ciphertext)
                        output.toByteArray()
                    }
                } finally {
                    ciphertext.fill(0)
                }
            } finally {
                plaintext.fill(0)
            }
        } finally {
            password.fill('\u0000')
        }
    }

    /** Consumes and clears [password]. No task is returned until the full GCM tag is verified. */
    fun decrypt(file: ByteArray, password: CharArray): TaskBackup {
        var plaintext: ByteArray? = null
        try {
            validatePassword(password)
            if (file.size !in (HEADER_BYTES + TAG_BYTES)..MAX_BACKUP_BYTES) {
                throw InvalidTaskBackupException("Invalid backup size")
            }
            val header = file.copyOfRange(0, HEADER_BYTES)
            val (salt, nonce, encryptedLength) = decodeHeader(header)
            if (encryptedLength != file.size - HEADER_BYTES || encryptedLength < TAG_BYTES) {
                throw InvalidTaskBackupException("Invalid encrypted data length")
            }

            val keyBytes = deriveKey(password, salt)
            plaintext = try {
                Cipher.getInstance("AES/GCM/NoPadding").run {
                    init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
                    updateAAD(header)
                    doFinal(file, HEADER_BYTES, encryptedLength)
                }
            } catch (badTag: AEADBadTagException) {
                throw InvalidTaskBackupException("Wrong password or damaged backup", badTag)
            } finally {
                keyBytes.fill(0)
            }
            return decodePayload(plaintext)
        } catch (invalid: InvalidTaskBackupException) {
            throw invalid
        } catch (failure: Exception) {
            throw InvalidTaskBackupException("Wrong password or damaged backup", failure)
        } finally {
            plaintext?.fill(0)
            password.fill('\u0000')
        }
    }

    private fun validatePassword(password: CharArray) {
        require(password.size in MIN_PASSWORD_LENGTH..1024 && password.any { !it.isWhitespace() }) {
            "Use a non-blank backup password of at least $MIN_PASSWORD_LENGTH characters"
        }
    }

    private fun validateInstallationId(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_INSTALLATION_ID_BYTES && value.isNotBlank())
    }

    private fun encodeHeader(salt: ByteArray, nonce: ByteArray, encryptedLength: Int): ByteArray =
        ByteArrayOutputStream(HEADER_BYTES).use { bytes ->
            DataOutputStream(bytes).use { out ->
                out.write(MAGIC)
                out.writeByte(FORMAT_VERSION)
                out.writeInt(PBKDF2_ITERATIONS)
                out.write(salt)
                out.write(nonce)
                out.writeInt(encryptedLength)
            }
            bytes.toByteArray()
        }

    private data class Header(val salt: ByteArray, val nonce: ByteArray, val encryptedLength: Int)

    private fun decodeHeader(header: ByteArray): Header {
        try {
            DataInputStream(ByteArrayInputStream(header)).use { input ->
                val magic = ByteArray(MAGIC.size).also(input::readFully)
                if (!magic.contentEquals(MAGIC)) throw InvalidTaskBackupException("Not a To-Do List backup")
                if (input.readUnsignedByte() != FORMAT_VERSION) throw InvalidTaskBackupException("Unsupported format")
                if (input.readInt() != PBKDF2_ITERATIONS) throw InvalidTaskBackupException("Unsupported KDF settings")
                val salt = ByteArray(SALT_BYTES).also(input::readFully)
                val nonce = ByteArray(NONCE_BYTES).also(input::readFully)
                return Header(salt, nonce, input.readInt())
            }
        } catch (invalid: InvalidTaskBackupException) {
            throw invalid
        } catch (failure: Exception) {
            throw InvalidTaskBackupException("Invalid backup header", failure)
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
            encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encodePayload(backup: TaskBackup): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(PAYLOAD_VERSION)
            writeString(out, backup.sourceInstallationId, MAX_INSTALLATION_ID_BYTES)
            out.writeInt(backup.tasks.size)
            val seen = HashSet<Long>(backup.tasks.size)
            backup.tasks.forEach { task ->
                require(task.id > 0 && seen.add(task.id)) { "Invalid or duplicate task ID" }
                require(task.title.isNotBlank()) { "Task title cannot be blank" }
                require(task.createdAt >= 0 && (task.completedAt == null || task.completedAt >= 0))
                require(task.isDone == (task.completedAt != null)) { "Invalid completion state" }
                out.writeLong(task.id)
                writeString(out, task.title, MAX_TITLE_BYTES)
                out.writeBoolean(task.isDone)
                out.writeLong(task.createdAt)
                out.writeBoolean(task.completedAt != null)
                task.completedAt?.let(out::writeLong)
                if (bytes.size() > MAX_BACKUP_BYTES - HEADER_BYTES - TAG_BYTES) {
                    throw TaskBackupTooLargeException()
                }
            }
        }
        return bytes.toByteArray()
    }

    private fun decodePayload(plaintext: ByteArray): TaskBackup {
        try {
            DataInputStream(ByteArrayInputStream(plaintext)).use { input ->
                if (input.readUnsignedByte() != PAYLOAD_VERSION) throw InvalidTaskBackupException("Unsupported payload")
                val installationId = readString(input, MAX_INSTALLATION_ID_BYTES)
                validateInstallationId(installationId)
                val count = input.readInt()
                if (count !in 0..MAX_TASKS) throw InvalidTaskBackupException("Invalid task count")

                val ids = HashSet<Long>(count)
                val tasks = ArrayList<Task>(count)
                repeat(count) {
                    val id = input.readLong()
                    if (id <= 0 || !ids.add(id)) throw InvalidTaskBackupException("Invalid task ID")
                    val title = readString(input, MAX_TITLE_BYTES)
                    if (title.isBlank()) throw InvalidTaskBackupException("Blank task title")
                    val done = input.readBoolean()
                    val createdAt = input.readLong()
                    val completedAt = if (input.readBoolean()) input.readLong() else null
                    if (createdAt < 0 || (completedAt != null && completedAt < 0) ||
                        done != (completedAt != null)
                    ) throw InvalidTaskBackupException("Invalid task timestamps or completion state")
                    tasks += Task(id, title, done, createdAt, completedAt)
                }
                if (input.available() != 0) throw InvalidTaskBackupException("Unexpected trailing payload data")
                return TaskBackup(installationId, tasks)
            }
        } catch (invalid: InvalidTaskBackupException) {
            throw invalid
        } catch (failure: Exception) {
            throw InvalidTaskBackupException("Invalid task payload", failure)
        }
    }

    private fun writeString(output: DataOutputStream, value: String, maxBytes: Int) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.isNotEmpty()) { "Text value is empty" }
        if (bytes.size > maxBytes) throw TaskBackupTooLargeException()
        output.writeInt(bytes.size)
        output.write(bytes)
    }

    private fun readString(input: DataInputStream, maxBytes: Int): String {
        val length = input.readInt()
        if (length !in 1..maxBytes || length > input.available()) throw InvalidTaskBackupException("Invalid text length")
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (failure: Exception) {
            throw InvalidTaskBackupException("Invalid UTF-8 text", failure)
        } finally {
            bytes.fill(0)
        }
    }
}
