package mods.eln.sixnode.sign

import mods.eln.Eln
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Direction
import mods.eln.misc.LRDU
import mods.eln.misc.Obj3D
import mods.eln.misc.VoltageLevelColor
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeDescriptor
import mods.eln.node.six.SixNodeElement
import mods.eln.node.six.SixNodeElementRender
import mods.eln.node.six.SixNodeEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/** Adapted from the donor WarningSign.kt under LGPL v3. */
class WarningSignDescriptor(name: String, private val sign: WarningSigns, model: Obj3D) :
    SixNodeDescriptor(name, WarningSignElement::class.java, WarningSignRender::class.java, sign.icon) {
    private val plate = requireNotNull(model.getPart(sign.part))

    init {
        voltageLevelColor = VoltageLevelColor.Neutral
    }

    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = plate.draw()
    override fun getFrontFromPlace(side: Direction, player: Player): LRDU =
        if (side.isY) super.getFrontFromPlace(side, player) else LRDU.Left

    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        super.addInformation(stack, player, lines, advanced)
        lines.add(sign.meaning())
    }
}

class WarningSignElement(node: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElement(node, side, descriptor) {
    override fun getElectricalLoad(lrdu: LRDU) = null
    override fun getThermalLoad(lrdu: LRDU) = null
    override fun getConnectionMask(lrdu: LRDU) = 0
    override fun multiMeterString() = ""
    override fun thermoMeterString() = ""
    override fun initialize() {}
}

class WarningSignRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElementRender(entity, side, descriptor) {
    private val sign = descriptor as WarningSignDescriptor

    override fun draw() {
        super.draw()
        front.glRotateOnX()
        sign.drawItem(false)
    }
}

enum class WarningSigns(val title: String, val part: String, val icon: String) {
    HIGH_VOLTAGE("High Voltage Sign", "highvoltage", "highvoltagesign"),
    ARC_FLASH("Arc Flash Sign", "arcflash", "arcflashsign"),
    AUTHORIZED_ONLY("Authorized Personnel Only Sign", "noentry", "authorizedpersonnelonlysign"),
    LOCKOUT("Lockout Sign", "lockout", "lockoutsign");

    val id get() = (85 shl 6) + ordinal

    fun meaning(): String = when (this) {
        HIGH_VOLTAGE -> tr("Danger: high voltage.")
        ARC_FLASH -> tr("Arc flash hazard: protective gear required.")
        AUTHORIZED_ONLY -> tr("Authorized personnel only.")
        LOCKOUT -> tr("Lockout in progress: do not switch on.")
    }

    companion object {
        @JvmStatic fun register() {
            val model = requireNotNull(Eln.obj.getObj("WarningSign"))
            for (sign in entries) {
                val name = mods.eln.i18n.I18N.TR_NAME(mods.eln.i18n.I18N.Type.NONE, sign.title)
                Eln.sixNodeItem.addDescriptor(sign.id, WarningSignDescriptor(name, sign, model))
            }
        }
    }
}
