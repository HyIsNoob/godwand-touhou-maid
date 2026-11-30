package net.godwand.tlm;

final class CastCooldown {
    private CastCooldown() {}

    static boolean ready(long now, long nextCast, boolean channeling) {
        return !channeling && now >= nextCast;
    }

    static long afterCast(long now, SkillSelector.Cast cast, int normalTicks, int ultimateTicks) {
        return now + (cast.ultimate() ? ultimateTicks : normalTicks);
    }
}
