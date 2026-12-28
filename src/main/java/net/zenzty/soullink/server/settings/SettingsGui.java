package net.zenzty.soullink.server.settings;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameType;
import net.zenzty.soullink.mixin.ui.ScreenHandlerAccessor;
import net.zenzty.soullink.server.i18n.Translations;
import net.zenzty.soullink.server.run.RunManager;

/**
 * Handles the virtual settings GUI for the Soul Link mod. Uses a virtual double chest (54 slots) to
 * display settings options. This is a server-side only GUI that doesn't represent any real
 * container in the world.
 */
public class SettingsGui {

    // Slot positions: one column empty between columns, one row empty between rows.
    // Row 1: 10, 12, 14, 16 | Row 2: empty | Row 3: 28 (Manhunt) | Row 5: 49 (confirm)
    private static final int DIFFICULTY_SLOT = 10;
    private static final int HALF_HEART_SLOT = 12;
    private static final int SHARED_POTIONS_SLOT = 14;
    private static final int SHARED_JUMPING_SLOT = 16;
    private static final int MANHUNT_SLOT = 28; // Row 3, col 1 (one row below empty row 2)
    private static final int SYNCED_INVENTORY_SLOT = 30; // Row 3, next to Manhunt
    private static final int CONFIRM_SLOT = 49; // Bottom center

    // Size of double chest
    private static final int INVENTORY_SIZE = 54;

    /**
     * Opens the settings GUI for a player. Note: Spectators can view but cannot interact due to
     * Minecraft client limitations.
     */
    public static void open(ServerPlayer player) {
        Settings settings = Settings.getInstance();
        // Pre-fill from pending if it exists (so the GUI shows queued changes, not the
        // in-memory values for the current run). Otherwise use current settings and world
        // difficulty.
        Settings.SettingsSnapshot originalSnapshot;
        Settings.SettingsSnapshot pending = settings.getPendingSnapshotOrNull();
        if (pending != null) {
            originalSnapshot = pending;
        } else {
            Difficulty worldDifficulty = player.level().getDifficulty();
            if (worldDifficulty == Difficulty.PEACEFUL) {
                worldDifficulty = Difficulty.EASY;
            }
            originalSnapshot = new Settings.SettingsSnapshot(
                    worldDifficulty,
                    settings.isHalfHeartMode(),
                    settings.isSharedPotions(),
                    settings.isSharedJumping(),
                    settings.isManhuntMode(),
                    settings.isSyncedInventory());
        }

        String locale = Translations.resolveLocale(player);
        SettingsInventory inventory = new SettingsInventory(originalSnapshot, locale);

        player.openMenu(new SimpleMenuProvider(
                (syncId, playerInventory, playerEntity) -> {
                    return new SettingsScreenHandler(syncId, inventory, player);
                },
                Translations.component(locale, ChatFormatting.DARK_GRAY, "soullink.gui.chaos.title")));
    }

    private static Style loreStyle(ChatFormatting... formattings) {
        Style style = Style.EMPTY.withItalic(false);
        for (ChatFormatting formatting : formattings) {
            style = style.applyFormat(formatting);
        }
        return style;
    }

    private static Component createItemName(String locale, String key, ChatFormatting... formattings) {
        return Translations.component(locale, loreStyle(formattings), key);
    }

    /**
     * Virtual inventory that tracks pending settings changes. This is a server-side only
     * inventory that doesn't represent any real container in the world.
     */
    public static class SettingsInventory extends SimpleContainer {

        private final String locale;
        private Difficulty pendingDifficulty;
        private boolean pendingHalfHeart;
        private boolean pendingSharedPotions;
        private boolean pendingSharedJumping;
        private boolean pendingManhunt;
        private boolean pendingSyncedInventory;
        private final Settings.SettingsSnapshot original;

