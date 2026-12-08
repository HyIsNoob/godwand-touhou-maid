package net.godwand.tlm;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class MaidConfig {
    static final String FILE_NAME = "godwand_tlm-server.toml";

    final Option<Boolean> allowTerrainDamage;
    final Option<Boolean> pvpRetaliation;
    final Option<SkillSelector.Mode> selectionMode;
    final Supplier<Integer> normalCooldown;
    final Supplier<Integer> ultimateCooldown;
    final Supplier<Integer> maxConcurrentUltimates;
    final Supplier<Integer> chargeLevel;
    final Supplier<List<? extends String>> enabledSkills;
    final Option<List<? extends String>> disabledSkills;
    final Supplier<Boolean> enableChatBubbles;
    final Supplier<Boolean> protectOwnerAndAllies;
    final Supplier<Boolean> protectVillagers;
    final Supplier<Boolean> protectOtherTamedPets;

    MaidConfig(BiFunction<String, Boolean, Option<Boolean>> bool, IntOption integer,
               BiFunction<String, SkillSelector.Mode, Option<SkillSelector.Mode>> mode,
               Function<String, Option<List<? extends String>>> skillList) {
        allowTerrainDamage = bool.apply("allowMaidTerrainDamage", false);
        pvpRetaliation = bool.apply("pvpRetaliation", false);
        selectionMode = mode.apply("selectionMode", SkillSelector.Mode.ESCALATE);
        normalCooldown = integer.define("normalSkillCooldownTicks", 80, 0, Integer.MAX_VALUE);
        ultimateCooldown = integer.define("ultimateCooldownTicks", 600, 0, Integer.MAX_VALUE);
        maxConcurrentUltimates = integer.define("maxConcurrentUltimates", 1, 0, Integer.MAX_VALUE);
        chargeLevel = integer.define("chargeLevel", 2, 1, 4);
        enabledSkills = skillList.apply("enabledSkills");
        disabledSkills = skillList.apply("disabledSkills");
        enableChatBubbles = bool.apply("enableChatBubbles", true);
        protectOwnerAndAllies = bool.apply("protectOwnerAndAllies", true);
        protectVillagers = bool.apply("protectVillagers", true);
        protectOtherTamedPets = bool.apply("protectOtherTamedPets", false);
    }

    WandSettings wandSettings() {
        return WandSettings.from(selectionMode.get(), allowTerrainDamage.get(), disabledSkills.get(), pvpRetaliation.get());
    }

    void saveWandSettings(WandSettings next, Runnable save) {
        WandSettings original = wandSettings();
        List<? extends String> originalList = List.copyOf(disabledSkills.get());
        try {
            selectionMode.set(next.mode());
            allowTerrainDamage.set(next.terrainDamage());
            pvpRetaliation.set(next.pvpRetaliation());
            if (next.blacklist() != original.blacklist()) {
                List<String> merged = new ArrayList<>(originalList);
                merged.removeIf(name -> WandSettings.SKILLS.stream().anyMatch(skill -> skill.name().equals(name)));
                merged.addAll(next.disabledSkills());
                disabledSkills.set(merged);
            }
            save.run();
        } catch (RuntimeException error) {
            selectionMode.set(original.mode());
            allowTerrainDamage.set(original.terrainDamage());
            pvpRetaliation.set(original.pvpRetaliation());
            disabledSkills.set(originalList);
            throw error;
        }
    }

    record Option<T>(Supplier<T> reader, Consumer<T> writer) implements Supplier<T> {
        @Override
        public T get() {
            return reader.get();
        }

        void set(T value) {
            writer.accept(value);
        }
    }

    interface IntOption {
        Supplier<Integer> define(String key, int defaultValue, int min, int max);
    }
}
