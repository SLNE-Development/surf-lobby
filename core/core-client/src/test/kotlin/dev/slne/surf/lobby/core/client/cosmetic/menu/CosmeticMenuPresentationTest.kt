package dev.slne.surf.lobby.core.client.cosmetic.menu

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticRarity
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.NOW
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.variant
import dev.slne.surf.lobby.core.client.cosmetic.access.Usability
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

class CosmeticMenuPresentationTest {

    private fun plain(component: Component): String = buildString {
        if (component is TextComponent) append(component.content())
        component.children().forEach { append(plain(it)) }
    }

    private fun plain(lines: List<Component>) = lines.map(::plain)

    // ------------------------------------------------------------------ states

    @Test
    fun `usable entries are worn or owned`() {
        val hat = cosmetic("hat")
        assertEquals(EntryState.WORN, CosmeticMenuStates.entry(hat, Usability.USABLE, equipped = true, NOW))
        assertEquals(EntryState.OWNED, CosmeticMenuStates.entry(hat, Usability.USABLE, equipped = false, NOW))
    }

    @Test
    fun `locked entries follow their unlock type`() {
        assertEquals(EntryState.PURCHASABLE, CosmeticMenuStates.entry(cosmetic("a", unlockType = UnlockType.PURCHASE), Usability.LOCKED, false, NOW))
        assertEquals(EntryState.PLAYTIME, CosmeticMenuStates.entry(cosmetic("b", unlockType = UnlockType.PLAYTIME), Usability.LOCKED, false, NOW))
        assertEquals(EntryState.GRANT_ONLY, CosmeticMenuStates.entry(cosmetic("c", unlockType = UnlockType.GRANT), Usability.LOCKED, false, NOW))
        assertEquals(EntryState.PREMIUM, CosmeticMenuStates.entry(cosmetic("d", unlockType = UnlockType.PREMIUM), Usability.PREMIUM_REQUIRED, false, NOW))
        assertEquals(EntryState.NOT_AVAILABLE, CosmeticMenuStates.entry(cosmetic("e"), Usability.NO_PERMISSION, false, NOW))
    }

    @Test
    fun `drafts are hidden and switched off entries disabled`() {
        assertEquals(EntryState.HIDDEN, CosmeticMenuStates.entry(cosmetic("a", published = false), Usability.INACTIVE, false, NOW))
        assertEquals(EntryState.DISABLED, CosmeticMenuStates.entry(cosmetic("a", enabled = false), Usability.INACTIVE, true, NOW))
    }

    @Test
    fun `purchases outside the sale window are not available`() {
        val seasonal = cosmetic("snow", unlockType = UnlockType.PURCHASE, availableFrom = NOW.plus(Duration.ofDays(1)))
        assertEquals(EntryState.NOT_AVAILABLE, CosmeticMenuStates.entry(seasonal, Usability.LOCKED, false, NOW))
        assertEquals(SaleWindow.NOT_YET, SaleWindow.of(seasonal, NOW))

        val over = cosmetic("old", unlockType = UnlockType.PURCHASE, availableUntil = NOW.minusSeconds(1))
        assertEquals(SaleWindow.OVER, SaleWindow.of(over, NOW))
        assertEquals(SaleWindow.OPEN, SaleWindow.of(cosmetic("x"), NOW))
    }

    @Test
    fun `variants need the base and their own unlock`() {
        val hat = cosmetic("hat", unlockType = UnlockType.PURCHASE)
        val gold = variant("hat", "gold", unlockType = UnlockType.PURCHASE)
        assertEquals(VariantState.BASE_LOCKED, CosmeticMenuStates.variant(hat, gold, false, false, false, NOW))
        assertEquals(VariantState.PURCHASABLE, CosmeticMenuStates.variant(hat, gold, true, false, false, NOW))
        assertEquals(VariantState.SELECTED, CosmeticMenuStates.variant(hat, gold, true, true, true, NOW))
        assertEquals(VariantState.UNLOCKED, CosmeticMenuStates.variant(hat, gold, true, true, false, NOW))
        assertEquals(VariantState.HIDDEN, CosmeticMenuStates.variant(hat, gold.copy(published = false), true, true, false, NOW))
        assertEquals(VariantState.SELECTED, CosmeticMenuStates.base(EntryState.WORN, selected = true))
    }

    // ------------------------------------------------------------------ filter and paging

