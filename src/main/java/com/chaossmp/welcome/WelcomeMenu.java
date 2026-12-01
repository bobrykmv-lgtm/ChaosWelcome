package com.chaossmp.welcome;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class WelcomeMenu implements CommandExecutor, Listener {

    private final JavaPlugin plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    private final File welcomedFile;
    private FileConfiguration welcomedConfig;
    private final Set<UUID> welcomedPlayers = new HashSet<>();

    private Component page1Title;
    private Component page2Title;
    private String chatPrefix;
    private String welcomeClosedMessage;
    private String reopenMessage;
    private int openDelayTicks;

    // Слоты элементов меню (инвентарь 54 слота)
    private static final int SLOT_SERVER_INFO = 13;
    private static final int SLOT_CORE_INFO = 19;
    private static final int SLOT_PLUGINS_INFO = 22;
    private static final int SLOT_RULES_INFO = 25;
    private static final int SLOT_PREV_PAGE = 27;
    private static final int SLOT_NEXT_PAGE = 35;
    private static final int SLOT_CONFIRM = 40;

    public WelcomeMenu(JavaPlugin plugin) {
        this.plugin = plugin;
        this.welcomedFile = new File(plugin.getDataFolder(), "welcomed.yml");
        reloadAll();
    }

    public void reloadAll() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        loadSettingsFromConfig();
        loadWelcomedPlayers();
    }

    private void loadSettingsFromConfig() {
        FileConfiguration cfg = plugin.getConfig();
        this.openDelayTicks = cfg.getInt("settings.open-delay-ticks", 15);
        this.page1Title = mm.deserialize(cfg.getString(
                "settings.gui-title",
                "<gradient:#991B1B:#EF4444><bold>✦ CHAOS SMP — ПРИВЕТСТВЕННАЯ ПАНЕЛЬ ✦</bold></gradient>"
        ));
        this.page2Title = mm.deserialize(cfg.getString(
                "settings.page2-title",
                "<gradient:#7F1D1D:#F87171><bold>✦ CHAOS SMP — ПРАВИЛА И КОМАНДЫ ✦</bold></gradient>"
        ));
        this.chatPrefix = cfg.getString(
                "settings.chat-prefix",
                "<dark_red><bold>[</bold><red>Chaos SMP<dark_red><bold>]</bold> <gray>"
        );
        this.welcomeClosedMessage = cfg.getString(
                "settings.welcome-closed-message",
                "Добро пожаловать в игру! Открыть панель снова: <white>/welcomemenu</white>."
        );
        this.reopenMessage = cfg.getString(
                "settings.reopen-message",
                "Информационная панель <red>Chaos SMP</red> открыта."
        );
    }

    private void loadWelcomedPlayers() {
        welcomedPlayers.clear();
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        if (!welcomedFile.exists()) {
            try {
                welcomedFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Не удалось создать welcomed.yml: " + e.getMessage());
            }
        }
        welcomedConfig = YamlConfiguration.loadConfiguration(welcomedFile);
        for (String raw : welcomedConfig.getStringList("players")) {
            try {
                welcomedPlayers.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void markWelcomed(UUID uuid) {
        if (welcomedPlayers.add(uuid)) {
            welcomedConfig.set("players", welcomedPlayers.stream().map(UUID::toString).toList());
            try {
                welcomedConfig.save(welcomedFile);
            } catch (IOException e) {
                plugin.getLogger().severe("Не удалось сохранить welcomed.yml: " + e.getMessage());
            }
        }
    }

    public boolean hasSeenWelcome(UUID uuid) {
        return welcomedPlayers.contains(uuid);
    }

    public void handleFirstRegistration(Player player) {
        if (hasSeenWelcome(player.getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                openPageOne(player);
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.15f);
            }
        }, Math.max(1L, openDelayTicks));
    }

    public void openPageOne(Player player) {
        PanelBuilder builder = new PanelBuilder(54, page1Title)
                .fillAll(Material.BLACK_STAINED_GLASS_PANE, " ")
                .applyDecorativeFrame(Material.RED_STAINED_GLASS_PANE, Material.BROWN_STAINED_GLASS_PANE, Material.REDSTONE_BLOCK)
                .setHeaderBanner(4, buildPlayerHeaderCard(player))
                .setSlot(SLOT_SERVER_INFO, buildServerInfoCard(player))
                .setSlot(SLOT_CORE_INFO, buildCoreInfoCard())
                .setSlot(SLOT_PLUGINS_INFO, buildPluginsCard())
                .setSlot(SLOT_RULES_INFO, buildRulesCard())
                .setSlot(SLOT_NEXT_PAGE, buildNextPageButton())
                .setSlot(SLOT_CONFIRM, buildConfirmButton());

        player.openInventory(builder.build());
    }

    public void openPageTwo(Player player) {
        PanelBuilder builder = new PanelBuilder(54, page2Title)
                .fillAll(Material.BLACK_STAINED_GLASS_PANE, " ")
                .applyDecorativeFrame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE, Material.NETHER_WART_BLOCK)
                .setHeaderBanner(4, buildDetailBanner())
                .setSlot(20, buildExtendedPluginsCard())
                .setSlot(22, buildExtendedCoreCard())
                .setSlot(24, buildExtendedRulesCard())
                .setSlot(SLOT_PREV_PAGE, buildPrevPageButton())
                .setSlot(SLOT_CONFIRM, buildConfirmButton());

        player.openInventory(builder.build());
    }

    private ItemStack buildPlayerHeaderCard(Player player) {
        return createStyledItem(
                Material.NETHER_STAR,
                "<gradient:#EF4444:#FCA5A5><bold>✦ " + plugin.getConfig().getString("server-info.name", "Chaos SMP") + " ✦</bold></gradient>",
                List.of(
                        "<gray>Игрок:</gray> <white>" + player.getName() + "</white>",
                        "<gray>Страница:</gray> <red>1 / 2</red> <dark_gray>(Общий обзор)</dark_gray>",
                        "",
                        "<gray>Изучите ядро, плагины и информацию о сервере.</gray>"
                ),
                true
        );
    }

    private ItemStack buildDetailBanner() {
        return createStyledItem(
                Material.BLAZE_POWDER,
                "<gradient:#DC2626:#FB923C><bold>✦ ПОДРОБНЫЙ СПРАВОЧНИК ✦</bold></gradient>",
                List.of(
                        "<gray>Страница:</gray> <red>2 / 2</red> <dark_gray>(Правила, команды и система)</dark_gray>",
                        "",
                        "<gray>Всё важное для комфортного старта на сервере.</gray>"
                ),
                true
        );
    }

    private ItemStack buildServerInfoCard(Player player) {
        FileConfiguration cfg = plugin.getConfig();
        String ip = cfg.getString("server-info.ip", "chaossmpgood.mcsh.gg");
        String format = cfg.getString("server-info.format", "Приватное SMP");
        List<String> rawLines = cfg.getStringList("server-info.description");

        List<String> formatted = rawLines.stream()
                .map(line -> line
                        .replace("%player%", player.getName())
                        .replace("%ip%", ip)
                        .replace("%format%", format))
                .toList();

        return createStyledItem(
                Material.COMPASS,
                "<gradient:#EF4444:#F87171><bold>Информация о сервере</bold></gradient>",
                formatted,
                false
        );
    }

    private ItemStack buildCoreInfoCard() {
        FileConfiguration cfg = plugin.getConfig();
        String kernel = cfg.getString("core-info.kernel", "LeafMC (Paper Fork)");
        String version = cfg.getString("core-info.version", "1.21.11 (Java 21)");
        String perf = cfg.getString("core-info.performance", "Стабильный TPS");
        List<String> rawLines = cfg.getStringList("core-info.notes");

        List<String> formatted = rawLines.stream()
                .map(line -> line
                        .replace("%kernel%", kernel)
                        .replace("%version%", version)
                        .replace("%performance%", perf))
                .toList();

        return createStyledItem(
                Material.BEACON,
                cfg.getString("core-info.title", "<red><bold>Ядро и производительность</bold></red>"),
                formatted,
                false
        );
    }

    private ItemStack buildPluginsCard() {
        FileConfiguration cfg = plugin.getConfig();
        List<String> items = cfg.getStringList("plugins-info.items");
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Активные плагины и модули на сервері:</gray>");
        lore.add("");
        lore.addAll(items);
        lore.add("");
        lore.add("<red>▸ Нажмите, чтобы открыть подробную страницу</red>");

        return createStyledItem(
                Material.ENCHANTED_BOOK,
                cfg.getString("plugins-info.title", "<gradient:#DC2626:#FB7185><bold>Плагины и системы</bold></gradient>"),
                lore,
                true
        );
    }

    private ItemStack buildRulesCard() {
        FileConfiguration cfg = plugin.getConfig();
        List<String> entries = cfg.getStringList("rules-and-commands.entries");
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Основные правила и навигация:</gray>");
        lore.add("");
        lore.addAll(entries);

        return createStyledItem(
                Material.WRITABLE_BOOK,
                cfg.getString("rules-and-commands.title", "<gold><bold>Правила и команды</bold></gold>"),
                lore,
                false
        );
    }

    private ItemStack buildExtendedPluginsCard() {
        List<String> lore = List.of(
                "<gray>Как работают ключевые системы:</gray>",
                "",
                "<red>1.</red> <white>ChaosNull</white> <gray>— группы, механики NULL и интерактивы.</gray>",
                "<red>2.</red> <white>ExecutableItems</white> <gray>— кастомная броня, элитры, булава и тотемы.</gray>",
                "<red>3.</red> <white>Simple Voice Chat</white> <gray>— голосовой чат и группы в игре.</gray>",
                "<red>4.</red> <white>SternalBoard</white> <gray>— актуальный статус сервера и игрока.</gray>"
        );

        return createStyledItem(
                Material.BOOKSHELF,
                "<red><bold>Архитектура плагинов</bold></red>",
                lore,
                false
        );
    }

    private ItemStack buildExtendedCoreCard() {
        FileConfiguration cfg = plugin.getConfig();
        String ip = cfg.getString("server-info.ip", "chaossmpgood.mcsh.gg");
        String kernel = cfg.getString("core-info.kernel", "LeafMC (Paper Fork)");
        String version = cfg.getString("core-info.version", "1.21.11 (Java 21)");

        List<String> lore = List.of(
                "<gray>Технические параметры:</gray>",
                "",
                "<red>•</red> <gray>Адрес:</gray> <white>" + ip + "</white>",
                "<red>•</red> <gray>Ядро:</gray> <white>" + kernel + "</white>",
                "<red>•</red> <gray>Версия:</gray> <white>" + version + "</white>",
                "<red>•</red> <gray>Клиент:</gray> <white>Рекомендуется 1.21.11 + Voice Chat</white>"
        );

        return createStyledItem(
                Material.REDSTONE_LAMP,
                "<red><bold>Технические параметры</bold></red>",
                lore,
                false
        );
    }

    private ItemStack buildExtendedRulesCard() {
        List<String> lore = List.of(
                "<gray>Памятка перед выходом в мир:</gray>",
                "",
                "<red>•</red> <gray>Повторное открытие панели:</gray> <white>/welcomemenu</white>",
                "<red>•</red> <gray>Голосовой чат:</gray> <white>проверьте микрофон на клавише V</white>",
                "<red>•</red> <gray>Честная игра без читов и сторонніх преимуществ.</gray>"
        );

        return createStyledItem(
                Material.SHIELD,
                "<dark_red><bold>Кодекс выживания</bold></dark_red>",
                lore,
                false
        );
    }

    private ItemStack buildConfirmButton() {
        FileConfiguration cfg = plugin.getConfig();
        return createStyledItem(
                Material.REDSTONE_BLOCK,
                cfg.getString("confirm-button.title", "<gradient:#EF4444:#F97316><bold>✔ Понятно, начать игру!</bold></gradient>"),
                cfg.getStringList("confirm-button.lore"),
                true
        );
    }

    private ItemStack buildNextPageButton() {
        return createStyledItem(
                Material.SPECTRAL_ARROW,
                "<red><bold>Следующая страница ➔</bold></red>",
                List.of("<gray>Перейти к подробному справочнику (2/2)</gray>"),
                false
        );
    }

    private ItemStack buildPrevPageButton() {
        return createStyledItem(
                Material.ARROW,
                "<red><bold>⬅ Предыдущая страница</bold></red>",
                List.of("<gray>Вернуться на главную панель (1/2)</gray>"),
                false
        );
    }

    private ItemStack createStyledItem(Material material, String name, List<String> loreLines, boolean glint) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(mm.deserialize(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                meta.lore(loreLines.stream().map(mm::deserialize).toList());
            }
            meta.setEnchantmentGlintOverride(glint);
            meta.addItemFlags(
                    ItemFlag.HIDE_ATTRIBUTES,
                    ItemFlag.HIDE_ADDITIONAL_TOOLTIP,
                    ItemFlag.HIDE_ENCHANTS
            );
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Component viewTitle = event.getView().title();
        boolean isP1 = viewTitle.equals(page1Title);
        boolean isP2 = viewTitle.equals(page2Title);
        if (!isP1 && !isP2) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return;
        }

        if (isP1 && slot == SLOT_NEXT_PAGE) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.25f);
            openPageTwo(player);
            return;
        }

        if (isP2 && slot == SLOT_PREV_PAGE) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 0.95f);
            openPageOne(player);
            return;
        }

        if (slot == SLOT_CONFIRM) {
            markWelcomed(player.getUniqueId());
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.75f, 1.35f);
            player.sendMessage(mm.deserialize(chatPrefix + welcomeClosedMessage));
            return;
        }

        if (isP1 && slot == SLOT_PLUGINS_INFO) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.1f);
            openPageTwo(player);
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда /welcomemenu доступна только игрокам.");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload") && (player.isOp() || player.hasPermission("chaoswelcome.admin"))) {
            reloadAll();
            player.sendMessage(mm.deserialize(chatPrefix + "<red>Конфигурация и приветственная панель перезагружены.</red>"));
            return true;
        }

        openPageOne(player);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.2f);
        player.sendMessage(mm.deserialize(chatPrefix + reopenMessage));
        return true;
    }

    private final class PanelBuilder {
        private final Inventory inventory;

        PanelBuilder(int size, Component title) {
            this.inventory = Bukkit.createInventory(null, size, title);
        }

        PanelBuilder fillAll(Material material, String label) {
            ItemStack filler = createStyledItem(material, label, List.of(), false);
            for (int i = 0; i < inventory.getSize(); i++) {
                inventory.setItem(i, filler);
            }
            return this;
        }

        PanelBuilder applyDecorativeFrame(Material primaryPane, Material secondaryPane, Material cornerAccent) {
            int size = inventory.getSize();
            int rows = size / 9;

            for (int row = 0; row < rows; row++) {
                for (int col = 0; col < 9; col++) {
                    boolean isTopOrBottom = (row == 0 || row == rows - 1);
                    boolean isLeftOrRight = (col == 0 || col == 8);
                    if (!isTopOrBottom && !isLeftOrRight) {
                        continue;
                    }

                    int slot = row * 9 + col;
                    boolean isCorner = isTopOrBottom && isLeftOrRight;
                    if (isCorner) {
                        inventory.setItem(slot, createStyledItem(cornerAccent, "<red>✦", List.of(), true));
                    } else if ((row + col) % 2 == 0) {
                        inventory.setItem(slot, createStyledItem(primaryPane, "<dark_red>▪", List.of(), false));
                    } else {
                        inventory.setItem(slot, createStyledItem(secondaryPane, "<red>▪", List.of(), false));
                    }
                }
            }
            return this;
        }

        PanelBuilder setHeaderBanner(int slot, ItemStack item) {
            if (slot >= 0 && slot < inventory.getSize()) {
                inventory.setItem(slot, item);
            }
            return this;
        }

        PanelBuilder setSlot(int slot, ItemStack item) {
            if (slot >= 0 && slot < inventory.getSize()) {
                inventory.setItem(slot, item);
            }
            return this;
        }

        Inventory build() {
            return inventory;
        }
    }
}
