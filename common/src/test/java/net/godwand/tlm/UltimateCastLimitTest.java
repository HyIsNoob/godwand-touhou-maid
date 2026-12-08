package net.godwand.tlm;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class UltimateCastLimitTest {
    private final UltimateCastLimit limit = new UltimateCastLimit();
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();

    @Test
    void rejectsNineOtherMaidsUntilTheActiveCastCompletes() {
        var active = new AtomicBoolean(true);
        assertTrue(limit.tryStart(first, 1, () -> active::get));
        for (int maid = 0; maid < 9; maid++) {
            assertFalse(limit.tryStart(UUID.randomUUID(), 1, () -> fail("Cast must not start")));
        }
        active.set(false);
        assertTrue(limit.tryStart(second, 1, () -> () -> true));
    }

    @Test
    void supportsOptInOverlapAndTurningUltimatesOff() {
        assertFalse(limit.tryStart(first, 0, () -> fail("Ultimates disabled")));
        assertTrue(limit.tryStart(first, 2, () -> () -> true));
        assertFalse(limit.tryStart(first, 2, () -> fail("Maid already has an ultimate")));
        assertTrue(limit.tryStart(second, 2, () -> () -> true));
        assertFalse(limit.hasRoom(UUID.randomUUID(), 2));
        assertTrue(limit.hasRoom(UUID.randomUUID(), 3));
    }

    @Test
    void reservesBeforeLaunchingAndReleasesOnFailure() {
        assertFalse(limit.tryStart(first, 1, () -> {
            assertFalse(limit.hasRoom(second, 1));
            return null;
        }));
        assertThrows(IllegalStateException.class, () -> limit.tryStart(first, 1, () -> {
            throw new IllegalStateException("Start failed");
        }));
        assertTrue(limit.tryStart(second, 1, () -> () -> true));
    }
}
