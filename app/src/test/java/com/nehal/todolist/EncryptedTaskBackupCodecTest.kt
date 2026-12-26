package com.nehal.todolist

import com.nehal.todolist.data.EncryptedTaskBackupCodec
import com.nehal.todolist.data.InvalidTaskBackupException
import com.nehal.todolist.data.Task
import com.nehal.todolist.data.TaskBackup
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EncryptedTaskBackupCodecTest {

    @Test
    fun encryptedBackupRoundTripsEnglishUrduBengaliHindiAndCompletionMetadata() {
        val tasks = listOf(
            Task(
                id = 17,
                title = "Private title: never write this in plaintext",
                createdAt = 1_700_000_000_000L,
            ),
            Task(
                id = 22,
                title = "مکتب، বাংলা, हिन्दी ✅ 📚",
                isDone = true,
                createdAt = 1_700_000_001_000L,
                completedAt = 1_700_000_002_000L,
            ),
        )
        val backup = TaskBackup("install-123456789", tasks)
        val password = "Long local backup password!".toCharArray()

        val encrypted = EncryptedTaskBackupCodec.encrypt(backup, password)
        assertArrayEquals(CharArray(password.size), password)
        assertFalse(String(encrypted, Charsets.UTF_8).contains(tasks[0].title))

        val decryptPassword = "Long local backup password!".toCharArray()
        val decoded = EncryptedTaskBackupCodec.decrypt(encrypted, decryptPassword)

        assertArrayEquals(CharArray(decryptPassword.size), decryptPassword)
        assertEquals(backup, decoded)
    }

    @Test
    fun wrongPasswordAndCiphertextTamperingAreRejected() {
        val encrypted = EncryptedTaskBackupCodec.encrypt(
            TaskBackup("install-123456789", listOf(Task(id = 1, title = "Secret task"))),
            "Long local backup password!".toCharArray(),
        )

        assertThrows(InvalidTaskBackupException::class.java) {
            EncryptedTaskBackupCodec.decrypt(encrypted, "Another wrong password".toCharArray())
        }

        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0x01).toByte()
        assertThrows(InvalidTaskBackupException::class.java) {
            EncryptedTaskBackupCodec.decrypt(tampered, "Long local backup password!".toCharArray())
        }
    }

    @Test
    fun invalidHeaderTruncationAndTrailingBytesAreRejected() {
        val encrypted = EncryptedTaskBackupCodec.encrypt(
            TaskBackup("install-123456789", emptyList()),
            "Long local backup password!".toCharArray(),
        )

        val invalidHeader = encrypted.copyOf().also { it[0] = 0 }
        assertThrows(InvalidTaskBackupException::class.java) {
            EncryptedTaskBackupCodec.decrypt(invalidHeader, "Long local backup password!".toCharArray())
        }
        assertThrows(InvalidTaskBackupException::class.java) {
            EncryptedTaskBackupCodec.decrypt(
                encrypted.copyOf(encrypted.size - 1),
                "Long local backup password!".toCharArray(),
            )
        }
        assertThrows(InvalidTaskBackupException::class.java) {
            EncryptedTaskBackupCodec.decrypt(
                encrypted + byteArrayOf(0),
                "Long local backup password!".toCharArray(),
            )
        }
    }

    @Test
    fun passwordMustMeetMinimumLengthAndIsClearedOnFailure() {
        val password = "too-short".toCharArray()
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedTaskBackupCodec.encrypt(TaskBackup("install-123456789", emptyList()), password)
        }
        assertArrayEquals(CharArray(password.size), password)
    }

    @Test
    fun emptyTaskListIsAValidEncryptedBackup() {
        val encrypted = EncryptedTaskBackupCodec.encrypt(
            TaskBackup("install-123456789", emptyList()),
            "Long local backup password!".toCharArray(),
        )
        assertTrue(
            EncryptedTaskBackupCodec.decrypt(encrypted, "Long local backup password!".toCharArray())
                .tasks.isEmpty(),
        )
    }
}
