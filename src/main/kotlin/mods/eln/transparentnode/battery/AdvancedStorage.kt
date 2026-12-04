package mods.eln.transparentnode.battery

import mods.eln.Eln
import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.i18n.I18N
import mods.eln.i18n.I18N.tr
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

object AdvancedStorage {
    fun batteryId(chemistry: BatteryFamily) = 1032 + chemistry.ordinal
    fun containerId(chemistry: BatteryFamily) = 1052 + (chemistry.ordinal + 1) % 4
    fun packId(chemistry: BatteryFamily) = 1152 + (chemistry.ordinal + 1) % 4
    const val MANAGEMENT_ID = 5121
    const val SHUNT_ID = 5506

    @JvmStatic fun register() {
        for (family in BatteryFamily.entries) {
            val title = family.title
            Eln.transparentNodeItem.addDescriptor(batteryId(family), AdvancedBatteryDescriptor(name("$title Battery"),
                family.profile(false, capacityFactor = Eln.batteryCapacityFactor)))
            Eln.transparentNodeItem.addDescriptor(containerId(family), AdvancedBatteryDescriptor(name("$title Battery Container"),
                family.profile(true, capacityFactor = Eln.batteryCapacityFactor)))
            Eln.sharedItem.addElement(packId(family), BatteryCellPackDescriptor(name("$title Cell Pack"), family))
        }
        Eln.sixNodeItem.addDescriptor(MANAGEMENT_ID, BatteryManagementDescriptor(name("Battery Management System")))
        Eln.sixNodeItem.addDescriptor(SHUNT_ID, BatteryShuntDescriptor(name("Battery Shunt Monitor")))
    }

    private fun name(text: String) = I18N.TR_NAME(I18N.Type.NONE, text)
}

class BatteryCellPackDescriptor(name: String, family: BatteryFamily) :
    GenericItemUsingDamageDescriptor(name, "${family.key}_cell_pack") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Nine batteries packaged for a matching industrial container."))
    }
}
