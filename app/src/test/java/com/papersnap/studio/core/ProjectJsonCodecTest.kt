package com.papersnap.studio.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.util.Base64

class ProjectJsonCodecTest {

    @Test
    fun encodeDecode_roundTripsWebV2Schema() {
        val raw = byteArrayOf(1, 2, 3, 4, 5)
        val dataUri = ProjectJsonCodec.toJpegDataUri(raw) { Base64.getEncoder().encodeToString(it) }
        val input = listOf(
            PortablePageData(
                name = "Invoice 01",
                dataUri = dataUri,
                rot = 90,
                filter = EnhancementFilter.BW,
                contrast = 135,
                bright = 108,
                text = "Total due: $42.00"
            )
        )
        val json = ProjectJsonCodec.encodeProject(input)
        val decoded = ProjectJsonCodec.decodeProject(json)

        assertEquals(1, decoded.size)
        assertEquals("Invoice 01", decoded[0].name)
        assertEquals(90, decoded[0].rot)
        assertEquals(EnhancementFilter.BW, decoded[0].filter)
        assertEquals(135, decoded[0].contrast)
        assertEquals(108, decoded[0].bright)
        assertEquals("Total due: $42.00", decoded[0].text)

        val parsed = ProjectJsonCodec.parseDataUri(decoded[0].dataUri) { Base64.getDecoder().decode(it) }
        assertNotNull(parsed)
        assertEquals("image/jpeg", parsed!!.mimeType)
        assertArrayEquals(raw, parsed.bytes)
    }

    @Test
    fun normalizeRotation_snapsToRightAngles() {
        assertEquals(0, ProjectJsonCodec.normalizeRotation(0))
        assertEquals(0, ProjectJsonCodec.normalizeRotation(360))
        assertEquals(90, ProjectJsonCodec.normalizeRotation(90))
        assertEquals(180, ProjectJsonCodec.normalizeRotation(-180))
        assertEquals(270, ProjectJsonCodec.normalizeRotation(-90))
    }
}
