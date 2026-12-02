package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CosmeticColorTest {

    @Test
    fun `parse accepts six hex digits in any case with or without hash`() {
        assertEquals(0xFF8800, CosmeticColor.parse("#ff8800")?.rgb)
        assertEquals(0xFF8800, CosmeticColor.parse("FF8800")?.rgb)
        assertEquals(0xFF8800, CosmeticColor.parse("  #Ff8800 ")?.rgb)
    }

    @Test
    fun `parse rejects short forms alpha names and garbage`() {
        listOf("#f80", "#ff8800aa", "red", "", "#", "#gg0000", "##ff8800", "ff 8800").forEach {
            assertNull(CosmeticColor.parse(it), it)
        }
    }

    @Test
    fun `hex form is canonical upper case with leading zeros`() {
        assertEquals("#FF8800", CosmeticColor.parse("#ff8800")?.toHex())
        assertEquals("#000001", CosmeticColor.of(1).toHex())
        assertEquals("#000000", CosmeticColor.of(0, 0, 0).toString())
        assertTrue(CosmeticColor.isCanonical(CosmeticColor.of(0xABCDEF).toHex()))
    }

    @Test
    fun `canonical check matches the database format only`() {
        assertTrue(CosmeticColor.isCanonical("#A0B1C2"))
        assertFalse(CosmeticColor.isCanonical("#a0b1c2"))
        assertFalse(CosmeticColor.isCanonical("A0B1C2"))
    }

    @Test
    fun `channels are split and joined`() {
        val color = CosmeticColor.of(0x12, 0x34, 0x56)
        assertEquals(0x123456, color.rgb)
        assertEquals(0x12, color.red)
        assertEquals(0x34, color.green)
        assertEquals(0x56, color.blue)
    }

    @Test
    fun `out of range values are rejected`() {
        assertThrows<IllegalArgumentException> { CosmeticColor.of(0x1000000) }
        assertThrows<IllegalArgumentException> { CosmeticColor.of(-1) }
        assertThrows<IllegalArgumentException> { CosmeticColor.of(256, 0, 0) }
        assertThrows<IllegalArgumentException> { CosmeticColor.fromHex("nope") }
    }
}
