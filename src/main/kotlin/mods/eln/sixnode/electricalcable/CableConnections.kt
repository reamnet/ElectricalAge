package mods.eln.sixnode.electricalcable

import mods.eln.node.NodeBase
import mods.eln.sim.ElectricalConnection
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.nbt.NbtElectricalLoad

/** The default load carries its bundle identity through every native connection path, including voxel pins.
 * Only topology construction expands cores; no world searches or routing work occurs during a solve. */
interface CableBundleLoad {
    fun coreColors(): IntArray
    fun coreLoads(): Array<out ElectricalLoad>
}

class UtilityConductorLoad(private val cable: UtilityCableElement,index: Int):
    NbtElectricalLoad("conductor$index"), CableBundleLoad {
    override fun coreColors()=cable.activeColors()
    override fun coreLoads()=cable.conductorLoads
}

class GroundTerminalLoad: NbtElectricalLoad("electricalLoad")

object CableConnections {
    data class CorePair(val a: Int,val b: Int)
    fun ground(color: Int)=color==2 || color==5 || color==13
    fun neutral(color: Int)=color==7 || color==11 || color==15
    fun defaultCore(colors: IntArray)=colors.indexOfFirst { !ground(it) && !neutral(it) }.takeIf { it>=0 }
        ?: colors.indexOfFirst { neutral(it) }.coerceAtLeast(0)
    /** Match bundle-to-bundle by color, and a scalar tap to exactly one requested/default core. */
    fun route(a: IntArray?,maskA: Int,b: IntArray?,maskB: Int): List<CorePair> {
        if(a==null && b==null)return listOf(CorePair(0,0))
        if(a!=null && b!=null)return a.indices.mapNotNull { i->b.indexOf(a[i]).takeIf { it>=0 }?.let { CorePair(i,it) } }
        fun selected(colors: IntArray,mask: Int): Int = if(mask and (NodeBase.maskColorCareData or NodeBase.maskColorData)==0)defaultCore(colors)
            else colors.indexOf((mask shr NodeBase.maskColorShift) and 15)
        return if(a!=null) selected(a,maskB).takeIf { it>=0 }?.let { listOf(CorePair(it,0)) } ?: emptyList()
            else selected(b!!,maskA).takeIf { it>=0 }?.let { listOf(CorePair(0,it)) } ?: emptyList()
    }
    data class Ends(val a: ElectricalLoad, val b: ElectricalLoad)

    @JvmStatic fun create(a: ElectricalLoad?, maskA: Int, b: ElectricalLoad?, maskB: Int): List<ElectricalConnection> =
        ends(a, maskA, b, maskB).map { ElectricalConnection(it.a, it.b) }

    /** Resolve the same core pairs for connection construction and stored-joint verification. */
    @JvmStatic fun ends(a: ElectricalLoad?, maskA: Int, b: ElectricalLoad?, maskB: Int): List<Ends> {
        if (a == null || b == null) return emptyList()
        val ca = (a as? CableBundleLoad)?.takeIf { it.coreLoads().size > 1 }
        val cb = (b as? CableBundleLoad)?.takeIf { it.coreLoads().size > 1 }
        val colorsA = ca?.coreColors()
        val colorsB = cb?.coreColors()
        if (unmatchedGround(colorsA, b, maskB) || unmatchedGround(colorsB, a, maskA)) return emptyList()
        return route(colorsA, groundMask(colorsB, a, maskA), colorsB, groundMask(colorsA, b, maskB)).map { pair ->
            Ends(ca?.coreLoads()?.get(pair.a) ?: a, cb?.coreLoads()?.get(pair.b) ?: b)
        }
    }

    private val COLOR_BITS = NodeBase.maskColorCareData or NodeBase.maskColorData

    private fun unmatchedGround(colors: IntArray?, peer: ElectricalLoad, mask: Int) =
        colors != null && peer is GroundTerminalLoad && mask and COLOR_BITS == 0 && colors.none(::ground)

    private fun groundMask(colors: IntArray?, peer: ElectricalLoad, mask: Int): Int {
        if (colors == null || peer !is GroundTerminalLoad || mask and COLOR_BITS != 0) return mask
        val color = colors.firstOrNull(::ground) ?: return mask
        return (1 shl NodeBase.maskColorCareShift) or (color shl NodeBase.maskColorShift)
    }
}
