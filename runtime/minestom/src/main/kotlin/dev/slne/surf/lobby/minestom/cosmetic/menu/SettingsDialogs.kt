package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.api.minestom.dialog.base
import dev.slne.surf.api.minestom.dialog.builder.DialogTypeBuilder
import dev.slne.surf.api.minestom.dialog.callback.DialogResponseView
import dev.slne.surf.api.minestom.dialog.dialog
import dev.slne.surf.api.minestom.dialog.type
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.EffectMode
import dev.slne.surf.lobby.api.cosmetic.model.EffectSettings
import dev.slne.surf.lobby.api.cosmetic.model.PetAbility
import dev.slne.surf.lobby.minestom.cosmetic.render.pet.PetActions
import dev.slne.surf.lobby.api.cosmetic.model.PetBehavior
import dev.slne.surf.lobby.api.cosmetic.model.PetSettings
import dev.slne.surf.lobby.core.client.cosmetic.color.CosmeticColors
import dev.slne.surf.lobby.core.client.cosmetic.color.RecentColors
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuInputs
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticEquipService
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextColor
import net.minestom.server.entity.Player

private const val SWATCH_WIDTH = 24
private const val BUTTON_WIDTH = 110

private fun txt(text: String, color: TextColor = CosmeticMenuTexts.WHITE): Component = CosmeticMenuTexts.text(text, color)

/** Adds a button that only runs [onClick] (on the main thread). */
private fun DialogTypeBuilder.DialogMultiActionTypeBuilder.button(
    buttonText: Component,
    buttonTooltip: Component? = null,
    buttonWidth: Int = BUTTON_WIDTH,
    onClick: (Player, DialogResponseView) -> Unit,
) = action {
    label(buttonText)
    buttonTooltip?.let { tooltip(it) }
    width(buttonWidth)
    action { customPlayerClick { view, player -> onMain { onClick(player, view) } } }
}

/**
 * The colour dialog (canvas "Färben"): hex field, 12 swatches and the recently used colours as
 * buttons (a click fills the field and updates the preview), "Übernehmen", "Standardfarbe" and
 * "Abbrechen". Invalid input shows "Das ist kein gültiger Farbcode. Beispiel: #FF8800".
 */
internal object ColorDialog {
    private const val HEX_KEY = "hex"

