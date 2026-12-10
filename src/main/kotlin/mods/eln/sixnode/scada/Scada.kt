package mods.eln.sixnode.scada

import mods.eln.Eln
import mods.eln.gui.ElnNodeMenu
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Direction
import mods.eln.misc.LRDU
import mods.eln.misc.Obj3D
import mods.eln.misc.UtilsClient
import mods.eln.network.ClientValues
import mods.eln.network.ElnNet
import mods.eln.node.DeviceControl
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeDescriptor
import mods.eln.node.six.SixNodeElement
import mods.eln.node.six.SixNodeElementRender
import mods.eln.node.six.SixNodeEntity
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.nuclear.NuclearReactorControls
import mods.eln.nuclear.NuclearScadaTelemetry
import mods.eln.nuclear.NuclearFluidModule
import mods.eln.sim.IProcess
import mods.eln.transparentnode.industrial.ScadaLink
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.UUID
import java.util.WeakHashMap

// Adapted from the pinned donor Scada.kt under LGPL v3.0.
abstract class ScadaDescriptor(name: String, element: Class<out SixNodeElement>, render: Class<out SixNodeElementRender>) :
    SixNodeDescriptor(name, element, render) {
    override fun getFrontFromPlace(side: Direction, player: Player): LRDU =
        if (side.isY) super.getFrontFromPlace(side, player) else LRDU.Left
    override fun hasItemDraw() = true
}

class ScadaMonitorDescriptor(name: String, model: Obj3D) :
    ScadaDescriptor(name, ScadaMonitorElement::class.java, ScadaMonitorRender::class.java) {
    private val housing = model.getPart("case")
    private val screen = model.getPart("screen")
    private val ok = model.getPart("ledok")
    private val alarm = model.getPart("ledalarm")
    override fun drawItem(entity: Boolean) = draw(0, 0)
    fun draw(alarms: Int, devices: Int) {
        housing.draw()
        if (devices > 0) UtilsClient.drawLight(screen) else screen.draw()
        if (alarms == 0 && devices > 0) UtilsClient.drawLight(ok) else ok.draw()
        if (alarms > 0 && System.currentTimeMillis() / 400 % 2 == 0L) UtilsClient.drawLight(alarm) else alarm.draw()
    }
}

class ScadaTransmitterDescriptor(name: String, model: Obj3D) :
    ScadaDescriptor(name, ScadaTransmitterElement::class.java, ScadaTransmitterRender::class.java) {
    private val housing = model.getPart("case")
    private val antenna = model.getPart("antenna")
    private val led = model.getPart("led")
    override fun drawItem(entity: Boolean) = draw(false)
    fun draw(sending: Boolean) {
        housing.draw()
        antenna.draw()
        if (sending && System.currentTimeMillis() / 700 % 3 == 0L) UtilsClient.drawLight(led) else led.draw()
    }
}