    @Test
    fun `the filter starts with owned and cycles through all three`() {
        assertEquals(MenuFilter.OWNED, MenuFilter.DEFAULT)
        assertEquals(MenuFilter.ALL, MenuFilter.OWNED.next())
        assertEquals(MenuFilter.MISSING, MenuFilter.ALL.next())
        assertEquals(MenuFilter.OWNED, MenuFilter.MISSING.next())
        assertTrue(MenuFilter.MISSING.matches(owned = false))
        assertFalse(MenuFilter.OWNED.matches(owned = false))
    }

    @Test
    fun `paging splits and clamps`() {
        val entries = (1..30).toList()
        assertEquals(2, MenuPaging.pageCount(30, 28))
        assertEquals(1, MenuPaging.pageCount(0, 28))
        assertEquals(1, MenuPaging.pageCount(28, 28))
        assertEquals(listOf(29, 30), MenuPaging.page(entries, 1, 28))
        assertEquals(listOf(29, 30), MenuPaging.page(entries, 5, 28))
        assertEquals(28, MenuPaging.page(entries, -1, 28).size)
        assertTrue(MenuPaging.hasNext(0, 30, 28))
        assertFalse(MenuPaging.hasNext(1, 30, 28))
        assertFalse(MenuPaging.hasPrevious(0))
    }

    // ------------------------------------------------------------------ texts

    @Test
    fun `playtime progress is formatted like the canvas`() {
        val progress = PlaytimeProgress(734, 1000)
        assertEquals(73, progress.percent)
        assertEquals(7, progress.filledSegments())
        assertEquals("734 / 1.000 h", CosmeticMenuTexts.hours("de", progress))
        assertEquals("▮▮▮▮▮▮▮▮▮▮ 73 %", plain(CosmeticMenuTexts.progressBar(progress)))
        assertEquals(100, PlaytimeProgress(2000, 1000).percent)
    }

    @Test
    fun `titles show the progress`() {
        assertEquals("Garderobe · 87/160 gesammelt", CosmeticMenuTexts.wardrobeTitle("de", Progress(87, 160)))
        assertEquals("Kopf · 7/18 · Seite 1/2", CosmeticMenuTexts.categoryTitle("de", CosmeticSlot.HEAD, Progress(7, 18), 0, 2))
        assertEquals("Kochmütze › Varianten (2/4)", CosmeticMenuTexts.variantsTitle("de", "Kochmütze", Progress(2, 4)))
        assertEquals(Progress(3, 5), Progress(1, 2) + Progress(2, 3))
    }

    @Test
    fun `a worn entry offers to take it off`() {
        val lore = plain(
            CosmeticMenuTexts.entryLore(
                "de",
                CosmeticMenuTexts.EntryLore(
                    rarity = CosmeticRarity.RARE,
                    description = "Ab in die Küche.",
                    unlockType = UnlockType.PURCHASE,
                    state = EntryState.WORN,
                    variantCount = 4,
                    unlockedVariants = 2,
                    wornVariantName = "Basis",
                    rightClickHint = CosmeticMenuTexts.VARIANTS_AND_COLOR,
                )
            )
        )
        assertEquals(
            listOf("Selten", "Ab in die Küche.", "4 Varianten · 2 freigeschaltet", "", "✔ Getragen: Basis",
                "Linksklick: Ablegen", "Rechtsklick: Varianten und Färben"),
            lore,
        )
    }

    @Test
    fun `a purchasable entry shows price and what is missing`() {
        val enough = plain(
            CosmeticMenuTexts.entryLore(
                "de",
                CosmeticMenuTexts.EntryLore(CosmeticRarity.COMMON, "Yeehaw.", UnlockType.PURCHASE, EntryState.PURCHASABLE, price = 250, balance = 1250)
            )
        )
        assertEquals(listOf("Gewöhnlich", "Yeehaw.", "", "Preis: ✦ 250 (≈ 2,50 €)", "Klicken zum Kaufen"), enough)

        val missing = plain(
            CosmeticMenuTexts.entryLore(
                "de",
                CosmeticMenuTexts.EntryLore(CosmeticRarity.EPIC, "", UnlockType.PURCHASE, EntryState.PURCHASABLE, price = 1400, balance = 1250)
            )
        )
        assertEquals(
            listOf("Episch", "", "Preis: ✦ 1.400 (≈ 14,00 €)", "Dir fehlen ✦ 150", "Klicken: Link zum Shop im Chat"),
            missing,
        )
    }

