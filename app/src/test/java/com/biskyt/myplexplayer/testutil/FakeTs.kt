package com.biskyt.myplexplayer.testutil

import java.io.ByteArrayOutputStream

/**
 * An MPEG-TS file that the player can read and skip in, made in memory: [seconds] of silent MPEG audio, each frame in
 * a packet of its own with the file's clock (PCR), as a provider's catch-up file has. The tests have no real stream
 * (a provider's is its own), and catch-up's skips read the file's clock.
 */
fun fakeTs(seconds: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val counters = HashMap<Int, Int>()
    fun packet(pid: Int, start: Boolean, adaptation: ByteArray?, payload: ByteArray) {
        val cc = counters.getOrDefault(pid, 0)
        counters[pid] = (cc + 1) and 0x0F
        out.write(SYNC)
        out.write((if (start) 0x40 else 0) or (pid shr 8))
        out.write(pid and 0xFF)
        out.write((if (adaptation != null) 0x30 else 0x10) or cc)
        adaptation?.let(out::write)
        out.write(payload)
        // A section's packet is filled to its end.
        repeat(PACKET - 4 - (adaptation?.size ?: 0) - payload.size) { out.write(0xFF) }
    }
    val frames = seconds * 1_000 / FRAME_MS
    for (frame in 0 until frames) {
        if (frame % TABLES_EVERY == 0) {
            packet(0, true, null, section(0x00, byteArrayOf(0x00, 0x01, 0xF0.toByte(), 0x00)))
            // The clock is on the audio's packets. One stream: MPEG audio.
            packet(
                PMT,
                true,
                null,
                section(0x02, byteArrayOf(0xE1.toByte(), 0x00, 0xF0.toByte(), 0x00, 0x03, 0xE1.toByte(), 0x00, 0xF0.toByte(), 0x00))
            )
        }
        val pts = FIRST_PTS + frame * FRAME_MS * TICKS_PER_MS
        packet(AUDIO, true, clock(pts - CLOCK_LEAD), pes(pts) + FRAME)
    }
    return out.toByteArray()
}

private const val SYNC = 0x47
private const val PACKET = 188
private const val PMT = 0x1000
private const val AUDIO = 0x0100
private const val TICKS_PER_MS = 90L

/** One frame of MPEG-1 Layer II at 32 kHz and 32 kbit/s: 144 bytes, 36 ms. */
private const val FRAME_MS = 36
private const val FRAME_BYTES = 144
private val FRAME = ByteArray(FRAME_BYTES).also {
    it[0] = 0xFF.toByte()
    it[1] = 0xFD.toByte()
    it[2] = 0x18
    it[3] = 0xC0.toByte()
}

/** The tables about each second. */
private const val TABLES_EVERY = 25
private const val FIRST_PTS = 900_000L
private const val CLOCK_LEAD = 45_000L

/** An adaptation field with the clock [ticks], which fills the packet up to its payload (a PES header and a frame). */
private fun clock(ticks: Long): ByteArray {
    val size = PACKET - 4 - PES_HEADER - FRAME_BYTES
    val field = ByteArray(size) { 0xFF.toByte() }
    field[0] = (size - 1).toByte()
    field[1] = 0x10
    field[2] = (ticks shr 25).toByte()
    field[3] = (ticks shr 17).toByte()
    field[4] = (ticks shr 9).toByte()
    field[5] = (ticks shr 1).toByte()
    field[6] = ((ticks and 1 shl 7) or 0x7E).toByte()
    field[7] = 0
    return field
}

private const val PES_HEADER = 14

/** The header of an audio PES packet with the time [pts]. */
private fun pes(pts: Long): ByteArray {
    val length = 3 + 5 + FRAME_BYTES
    return byteArrayOf(
        0, 0, 1, 0xC0.toByte(), (length shr 8).toByte(), length.toByte(), 0x80.toByte(), 0x80.toByte(), 5,
        (0x21 or (pts shr 29 and 0x0E).toInt()).toByte(),
        (pts shr 22).toByte(),
        (0x01 or (pts shr 14 and 0xFE).toInt()).toByte(),
        (pts shr 7).toByte(),
        (0x01 or (pts shl 1 and 0xFE).toInt()).toByte()
    )
}

/** A table's section (a PAT or a PMT of program 1) with its [body], after the pointer that starts the packet. */
private fun section(tableId: Int, body: ByteArray): ByteArray {
    val length = 5 + body.size + 4
    val head = byteArrayOf(tableId.toByte(), (0xB0 or (length shr 8)).toByte(), length.toByte(), 0x00, 0x01, 0xC1.toByte(), 0x00, 0x00)
    val data = head + body
    val crc = crc(data)
    return byteArrayOf(0) + data + byteArrayOf((crc shr 24).toByte(), (crc shr 16).toByte(), (crc shr 8).toByte(), crc.toByte())
}

/** MPEG's CRC-32 (not zip's: the bits are not reflected). */
private fun crc(data: ByteArray): Int {
    var crc = -1
    for (b in data) {
        crc = crc xor (b.toInt() shl 24)
        repeat(8) { crc = if (crc < 0) (crc shl 1) xor 0x04C11DB7 else crc shl 1 }
    }
    return crc
}
