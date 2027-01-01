package io.github.jeroenzzx.luxaeris

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32

/*
 * Just enough to put together a small app with only pictures in it: the XML as Android reads it, the archive and the
 * signature (APK Signature Scheme v2). Nothing here needs Android itself.
 */

/** An element without anything inside it. */
internal class Element(val name: String, vararg val attributes: Pair<String, String>)

private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

/** `<resources>` with [elements] in it, in the binary form of Android. All values are plain text. */
internal fun binaryXml(elements: List<Element>): ByteArray {
    val index = LinkedHashMap<String, Int>()
    fun of(text: String) = index.getOrPut(text) { index.size }
    val root = Element("resources")
    (listOf(root) + elements).forEach { element ->
        of(element.name)
        element.attributes.forEach { (name, value) -> of(name); of(value) }
    }
    // The strings, in UTF-16: the length, the letters and a zero.
    val texts = index.keys.map { text -> little(4 + 2 * text.length).apply { putShort(text.length.toShort()); text.forEach(::putChar); putShort(0) }.array() }
    val letters = texts.sumOf { it.size }.let { it + 3 and -4 }
    val pool = little(28 + 4 * texts.size + letters).apply {
        putShort(0x0001).putShort(28).putInt(capacity())
        putInt(texts.size).putInt(0).putInt(0).putInt(28 + 4 * texts.size).putInt(0)
        texts.fold(0) { at, text -> putInt(at); at + text.size }
        texts.forEach(::put)
    }.array()

    fun start(element: Element) = little(36 + 20 * element.attributes.size).apply {
        putShort(0x0102).putShort(16).putInt(capacity()).putInt(1).putInt(-1)
        putInt(-1).putInt(of(element.name)).putShort(20).putShort(20).putShort(element.attributes.size.toShort()).putShort(0).putShort(0).putShort(0)
        element.attributes.forEach { (name, value) ->
            putInt(-1).putInt(of(name)).putInt(of(value)).putShort(8).put(0).put(3).putInt(of(value))
        }
    }.array()

    fun end(element: Element) = little(24).apply {
        putShort(0x0103).putShort(16).putInt(24).putInt(1).putInt(-1).putInt(-1).putInt(of(element.name))
    }.array()

    val body = listOf(pool, start(root)) + elements.flatMap { listOf(start(it), end(it)) } + listOf(end(root))
    val size = 8 + body.sumOf { it.size }
    return little(size).apply { putShort(0x0003).putShort(8).putInt(size); body.forEach(::put) }.array()
}

/** An archive in its three parts, which the signature needs apart. */
internal class Archive(val files: ByteArray, val list: ByteArray, private val count: Int) {
    /** The end, for a list that begins at [start]. */
    fun end(start: Int): ByteArray = little(22).apply {
        putInt(0x06054b50).putShort(0).putShort(0).putShort(count.toShort()).putShort(count.toShort()).putInt(list.size).putInt(start).putShort(0)
    }.array()
}

/** All files as they are, not made smaller: the pictures already are, and Android wants the table of resources like this. */
internal fun archive(files: Map<String, ByteArray>): Archive {
    val out = ByteArrayOutputStream()
    val list = ByteArrayOutputStream()
    files.forEach { (path, bytes) ->
        val name = path.toByteArray()
        val at = out.size()
        // Each file starts at a multiple of four.
        val spare = -(at + 30 + name.size) and 3
        val crc = CRC32().apply { update(bytes) }.value.toInt()
        // What both the file and the list say about it. The date is 1 January 1981.
        fun ByteBuffer.about() = putShort(10).putShort(0).putShort(0).putShort(0).putShort(0x0221).putInt(crc).putInt(bytes.size).putInt(bytes.size).putShort(name.size.toShort())
        out.write(little(30).apply { putInt(0x04034b50).about().putShort(spare.toShort()) }.array())
        out.write(name)
        out.write(ByteArray(spare))
        out.write(bytes)
        list.write(little(46).apply { putInt(0x02014b50).putShort(10).about().putShort(0).putShort(0).putShort(0).putShort(0).putInt(0).putInt(at) }.array())
        list.write(name)
    }
    return Archive(out.toByteArray(), list.toByteArray(), files.size)
}

/** With the length in front, as everywhere in the signature. */
private fun sized(vararg parts: ByteArray): ByteArray =
    little(4 + parts.sumOf { it.size }).apply { putInt(parts.sumOf { it.size }); parts.forEach(::put) }.array()

private fun number(value: Int): ByteArray = little(4).putInt(value).array()

/** ECDSA with SHA-256. */
private const val WAY = 0x0201

/**
 * The [archive] as an app that Android installs. [certificate] and [key] are the public half of the key that [sign] signs
 * with, as SHA256withECDSA.
 */
internal fun signed(archive: Archive, certificate: ByteArray, key: ByteArray, sign: (ByteArray) -> ByteArray): ByteArray {
    // For the signature the list begins where its own block will come.
    val digest = digestOf(listOf(archive.files, archive.list, archive.end(archive.files.size)))
    val about = sized(sized(number(WAY), sized(digest))) + sized(sized(certificate)) + sized()
    val signer = sized(about) + sized(sized(number(WAY), sized(sign(about)))) + sized(key)
    val block = sized(sized(signer))
    val size = 8L + 4 + block.size + 8 + 16
    val whole = little(size.toInt() + 8).apply {
        putLong(size).putLong(4L + block.size).putInt(0x7109871a).put(block).putLong(size).put("APK Sig Block 42".toByteArray())
    }.array()
    return archive.files + whole + archive.list + archive.end(archive.files.size + whole.size)
}

/** One digest over the digests of each megabyte. */
private fun digestOf(parts: List<ByteArray>): ByteArray {
    val sha = MessageDigest.getInstance("SHA-256")
    val pieces = parts.flatMap { part ->
        (part.indices step MEGABYTE).map { from ->
            val size = minOf(MEGABYTE, part.size - from)
            sha.update(0xa5.toByte())
            sha.update(number(size))
            sha.update(part, from, size)
            sha.digest()
        }
    }
    sha.update(0x5a)
    sha.update(number(pieces.size))
    pieces.forEach(sha::update)
    return sha.digest()
}

private const val MEGABYTE = 1 shl 20
