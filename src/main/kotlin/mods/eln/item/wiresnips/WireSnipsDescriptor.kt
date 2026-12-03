package mods.eln.item.wiresnips

import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.ghost.GhostBlock
import mods.eln.gridnode.GridElement
import mods.eln.gridnode.GridLink
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Coordonate
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Prediction
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level

class WireSnipsDescriptor(name:String):GenericItemUsingDamageDescriptor(name,"wiresnips") {
    companion object { const val ID=7873 }
    override fun onItemRightClick(stack:ItemStack,level:Level,player:Player):ItemStack {
        if(!level.isClientSide && player is ServerPlayer)WireSnipsMenu.open(player,stack)
        return stack
    }
    override fun addInformation(stack:ItemStack?,player:Player?,lines:MutableList<Any?>,advanced:Boolean) {
        lines.add(tr("Right click to cut utility wire in your inventory"))
        lines.add(tr("Use on both ends to recover an overhead span. Sneak-use to recover every span on one pole."))
    }

    override fun onItemUse(stack: ItemStack, player: Player?, world: Level, x: Int, y: Int, z: Int,
                           side: Int, vx: Float, vy: Float, vz: Float): Boolean {
        if (world !is ServerLevel || player == null) return false
        val clicked = BlockPos(x, y, z)
        val pole = (GhostBlock.owner(world, clicked) as? GridElement)
            ?: GridLink.getElementFromCoordinate(Coordonate(clicked, world)) ?: return false
        return cut(pole, player, stack)
    }

    /** Two-end and all-lines cutting adapted from the donor WireCutterDescriptor in item/WorldTools.kt. */
    fun cut(pole: GridElement, player: Player, stack: ItemStack): Boolean {
        val level = player.level() as? ServerLevel ?: return false
        val here = pole.coordonate()
        fun allowed(endpoint: Coordonate): Boolean = endpoint.dimention == here.dimention &&
            level.hasChunkAt(endpoint.pos()) && level.mayInteract(player, endpoint.pos())
        fun say(message: String) = player.sendOverlayMessage(Component.literal(message))

        if (!player.mayBuild() || player.isSpectator || !allowed(here)) {
            say(tr("You cannot cut this overhead line here."))
            return true
        }

        val nbt = getNbt(stack)
        val selected = nbt.getCompound("cutEndpoint").map { Coordonate(it, "") }.orElse(null)
        val links = if (player.isShiftKeyDown) {
            pole.gridLinkList.toList()
        } else if (selected == null) {
            editNbt(stack) { tag ->
                val endpoint = net.minecraft.nbt.CompoundTag()
                here.writeToNBT(endpoint, "")
                tag.put("cutEndpoint", endpoint)
            }
            say(tr("Now use it on the other end of the line."))
            return true
        } else {
            val connecting = pole.gridLinkList.filter { it.a == selected || it.b == selected }
            if (connecting.size != 1 || here == selected) {
                editNbt(stack) { it.remove("cutEndpoint") }
                say(if (connecting.size > 1 && here != selected) tr("Several spans connect these poles. Sneak-use to cut every span on a pole.")
                    else tr("No line between these two."))
                return true
            }
            connecting
        }
        editNbt(stack) { it.remove("cutEndpoint") }
        if (links.any { !allowed(it.a) || !allowed(it.b) }) {
            say(tr("Both ends of each span must be loaded and accessible."))
            return true
        }
        for (link in links) {
            val cable = link.onBreakElement()
            if (!player.isCreative && !cable.isEmpty) player.inventory.placeItemBackInInventory(cable, Prediction.SERVER_ONLY)
        }
        say(tr("Cut %1$ lines.", links.size))
        return true
    }
}
