package mods.eln.nuclear;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the packaged recipe-unlock data for the three Queue A nuclear
 * craftables. Each advancement must award exactly its documented recipe
 * IDs, and every awarded ID must have a corresponding readable packaged
 * recipe resource. The reference concentrate behavior and native recipe
 * decoding are covered by the nuclear GameTests; this test stays on the
 * shipped JSON resources and reports the resource path on any failure.
 */
class NuclearRecipeUnlockTest {
    private static final String DATA_ROOT = "/data/eln/";

    @Test
    void rodBlankUnlockAwardsExactlyTheDocumentedBlankRecipe() {
        checkUnlock("nuclear_rod_blank",
                List.of("eln:nuclear_rod_blank"));
    }

    @Test
    void fuelRodUnlockAwardsExactlyTheDocumentedGradeRodRecipes() {
        checkUnlock("nuclear_fuel_rod",
                List.of("eln:nuclear_fuel_rod_grade_1",
                        "eln:nuclear_fuel_rod_grade_2",
                        "eln:nuclear_fuel_rod_grade_3"));
    }

    @Test
    void fuelAssemblyUnlockAwardsExactlyTheDocumentedGradeAssemblyRecipes() {
        checkUnlock("nuclear_fuel_assembly",
                List.of("eln:nuclear_fuel_assembly_grade_1",
                        "eln:nuclear_fuel_assembly_grade_2",
                        "eln:nuclear_fuel_assembly_grade_3"));
    }

    private static void checkUnlock(String advancementName, List<String> documentedIds) {
        String advancementPath = DATA_ROOT + "advancement/recipes/misc/" + advancementName + ".json";
        JsonObject advancement = packagedJson(advancementPath);

        Set<String> awarded = awardedRecipeIds(advancement, advancementPath);
        Set<String> expected = new LinkedHashSet<>(documentedIds);
        assertEquals(expected, awarded,
                () -> "awarded recipe IDs in " + advancementPath + " must be exactly "
                        + expected + " but were " + awarded);

        for (String id : awarded) {
            String recipePath = DATA_ROOT + "recipe/" + id.substring(id.indexOf(':') + 1) + ".json";
            packagedJson(recipePath);
        }
    }

    private static Set<String> awardedRecipeIds(JsonObject advancement, String advancementPath) {
        JsonElement awards = advancement.get("rewards");
        assertTrue(awards instanceof JsonObject rewards
                        && rewards.get("recipes") instanceof JsonArray recipes,
                () -> "awarded recipes must be an array at rewards.recipes in " + advancementPath);
        Set<String> ids = new LinkedHashSet<>();
        JsonArray recipes = advancement.getAsJsonObject("rewards").getAsJsonArray("recipes");
        for (JsonElement id : recipes) {
            assertTrue(id instanceof JsonPrimitive primitive && primitive.isString(),
                    () -> "each awarded recipe ID in " + advancementPath + " must be a string");
            ids.add(id.getAsString());
        }
        return ids;
    }

    private static JsonObject packagedJson(String path) {
        try (InputStream in = NuclearRecipeUnlockTest.class.getResourceAsStream(path)) {
            assertTrue(in != null, () -> "packaged resource is missing: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (Exception e) {
            throw new AssertionError("packaged resource is not readable: " + path, e);
        }
    }
}
