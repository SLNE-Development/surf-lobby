package dev.slne.surf.lobby.core.client.parkour.model

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HighscoreTest {

    @Test
    fun `a run beating the stored highscore is a new highscore`() {
        assertTrue(isNewHighscore(storedHighscore = 10, jumps = 11))
    }

    @Test
    fun `a run equal to the stored highscore is not a new highscore`() {
        assertFalse(isNewHighscore(storedHighscore = 10, jumps = 10))
    }

    @Test
    fun `a run below the stored highscore is not a new highscore`() {
        assertFalse(isNewHighscore(storedHighscore = 10, jumps = 3))
    }

    @Test
    fun `a first run without a single jump is no highscore`() {
        assertFalse(isNewHighscore(storedHighscore = null, jumps = 0))
    }

    @Test
    fun `a first run with jumps is a highscore`() {
        assertTrue(isNewHighscore(storedHighscore = null, jumps = 4))
    }

    @Test
    fun `a stored highscore of zero is beaten by one jump`() {
        assertTrue(isNewHighscore(storedHighscore = 0, jumps = 1))
    }
}
