package net.godwand.tlm;

import java.util.UUID;

final class MaidDamageFilter {
    private MaidDamageFilter() {}

    static boolean allows(boolean protectOwnerAndAllies, boolean protectVillagers, boolean protectTamedPets,
                          UUID owner, UUID target, UUID targetOwner, boolean villager) {
        if (!protectOwnerAndAllies) {
            return true;
        }
        if (owner != null && (owner.equals(target) || owner.equals(targetOwner))) {
            return false;
        }
        return !(protectVillagers && villager) && !(protectTamedPets && targetOwner != null);
    }
}
