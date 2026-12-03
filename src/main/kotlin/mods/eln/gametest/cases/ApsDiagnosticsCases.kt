package mods.eln.gametest.cases

import com.mojang.authlib.GameProfile
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.gridnode.GridElement
import mods.eln.gridnode.GridLink
import mods.eln.gridnode.OverheadCableItem
import mods.eln.misc.LRDU
import mods.eln.sixnode.sign.WarningSignElement
import mods.eln.sixnode.sign.WarningSigns
import mods.eln.utility.DistributionKind
import mods.eln.utility.DistributionPoles
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3
import java.util.UUID

object ApsDiagnosticsCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(WireCutter(false), WireCutter(true), Signs())

    /** Adapts the donor wireCutterCutsALine case to paid native spans and the real item interaction. */
    private class WireCutter(private val all: Boolean) : TestCase {
        override fun id() = if (all) "aps_wire_cutter_all_spans" else "aps_wire_cutter_two_endpoints"
        override fun width() = 32
        override fun height() = 28
        override fun depth() = 16
        override fun floorDepth() = 16

        override fun build(c: TestContext) {
            val poleId = DistributionPoles.id(DistributionKind.THREE)
            val first = c.placeByPlayer(poleId, c.at(6, 1, 7), 0f) as GridElement
            val second = c.placeByPlayer(poleId, c.at(20, 1, 7), 180f) as GridElement
            val spool = OverheadCableItem.make(3, 60)
            val paid = GridLink.addBareLink(first, second, 52, 52, spool)
            c.check("native span installed", paid == 42 && first.gridLinkList.single() === second.gridLinkList.single(), "$paid")

            val player = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "wire-cutter"))
            player.setGameMode(GameType.SURVIVAL)
            val tool = Eln.findItemStack("Wire Snips", 1)
            player.setItemInHand(InteractionHand.MAIN_HAND, tool)
            fun click(pole: GridElement) {
                val pos = pole.coordonate().pos()
                player.snapTo(pos.x + .5, pos.y.toDouble(), pos.z + 1.5, 0f, 0f)
                c.rightClick(player, pos, Direction.SOUTH, Vec3.atCenterOf(pos))
            }
            try {
                player.setShiftKeyDown(all)
                click(first)
                if (!all) {
                    c.check("selection preserves the paid span", first.gridLinkList.size == 1, "")
                    click(second)
                }
                c.check("both retained poles drop the span record", first.gridLinkList.isEmpty() && second.gridLinkList.isEmpty(), "")
                click(first)
                val refunded = (0 until player.inventory.containerSize).sumOf { OverheadCableItem.blocks(player.inventory.getItem(it)) }
                c.check("exact paid cable refunded once", refunded == paid, "$refunded of $paid")
                c.check("poles remain mounted", GridLink.getElementFromCoordinate(first.coordonate()) === first &&
                    GridLink.getElementFromCoordinate(second.coordonate()) === second, "")
            } finally {
                player.inventory.clearContent()
            }
        }

        override fun measure(c: TestContext) {}
    }

    private class Signs : TestCase {
        override fun id() = "aps_warning_signs_mount_and_save"
        override fun build(c: TestContext) {
            for (sign in WarningSigns.entries) {
                val pos = c.at(2 + sign.ordinal, 1, 1)
                c.floor(pos.north())
                val element = c.placeSix(sign.id, pos, mods.eln.misc.Direction.ZN)
                c.check("${sign.title} mounts on its support with no electrical contacts", element is WarningSignElement &&
                    LRDU.entries.all { element.getConnectionMask(it) == 0 }, "")
            }
        }
        override fun measure(c: TestContext) {}
    }
}
