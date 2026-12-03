package net.godwand.tlm;

final class ChannelingProtection {
    private ChannelingProtection() {}

    static boolean blocksDamage(boolean channeling, boolean bypassesInvulnerability) {
        return channeling && !bypassesInvulnerability;
    }
}
