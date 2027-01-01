package io.github.jeroenzzx.luxaeris

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.zip.ZipInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkTest {
    private val files = mapOf("a.txt" to "one".toByteArray(), "res/longer name.webp" to ByteArray(1_500_000) { it.toByte() }, "b" to ByteArray(0))

    private fun make(): Triple<ByteArray, ByteArray, ByteArray> {
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        var about = ByteArray(0)
        var mark = ByteArray(0)
        val apk = signed(archive(files), byteArrayOf(1, 2, 3), keys.public.encoded) { asked ->
            about = asked
            mark = Signature.getInstance("SHA256withECDSA").run { initSign(keys.private); update(asked); sign() }
            mark
        }
        assertTrue(Signature.getInstance("SHA256withECDSA").run { initVerify(keys.public); update(about); verify(mark) })
        return Triple(apk, about, mark)
    }

    @Test fun `the archive can be read back`() {
        // Java stops at the block with the signature only after all files.
        val found = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(archive(files).run { this.files + list + end(this.files.size) })).use { zip ->
            generateSequence { zip.nextEntry }.forEach { found[it.name] = zip.readBytes() }
        }
        assertEquals(files.keys, found.keys)
        files.forEach { (name, bytes) -> assertArrayEquals(bytes, found[name]) }
    }

    @Test fun `each file starts at a multiple of four`() {
        val all = ByteBuffer.wrap(archive(files).files).order(ByteOrder.LITTLE_ENDIAN)
        var at = 0
        files.values.forEach { bytes ->
            assertEquals(0x04034b50, all.getInt(at))
            val start = at + 30 + all.getShort(at + 26) + all.getShort(at + 28)
            assertEquals(0, start % 4)
            at = start + bytes.size
        }
    }

    @Test fun `the signature sits right before the list`() {
        val (apk, about, mark) = make()
        val all = ByteBuffer.wrap(apk).order(ByteOrder.LITTLE_ENDIAN)
        val list = all.getInt(apk.size - 6)
        assertEquals(0x02014b50, all.getInt(list))
        assertEquals("APK Sig Block 42", String(apk, list - 16, 16))
        val size = all.getLong(list - 24).toInt()
        val start = list - size - 8
        assertEquals(size.toLong(), all.getLong(start))
        assertEquals(0x7109871a, all.getInt(start + 16))
        // Signers, signer, and then what was signed.
        assertEquals(about.size, all.getInt(start + 28))
        assertArrayEquals(about, apk.copyOfRange(start + 32, start + 32 + about.size))
        assertArrayEquals(mark, apk.copyOfRange(start + 32 + about.size + 16, start + 32 + about.size + 16 + mark.size))
    }

    @Test fun `all parts of the XML fit together`() {
        val xml = binaryXml(listOf(Element("item", "component" to "é", "drawable" to "fold_000"), Element("scale", "factor" to "0.62")))
        val all = ByteBuffer.wrap(xml).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(xml.size, all.getInt(4))
        var at = 8
        val kinds = mutableListOf<Int>()
        while (at < xml.size) {
            kinds += all.getShort(at).toInt()
            at += all.getInt(at + 4)
        }
        assertEquals(xml.size, at)
        assertEquals(listOf(0x0001, 0x0102, 0x0102, 0x0103, 0x0102, 0x0103, 0x0103), kinds)
    }
}
