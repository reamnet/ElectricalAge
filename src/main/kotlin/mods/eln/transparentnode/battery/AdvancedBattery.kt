package mods.eln.transparentnode.battery

import mods.eln.Eln
import mods.eln.ElnConfig
import mods.eln.ghost.GhostGroup
import mods.eln.i18n.I18N.tr
import mods.eln.item.Lockable
import mods.eln.item.Lockout
import mods.eln.misc.Direction
import mods.eln.misc.LRDU
import mods.eln.misc.Utils
import mods.eln.misc.VoltageLevelColor
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.NodePeriodicPublishProcess
import mods.eln.node.RemoteSwitch
import mods.eln.node.TelemetryDevice
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeDescriptor
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.server.SaveConfig
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.PhysicalConstant.Tamb
import mods.eln.sim.ThermalLoad
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.SwitchableVoltageSource
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.sim.nbt.NbtThermalLoad
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.FluidTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs

class AdvancedBatteryDescriptor(name: String, val profile: BatteryProfile) :
    TransparentNodeDescriptor(name, AdvancedBatteryElement::class.java, AdvancedBatteryRender::class.java) {
    internal val model = requireNotNull(Eln.obj.getObj(if (profile.industrial) "batterycontainer" else "batterychem"))
    private val spec = if (!profile.industrial) profile.chemistry.renderSpec else when (profile.family) {
        BatteryFamily.LIFEPO4 -> "container"
        else -> "container_${profile.chemistry.renderSpec}"
    }

    init {
        voltageLevelColor = VoltageLevelColor.fromVoltage(profile.voltage)
        if (profile.industrial) setGhostGroup(GhostGroup().apply {
            addRectangle(0, 3, 0, 1, 0, 0)
            removeElement(0, 0, 0)
        })
    }

    override fun mustHaveFloor() = true
    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw()
    internal fun draw() {
        for (part in listOf("main", "plugPlus", "plugMinus", "battery_$spec")) model.getPart(part)?.draw()
    }

    override fun addInformation(stack: ItemStack, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        super.addInformation(stack, player, lines, advanced)
        profile.chemistry.addInformation(lines, profile.voltage)
        lines.add("${Utils.plotVolt(profile.voltage).trim()} / ${Utils.plotPower(profile.power).trim()} / ${Utils.plotEnergy(profile.energy).trim()}")
        val bank = BatteryBank(profile)
        mods.eln.generic.ItemNbt.get(stack)?.let(bank::read)
        lines.add(tr("Charge: %1$", Utils.plotPercent(bank.charge).trim()))
        lines.add(tr("Positive terminal on the left of the front. Return on the right."))
        if (profile.industrial) lines.add(tr("Integrated battery management and liquid cooling"))
    }
}

