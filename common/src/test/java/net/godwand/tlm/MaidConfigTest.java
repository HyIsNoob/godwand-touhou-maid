package net.godwand.tlm;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static net.godwand.tlm.SkillSelector.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

class MaidConfigTest {
    @Test
    void saveWritesMenuFieldsAndPreservesTheOtherConfigValues() {
        var fixture = new Fixture();
        var requested = WandSettings.from(CHAOS, true, List.of("ATOMIC", "EARTH_DRILL", "ICE_DOMAIN"), true);
        assertFalse(fixture.config.wandSettings().pvpRetaliation());
        fixture.config.saveWandSettings(requested, () -> {
            assertEquals(requested, fixture.config.wandSettings());
            assertEquals(List.of("FUGA"), fixture.config.enabledSkills.get());
            assertEquals(80, fixture.config.normalCooldown.get());
            assertEquals(1, fixture.config.maxConcurrentUltimates.get());
            assertEquals(List.of("FUTURE_SPELL", "ATOMIC", "EARTH_DRILL", "ICE_DOMAIN"), fixture.config.disabledSkills.get());
        });
        assertEquals(requested, fixture.config.wandSettings());
    }

    @Test
    void failedPersistenceRestoresLiveSettings() {
        var fixture = new Fixture();
        var original = fixture.config.wandSettings();
        assertThrows(IllegalStateException.class, () -> fixture.config.saveWandSettings(
                WandSettings.from(WAND_MODE, true, List.of("SUPERNOVA"), true),
                () -> { throw new IllegalStateException("save failed"); }));
        assertEquals(original, fixture.config.wandSettings());
        assertEquals(List.of("FUGA", "FUTURE_SPELL"), fixture.config.disabledSkills.get());
    }

    private static final class Fixture {
        final MaidConfig config = new MaidConfig(Fixture::option, (name, value, min, max) -> () -> value,
                Fixture::option, name -> option(name, name.equals("enabledSkills")
                        ? List.of("FUGA") : List.of("FUGA", "FUTURE_SPELL")));

        private static <T> MaidConfig.Option<T> option(String name, T value) {
            var reference = new AtomicReference<>(value);
            return new MaidConfig.Option<>(reference::get, reference::set);
        }
    }
}
