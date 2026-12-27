package net.godwand.tlm;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class WandConfigScreen extends AbstractContainerScreen<WandConfigMenu> {
    private static final String KEY = "gui.godwand_tlm.settings.";
    private static final int BUTTON_WIDTH = 144;
    private static final int BUTTON_HEIGHT = 20;
    private static final int LEFT_COLUMN = 10;
    private static final int RIGHT_COLUMN = 160;
    // A seventh row would push the footer off a 240 px high screen.
    private static final int SKILL_COLUMNS = WandSettings.SKILLS.size() > 12 ? 3 : 2;

    private final List<Button> skillButtons = new ArrayList<>();
    private Button modeButton;
    private Button terrainButton;
    private Button retaliationButton;
    private Button saveButton;
    private Button closeButton;
    private Button targetsButton;
    private int displayedState;
    private int displayedBlacklist;

    WandConfigScreen(WandConfigMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 314;
        imageHeight = SKILL_COLUMNS == 2 && WandSettings.SKILLS.size() > 10 ? 257 : 236;
    }

    @Override
    protected void init() {
        super.init();
        modeButton = editButton(LEFT_COLUMN, 34, WandSettings.MODE_BUTTON);
        terrainButton = editButton(RIGHT_COLUMN, 34, WandSettings.TERRAIN_BUTTON);
        retaliationButton = editButton(LEFT_COLUMN, 56, WandSettings.RETALIATION_BUTTON);
        skillButtons.clear();
        for (int i = 0; i < WandSettings.SKILLS.size(); i++) {
            int spacing = SKILL_COLUMNS == 3 ? 100 : RIGHT_COLUMN - LEFT_COLUMN;
            Button button = editButton(LEFT_COLUMN + (i % SKILL_COLUMNS) * spacing, 92 + (i / SKILL_COLUMNS) * 21,
                    WandSettings.FIRST_SKILL_BUTTON + i);
            button.setWidth(spacing - 6);
            skillButtons.add(button);
        }
        targetsButton = footerButton(10, "targets", () -> send(WandSettings.TARGETS_BUTTON));
        closeButton = footerButton(110, "close", this::onClose);
        saveButton = footerButton(210, "save", () -> send(WandSettings.SAVE_BUTTON));
        displayedState = Integer.MIN_VALUE;
        updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(0, 0, width, height, 0x66000000);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF696969);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, 0xFF252525);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, LEFT_COLUMN, 9, 0xFFFFFFFF, false);
        graphics.drawString(font, label("scope"), LEFT_COLUMN, 22, 0xFFCCCCCC, false);
        graphics.drawString(font, label("blacklist"), LEFT_COLUMN, 80, 0xFFFFFFFF, false);
        Component status = status();
        if (status != null) {
            graphics.drawString(font, status, LEFT_COLUMN, imageHeight - 38, 0xFFEEEEEE, false);
        }
    }

    private Button editButton(int x, int y, int action) {
        return addRenderableWidget(Button.builder(Component.empty(), button -> send(action))
                .bounds(leftPos + x, topPos + y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    private Button footerButton(int x, String key, Runnable action) {
        return addRenderableWidget(Button.builder(label(key), button -> action.run())
                .bounds(leftPos + x, topPos + imageHeight - 26, 94, BUTTON_HEIGHT).build());
    }

    private void send(int action) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
        }
    }

    private void updateButtons() {
        int state = menu.state();
        int blacklist = menu.blacklist();
        if (state == displayedState && blacklist == displayedBlacklist) {
            return;
        }
        displayedState = state;
        displayedBlacklist = blacklist;
        boolean loaded = state != WandSettings.SYNC_PENDING;
        boolean editable = loaded && (state & WandSettings.EDITABLE) != 0;
        boolean dirty = loaded && (state & WandSettings.DIRTY) != 0;
        WandSettings settings = WandSettings.decode(loaded ? state : SkillSelector.Mode.ESCALATE.ordinal(), blacklist);
        modeButton.setMessage(label("mode", label("mode." + settings.mode().name().toLowerCase(Locale.ROOT))));
        terrainButton.setMessage(label("terrain", label(settings.terrainDamage() ? "on" : "off")));
        retaliationButton.setMessage(label("retaliation", label(settings.pvpRetaliation() ? "on" : "off")));
        modeButton.active = editable;
        terrainButton.active = editable;
        retaliationButton.active = editable;
        for (int i = 0; i < skillButtons.size(); i++) {
            Button button = skillButtons.get(i);
            Component skill = label("skill." + WandSettings.SKILLS.get(i).toLowerCase(Locale.ROOT));
            button.setMessage(label(settings.isBlocked(i) ? "unblock" : "block", skill));
            button.active = editable;
        }
        saveButton.active = editable && dirty;
        targetsButton.active = loaded && !dirty;
        closeButton.setMessage(label(dirty ? "cancel" : "close"));
    }

    private Component status() {
        if (menu.state() == WandSettings.SYNC_PENDING) {
            return label("loading");
        }
        if ((menu.state() & WandSettings.EDITABLE) == 0) {
            return label("read_only");
        }
        return switch (menu.feedback()) {
            case WandConfigMenu.SAVED -> label("saved");
            case WandConfigMenu.CONFLICT -> label("conflict");
            case WandConfigMenu.SAVE_FAILED -> label("save_failed");
            default -> null;
        };
    }

    private static Component label(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }
}
