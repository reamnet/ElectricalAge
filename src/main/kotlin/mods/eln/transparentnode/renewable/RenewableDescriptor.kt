package mods.eln.transparentnode.renewable

import mods.eln.Eln
import mods.eln.gl.GL11
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Direction
import mods.eln.node.transparent.PowerCabinetDescriptor
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/** ForkPatch solar cabinets drawn through the native 26.3 recording facade. */
class RenewableDescriptor @JvmOverloads constructor(
    name: String, val kind: RenewableKind, wallMounted: Boolean = false, val profile: ApsInverter? = null
) :
    PowerCabinetDescriptor(name, SolarElement::class.java, RenewableRender::class.java, wallMounted) {
    private val model = requireNotNull(Eln.obj.getObj(profile?.model ?: when (kind) {
        RenewableKind.MPPT -> if (wallMounted) "wallmppt" else "solarmppt"
        RenewableKind.HYBRID -> if (wallMounted) "wallhybrid" else "solarhybrid"
    }))
    init {
        if (profile?.managed == true || profile == ApsInverter.CENTRAL) {
            ghostGroup = mods.eln.ghost.GhostGroup().apply {
                addElement(0, 1, 0)
                if (profile == ApsInverter.CENTRAL) {
                    addElement(1, 0, 0)
                    addElement(1, 1, 0)
                }
            }
        }
    }
    fun draw(front: Direction, display: SolarDisplay? = null) {
        GL11.glPushMatrix(); GL11.glPushAttrib(0xFFFFF)
        try {
            if (profile != null) {
                val slimCase = profile.model.startsWith("solarinverter")
                (if (slimCase) front.inverse else front).glRotateXnRef()
                model.getPart("main")?.draw()
                model.getPart("case")?.draw()
                model.getPart("screen")?.draw()
                fun lamp(name: String, lit: Boolean) {
                    val part = model.getPart(name) ?: return
                    if (lit) mods.eln.misc.UtilsClient.drawLight(part) else part.draw()
                }
                lamp("lampgrid", display?.status in setOf("GRID", "GRID_CHARGING", "EXPORTING"))
                lamp("lampisland", display?.status in setOf("BATTERY", "SOLAR"))
                lamp("ledsun", (display?.pvWatts ?: 0.0) > 1)
                lamp("ledcharge", (display?.watts ?: 0.0) > 1)
                lamp("ledfull", display?.status == "CURTAILED")
                if (slimCase) {
                    // The donor wall plate has an open back. The freestanding version needs a rear panel.
                    GL11.glDisable(GL11.GL_TEXTURE_2D)
                    GL11.glColor3f(.28f,.33f,.38f)
                    GL11.glBegin(GL11.GL_QUADS)
                    GL11.glNormal3f(-1f,0f,0f)
                    GL11.glVertex3d(-.002,-.48,-.36); GL11.glVertex3d(-.002,-.48,.36)
                    GL11.glVertex3d(-.002,.48,.36); GL11.glVertex3d(-.002,.48,-.36)
                    GL11.glEnd()
                }
                if (profile.managed) {
                    GL11.glRotatef(-90f,0f,1f,0f)
                    mods.eln.client.power.PowerPanelDisplay.number(profile.voltage,-.073,
                        if (wallMounted) 1.08 else 1.11, if (wallMounted) -.202 else .308,3,.055)
                }
                return
            }
            front.inverse.glRotateZnRef()
            GL11.glDisable(GL11.GL_TEXTURE_2D)
            fun part(name: String, r: Float, g: Float, b: Float) {
                GL11.glColor3f(r, g, b); model.getPart(name)?.drawNoBind()
            }
            part("Case", .77f, .80f, .82f); part("Trim", .17f, .20f, .23f)
            part("Solar", .12f, .55f, .92f); part("Grid", .08f, .24f, .55f)
            part("Output", .97f, .37f, .05f); part("Return", .1f, .12f, .14f)
            SolarFrontPanel.draw(model, display, kind == RenewableKind.HYBRID)
        } finally { GL11.glPopAttrib(); GL11.glPopMatrix() }
    }
    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(Direction.ZP)
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        if (profile != null) {
            lines.add(tr("%1$ V output; %2$ W maximum", profile.voltage.toInt(), profile.rating.toInt()))
            lines.add(tr("PV input: up to 600 V and %1$ A", profile.pvAmps.toInt()))
            lines.add(if (profile.gridTie) tr("Grid following; output requires a live bus") else tr("Isolated load output"))
            if (profile.managed) lines.add(tr("Use a %1$ V managed battery bank", profile.batteryVoltage.toInt()))
            return
        }
        if (kind == RenewableKind.MPPT) {
            lines.add(tr("10000 W MPPT solar controller; programmable 12 to 3200 V output"))
            lines.add(tr("Optional grid feed on orange output; match nominal bus voltage first"))
            lines.add(tr("Grid feed requires a live grid that accepts reverse power"))
        } else {
            lines.add(tr("20000 W hybrid solar inverter; 120 or 240 V output"))
            lines.add(tr("Solar first with grid assist, grid first, solar only or grid only"))
        }
        lines.add(if (wallMounted) tr("Wall cables: blue left PV+; black bottom PV-; orange right output")
            else tr("Blue left: solar positive; black rear: solar return; orange right: output"))
        if (kind == RenewableKind.HYBRID) lines.add(if (wallMounted) tr("Dark blue top: optional grid input") else tr("Dark blue front: optional grid input"))
        lines.add(tr("Solar input: 6 to 51200 V; 200 A maximum; output never feeds back into inputs"))
        lines.add(tr("Internal 5000 J DC link; use a UPS or batteries for sustained storage"))
    }
}
