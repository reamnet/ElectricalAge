package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies that every address field of {@link NuclearReactorBinding} participates in
 * equality, hashing and map-key identity, and that a mutable input position cannot
 * alter an already-constructed binding.
 */
class ReactorBindingIdentityTest {
    private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
    private static final Identifier NETHER = Identifier.parse("minecraft:the_nether");
    private static final BlockPos POSITION_A = new BlockPos(10, 64, -5);
    private static final BlockPos POSITION_B = new BlockPos(11, 64, -5);
    private static final UUID IDENTITY_A = UUID.fromString("0a1b2c3d-4e5f-6071-8293-a4b5c6d7e8f9");
    private static final UUID IDENTITY_B = UUID.fromString("f9e8d7c6-b5a4-9382-7160-5f4e3d2c1b0a");

    @Test
    void equalBindingsShareExactEqualityAndHash() {
        var first = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_A);
        var rebuilt = new NuclearReactorBinding(OVERWORLD, new BlockPos(10, 64, -5), IDENTITY_A);
        assertEquals(first, rebuilt);
        assertEquals(rebuilt, first);
        assertEquals(first.hashCode(), rebuilt.hashCode(),
                "equal bindings must have identical hash codes");
    }

    @Test
    void differingDimensionIsNeverEqual() {
        var overworld = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_A);
        var nether = new NuclearReactorBinding(NETHER, POSITION_A, IDENTITY_A);
        assertNotEquals(overworld, nether, "same position and identity must not collapse two dimensions");
        assertNotEquals(nether, overworld);
    }

    @Test
    void differingPositionIsNeverEqual() {
        var here = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_A);
        var adjacent = new NuclearReactorBinding(OVERWORLD, POSITION_B, IDENTITY_A);
        assertNotEquals(here, adjacent, "same dimension and identity must not collapse two positions");
        assertNotEquals(adjacent, here);
    }

    @Test
    void differingIdentityIsNeverEqual() {
        var controllerA = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_A);
        var controllerB = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_B);
        assertNotEquals(controllerA, controllerB, "same dimension and position must not collapse two controllers");
        assertNotEquals(controllerB, controllerA);
    }

    @Test
    void everyFieldParticipatesAsAMapKey() {
        var dimension = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_A);
        var position = new NuclearReactorBinding(OVERWORLD, POSITION_B, IDENTITY_A);
        var identity = new NuclearReactorBinding(OVERWORLD, POSITION_A, IDENTITY_B);

        Map<NuclearReactorBinding, String> byAddress = new HashMap<>();
        byAddress.put(dimension, "dimension");
        byAddress.put(position, "position");
        byAddress.put(identity, "identity");

        assertEquals(3, byAddress.size(),
                "bindings differing in one field must occupy separate map slots");
        assertEquals("dimension", byAddress.get(dimension));
        assertEquals("position", byAddress.get(position));
        assertEquals("identity", byAddress.get(identity));

        var sameAddress = new NuclearReactorBinding(OVERWORLD, new BlockPos(10, 64, -5), IDENTITY_A);
        assertEquals(dimension, sameAddress);
        assertEquals(dimension.hashCode(), sameAddress.hashCode());
        byAddress.put(sameAddress, "replaced");
        assertEquals(3, byAddress.size(), "an equal binding must resolve to the existing map entry");
        assertEquals("replaced", byAddress.get(dimension));
        assertNull(byAddress.get(new NuclearReactorBinding(NETHER, POSITION_A, IDENTITY_A)));
    }

    @Test
    void aMutableInputPositionCannotChangeTheBinding() {
        var input = new BlockPos.MutableBlockPos(10, 64, -5);
        var binding = new NuclearReactorBinding(OVERWORLD, input, IDENTITY_A);
        int hashBefore = binding.hashCode();

        input.set(99, -30, 1234);

        assertEquals(POSITION_A, binding.position(), "the binding must not alias its mutable input position");
        assertEquals(hashBefore, binding.hashCode(), "hash code must be stable across input mutation");

        var moved = new NuclearReactorBinding(OVERWORLD, new BlockPos(99, -30, 1234), IDENTITY_A);
        assertNotEquals(binding, moved);

        Map<NuclearReactorBinding, String> byAddress = new HashMap<>();
        byAddress.put(binding, "reactor");
        byAddress.put(moved, "other");
        assertEquals(2, byAddress.size(), "mutating the input must not move the binding's map slot");
        assertEquals("reactor", byAddress.get(binding));
    }

    @Test
    void allAddressFieldsAreRequired() {
        assertThrows(NullPointerException.class,
                () -> new NuclearReactorBinding(null, POSITION_A, IDENTITY_A));
        assertThrows(NullPointerException.class,
                () -> new NuclearReactorBinding(OVERWORLD, null, IDENTITY_A));
        assertThrows(NullPointerException.class,
                () -> new NuclearReactorBinding(OVERWORLD, POSITION_A, null));
    }
}
