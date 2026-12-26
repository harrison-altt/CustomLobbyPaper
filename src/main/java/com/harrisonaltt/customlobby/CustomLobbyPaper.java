package com.harrisonaltt.customlobby;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

public final class CustomLobbyPaper extends JavaPlugin implements Listener, CommandExecutor {
    private final Set<UUID> vanished = new HashSet<>();
    private final Set<UUID> afk = new HashSet<>();
    private BukkitTask displayTask;
    private LobbyEditor editor;
    private ServerNavigator navigator;

    @Override public void onEnable() {
        saveDefaultConfig();
        for (String name : List.of("lobby","spawn","customlobby","fly","vanish","announce","afk","servers")) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) cmd.setExecutor(this);
        }
        editor = new LobbyEditor(this);
        navigator = new ServerNavigator(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(editor, this);
        Bukkit.getPluginManager().registerEvents(navigator, this);
        displayTask = Bukkit.getScheduler().runTaskTimer(this, this::updateDisplays, 20L, 20L);
        getLogger().info("CustomLobbyPaper enabled.");
    }

    @Override public void onDisable() {
        if (displayTask != null) displayTask.cancel();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            p.setPlayerListHeaderFooter("", "");
            if (vanished.contains(p.getUniqueId())) showPlayerToAll(p);
        }
    }

    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s); }
    private String replace(String s, Player p) {
        return color(s.replace("%player%",p.getName()).replace("%world%",p.getWorld().getName())
            .replace("%online%",String.valueOf(Bukkit.getOnlinePlayers().size()))
            .replace("%max_players%",String.valueOf(Bukkit.getMaxPlayers()))
            .replace("%health%",String.valueOf((int)Math.ceil(p.getHealth())))
            .replace("%level%",String.valueOf(p.getLevel())).replace("%ping%",String.valueOf(p.getPing())));
    }
    private Location getSpawn() {
        if (!getConfig().contains("spawn.world")) return null;
        World w=Bukkit.getWorld(getConfig().getString("spawn.world"));
        if(w==null)return null;
        return new Location(w,getConfig().getDouble("spawn.x"),getConfig().getDouble("spawn.y"),getConfig().getDouble("spawn.z"),
            (float)getConfig().getDouble("spawn.yaw"),(float)getConfig().getDouble("spawn.pitch"));
    }
    private void teleportSpawn(Player p) {
        Location l=getSpawn();
        if(l==null){p.sendMessage(color("&cLobby spawn has not been set."));return;}
        p.teleportAsync(l); p.sendMessage(color("&aTeleported to the lobby."));
    }
    private boolean deny(CommandSender s){s.sendMessage(color("&cYou do not have permission."));return true;}

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name=command.getName().toLowerCase(Locale.ROOT);
        if(name.equals("servers")){
            if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;}
            navigator.open(p);return true;
        }
        if(name.equals("lobby") || (name.equals("spawn") && (args.length==0 || !args[0].equalsIgnoreCase("set")))){
            if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;} teleportSpawn(p);return true;
        }
        if(name.equals("spawn") && args.length>0 && args[0].equalsIgnoreCase("set")){
            if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;}
            if(!sender.hasPermission("customlobby.admin"))return deny(sender);
            Location l=p.getLocation();getConfig().set("spawn.world",l.getWorld().getName());
            getConfig().set("spawn.x",l.getX());getConfig().set("spawn.y",l.getY());getConfig().set("spawn.z",l.getZ());
            getConfig().set("spawn.yaw",l.getYaw());getConfig().set("spawn.pitch",l.getPitch());saveConfig();
            sender.sendMessage(color("&aLobby spawn saved."));return true;
        }
        if(name.equals("customlobby")){
            if(!sender.hasPermission("customlobby.admin"))return deny(sender);
            if(args.length==1 && args[0].equalsIgnoreCase("reload")){reloadConfig();sender.sendMessage(color("&aConfiguration reloaded."));return true;}
            if(args.length==1 && args[0].equalsIgnoreCase("info")){sender.sendMessage(color("&bCustomLobbyPaper &7v"+getDescription().getVersion()+" &8| &7Paper 26.3"));return true;}
            if(args.length==1 && args[0].equalsIgnoreCase("editor")){
                if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;}
                editor.open(p); return true;
            }
            if(args.length>=3 && args[0].equalsIgnoreCase("line")){
                int line;
                try { line=Integer.parseInt(args[1]); } catch(NumberFormatException ex){sender.sendMessage(color("&cLine must be a number."));return true;}
                List<String> lines=new ArrayList<>(getConfig().getStringList("general.scoreboard.lines"));
                if(line<1 || line>lines.size()){sender.sendMessage(color("&cLine must be between 1 and "+lines.size()+"."));return true;}
                lines.set(line-1,String.join(" ",Arrays.copyOfRange(args,2,args.length)));
                getConfig().set("general.scoreboard.lines",lines);saveConfig();
                sender.sendMessage(color("&aSidebar line "+line+" saved."));return true;
            }
            sender.sendMessage(color("&bCommands: &f/cl editor, /cl line <number> <text>, /cl reload, /cl info, /spawn set"));return true;
        }
        if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;}
        if(name.equals("fly")){
            if(!p.hasPermission("customlobby.fly"))return deny(sender);
            boolean on=!p.getAllowFlight();p.setAllowFlight(on);if(!on)p.setFlying(false);
            p.sendMessage(color(on?"&aFlight enabled.":"&cFlight disabled."));return true;
        }
        if(name.equals("vanish")){
            if(!p.hasPermission("customlobby.vanish"))return deny(sender);
            if(vanished.add(p.getUniqueId())){for(Player other:Bukkit.getOnlinePlayers())if(!other.equals(p))other.hidePlayer(this,p);p.sendMessage(color("&aYou are now vanished."));}
            else{vanished.remove(p.getUniqueId());showPlayerToAll(p);p.sendMessage(color("&cYou are visible again."));}return true;
        }
        if(name.equals("announce")){
            if(!p.hasPermission("customlobby.announce"))return deny(sender);
            if(args.length==0){p.sendMessage(color("&cUsage: /announce <message>"));return true;}
            Bukkit.broadcastMessage(color("&8[&bAnnouncement&8] &f"+String.join(" ",args)));return true;
        }
        if(name.equals("afk")){
            if(!p.hasPermission("customlobby.afk"))return deny(sender);
            if(afk.remove(p.getUniqueId()))p.sendMessage(color("&aAFK status cleared."));
            else{afk.add(p.getUniqueId());p.sendMessage(color("&eYou are now marked AFK."));}return true;
        }
        return true;
    }

    private void showPlayerToAll(Player p){for(Player other:Bukkit.getOnlinePlayers())other.showPlayer(this,p);}
    private void updateDisplays(){
        for(Player p:Bukkit.getOnlinePlayers()){
            if(getConfig().getBoolean("general.scoreboard.enabled",true)){
                Scoreboard board=Bukkit.getScoreboardManager().getNewScoreboard();
                Objective objective=board.registerNewObjective("clobby","dummy",color(getConfig().getString("general.scoreboard.title","&bLobby")));
                objective.setDisplaySlot(DisplaySlot.SIDEBAR);
                List<String> lines=getConfig().getStringList("general.scoreboard.lines");int score=lines.size();
                Set<String> used=new HashSet<>();
                for(String line:lines){String value=replace(line,p);if(value.length()>40)value=value.substring(0,40);
                    String unique=value;int suffix=0;while(!used.add(unique))unique=value+"§"+(suffix++%10);
                    objective.getScore(unique).setScore(score--);}
                p.setScoreboard(board);
            }
            if(getConfig().getBoolean("general.tablist.enabled",true)){
                p.setPlayerListHeaderFooter(replace(getConfig().getString("general.tablist.header",""),p).replace("\\n","\n"),
                    replace(getConfig().getString("general.tablist.footer",""),p).replace("\\n","\n"));
            }
        }
    }
    @EventHandler public void onJoin(PlayerJoinEvent e){
        Player p=e.getPlayer();
        if(getConfig().getBoolean("general.teleport-on-join",true)){Location l=getSpawn();if(l!=null)p.teleportAsync(l);}
        for(UUID id:vanished){Player hidden=Bukkit.getPlayer(id);if(hidden!=null&&!hidden.equals(p))p.hidePlayer(this,hidden);}
    }
    @EventHandler public void onQuit(PlayerQuitEvent e){vanished.remove(e.getPlayer().getUniqueId());afk.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void onMove(PlayerMoveEvent e){if(e.getTo()!=null&&(e.getFrom().getBlockX()!=e.getTo().getBlockX()||e.getFrom().getBlockY()!=e.getTo().getBlockY()||e.getFrom().getBlockZ()!=e.getTo().getBlockZ()))afk.remove(e.getPlayer().getUniqueId());}
    private boolean protectedWorld(World w){if(!getConfig().getBoolean("general.protect-worlds",true))return false;List<String> worlds=getConfig().getStringList("protection.worlds");return worlds.isEmpty()||worlds.contains(w.getName());}
    @EventHandler public void onBreak(BlockBreakEvent e){if(protectedWorld(e.getBlock().getWorld())&&!e.getPlayer().hasPermission("customlobby.build"))e.setCancelled(true);}
    @EventHandler public void onPlace(BlockPlaceEvent e){if(protectedWorld(e.getBlock().getWorld())&&!e.getPlayer().hasPermission("customlobby.build"))e.setCancelled(true);}
    @EventHandler public void onDamage(EntityDamageEvent e){if(e.getEntity() instanceof Player p&&protectedWorld(p.getWorld()))e.setCancelled(true);}
    @EventHandler public void onDrop(PlayerDropItemEvent e){if(protectedWorld(e.getPlayer().getWorld()))e.setCancelled(true);}
    @EventHandler public void onPickup(EntityPickupItemEvent e){if(e.getEntity() instanceof Player p&&protectedWorld(p.getWorld()))e.setCancelled(true);}
    @EventHandler public void onFood(FoodLevelChangeEvent e){if(e.getEntity() instanceof Player p&&protectedWorld(p.getWorld()))e.setCancelled(true);}
}