package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TrophyCheckTest {

    @Test
    fun `only known trophies may be given or taken`() {
        assertEquals(
            TrophyCheck.TROPHY,
            CosmeticGrantService.trophyCheck(cosmetic("winner", CosmeticSlot.TROPHY, UnlockType.GRANT)),
        )
        assertEquals(
            TrophyCheck.NOT_A_TROPHY,
            CosmeticGrantService.trophyCheck(cosmetic("grapple", CosmeticSlot.GADGET, UnlockType.GRANT)),
        )
        // Unknown ids used to pass and reached the unrestricted grant.
        assertEquals(TrophyCheck.UNKNOWN, CosmeticGrantService.trophyCheck(null))
    }
}