abstract class ScadaPart(node: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElement(node, side, descriptor) {
    var channel = "SCADA"
        private set

    final override fun getElectricalLoad(lrdu: LRDU) = null
    final override fun getThermalLoad(lrdu: LRDU) = null
    final override fun getConnectionMask(lrdu: LRDU) = 0
    final override fun multiMeterString() = ""
    final override fun thermoMeterString() = ""
    final override fun initialize() {}
    final override fun hasGui() = true

    protected fun world() = coordonate.world() as? ServerLevel

    protected open fun receive(id: Int, input: DataInputStream, player: ServerPlayer, menu: ElnNodeMenu) {}

    final override fun networkUnserialize(input: DataInputStream, player: ServerPlayer) {
        if (!DeviceControl.authorizedMenu(player, coordonate.pos(), ElnNodeMenu.SIX, slot)) return
        val menu = player.containerMenu as ElnNodeMenu
        val id = input.readUnsignedByte()
        if (id == SET_CHANNEL) {
            val value = cleanChannel(input.readUTF())
            if (value != channel) {
                channel = value
                channelChanged()
                needPublish()
            }
        } else receive(id, input, player, menu)
    }

    protected open fun channelChanged() {}

    override fun readFromNBT(tag: CompoundTag) {
        super.readFromNBT(tag)
        channel = cleanChannel(tag.getStringOr("channel", "SCADA"))
    }

    override fun writeToNBT(tag: CompoundTag) {
        super.writeToNBT(tag)
        tag.putString("channel", channel)
    }

    override fun networkSerialize(output: DataOutputStream) {
        super.networkSerialize(output)
        output.writeUTF(channel)
    }

    companion object {
        const val SET_CHANNEL = 1
        private fun cleanChannel(text: String) =
            ClientValues.cut(text.filterNot { it.isISOControl() || it == '§' }.trim(), 32)
    }
}

class ScadaTransmitterElement(node: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    ScadaPart(node, side, descriptor) {
    override fun connectJob() {
        super.connectJob()
        if (!sixNode.isDestructing) world()?.let { live.getOrPut(it) { linkedSetOf() }.add(this) }
    }

    override fun disconnectJob() {
        world()?.let { live[it]?.remove(this) }
        super.disconnectJob()
    }

    // Donor's bounded direct block lookup, including every voxel element slot.
    fun devices(world: ServerLevel): List<DeviceRef> {
        val center = coordonate.pos()
        val found = ArrayList<DeviceRef>()
        for (dx in -RANGE..RANGE) for (dy in -RANGE..RANGE) for (dz in -RANGE..RANGE) {
            val at = center.offset(dx, dy, dz)
            val elements = when (val node = ScadaLink.loadedNode(world, at)) {
                is SixNode -> node.sideElementList.asSequence().filterNotNull()
                is TransparentNode -> sequenceOf(node.element).filterNotNull()
                else -> continue
            }
            for (element in elements) {
                if (!ScadaDevices.supported(element)) continue
                DeviceRef.of(element)?.let { found.add(it) }
                if (found.size >= MAX_REPORTED) return found
            }
        }
        return found
    }

    override fun getWaila() = linkedMapOf(tr("Channel") to channel)

    companion object {
        const val RANGE = 2
        const val MAX_REPORTED = 8
        private val live = WeakHashMap<ServerLevel, MutableSet<ScadaTransmitterElement>>()

        fun nearby(world: ServerLevel, origin: BlockPos, channel: String): Sequence<ScadaTransmitterElement> =
            live[world].orEmpty().asSequence().filter { transmitter ->
                val at = transmitter.coordonate.pos()
                transmitter.channel == channel && at.distSqr(origin) <= ScadaMonitorElement.WIRELESS_RANGE_SQUARED &&
                    (ScadaLink.loadedNode(world, at) as? SixNode)?.getElement(transmitter.slot) === transmitter
            }.sortedBy { it.coordonate.pos().asLong() }
    }
}

data class MonitorLine(val name: String, val info: List<String>, val alarm: Boolean,
                       val controls: List<ScadaContact>, val linked: Boolean)

data class MonitorView @JvmOverloads constructor(val revision: Int, val lines: List<MonitorLine>, val watching: Boolean = false) {
    val alarms get() = lines.count { it.alarm }

    fun write(out: DataOutputStream) {
        out.writeInt(revision)
        out.writeBoolean(watching)
        out.writeByte(lines.size)
        for (row in lines) {
            out.writeUTF(row.name.take(160))
            out.writeByte(row.info.size)
            row.info.forEach { out.writeUTF(it.take(120)) }
            out.writeBoolean(row.alarm)
            out.writeByte(row.controls.size)
            row.controls.forEach { out.writeByte(it.circuit); out.writeUTF(it.label); out.writeBoolean(it.closed) }
            out.writeBoolean(row.linked)
        }
    }
    companion object {
        @JvmStatic fun read(input: DataInputStream): MonitorView {
            val revision = input.readInt()
            val watching = input.readBoolean()
            val count = input.readUnsignedByte()
            if (count > ScadaMonitorElement.MAX_DEVICES) throw IOException("Invalid SCADA device count")
            return MonitorView(revision, List(count) {
                val name = input.readUTF()
                val info = List(input.readUnsignedByte().also { if (it > 16) throw IOException("Invalid SCADA readings") }) {
                    input.readUTF()
                }
                val alarm = input.readBoolean()
                val controls = List(input.readUnsignedByte().also { if (it > 12) throw IOException("Invalid SCADA controls") }) {
                    ScadaContact(input.readUnsignedByte(), input.readUTF(), input.readBoolean())
                }
                MonitorLine(name, info, alarm, controls, input.readBoolean())
            }, watching)
        }
    }
}

class ScadaMonitorElement(node: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    ScadaPart(node, side, descriptor) {
    private val linked = ArrayList<DeviceRef>()
    private val lastNames = HashMap<DeviceRef, String>()
    private val lastReported = LinkedHashMap<DeviceRef, Long>()
    private var current = emptyList<DeviceRef>()
    private var activeWireless = emptySet<DeviceRef>()
    private var timer = 0.0
    private var worldCount = 0
    private var worldAlarms = 0
    private var revision = 0
    private val sessions = WeakHashMap<ElnNodeMenu, Session>()
    private val watches = LinkedHashMap<UUID, Watch>()

    private data class Target(val ref: DeviceRef, val element: Any?, val line: MonitorLine)
    private data class Session(val revision: Int, val targets: List<Target>, val atTick: Long)
    private class Watch(val announced: MutableSet<DeviceRef>, var next: Long = 0)

    init {
        slowProcessList.add(IProcess { dt ->
            timer += dt
            if (timer >= 1.0) {
                timer = 0.0
                refresh()
            }
        })
    }

    fun addDevices(refs: List<DeviceRef>, player: ServerPlayer): List<DeviceRef> {
        val world = player.level()
        if (!canLink(player)) return emptyList()
        val added = ArrayList<DeviceRef>()
        for (ref in refs) {
            if (ref in linked || linked.size == MAX_DEVICES || !withinRange(ref, world) ||
                !world.mayInteract(player, ref.pos)) continue
            if (ref.reactor != null) {
                val address = if (ref.fluidModule) NuclearFluidModule.capture(player, ref.pos)
                    else NuclearScadaTelemetry.capture(player, ref.pos)
                if (address != ref.reactor) continue
            }
            if (ref.reactor == null && ref.element(world)?.let(ScadaDevices::supported) != true) continue
            linked.add(ref)
            added.add(ref)
        }
        if (added.isNotEmpty()) refresh()
        return added
    }

    private fun canLink(player: ServerPlayer): Boolean = this.world() === player.level() && !player.isSpectator &&
        player.mayBuild() && player.level().mayInteract(player, coordonate.pos()) &&
        coordonate.pos().distToCenterSqr(player.x, player.y, player.z) <= 64

    internal fun applyBulk(config: CompoundTag, player: ServerPlayer): Int {
        if (!canLink(player)) return 0
        val world = player.level()
        val settings = config.getCompound("settings").orElse(null) ?: return 0
        val type = config.getIntOr("id", -1)
        val mounted = config.getBooleanOr("mounted", false)
        return linked.count { target ->
            target.deviceId == type && (target.slot >= 0) == mounted && withinRange(target, world) &&
                world.mayInteract(player, target.pos) && target.element(world)?.let {
                    !deviceIsBurnt(it) && ScadaBulkSettings.apply(it, settings)
                } == true
        }
    }

    private fun withinRange(ref: DeviceRef, world: ServerLevel): Boolean {
        val radius = if (ref.reactor != null) NuclearReactorControls.MAX_LINK_DISTANCE else LINK_RANGE
        return ref.dimension == mods.eln.misc.Dimensions.id(world) && ref.pos.distSqr(coordonate.pos()) <= radius * radius
    }

    private fun transmitted(world: ServerLevel): List<DeviceRef> {
        if (channel.isEmpty()) return emptyList()
        return ScadaTransmitterElement.nearby(world, coordonate.pos(), channel)
            .flatMap { it.devices(world).asSequence() }.distinct().take(MAX_DEVICES).toList()
    }

    internal fun refresh() {
        val world = world() ?: return
        val now = world.gameTime
        val reported = transmitted(world)
        activeWireless = reported.toSet()
        for (ref in reported) lastReported[ref] = now
        lastReported.entries.removeIf { now - it.value > OFFLINE_KEEP_TICKS }
        current = (linked + reported + lastReported.keys).distinct().take(MAX_DEVICES)
        lastReported.keys.retainAll(current.toSet())
        lastNames.keys.retainAll(current.toSet())
        val visible = current.filter { it.reactor == null }
        val online = visible.mapNotNull { ref ->
            if (ref in linked || ref in reported) ref.element(world) else null
        }
        val alarms = online.count(ScadaDevices::alarm)
        if (worldCount != visible.size || worldAlarms != alarms) {
            worldCount = visible.size
            worldAlarms = alarms
            needPublish()
        }
        notifyWatches(world, now)
    }

    private fun notifyWatches(world: ServerLevel, now: Long) {
        val iterator = watches.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val player = world.server.playerList.getPlayer(entry.key)
            if (player == null) { iterator.remove(); continue }
            if (player.level() !== world || player.isSpectator || !world.mayInteract(player, coordonate.pos())) continue
            val alarms = view(player).filter { it.line.alarm }
            val watch = entry.value
            watch.announced.retainAll(alarms.map { it.ref }.toSet())
            if (now < watch.next) continue
            val raised = alarms.firstOrNull { it.ref !in watch.announced } ?: continue
            watch.announced.add(raised.ref)
            watch.next = now + 40
            player.sendSystemMessage(Component.literal(tr("SCADA alarm: %1$ at %2$", raised.line.name, raised.ref.pos.toShortString())))
        }
    }

    private fun view(player: ServerPlayer): List<Target> {
        val world = player.level()
        return current.mapNotNull { ref ->
            if (!world.mayInteract(player, ref.pos)) return@mapNotNull null
            val manual = ref in linked
            if (ref.reactor != null) {
                if (ref.fluidModule) {
                    val reading = NuclearScadaTelemetry.readFluidModule(player, coordonate.pos(), ref.reactor)
                        ?: return@mapNotNull null
                    fun connection(available: Boolean, connected: Boolean) = when {
                        !available -> tr("Unavailable")
                        connected -> tr("Connected")
                        else -> tr("Disconnected")
                    }
                    val line = MonitorLine(tr("Reactor Fluid Control Module"), listOf(
                        tr("Mode: %1$", reading.mode()),
                        tr("Water in: %1$% · %2$ g/s", reading.inletPosition(), reading.inletGramsPerSecond()),
                        tr("Steam out: %1$% · %2$ g/s", reading.outletPosition(), reading.outletGramsPerSecond()),
                        tr("Inlet: %1$", connection(reading.inletAvailable(), reading.inletConnected())),
                        tr("Outlet: %1$", connection(reading.outletAvailable(), reading.outletConnected())),
                        tr("Alarm: %1$", if (reading.alarm()) tr("Active") else tr("None"))),
                        reading.alarm(), emptyList(), manual)
                    return@mapNotNull Target(ref, null, line)
                }
                val reading = NuclearScadaTelemetry.read(player, coordonate.pos(), ref.reactor) ?: return@mapNotNull null
                fun runtime(seconds: Long) = if (seconds < 0) "—" else "${seconds / 60}m ${seconds % 60}s"
                fun label(name: String) = name.lowercase(java.util.Locale.ROOT).replace('_', ' ')
                val refuel = when {
                    !reading.autoRefuel() -> tr("Off")
                    reading.operatingPermission() -> tr("Armed")
                    else -> tr("On")
                }
                val line = MonitorLine(tr("Nuclear Reactor"), listOf(
                    tr("Mode: %1$  Grade: %2$", label(reading.state()), reading.grade()),
                    tr("Thermal: %1$ / %2$", mods.eln.api.Meters.watts(reading.actualThermal().toDouble()),
                        mods.eln.api.Meters.watts(reading.ratedThermal().toDouble())),
                    tr("Electrical: %1$  Net: %2$",
                        if (reading.electrical() >= 0) mods.eln.api.Meters.watts(reading.electrical().toDouble()) else "—",
                        if (reading.netAvailable()) mods.eln.api.Meters.watts(reading.net().toDouble()) else "—"),
                    tr("Supply: %1$  Steam: %2$",
                        if (reading.waterConnected()) tr("Connected") else tr("Disconnected"),
                        if (reading.steamConnected()) tr("Connected") else tr("Disconnected")),
                    tr("Shell: %1$ K  Pressure: %2$ bar", reading.temperature(), reading.pressure() / 100.0),
                    tr("Fuel: %1$%  Fresh: %2$", "%.1f".format(java.util.Locale.ROOT, reading.fuelPercent()), reading.fresh()),
                    tr("Spent: %1$ / %2$ %3$", reading.spent(), reading.spentCapacity(),
                        if (reading.pendingSpent()) tr("(one pending)") else if (reading.spentBlocked()) tr("(blocked)") else ""),
                    tr("Runtime: %1$  Supply: %2$", runtime(reading.assemblySeconds()), runtime(reading.supplySeconds())),
                    tr("Consumption: %1$ work/s", reading.centiWorkPerTick() / 5.0),
                    tr("Cycles: %1$  Auto Refuel: %2$", reading.cycles(), refuel),
                    tr("Alarms: %1$", reading.activeAlarms().joinToString(", ") { label(it) }.ifEmpty { tr("None") }),
                    tr("Sandbox: %1$", if (reading.sandboxEnabled())
                        "${label(reading.sandboxStage())} ${reading.sandboxProgress()}% · ${reading.sandboxIntensity()}%" else tr("Off")),
                    tr("Last shutdown: %1$", label(reading.shutdownReason()))),
                    reading.alarms() != 0 || reading.emergency(), emptyList(), manual)
                return@mapNotNull Target(ref, null, line)
            }
            val recentTransmission = ref in activeWireless
            val device = if (manual || recentTransmission) ref.element(world) else null
            if (device != null) {
                val name = ScadaDevices.name(device)
                lastNames[ref] = name
                Target(ref, device, MonitorLine(name, ScadaDevices.info(device).take(16), ScadaDevices.alarm(device),
                    if (deviceIsBurnt(device)) emptyList() else ScadaDevices.contacts(device), manual))
            } else {
                val name = lastNames[ref] ?: tr("Device at %1$ %2$ %3$", ref.x, ref.y, ref.z)
                val status = if (!manual && !recentTransmission) tr("Offline: transmitter unavailable")
                    else if (ref.loaded(world)) tr("Missing: device removed") else tr("Offline: chunk unloaded")
                Target(ref, null, MonitorLine(name, listOf(status), false, emptyList(), manual))
            }
        }
    }

    override fun channelChanged() {
        lastReported.clear()
        refresh()
    }

    private fun deviceIsBurnt(device: Any) = when (device) {
        is SixNodeElement -> device.isBurnt
        is TransparentNodeElement -> device.isBurnt
        else -> true
    }

    override fun receive(id: Int, input: DataInputStream, player: ServerPlayer, menu: ElnNodeMenu) {
        if (id == WATCH) {
            if (watches.remove(player.uuid) == null) {
                if (watches.size < MAX_WATCHES) watches[player.uuid] = Watch(view(player).filter { it.line.alarm }.map { it.ref }.toMutableSet())
                else player.sendOverlayMessage(Component.literal(tr("This monitor has no room for another alert subscription.")))
            }
            sendView(player, menu, true)
            return
        }
        if (id == SNAPSHOT) {
            sendView(player, menu, false)
            return
        }
        if (id != CONTROL && id != REMOVE) return
        val generation = input.readInt()
        val index = input.readUnsignedByte()
        val session = sessions[menu] ?: return
        if (generation != session.revision) return
        val target = session.targets.getOrNull(index) ?: return
        if (!player.level().mayInteract(player, target.ref.pos)) return
        if (id == REMOVE) {
            linked.remove(target.ref)
        } else {
            val circuit = input.readUnsignedByte()
            val closed = input.readBoolean()
            val device = target.ref.element(player.level()) ?: return
            val reachable = if (target.ref in linked) withinRange(target.ref, player.level())
                else target.ref in transmitted(player.level())
            if (device !== target.element || deviceIsBurnt(device) || !reachable ||
                target.line.controls.none { it.circuit == circuit } ||
                ScadaDevices.contacts(device).none { it.circuit == circuit }) return
            val accepted = ScadaLink.commandDevice(device, circuit, closed)
            if (!accepted) player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(tr("Switching refused by the device.")))
        }
        refresh()
        sendView(player, menu, true)
    }

    private fun sendView(player: ServerPlayer, menu: ElnNodeMenu, force: Boolean) {
        val view = snapshot(player, menu, force) ?: return
        val packet = ByteArrayOutputStream()
        DataOutputStream(packet).use { out ->
            out.writeByte(Eln.packetScadaView.toInt())
            out.writeInt(menu.containerId)
            view.write(out)
        }
        ElnNet.sendToPlayer(player, packet)
    }

    internal fun snapshot(player: ServerPlayer, menu: ElnNodeMenu, force: Boolean = false): MonitorView? {
        if (player.containerMenu !== menu || !DeviceControl.authorizedMenu(player, coordonate.pos(), ElnNodeMenu.SIX, slot)) return null
        val previous = sessions[menu]
        val now = player.level().gameTime
        if (!force && previous != null && now - previous.atTick < 15) return null
        val targets = view(player)
        val same = previous != null && previous.targets.size == targets.size &&
            previous.targets.zip(targets).all { (a, b) -> a.ref == b.ref && a.element === b.element }
        val generation = if (same) previous!!.revision else ++revision
        sessions[menu] = Session(generation, targets, now)
        return MonitorView(generation, targets.map { it.line }, player.uuid in watches)
    }

    override fun networkSerialize(output: DataOutputStream) {
        super.networkSerialize(output)
        output.writeByte(worldCount)
        output.writeByte(worldAlarms)
    }

    override fun readFromNBT(tag: CompoundTag) {
        super.readFromNBT(tag)
        linked.clear()
        linked.addAll(readDeviceRefs(tag.getListOrEmpty("devices")))
    }

    override fun writeToNBT(tag: CompoundTag) {
        super.writeToNBT(tag)
        tag.put("devices", ListTag().apply { linked.forEach { add(it.write()) } })
    }

    companion object {
        const val CONTROL = 2
        const val REMOVE = 3
        const val SNAPSHOT = 4
        const val WATCH = 5
        const val MAX_DEVICES = 16
        const val LINK_RANGE = 256
        const val WIRELESS_RANGE_SQUARED = 256.0 * 256.0
        private const val OFFLINE_KEEP_TICKS = 5L * 60L * 20L
        private const val MAX_WATCHES = 16
    }
}

open class ScadaRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElementRender(entity, side, descriptor) {
    var channel = ""
        private set
    override fun publishUnserialize(input: DataInputStream) {
        super.publishUnserialize(input)
        channel = input.readUTF()
    }
}

class ScadaMonitorRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    ScadaRender(entity, side, descriptor) {
    private val desc = descriptor as ScadaMonitorDescriptor
    private var devices = 0
    private var alarms = 0

    override fun draw() {
        super.draw()
        front.glRotateOnX()
        desc.draw(alarms, devices)
    }

    override fun publishUnserialize(input: DataInputStream) {
        super.publishUnserialize(input)
        devices = input.readUnsignedByte()
        alarms = input.readUnsignedByte()
    }

    fun action(id: Int, revision: Int, row: Int, circuit: Int, closed: Boolean) {
        val packet = ByteArrayOutputStream()
        DataOutputStream(packet).use { out ->
            preparePacketForServer(out)
            out.writeByte(id)
            out.writeInt(revision)
            out.writeByte(row)
            if (id == ScadaMonitorElement.CONTROL) {
                out.writeByte(circuit)
                out.writeBoolean(closed)
            }
        }
        sendPacketToServer(packet)
    }
}

class ScadaTransmitterRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    ScadaRender(entity, side, descriptor) {
    private val desc = descriptor as ScadaTransmitterDescriptor
    override fun draw() {
        super.draw()
        front.glRotateOnX()
        desc.draw(channel.isNotEmpty())
    }
}
