package mods.eln.transparentnode.cord

import mods.eln.Eln
import mods.eln.gl.GL11
import mods.eln.misc.Direction
import mods.eln.misc.preserveMatrix
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object CordGeometry {
    private const val CABLE_CENTER_Y = -.1
    private const val RELIEF_END = -.224

    fun world(front: Direction, v: Vec3): Vec3 = when (front) {
        Direction.YP -> Vec3(v.x, v.z, -v.y)
        Direction.YN -> Vec3(v.x, -v.z, v.y)
        else -> {
            val r = DoubleArray(3)
            front.right().applyTo(r, v.x)
            front.applyTo(r, v.z)
            Vec3(r[0], v.y, r[2])
        }
    }

    fun rotate(front: Direction) {
        when (front) {
            Direction.YP -> GL11.glRotatef(-90f, 1f, 0f, 0f)
            Direction.YN -> GL11.glRotatef(90f, 1f, 0f, 0f)
            else -> front.inverse.glRotateZnRef()
        }
    }
    fun offset(socket: Int,strip: Boolean)=if(strip)Vec3((socket%3-1)*.25,if(socket<3).02 else .22,0.0) else Vec3(0.0,socket*.26,0.0)
    fun tip(socket: Int,horizontal: Boolean,strip: Boolean,recessed: Boolean=false,cabinet: Boolean=false): Vec3 {
        if(cabinet)return CompactSocketGeometry.tip(socket)
        val v=Vec3(0.0,CABLE_CENTER_Y,RELIEF_END).add(offset(socket,strip))
        val rotated=if(horizontal)Vec3(-v.y,v.x,v.z) else v
        return if(recessed)rotated.add(0.0,0.0,1.0) else rotated
    }
    fun plug(front: Direction,rating: CordRating,socket: Int,horizontal: Boolean,strip: Boolean)=preserveMatrix {
        rotate(front);if(horizontal)GL11.glRotatef(90f,0f,0f,1f)
        val v=offset(socket,strip);GL11.glTranslated(v.x,v.y,v.z);plug(rating)
    }
    fun plug(rating: CordRating)=preserveMatrix {
        val model=requireNotNull(Eln.obj.getObj(when { rating==CordRating.V240_30->"nema1030plug";rating.industrial->"industrialmachineplug";rating==CordRating.V120->"nema520plug";else->"nema620plug" }))
        GL11.glPushAttrib(0xFFFF)
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D)
            GL11.glColor3f(.34f,.35f,.37f)
            requireNotNull(model.getPart("Case")).draw()

            GL11.glDisable(GL11.GL_TEXTURE_2D)
            GL11.glColor3f(.15f,.16f,.17f)
            requireNotNull(model.getPart("Grip")).drawNoBind()
            GL11.glColor3f(.84f,.70f,.40f)
            requireNotNull(model.getPart("Blades")).drawNoBind()
            val badge = rating.color
            GL11.glColor3f(badge[0],badge[1],badge[2])
            requireNotNull(model.getPart("Badge")).drawNoBind()
            drawStrainRelief()
        }finally { GL11.glPopAttrib() }
    }

    private fun drawStrainRelief() {
        GL11.glColor3f(.085f,.092f,.10f)
        sleeve(-.262, -.253, .043, .037)
        sleeve(-.253, -.231, .037, .023)
        sleeve(-.231, RELIEF_END, .023, .018)

        GL11.glColor3f(.17f,.18f,.19f)
        for (i in 0..2) {
            val z = -.253 + i * .007
            val radius = .042 - i * .004
            sleeve(z, z + .002, radius, radius - .001)
            sleeve(z + .002, z + .004, radius - .001, radius - .006)
        }
    }

    /** The tapered boot surrounds the cord end at RELIEF_END. */
    private fun sleeve(start: Double, end: Double, startRadius: Double, endRadius: Double) {
        val sides = 12
        GL11.glBegin(GL11.GL_QUADS)
        for (side in 0 until sides) {
            val a = 2 * PI * side / sides
            val b = 2 * PI * (side + 1) / sides
            val mid = (a + b) / 2
            GL11.glNormal3f(cos(mid).toFloat(),sin(mid).toFloat(),0f)
            GL11.glVertex3d(startRadius * cos(a),CABLE_CENTER_Y + startRadius * sin(a),start)
            GL11.glVertex3d(startRadius * cos(b),CABLE_CENTER_Y + startRadius * sin(b),start)
            GL11.glVertex3d(endRadius * cos(b),CABLE_CENTER_Y + endRadius * sin(b),end)
            GL11.glVertex3d(endRadius * cos(a),CABLE_CENTER_Y + endRadius * sin(a),end)
        }
        GL11.glEnd()
    }
}
