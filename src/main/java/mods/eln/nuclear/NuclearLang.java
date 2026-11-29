package mods.eln.nuclear;

import java.util.Map;

public final class NuclearLang {
    public static final Map<String, String> EN_US = Map.ofEntries(
        Map.entry("block.eln.nuclear_ore", "Uranium Ore"),
        Map.entry("block.eln.deepslate_nuclear_ore", "Deepslate Uranium Ore"),
        Map.entry("item.eln.nuclear_raw_ore", "Raw Uranium Ore"),
        Map.entry("eln.nuclear.enabled", "Enabled"),
        Map.entry("eln.nuclear.stopped", "Stopped"),
        Map.entry("eln.nuclear.progress", "Progress: %s%%"),
        Map.entry("eln.nuclear.power", "Power: %s W"),
        Map.entry("eln.nuclear.former.blank", "Blank"),
        Map.entry("eln.nuclear.former.concentrate", "Concentrate"),
        Map.entry("eln.nuclear.former.rod", "Rod"),
        Map.entry("eln.nuclear.former.off", "Off"),
        Map.entry("eln.nuclear.former.idle", "Inputs incomplete or unusable"),
        Map.entry("eln.nuclear.former.waiting_for_power", "Waiting for power"),
        Map.entry("eln.nuclear.former.blocked", "Output blocked"),
        Map.entry("eln.nuclear.former.working", "Working"),
        Map.entry("eln.nuclear.former.fault", "Fault"),
        Map.entry("eln.nuclear.former.power", "Power: %s"),
        Map.entry("eln.nuclear.toggle_hint", "Sneak-click to switch"),
        Map.entry("jei.eln.info.nuclear_ore", "Uranium Ore generates in new Overworld terrain. Mine either variant with an iron pickaxe or better for raw ore, or use Silk Touch to collect the block. A powered macerator turns raw ore into grade 1 Reactor Concentrate."),
        Map.entry("jei.eln.nuclear_processing", "Nuclear Processing"),
        Map.entry("jei.eln.nuclear_centrifuge.step", "Upgrades concentrate by one grade."),
        Map.entry("jei.eln.nuclear_rod_former.step", "Forms a rod of the concentrate's grade."),
        Map.entry("eln.nuclear.grade", "Grade %s"),
        Map.entry("eln.nuclear.invalid_grade", "Grade unavailable"),
        Map.entry("item.eln.nuclear_concentrate", "Reactor Concentrate"),
        Map.entry("item.eln.nuclear_fuel_assembly", "Reactor Fuel Assembly"),
        Map.entry("item.eln.nuclear_fuel_rod", "Reactor Fuel Rod"),
        Map.entry("item.eln.nuclear_rod_blank", "Reactor Rod Blank"),
        Map.entry("block.eln.nuclear_reactor", "Reactor Controller"),
        Map.entry("block.eln.nuclear_reactor_fragment", "Reactor Housing"),
        Map.entry("item.eln.nuclear_reactor", "Reactor Kit"),
        Map.entry("item.eln.nuclear_spent_assembly", "Spent Reactor Assembly"));

    private NuclearLang() {
    }
}
