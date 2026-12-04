package mods.eln.misc

import mods.eln.node.GhostNode
import mods.eln.node.NodeBase
import mods.eln.sim.ElectricalLoad
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack

class GhostPowerNode private constructor(
    origin: Coordonate, front: Direction, offset: Coordonate,
    val load: ElectricalLoad?,
    private val terminal: (Direction?, LRDU?) -> ElectricalLoad?
) : GhostNode() {
    constructor(origin: Coordonate, front: Direction, offset: Coordonate, load: ElectricalLoad) :
        this(origin, front, offset, load, { _, _ -> load })
    constructor(origin: Coordonate, front: Direction, offset: Coordonate, terminal: (Direction?, LRDU?) -> ElectricalLoad?) :
        this(origin, front, offset, null, terminal)

    val coord = Coordonate(offset).apply {
        applyTransformation(front, origin)
        dimention = origin.dimention
    }

    fun initialize() {
        onBlockPlacedBy(coord, Direction.XN, null, null)
    }

    override fun initializeFromThat(front: Direction?, entityLiving: LivingEntity?, itemStack: ItemStack?) {
        connect()
    }

    override fun initializeFromNBT() {
    }

    override fun getSideConnectionMask(directionA: Direction?, lrduA: LRDU?) =
        if (terminal(directionA, lrduA) != null) NodeBase.maskElectricalPower else 0

    override fun getThermalLoad(directionA: Direction?, lrduA: LRDU?) = null

    override fun getElectricalLoad(directionB: Direction?, lrduB: LRDU?) = terminal(directionB, lrduB)
}
