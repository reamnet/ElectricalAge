package mods.eln.nuclear;

import java.util.Map;

public final class NuclearLang {
    public static final Map<String, String> EN_US = Map.ofEntries(
        Map.entry("eln.nuclear.grade", "Grade %s"),
        Map.entry("eln.nuclear.invalid_grade", "Grade unavailable"),
        Map.entry("item.eln.nuclear_concentrate", "Reactor Concentrate"),
        Map.entry("item.eln.nuclear_fuel_assembly", "Reactor Fuel Assembly"),
        Map.entry("item.eln.nuclear_fuel_rod", "Reactor Fuel Rod"),
        Map.entry("item.eln.nuclear_rod_blank", "Reactor Rod Blank"));

    private NuclearLang() {
    }
}
