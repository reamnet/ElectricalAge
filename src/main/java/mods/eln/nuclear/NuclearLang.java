package mods.eln.nuclear;

import java.util.Map;

public final class NuclearLang {
    public static final Map<String, String> EN_US = Map.ofEntries(
        Map.entry("eln.nuclear.grade", "Grade %s"),
        Map.entry("eln.nuclear.invalid_grade", "Grade unavailable"),
        Map.entry("item.eln.nuclear_concentrate", "Reactor Concentrate"));

    private NuclearLang() {
    }
}
