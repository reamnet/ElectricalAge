package mods.eln.registry;

import mods.eln.cable.CableRenderDescriptor;
import mods.eln.misc.series.SerieEE;
import mods.eln.sixnode.electricalcable.ElectricalCableDescriptor;
import mods.eln.sixnode.electricalsource.ElectricalSourceDescriptor;
import mods.eln.sixnode.groundcable.GroundCableDescriptor;
import mods.eln.sixnode.resistor.ResistorDescriptor;
import mods.eln.transparentnode.battery.BatteryDescriptor;
import mods.eln.transparentnode.solarpanel.SolarPanelDescriptor;
import mods.eln.ghost.GhostGroup;
import mods.eln.generic.GenericItemUsingDamageDescriptor;
import mods.eln.generic.GenericItemUsingDamageDescriptorWithComment;
import mods.eln.item.LampDescriptor;
import mods.eln.misc.Direction;
import mods.eln.sixnode.lampsocket.LampSocketDescriptor;
import mods.eln.sixnode.lampsocket.LampSocketStandardObjRender;
import mods.eln.sixnode.lampsocket.LampSocketSuspendedObjRender;
import mods.eln.sixnode.lampsocket.LampSocketType;
import mods.eln.sixnode.lampsupply.LampSupplyDescriptor;
import mods.eln.misc.Coordonate;
import mods.eln.misc.FunctionTable;
import mods.eln.misc.FunctionTableYProtect;

import static mods.eln.Eln.*;
import static mods.eln.i18n.I18N.TR_NAME;
import static mods.eln.i18n.I18N.Type;

import mods.eln.i18n.I18N;
import mods.eln.misc.Utils;

/**
 * Device registration, ported batch by batch from the 1.12 ElnDeviceRegistry and registry/batch/Wp*Content (in
 * legacy/). Methods keep their 1.12 bodies: descriptors are created and added to Eln.sixNodeItem /
 * transparentNodeItem under their 1.12 ids; ElnRegistry turns each into a 26.x item named by eln-ids.json.
 */
@SuppressWarnings({"SameParameterValue", "PointlessArithmeticExpression", "unused"})
public final class ElnDeviceRegistry {
    /** Registered by Wp12a. */
    public static mods.eln.item.MiningPipeDescriptor miningPipeDescriptor;

    /** eln:light (1.12 ElnDeviceRegistry.lightBlock); set at common setup. */
    public static net.minecraft.world.level.block.Block lightBlock;

    /** Registered with the shared items (1.12 Wp12); null until then. */
    public static mods.eln.item.TreeResin treeResin;

    private ElnDeviceRegistry() {
    }

    public static ElectricalCableDescriptor veryHighVoltageCableDescriptor;
    public static ElectricalCableDescriptor highVoltageCableDescriptor;
    public static ElectricalCableDescriptor signalCableDescriptor;
    public static ElectricalCableDescriptor lowVoltageCableDescriptor;
    public static ElectricalCableDescriptor batteryCableDescriptor;
    public static ElectricalCableDescriptor meduimVoltageCableDescriptor;
    /** The Copper Thermal Cable: the thermal probe's built-in cable (Baughn 2026-10-17: no cable slot). */
    public static mods.eln.sixnode.thermalcable.ThermalCableDescriptor copperThermalCableDescriptor;

    // moved from Eln (they read the low-voltage cable descriptor)
    public static double getSmallRs() {
        return lowVoltageCableDescriptor.electricalRs;
    }

    public static void applySmallRs(mods.eln.sim.nbt.NbtElectricalLoad aLoad) {
        lowVoltageCableDescriptor.applyTo(aLoad);
    }

    public static void applySmallRs(mods.eln.sim.mna.component.Resistor r) {
        lowVoltageCableDescriptor.applyTo(r);
    }

    /** P1 batch 1, in the 1.12 order (ElnContentImpl). */
    public static void registerBatch1() {
        registerGround(2);
        registerElectricalSource(3);
        registerElectricalCable(32);
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.electricalmachine.OldArcFurnaceDescriptor.ID,
            new mods.eln.transparentnode.electricalmachine.OldArcFurnaceDescriptor());
        mods.eln.sixnode.electricalcable.UtilityCables.register();
        transparentNodeItem.addDescriptor(7875,new mods.eln.utility.GridSourceTransformerDescriptor());
        for(var k:mods.eln.utility.SubstationKind.values())transparentNodeItem.addWithoutRegistry(k.getId(),new mods.eln.utility.SubstationDescriptor(k));
        for(var t:mods.eln.transparentnode.kitchen.KitchenType.values())transparentNodeItem.addDescriptor(7936+t.getSubId(),new mods.eln.transparentnode.kitchen.KitchenDescriptor(t));
        for(var k:mods.eln.transparentnode.laundry.MatterMachineKind.values())transparentNodeItem.addDescriptor(8000+k.getSubId(),new mods.eln.transparentnode.laundry.MatterMachineDescriptor(k));
        for(var type:mods.eln.transparentnode.fan.FanType.values())transparentNodeItem.addDescriptor(7964+type.ordinal(),new mods.eln.transparentnode.fan.FanDescriptor(type));

        transparentNodeItem.addDescriptor(8300, new mods.eln.nuclear.CentrifugeDescriptor(TR_NAME(Type.NONE, "Nuclear Centrifuge")));
        transparentNodeItem.addDescriptor(mods.eln.nuclear.RodFormerDescriptor.ID,
            new mods.eln.nuclear.RodFormerDescriptor(TR_NAME(Type.NONE, "Nuclear Rod Former")));
        for (var kind : mods.eln.transparentnode.wiremachine.WireMachineKind.values()) transparentNodeItem.addDescriptor(kind.getId(), new mods.eln.transparentnode.wiremachine.WireMachineDescriptor(TR_NAME(Type.NONE,kind.getTitle()),kind));
        sharedItem.addElement(7552,new mods.eln.item.wiremachine.RollerWheelDescriptor(TR_NAME(Type.NONE,"Iron Roller Wheel"),"ironrollerwheel"));
        sharedItem.addElement(7553,new mods.eln.item.wiremachine.RollerWheelDescriptor(TR_NAME(Type.NONE,"Steel Roller Wheel"),"steelrollerwheel"));
        sharedItem.addElement(7554,new mods.eln.item.wiremachine.RollerWheelDescriptor(TR_NAME(Type.NONE,"Aluminum Roller Wheel"),"aluminumrollerwheel"));
        var bundle=new mods.eln.item.wiremachine.WoundWireBundleDescriptor(TR_NAME(Type.NONE,"Wound Wire Bundle"));
        sharedItem.addElement(7556,bundle);mods.eln.transparentnode.wiremachine.WireProduction.INSTANCE.setBundle(bundle);