        public SettingsInventory(Settings.SettingsSnapshot original, String locale) {
            super(INVENTORY_SIZE);
            this.locale = locale;
            this.original = original;
            this.pendingDifficulty = original.difficulty();
            this.pendingHalfHeart = original.halfHeartMode();
            this.pendingSharedPotions = original.sharedPotions();
            this.pendingSharedJumping = original.sharedJumping();
            this.pendingManhunt = original.manhuntMode();
            this.pendingSyncedInventory = original.syncedInventory();

            populateItems();
        }

        /**
         * Populates the inventory with setting items.
         */
        public void populateItems() {
            // Fill with gray stained glass panes as background
            // spotless:off
            //? if >=26.2 {
            ItemStack filler = new ItemStack(Items.STAINED_GLASS_PANE.gray());
            //?} else {
            /*ItemStack filler = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
            *///?}
            // spotless:on
            filler.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
            for (int i = 0; i < INVENTORY_SIZE; i++) {
                setItem(i, filler.copy());
            }

            // Add difficulty setting
            setItem(DIFFICULTY_SLOT, createDifficultyItem());

            // Add half heart setting
            setItem(HALF_HEART_SLOT, createHalfHeartItem());

            // Add shared potions setting
            setItem(SHARED_POTIONS_SLOT, createSharedPotionsItem());

            // Add shared jumping setting
            setItem(SHARED_JUMPING_SLOT, createSharedJumpingItem());

            // Add manhunt mode setting
            setItem(MANHUNT_SLOT, createManhuntItem());

            // Add synced inventory setting
            setItem(SYNCED_INVENTORY_SLOT, createSyncedInventoryItem());

            // Add confirm button
            setItem(CONFIRM_SLOT, createConfirmItem());
        }