    @Test
    fun `locked entries explain how to get them`() {
        val playtime = plain(
            CosmeticMenuTexts.entryLore(
                "de",
                CosmeticMenuTexts.EntryLore(CosmeticRarity.LEGENDARY, "", UnlockType.PLAYTIME, EntryState.PLAYTIME, requiredHours = 1000, currentHours = 734)
            )
        )
        assertEquals(listOf("Legendär", "", "Fortschritt: 734 / 1.000 h", "▮▮▮▮▮▮▮▮▮▮ 73 %", "Wird automatisch freigeschaltet."), playtime)

        val premium = plain(
            CosmeticMenuTexts.entryLore("de", CosmeticMenuTexts.EntryLore(CosmeticRarity.EPIC, "", UnlockType.PREMIUM, EntryState.PREMIUM))
        )
        assertEquals(listOf("Episch · Premium", "", "★ Mit Premium verfügbar", "Klicken: Link zum Shop im Chat"), premium)

        val disabled = plain(
            CosmeticMenuTexts.entryLore("de", CosmeticMenuTexts.EntryLore(CosmeticRarity.COMMON, "", UnlockType.FREE, EntryState.DISABLED, owned = true))
        )
        assertEquals(listOf("Gewöhnlich", "", "Vorübergehend deaktiviert", "Du besitzt es weiterhin."), disabled)

        val grant = plain(
            CosmeticMenuTexts.entryLore(
                "de",
                CosmeticMenuTexts.EntryLore(CosmeticRarity.LEGENDARY, "", UnlockType.GRANT, EntryState.GRANT_ONLY, unlockHint = "Wird beim Bauevent vergeben", trophy = true)
            )
        )
        assertEquals(listOf("Trophäe · Legendär", "", "Wird beim Bauevent vergeben"), grant)
    }

    @Test
    fun `variants show selection and colour`() {
        val lore = plain(
            CosmeticMenuTexts.variantLore(
                "de",
                CosmeticMenuTexts.VariantLore(
                    base = true, baseName = "Kochmütze", tintable = true, description = "", state = VariantState.SELECTED,
                    color = CosmeticColor.fromHex("#2AA198"),
                )
            )
        )
        assertEquals(listOf("Basis · einfärbbar", "Farbe: ■ #2AA198", "", "✔ Ausgewählt", "Färben: Farbstoff unten"), lore)

        val locked = plain(
            CosmeticMenuTexts.variantLore(
                "de",
                CosmeticMenuTexts.VariantLore(base = false, baseName = "Kochmütze", tintable = false, description = "", state = VariantState.BASE_LOCKED)
            )
        )
        assertEquals(listOf("Variante · nicht einfärbbar", "", "Schalte zuerst Kochmütze frei."), locked)
    }

    @Test
    fun `categories count what was collected`() {
        val lore = plain(CosmeticMenuTexts.categoryLore("de", CosmeticSlot.HEAD, Progress(7, 18), "Zylinder"))
        assertEquals(listOf("Hüte, Mützen, Kronen", "", "7 von 18 gesammelt", "Getragen: Zylinder", "", "Klicken zum Öffnen"), lore)
        assertEquals(Progress(2, 3), Progress.of(listOf(1, 2, 3)) { it > 1 })
    }

    @Test
    fun `outfits list their items and skipped ones`() {
        val line = CosmeticMenuTexts.outfitLine("de", CosmeticMenuTexts.OutfitLine(CosmeticSlot.HEAD, "Kochmütze", "Hoch", CosmeticColor.fromHex("#FFFFFF")))
        assertEquals("Kopf: Kochmütze · Hoch ■", plain(line))
        assertEquals(
            "✦ Garderobe | Outfit Küchenchef angezogen. Übersprungen: Feenflügel (nicht verfügbar).",
            plain(CosmeticMenuTexts.outfitApplied("de", "Küchenchef", listOf("Feenflügel"))),
        )
    }

    @Test
    fun `names typed into dialogs are checked`() {
        assertEquals(MenuInputs.NameInput.Valid("Rusty"), MenuInputs.petName("  Rusty "))
        assertEquals(MenuInputs.NameInput.Valid(null), MenuInputs.petName("   "))
        assertTrue(MenuInputs.petName("a".repeat(17)) is MenuInputs.NameInput.Invalid)
        assertTrue(MenuInputs.petName("§cRot") is MenuInputs.NameInput.Invalid)
        assertTrue(MenuInputs.outfitName("") is MenuInputs.NameInput.Invalid)
        assertEquals(MenuInputs.NameInput.Valid("Ballonfahrt"), MenuInputs.outfitName("Ballonfahrt"))
    }
}
