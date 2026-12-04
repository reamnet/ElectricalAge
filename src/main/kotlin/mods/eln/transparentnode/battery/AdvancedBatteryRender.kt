package mods.eln.transparentnode.battery

import mods.eln.client.power.PowerPanelDisplay
import mods.eln.gl.GL11
import mods.eln.node.transparent.TransparentNodeDescriptor
import mods.eln.node.transparent.TransparentNodeElementRender
import mods.eln.node.transparent.TransparentNodeEntity
import java.io.DataInputStream

interface BatteryReadoutView {
    val sample: BatteryReadout
}

class AdvancedBatteryRender(entity: TransparentNodeEntity, descriptor: TransparentNodeDescriptor) :
    TransparentNodeElementRender(entity, descriptor), BatteryReadoutView {
    private val desc = descriptor as AdvancedBatteryDescriptor
    override var sample = BatteryReadout()
        private set

    override fun networkUnserialize(stream: DataInputStream) {
        super.networkUnserialize(stream)
        sample = BatteryReadout.read(stream)
    }

    override fun draw() {
        front.glRotateXnRef()
        desc.draw()
        if (desc.profile.industrial) {
            desc.model.getPart("screen")?.draw()
            GL11.glPushMatrix()
            try {
                GL11.glRotatef(-90f, 0f, 1f, 0f)
                PowerPanelDisplay.number(100 * sample.charge, -.318, .73, .475, 3, .073)
            } finally {
                GL11.glPopMatrix()
            }
        }
    }

    fun toggle() = clientSendId(80)
    fun ground() = clientSendBoolean((-127).toByte(), !grounded)
    fun groundConnected() = grounded
}
