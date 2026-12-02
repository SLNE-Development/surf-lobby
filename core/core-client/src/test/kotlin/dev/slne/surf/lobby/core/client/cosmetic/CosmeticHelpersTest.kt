package dev.slne.surf.lobby.core.client.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.GadgetDetails
import dev.slne.surf.lobby.api.cosmetic.model.GadgetType
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import dev.slne.surf.lobby.core.client.cosmetic.color.CosmeticColors
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CooldownResult
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CooldownTracker
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CosmeticCooldowns
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.permission.CosmeticPermissions
import dev.slne.surf.lobby.core.client.currency.Funken
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.util.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class CosmeticHelpersTest {

    @Test
    fun `a cooldown blocks until it ran out`() {
        var now = 0L
        val tracker = CooldownTracker { now }
        val player = UUID.randomUUID()

        assertEquals(CooldownResult.Ready, tracker.tryUse(player, "confetti", 10.seconds))
        now = 4_000
        assertEquals(CooldownResult.CoolingDown(6.seconds), tracker.tryUse(player, "confetti", 10.seconds))
        assertEquals(6.seconds, tracker.remaining(player, "confetti"))
        assertEquals(CooldownResult.Ready, tracker.tryUse(player, "firework", 10.seconds))
        now = 10_000
        assertEquals(CooldownResult.Ready, tracker.tryUse(player, "confetti", 10.seconds))

        tracker.clear(player)
        assertEquals(Duration.ZERO, tracker.remaining(player, "confetti"))
    }

    @Test
    fun `gadget cooldowns come from the catalog with a default`() {
        val confetti = cosmetic("confetti", CosmeticSlot.GADGET).copy(gadget = GadgetDetails(GadgetType.CONFETTI, 3))
        val none = cosmetic("snow", CosmeticSlot.GADGET).copy(gadget = GadgetDetails(GadgetType.SNOWBALL, 0))
        assertEquals(3.seconds, CosmeticCooldowns.gadgetCooldown(confetti))
        assertEquals(CosmeticCooldowns.DEFAULT_GADGET_COOLDOWN, CosmeticCooldowns.gadgetCooldown(none))
        assertEquals(10.seconds, CosmeticCooldowns.EMOTE_COOLDOWN)
    }

    @Test
    fun `recent colours keep the newest first without duplicates`() {
        val red = CosmeticColor.fromHex("#FF0000")
        val blue = CosmeticColor.fromHex("#0000FF")
        assertEquals(listOf(red), CosmeticColors.remember(emptyList(), red))
        assertEquals(listOf(blue, red), CosmeticColors.remember(listOf(red), blue))
        assertEquals(listOf(red, blue), CosmeticColors.remember(listOf(blue, red), red))
        assertEquals(2, CosmeticColors.remember(listOf(blue, red), CosmeticColor.of(1), limit = 2).size)
    }

    @Test
    fun `colours parse leniently and convert to adventure`() {
        assertEquals(0xFF8800, CosmeticColors.parse(" ff8800 ")?.rgb)
        assertNull(CosmeticColors.parse("#f80"))
        assertEquals(0x123456, CosmeticColors.toTextColor(CosmeticColor.of(0x123456)).value())
        assertEquals(CosmeticColor.of(0x123456), CosmeticColors.fromRgb(CosmeticColors.toTextColor(CosmeticColor.of(0x123456))))
        assertEquals(12, CosmeticColors.SWATCHES.size)
    }

    @Test
    fun `funken convert to euros at one hundred per euro`() {
        assertEquals(BigDecimal("4.99"), Funken.toEuro(499))
        assertEquals(499, Funken.fromEuro(BigDecimal("4.99")))
        assertEquals(500, Funken.fromEuro(BigDecimal("5.009")))
        assertEquals("1.500 Funken", Funken.format(1500))
        assertEquals("1 Funke", Funken.format(1))
        assertEquals("4,99 €", Funken.formatEuro(499))
        assertEquals("funken", Funken.CURRENCY_NAME)
    }

    @Test
    fun `permission nodes follow the conventions`() {
        assertEquals("surf.lobby.cosmetic.use.hat", CosmeticPermissions.use("hat"))
        assertEquals("surf.lobby.cosmetic.premium.hat", CosmeticPermissions.premium("hat"))
        assertEquals("surf.lobby.cosmetic.premium.hat.gold", CosmeticPermissions.premium("hat", "gold"))
        assertEquals("surf.lobby.admin.cosmetic.grant", CosmeticPermissions.ADMIN_COSMETIC_GRANT)
        assertEquals("surf.lobby.admin.trophy.take", CosmeticPermissions.ADMIN_TROPHY_TAKE)
        assertEquals("surf.lobby.command.wardrobe", CosmeticPermissions.COMMAND_WARDROBE)
        val hat = cosmetic("hat")
        assertEquals(hat.usePermission, CosmeticPermissions.use(hat))
        assertEquals(hat.premiumPermission, CosmeticPermissions.premium(hat))
    }

    @Test
    fun `cooldowns are shown in seconds and minutes`() {
        assertEquals("1s", CosmeticMessages.formatSeconds(0.2.seconds))
        assertEquals("10s", CosmeticMessages.formatSeconds(10.seconds))
        assertEquals("1m 05s", CosmeticMessages.formatSeconds(65.seconds))
    }
}
