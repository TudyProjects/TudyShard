package com.tudysmp.tudyshard.gui;

import com.tudysmp.tudyshard.service.MessageService;
import com.tudysmp.tudyshard.service.ShardService;
import com.tudysmp.tudyshard.service.SoundService;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ShardShopGuiService {

    public record ShopItem(
            String id,
            int slot,
            Material material,
            int amount,
            long price,
            String nameRaw,
            List<String> loreRaw,
            Map<Enchantment, Integer> enchantments
    ) {}

    public static final class ShopHolder implements InventoryHolder {
        private final Map<Integer, ShopItem> slotItems = new HashMap<>();
        private Inventory inventory;

        public Map<Integer, ShopItem> slotItems() {
            return slotItems;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final JavaPlugin plugin;
    private final ShardService shardService;
    private final MessageService messageService;
    private final SoundService soundService;
    private final Path shopPath;

    private volatile List<ShopItem> shopItems = List.of();

    public ShardShopGuiService(
            JavaPlugin plugin,
            ShardService shardService,
            MessageService messageService,
            SoundService soundService
    ) {
        this.plugin = plugin;
        this.shardService = shardService;
        this.messageService = messageService;
        this.soundService = soundService;
        this.shopPath = plugin.getDataPath().resolve("shop.yml");
        reloadShop();
    }

    public void reloadShop() {
        if (!Files.isRegularFile(shopPath)) {
            plugin.saveResource("shop.yml", false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(shopPath.toFile());
        ConfigurationSection section = yaml.getConfigurationSection("items");
        List<ShopItem> loaded = new ArrayList<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection itemSec = section.getConfigurationSection(key);
                if (itemSec == null) {
                    continue;
                }
                Material mat = Material.matchMaterial(itemSec.getString("material", "STONE"));
                if (mat == null || mat.isAir()) {
                    continue;
                }
                int slot = itemSec.getInt("slot", -1);
                int amount = Math.max(1, itemSec.getInt("amount", 1));
                long price = Math.max(1L, itemSec.getLong("price", 10L));
                String name = itemSec.getString("name", "<white>" + key + "</white>");
                List<String> lore = itemSec.getStringList("lore");

                Map<Enchantment, Integer> enchants = new LinkedHashMap<>();
                for (String rawEnch : itemSec.getStringList("enchantments")) {
                    String[] parts = rawEnch.split(":");
                    if (parts.length == 2) {
                        Enchantment ench = resolveEnchantment(parts[0].trim());
                        try {
                            int lvl = Integer.parseInt(parts[1].trim());
                            if (ench != null && lvl > 0) {
                                enchants.put(ench, lvl);
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                loaded.add(new ShopItem(key, slot, mat, amount, price, name, lore, enchants));
            }
        }
        this.shopItems = List.copyOf(loaded);
    }

    public void openShop(Player player) {
        FileConfiguration cfg = plugin.getConfig();
        int size = Math.max(27, Math.min(54, ((cfg.getInt("shop.size", 54) + 8) / 9) * 9));
        Component title = messageService.parse(cfg.getString("shop.title", "<dark_gray>Shard Market</dark_gray>"));

        ShopHolder holder = new ShopHolder();
        Inventory inv = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inv);

        // Bottom bar filler
        ItemStack filler = createFiller(cfg.getString("shop.filler-material", "GRAY_STAINED_GLASS_PANE"));
        int bottomStart = size - 9;
        for (int s = bottomStart; s < size; s++) {
            inv.setItem(s, filler);
        }

        // Shop items
        String priceFormat = cfg.getString("shop.price-lore-format", "<gray>Fiyat: <aqua><price> Shard</aqua></gray>");
        String buyHint = cfg.getString("shop.click-to-buy-lore", "<green>▸ Satın almak için tıkla</green>");
        for (ShopItem item : shopItems) {
            if (item.slot() < 0 || item.slot() >= bottomStart) {
                continue;
            }
            inv.setItem(item.slot(), buildDisplayStack(item, priceFormat, buyHint));
            holder.slotItems().put(item.slot(), item);
        }

        // Info shard icon in bottom center
        int infoSlot = Math.max(bottomStart, Math.min(size - 1, cfg.getInt("shop.info-slot", size - 5)));
        long balance = shardService.getShards(player.getUniqueId());
        Material infoMat = resolveMaterial(cfg.getString("shop.info-material", "AMETHYST_SHARD"), Material.AMETHYST_SHARD);
        ItemStack infoStack = new ItemStack(infoMat);
        ItemMeta infoMeta = infoStack.getItemMeta();
        if (infoMeta != null) {
            infoMeta.displayName(messageService.parse(cfg.getString("shop.info-name", "<aqua>Shard Market</aqua>"))
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            for (String line : cfg.getStringList("shop.info-lore")) {
                lore.add(messageService.parse(line, Placeholder.unparsed("shards", ShardService.formatShards(balance)))
                        .decoration(TextDecoration.ITALIC, false));
            }
            infoMeta.lore(lore);
            infoMeta.addItemFlags(ItemFlag.values());
            infoStack.setItemMeta(infoMeta);
        }
        inv.setItem(infoSlot, infoStack);

        player.openInventory(inv);
        soundService.play(player, "gui-open");
    }

    @SuppressWarnings("UnstableApiUsage")
    public void openConfirmDialog(Player player, ShopItem item) {
        ItemStack preview = buildRewardStack(item);

        ActionButton yesBtn = ActionButton.builder(Component.text("Evet", NamedTextColor.GREEN))
                .width(140)
                .action(DialogAction.customClick((view, aud) -> {
                    if (aud instanceof Player p) {
                        p.getScheduler().run(plugin, t -> {
                            p.closeDialog();
                            handlePurchase(p, item);
                        }, null);
                    }
                }, ClickCallback.Options.builder().uses(1).build()))
                .build();

        ActionButton noBtn = ActionButton.builder(Component.text("Hayır", NamedTextColor.RED))
                .width(140)
                .action(DialogAction.customClick((view, aud) -> {
                    if (aud instanceof Player p) {
                        p.getScheduler().run(plugin, t -> {
                            p.closeDialog();
                            openShop(p);
                        }, null);
                    }
                }, ClickCallback.Options.builder().uses(1).build()))
                .build();

        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text("ꜱᴀᴛɪɴ ᴀʟᴍᴀʏɪ ᴏɴᴀʏʟᴀ", NamedTextColor.WHITE))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(List.of(
                                DialogBody.item(preview)
                                        .description(DialogBody.plainMessage(
                                                Component.text(ShardService.formatShards(item.price()) + " Shard", NamedTextColor.AQUA)
                                        ))
                                        .showTooltip(true)
                                        .showDecorations(true)
                                        .build()
                        ))
                        .build())
                .type(DialogType.confirmation(yesBtn, noBtn))
        );
        player.showDialog(dialog);
    }

    public void handlePurchase(Player player, ShopItem item) {
        if (!shardService.trySpend(player.getUniqueId(), player.getName(), item.price())) {
            messageService.send(player, "not-enough-shards", Placeholder.unparsed("price", String.valueOf(item.price())));
            soundService.play(player, "error");
            return;
        }

        ItemStack reward = buildRewardStack(item);
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(reward);
        for (ItemStack drop : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }

        String plainName = PLAIN.serialize(messageService.parse(item.nameRaw()));
        messageService.send(
                player,
                "shop-purchased",
                Placeholder.unparsed("item", plainName),
                Placeholder.unparsed("price", String.valueOf(item.price()))
        );
        soundService.play(player, "purchase-success");
        openShop(player);
    }

    private ItemStack buildDisplayStack(ShopItem item, String priceFormat, String buyHint) {
        ItemStack stack = buildRewardStack(item);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            List<Component> lore = meta.hasLore() && meta.lore() != null
                    ? new ArrayList<>(meta.lore())
                    : new ArrayList<>();
            if (!lore.isEmpty()) {
                lore.add(Component.empty());
            }
            lore.add(messageService.parse(priceFormat, Placeholder.unparsed("price", String.valueOf(item.price())))
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(messageService.parse(buyHint).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildRewardStack(ShopItem item) {
        ItemStack stack = new ItemStack(item.material(), item.amount());
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(messageService.parse(item.nameRaw()).decoration(TextDecoration.ITALIC, false));
            if (item.loreRaw() != null && !item.loreRaw().isEmpty()) {
                List<Component> lore = new ArrayList<>();
                for (String line : item.loreRaw()) {
                    lore.add(messageService.parse(line).decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(lore);
            }
            for (Map.Entry<Enchantment, Integer> entry : item.enchantments().entrySet()) {
                meta.addEnchant(entry.getKey(), entry.getValue(), true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack createFiller(String name) {
        ItemStack stack = new ItemStack(resolveMaterial(name, Material.GRAY_STAINED_GLASS_PANE));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            meta.addItemFlags(ItemFlag.values());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Material resolveMaterial(String raw, Material fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        Material mat = Material.matchMaterial(raw.trim());
        return mat != null ? mat : fallback;
    }

    private Enchantment resolveEnchantment(String name) {
        return Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name.toLowerCase(Locale.ROOT)));
    }
}
