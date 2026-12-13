package net.altarsmp.legendaries.roles.commands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.RoleManager;
import net.altarsmp.legendaries.roles.roles.PlayerRoleClass;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

public class AltarRoleCommand implements CommandExecutor, TabCompleter {
   private final AltarRolesModule plugin;
   private final RoleManager roleManager;
   private static final List<String> SUBCOMMANDS = Arrays.asList("help", "status", "reload", "setrole", "listroles", "setabilitystrength", "setpostrotreveal", "bloodmoon", "eternalnight", "revealteam", "unrevealteam", "setunconvertible");

   public AltarRoleCommand(AltarRolesModule plugin, RoleManager roleManager) {
      this.plugin = plugin;
      this.roleManager = roleManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0) {
         this.showHelp(sender);
         return true;
      } else {
         String sub = args[0].toLowerCase();
         String[] rest = (String[])Arrays.copyOfRange(args, 1, args.length);
         switch (sub) {
            case "help" -> this.showHelp(sender);
            case "status" -> this.doStatus(sender);
            case "reload" -> this.doReload(sender);
            case "setrole" -> this.doSetRole(sender, rest);
            case "listroles" -> this.doListRoles(sender);
            case "setabilitystrength" -> this.doSetAbilityStrength(sender, rest);
            case "setpostrotreveal" -> this.doSetPostRotReveal(sender, rest);
            case "bloodmoon" -> this.doBloodMoon(sender, rest);
            case "eternalnight" -> this.doEternalNight(sender, rest);
            case "revealteam" -> this.doRevealTeam(sender, rest);
            case "unrevealteam" -> this.doUnrevealTeam(sender, rest);
            case "setunconvertible" -> this.doSetUnconvertible(sender, rest);
            default -> sender.sendMessage(String.valueOf(ChatColor.RED) + "Unknown subcommand. Use /altarroles help");
         }

         return true;
      }
   }

   private boolean requirePerm(CommandSender sender) {
      if (!sender.hasPermission("altarroles.admin")) {
         sender.sendMessage(String.valueOf(ChatColor.RED) + "You don't have permission to use this command.");
         return false;
      } else {
         return true;
      }
   }

   private void showHelp(CommandSender s) {
      String var10001 = String.valueOf(ChatColor.GOLD);
      s.sendMessage(var10001 + String.valueOf(ChatColor.BOLD) + "--- AltarRoles Commands ---");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles help" + String.valueOf(ChatColor.GRAY) + " - Show this help");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles status" + String.valueOf(ChatColor.GRAY) + " - Show current plugin status");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles reload" + String.valueOf(ChatColor.GRAY) + " - Reload config, lang, and roles");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles setrole <player|@a> <role>" + String.valueOf(ChatColor.GRAY) + " - Set an online or all online players' role");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles setrole <player> hiddenrot <add|remove>" + String.valueOf(ChatColor.GRAY) + " - Manage hidden rot flag for online players");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles listroles" + String.valueOf(ChatColor.GRAY) + " - List all assigned roles");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles setabilitystrength <1|2>" + String.valueOf(ChatColor.GRAY) + " - Set global ability strength");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles setpostrotreveal <true|false>" + String.valueOf(ChatColor.GRAY) + " - Toggle pale rot reveal flag");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles bloodmoon <start|end|reset>" + String.valueOf(ChatColor.GRAY) + " - Control blood moon event");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles eternalnight <start|end>" + String.valueOf(ChatColor.GRAY) + " - Control eternal night event");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles revealteam <human|vampire|palerot>" + String.valueOf(ChatColor.GRAY) + " - Reveal a team's nametags");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles unrevealteam <human|vampire|palerot>" + String.valueOf(ChatColor.GRAY) + " - Hide a team's nametags");
      var10001 = String.valueOf(ChatColor.YELLOW);
      s.sendMessage(var10001 + "/altarroles setunconvertible <player> <true|false>" + String.valueOf(ChatColor.GRAY) + " - Mark player as unconvertible");
   }

   private void doStatus(CommandSender s) {
      if (this.requirePerm(s)) {
         s.sendMessage(String.valueOf(ChatColor.GOLD) + "AltarRoles Status");
         String var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Use Teams: " + this.flag(this.plugin.getConfig().getBoolean("useTeams", true)));
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Ability Strength: " + AltarRolesModule.getAbilityStrength());
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Post Rot Reveal: " + this.flag(AltarRolesModule.isPostRotReveal()));
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Blood Moon: " + this.flag(AltarRolesModule.modCommunicationManager != null && AltarRolesModule.modCommunicationManager.isBloodMoonActive()));
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Eternal Night: " + this.flag(AltarRolesModule.modCommunicationManager != null && AltarRolesModule.modCommunicationManager.isEternalNightActive()));
         s.sendMessage(String.valueOf(ChatColor.YELLOW) + "Revealed Teams:");
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Human: " + this.flag(this.plugin.getConfig().getBoolean("Human.Revealed", false)));
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Vampire: " + this.flag(this.plugin.getConfig().getBoolean("Vampire.Revealed", false)));
         var10001 = String.valueOf(ChatColor.GRAY);
         s.sendMessage(var10001 + " - Pale Rot: " + this.flag(this.plugin.getConfig().getBoolean("PaleRot.Revealed", false)));
      }
   }

   private String flag(boolean on) {
      return on ? String.valueOf(ChatColor.GREEN) + "ON" : String.valueOf(ChatColor.RED) + "OFF";
   }

   private void doReload(CommandSender s) {
      if (this.requirePerm(s)) {
         this.plugin.reloadConfig();
         AltarRolesModule.getEffectRegistry().reload();
         this.plugin.getTeamManager().refreshTeamAppearances();
         this.plugin.getRoleManager().loadRoles();
         AltarRolesModule.getLangManager().load();
         if (AltarRolesModule.modCommunicationManager != null) {
            AltarRolesModule.modCommunicationManager.reloadState();
         }

         for(Player p : Bukkit.getOnlinePlayers()) {
            this.plugin.getTeamManager().updatePlayerTeam(p, this.plugin.getRoleManager().getPlayerRole(p));
         }

         s.sendMessage(String.valueOf(ChatColor.GREEN) + "AltarRoles config, lang, and roles reloaded.");
      }
   }

   private void doSetRole(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length < 2) {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles setrole <player|@a> <role>");
            s.sendMessage(String.valueOf(ChatColor.RED) + "Roles: TEMP_VAMPIRE, TRUE_VAMPIRE, TEMP_PALE, TRUE_PALE, HUMAN, TRUE_HUMAN");
            s.sendMessage(String.valueOf(ChatColor.RED) + "Or: /altarroles setrole <player> hiddenrot <add|remove>");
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
                  if (args.length == 3 && (args[2].equalsIgnoreCase("add") || args[2].equalsIgnoreCase("remove"))) {
                     SetRoleCommand.handleHiddenRot(s, target, args[2].equalsIgnoreCase("add"));
                  } else {
                     s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles setrole <player> hiddenrot <add|remove>");
                  }
               } else {
                  PlayerRole role;
                  try {
                     role = PlayerRole.valueOf(roleStr);
                  } catch (IllegalArgumentException var10) {
                     String var21 = String.valueOf(ChatColor.RED);
                     s.sendMessage(var21 + "Invalid role: " + roleStr);
                     return;
                  }

                  OfflinePlayer off;
                  try {
                     off = Bukkit.getOfflinePlayer(UUID.fromString(target));
                  } catch (IllegalArgumentException var9) {
                     off = Bukkit.getOfflinePlayer(target);
                  }

                  if (off != null && (off.hasPlayedBefore() || off.isOnline())) {
                     if (!respectUnconvertible || !this.roleManager.isUnconvertible(off.getUniqueId())) {
                        if (off.isOnline()) {
                           this.roleManager.setPlayerRole(off, role);
                        } else {
                           this.roleManager.setOfflinePlayerRole(off, role);
                        }

                        String var22 = String.valueOf(ChatColor.GREEN);
                        s.sendMessage(var22 + "Set " + off.getName() + "'s role to " + role.name());
                     }
                  } else {
                     s.sendMessage(String.valueOf(ChatColor.RED) + "Player not found.");
                  }
               }
            } else {
               if (roleStr.equalsIgnoreCase("HIDDENROT")) {
                  if (args.length != 3 || !args[2].equalsIgnoreCase("add") && !args[2].equalsIgnoreCase("remove")) {
                     s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles setrole @a hiddenrot <add|remove>");
                     return;
                  }

                  String var10001 = String.valueOf(ChatColor.RED);
                  s.sendMessage(var10001 + args[2] + "ing hiddenrot for all online players");

                  for(Player p : Bukkit.getOnlinePlayers()) {
                     SetRoleCommand.handleHiddenRot(s, p.getName(), args[2].equalsIgnoreCase("add"));
                  }
               } else {
                  try {
                     PlayerRole role = PlayerRole.valueOf(roleStr);
                     this.roleManager.processAllOfflineAndOnlinePlayers(role);
                     String var20 = String.valueOf(ChatColor.GREEN);
                     s.sendMessage(var20 + "Set " + role.name() + " for all players");
                  } catch (IllegalArgumentException var11) {
                     String var19 = String.valueOf(ChatColor.RED);
                     s.sendMessage(var19 + "Invalid role: " + roleStr);
                     return;
                  }
               }

            }
         }
      }
   }

   private void doListRoles(CommandSender s) {
      if (this.requirePerm(s)) {
         Map<UUID, PlayerRole> all = this.roleManager.getAllRoles();
         if (all.isEmpty()) {
            s.sendMessage(String.valueOf(ChatColor.YELLOW) + "No players have assigned roles (all are HUMAN).");
         } else {
            String var10001 = String.valueOf(ChatColor.GOLD);
            s.sendMessage(var10001 + "Ability Strength: " + AltarRolesModule.getAbilityStrength());
            var10001 = String.valueOf(ChatColor.GOLD);
            s.sendMessage(var10001 + "Post Rot Revealed: " + AltarRolesModule.isPostRotReveal());
            s.sendMessage(String.valueOf(ChatColor.GOLD) + "Roles:");

            for(Map.Entry<UUID, PlayerRole> entry : all.entrySet()) {
               UUID id = (UUID)entry.getKey();
               PlayerRole role = (PlayerRole)entry.getValue();
               OfflinePlayer off = Bukkit.getOfflinePlayer(id);
               String name = off.getName() != null ? off.getName() : id.toString();
               s.sendMessage(name + String.valueOf(this.getRoleColor(role)) + ": " + role.name());
               if (off.getPersistentDataContainer().has(new NamespacedKey("altarroles", "hidden_rot"), PersistentDataType.BOOLEAN)) {
                  s.sendMessage(String.valueOf(ChatColor.GRAY) + "  +Hidden Rot");
               }

               if (this.plugin.getRoleManager().isUnconvertible(off.getUniqueId())) {
                  s.sendMessage(String.valueOf(ChatColor.YELLOW) + "  +Unconvertible");
               }
            }

         }
      }
   }

   private ChatColor getRoleColor(PlayerRole role) {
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

   private void doSetAbilityStrength(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length != 1) {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles setabilitystrength <1|2>");
         } else {
            try {
               int strength = Integer.parseInt(args[0]);
               if (strength < 0) {
                  s.sendMessage(String.valueOf(ChatColor.RED) + "Ability strength cannot be negative!");
                  return;
               }

               if (strength > 2) {
                  strength = 2;
               }

               int old = AltarRolesModule.getAbilityStrength();
               AltarRolesModule.setAbilityStrength(strength);
               this.roleManager.saveAbilityStrength(strength);

               for(PlayerRoleClass rc : AltarRolesModule.getRoleClasses().values()) {
                  rc.onAbilityStrengthChange(strength);
               }

               s.sendMessage(String.valueOf(ChatColor.GREEN) + "Ability strength changed from " + old + " to " + strength);
            } catch (NumberFormatException var7) {
               s.sendMessage(String.valueOf(ChatColor.RED) + "Invalid number.");
            }

         }
      }
   }

   private void doSetPostRotReveal(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length == 1 && (args[0].equalsIgnoreCase("true") || args[0].equalsIgnoreCase("false"))) {
            boolean value = Boolean.parseBoolean(args[0]);
            boolean old = AltarRolesModule.isPostRotReveal();
            AltarRolesModule.setPostRotReveal(value);
            this.roleManager.savePostRotReveal(value);
            s.sendMessage(String.valueOf(ChatColor.GREEN) + "Post rot reveal changed from " + old + " to " + value);
         } else {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles setpostrotreveal <true|false>");
         }
      }
   }

   private void doBloodMoon(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length != 1) {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles bloodmoon <start|end|reset>");
         } else {
            switch (args[0].toLowerCase()) {
               case "start" -> AltarRolesModule.modCommunicationManager.startBloodMoon(s);
               case "end" -> AltarRolesModule.modCommunicationManager.endBloodMoon(s);
               default -> s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles bloodmoon <start|end>");
            }

         }
      }
   }

   private void doEternalNight(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length != 1) {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles eternalnight <start|end>");
         } else {
            switch (args[0].toLowerCase()) {
               case "start" -> AltarRolesModule.modCommunicationManager.startEternalNight(s);
               case "end" -> AltarRolesModule.modCommunicationManager.endEternalNight(s);
               default -> s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles eternalnight <start|end>");
            }

         }
      }
   }

   private void doRevealTeam(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length != 1) {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles revealteam <human|vampire|palerot>");
         } else {
            TeamInfo team = this.parseTeam(args[0]);
            if (team == null) {
               s.sendMessage(String.valueOf(ChatColor.RED) + "Unknown team. Use: human, vampire, or palerot");
            } else {
               this.plugin.getConfig().set(team.configKey + ".Revealed", true);
               this.plugin.saveConfig();
               if (team.configKey.equals("PaleRot") && !AltarRolesModule.isPostRotReveal()) {
                  AltarRolesModule.setPostRotReveal(true);
                  this.roleManager.savePostRotReveal(true);
               }

               this.plugin.getTeamManager().refreshTeamAppearances();
               this.plugin.getTeamManager().applyRevealForRole(team.tempRole);
               this.plugin.getTeamManager().applyRevealForRole(team.trueRole);
               AltarRolesModule.getLangManager().broadcast("reveal.team_revealed", "team", team.displayName);
               String var10001 = String.valueOf(ChatColor.GREEN);
               s.sendMessage(var10001 + "Revealed team: " + team.displayName);
            }
         }
      }
   }

   private void doUnrevealTeam(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length != 1) {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles unrevealteam <human|vampire|palerot>");
         } else {
            TeamInfo team = this.parseTeam(args[0]);
            if (team == null) {
               s.sendMessage(String.valueOf(ChatColor.RED) + "Unknown team. Use: human, vampire, or palerot");
            } else {
               this.plugin.getConfig().set(team.configKey + ".Revealed", false);
               this.plugin.saveConfig();
               this.plugin.getTeamManager().removeRevealForRole(team.tempRole);
               AltarRolesModule.getLangManager().broadcast("reveal.team_unrevealed", "team", team.displayName);
               String var10001 = String.valueOf(ChatColor.GREEN);
               s.sendMessage(var10001 + "Unrevealed team: " + team.displayName);
            }
         }
      }
   }

   private void doSetUnconvertible(CommandSender s, String[] args) {
      if (this.requirePerm(s)) {
         if (args.length == 2 && (args[1].equalsIgnoreCase("true") || args[1].equalsIgnoreCase("false"))) {
            boolean value = Boolean.parseBoolean(args[1]);

            OfflinePlayer off;
            try {
               off = Bukkit.getOfflinePlayer(UUID.fromString(args[0]));
            } catch (IllegalArgumentException var6) {
               off = Bukkit.getOfflinePlayer(args[0]);
            }

            if (off != null && (off.hasPlayedBefore() || off.isOnline())) {
               this.roleManager.setUnconvertible(off.getUniqueId(), value);
               String state = value ? String.valueOf(ChatColor.RED) + "unconvertible" : String.valueOf(ChatColor.YELLOW) + "convertible";
               String var10001 = String.valueOf(ChatColor.GREEN);
               s.sendMessage(var10001 + off.getName() + " is now " + state + String.valueOf(ChatColor.GREEN) + ".");
            } else {
               s.sendMessage(String.valueOf(ChatColor.RED) + "Player not found.");
            }
         } else {
            s.sendMessage(String.valueOf(ChatColor.RED) + "Usage: /altarroles setunconvertible <player> <true|false>");
         }
      }
   }

   private TeamInfo parseTeam(String name) {
      switch (name.toLowerCase()) {
         case "human":
            return new TeamInfo("Human", "Human", PlayerRole.HUMAN, PlayerRole.TRUE_HUMAN);
         case "vampire":
            return new TeamInfo("Vampire", "Vampire", PlayerRole.TEMP_VAMPIRE, PlayerRole.TRUE_VAMPIRE);
         case "palerot":
         case "pale":
            return new TeamInfo("PaleRot", "Pale Rot", PlayerRole.TEMP_PALE, PlayerRole.TRUE_PALE);
         default:
            return null;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission("altarroles.admin")) {
         return Collections.emptyList();
      } else if (args.length == 1) {
         return this.filter(SUBCOMMANDS, args[0]);
      } else {
         if (args.length >= 2) {
            switch (args[0].toLowerCase()) {
               case "setrole":
                  return this.tabSetRole(args);
               case "setabilitystrength":
                  if (args.length == 2) {
                     return this.filter(Arrays.asList("1", "2"), args[1]);
                  }
                  break;
               case "setpostrotreveal":
                  if (args.length == 2) {
                     return this.filter(Arrays.asList("true", "false"), args[1]);
                  }
                  break;
               case "bloodmoon":
                  if (args.length == 2) {
                     return this.filter(Arrays.asList("start", "end", "reset"), args[1]);
                  }
                  break;
               case "eternalnight":
                  if (args.length == 2) {
                     return this.filter(Arrays.asList("start", "end"), args[1]);
                  }
                  break;
               case "revealteam":
               case "unrevealteam":
                  if (args.length == 2) {
                     return this.filter(Arrays.asList("human", "vampire", "palerot"), args[1]);
                  }
                  break;
               case "setunconvertible":
                  if (args.length == 2) {
                     return this.onlinePlayers(args[1]);
                  }

                  if (args.length == 3) {
                     return this.filter(Arrays.asList("true", "false"), args[2]);
                  }
            }
         }

         return Collections.emptyList();
      }
   }

   private List<String> tabSetRole(String[] args) {
      if (args.length == 2) {
         List<String> names = new ArrayList();
         names.add("@a");
         names.addAll(this.onlinePlayers(args[1]));
         return (List)names.stream().filter((n) -> n.toLowerCase().startsWith(args[1].toLowerCase())).collect(Collectors.toList());
      } else if (args.length == 3) {
         return this.filter(Arrays.asList("TEMP_VAMPIRE", "TRUE_VAMPIRE", "TEMP_PALE", "TRUE_PALE", "HUMAN", "TRUE_HUMAN", "hiddenrot"), args[2]);
      } else {
         return args.length == 4 && args[2].equalsIgnoreCase("hiddenrot") ? this.filter(Arrays.asList("add", "remove"), args[3]) : Collections.emptyList();
      }
   }

   private List<String> onlinePlayers(String prefix) {
      String p = prefix.toLowerCase();
      return (List)Bukkit.getOnlinePlayers().stream().map(Player::getName).filter((n) -> n.toLowerCase().startsWith(p)).collect(Collectors.toList());
   }

   private List<String> filter(List<String> options, String prefix) {
      String p = prefix.toLowerCase();
      return (List)options.stream().filter((o) -> o.toLowerCase().startsWith(p)).collect(Collectors.toList());
   }

   private static final class TeamInfo {
      final String configKey;
      final String displayName;
      final PlayerRole tempRole;
      final PlayerRole trueRole;

      TeamInfo(String configKey, String displayName, PlayerRole tempRole, PlayerRole trueRole) {
         this.configKey = configKey;
         this.displayName = displayName;
         this.tempRole = tempRole;
         this.trueRole = trueRole;
      }
   }
}
