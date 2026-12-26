package com.harrisonaltt.customlobby;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public final class LobbyEditor implements Listener {
    private final JavaPlugin plugin;
    private final Map<UUID, String> prompts = new HashMap<>();
    private static final String TITLE = ChatColor.DARK_AQUA + "Lobby Settings Editor";

    public LobbyEditor(JavaPlugin plugin) { this.plugin = plugin; }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);
        FileConfiguration c = plugin.getConfig();
        inv.setItem(10, item(c.getBoolean("general.scoreboard.enabled", true) ? Material.LIME_DYE : Material.GRAY_DYE,
                "&bSidebar scoreboard", "&7Status: " + state(c.getBoolean("general.scoreboard.enabled", true)), "&eClick to toggle"));
        inv.setItem(11, item(c.getBoolean("general.tablist.enabled", true) ? Material.LIME_DYE : Material.GRAY_DYE,
                "&bTablist header/footer", "&7Status: " + state(c.getBoolean("general.tablist.enabled", true)), "&eClick to toggle"));
        inv.setItem(12, item(c.getBoolean("general.protect-worlds", true) ? Material.SHIELD : Material.IRON_SWORD,
                "&bLobby protection", "&7Status: " + state(c.getBoolean("general.protect-worlds", true)), "&eClick to toggle"));
        inv.setItem(13, item(c.getBoolean("general.teleport-on-join", true) ? Material.ENDER_PEARL : Material.FEATHER,
                "&bTeleport on join", "&7Status: " + state(c.getBoolean("general.teleport-on-join", true)), "&eClick to toggle"));
        inv.setItem(14, item(Material.NAME_TAG, "&bEdit sidebar title", "&7Current: " + c.getString("general.scoreboard.title", "&bLobby"), "&eClick, then type in chat"));
        inv.setItem(15, item(Material.WRITABLE_BOOK, "&bEdit sidebar line", "&7Choose a line with /cl line <number> <text>", "&eLines are numbered from 1"));
        inv.setItem(16, item(Material.OAK_SIGN, "&bSet lobby spawn", "&7Use /spawn set while standing at spawn"));
        inv.setItem(22, item(Material.BARRIER, "&cClose editor"));
        player.openInventory(inv);
    }

    private String state(boolean enabled) { return enabled ? "&aEnabled" : "&cDisabled"; }
    private ItemStack item(Material type, String name, String... lore) {
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(color(name));
        meta.setLore(Arrays.stream(lore).map(this::color).toList());
        stack.setItemMeta(meta);
        return stack;
    }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }

    @EventHandler public void click(InventoryClickEvent event) {
        if (!TITLE.equals(event.getView().getTitle())) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() == null
                || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        FileConfiguration c = plugin.getConfig();
        switch (slot) {
            case 10 -> c.set("general.scoreboard.enabled", !c.getBoolean("general.scoreboard.enabled", true));
            case 11 -> c.set("general.tablist.enabled", !c.getBoolean("general.tablist.enabled", true));
            case 12 -> c.set("general.protect-worlds", !c.getBoolean("general.protect-worlds", true));
            case 13 -> c.set("general.teleport-on-join", !c.getBoolean("general.teleport-on-join", true));
            case 14 -> {
                prompts.put(player.getUniqueId(), "title");
                player.closeInventory();
                player.sendMessage(color("&eType the new sidebar title in chat. Type cancel to stop."));
                return;
            }
            case 22 -> { player.closeInventory(); return; }
            default -> { return; }
        }
        plugin.saveConfig();
        open(player);
    }

    @EventHandler public void chat(AsyncPlayerChatEvent event) {
        String prompt = prompts.remove(event.getPlayer().getUniqueId());
        if (prompt == null) return;
        event.setCancelled(true);
        String value = event.getMessage();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (value.equalsIgnoreCase("cancel")) {
                event.getPlayer().sendMessage(color("&cEdit cancelled."));
                return;
            }
            plugin.getConfig().set("general.scoreboard.title", value);
            plugin.saveConfig();
            event.getPlayer().sendMessage(color("&aSidebar title saved."));
            open(event.getPlayer());
        });
    }
}
