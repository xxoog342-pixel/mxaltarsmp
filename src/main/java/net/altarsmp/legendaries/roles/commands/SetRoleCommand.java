package net.altarsmp.legendaries.roles.commands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.RoleManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public class SetRoleCommand implements CommandExecutor, TabCompleter {
   private final AltarRolesModule plugin;
   private final RoleManager roleManager;

   public SetRoleCommand(AltarRolesModule plugin, RoleManager roleManager) {
      this.plugin = plugin;
      this.roleManager = roleManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.isOp() && !(sender instanceof ConsoleCommandSender)) {
         sender.sendMessage(String.valueOf(ChatColor.RED) + "You don't have permission to use this command!");
         return true;
      } else if (args.length < 2) {
         this.sendUsage(sender);
         return true;
      } else {
         boolean respectUnconvertible = false;

         for(String a : args) {
            if (a.equalsIgnoreCase("--respect_unconvertible")) {
               respectUnconvertible = true;
            }
         }

         String target = args[0];
         String roleStr = args[1].toUpperCase();
         if (!target.equalsIgnoreCase("@a") && !target.equalsIgnoreCase("*")) {
            if (roleStr.equalsIgnoreCase("HIDDENROT")) {
               if (args.length != 3 || !args[2].equalsIgnoreCase("add") && !args[2].equalsIgnoreCase("remove")) {
                  sender.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /setrole <player> hiddenrot <add|remove>");
                  return true;
               }

               handleHiddenRot(sender, target, args[2].equalsIgnoreCase("add"));
            } else {
               Player online = Bukkit.getPlayer(target);
               if (respectUnconvertible && online != null) {
                  if (AltarRolesModule.getInstance().getRoleManager().isUnconvertible(online)) {
                     return true;
                  }

                  this.handleSetRoleCommand(sender, target, roleStr);
               } else {
                  this.handleSetRoleCommand(sender, target, roleStr);
               }
            }

            return true;
         } else {
            if (roleStr.equalsIgnoreCase("HIDDENROT")) {
               if (args.length != 3 || !args[2].equalsIgnoreCase("add") && !args[2].equalsIgnoreCase("remove")) {
                  sender.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /setrole <player> hiddenrot <add|remove>");
                  return true;
               }

               String var10001 = String.valueOf(ChatColor.RED);
               sender.sendMessage(var10001 + args[2] + "ing hiddenrot for all online players");

               for(Player p : Bukkit.getOnlinePlayers()) {
                  handleHiddenRot(sender, p.getName(), args[2].equalsIgnoreCase("add"));
               }
            } else {
               try {
                  PlayerRole role = PlayerRole.valueOf(roleStr);
                  this.roleManager.processAllOfflineAndOnlinePlayers(role);
                  String var17 = String.valueOf(ChatColor.GREEN);
                  sender.sendMessage(var17 + "Set " + role.name() + " for all players online and offline (if they are in the config)");
               } catch (IllegalArgumentException var10) {
                  sender.sendMessage(String.valueOf(ChatColor.RED) + "Invalid role or action! Valid roles: TEMP_VAMPIRE, TRUE_VAMPIRE, TEMP_PALE, TRUE_PALE, HUMAN, TRUE_HUMAN");
                  sender.sendMessage(String.valueOf(ChatColor.RED) + "Or use: HIDDENROT <add|remove>");
                  return true;
               }
            }

            return true;
         }
      }
   }

   private boolean handleSetRoleCommand(CommandSender sender, String playerName, String roleStr) {
      PlayerRole role;
      try {
         role = PlayerRole.valueOf(roleStr);
      } catch (IllegalArgumentException var8) {
         sender.sendMessage(String.valueOf(ChatColor.RED) + "Invalid role or action! Valid roles: TEMP_VAMPIRE, TRUE_VAMPIRE, TEMP_PALE, TRUE_PALE, HUMAN");
         sender.sendMessage(String.valueOf(ChatColor.RED) + "Or use: HIDDENROT <add|remove>");
         return true;
      }

      OfflinePlayer target;
      try {
         UUID uuid = UUID.fromString(playerName);
         target = Bukkit.getOfflinePlayer(uuid);
      } catch (IllegalArgumentException var7) {
         target = Bukkit.getOfflinePlayer(playerName);
      }

      if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
         if (target.isOnline()) {
            this.roleManager.setPlayerRole(target, role);
         } else {
            this.roleManager.setOfflinePlayerRole(target, role);
         }

         String var10001 = String.valueOf(ChatColor.GREEN);
         sender.sendMessage(var10001 + "Set " + target.getName() + "'s role to " + role.name());
         return true;
      } else {
         sender.sendMessage(String.valueOf(ChatColor.RED) + "Player not found");
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.isOp() && !(sender instanceof ConsoleCommandSender)) {
         return new ArrayList();
      } else {
         List<String> out = new ArrayList();
         if (args.length == 1) {
            String prefix = args[0].toLowerCase();

            for(Player p : Bukkit.getOnlinePlayers()) {
               if (p.getName().toLowerCase().startsWith(prefix)) {
                  out.add(p.getName());
               }
            }

            out.add("@a");
         } else if (args.length == 2) {
            String prefix = args[1].toLowerCase();

            for(String o : Arrays.asList("TEMP_VAMPIRE", "TRUE_VAMPIRE", "TEMP_PALE", "TRUE_PALE", "TRUE_HUMAN", "HUMAN", "hiddenrot")) {
               if (o.toLowerCase().startsWith(prefix)) {
                  out.add(o);
               }
            }
         } else if (args.length == 3 && args[1].equalsIgnoreCase("hiddenrot")) {
            String prefix = args[2].toLowerCase();

            for(String o : Arrays.asList("add", "remove")) {
               if (o.startsWith(prefix)) {
                  out.add(o);
               }
            }
         }

         return out;
      }
   }

   public static boolean handleHiddenRot(CommandSender sender, String playerName, boolean add) {
      Player target = Bukkit.getPlayer(playerName);
      if (target == null) {
         if (sender != null) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "Player must be online to modify hidden rot status!");
         }

         return true;
      } else {
         PersistentDataContainer pdc = target.getPersistentDataContainer();
         NamespacedKey key = new NamespacedKey("altarroles", "hidden_rot");
         if (add) {
            pdc.set(key, PersistentDataType.BOOLEAN, true);
            if (sender != null) {
               String var10001 = String.valueOf(ChatColor.GREEN);
               sender.sendMessage(var10001 + "Added hidden rot to " + target.getName());
            }
         } else {
            pdc.remove(key);
            if (sender != null) {
               String var6 = String.valueOf(ChatColor.GREEN);
               sender.sendMessage(var6 + "Removed hidden rot from " + target.getName());
            }
         }

         return true;
      }
   }

   private void sendUsage(CommandSender sender) {
      sender.sendMessage(String.valueOf(ChatColor.RED) + "Usage:");
      sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "/setrole <player> <role>");
      sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "Roles: TEMP_VAMPIRE, TRUE_VAMPIRE, TEMP_PALE, TRUE_PALE, HUMAN, TRUE_HUMAN");
      sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "/setrole <player> hiddenrot <add|remove>");
   }
}
