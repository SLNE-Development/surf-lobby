package dev.slne.surf.lobby.core.client.parkour.message

import dev.slne.surf.api.core.messages.builder.SurfComponentBuilder
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration

/**
 * The accent colour every parkour menu and message is written in.
 */
val parkourColor: TextColor = TextColor.color(76, 161, 127)

/**
 * Appends [text] in the parkour accent colour.
 */
fun SurfComponentBuilder.parkourColored(text: Any, vararg decoration: TextDecoration) =
    coloredComponent(text.toString(), parkourColor, *decoration)

/**
 * This text (e.g. a translated one) in the parkour accent colour wherever it sets no colour of
 * its own; the translation format has no tag for the accent colour.
 */
fun Component.inParkourColor(): Component = colorIfAbsent(parkourColor)
