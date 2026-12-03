package net.godwand.tlm;

final class OwnerRetaliation {
    private static final int REVENGE_TICKS = 5 * 20;

    private OwnerRetaliation() {}

    static boolean isRecent(int age) {
        return age >= 0 && age < REVENGE_TICKS;
    }

    static boolean allowsPlayer(boolean enabled, boolean recentAttacker, boolean minecraftPvp, boolean godWandPvp) {
        return enabled && recentAttacker && minecraftPvp && godWandPvp;
    }
}
