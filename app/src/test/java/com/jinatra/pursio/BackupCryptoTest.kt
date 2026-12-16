package com.jinatra.pursio

import com.jinatra.pursio.data.BackupCrypto
import org.junit.Assert.*
import org.junit.Test

class BackupCryptoTest {
    private val data = """{"app":"pursio","TxnE":[{"id":"1","amountMinor":1250}]}""".toByteArray()
    @Test fun roundTrip() {
        val blob = BackupCrypto.seal(data, "correct horse".toCharArray())
        assertArrayEquals(data, BackupCrypto.open(blob, "correct horse".toCharArray()))
    }
    @Test fun wrongPasswordFails() { assertNull(BackupCrypto.open(BackupCrypto.seal(data, "abcdefgh".toCharArray()), "abcdefgX".toCharArray())) }
    @Test fun tamperedFails() {
        val blob = BackupCrypto.seal(data, "abcdefgh".toCharArray()); blob[blob.size - 3] = (blob[blob.size - 3].toInt() xor 1).toByte()
        assertNull(BackupCrypto.open(blob, "abcdefgh".toCharArray()))
    }
    @Test fun notABackupFails() { assertNull(BackupCrypto.open("hello world, not a backup file at all....".toByteArray(), "x".toCharArray())) }
    @Test fun fileIsNotPlaintext() {
        val blob = BackupCrypto.seal(data, "abcdefgh".toCharArray())
        assertFalse(String(blob, Charsets.ISO_8859_1).contains("TxnE"))
    }
    @Test fun twoSealsDiffer() {
        val pw = "abcdefgh".toCharArray()
        assertFalse(BackupCrypto.seal(data, pw).contentEquals(BackupCrypto.seal(data, pw)))
    }
}

