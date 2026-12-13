package net.altarsmp.legendaries.roles.commands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.RoleManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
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
import org.bukkit.persistence.PersistentDataType;

public final class StandaloneCommands {
   private StandaloneCommands() {
   }

   private static void red(CommandSender s, String m) {
      s.sendMessage(Component.text(m).color(NamedTextColor.RED));
   }

   private static void green(CommandSender s, String m) {
      s.sendMessage(Component.text(m).color(NamedTextColor.GREEN));
   }

   private static List<String> filter(String[] options, String prefix) {
      List<String> out = new ArrayList();

      for(String o : Arrays.asList(options)) {
         if (o.startsWith(prefix.toLowerCase())) {
            out.add(o);
         }
      }

      return out;
   }

   private static boolean opOrConsole(CommandSender s) {
      return s.isOp() || s instanceof ConsoleCommandSender;
   }

   private static Team parseTeam(String raw) {
      Team var10000;
      switch (raw.toLowerCase()) {
         case "human":
            var10000 = new Team("Human", PlayerRole.HUMAN, PlayerRole.TRUE_HUMAN, "Human");
            break;
         case "vampire":
            var10000 = new Team("Vampire", PlayerRole.TEMP_VAMPIRE, PlayerRole.TRUE_VAMPIRE, "Vampire");
            break;
         case "palerot":
         case "pale":
            var10000 = new Team("PaleRot", PlayerRole.TEMP_PALE, PlayerRole.TRUE_PALE, "Pale Rot");
            break;
         default:
            var10000 = null;
      }

      return var10000;
   }

   public static class ReloadRoleConfigCommand implements CommandExecutor {
      private final AltarRolesModule plugin;

