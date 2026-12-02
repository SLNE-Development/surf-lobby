package dev.slne.surf.lobby.core.client.cosmetic.access

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticStyle
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.variant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ResolvedCosmeticTest {
    private val red = CosmeticColor.fromHex("#FF0000")
    private val white = CosmeticColor.fromHex("#FFFFFF")
    private val gold = variant("hat", "gold", model = "surf:hat_gold", tintable = false)
    private val hat = cosmetic("hat", tintable = true, defaultColor = white, variants = listOf(gold))

    @Test
    fun `without a style the base and its default colour are shown`() {
        val resolved = ResolvedCosmetic.resolve(hat, null) { true }
        assertNull(resolved.variant)
        assertEquals("surf:hat", resolved.model)
        assertEquals(white, resolved.color)
        assertEquals("cosmetic.catalog.hat.name", resolved.displayName("de"))
    }

    @Test
    fun `the chosen colour wins over the default`() {
        val resolved = ResolvedCosmetic.resolve(hat, CosmeticStyle("hat", color = red)) { true }
        assertEquals(red, resolved.color)
    }

    @Test
    fun `a usable variant replaces model and tintability`() {
        val resolved = ResolvedCosmetic.resolve(hat, CosmeticStyle("hat", "gold", red)) { true }
        assertEquals(gold, resolved.variant)
        assertEquals("surf:hat_gold", resolved.model)
        assertNull(resolved.color)
        assertEquals("cosmetic.catalog.hat.gold.name", resolved.displayName("de"))
    }

    @Test
    fun `an unusable or unknown variant falls back to the base`() {
        assertNull(ResolvedCosmetic.resolve(hat, CosmeticStyle("hat", "gold")) { false }.variant)
        assertNull(ResolvedCosmetic.resolve(hat, CosmeticStyle("hat", "gone")) { true }.variant)
        assertEquals("surf:hat", ResolvedCosmetic.resolve(hat, CosmeticStyle("hat", "gold", red)) { false }.model)
    }

    @Test
    fun `a variant without a model keeps the base model`() {
        val plain = variant("hat", "plain", tintable = true)
        val withPlain = hat.copy(variants = listOf(plain))
        val resolved = ResolvedCosmetic.resolve(withPlain, CosmeticStyle("hat", "plain", red)) { true }
        assertEquals("surf:hat", resolved.model)
        assertEquals(red, resolved.color)
    }
}
