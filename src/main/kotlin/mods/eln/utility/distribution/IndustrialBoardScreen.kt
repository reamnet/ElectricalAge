package mods.eln.utility.distribution

import mods.eln.client.gui.ElnScreen
import mods.eln.gui.ElnNodeMenu
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Utils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import java.util.Locale

class IndustrialBoardScreen(menu: ElnNodeMenu, inventory: Inventory, title: Component, render: Any) :
    ElnScreen(menu, inventory, title, 346, 231) {
    private val board = render as IndustrialBoardRender
    private var selected = 0
    private var name = ""

    override fun init() {
        super.init()
        for (i in board.states.indices) {
            button(8, 48 + i * 20, 99, { if (i == 0) tr("Incomer") else tr("Way %1$", i) }, {
                selected = i
                name = board.names[i]
            })
            button(250, 48 + i * 20, 88, { status(i) }, { board.command(80, i) })
        }
        button(8, 156, 75, { tr("Lower rating") }, { board.command(82, selected) })
        button(88, 156, 75, { tr("Raise rating") }, { board.command(81, selected) })
        button(169, 156, 169, { tr("Service voltage: %1$ V", board.voltage) }, { board.command(83, 0) },
            tr("Isolate the incomer and disconnect its supply to change service voltage."))
        field(8, 185, 154, { name }, { name = it }, tr("Circuit label"))
        button(169, 180, 169, { tr("Save way label") }, { if (selected > 0) board.command(84, selected, name = name) })
        button(8, 204, 156, { tr("Close at %1$", hour(board.onHours[selected])) }, {
            if (selected > 0) board.command(85, selected, nextHour(board.onHours[selected]))
        })
        button(169, 204, 169, { tr("Open at %1$", hour(board.offHours[selected])) }, {
            if (selected > 0) board.command(86, selected, nextHour(board.offHours[selected]))
        })
    }

    override fun extractDevice(g: GuiGraphicsExtractor, mx: Int, my: Int, dt: Float) {
        label(g, 8, 27, if (board.locked) tr("Locked out") else tr("Selected: %1$", if (selected == 0) tr("Incomer")
            else board.names[selected].ifBlank { tr("Way %1$", selected) }))
        for (i in board.states.indices) {
            label(g, 114, 54 + i * 20, tr("%1$ / %2$ A", Utils.plotUIP(board.volts[i].toDouble(),
                board.amps[i].toDouble()).trim().substringBefore(" - "), board.ratings[i].toInt()))
        }
    }

    private fun status(i: Int) = when (board.states[i]) {
        BreakerBoxLogic.State.ON.ordinal -> tr("On")
        BreakerBoxLogic.State.TRIPPED.ordinal -> tr("Tripped / reset")
        else -> tr("Off")
    }
    private fun hour(value: Int) = if (selected == 0 || value < 0) tr("Never") else String.format(Locale.ROOT, "%02d:00", value)
    private fun nextHour(value: Int) =
        Math.floorMod(value + if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) 0 else 2, 25) - 1
}
