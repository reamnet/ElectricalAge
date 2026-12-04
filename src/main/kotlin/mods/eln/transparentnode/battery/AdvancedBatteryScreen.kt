package mods.eln.transparentnode.battery

import mods.eln.client.gui.ElnScreen
import mods.eln.gui.ElnNodeMenu
import mods.eln.i18n.I18N.tr
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

/** Native 26.3 screen for the donor energy bar, power, life and remaining time. */
class AdvancedBatteryScreen(menu: ElnNodeMenu, inventory: Inventory, title: Component, render: Any) :
    ElnScreen(menu, inventory, title, menu.spec.width(), menu.spec.height()) {
    private val view = render as BatteryReadoutView

    override fun init() {
        super.init()
        if (view is AdvancedBatteryRender) {
            button(8, 180, 95, { if (view.sample.enabled) tr("Isolate") else tr("Enable") }, view::toggle)
            button(111, 180, 100, { if (view.groundConnected()) tr("Grounded return") else tr("Floating return") }, view::ground)
        }
        if (view is BatteryInstrumentRender && view.management) {
            button(8, 180, 95, { tr("Nominal: %1$ V", view.nominal) }, { view.clientSend(80) })
            button(111, 180, 100, { tr("Limit: %1$ A", view.limit) }, { view.clientSend(81) })
        }
    }

    override fun extractDevice(g: GuiGraphicsExtractor, mx: Int, my: Int, seconds: Float) {
        val sample = view.sample
        val color = if (sample.alarm) 0xff9a2016.toInt() else 0xff185545.toInt()
        if (sample.batteries > 0) {
            g.fill(leftPos + 8, topPos + 20, leftPos + 211, topPos + 30, 0xff37434a.toInt())
            g.fill(leftPos + 9, topPos + 21, leftPos + 9 + (201 * sample.charge.coerceIn(0.0, 1.0)).toInt(), topPos + 29,
                if (sample.alarm) 0xffc44936.toInt() else 0xff4da989.toInt())
        }
        for ((i, entry) in sample.lines().entries.withIndex()) {
            val y = 38 + 12 * i
            if (i == 0) g.text(font, "${entry.key}  ${entry.value}", leftPos + 8, topPos + y, color, false)
            else label(g, 8, y, "${entry.key}  ${entry.value}")
        }
    }
}
