package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.catalog.description
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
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

/** The text of [key] in [language]. */
private fun txt(language: String, key: String, color: TextColor = CosmeticMenuTexts.WHITE): Component =
    CosmeticMenuTexts.text(language, key, color)

/** A literal (catalog names, symbols). */
private fun lit(text: String, color: TextColor = CosmeticMenuTexts.WHITE): Component = CosmeticMenuTexts.literal(text, color)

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
 * buttons (a click fills the field and updates the preview), apply, default colour and cancel.
 * Invalid input shows `cosmetic.dialog.invalid-color`. Rendered in the language of the player.
 */
internal object ColorDialog {
    private const val HEX_KEY = "hex"

    fun open(player: Player, cosmetic: Cosmetic, back: (Player) -> Unit, input: String? = null, invalid: Boolean = false) {
        val resolved = CosmeticPresenter.resolve(player.uuid, cosmetic)
        val variant = resolved.variant
        val current = resolved.color
        val preview = input?.let(CosmeticColors::parse) ?: current
        val recent = RecentColors.recent(player.uuid)
        val language = player.menuLanguage

        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(lit(CosmeticMenuTexts.colorTitle(language, resolved.displayName(language))))
                body {
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, current))
                        simpleDescription(txt(language, CosmeticMenuTexts.BEFORE, CosmeticMenuTexts.GRAY))
                    }
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, preview))
                        simpleDescription(txt(language, CosmeticMenuTexts.PREVIEW, CosmeticMenuTexts.GRAY))
                    }
                    if (invalid) plainMessage(txt(language, CosmeticMenuTexts.INVALID_COLOR, CosmeticMenuTexts.RED))
                    plainMessage(txt(language, if (recent.isEmpty()) CosmeticMenuTexts.QUICK_PICK else CosmeticMenuTexts.QUICK_PICK_RECENT, CosmeticMenuTexts.GRAY))
                }
                input {
                    text(HEX_KEY) {
                        label(txt(language, CosmeticMenuTexts.HEX_LABEL))
                        initial(input ?: current?.toHex() ?: "")
                        maxLength(7)
                    }
                }
            }
            type {
                multiAction {
                    columns(6)
                    (CosmeticColors.SWATCHES + recent).forEach { color -> swatch(language, color, cosmetic, back) }
                    button(txt(language, CosmeticMenuTexts.APPLY, CosmeticMenuTexts.GREEN)) { p, view ->
                        val text = view.getText(HEX_KEY).orEmpty()
                        val color = CosmeticColors.parse(text)
                        if (color == null) open(p, cosmetic, back, text, invalid = true) else save(p, cosmetic, variant?.key, color, back)
                    }
                    button(txt(language, CosmeticMenuTexts.DEFAULT_COLOR)) { p, _ -> save(p, cosmetic, variant?.key, null, back) }
                    exitAction {
                        label(txt(language, CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun DialogTypeBuilder.DialogMultiActionTypeBuilder.swatch(language: String, color: CosmeticColor, cosmetic: Cosmetic, back: (Player) -> Unit) =
        button(
            buttonText = lit("■", TextColor.color(color.rgb)),
            buttonTooltip = lit("${CosmeticMenuTexts.colorName(language, color)} ${color.toHex()}"),
            buttonWidth = SWATCH_WIDTH,
        ) { p, _ -> open(p, cosmetic, back, color.toHex()) }

    private fun save(player: Player, cosmetic: Cosmetic, variantKey: String?, color: CosmeticColor?, back: (Player) -> Unit) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticEquipService.saveStyle(player.uuid, cosmetic.id, variantKey, color)
            val failure = CosmeticMessages.styleFailure(player, result)
            if (failure != null) {
                player.sendMessage(failure)
                player.playFailure()
                return@launchAction
            }
            if (color != null) RecentColors.remember(player.uuid, color)
            player.sendMessage(CosmeticMenuTexts.success(player.menuLanguage, if (color == null) CosmeticMenuTexts.COLOR_RESET else CosmeticMenuTexts.COLOR_SAVED))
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

    fun open(player: Player, cosmetic: Cosmetic, back: (Player) -> Unit, nameInput: String? = null, errorKey: String? = null) {
        val settings = CosmeticPlayerCache[player.uuid]?.petSettings(cosmetic.id) ?: PetSettings(cosmetic.id)
        val details = cosmetic.pet
        val resolved = CosmeticPresenter.resolve(player.uuid, cosmetic)
        val language = player.menuLanguage

        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(lit(CosmeticMenuTexts.petTitle(language, cosmetic.displayName(language))))
                body {
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, resolved.color))
                        simpleDescription(lit(settings.name ?: resolved.displayName(language)))
                    }
                    errorKey?.let { plainMessage(txt(language, it, CosmeticMenuTexts.RED)) }
                }
                input {
                    text(NAME_KEY) {
                        label(txt(language, CosmeticMenuTexts.PET_NAME_LABEL))
                        initial(nameInput ?: settings.name.orEmpty())
                        maxLength(16)
                    }
                    boolean(SHOW_NAME_KEY) {
                        label(txt(language, CosmeticMenuTexts.SHOW_NAME))
                        initial(settings.showName)
                    }
                    if (details?.canBeBaby == true) {
                        boolean(BABY_KEY) {
                            label(txt(language, CosmeticMenuTexts.BABY))
                            initial(settings.baby)
                        }
                    }
                    singleOption(BEHAVIOR_KEY) {
                        label(txt(language, CosmeticMenuTexts.BEHAVIOR))
                        PetBehavior.entries.forEach { behavior ->
                            option(behavior.name, lit(CosmeticMenuTexts.petBehaviorName(language, behavior)), behavior == settings.behavior)
                        }
                    }
                }
            }
            type {
                multiAction {
                    columns(3)
                    button(txt(language, CosmeticMenuTexts.SAVE, CosmeticMenuTexts.GREEN)) { p, view ->
                        val name = view.getText(NAME_KEY)
                        when (val checked = MenuInputs.petName(name)) {
                            is MenuInputs.NameInput.Invalid -> open(p, cosmetic, back, name, checked.messageKey)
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
                        button(txt(language, CosmeticMenuTexts.VARIANTS_BUTTON)) { p, _ -> back(p) }
                    }
                    PetAbility.entries.forEach { ability ->
                        val has = details?.abilities?.contains(ability) == true
                        // Usable only when this pet has the ability and is the one next to the player.
                        if (has && PetActions.hasAbility(player, ability)) {
                            button(lit(CosmeticMenuTexts.petAbilityName(language, ability), CosmeticMenuTexts.WHITE)) { p, _ ->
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
                                buttonText = lit(CosmeticMenuTexts.petAbilityName(language, ability), CosmeticMenuTexts.DARK_GRAY),
                                buttonTooltip = txt(language, if (has) CosmeticMenuTexts.ABILITY_UNAVAILABLE else CosmeticMenuTexts.ABILITY_MISSING, CosmeticMenuTexts.GRAY),
                            ) { p, view -> open(p, cosmetic, back, view.getText(NAME_KEY)) }
                        }
                    }
                    exitAction {
                        label(txt(language, CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun save(player: Player, back: (Player) -> Unit, settings: PetSettings) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticEquipService.savePetSettings(player.uuid, settings)
            val failure = CosmeticMessages.settingsFailure(player, result)
            if (failure != null) {
                player.sendMessage(failure)
                player.playFailure()
            } else {
                player.sendMessage(CosmeticMenuTexts.success(player.menuLanguage, CosmeticMenuTexts.SETTINGS_SAVED))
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
        val language = player.menuLanguage

        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(lit(resolved.displayName(language)))
                body {
                    item {
                        item(cosmeticIcon(cosmetic.slot, resolved.model, resolved.color))
                        if (cosmetic.description(language).isNotBlank()) simpleDescription(lit(cosmetic.description(language), CosmeticMenuTexts.GRAY))
                    }
                }
                input {
                    singleOption(MODE_KEY) {
                        label(txt(language, CosmeticMenuTexts.EFFECT_MODE))
                        EffectMode.entries.forEach { mode ->
                            option(mode.name, lit(CosmeticMenuTexts.effectModeName(language, mode)), mode == settings.mode)
                        }
                    }
                }
            }
            type {
                multiAction {
                    columns(2)
                    button(txt(language, CosmeticMenuTexts.SAVE, CosmeticMenuTexts.GREEN)) { p, view ->
                        val mode = view.getText(MODE_KEY)?.let { key -> EffectMode.entries.firstOrNull { it.name == key } } ?: settings.mode
                        save(p, back, EffectSettings(cosmetic.id, mode))
                    }
                    if (tintable) {
                        button(txt(language, CosmeticMenuTexts.CHANGE_COLOR)) { p, _ -> ColorDialog.open(p, cosmetic, back) }
                    }
                    exitAction {
                        label(txt(language, CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun save(player: Player, back: (Player) -> Unit, settings: EffectSettings) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticEquipService.saveEffectSettings(player.uuid, settings)
            val failure = CosmeticMessages.settingsFailure(player, result)
            if (failure != null) {
                player.sendMessage(failure)
                player.playFailure()
            } else {
                player.sendMessage(CosmeticMenuTexts.success(player.menuLanguage, CosmeticMenuTexts.SETTINGS_SAVED))
            }
        }
    }
}
