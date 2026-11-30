package net.godwand.tlm;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MaidDamageFilterTest {
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID STRANGER = UUID.randomUUID();
    private static final UUID MOB = UUID.randomUUID();

    @Test
    void protectsOwnerSiblingMaidsAndOwnersPetsByUuid() {
        assertFalse(MaidDamageFilter.allows(true, false, false, OWNER, OWNER, null, false));
        assertFalse(MaidDamageFilter.allows(true, false, false, OWNER, MOB, OWNER, false));
        assertTrue(MaidDamageFilter.allows(true, false, false, OWNER, MOB, STRANGER, false));
        assertTrue(MaidDamageFilter.allows(true, false, false, OWNER, STRANGER, null, false));
    }

    @Test
    void optionalProtectionsCoverVillagersAndOtherTamedPets() {
        assertFalse(MaidDamageFilter.allows(true, true, false, OWNER, MOB, null, true));
        assertFalse(MaidDamageFilter.allows(true, false, true, OWNER, MOB, STRANGER, false));
        assertTrue(MaidDamageFilter.allows(true, false, false, OWNER, MOB, null, true));
        assertTrue(MaidDamageFilter.allows(true, true, true, OWNER, MOB, null, false));
    }

    @Test
    void disabledFilterDefersToGodWandAndOwnerlessEntitiesDoNotMatch() {
        assertTrue(MaidDamageFilter.allows(false, true, true, OWNER, OWNER, OWNER, true));
        assertTrue(MaidDamageFilter.allows(true, true, true, null, MOB, null, false));
    }
}