        private ItemStack createToggleItem(
                ItemStack item, String nameKey, ChatFormatting color, boolean enabled, String descKey) {
            item.set(DataComponents.CUSTOM_NAME, createItemName(locale, nameKey, color, ChatFormatting.BOLD));

            Component stateComp = enabled
                    ? Translations.component(locale, loreStyle(ChatFormatting.GREEN), "soullink.common.enabled")
                    : Translations.component(locale, loreStyle(ChatFormatting.RED), "soullink.common.disabled");

            List<Component> loreLines = new ArrayList<>();
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.GRAY), "soullink.common.status", stateComp));
            loreLines.add(Component.empty());
            loreLines.addAll(Translations.wrap(locale, ChatFormatting.DARK_GRAY, descKey));
            loreLines.add(Component.empty());
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.common.click_to_toggle"));

            item.set(DataComponents.LORE, new ItemLore(loreLines));
            return item;
        }

        private ItemStack createDifficultyItem() {
            ItemStack item = new ItemStack(
                    switch (pendingDifficulty) {
                        case EASY -> Items.WOODEN_SWORD;
                        case NORMAL -> Items.IRON_SWORD;
                        case HARD -> Items.DIAMOND_SWORD;
                        default -> Items.WOODEN_SWORD;
                    });
            item.set(
                    DataComponents.CUSTOM_NAME,
                    createItemName(
                            locale, "soullink.gui.chaos.difficulty.name", ChatFormatting.RED, ChatFormatting.BOLD));

            ChatFormatting difficultyColor =
                    switch (pendingDifficulty) {
                        case EASY -> ChatFormatting.GREEN;
                        case NORMAL -> ChatFormatting.YELLOW;
                        case HARD -> ChatFormatting.RED;
                        default -> ChatFormatting.WHITE;
                    };

            Component nextDiff =
                    Translations.component(locale, loreStyle(difficultyColor), getDifficultyKey(pendingDifficulty));
            Component currentDiff = Translations.component(
                    locale, loreStyle(ChatFormatting.WHITE), getDifficultyKey(original.difficulty()));

            ItemLore difficultyLore = new ItemLore(List.of(
                    Translations.component(
                            locale,
                            loreStyle(ChatFormatting.GRAY),
                            "soullink.gui.chaos.difficulty.change_to",
                            nextDiff),
                    Component.empty(),
                    Translations.component(
                            locale,
                            loreStyle(ChatFormatting.GRAY),
                            "soullink.gui.chaos.difficulty.current",
                            currentDiff),
                    Component.empty(),
                    Translations.component(
                            locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.gui.chaos.difficulty.hint")));
            item.set(DataComponents.LORE, difficultyLore);

            return item;
        }

        private ItemStack createHalfHeartItem() {
            return createToggleItem(
                    new ItemStack(pendingHalfHeart ? Items.GOLDEN_APPLE : Items.APPLE),
                    "soullink.gui.chaos.half_heart.name",
                    ChatFormatting.LIGHT_PURPLE,
                    pendingHalfHeart,
                    "soullink.gui.chaos.half_heart.desc");
        }

        private ItemStack createSharedPotionsItem() {
            return createToggleItem(
                    new ItemStack(pendingSharedPotions ? Items.DRAGON_BREATH : Items.GLASS_BOTTLE),
                    "soullink.gui.chaos.shared_potions.name",
                    ChatFormatting.BLUE,
                    pendingSharedPotions,
                    "soullink.gui.chaos.shared_potions.desc");
        }

        private ItemStack createSharedJumpingItem() {
            return createToggleItem(
                    new ItemStack(pendingSharedJumping ? Items.RABBIT_FOOT : Items.FEATHER),
                    "soullink.gui.chaos.shared_jumping.name",
                    ChatFormatting.YELLOW,
                    pendingSharedJumping,
                    "soullink.gui.chaos.shared_jumping.desc");
        }

        private ItemStack createManhuntItem() {
            return createToggleItem(
                    new ItemStack(pendingManhunt ? Items.COMPASS : Items.ENDER_EYE),
                    "soullink.gui.chaos.manhunt.name",
                    ChatFormatting.DARK_PURPLE,
                    pendingManhunt,
                    "soullink.gui.chaos.manhunt.desc");
        }

        private ItemStack createSyncedInventoryItem() {
            // spotless:off
            //? if >=26.2 {
            ItemStack item = new ItemStack(
                    pendingSyncedInventory ? Items.COPPER_CHEST.weathering().unaffected() : Items.CHEST);
            //?} else {
            /*ItemStack item = new ItemStack(pendingSyncedInventory ? Items.COPPER_CHEST : Items.CHEST);
            *///?}
            // spotless:on
            return createToggleItem(
                    item,
                    "soullink.gui.chaos.synced_inventory.name",
                    ChatFormatting.DARK_AQUA,
                    pendingSyncedInventory,
                    "soullink.gui.chaos.synced_inventory.desc");
        }

        private ItemStack createConfirmItem() {
            ItemStack item = new ItemStack(Items.EMERALD);
            item.set(
                    DataComponents.CUSTOM_NAME,
                    Component.empty()
                            .setStyle(loreStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                            .append(Component.literal("✓ "))
                            .append(Translations.component(locale, Style.EMPTY, "soullink.gui.chaos.confirm.name")));

            List<Component> loreLines = new ArrayList<>();
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.WHITE), "soullink.gui.chaos.confirm.header"));

            ChatFormatting diffColor =
                    switch (pendingDifficulty) {
                        case EASY -> ChatFormatting.GREEN;
                        case NORMAL -> ChatFormatting.YELLOW;
                        case HARD -> ChatFormatting.RED;
                        default -> ChatFormatting.WHITE;
                    };
            loreLines.add(summaryLine(
                    "soullink.gui.chaos.difficulty.name",
                    Translations.component(locale, loreStyle(diffColor), getDifficultyKey(pendingDifficulty))));
            loreLines.add(summaryBoolLine("soullink.gui.chaos.half_heart.name", pendingHalfHeart));
            loreLines.add(summaryBoolLine("soullink.gui.chaos.shared_potions.name", pendingSharedPotions));
            loreLines.add(summaryBoolLine("soullink.gui.chaos.shared_jumping.name", pendingSharedJumping));
            loreLines.add(summaryBoolLine("soullink.gui.chaos.manhunt.name", pendingManhunt));
            loreLines.add(summaryBoolLine("soullink.gui.chaos.synced_inventory.name", pendingSyncedInventory));

            loreLines.add(Component.empty());
            loreLines.add(Component.empty()
                    .setStyle(loreStyle(ChatFormatting.YELLOW))
                    .append(Component.literal("⚠ "))
                    .append(Translations.component(locale, Style.EMPTY, "soullink.gui.chaos.confirm.warning")));
            loreLines.add(Component.empty());
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.gui.chaos.confirm.hint"));

            item.set(DataComponents.LORE, new ItemLore(loreLines));
            return item;
        }

        private Component summaryBoolLine(String nameKey, boolean enabled) {
            Component value = enabled
                    ? Translations.component(locale, loreStyle(ChatFormatting.GREEN), "soullink.common.on")
                    : Translations.component(locale, loreStyle(ChatFormatting.RED), "soullink.common.off");
            return summaryLine(nameKey, value);
        }

        private Component summaryLine(String nameKey, Component value) {
            return Component.empty()
                    .setStyle(loreStyle(ChatFormatting.GRAY))
                    .append(Component.literal("  • "))
                    .append(Translations.component(locale, Style.EMPTY, nameKey))
                    .append(Component.literal(": "))
                    .append(value);
        }

        public boolean hasChanges() {
            return pendingDifficulty != original.difficulty()
                    || pendingHalfHeart != original.halfHeartMode()
                    || pendingSharedPotions != original.sharedPotions()
                    || pendingSharedJumping != original.sharedJumping()
                    || pendingManhunt != original.manhuntMode()
                    || pendingSyncedInventory != original.syncedInventory();
        }

        public Settings.SettingsSnapshot getPendingSnapshot() {
            return new Settings.SettingsSnapshot(
                    pendingDifficulty,
                    pendingHalfHeart,
                    pendingSharedPotions,
                    pendingSharedJumping,
                    pendingManhunt,
                    pendingSyncedInventory);
        }

        public Settings.SettingsSnapshot getOriginal() {
            return original;
        }

        public Difficulty getPendingDifficulty() {
            return pendingDifficulty;
        }

        public boolean isPendingHalfHeart() {
            return pendingHalfHeart;
        }

        public boolean isPendingSharedPotions() {
            return pendingSharedPotions;
        }

        public boolean isPendingSharedJumping() {
            return pendingSharedJumping;
        }

        public boolean isPendingManhunt() {
            return pendingManhunt;
        }

        public boolean isPendingSyncedInventory() {
            return pendingSyncedInventory;
        }

        // Setters for pending values
        public void cycleDifficulty() {
            pendingDifficulty = switch (pendingDifficulty) {
                case PEACEFUL, EASY -> Difficulty.NORMAL;
                case NORMAL -> Difficulty.HARD;
                case HARD -> Difficulty.EASY;
            };
        }

        public void toggleHalfHeart() {
            pendingHalfHeart = !pendingHalfHeart;
        }

        public void toggleSharedPotions() {
            pendingSharedPotions = !pendingSharedPotions;
        }

        public void toggleSharedJumping() {
            pendingSharedJumping = !pendingSharedJumping;
        }

        public void toggleManhunt() {
            pendingManhunt = !pendingManhunt;
        }

        public void toggleSyncedInventory() {
            pendingSyncedInventory = !pendingSyncedInventory;
        }
    }

    /**
     * Virtual slot that prevents all item interactions - items cannot be taken, inserted, or
     * moved.
     */
    private static class VirtualSlot extends Slot {
        VirtualSlot(Container inventory, int index, int x, int y) {
            // spotless:off
            //? if >=26.4 {
            super(inventory, index, x, y, Slot.Section.CONTAINER);
            //?} else {
            /*super(inventory, index, x, y);
            *///?}
            // spotless:on
        }

        @Override
        public boolean mayPickup(Player playerEntity) {
            // Prevent items from being taken from these slots
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            // Prevent items from being inserted into these slots
            return false;
        }

        @Override
        public boolean isHighlightable() {
            // Allow highlighting for visual feedback
            return true;
        }
    }

    /**
     * Virtual screen handler for the settings GUI. Intercepts all slot clicks and handles them
     * server-side. Items in virtual slots cannot be moved, taken, or inserted - this is a
     * display-only GUI controlled entirely by the server.
     */
    public static class SettingsScreenHandler extends ChestMenu {

        private final SettingsInventory settingsInventory;
        private final ServerPlayer player;
        // Tracks if changes were confirmed vs cancelled
        private boolean confirmed = false;

        public SettingsScreenHandler(int syncId, SettingsInventory inventory, ServerPlayer player) {
            super(MenuType.GENERIC_9x6, syncId, player.getInventory(), inventory, 6);
            this.settingsInventory = inventory;
            this.player = player;

            for (int i = 0; i < INVENTORY_SIZE; i++) {
                Slot oldSlot = this.slots.get(i);
                Slot newSlot = new VirtualSlot(inventory, i, oldSlot.x, oldSlot.y);
                newSlot.index = oldSlot.index;
                this.slots.set(i, newSlot);
            }
        }

        @Override
        public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
            if (slotIndex < INVENTORY_SIZE && slotIndex >= 0) {
                handleSettingsClick(slotIndex);

                if (player.containerMenu == this) {
                    if (player instanceof ServerPlayer serverPlayer
                            && serverPlayer.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
                        ScreenHandlerAccessor accessor = (ScreenHandlerAccessor) this;
                        accessor.invokeUpdateToClient();
                    } else {
                        super.broadcastChanges();
                    }
                }
                return;
            }
            super.clicked(slotIndex, buttonNum, containerInput, player);
        }

        @Override
        public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player playerEntity, int slot) {
            // Virtual GUI - disable all shift-click transfers
            return ItemStack.EMPTY;
        }

        @Override
        public boolean canTakeItemForPickAll(ItemStack stack, net.minecraft.world.inventory.Slot slot) {
            // Virtual GUI - prevent any item insertion into virtual slots
            if (slot.container == settingsInventory) {
                return false;
            }
            // Allow normal player inventory interactions
            return super.canTakeItemForPickAll(stack, slot);
        }

        private void handleSettingsClick(int slotIndex) {
            switch (slotIndex) {
                case DIFFICULTY_SLOT -> {
                    settingsInventory.cycleDifficulty();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case HALF_HEART_SLOT -> {
                    settingsInventory.toggleHalfHeart();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case SHARED_POTIONS_SLOT -> {
                    settingsInventory.toggleSharedPotions();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case SHARED_JUMPING_SLOT -> {
                    settingsInventory.toggleSharedJumping();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case MANHUNT_SLOT -> {
                    settingsInventory.toggleManhunt();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case SYNCED_INVENTORY_SLOT -> {
                    settingsInventory.toggleSyncedInventory();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case CONFIRM_SLOT -> {
                    if (settingsInventory.hasChanges()) {
                        // Apply the changes
                        Settings.getInstance().applySnapshot(settingsInventory.getPendingSnapshot());
                        confirmed = true;
                        MinecraftServer server = RunManager.getInstance().getServer();
                        if (server != null) {
                            SettingsPersistence.save(server);
                        }

                        // Broadcast changes to all players
                        announceSettingsToChat();

                        player.closeContainer();
                        playConfirmSound();
                    } else {
                        player.sendSystemMessage(Translations.prefixed(player, "soullink.gui.chaos.no_changes"));
                        player.closeContainer();
                    }
                }
            }
        }

        /**
         * Broadcasts the settings changes to all players in chat.
         */
        public void announceSettingsToChat() {
            if (!settingsInventory.hasChanges()) return;
            MinecraftServer server = player.level().getServer();
            if (server == null) return;

            Settings.SettingsSnapshot orig = settingsInventory.getOriginal();
            Component playerComp =
                    Component.literal(player.getName().getString()).withStyle(ChatFormatting.WHITE);
            Translations.broadcastPrefixed(server, "soullink.gui.chaos.changed_header", playerComp);

            if (settingsInventory.getPendingDifficulty() != orig.difficulty()) {
                broadcastChangeLine(
                        server,
                        "soullink.gui.chaos.difficulty.name",
                        getDifficultyKey(orig.difficulty()),
                        getDifficultyKey(settingsInventory.getPendingDifficulty()));
            }

            if (settingsInventory.isPendingHalfHeart() != orig.halfHeartMode()) {
                broadcastBoolChangeLine(
                        server,
                        "soullink.gui.chaos.half_heart.name",
                        orig.halfHeartMode(),
                        settingsInventory.isPendingHalfHeart());
            }

            if (settingsInventory.isPendingSharedPotions() != orig.sharedPotions()) {
                broadcastBoolChangeLine(
                        server,
                        "soullink.gui.chaos.shared_potions.name",
                        orig.sharedPotions(),
                        settingsInventory.isPendingSharedPotions());
            }

            if (settingsInventory.isPendingSharedJumping() != orig.sharedJumping()) {
                broadcastBoolChangeLine(
                        server,
                        "soullink.gui.chaos.shared_jumping.name",
                        orig.sharedJumping(),
                        settingsInventory.isPendingSharedJumping());
            }

            if (settingsInventory.isPendingManhunt() != orig.manhuntMode()) {
                broadcastBoolChangeLine(
                        server,
                        "soullink.gui.chaos.manhunt.name",
                        orig.manhuntMode(),
                        settingsInventory.isPendingManhunt());
            }

            if (settingsInventory.isPendingSyncedInventory() != orig.syncedInventory()) {
                broadcastBoolChangeLine(
                        server,
                        "soullink.gui.chaos.synced_inventory.name",
                        orig.syncedInventory(),
                        settingsInventory.isPendingSyncedInventory());
            }

            Translations.broadcast(server, locale -> Component.empty()
                    .append(Translations.prefix())
                    .append(Translations.component(
                            locale, ChatFormatting.YELLOW, "soullink.gui.chaos.changed_footer")));
        }

        private void broadcastBoolChangeLine(MinecraftServer server, String nameKey, boolean oldVal, boolean newVal) {
            broadcastChangeLine(
                    server,
                    nameKey,
                    oldVal ? "soullink.common.on" : "soullink.common.off",
                    newVal ? "soullink.common.on" : "soullink.common.off");
        }

        private void broadcastChangeLine(
                MinecraftServer server, String nameKey, String oldValueKey, String newValueKey) {
            Translations.broadcast(server, locale -> Component.empty()
                    .append(Translations.prefix())
                    .append(Component.literal("  • ").withStyle(ChatFormatting.GRAY))
                    .append(Translations.component(locale, ChatFormatting.GRAY, nameKey))
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                    .append(Translations.component(locale, ChatFormatting.RED, oldValueKey))
                    .append(Component.literal(" → ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Translations.component(locale, ChatFormatting.GREEN, newValueKey)));
        }

        private void playClickSound() {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,
                    net.minecraft.sounds.SoundSource.MASTER,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    0.5f,
                    1.0f,
                    player.getRandom().nextLong()));
        }

        private void playConfirmSound() {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(
                            net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP),
                    net.minecraft.sounds.SoundSource.MASTER,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    0.5f,
                    1.0f,
                    player.getRandom().nextLong()));
        }

        @Override
        public void removed(net.minecraft.world.entity.player.Player closingPlayer) {
            super.removed(closingPlayer);

            if (!confirmed && settingsInventory.hasChanges()) {
                player.sendSystemMessage(Translations.prefixed(player, "soullink.gui.chaos.discarded"));
            }
        }

        @Override
        public boolean stillValid(net.minecraft.world.entity.player.Player playerEntity) {
            return true;
        }
    }

    private static String getDifficultyKey(net.minecraft.world.Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> "soullink.difficulty.peaceful";
            case EASY -> "soullink.difficulty.easy";
            case NORMAL -> "soullink.difficulty.normal";
            case HARD -> "soullink.difficulty.hard";
        };
    }
}
