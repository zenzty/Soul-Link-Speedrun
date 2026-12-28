package net.zenzty.soullink.server.settings;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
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
import net.zenzty.soullink.server.i18n.PlayerLanguageStore;
import net.zenzty.soullink.server.i18n.Translations;
import net.zenzty.soullink.server.manhunt.CompassTrackingHandler;

/**
 * Handles the info settings GUI for the Soul Link mod. Contains combat log toggle, per-player
 * language selection, bug report, and available commands.
 */
public class SettingsInfoGui {

    private static final int COMBAT_LOG_SLOT = 10;
    private static final int LANGUAGE_SLOT = 12;
    private static final int BUG_REPORT_SLOT = 14;
    private static final int COMMANDS_SLOT = 16;
    private static final int CLOSE_SLOT = 49;

    private static final int INVENTORY_SIZE = 54;

    private record CommandEntry(String command, ChatFormatting color, String descKey) {}

    private static final List<CommandEntry> COMMANDS = List.of(
            new CommandEntry("/start", ChatFormatting.GREEN, "soullink.command.list.start"),
            new CommandEntry("/chaos", ChatFormatting.GREEN, "soullink.command.list.chaos"),
            new CommandEntry("/settings", ChatFormatting.GREEN, "soullink.command.list.settings"),
            new CommandEntry("/runinfo", ChatFormatting.GREEN, "soullink.command.list.runinfo"),
            new CommandEntry("/reset", ChatFormatting.GREEN, "soullink.command.list.reset"),
            new CommandEntry("/stoprun", ChatFormatting.RED, "soullink.command.list.stoprun"));

    public static void open(ServerPlayer player) {
        boolean currentDamageLog = Settings.getInstance().isDamageLogEnabled();
        String currentLanguage = PlayerLanguageStore.get(player.getUUID());

        InfoSettingsInventory inventory = new InfoSettingsInventory(player, currentDamageLog, currentLanguage);

        player.openMenu(new SimpleMenuProvider(
                (syncId, playerInventory, playerEntity) -> new InfoSettingsScreenHandler(syncId, inventory, player),
                Translations.component(player, ChatFormatting.DARK_GRAY, "soullink.gui.settings.title")));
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

    public static class InfoSettingsInventory extends SimpleContainer {

        private final ServerPlayer viewer;
        private boolean pendingDamageLog;
        private final boolean originalDamageLog;
        private String pendingLanguage;
        private final String originalLanguage;

        public InfoSettingsInventory(ServerPlayer viewer, boolean originalDamageLog, String originalLanguage) {
            super(INVENTORY_SIZE);
            this.viewer = viewer;
            this.originalDamageLog = originalDamageLog;
            this.pendingDamageLog = originalDamageLog;
            this.originalLanguage = originalLanguage;
            this.pendingLanguage = originalLanguage;

            populateItems();
        }

        public String activeLocale() {
            return Translations.effectiveLocale(viewer, pendingLanguage);
        }

        public void populateItems() {
            String locale = activeLocale();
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

            setItem(COMBAT_LOG_SLOT, createCombatLogItem(locale));
            setItem(LANGUAGE_SLOT, createLanguageItem(locale));
            setItem(BUG_REPORT_SLOT, createBugReportItem(locale));
            setItem(COMMANDS_SLOT, createCommandsItem(locale));
            setItem(CLOSE_SLOT, createCloseItem(locale));
        }

        private ItemStack createCombatLogItem(String locale) {
            ItemStack item = new ItemStack(pendingDamageLog ? Items.WRITABLE_BOOK : Items.BOOK);
            item.set(
                    DataComponents.CUSTOM_NAME,
                    createItemName(
                            locale, "soullink.gui.settings.combat_log.name", ChatFormatting.RED, ChatFormatting.BOLD));

            Component statusValue = pendingDamageLog
                    ? Translations.component(locale, loreStyle(ChatFormatting.GREEN), "soullink.common.enabled")
                    : Translations.component(locale, loreStyle(ChatFormatting.RED), "soullink.common.disabled");

            List<Component> loreLines = new ArrayList<>();
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.GRAY), "soullink.common.status", statusValue));
            loreLines.add(Component.empty());
            loreLines.addAll(
                    Translations.wrap(locale, ChatFormatting.DARK_GRAY, "soullink.gui.settings.combat_log.desc"));
            loreLines.add(Component.empty());
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.common.click_to_toggle"));

