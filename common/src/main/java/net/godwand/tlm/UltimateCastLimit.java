package net.godwand.tlm;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class UltimateCastLimit {
    private final Map<UUID, BooleanSupplier> active = new HashMap<>();

    boolean hasRoom(UUID maid, int maximum) {
        active.values().removeIf(running -> !running.getAsBoolean());
        return active.size() < maximum && !active.containsKey(maid);
    }

    boolean tryStart(UUID maid, int maximum, Supplier<BooleanSupplier> launch) {
        if (!hasRoom(maid, maximum)) {
            return false;
        }
        active.put(maid, () -> true);
        BooleanSupplier running = null;
        try {
            running = launch.get();
            return running != null;
        } finally {
            if (running == null) {
                active.remove(maid);
            } else {
                active.put(maid, running);
            }
        }
    }
}
