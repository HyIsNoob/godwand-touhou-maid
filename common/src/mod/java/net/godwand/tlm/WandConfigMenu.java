package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.inventory.container.AbstractMaidContainer;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

final class WandConfigMenu extends AbstractMaidContainer {
    static final int SAVED = 1;
    static final int CONFLICT = 2;
    static final int SAVE_FAILED = 3;

    private static final Logger LOGGER = LogUtils.getLogger();

    private final Player viewer;
    private final DataSlot state = addDataSlot(DataSlot.standalone());
    private final DataSlot feedback = addDataSlot(DataSlot.standalone());
    private final DataSlot blacklist = addDataSlot(DataSlot.standalone());
    private WandSettings baseline;
    private WandSettings draft;

    WandConfigMenu(int id, Inventory inventory, int maidId) {
        super(GodWandTlmMod.WAND_CONFIG.get(), id, inventory, maidId);
        viewer = inventory.player;
        state.set(WandSettings.SYNC_PENDING);
        if (viewer instanceof ServerPlayer serverPlayer) {
            baseline = GodWandTlmMod.CONFIG.wandSettings();
            draft = baseline;
            updateState(serverPlayer);
        }
    }

    @Override
    protected void addPlayerInv(Inventory inventory) {}

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && player.level() == getMaid().level()
                && getMaid().getTask() instanceof GodWandCasterTask;
    }

    @Override
    public void broadcastChanges() {
        if (viewer instanceof ServerPlayer serverPlayer) {
            updateState(serverPlayer);
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer serverPlayer) || player != viewer || player.containerMenu != this
                || !stillValid(player) || player.isSpectator()) {
            return false;
        }
        if (button == WandSettings.TARGETS_BUTTON && draft.equals(baseline)) {
            var maid = getMaid();
            var task = (GodWandCasterTask) maid.getTask();
            GodWandTlmMod.openMaidMenu(serverPlayer, task.getTargetRulesGuiProvider(maid), maid.getId());
            return false;
        }
        if (!canEdit(serverPlayer)) {
            return false;
        }
        updateState(serverPlayer);
        if (button == WandSettings.SAVE_BUTTON) {
            save();
            updateState(serverPlayer);
            return true;
        }
        WandSettings next = draft.edit(button);
        if (next == null) {
            return false;
        }
        draft = next;
        feedback.set(0);
        updateState(serverPlayer);
        return true;
    }

    int state() {
        return state.get();
    }

    int feedback() {
        return feedback.get();
    }

    int blacklist() {
        return blacklist.get();
    }

    private void updateState(ServerPlayer player) {
        boolean editable = canEdit(player);
        if (!editable || draft.equals(baseline)) {
            baseline = GodWandTlmMod.CONFIG.wandSettings();
            draft = baseline;
        }
        int flags = editable ? WandSettings.EDITABLE : 0;
        if (!draft.equals(baseline)) {
            flags |= WandSettings.DIRTY;
        }
        state.set((short) (draft.encode() | flags));
        blacklist.set(draft.blacklist());
    }

    private void save() {
        if (draft.equals(baseline)) {
            return;
        }
        WandSettings live = GodWandTlmMod.CONFIG.wandSettings();
        if (!baseline.equals(live)) {
            baseline = live;
            draft = live;
            feedback.set(CONFLICT);
            return;
        }
        try {
            GodWandTlmMod.saveWandSettings(draft);
            baseline = draft;
            feedback.set(SAVED);
        } catch (RuntimeException error) {
            feedback.set(SAVE_FAILED);
            LOGGER.error("Could not save God Wand maid settings", error);
        }
    }

    private static boolean canEdit(ServerPlayer player) {
        return !player.isSpectator() && (player.hasPermissions(2)
                || player.getServer().isSingleplayerOwner(player.getGameProfile()));
    }
}