        sharedItem.addElement(mods.eln.item.wiresnips.WireSnipsDescriptor.ID, new mods.eln.item.wiresnips.WireSnipsDescriptor(TR_NAME(Type.NONE, "Wire Snips")));
        mods.eln.sixnode.sign.WarningSigns.register();
        sharedItem.addElement(900, new mods.eln.item.LockoutPadlockDescriptor(TR_NAME(Type.NONE, "Lockout Padlock")));
        sharedItem.addElement(902, new mods.eln.utility.HookStickDescriptor(TR_NAME(Type.NONE, "Hook Stick")));
        sixNodeItem.addDescriptor(5120, new mods.eln.sixnode.protection.OvercurrentRelayDescriptor(
            TR_NAME(Type.NONE, "Overcurrent Protection Relay"), java.util.Objects.requireNonNull(obj.getObj("ProtectionRelay"))));
        sixNodeItem.addDescriptor(5248, new mods.eln.sixnode.oscilloscope.OscilloscopeDescriptor(
            TR_NAME(Type.NONE, "Oscilloscope"), java.util.Objects.requireNonNull(obj.getObj("Oscilloscope"))));
        sixNodeItem.addDescriptor(5504, new mods.eln.sixnode.panelmeter.PanelMeterDescriptor(
            TR_NAME(Type.NONE, "Panel Voltmeter"), java.util.Objects.requireNonNull(obj.getObj("PanelVoltmeter")), false));
        sixNodeItem.addDescriptor(5505, new mods.eln.sixnode.panelmeter.PanelMeterDescriptor(
            TR_NAME(Type.NONE, "Panel Ammeter"), java.util.Objects.requireNonNull(obj.getObj("PanelAmmeter")), true));
        sharedItem.addElement(906, new mods.eln.item.GridMapDescriptor(TR_NAME(Type.NONE, "Grid Map")));
        sharedItem.addElement(908, new mods.eln.item.LabelGunDescriptor(TR_NAME(Type.NONE, "Label Gun")));
        sharedItem.addElement(899, new mods.eln.item.ThermalCameraDescriptor(TR_NAME(Type.NONE, "Thermal Camera")));
        sharedItem.addElement(905, new mods.eln.sixnode.scada.ScadaLinkerDescriptor(TR_NAME(Type.NONE, "SCADA Linker")));
        sixNodeItem.addDescriptor(5376, new mods.eln.sixnode.scada.ScadaMonitorDescriptor(
            TR_NAME(Type.NONE, "SCADA Monitor"), java.util.Objects.requireNonNull(obj.getObj("scadamonitor"))));
        sixNodeItem.addDescriptor(5377, new mods.eln.sixnode.scada.ScadaTransmitterDescriptor(
            TR_NAME(Type.NONE, "SCADA Transmitter"), java.util.Objects.requireNonNull(obj.getObj("scadatransmitter"))));
        // resistors (96): Wp9aContent.registerPassiveComponent, with the rest of that group
        transparentNodeItem.addDescriptor(4480,new mods.eln.transparentnode.fabricator.FabricatorDescriptor(TR_NAME(Type.NONE,"Fabricator")));
        String[] fabricationParts={"Silicon Wafer","Transistor","NTC Thermistor","Nibble Memory Chip","Arithmetic Logic Unit"};
        for(int i=0;i<fabricationParts.length;i++) sharedItem.addElement(8064+i,new mods.eln.generic.GenericItemUsingDamageDescriptor(TR_NAME(Type.NONE,fabricationParts[i]),fabricationParts[i]));
        transparentNodeItem.addWithoutRegistry(7968, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V120, false));
        sharedItem.addElement(7874, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"Flexible Appliance Cord"), mods.eln.transparentnode.cord.CordRating.V120));
        transparentNodeItem.addDescriptor(7969, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V240, false));
        sharedItem.addElement(7875, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"240 V Appliance Cord"), mods.eln.transparentnode.cord.CordRating.V240));
        transparentNodeItem.addDescriptor(8000, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V24, false));
        sharedItem.addElement(8000, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"24 V Machine Cord"), mods.eln.transparentnode.cord.CordRating.V24));
        transparentNodeItem.addDescriptor(8001, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V48, false));
        sharedItem.addElement(8001, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"48 V Machine Cord"), mods.eln.transparentnode.cord.CordRating.V48));
        transparentNodeItem.addDescriptor(8002, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V200, false));
        sharedItem.addElement(8002, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"200 V Workshop Cord"), mods.eln.transparentnode.cord.CordRating.V200));
        transparentNodeItem.addDescriptor(8003, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V480, false));
        sharedItem.addElement(8003, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"480 V Industrial Cord"), mods.eln.transparentnode.cord.CordRating.V480));
        transparentNodeItem.addDescriptor(8004, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V800, false));
        sharedItem.addElement(8004, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"800 V Industrial Cord"), mods.eln.transparentnode.cord.CordRating.V800));
        transparentNodeItem.addDescriptor(8005, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V3200, false));
        sharedItem.addElement(8005, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"3.2 kV Industrial Cord"), mods.eln.transparentnode.cord.CordRating.V3200));
        var industrial400 = mods.eln.transparentnode.cord.CordRating.V400;
        int industrial400Id = mods.eln.transparentnode.cord.CordRating.V400_DESCRIPTOR_ID;
        transparentNodeItem.addDescriptor(industrial400Id, new mods.eln.transparentnode.cord.OutletDescriptor(industrial400, false));
        sharedItem.addElement(industrial400Id, new mods.eln.transparentnode.cord.CordDescriptor(industrial400.getCordName(), industrial400));
        transparentNodeItem.addDescriptor(8012, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V240_30, false));
        sharedItem.addElement(8006, new mods.eln.transparentnode.cord.CordDescriptor(TR_NAME(Type.NONE,"240 V 30 A Dryer Cord"), mods.eln.transparentnode.cord.CordRating.V240_30));
        transparentNodeItem.addDescriptor(7991, new mods.eln.transparentnode.cord.OutletDescriptor(mods.eln.transparentnode.cord.CordRating.V120, true));
        sixNodeItem.addDescriptor(4500,new mods.eln.sixnode.EmergencyLampDescriptor("120V Emergency Lamp",lowVoltageCableDescriptor,6000,10,5,6,obj.getObj("EmergencyExitLighting"),120));
        sixNodeItem.addDescriptor(4501,new mods.eln.sixnode.EmergencyLampDescriptor("240V Emergency Lamp",meduimVoltageCableDescriptor,12000,25,10,8,obj.getObj("EmergencyExitLighting"),240));
        registerBattery(16);
        mods.eln.transparentnode.battery.AdvancedStorage.register();
        registerSolarPanel(48);
        transparentNodeItem.addDescriptor(4418,new mods.eln.transparentnode.festive.StringLightsDescriptor());
        transparentNodeItem.addDescriptor(4352,new mods.eln.transparentnode.floodlight.FloodlightDescriptor("120V Basic Floodlight",java.util.Objects.requireNonNull(obj.getObj("floodlight")),false));
        transparentNodeItem.addDescriptor(4353,new mods.eln.transparentnode.floodlight.FloodlightDescriptor("240V Motorized Floodlight",java.util.Objects.requireNonNull(obj.getObj("floodlightmotor")),true));
        transparentNodeItem.addDescriptor(4416,new mods.eln.transparentnode.festive.ChristmasTreeDescriptor("Christmas Tree",java.util.Objects.requireNonNull(obj.getObj("christmas_tree"))));
        transparentNodeItem.addDescriptor(4417,new mods.eln.transparentnode.festive.HolidayCandleDescriptor("Holiday Candle",java.util.Objects.requireNonNull(obj.getObj("candle_light"))));
        transparentNodeItem.addDescriptor(7936,new mods.eln.transparentnode.worklight.WorkLightDescriptor("Gasoline Construction Work Light"));
        transparentNodeItem.addDescriptor(7994,new mods.eln.transparentnode.festive.FairyLightsDescriptor("White Fairy Lights on Green Wire",false,false));
        transparentNodeItem.addDescriptor(7995,new mods.eln.transparentnode.festive.FairyLightsDescriptor("Multicolor Fairy Lights on Green Wire",true,false));
        transparentNodeItem.addDescriptor(8006,new mods.eln.transparentnode.festive.FairyLightsDescriptor("Warm White Deck Globe String Lights",false,true));
        transparentNodeItem.addDescriptor(8007,new mods.eln.transparentnode.festive.FairyLightsDescriptor("Multicolor Deck Globe String Lights",true,true));
        registerForkPatchSolar();
        registerForkPatchStandby();
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.utilitylight.StepDownUnitDescriptor.ID,new mods.eln.transparentnode.utilitylight.StepDownUnitDescriptor());
        for(var kind: mods.eln.transparentnode.switchgear.SwitchgearKind.values())transparentNodeItem.addDescriptor((125<<6)+kind.getSubId(),new mods.eln.transparentnode.switchgear.SwitchgearDescriptor(kind));
        mods.eln.utility.DistributionPoles.register();
        mods.eln.utility.modular.Busbars.register();
        mods.eln.utility.modular.SubstationSupports.register();
        mods.eln.utility.modular.ModularDisconnects.register();
        mods.eln.utility.modular.ModularTransformers.register();
        mods.eln.utility.modular.ModularReclosers.register();
        for (var voltage : mods.eln.utility.insulator.InsulatorVoltage.values()) for (boolean feed : new boolean[]{false,true})
            transparentNodeItem.addDescriptor(8043 + voltage.ordinal()*2 + (feed?1:0),new mods.eln.utility.insulator.LineInsulatorDescriptor(voltage,feed));
        for (var kind : mods.eln.utility.TransmissionKind.values()) transparentNodeItem.addDescriptor(kind.getId(),new mods.eln.utility.TransmissionDescriptor(kind));
        transparentNodeItem.addDescriptor(50+(124<<6),new mods.eln.utility.HouseServiceDescriptor(false,false,false,mods.eln.utility.ServiceMastStyle.STANDARD));
        transparentNodeItem.addDescriptor(52+(124<<6),new mods.eln.utility.BreakerPanelDescriptor());
        for(var kind: mods.eln.transparentnode.firealarm.AlarmKind.values())transparentNodeItem.addDescriptor((125<<6)+kind.getSubId(),new mods.eln.transparentnode.firealarm.AlarmDescriptor(kind));
        int mastIndex=0;
        for(var mast: java.util.List.of(mods.eln.utility.ServiceMastStyle.COMPACT_SIDE,mods.eln.utility.ServiceMastStyle.THROUGH_ROOF,mods.eln.utility.ServiceMastStyle.GOOSENECK))
            transparentNodeItem.addDescriptor(28+mastIndex+++(125<<6),new mods.eln.utility.HouseServiceDescriptor(false,false,false,mast));
        transparentNodeItem.addDescriptor(51+(124<<6),new mods.eln.utility.HouseServiceDescriptor(true,false,false));
        transparentNodeItem.addDescriptor(56+(124<<6),new mods.eln.utility.HouseServiceDescriptor(false,true,false));
        transparentNodeItem.addDescriptor(0+(127<<6),new mods.eln.utility.HouseServiceDescriptor(true,false,true));
        transparentNodeItem.addWithoutRegistry(1+(127<<6),new mods.eln.utility.HouseServiceDescriptor(false,false,false));
        transparentNodeItem.addWithoutRegistry(2+(127<<6),new mods.eln.utility.UndergroundHandholeDescriptor());
        transparentNodeItem.addDescriptor(4+(126<<6),new mods.eln.transparentnode.industrial.PadTransformerDescriptor());
        transparentNodeItem.addWithoutRegistry(mods.eln.transparentnode.industrial.MotorDriveDescriptor.ID,new mods.eln.transparentnode.industrial.MotorDriveDescriptor());
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.industrial.ScadaDescriptor.ID,new mods.eln.transparentnode.industrial.ScadaDescriptor());
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.industrial.SurgeArresterDescriptor.ID,new mods.eln.transparentnode.industrial.SurgeArresterDescriptor());
        mods.eln.transparentnode.industrial.WorkshopParts.INSTANCE.register();
        transparentNodeItem.addDescriptor(15+(126<<6),new mods.eln.vehicle.VehicleChargerDescriptor());
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.industrial.WelderDescriptor.ID,new mods.eln.transparentnode.industrial.WelderDescriptor());
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.industrial.ChargerDescriptor.ID,new mods.eln.transparentnode.industrial.ChargerDescriptor());
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.industrial.LoadBankDescriptor.ID,new mods.eln.transparentnode.industrial.LoadBankDescriptor());
        for(var kind: java.util.List.of(mods.eln.transparentnode.industrial.IndustrialKind.RELAY,mods.eln.transparentnode.industrial.IndustrialKind.SHEDDER))
            transparentNodeItem.addDescriptor((126<<6)+kind.ordinal(),new mods.eln.transparentnode.industrial.IndustrialDescriptor(kind));
        transparentNodeItem.addDescriptor((124<<6)+11,new mods.eln.transparentnode.ups.UpsDescriptor(TR_NAME(Type.NONE,"Programmable UPS"),false,false));
        transparentNodeItem.addDescriptor((126<<6)+12,new mods.eln.transparentnode.ups.UpsDescriptor(TR_NAME(Type.NONE,"Four Cell Plug-in UPS"),false,true));
        transparentNodeItem.addDescriptor((124<<6)+17,new mods.eln.transparentnode.ups.UpsDescriptor(TR_NAME(Type.NONE,"Wall-mounted Programmable UPS"),true,false));
        mods.eln.transparentnode.offgrid.OffGridDevices.INSTANCE.register();
        registerLampSocket(64);
        mods.eln.sixnode.lampsocket.DecorativeLampDescriptor.register();
        registerLampSupply(65);
        registerLampItem(4);
        mods.eln.sixnode.lampsocket.RatedLampBulbs.register();
        registerMeter(14);
    }

    public static void registerElectricalCable(int id) {
        int subId, completId;
        String name;

        CableRenderDescriptor render;
        ElectricalCableDescriptor desc;
        {
            subId = 0;

            name = TR_NAME(Type.NONE, "Signal Cable");

            stdCableRenderSignal = new CableRenderDescriptor("eln",
                "sprites/cable.png", 0.95f, 0.95f);

            desc = new ElectricalCableDescriptor(name, stdCableRenderSignal,
                "For signal transmission.", true);

            signalCableDescriptor = desc;

            desc.setPhysicalConstantLikeNormalCable(SVU, SVP, 0.02 / 50
                    * gateOutputCurrent / SVII,// electricalNominalVoltage,
                // electricalNominalPower,
                // electricalNominalPowerDrop,
                SVU * 1.3, SVP * 1.2,// electricalMaximalVoltage,
                // electricalMaximalPower,
                0.5,// electricalOverVoltageStartPowerLost,
                cableWarmLimit, -100,// thermalWarmLimit, thermalCoolLimit,
                cableHeatingTime, 1// thermalNominalHeatTime,
                // thermalConductivityTao
            );

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
            // GameRegistryCompat.registerCustomItemStack(name, desc.newItemStack(1));

        }

        {
            subId = 4;

            name = TR_NAME(Type.NONE, "Low Voltage Cable");

            stdCableRender50V = new CableRenderDescriptor("eln",
                "sprites/cable.png", 1.95f, 0.95f);

            desc = new ElectricalCableDescriptor(name, stdCableRender50V,
                "For low voltage with high current.", false);

            lowVoltageCableDescriptor = desc;

            desc.setPhysicalConstantLikeNormalCable(LVU, LVP(), 0.2 / 20,// electricalNominalVoltage,
                // electricalNominalPower,
                // electricalNominalPowerDrop,
                LVU * 1.3, LVP() * 1.2,// electricalMaximalVoltage,
                // electricalMaximalPower,
                20,// electricalOverVoltageStartPowerLost,
                cableWarmLimit, -100,// thermalWarmLimit, thermalCoolLimit,
                cableHeatingTime, cableThermalConductionTao// thermalNominalHeatTime,
                // thermalConductivityTao
            );

            sixNodeItem.addWithoutRegistry(subId + (id << 6), desc); // retired from the tab: recipes take Copper Cable, hands make kits (Baughn 2026-11-07)

            desc = new ElectricalCableDescriptor(name, stdCableRender50V,
                "For low voltage with high current.", false);

            desc.setPhysicalConstantLikeNormalCable(
                LVU, LVP() / 4, 0.2 / 20,// electricalNominalVoltage,
                // electricalNominalPower,
                // electricalNominalPowerDrop,
                LVU * 1.3, LVP() * 1.2,// electricalMaximalVoltage,
                // electricalMaximalPower,
                20,// electricalOverVoltageStartPowerLost,
                cableWarmLimit, -100,// thermalWarmLimit, thermalCoolLimit,
                cableHeatingTime, cableThermalConductionTao// thermalNominalHeatTime,
                // thermalConductivityTao
            );
            batteryCableDescriptor = desc;

        }

        {
            subId = 8;

            name = TR_NAME(Type.NONE, "Medium Voltage Cable");

            stdCableRender200V = new CableRenderDescriptor("eln",
                "sprites/cable.png", 2.95f, 0.95f);

            desc = new ElectricalCableDescriptor(name, stdCableRender200V,
                "miaou", false);

            meduimVoltageCableDescriptor = desc;

            desc.setPhysicalConstantLikeNormalCable(MVU, MVP(), 0.10 / 20,// electricalNominalVoltage,
                // electricalNominalPower,
                // electricalNominalPowerDrop,
                MVU * 1.3, MVP() * 1.2,// electricalMaximalVoltage,
                // electricalMaximalPower,
                30,// electricalOverVoltageStartPowerLost,
                cableWarmLimit, -100,// thermalWarmLimit, thermalCoolLimit,
                cableHeatingTime, cableThermalConductionTao// thermalNominalHeatTime,
                // thermalConductivityTao
            );

            sixNodeItem.addWithoutRegistry(subId + (id << 6), desc); // retired from the tab: recipes take Copper Cable, hands make kits (Baughn 2026-11-07)

        }
        {
            subId = 12;

            // highVoltageCableId = subId;
            name = TR_NAME(Type.NONE, "High Voltage Cable");

            stdCableRender800V = new CableRenderDescriptor("eln",
                "sprites/cable.png", 3.95f, 1.95f);

            desc = new ElectricalCableDescriptor(name, stdCableRender800V,
                "miaou2", false);

            highVoltageCableDescriptor = desc;

            desc.setPhysicalConstantLikeNormalCable(HVU, HVP(), 0.025 * 5 / 4 / 20,// electricalNominalVoltage,
                // electricalNominalPower,
                // electricalNominalPowerDrop,
                HVU * 1.3, HVP() * 1.2,// electricalMaximalVoltage,
                // electricalMaximalPower,
                40,// electricalOverVoltageStartPowerLost,
                cableWarmLimit, -100,// thermalWarmLimit, thermalCoolLimit,
                cableHeatingTime, cableThermalConductionTao// thermalNominalHeatTime,
                // thermalConductivityTao
            );

            sixNodeItem.addWithoutRegistry(subId + (id << 6), desc); // retired from the tab: recipes take Copper Cable, hands make kits (Baughn 2026-11-07)

        }


        {
            subId = 16;

            // highVoltageCableId = subId;
            name = TR_NAME(Type.NONE, "Very High Voltage Cable");

            stdCableRender3200V = new CableRenderDescriptor("eln",
                "sprites/cableVHV.png", 3.95f, 1.95f);

            desc = new ElectricalCableDescriptor(name, stdCableRender3200V,
                "miaou2", false);

            veryHighVoltageCableDescriptor = desc;

            desc.setPhysicalConstantLikeNormalCable(VVU, VVP(), 0.025 * 5 / 4 / 20 / 8,// electricalNominalVoltage,
                // electricalNominalPower,
                // electricalNominalPowerDrop,
                VVU * 1.3, VVP() * 1.2,// electricalMaximalVoltage,
                // electricalMaximalPower,
                40,// electricalOverVoltageStartPowerLost,
                cableWarmLimit, -100,// thermalWarmLimit, thermalCoolLimit,
                cableHeatingTime, cableThermalConductionTao// thermalNominalHeatTime,
                // thermalConductivityTao
            );

            sixNodeItem.addWithoutRegistry(subId + (id << 6), desc); // retired from the tab: recipes take Copper Cable, hands make kits (Baughn 2026-11-07)

        }
        {
            // the 1 kV tier (Baughn 2026-11-25, for solar strings): never a six-node cable, only the voxel tier's
            // descriptor (CablePart.TIERS[KV] finds its mask and render by this name)
            subId = 20;
            name = TR_NAME(Type.NONE, "1kV Cable");
            desc = new ElectricalCableDescriptor(name, new CableRenderDescriptor("eln", "sprites/cable.png", 2.95f, 0.95f),
                "miaou2", false);
            desc.setPhysicalConstantLikeNormalCable(KVU, KVP(), 0.025 * 5 / 4 / 20 / 2,
                KVU * 1.3, KVP() * 1.2,
                40,
                cableWarmLimit, -100,
                cableHeatingTime, cableThermalConductionTao);
            sixNodeItem.addWithoutRegistry(subId + (id << 6), desc);
        }
    }

    public static void registerGround(int id) {
        int subId, completId;
        String name;

        {
            subId = 0;
            name = TR_NAME(Type.NONE, "Ground Cable");

            GroundCableDescriptor desc = new GroundCableDescriptor(name, obj.getObj("groundcable"));
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        // subId 8 "Hub": Wp9c (registry/batch/Wp9cContent, registerHub(2))
    }

    public static void registerElectricalSource(int id) {
        int subId, completId;
        String name;

        {
            subId = 0;
            name = TR_NAME(Type.NONE, "Electrical Source");

            ElectricalSourceDescriptor desc = new ElectricalSourceDescriptor(
                name, obj.getObj("voltagesource"), false);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }

        {
            subId = 1;
            name = TR_NAME(Type.NONE, "Signal Source");

            ElectricalSourceDescriptor desc = new ElectricalSourceDescriptor(
                name, obj.getObj("signalsource"), true);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
    }

    /** From 1.12 Wp9aContent.registerPassiveComponent: the resistor family only (P1 batch 1). */
    public static void registerResistors(int id) {
        int subId;
        String name;
        {
            subId = 36;

            name = TR_NAME(Type.NONE, "Power Resistor");

            ResistorDescriptor desc = new ResistorDescriptor(
                name, obj.getObj("PowerElectricPrimitives"), SerieEE.newE12(-2), 0, false
            );

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 37;
            name = TR_NAME(Type.NONE, "Rheostat");

            ResistorDescriptor desc = new ResistorDescriptor(
                name, obj.getObj("PowerElectricPrimitives"), SerieEE.newE12(-2), 0, true
            );

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 38;

            name = TR_NAME(Type.NONE, "Thermistor");

            ResistorDescriptor desc = new ResistorDescriptor(
                name, obj.getObj("PowerElectricPrimitives"), SerieEE.newE12(-2), -0.01, false
            );

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
    }

    public static void registerBattery(int id) {
        int subId, completId;
        String name;
        double heatTIme = 30;
        // (Baughn 2026-11-22: a more accurate lead-acid curve, float and absorption included; mods.eln.sim.BatteryProcess)
        FunctionTable voltageFunction = FunctionTable.fromKnots(mods.eln.sim.BatteryProcess.LEAD_ACID, 6.0 / 5, 241);
        // (the single-use battery is a primary cell: 1.12's curve, read at its 100 % start charge)
        FunctionTable primaryFunction = new FunctionTable(new double[]{0.000, 0.9, 1.0, 1.025, 1.04, 1.05, 2.0}, 6.0 / 5);

        double stdDischargeTime = 4 * 60;
        double stdU = LVU;
        double stdP = LVP() / 4;
        double stdEfficiency = 1.0 - 2.0 / 50.0;

        batteryVoltageFunctionTable = voltageFunction;
        {
            subId = 0;
            name = TR_NAME(Type.NONE, "Cost Oriented Battery");

            BatteryDescriptor desc = new BatteryDescriptor(name,
                "BatteryBig", batteryCableDescriptor, 0.5, true, true, voltageFunction, stdU,
                stdP * 1.2, 0.000, // electricalU,
                // electricalPMax,electricalDischargeRate
                stdP, stdDischargeTime * batteryCapacityFactor, stdEfficiency, stdBatteryHalfLife, // electricalStdP,
                // electricalStdDischargeTime,
                // electricalStdEfficiency,
                // electricalStdHalfLife,
                heatTIme, 60, -100, // thermalHeatTime, thermalWarmLimit,
                // thermalCoolLimit,
                "Cheap battery" // name, description)
            );
            desc.setRenderSpec("lowcost");
            desc.setCurrentDrop(desc.electricalU * 1.2, desc.electricalStdP * 1.0);
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 1;
            name = TR_NAME(Type.NONE, "Capacity Oriented Battery");

            BatteryDescriptor desc = new BatteryDescriptor(name,
                "BatteryBig", batteryCableDescriptor, 0.5, true, true, voltageFunction,
                stdU / 4, stdP / 2 * 1.2, 0.000, // electricalU,
                // electricalPMax,electricalDischargeRate
                stdP / 2, stdDischargeTime * 8 * batteryCapacityFactor, stdEfficiency, stdBatteryHalfLife, // electricalStdP,
                // electricalStdDischargeTime,
                // electricalStdEfficiency,
                // electricalStdHalfLife,
                heatTIme, 60, -100, // thermalHeatTime, thermalWarmLimit,
                // thermalCoolLimit,
                "the battery" // name, description)
            );
            desc.setRenderSpec("capacity");
            desc.setCurrentDrop(desc.electricalU * 1.2, desc.electricalStdP * 1.0);
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 2;
            name = TR_NAME(Type.NONE, "Voltage Oriented Battery");

            BatteryDescriptor desc = new BatteryDescriptor(name,
                "BatteryBig", meduimVoltageCableDescriptor, 0.5, true, true, voltageFunction, MVU,
                stdP * 1.2, 0.000, // electricalU,
                // electricalPMax,electricalDischargeRate
                stdP, stdDischargeTime * batteryCapacityFactor, stdEfficiency, stdBatteryHalfLife, // electricalStdP,
                // electricalStdDischargeTime,
                // electricalStdEfficiency,
                // electricalStdHalfLife,
                heatTIme, 60, -100, // thermalHeatTime, thermalWarmLimit,
                // thermalCoolLimit,
                "the battery" // name, description)
            );
            desc.setRenderSpec("highvoltage");
            desc.setCurrentDrop(desc.electricalU * 1.2, desc.electricalStdP * 1.0);
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }

        {
            subId = 3;
            name = TR_NAME(Type.NONE, "Current Oriented Battery");

            BatteryDescriptor desc = new BatteryDescriptor(name,
                "BatteryBig", batteryCableDescriptor, 0.5, true, true, voltageFunction, stdU,
                stdP * 1.2 * 4, 0.000, // electricalU,
                // electricalPMax,electricalDischargeRate
                stdP * 4, stdDischargeTime / 6 * batteryCapacityFactor, stdEfficiency, stdBatteryHalfLife, // electricalStdP,
                // electricalStdDischargeTime,
                // electricalStdEfficiency,
                // electricalStdHalfLife,
                heatTIme, 60, -100, // thermalHeatTime, thermalWarmLimit,
                // thermalCoolLimit,
                "the battery" // name, description)
            );
            desc.setRenderSpec("current");
            desc.setCurrentDrop(desc.electricalU * 1.2, desc.electricalStdP * 1.0);
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 4;
            name = TR_NAME(Type.NONE, "Life Oriented Battery");

            BatteryDescriptor desc = new BatteryDescriptor(name,
                "BatteryBig", batteryCableDescriptor, 0.5, true, true, voltageFunction, stdU,
                stdP * 1.2, 0.000, // electricalU,
                // electricalPMax,electricalDischargeRate
                stdP, stdDischargeTime * batteryCapacityFactor, stdEfficiency, stdBatteryHalfLife * 8, // electricalStdP,
                // electricalStdDischargeTime,
                // electricalStdEfficiency,
                // electricalStdHalfLife,
                heatTIme, 60, -100, // thermalHeatTime, thermalWarmLimit,
                // thermalCoolLimit,
                "the battery" // name, description)
            );
            desc.setRenderSpec("life");
            desc.setCurrentDrop(desc.electricalU * 1.2, desc.electricalStdP * 1.0);
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }

        {
            subId = 5;
            name = TR_NAME(Type.NONE, "Single-use Battery");

            BatteryDescriptor desc = new BatteryDescriptor(name,
                "BatteryBig", batteryCableDescriptor, 1.0, false, false, primaryFunction, stdU,
                stdP * 1.2 * 2, 0.000, // electricalU,
                // electricalPMax,electricalDischargeRate
                stdP * 2, stdDischargeTime * batteryCapacityFactor, stdEfficiency, stdBatteryHalfLife * 8, // electricalStdP,
                // electricalStdDischargeTime,
                // electricalStdEfficiency,
                // electricalStdHalfLife,
                heatTIme, 60, -100, // thermalHeatTime, thermalWarmLimit,
                // thermalCoolLimit,
                "the battery" // name, description)
            );
            desc.setRenderSpec("coal");
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        // 50V and 200V Condensator (subIds 32, 36): hidden and uncraftable in 1.12 ("Obselete, must be deleted"); dropped
        // (Baughn, 2026-10-11)
    }

    /** From 1.12 Wp10bContent. */
    /** Source 3.0.77 identities, unused in the destination's existing registry. */
    private static void registerForkPatchStandby() {
        transparentNodeItem.addDescriptor((124<<6)+6,new mods.eln.transparentnode.standby.BackupDescriptor(TR_NAME(Type.NONE,"Automatic Transfer Switch"),false,false,mods.eln.transparentnode.standby.GeneratorTier.SMALL));
        transparentNodeItem.addDescriptor((124<<6)+14,new mods.eln.transparentnode.standby.BackupDescriptor(TR_NAME(Type.NONE,"Wall-mounted Automatic Transfer Switch"),false,true,mods.eln.transparentnode.standby.GeneratorTier.SMALL));
        for(var tier:mods.eln.transparentnode.standby.GeneratorTier.values()) {
            transparentNodeItem.addDescriptor(tier.getLookup(),new mods.eln.transparentnode.standby.BackupDescriptor(tier.getTitle(),true,false,tier));
        }
    }

    private static void registerForkPatchSolar() {
        mods.eln.transparentnode.renewable.ApsInverter.register();
        mods.eln.transparentnode.renewable.StringCombinerDescriptor.register();
        mods.eln.utility.distribution.IndustrialBoardDescriptor.register();
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.renewable.LargeRenewableDescriptor.WIND_ID,new mods.eln.transparentnode.renewable.LargeRenewableDescriptor(false));
        transparentNodeItem.addDescriptor(mods.eln.transparentnode.renewable.LargeRenewableDescriptor.WATER_ID,new mods.eln.transparentnode.renewable.LargeRenewableDescriptor(true));
        int base = 124 << 6;
        transparentNodeItem.addDescriptor(base + 8, new mods.eln.transparentnode.renewable.RenewableDescriptor(
            TR_NAME(Type.NONE, "MPPT Solar Controller"), mods.eln.transparentnode.renewable.RenewableKind.MPPT, false));
        transparentNodeItem.addDescriptor(base + 9, new mods.eln.transparentnode.renewable.RenewableDescriptor(
            TR_NAME(Type.NONE, "Hybrid Solar Inverter"), mods.eln.transparentnode.renewable.RenewableKind.HYBRID, false));
        transparentNodeItem.addDescriptor(base + 15, new mods.eln.transparentnode.renewable.RenewableDescriptor(
            TR_NAME(Type.NONE, "Wall-mounted MPPT Solar Controller"), mods.eln.transparentnode.renewable.RenewableKind.MPPT, true));
        transparentNodeItem.addDescriptor(base + 16, new mods.eln.transparentnode.renewable.RenewableDescriptor(
            TR_NAME(Type.NONE, "Wall-mounted Hybrid Solar Inverter"), mods.eln.transparentnode.renewable.RenewableKind.HYBRID, true));
    }

    public static void registerSolarPanel(int id) {
        int subId, completId;
        GhostGroup ghostGroup;
        String name;

        // ForkPatch 3.0.77: a small module and a 3-series / 2-parallel large module.
        // Keep the destination's configured generation multiplier on the currents.
        double smallVoc = 37, smallVmp = 30;
        double smallImp = 8 * solarPanelPowerFactor, smallIsc = 8.6 * solarPanelPowerFactor;
        double largeVoc = 111, largeVmp = 90;
        double largeImp = 16 * solarPanelPowerFactor, largeIsc = 17.2 * solarPanelPowerFactor;

        {
            subId = 1;
            name = TR_NAME(Type.NONE, "Small Solar Panel");

            ghostGroup = new GhostGroup();

            SolarPanelDescriptor desc = new SolarPanelDescriptor(name,// String
                // name,
                obj.getObj("smallsolarpannel"), null,
                ghostGroup, 0, 1, 0,// GhostGroup ghostGroup, int
                // solarOffsetX,int solarOffsetY,int
                // solarOffsetZ,
                // FunctionTable solarIfSBase,
                null, smallVoc, smallVmp, smallImp, smallIsc,// double electricalUmax,double
                // electricalPmax,
                0.01,// ,double electricalDropFactor
                Math.PI / 2, Math.PI / 2 // alphaMin alphaMax
            );

            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 2;
            name = TR_NAME(Type.NONE, "Small Rotating Solar Panel");

            ghostGroup = new GhostGroup();

            SolarPanelDescriptor desc = new SolarPanelDescriptor(name,// String
                // name,
                obj.getObj("smallsolarpannelrot"), lowVoltageCableDescriptor.render,
                ghostGroup, 0, 1, 0,// GhostGroup ghostGroup, int
                // solarOffsetX,int solarOffsetY,int
                // solarOffsetZ,
                // FunctionTable solarIfSBase,
                null, smallVoc, smallVmp, smallImp, smallIsc,// double electricalUmax,double
                // electricalPmax,
                0.01,// ,double electricalDropFactor
                Math.PI / 4, Math.PI / 4 * 3 // alphaMin alphaMax
            );
            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 3;
            name = TR_NAME(Type.NONE, "2x3 Solar Panel");

            Coordonate groundCoordinate = new Coordonate(1, 0, 0, 0);

            ghostGroup = new GhostGroup();
            ghostGroup.addRectangle(0, 1, 0, 0, -1, 1);
            ghostGroup.removeElement(0, 0, 0);

            SolarPanelDescriptor desc = new SolarPanelDescriptor(name,
                obj.getObj("bigSolarPanel"), meduimVoltageCableDescriptor.render,
                ghostGroup, 1, 1, 0,
                groundCoordinate,
                largeVoc, largeVmp, largeImp, largeIsc,
                0.01,
                Math.PI / 2, Math.PI / 2
            );

            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 4;
            name = TR_NAME(Type.NONE, "2x3 Rotating Solar Panel");

            Coordonate groundCoordinate = new Coordonate(1, 0, 0, 0);

            ghostGroup = new GhostGroup();
            ghostGroup.addRectangle(0, 1, 0, 0, -1, 1);
            ghostGroup.removeElement(0, 0, 0);

            SolarPanelDescriptor desc = new SolarPanelDescriptor(name,
                obj.getObj("bigSolarPanelrot"), meduimVoltageCableDescriptor.render,
                ghostGroup, 1, 1, 1,
                groundCoordinate,
                largeVoc, largeVmp, largeImp, largeIsc,
                0.01,
                Math.PI / 8 * 3, Math.PI / 8 * 5
            );

            transparentNodeItem.addDescriptor(subId + (id << 6), desc);
        }
    }

    // ---- lamps and meters (1.12 ElnDeviceRegistry, ported with the lamp step) ----

    public static void registerLampSocket(int id) {
        int subId, completId;
        String name;

        {
            subId = 0;

            name = TR_NAME(Type.NONE, "Lamp Socket A");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("ClassicLampSocket"), false),
                LampSocketType.Douille, // LampSocketType
                false,
                4, 0, 0, 0);

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 1;

            name = TR_NAME(Type.NONE, "Lamp Socket B Projector");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("ClassicLampSocket"), false),
                LampSocketType.Douille, // LampSocketType
                false,
                10, -90, 90, 0);

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }

        {
            subId = 4;

            name = TR_NAME(Type.NONE, "Robust Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("RobustLamp"), true),
                LampSocketType.Douille, // LampSocketType
                false,
                3, 0, 0, 0);
            desc.setInitialOrientation(-90.f);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 5;

            name = TR_NAME(Type.NONE, "Flat Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("FlatLamp"), true),
                LampSocketType.Douille, // LampSocketType
                false,
                3, 0, 0, 0);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 6;

            name = TR_NAME(Type.NONE, "Simple Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("SimpleLamp"), true),
                LampSocketType.Douille, // LampSocketType
                false,
                3, 0, 0, 0);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 7;

            name = TR_NAME(Type.NONE, "Fluorescent Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("FluorescentLamp"), true),
                LampSocketType.Douille, // LampSocketType
                false,
                4, 0, 0, 0);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);


            desc.cableLeft = false;
            desc.cableRight = false;
        }
        {
            subId = 8;

            name = TR_NAME(Type.NONE, "Street Light");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("StreetLight"), true),
                LampSocketType.Douille, // LampSocketType
                false,
                0, 0, 0, 0);
            desc.setPlaceDirection(Direction.YN);
            GhostGroup g = new GhostGroup();
            g.addElement(1, 0, 0);
            g.addElement(2, 0, 0);
            desc.setGhostGroup(g);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
            desc.cameraOpt = false;
        }
        {
            subId = 9;

            name = TR_NAME(Type.NONE, "Sconce Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name, new LampSocketStandardObjRender(obj.getObj("SconceLamp"), true),
                LampSocketType.Douille, // LampSocketType
                true,
                3, 0, 0, 0);
            desc.setPlaceDirection(new Direction[]{Direction.XP, Direction.XN, Direction.ZP, Direction.ZN});
            desc.setInitialOrientation(-90.f);
            desc.setUserRotationLibertyDegrees(true);
            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }
        {
            subId = 12;

            name = TR_NAME(Type.NONE, "Suspended Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name,
                new LampSocketSuspendedObjRender(obj.getObj("RobustLampSuspended"), true, 3),
                LampSocketType.Douille, // LampSocketType
                false,
                3, 0, 0, 0);
            desc.setPlaceDirection(Direction.YP);

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
            desc.cameraOpt = false;
        }
        {
            subId = 13;

            name = TR_NAME(Type.NONE, "Long Suspended Lamp Socket");

            LampSocketDescriptor desc = new LampSocketDescriptor(name,
                new LampSocketSuspendedObjRender(obj.getObj("RobustLampSuspended"), true, 7),
                LampSocketType.Douille, // LampSocketType
                false,
                4, 0, 0, 0);
            desc.setPlaceDirection(Direction.YP);

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
            desc.cameraOpt = false;
        }

        // TODO: Modern street light.

        // sub-UIDs 15/16 "50V/200V Emergency Lamp": Wp9c (registry/batch/Wp9cContent, registerEmergencyLamps(64))
    }

    public static void registerLampSupply(int id) {
        int subId, completId;
        String name;

        {
            subId = 0;

            name = TR_NAME(Type.NONE, "Lamp Supply");

            LampSupplyDescriptor desc = new LampSupplyDescriptor(
                name, obj.getObj("DistributionBoard"),
                32
            );

            sixNodeItem.addDescriptor(subId + (id << 6), desc);
        }

        // ForkPatch's 120 V source lookup collides with the native generic supply above.
        // Keep its name, item and save identity; register rated inlets independently.
        sixNodeItem.addDescriptor(LampSupplyDescriptor.RATED_120_ID, new LampSupplyDescriptor(
            TR_NAME(Type.NONE, "120V Lamp Supply"), obj.getObj("DistributionBoard"), 32, 120));
        sixNodeItem.addDescriptor(LampSupplyDescriptor.RATED_240_ID, new LampSupplyDescriptor(
            TR_NAME(Type.NONE, "240V Lamp Supply"), obj.getObj("DistributionBoard"), 32, 240));

    }

    public static void registerLampItem(int id) {
        int subId, completId;
        double[] lightPower = new double[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            15, 20, 25, 30, 40};
        double[] lightLevel = new double[16];
        double economicPowerFactor = 0.5;
        double standardGrowRate = 0.0;
        for (int idx = 0; idx < 16; idx++) {
            lightLevel[idx] = (idx + 0.49) / 15.0;
        }
        LampDescriptor element;
        {
            subId = 0;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "Small 48V Incandescent Light Bulb"),
                "incandescentironlamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, LVU, lightPower[12], // nominalU,
                // nominalP
                lightLevel[12], incandescentLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 1;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "48V Incandescent Light Bulb"),
                "incandescentironlamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, LVU, lightPower[14], // nominalU,
                // nominalP
                lightLevel[14], incandescentLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 2;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "230V Incandescent Light Bulb"),
                "incandescentironlamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, MVU, lightPower[14], // nominalU,
                // nominalP
                lightLevel[14], incandescentLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }

        {
            subId = 4;
            completId = subId + (id << 6);
            element = new LampDescriptor(
                TR_NAME(Type.NONE, "Small 48V Carbon Incandescent Light Bulb"),
                "incandescentcarbonlamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, LVU, lightPower[11], // nominalU,
                // nominalP
                lightLevel[11], carbonLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 5;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "48V Carbon Incandescent Light Bulb"),
                "incandescentcarbonlamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, LVU, lightPower[13], // nominalU,
                // nominalP
                lightLevel[13], carbonLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }

        {
            subId = 16;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "Small 48V Economic Light Bulb"),
                "fluorescentlamp", LampDescriptor.Type.eco,
                LampSocketType.Douille, LVU, lightPower[12]
                * economicPowerFactor, // nominalU, nominalP
                lightLevel[12], economicLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 17;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "48V Economic Light Bulb"),
                "fluorescentlamp", LampDescriptor.Type.eco,
                LampSocketType.Douille, LVU, lightPower[14]
                * economicPowerFactor, // nominalU, nominalP
                lightLevel[14], economicLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 18;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "230V Economic Light Bulb"),
                "fluorescentlamp", LampDescriptor.Type.eco,
                LampSocketType.Douille, MVU, lightPower[14]
                * economicPowerFactor, // nominalU, nominalP
                lightLevel[14], economicLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }

        {
            subId = 32;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "48V Farming Lamp"),
                "farminglamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, LVU, 120, // nominalU, nominalP
                lightLevel[15], incandescentLampLife, 0.50 // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 36;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "230V Farming Lamp"),
                "farminglamp", LampDescriptor.Type.Incandescent,
                LampSocketType.Douille, MVU, 120, // nominalU, nominalP
                lightLevel[15], incandescentLampLife, 0.50 // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 37;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "48V LED Bulb"),
                "ledlamp", LampDescriptor.Type.LED,
                LampSocketType.Douille, LVU, lightPower[14] / 2, // nominalU, nominalP
                lightLevel[14], ledLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }
        {
            subId = 38;
            completId = subId + (id << 6);
            element = new LampDescriptor(TR_NAME(Type.NONE, "230V LED Bulb"),
                "ledlamp", LampDescriptor.Type.LED,
                LampSocketType.Douille, MVU, lightPower[14] / 2, // nominalU, nominalP
                lightLevel[14], ledLampLife, standardGrowRate // nominalLight,
                // nominalLife
            );
            sharedItem.addElement(completId, element);
        }

    }

    public static void registerMeter(int id) {
        int subId, completId;

        GenericItemUsingDamageDescriptor element;
        {
            subId = 0;
            completId = subId + (id << 6);
            element = new GenericItemUsingDamageDescriptorWithComment(TR_NAME(Type.NONE, "MultiMeter"),
                new String[]{"Reads electrical values on cables and devices."});
            sharedItem.addElement(completId, element);
            final GenericItemUsingDamageDescriptor multi = element;
            mods.eln.node.MeterItems.multiMeter = st -> Utils.getItemObject(st) == multi;
        }
        {
            subId = 1;
            completId = subId + (id << 6);
            element = new GenericItemUsingDamageDescriptorWithComment(TR_NAME(Type.NONE, "Thermometer"),
                new String[]{"Reads temperature and heat flow on thermal devices."});
            sharedItem.addElement(completId, element);
            final GenericItemUsingDamageDescriptor thermo = element;
            mods.eln.node.MeterItems.thermometer = st -> Utils.getItemObject(st) == thermo;
        }
        {
            subId = 2;
            completId = subId + (id << 6);
            element = new GenericItemUsingDamageDescriptorWithComment(TR_NAME(Type.NONE, "AllMeter"),
                new String[]{"Reads electrical and thermal values on cables and devices."});
            sharedItem.addElement(completId, element);
            final GenericItemUsingDamageDescriptor all = element;
            mods.eln.node.MeterItems.allMeter = st -> Utils.getItemObject(st) == all;
        }
        // subId 8 "Wireless Analyser": Wp9c (registry/batch/Wp9cContent, registerWirelessAnalyser(14))

    }
}
