package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.catalog.description
import dev.slne.surf.api.minestom.dialog.base
import dev.slne.surf.api.minestom.dialog.dialog
import dev.slne.surf.api.minestom.dialog.type
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticSounds
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.purchase.CosmeticPurchaseService
import net.minestom.server.dialog.Dialog
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack

/**
 * The purchase dialog (canvas "Kaufen"): preview, price in Funken and euros, the balance before
 * and after and "Direkt ausrüsten"; with too few Funken the variant with the shop button.
 * [back] re-opens the menu the player came from. Rendered in the language of the player.
 */
internal object PurchaseDialog {

    /** Reads the current balance and shows the matching dialog for [cosmetic] (or its [variant]). */
    fun open(player: Player, cosmetic: Cosmetic, variant: CosmeticVariant?, back: (Player) -> Unit) {
        val price = CosmeticPresenter.price(cosmetic, variant)
        val name = CosmeticMessages.displayName(player.menuLanguage, cosmetic, variant)
        if (price == null) {
            player.sendMessage(CosmeticMessages.purchaseResult(player, PurchaseResult.NotForSale(cosmetic.id, variant?.key), name))
            player.playFailure()
            return
        }

        player.launchAction {
            val balance = CosmeticPurchaseService.balance(player.uuid)
            if (balance == null) {
                player.sendMessage(CosmeticMessages.purchaseResult(player, PurchaseResult.CurrencyUnavailable, name))
                player.playFailure()
                return@launchAction
            }
            val preview = cosmeticIcon(cosmetic.slot, variant?.model ?: cosmetic.model, (variant?.defaultColor ?: cosmetic.defaultColor))
            val language = player.menuLanguage
            player.closeInventory()
            player.showDialog(
                if (balance >= price) confirmation(language, cosmetic, variant, name, price, balance, preview, back)
                else insufficient(language, price, balance, preview, back)
            )
        }
    }

    private fun confirmation(
        language: String,
        cosmetic: Cosmetic,
        variant: CosmeticVariant?,
        name: String,
        price: Long,
        balance: Long,
        preview: ItemStack,
        back: (Player) -> Unit,
    ): Dialog = dialog {
        base {
            title(CosmeticMenuTexts.literal(CosmeticMenuTexts.purchaseTitle(language, name), CosmeticMenuTexts.WHITE))
            body {
                item { item(preview) }
                plainMessage(CosmeticMenuTexts.purchaseSubtitle(language, cosmetic.rarity, cosmetic.slot, variant?.description(language) ?: cosmetic.description(language)))
                plainMessage(CosmeticMenuTexts.purchaseTable(language, price, balance))
            }
            if (cosmetic.slot.equippable) {
                input {
                    boolean(EQUIP_KEY) {
                        label(CosmeticMenuTexts.text(language, CosmeticMenuTexts.EQUIP_NOW, CosmeticMenuTexts.WHITE))
                        initial(true)
                    }
                }
            }
        }
        type {
            confirmation {
                yes {
                    label(CosmeticMenuTexts.text(language, CosmeticMenuTexts.BUY, CosmeticMenuTexts.GREEN))
                    action {
                        customPlayerClick { view, player ->
                            buy(player, cosmetic, variant, name, view.getBoolean(EQUIP_KEY) ?: false, back)
                        }
                    }
                }
                no {
                    label(CosmeticMenuTexts.text(language, CosmeticMenuTexts.CANCEL, CosmeticMenuTexts.WHITE))
                    action { playerCallback { player -> onMain { back(player) } } }
                }
            }
        }
    }

    private fun insufficient(language: String, price: Long, balance: Long, preview: ItemStack, back: (Player) -> Unit): Dialog = dialog {
        base {
            title(CosmeticMenuTexts.text(language, CosmeticMenuTexts.NOT_ENOUGH_FUNKEN, CosmeticMenuTexts.WHITE))
            body {
                item { item(preview) }
                plainMessage(CosmeticMenuTexts.insufficientTable(language, price, balance))
                plainMessage(CosmeticMenuTexts.text(language, CosmeticMenuTexts.SHOP_RATE_HINT, CosmeticMenuTexts.GRAY))
            }
        }
        type {
            confirmation {
                yes {
                    label(CosmeticMenuTexts.text(language, CosmeticMenuTexts.TO_SHOP, CosmeticMenuTexts.GOLD))
                    action { openUrl(CosmeticMenuTexts.SHOP_URL) }
                }
                no {
                    label(CosmeticMenuTexts.text(language, CosmeticMenuTexts.BACK, CosmeticMenuTexts.WHITE))
                    action { playerCallback { player -> onMain { back(player) } } }
                }
            }
        }
    }

    /** Buys (no timeout: the purchase finishes even if it takes long), then equips if asked. */
    private fun buy(player: Player, cosmetic: Cosmetic, variant: CosmeticVariant?, name: String, equip: Boolean, back: (Player) -> Unit) {
        player.launchAction(timeout = null, andThen = { back(player) }) {
            val result = CosmeticPurchaseService.purchase(player.uuid, cosmetic.id, variant?.key)
            player.sendMessage(CosmeticMessages.purchaseResult(player, result, name))
            if (result !is PurchaseResult.Purchased) {
                player.playFailure()
                return@launchAction
            }
            CosmeticSounds.playPurchase(player)
            if (!equip) return@launchAction

            if (variant != null && !MenuActions.selectNow(player, cosmetic, variant)) return@launchAction
            if (CosmeticPlayerCache[player.uuid]?.equippedId(cosmetic.slot) != cosmetic.id && cosmetic.slot.equippable) {
                MenuActions.equipNow(player, cosmetic)
            }
        }
    }

    private const val EQUIP_KEY = "equip"
}
