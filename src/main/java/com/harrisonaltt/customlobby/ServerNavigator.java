package com.harrisonaltt.customlobby;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

public final class ServerNavigator implements Listener {
    private final JavaPlugin plugin;
    private static final String TITLE = ChatColor.DARK_AQUA + "Server Navigator";

    public ServerNavigator(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, "BungeeCord");
    }

    public void open(Player player) {
        List<String> servers = plugin.getConfig().getStringList("navigator.servers");
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);
        int slot = 10;
        for (String server : servers) {
            if (slot > 16) break;
            String path = "navigator.entries." + server + ".";
            Material material;
            try { material = Material.valueOf(plugin.getConfig().getString(path + "material", "COMPASS").toUpperCase()); }
            catch (IllegalArgumentException ex) { material = Material.COMPASS; }
            ItemStack item = new ItemStack(material);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(color(plugin.getConfig().getString(path + "name", "&b" + server)));
            meta.setLore(plugin.getConfig().getStringList(path + "lore").stream().map(ServerNavigator::color).toList());
            item.setItemMeta(meta);
            inv.setItem(slot++, item);
        }
        player.openInventory(inv);
    }

    @EventHandler public void click(InventoryClickEvent event) {
        if (!TITLE.equals(event.getView().getTitle())) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        if (slot < 10 || slot > 16) return;
        List<String> servers = plugin.getConfig().getStringList("navigator.servers");
        int index = slot - 10;
        if (index >= servers.size()) return;
        String server = servers.get(index);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF("Connect");
            out.writeUTF(server);
            player.sendPluginMessage(plugin, "BungeeCord", bytes.toByteArray());
            player.closeInventory();
        } catch (IOException ex) {
            player.sendMessage(color("&cCould not connect to that server."));
            plugin.getLogger().warning("Failed to send BungeeCord connect message: " + ex.getMessage());
        }
    }

    private static String color(String value) { return ChatColor.translateAlternateColorCodes('&', value == null ? "" : value); }
}