    fun open(player: Player, cosmetic: Cosmetic, back: (Player) -> Unit, input: String? = null, invalid: Boolean = false) {
        val resolved = CosmeticPresenter.resolve(player.uuid, cosmetic)
        val variant = resolved.variant
        val current = resolved.color
        val preview = input?.let(CosmeticColors::parse) ?: current
        val recent = RecentColors.recent(player.uuid)

        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(txt(CosmeticMenuTexts.colorTitle(resolved.displayName)))
                body {
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, current))
                        simpleDescription(txt(CosmeticMenuTexts.BEFORE, CosmeticMenuTexts.GRAY))
                    }
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, preview))
                        simpleDescription(txt(CosmeticMenuTexts.PREVIEW, CosmeticMenuTexts.GRAY))
                    }
                    if (invalid) plainMessage(txt(CosmeticMenuTexts.INVALID_COLOR, CosmeticMenuTexts.RED))
                    plainMessage(txt(CosmeticMenuTexts.QUICK_PICK + if (recent.isEmpty()) "" else " · " + CosmeticMenuTexts.RECENT + " (letzte Reihe)", CosmeticMenuTexts.GRAY))
                }
                input {
                    text(HEX_KEY) {
                        label(txt(CosmeticMenuTexts.HEX_LABEL))
                        initial(input ?: current?.toHex() ?: "")
                        maxLength(7)
                    }
                }
            }
            type {
                multiAction {
                    columns(6)
                    (CosmeticColors.SWATCHES + recent).forEach { color -> swatch(color, cosmetic, back) }
                    button(txt(CosmeticMenuTexts.APPLY, CosmeticMenuTexts.GREEN)) { p, view ->
                        val text = view.getText(HEX_KEY).orEmpty()
                        val color = CosmeticColors.parse(text)
                        if (color == null) open(p, cosmetic, back, text, invalid = true) else save(p, cosmetic, variant?.key, color, back)
                    }
                    button(txt(CosmeticMenuTexts.DEFAULT_COLOR)) { p, _ -> save(p, cosmetic, variant?.key, null, back) }
                    exitAction {
                        label(txt(CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun DialogTypeBuilder.DialogMultiActionTypeBuilder.swatch(color: CosmeticColor, cosmetic: Cosmetic, back: (Player) -> Unit) =
        button(
            buttonText = txt("■", TextColor.color(color.rgb)),
            buttonTooltip = txt("${CosmeticMenuTexts.colorName(color)} ${color.toHex()}"),
            buttonWidth = SWATCH_WIDTH,
        ) { p, _ -> open(p, cosmetic, back, color.toHex()) }

    private fun save(player: Player, cosmetic: Cosmetic, variantKey: String?, color: CosmeticColor?, back: (Player) -> Unit) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticEquipService.saveStyle(player.uuid, cosmetic.id, variantKey, color)
            val failure = CosmeticMessages.styleFailure(result)
            if (failure != null) {
                player.sendMessage(failure)
                player.playFailure()
                return@launchAction
            }
            if (color != null) RecentColors.remember(player.uuid, color)
            player.sendMessage(CosmeticMenuTexts.success(if (color == null) "Standardfarbe wiederhergestellt." else "Farbe gespeichert."))
        }
    }
}

/**
 * The pet dialog (canvas "Haustier"): name (up to 16 characters), show name, baby (when the pet
 * can be one), behaviour, "Varianten …" and the abilities. The abilities are shown but inert:
 * the renderer offers no hook to trigger a trick (or riding / shoulder) from a menu.
 */
internal object PetDialog {
    private const val NAME_KEY = "name"
    private const val SHOW_NAME_KEY = "show_name"
    private const val BABY_KEY = "baby"
    private const val BEHAVIOR_KEY = "behavior"

    fun open(player: Player, cosmetic: Cosmetic, back: (Player) -> Unit, nameInput: String? = null, error: String? = null) {
        val settings = CosmeticPlayerCache[player.uuid]?.petSettings(cosmetic.id) ?: PetSettings(cosmetic.id)
        val details = cosmetic.pet
        val resolved = CosmeticPresenter.resolve(player.uuid, cosmetic)

        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(txt(CosmeticMenuTexts.petTitle(cosmetic.name)))
                body {
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, resolved.color))
                        simpleDescription(txt(settings.name ?: resolved.displayName))
                    }
                    error?.let { plainMessage(txt(it, CosmeticMenuTexts.RED)) }
                }
                input {
                    text(NAME_KEY) {
                        label(txt(CosmeticMenuTexts.PET_NAME_LABEL))
                        initial(nameInput ?: settings.name.orEmpty())
                        maxLength(16)
                    }
                    boolean(SHOW_NAME_KEY) {
                        label(txt(CosmeticMenuTexts.SHOW_NAME))
                        initial(settings.showName)
                    }
                    if (details?.canBeBaby == true) {
                        boolean(BABY_KEY) {
                            label(txt(CosmeticMenuTexts.BABY))
                            initial(settings.baby)
                        }
                    }
                    singleOption(BEHAVIOR_KEY) {
                        label(txt(CosmeticMenuTexts.BEHAVIOR))
                        PetBehavior.entries.forEach { behavior ->
                            option(behavior.name, txt(CosmeticMenuTexts.petBehaviorName(behavior)), behavior == settings.behavior)
                        }
                    }
                }
            }
            type {
                multiAction {
                    columns(3)
                    button(txt(CosmeticMenuTexts.SAVE, CosmeticMenuTexts.GREEN)) { p, view ->
                        val name = view.getText(NAME_KEY)
                        when (val checked = MenuInputs.petName(name)) {
                            is MenuInputs.NameInput.Invalid -> open(p, cosmetic, back, name, checked.message)
                            is MenuInputs.NameInput.Valid -> save(
                                p, back, PetSettings(
                                    cosmeticId = cosmetic.id,
                                    name = checked.name,
                                    showName = view.getBoolean(SHOW_NAME_KEY) ?: settings.showName,
                                    baby = details?.canBeBaby == true && (view.getBoolean(BABY_KEY) ?: settings.baby),
                                    behavior = view.getText(BEHAVIOR_KEY)?.let { key -> PetBehavior.entries.firstOrNull { it.name == key } }
                                        ?: settings.behavior,
                                )
                            )
                        }
                    }
                    if (CosmeticPresenter.visibleVariants(cosmetic).isNotEmpty()) {
                        button(txt(CosmeticMenuTexts.VARIANTS_BUTTON)) { p, _ -> back(p) }
                    }
                    PetAbility.entries.forEach { ability ->
                        val has = details?.abilities?.contains(ability) == true
                        // Usable only when this pet has the ability and is the one next to the player.
                        if (has && PetActions.hasAbility(player, ability)) {
                            button(txt(CosmeticMenuTexts.petAbilityName(ability), CosmeticMenuTexts.WHITE)) { p, _ ->
                                onMain {
                                    p.closeDialog()
                                    val done = when (ability) {
                                        PetAbility.TRICK -> PetActions.trick(p)
                                        PetAbility.RIDE -> PetActions.ride(p)
                                        PetAbility.SHOULDER -> PetActions.toggleShoulder(p)
                                    }
                                    if (!done) p.playFailure()
                                }
                            }
                        } else {
                            button(
                                buttonText = txt(CosmeticMenuTexts.petAbilityName(ability), CosmeticMenuTexts.DARK_GRAY),
                                buttonTooltip = txt(if (has) CosmeticMenuTexts.ABILITY_UNAVAILABLE else CosmeticMenuTexts.ABILITY_MISSING, CosmeticMenuTexts.GRAY),
                            ) { p, view -> open(p, cosmetic, back, view.getText(NAME_KEY)) }
                        }
                    }
                    exitAction {
                        label(txt(CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun save(player: Player, back: (Player) -> Unit, settings: PetSettings) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticEquipService.savePetSettings(player.uuid, settings)
            val failure = CosmeticMessages.settingsFailure(result)
            if (failure != null) {
                player.sendMessage(failure)
                player.playFailure()
            } else {
                player.sendMessage(CosmeticMenuTexts.success("Einstellungen gespeichert."))
            }
        }
    }
}

/** The effect dialog (canvas "Partikel"): when it is visible, and "Farbe ändern …" if tintable. */
internal object EffectDialog {
    private const val MODE_KEY = "mode"

    fun open(player: Player, cosmetic: Cosmetic, back: (Player) -> Unit) {
        val settings = CosmeticPlayerCache[player.uuid]?.effectSettings(cosmetic.id) ?: EffectSettings(cosmetic.id)
        val resolved = CosmeticPresenter.resolve(player.uuid, cosmetic)
        val tintable = resolved.variant?.tintable ?: cosmetic.tintable

        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(txt(resolved.displayName))
                body {
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, resolved.color))
                        if (cosmetic.description.isNotBlank()) simpleDescription(txt(cosmetic.description, CosmeticMenuTexts.GRAY))
                    }
                }
                input {
                    singleOption(MODE_KEY) {
                        label(txt(CosmeticMenuTexts.EFFECT_MODE))
                        EffectMode.entries.forEach { mode ->
                            option(mode.name, txt(CosmeticMenuTexts.effectModeName(mode)), mode == settings.mode)
                        }
                    }
                }
            }
            type {
                multiAction {
                    columns(2)
                    button(txt(CosmeticMenuTexts.SAVE, CosmeticMenuTexts.GREEN)) { p, view ->
                        val mode = view.getText(MODE_KEY)?.let { key -> EffectMode.entries.firstOrNull { it.name == key } } ?: settings.mode
                        save(p, back, EffectSettings(cosmetic.id, mode))
                    }
                    if (tintable) {
                        button(txt(CosmeticMenuTexts.CHANGE_COLOR)) { p, _ -> ColorDialog.open(p, cosmetic, back) }
                    }
                    exitAction {
                        label(txt(CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun save(player: Player, back: (Player) -> Unit, settings: EffectSettings) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticEquipService.saveEffectSettings(player.uuid, settings)
            val failure = CosmeticMessages.settingsFailure(result)
            if (failure != null) {
                player.sendMessage(failure)
                player.playFailure()
            } else {
                player.sendMessage(CosmeticMenuTexts.success("Einstellungen gespeichert."))
            }
        }
    }
}
