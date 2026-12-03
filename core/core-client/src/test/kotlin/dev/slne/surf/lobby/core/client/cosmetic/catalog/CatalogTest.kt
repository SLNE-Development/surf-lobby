package dev.slne.surf.lobby.core.client.cosmetic.catalog

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CatalogTest {

    @Test
    fun `a snapshot orders by slot then sort order then id`() {
        val snapshot = CatalogSnapshot.of(
            listOf(
                cosmetic("b", CosmeticSlot.CHEST),
                cosmetic("z", CosmeticSlot.HEAD, sortOrder = 1),
                cosmetic("y", CosmeticSlot.HEAD, sortOrder = 1),
                cosmetic("x", CosmeticSlot.HEAD, sortOrder = 5),
                cosmetic("a", CosmeticSlot.HEAD, sortOrder = 2),
            )
        )
        assertEquals(listOf("y", "z", "a", "x", "b"), snapshot.all.map { it.id })
        assertEquals(listOf("y", "z", "a", "x"), snapshot.bySlot.getValue(CosmeticSlot.HEAD).map { it.id })
        assertTrue(snapshot.bySlot.getValue(CosmeticSlot.PET).isEmpty())
    }

    @Test
    fun `a later entry with the same id wins`() {
        val snapshot = CatalogSnapshot.of(listOf(cosmetic("hat", sortOrder = 1), cosmetic("hat", sortOrder = 9)))
        assertEquals(9, snapshot["hat"]?.sortOrder)
        assertEquals(1, snapshot.all.size)
    }

    @Test
    fun `entries are replaced and removed without touching the others`() {
        val snapshot = CatalogSnapshot.of(listOf(cosmetic("a"), cosmetic("b")))
        val replaced = snapshot.with(cosmetic("a", CosmeticSlot.BACK))
        assertEquals(CosmeticSlot.BACK, replaced["a"]?.slot)
        assertTrue(replaced.bySlot.getValue(CosmeticSlot.HEAD).none { it.id == "a" })

        val removed = replaced.without("b")
        assertNull(removed["b"])
        assertSame(removed, removed.without("missing"))
    }

    @Test
    fun `the cached catalog notifies listeners about every change`() {
        val changes = mutableListOf<CatalogChange>()
        val listener = CosmeticCatalogListener { changes += it }
        CosmeticCatalog.addListener(listener)
        try {
            CosmeticCatalog.replaceAll(listOf(cosmetic("a"), cosmetic("b")))
            assertTrue(CosmeticCatalog.isLoaded)
            CosmeticCatalog.replaceEntry("a", cosmetic("a", CosmeticSlot.FEET))
            CosmeticCatalog.replaceEntry("b", null)

            assertEquals(3, changes.size)
            assertTrue(changes[0] is CatalogChange.Reloaded)
            val changed = changes[1] as CatalogChange.EntryChanged
            assertEquals(CosmeticSlot.HEAD, changed.previous?.slot)
            assertEquals(CosmeticSlot.FEET, changed.current?.slot)
            assertNull((changes[2] as CatalogChange.EntryChanged).current)
            assertNull(CosmeticCatalog["b"])
            assertEquals(listOf("a"), CosmeticCatalog.bySlot(CosmeticSlot.FEET).map { it.id })
        } finally {
            CosmeticCatalog.removeListener(listener)
        }
    }

    @Test
    fun `a change affects one entry or everything`() {
        val entry = CatalogChange.EntryChanged("a", null, null)
        assertTrue(entry.affects("a"))
        assertFalse(entry.affects("b"))
        assertTrue(CatalogChange.Reloaded(CatalogSnapshot.EMPTY, CatalogSnapshot.EMPTY).affects("b"))
    }

    @Test
    fun `a change names the entries it removed`() {
        val before = CatalogSnapshot.of(listOf(cosmetic("a"), cosmetic("b")))
        val after = CatalogSnapshot.of(listOf(cosmetic("b"), cosmetic("c")))
        assertEquals(setOf("a"), CatalogChange.Reloaded(before, after).removed)
        assertEquals(setOf("a"), CatalogChange.EntryChanged("a", cosmetic("a"), null).removed)
        assertEquals(emptySet<String>(), CatalogChange.EntryChanged("a", cosmetic("a"), cosmetic("a")).removed)
        assertEquals(emptySet<String>(), CatalogChange.EntryChanged("a", null, cosmetic("a")).removed)
    }

    @Test
    fun `loading retries with a growing delay up to a minute`() {
        assertEquals(5.seconds, CosmeticCatalog.retryDelay(0))
        assertEquals(10.seconds, CosmeticCatalog.retryDelay(1))
        assertEquals(40.seconds, CosmeticCatalog.retryDelay(3))
        assertEquals(1.minutes, CosmeticCatalog.retryDelay(4))
        assertEquals(1.minutes, CosmeticCatalog.retryDelay(100))
    }
}