      public ReloadRoleConfigCommand(AltarRolesModule plugin) {
         this.plugin = plugin;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!sender.hasPermission("altarroles.admin")) {
            StandaloneCommands.red(sender, "You don't have permission to use this command!");
            return true;
         } else {
            this.plugin.reloadConfig();
            AltarRolesModule.getEffectRegistry().reload();
            this.plugin.getTeamManager().refreshTeamAppearances();
            StandaloneCommands.green(sender, "AltarRoles config reloaded.");
            return true;
         }
      }
   }

   public static class SetPostRotRevealCommand implements CommandExecutor, TabCompleter {
      private final RoleManager roleManager;

      public SetPostRotRevealCommand(RoleManager roleManager) {
         this.roleManager = roleManager;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!StandaloneCommands.opOrConsole(sender)) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "You don't have permission to use this command!");
            return true;
         } else if (args.length != 1) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /setpostrotreveal <true|false>");
            return true;
         } else if (!args[0].equalsIgnoreCase("true") && !args[0].equalsIgnoreCase("false")) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "Invalid value! Use 'true' or 'false'");
            return true;
         } else {
            boolean old = AltarRolesModule.isPostRotReveal();
            boolean now = Boolean.parseBoolean(args[0]);
            AltarRolesModule.setPostRotReveal(now);
            this.roleManager.savePostRotReveal(now);
            sender.sendMessage(String.valueOf(ChatColor.GREEN) + "Post rot reveal changed from " + old + " to " + now);
            return true;
         }
      }

      public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
         return (List<String>)(args.length == 1 ? StandaloneCommands.filter(new String[]{"true", "false"}, args[0]) : new ArrayList());
      }
   }

   public static class SetAbilityStrengthCommand implements CommandExecutor, TabCompleter {
      private final RoleManager roleManager;

      public SetAbilityStrengthCommand(RoleManager roleManager) {
         this.roleManager = roleManager;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!StandaloneCommands.opOrConsole(sender)) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "You don't have permission to use this command!");
            return true;
         } else if (args.length != 1) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /setabilitystrength <strength>");
            sender.sendMessage(String.valueOf(ChatColor.RED) + "Strength should be a number 1-2");
            return true;
         } else {
            try {
               int strength = Integer.parseInt(args[0]);
               if (strength < 0) {
                  sender.sendMessage(String.valueOf(ChatColor.RED) + "Strength must be a positive number.");
                  return true;
               }

               if (strength > 2) {
                  strength = 2;
               }

               AltarRolesModule.setAbilityStrength(strength);
               this.roleManager.saveAbilityStrength(strength);
               String var10001 = String.valueOf(ChatColor.GREEN);
               sender.sendMessage(var10001 + "Ability strength set to " + strength);
            } catch (NumberFormatException var6) {
               sender.sendMessage(String.valueOf(ChatColor.RED) + "Invalid number");
            }

            return true;
         }
      }

      public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
         return (List<String>)(args.length == 1 ? StandaloneCommands.filter(new String[]{"1", "2"}, args[0]) : new ArrayList());
      }
   }

   public static class ListRolesCommand implements CommandExecutor {
      private final RoleManager roleManager;

      public ListRolesCommand(RoleManager roleManager) {
         this.roleManager = roleManager;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!sender.isOp()) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "You don't have permission to use this command!");
            return true;
         } else {
            Map<UUID, PlayerRole> all = this.roleManager.getAllRoles();
            if (all.isEmpty()) {
               sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "No players have assigned roles (all are HUMAN).");
               return true;
            } else {
               String var10001 = String.valueOf(ChatColor.GOLD);
               sender.sendMessage(var10001 + "Ability Strength: " + AltarRolesModule.getAbilityStrength());
               var10001 = String.valueOf(ChatColor.GOLD);
               sender.sendMessage(var10001 + "Is post rot revealed?: " + AltarRolesModule.isPostRotReveal());
               sender.sendMessage(String.valueOf(ChatColor.GOLD) + "Roles:");

               for(Map.Entry<UUID, PlayerRole> e : all.entrySet()) {
                  OfflinePlayer off = Bukkit.getOfflinePlayer((UUID)e.getKey());
                  String name = off.getName() != null ? off.getName() : ((UUID)e.getKey()).toString();
                  sender.sendMessage(name + String.valueOf(this.color((PlayerRole)e.getValue())) + ": " + ((PlayerRole)e.getValue()).name());
                  if (off.getPersistentDataContainer().has(new NamespacedKey("altarroles", "hidden_rot"), PersistentDataType.BOOLEAN)) {
                     sender.sendMessage(String.valueOf(ChatColor.GRAY) + "+Hidden Rot");
                  }
               }

               return true;
            }
         }
      }

      private ChatColor color(PlayerRole role) {
         ChatColor var10000;
         switch (role) {
            case TEMP_VAMPIRE:
            case TRUE_VAMPIRE:
               var10000 = ChatColor.RED;
               break;
            case TEMP_PALE:
            case TRUE_PALE:
               var10000 = ChatColor.GOLD;
               break;
            case TRUE_HUMAN:
               var10000 = ChatColor.GRAY;
               break;
            default:
               var10000 = ChatColor.WHITE;
         }

         return var10000;
      }
   }

   private static record Team(String configKey, PlayerRole temp, PlayerRole real, String display) {
   }

   public static class RevealTeamCommand implements CommandExecutor, TabCompleter {
      private final AltarRolesModule plugin;

      public RevealTeamCommand(AltarRolesModule plugin) {
         this.plugin = plugin;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!sender.hasPermission("altarsmp.admin")) {
            StandaloneCommands.red(sender, "You don't have permission to use this command!");
            return true;
         } else if (args.length != 1) {
            StandaloneCommands.red(sender, "Usage: /revealteam <human|vampire|palerot>");
            return true;
         } else {
            Team team = StandaloneCommands.parseTeam(args[0]);
            if (team == null) {
               StandaloneCommands.red(sender, "Unknown team. Use: human, vampire, or palerot");
               return true;
            } else {
               this.plugin.getConfig().set(team.configKey() + ".Revealed", true);
               this.plugin.saveConfig();
               this.plugin.getTeamManager().refreshTeamAppearances();
               this.plugin.getTeamManager().applyRevealForRole(team.temp());
               this.plugin.getTeamManager().applyRevealForRole(team.real());
               String prefix = this.plugin.getConfig().getString(team.configKey() + ".TruePrefix", this.plugin.getConfig().getString(team.configKey() + ".Prefix", ""));
               Bukkit.broadcast(LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + team.display() + " &rhas been revealed!"));
               StandaloneCommands.green(sender, "Revealed team: " + team.display());
               Logger var10000 = this.plugin.getLogger();
               String var10001 = team.display();
               var10000.info("Team " + var10001 + " revealed by " + sender.getName());
               return true;
            }
         }
      }

      public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
         return (List<String>)(args.length == 1 ? StandaloneCommands.filter(new String[]{"human", "vampire", "palerot"}, args[0]) : new ArrayList());
      }
   }

   public static class UnrevealTeamCommand implements CommandExecutor, TabCompleter {
      private final AltarRolesModule plugin;

      public UnrevealTeamCommand(AltarRolesModule plugin) {
         this.plugin = plugin;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!sender.hasPermission("altarroles.admin")) {
            StandaloneCommands.red(sender, "You don't have permission to use this command!");
            return true;
         } else if (args.length != 1) {
            StandaloneCommands.red(sender, "Usage: /unrevealteam <human|vampire|palerot>");
            return true;
         } else {
            Team team = StandaloneCommands.parseTeam(args[0]);
            if (team == null) {
               StandaloneCommands.red(sender, "Unknown team. Use: human, vampire, or palerot");
               return true;
            } else {
               this.plugin.getConfig().set(team.configKey() + ".Revealed", false);
               this.plugin.saveConfig();
               this.plugin.getTeamManager().removeRevealForRole(team.temp());
               Bukkit.broadcast(Component.text(team.display() + " has been unrevealed.").color(NamedTextColor.GRAY));
               StandaloneCommands.green(sender, "Unrevealed team: " + team.display());
               Logger var10000 = this.plugin.getLogger();
               String var10001 = team.display();
               var10000.info("Team " + var10001 + " unrevealed by " + sender.getName());
               return true;
            }
         }
      }

      public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
         return (List<String>)(args.length == 1 ? StandaloneCommands.filter(new String[]{"human", "vampire", "palerot"}, args[0]) : new ArrayList());
      }
   }

   public static class SetUnconvertibleCommand implements CommandExecutor, TabCompleter {
      private final RoleManager roleManager;

      public SetUnconvertibleCommand(RoleManager roleManager) {
         this.roleManager = roleManager;
      }

      public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
         if (!sender.hasPermission("altarroles.admin")) {
            StandaloneCommands.red(sender, "You don't have permission to use this command!");
            return true;
         } else if (args.length != 2) {
            StandaloneCommands.red(sender, "Usage: /setunconvertible <player> <true|false>");
            return true;
         } else {
            String v = args[1].toLowerCase();
            if (!v.equals("true") && !v.equals("false")) {
               StandaloneCommands.red(sender, "Value must be true or false.");
               return true;
            } else {
               boolean value = v.equals("true");

               OfflinePlayer target;
               try {
                  target = Bukkit.getOfflinePlayer(UUID.fromString(args[0]));
               } catch (IllegalArgumentException var9) {
                  target = Bukkit.getOfflinePlayer(args[0]);
               }

               if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
                  this.roleManager.setUnconvertible(target.getUniqueId(), value);
                  Component state = value ? Component.text("unconvertible").color(NamedTextColor.RED) : Component.text("convertible").color(NamedTextColor.YELLOW);
                  sender.sendMessage(((TextComponent)((TextComponent)Component.text(target.getName() + " is now ").color(NamedTextColor.GREEN)).append(state)).append(Component.text(".").color(NamedTextColor.GREEN)));
                  return true;
               } else {
                  StandaloneCommands.red(sender, "Player not found.");
                  return true;
               }
            }
         }
      }

      public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
         List<String> out = new ArrayList();
         if (args.length == 1) {
            for(Player p : Bukkit.getOnlinePlayers()) {
               if (p.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                  out.add(p.getName());
               }
            }
         } else if (args.length == 2) {
            return StandaloneCommands.filter(new String[]{"true", "false"}, args[1]);
         }

         return out;
      }
   }
}
