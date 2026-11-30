package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReactorStatusFlagsTest {
    private static NuclearReactorStatus availableSample() {
        return new NuclearReactorStatus(true, true, NuclearReactorState.RUNNING,
            4800, 412.5, 0.25, 12.5, 3);
    }

    private static NuclearReactorStatus differentReading() {
        return new NuclearReactorStatus(true, true, NuclearReactorState.COOLDOWN,
            1200, 650.25, 0.4, 30.75, 11);
    }

    @Test
    void flagsChangeImmediatelyToTheCurrentSnapshot() {
        NuclearReactorStatus published = availableSample();
        NuclearReactorStatus current = differentReading();

        NuclearReactorStatus next = published.withFlags(current);

        assertEquals(current.formed(), next.formed());
        assertEquals(current.available(), next.available());
        assertEquals(current.state(), next.state());
        assertTrue(next.sameFlags(current), "state/availability changes must publish promptly");
        assertFalse(next.sameFlags(published), "state changed, so flags no longer match the published sample");
    }

    @Test
    void numericValuesMatchThePreviousSample() {
        NuclearReactorStatus published = availableSample();
        NuclearReactorStatus current = differentReading();

        NuclearReactorStatus next = published.withFlags(current);

        assertEquals(published.remainingWork(), next.remainingWork());
        assertEquals(published.shellKelvin(), next.shellKelvin());
        assertEquals(published.water(), next.water());
        assertEquals(published.steamMbPerSecond(), next.steamMbPerSecond());
        assertEquals(published.damage(), next.damage());
        assertNotEquals(current.remainingWork(), next.remainingWork());
        assertNotEquals(current.shellKelvin(), next.shellKelvin());
        assertNotEquals(current.water(), next.water());
        assertNotEquals(current.steamMbPerSecond(), next.steamMbPerSecond());
        assertNotEquals(current.damage(), next.damage());
    }

    @Test
    void publishedSampleIsNotMutatedByFlagAdoption() {
        NuclearReactorStatus published = availableSample();

        NuclearReactorStatus next = published.withFlags(differentReading());

        assertEquals(NuclearReactorState.RUNNING, published.state());
        assertEquals(4800, published.remainingWork());
        assertEquals(412.5, published.shellKelvin());
        assertEquals(0.25, published.water());
        assertEquals(12.5, published.steamMbPerSecond());
        assertEquals(3, published.damage());
        assertTrue(next.sameFlags(differentReading()));
    }

    @Test
    void unavailableCurrentClearsEveryNumber() {
        NuclearReactorStatus published = availableSample();
        NuclearReactorStatus current = NuclearReactorStatus.unavailable(true, NuclearReactorState.FAILED);

        NuclearReactorStatus next = published.withFlags(current);

        assertTrue(next.formed());
        assertFalse(next.available());
        assertEquals(NuclearReactorState.FAILED, next.state());
        assertZeroReadings(next);
    }

    @Test
    void unformedCurrentClearsEveryNumber() {
        NuclearReactorStatus published = availableSample();
        NuclearReactorStatus current = new NuclearReactorStatus(
            false, true, NuclearReactorState.OFF, 5000, 900.0, 0.9, 40.0, 50);

        assertFalse(current.available(), "an unformed snapshot is never available");

        NuclearReactorStatus next = published.withFlags(current);

        assertFalse(next.formed());
        assertFalse(next.available());
        assertEquals(NuclearReactorState.OFF, next.state());
        assertZeroReadings(next);
    }

    @Test
    void unavailablePreviousSamplePublishesCleanFlagsWithoutReadings() {
        NuclearReactorStatus published = NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF);
        NuclearReactorStatus current = differentReading();

        NuclearReactorStatus next = published.withFlags(current);

        assertTrue(next.formed());
        assertTrue(next.available());
        assertEquals(NuclearReactorState.COOLDOWN, next.state());
        assertZeroReadings(next);
    }

    private static void assertZeroReadings(NuclearReactorStatus status) {
        assertEquals(0, status.remainingWork());
        assertEquals(0.0, status.shellKelvin());
        assertEquals(0.0, status.water());
        assertEquals(0.0, status.steamMbPerSecond());
        assertEquals(0, status.damage());
    }
}