class AdvancedBatteryElement(node: TransparentNode, descriptor: TransparentNodeDescriptor) :
    TransparentNodeElement(node, descriptor), TelemetryDevice, RemoteSwitch, Lockable {
    private val desc = descriptor as AdvancedBatteryDescriptor
    private val profile = desc.profile
    val industrial get() = profile.industrial
    val bank = BatteryBank(profile)
    override val lockout = Lockout()
    val plus: NbtElectricalLoad = BatteryTerminal("bankPlus", this, ::readings)
    val minus: NbtElectricalLoad = BatteryTerminal("bankMinus", this, ::readings)
    private val cellPlus = NbtElectricalLoad("cellPlus")
    private val cellMinus = NbtElectricalLoad("cellMinus")
    private val plusResistance = Resistor(plus, cellPlus)
    private val minusResistance = Resistor(minus, cellMinus)
    private val ground = Resistor(minus, null)
    private val source = SwitchableVoltageSource("bankCell").apply { connectTo(cellPlus, cellMinus) }
    val thermal = NbtThermalLoad("bankThermal")
    val temperature get() = thermal.Tc + Tamb
    val openCircuitVoltage get() = bank.voltage
    val terminalVoltage get() = plus.u - minus.u
    var terminalWatts = 0.0
        private set
    var enabled = true
        private set
    var hot = false
        private set
    private var lastState = ""
    private var housekeeping = 1.0
    private var coldFactor = 1.0
    private val maxHeat = profile.ratedAmps * profile.ratedAmps * profile.resistance * 1.44
    private val allowedRise = (minOf(profile.family.warmLimit, 60.0) - 35.0).coerceAtLeast(10.0)
    private val baseThermalResistance = allowedRise / maxHeat
    internal val port = BatteryBankPort(bank, cellPlus, cellMinus, plus, minus, source,
        { enabled && !isBurnt && !lockout.isLocked && !hot && !bank.vented }, { temperature })
    val fault get() = when {
        isBurnt -> "FAILED"
        bank.vented -> "VENTED"
        hot -> "OVER_TEMPERATURE"
        else -> port.fault
    }
    val state get() = fault.ifEmpty {
        when {
            lockout.isLocked -> "LOCKED_OUT"
            !enabled -> "ISOLATED"
            terminalWatts > 1 -> if (port.limited) "DISCHARGING_LIMITED" else "DISCHARGING"
            terminalWatts < -1 -> if (port.limited) "CHARGING_LIMITED" else "CHARGING"
            bank.energy <= bank.dischargeReserve + 1e-6 -> "LOW_CHARGE"
            bank.charge >= 1 - 1e-9 -> "FULL"
            temperature < -10 && profile.chemistry.coldChargeDamage -> "COLD_CHARGE_BLOCKED"
            else -> "READY"
        }
    }

    init {
        grounded = false
        listOf(plus, minus, cellPlus, cellMinus).forEach { it.rs = .000001 }
        electricalLoadList.addAll(listOf(plus, minus, cellPlus, cellMinus))
        electricalComponentList.addAll(listOf(source, plusResistance, minusResistance, ground, Resistor(plus, null).setR(1e10)))
        thermalLoadList.add(thermal)
        thermal.C = maxHeat * 30.0 / allowedRise * (if (profile.industrial) 3 else 1)
        thermal.Rp = baseThermalResistance / profile.cooling
        slowPreProcessList.add(IProcess(::preStep))
        electricalProcessList.add(IProcess(::account))
        slowProcessList.add(NodePeriodicPublishProcess(node, 0.5, 0.0))
    }

    override fun initialize() {
        updateResistance()
        connect()
    }

    override fun connectJob() {
        super.connectJob()
        Eln.simulator.mna.addProcess(port)
    }

    override fun disconnectJob() {
        Eln.simulator.mna.removeProcess(port)
        terminalWatts = 0.0
        super.disconnectJob()
    }

    private fun updateResistance() {
        val half = profile.resistance * coldFactor / 2
        plusResistance.r = half
        minusResistance.r = half
        ground.r = if (grounded) 0.001 else 1e10
    }

    override fun onGroundedChangedByClient() {
        updateResistance()
        reconnect()
        needPublish()
    }

    override fun getElectricalLoad(side: Direction, lrdu: LRDU): ElectricalLoad? = when {
        lrdu != LRDU.Down -> null
        side == front.left() -> plus
        side == front.right() && !grounded -> minus
        else -> null
    }

    override fun getConnectionMask(side: Direction, lrdu: LRDU) =
        if (getElectricalLoad(side, lrdu) == null) 0 else NodeBase.maskElectricalPower

    override fun getThermalLoad(side: Direction, lrdu: LRDU): ThermalLoad? = null

    private fun preStep(dt: Double) {
        val temp = temperature
        val factor = profile.chemistry.resistanceFactor(temp)
        if (abs(factor / coldFactor - 1) > 0.05) {
            coldFactor = factor
            updateResistance()
        }
        if (temp >= profile.tripTemperature) hot = true
        else if (temp <= profile.tripTemperature - 10.0) hot = false
        if (!bank.vented && temp >= profile.family.warmLimit) {
            bank.vent(SaveConfig.instance?.batteryAging != false)
            ventEffects()
        }
        // The donor runaway curve is bounded and consumes stored work instead of supplying extra output.
        if (!bank.vented) {
            val runaway = profile.chemistry.runawayPower(temp, profile.power).coerceAtMost(profile.power * 0.5)
            if (runaway > 0) thermal.moveEnergyTo(-bank.transfer(-runaway * dt))
        }
        housekeeping += dt
        if (housekeeping >= 1.0) {
            housekeeping = 0.0
            updateCooling()
        }
    }

    private fun account(dt: Double) {
        port.finishStep()
        val amps = source.i
        terminalWatts = (terminalVoltage * amps).takeIf(Double::isFinite) ?: 0.0
        val accepted = bank.transfer(-port.cellWatts * dt)
        val limiterLoss = (-source.p * dt - accepted).coerceAtLeast(0.0)
        thermal.moveEnergyTo(limiterLoss + dt * (plusResistance.p + minusResistance.p + ground.p).coerceAtLeast(0.0))
        if (SaveConfig.instance?.batteryAging != false) bank.wear(dt, amps, temperature, ElnConfig.batteryLifeFactor)
        if (lastState != state) {
            lastState = state
            needPublish()
        }
    }

    private fun updateCooling() {
        val level = world() as? ServerLevel ?: return
        val position = coordonate().pos()
        var cooling = profile.cooling
        for (direction in net.minecraft.core.Direction.entries) {
            val at = position.relative(direction)
            val chunk = level.chunkSource.getChunkNow(at.x shr 4, at.z shr 4) ?: continue
            val block = chunk.getBlockState(at)
            cooling += when {
                block.`is`(Blocks.BLUE_ICE) -> 4.0
                block.`is`(Blocks.PACKED_ICE) -> 3.0
                block.`is`(Blocks.ICE) -> 2.0
                block.fluidState.`is`(FluidTags.WATER) -> 1.0
                else -> 0.0
            }
        }
        thermal.Rp = baseThermalResistance / (cooling + BatteryFanCooling.at(level, position))
    }

    private fun ventEffects() {
        if (!ElnConfig.batteryVentEffects()) return
        val level = world() as? ServerLevel ?: return
        val at = coordonate().pos()
        level.sendParticles(ParticleTypes.CLOUD, at.x + .5, at.y + .9, at.z + .5, 12, .23, .15, .23, .02)
        level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .4f, .9f)
    }

    override fun onBlockActivated(player: Player, side: Direction, vx: Float, vy: Float, vz: Float): Boolean {
        if (Lockout.tryUse(this, coordonate(), player)) return true
        if (!bank.vented || !player.mainHandItem.`is`(Items.WATER_BUCKET)) return false
        if (player.isSpectator || !player.mayBuild() || !player.level().mayInteract(player, coordonate().pos())) return true
        if (thermal.ambient + Tamb > profile.tripTemperature - 10) return true
        thermal.towards(0.0)
        if (bank.resetVenting(temperature)) {
            if (!player.abilities.instabuild) player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.BUCKET))
            hot = false
            needPublish()
        }
        return true
    }

    override fun setRemoteClosed(closed: Boolean): Boolean {
        if (closed && (isBurnt || lockout.isLocked || bank.vented || hot || !port.canClose)) return false
        enabled = closed
        needPublish()
        return true
    }

    override fun lockoutChanged() {
        if (lockout.isLocked) enabled = false
        needPublish()
    }

    override fun hasGui() = true
    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer): Byte {
        val command = stream.readByte()
        if (DeviceControl.authorizedMenu(player, coordonate().pos(), mods.eln.gui.ElnNodeMenu.TRANSPARENT)) {
            when (command.toInt()) {
                80 -> setRemoteClosed(!enabled)
                -127 -> {
                    grounded = stream.readBoolean()
                    onGroundedChangedByClient()
                }
            }
        }
        return command
    }

    fun readings(): BatteryReadout {
        val usable = if (enabled && !lockout.isLocked && fault.isEmpty()) (bank.energy - bank.dischargeReserve).coerceAtLeast(0.0) else 0.0
        val runtime = if (terminalWatts > 1 && port.cellWatts > 1) usable / port.cellWatts else 0.0
        return BatteryReadout(1, bank.charge, bank.energy, bank.capacity, terminalWatts, temperature, bank.life,
            terminalVoltage, source.i, state, fault.isNotEmpty() || lockout.isLocked, enabled && !lockout.isLocked, runtime,
            profile.nominalCoulombs * bank.life, usable, port.cellWatts)
    }

    override fun telemetry(): DeviceTelemetry = readings().telemetry(label.ifEmpty { desc.name })
    override fun getWaila(): Map<String, String> = readings().lines()
    override fun multiMeterString(side: Direction) = Utils.plotVolt("Battery: ", terminalVoltage) + Utils.plotAmpere(" ", source.i)
    override fun thermoMeterString(side: Direction) = Utils.plotCelsius("Battery: ", thermal.Tc)
    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        readings().write(stream)
    }

    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        bank.read(nbt)
        port.read(nbt)
        lockout.readFromNBT(nbt)
        hot = nbt.getBooleanOr("thermalCutoff", false)
        enabled = nbt.getBooleanOr("batteryEnabled", true) && !lockout.isLocked
    }

    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        bank.write(nbt)
        port.write(nbt)
        lockout.writeToNBT(nbt)
        nbt.putBoolean("thermalCutoff", hot)
        nbt.putBoolean("batteryEnabled", enabled)
    }

    override fun getItemStackNBT() = CompoundTag().also(bank::write)
    override fun readItemStackNBT(nbt: CompoundTag?) {
        if (nbt != null) bank.read(nbt)
    }
}