            item.set(DataComponents.LORE, new ItemLore(loreLines));
            return item;
        }

        private ItemStack createLanguageItem(String locale) {
            ItemStack item = new ItemStack(Items.LECTERN);
            item.set(
                    DataComponents.CUSTOM_NAME,
                    createItemName(
                            locale, "soullink.gui.settings.language.name", ChatFormatting.GREEN, ChatFormatting.BOLD));

            Component valueComp =
                    Translations.selectionDisplayName(viewer, pendingLanguage, loreStyle(ChatFormatting.WHITE));

            List<Component> loreLines = new ArrayList<>();
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.GRAY), "soullink.gui.settings.language.current", valueComp));
            loreLines.add(Component.empty());
            loreLines.addAll(
                    Translations.wrap(locale, ChatFormatting.DARK_GRAY, "soullink.gui.settings.language.desc"));
            loreLines.add(Component.empty());
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.gui.settings.language.hint"));

            item.set(DataComponents.LORE, new ItemLore(loreLines));
            return item;
        }

        private ItemStack createBugReportItem(String locale) {
            ItemStack item = new ItemStack(Items.KNOWLEDGE_BOOK);
            item.set(
                    DataComponents.CUSTOM_NAME,
                    createItemName(
                            locale, "soullink.gui.settings.bug_report.name", ChatFormatting.AQUA, ChatFormatting.BOLD));

            List<Component> loreLines = new ArrayList<>();
            loreLines.addAll(
                    Translations.wrap(locale, ChatFormatting.DARK_GRAY, "soullink.gui.settings.bug_report.desc"));
            loreLines.add(Component.empty());
            loreLines.add(Translations.component(
                    locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.gui.settings.bug_report.hint"));

            item.set(DataComponents.LORE, new ItemLore(loreLines));
            return item;
        }

        private ItemStack createCommandsItem(String locale) {
            ItemStack item = new ItemStack(Items.COMMAND_BLOCK);
            item.set(
                    DataComponents.CUSTOM_NAME,
                    createItemName(
                            locale, "soullink.gui.settings.commands.name", ChatFormatting.GOLD, ChatFormatting.BOLD));

            List<Component> loreLines = new ArrayList<>();
            loreLines.add(
                    Translations.component(locale, loreStyle(ChatFormatting.WHITE), "soullink.command.list.header"));
            loreLines.add(Component.empty());
            for (CommandEntry entry : COMMANDS) {
                loreLines.add(Component.empty()
                        .setStyle(loreStyle(ChatFormatting.GRAY))
                        .append(Component.literal(entry.command()).withStyle(entry.color()))
                        .append(Component.literal(" - "))
                        .append(Translations.component(locale, Style.EMPTY, entry.descKey())));
            }

            item.set(DataComponents.LORE, new ItemLore(loreLines));
            return item;
        }

        private ItemStack createCloseItem(String locale) {
            ItemStack item = new ItemStack(Items.EMERALD);
            item.set(
                    DataComponents.CUSTOM_NAME,
                    createItemName(
                            locale, "soullink.gui.settings.save.name", ChatFormatting.GREEN, ChatFormatting.BOLD));

            item.set(
                    DataComponents.LORE,
                    new ItemLore(List.of(Translations.component(
                            locale, loreStyle(ChatFormatting.DARK_GRAY), "soullink.gui.settings.save.hint"))));
            return item;
        }

        public boolean isDamageLogChanged() {
            return pendingDamageLog != originalDamageLog;
        }

        public boolean isLanguageChanged() {
            return !Objects.equals(pendingLanguage, originalLanguage);
        }

        public boolean hasChanges() {
            return isDamageLogChanged() || isLanguageChanged();
        }

        public boolean isPendingDamageLog() {
            return pendingDamageLog;
        }

        public String getPendingLanguage() {
            return pendingLanguage;
        }

        public void toggleDamageLog() {
            pendingDamageLog = !pendingDamageLog;
        }

        public void cycleLanguage() {
            pendingLanguage = Translations.nextSelection(viewer, pendingLanguage);
        }
    }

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
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean isHighlightable() {
            return true;
        }
    }

    public static class InfoSettingsScreenHandler extends ChestMenu {

        private final InfoSettingsInventory settingsInventory;
        private final ServerPlayer player;
        private boolean confirmed = false;

        public InfoSettingsScreenHandler(int syncId, InfoSettingsInventory inventory, ServerPlayer player) {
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
                boolean deferSync = handleSettingsClick(slotIndex);

                if (!deferSync && player.containerMenu == this) {
                    if (player instanceof ServerPlayer serverPlayer
                            && serverPlayer.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
                        ScreenHandlerAccessor accessor = (ScreenHandlerAccessor) this;
                        accessor.invokeUpdateToClient();
                    } else {
                        broadcastChanges();
                    }
                }
                return;
            }
            super.clicked(slotIndex, buttonNum, containerInput, player);
        }

        @Override
        public ItemStack quickMoveStack(Player playerEntity, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
            if (slot.container == settingsInventory) {
                return false;
            }
            return super.canTakeItemForPickAll(stack, slot);
        }

        private boolean handleSettingsClick(int slotIndex) {
            switch (slotIndex) {
                case COMBAT_LOG_SLOT -> {
                    settingsInventory.toggleDamageLog();
                    settingsInventory.populateItems();
                    playClickSound();
                }
                case LANGUAGE_SLOT -> {
                    String previousLocale = settingsInventory.activeLocale();
                    settingsInventory.cycleLanguage();
                    settingsInventory.populateItems();
                    playClickSound();
                    String updatedLocale = settingsInventory.activeLocale();
                    MinecraftServer server = player.level().getServer();
                    if (server != null && !updatedLocale.equals(previousLocale)) {
                        Component updatedTitle = Translations.component(
                                updatedLocale, ChatFormatting.DARK_GRAY, "soullink.gui.settings.title");
                        server.schedule(server.wrapRunnable(() -> {
                            if (player.containerMenu == this && !player.isRemoved()) {
                                player.connection.send(new ClientboundOpenScreenPacket(
                                        this.containerId, this.getType(), updatedTitle));
                                this.sendAllDataToRemote();
                            }
                        }));
                        return true;
                    }
                }
                case BUG_REPORT_SLOT -> {
                    final String discordUrl = "https://discord.gg/7KkZP2r62H";
                    String locale = settingsInventory.activeLocale();
                    player.sendSystemMessage(Translations.prefixed(locale, "soullink.gui.settings.bug_report.chat"));
                    player.sendSystemMessage(Component.literal(discordUrl)
                            .setStyle(Style.EMPTY
                                    .withItalic(false)
                                    .applyFormats(ChatFormatting.DARK_AQUA, ChatFormatting.UNDERLINE)
                                    .withClickEvent(new ClickEvent.OpenUrl(URI.create(discordUrl)))));
                    playClickSound();
                }
                case COMMANDS_SLOT -> {
                    String locale = settingsInventory.activeLocale();
                    player.sendSystemMessage(Translations.prefixed(locale, "soullink.command.list.header"));
                    for (CommandEntry entry : COMMANDS) {
                        player.sendSystemMessage(Component.literal(entry.command())
                                .withStyle(entry.color())
                                .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                                .append(Translations.component(locale, ChatFormatting.GRAY, entry.descKey())));
                    }
                    playClickSound();
                }
                case CLOSE_SLOT -> {
                    if (settingsInventory.hasChanges()) {
                        boolean damageLogChanged = settingsInventory.isDamageLogChanged();
                        boolean languageChanged = settingsInventory.isLanguageChanged();

                        if (damageLogChanged) {
                            Settings.getInstance().setDamageLogEnabled(settingsInventory.isPendingDamageLog());
                            MinecraftServer server = player.level().getServer();
                            if (server != null) {
                                SettingsPersistence.save(server);
                            }
                        }
                        if (languageChanged) {
                            PlayerLanguageStore.set(player.getUUID(), settingsInventory.getPendingLanguage());
                            CompassTrackingHandler.refreshTrackingCompass(player);
                        }
                        confirmed = true;

                        if (damageLogChanged) {
                            String key = settingsInventory.isPendingDamageLog()
                                    ? "soullink.gui.settings.combat_log.saved_enabled"
                                    : "soullink.gui.settings.combat_log.saved_disabled";
                            player.sendSystemMessage(Translations.prefixed(player, key));
                        }
                        if (languageChanged) {
                            Component label = Translations.selectionDisplayName(
                                    player,
                                    settingsInventory.getPendingLanguage(),
                                    Style.EMPTY.withColor(ChatFormatting.WHITE));
                            player.sendSystemMessage(
                                    Translations.prefixed(player, "soullink.gui.settings.language.saved", label));
                        }

                        player.closeContainer();
                        playClickSound();
                    } else {
                        player.closeContainer();
                    }
                }
            }
            return false;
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

        @Override
        public void removed(Player closingPlayer) {
            super.removed(closingPlayer);

            if (!confirmed && settingsInventory.hasChanges()) {
                player.sendSystemMessage(Translations.prefixed(player, "soullink.gui.settings.discarded"));
            }
        }

        @Override
        public boolean stillValid(Player playerEntity) {
            return true;
        }
    }
}
