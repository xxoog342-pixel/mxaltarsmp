package net.altarsmp.legendaries.roles;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public class TeamManager {
   private static final String TEAM_HUMAN = "altar_human";
   private static final String TEAM_TRUE_HUMAN = "altar_true_human";
   private static final String TEAM_VAMPIRE = "altar_vampire";
   private static final String TEAM_TRUE_VAMPIRE = "altar_true_vampire";
   private static final String TEAM_PALE = "altar_pale";
   private static final String TEAM_TRUE_PALE = "altar_true_pale";
   private static final List<String> ALL_TEAM_NAMES = List.of("altar_human", "altar_true_human", "altar_vampire", "altar_true_vampire", "altar_pale", "altar_true_pale");
   private final AltarRolesModule plugin;
   private final Scoreboard scoreboard;
   private final Map<UUID, NamedTextColor> nameColors = new ConcurrentHashMap();
   private final Map<UUID, Component> originalListNames = new ConcurrentHashMap();
   private TabIntegration tab;

   public TeamManager(AltarRolesModule plugin) {
      this.plugin = plugin;
      this.scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
      this.tab = new TabIntegration(plugin.plugin(), this);
      this.initializeTeams();
   }

   private void initializeTeams() {
      for(String name : ALL_TEAM_NAMES) {
         if (this.scoreboard.getTeam(name) == null) {
            this.scoreboard.registerNewTeam(name);
         }
      }

      this.refreshTeamAppearances();
   }

   public void refreshTeamAppearances() {
      this.applyTeamColor("altar_human", this.plugin.getConfig().getString("Human.tempColor", "WHITE"));
      this.applyTeamColor("altar_true_human", this.plugin.getConfig().getString("Human.trueColor", "GRAY"));
      this.applyTeamColor("altar_vampire", this.plugin.getConfig().getString("Vampire.tempColor", "RED"));
      this.applyTeamColor("altar_true_vampire", this.plugin.getConfig().getString("Vampire.trueColor", "DARK_RED"));
      this.applyTeamColor("altar_pale", this.plugin.getConfig().getString("PaleRot.tempColor", "YELLOW"));
      this.applyTeamColor("altar_true_pale", this.plugin.getConfig().getString("PaleRot.trueColor", "GOLD"));
      this.refreshAllNameColors();
   }

   public NamedTextColor getNameColor(Player player) {
      return player == null ? null : (NamedTextColor)this.nameColors.get(player.getUniqueId());
   }

   private void refreshAllNameColors() {
      try {
         for(Player p : Bukkit.getOnlinePlayers()) {
            PlayerRole r = this.plugin.getRoleManager().getPlayerRole(p);
            if (r != null) {
               this.applyNameColor(p, r);
            }
         }
      } catch (Throwable var4) {
      }

   }

   private void applyNameColor(Player player, PlayerRole role) {
      this.clearNameColor(player);
      String key = this.getRevealConfigKey(role);
      if (key != null && this.plugin.getConfig().getBoolean(key + ".Revealed", false)) {
         NamedTextColor color = this.parseColor(this.roleColorName(role), NamedTextColor.WHITE);
         this.nameColors.put(player.getUniqueId(), color);
         this.originalListNames.put(player.getUniqueId(), player.playerListName());
         player.playerListName(Component.text(player.getName(), color));
         if (this.tab != null) {
            this.tab.apply(player, color);
         }

      }
   }

   public void shutdown() {
      if (this.tab != null) {
         this.tab.shutdown();
      }

   }

   private void clearNameColor(Player player) {
      UUID id = player.getUniqueId();
      this.nameColors.remove(id);
      Component original = (Component)this.originalListNames.remove(id);
      if (original != null) {
         player.playerListName(original);
      }

      if (this.tab != null) {
         this.tab.apply(player, (NamedTextColor)null);
      }

   }

   private String roleColorName(PlayerRole role) {
      String var10000;
      switch (role) {
         case HUMAN -> var10000 = this.plugin.getConfig().getString("Human.tempColor", "WHITE");
         case TRUE_HUMAN -> var10000 = this.plugin.getConfig().getString("Human.trueColor", "GRAY");
         case TEMP_VAMPIRE -> var10000 = this.plugin.getConfig().getString("Vampire.tempColor", "RED");
         case TRUE_VAMPIRE -> var10000 = this.plugin.getConfig().getString("Vampire.trueColor", "DARK_RED");
         case TEMP_PALE -> var10000 = this.plugin.getConfig().getString("PaleRot.tempColor", "YELLOW");
         case TRUE_PALE -> var10000 = this.plugin.getConfig().getString("PaleRot.trueColor", "GOLD");
         default -> throw new MatchException((String)null, (Throwable)null);
      }

      return var10000;
   }

   private void applyTeamColor(String teamName, String colorName) {
      Team team = this.scoreboard.getTeam(teamName);
      if (team != null) {
         NamedTextColor color = this.parseColor(colorName, NamedTextColor.WHITE);
         team.color(color);
      }
   }

   private NamedTextColor parseColor(String name, NamedTextColor fallback) {
      if (name != null && !name.isBlank()) {
         NamedTextColor c = (NamedTextColor)NamedTextColor.NAMES.value(name.toLowerCase());
         if (c != null) {
            return c;
         } else {
            this.plugin.getLogger().warning("Invalid altar team color '" + name + "', using " + String.valueOf(fallback));
            return fallback;
         }
      } else {
         return fallback;
      }
   }

   private boolean useTeams() {
      return this.plugin.getConfig().getBoolean("useTeams", true);
   }

   public void updatePlayerTeam(Player player, PlayerRole role) {
      this.removeFromAllTeams(player);
      this.applyNameColor(player, role);
      if (this.useTeams()) {
         String teamName = this.getTeamName(role);
         if (teamName != null) {
            String key = this.getRevealConfigKey(role);
            if (key != null) {
               boolean revealed = this.plugin.getConfig().getBoolean(key + ".Revealed", false);
               if (revealed) {
                  Team team = this.scoreboard.getTeam(teamName);
                  if (team != null) {
                     team.addEntry(player.getName());
                  }

               }
            }
         }
      }
   }

   public void applyRevealForRole(PlayerRole group) {
      for(Player p : Bukkit.getOnlinePlayers()) {
         PlayerRole r = AltarRolesModule.getInstance().getRoleManager().getPlayerRole(p);
         if (!this.useTeams()) {
            this.removeFromAllTeams(p);
            if (this.matchesRevealGroup(r, group)) {
               this.applyNameColor(p, r);
            }
         } else if (this.matchesRevealGroup(r, group)) {
            this.removeFromAllTeams(p);
            this.applyNameColor(p, r);
            String teamName = this.getTeamName(r);
            if (teamName != null) {
               Team team = this.scoreboard.getTeam(teamName);
               if (team != null) {
                  team.addEntry(p.getName());
               }
            }
         }
      }

   }

   public void removeRevealForRole(PlayerRole group) {
      for(Player p : Bukkit.getOnlinePlayers()) {
         PlayerRole r = AltarRolesModule.getInstance().getRoleManager().getPlayerRole(p);
         if (this.matchesRevealGroup(r, group)) {
            this.removeFromAllTeams(p);
         }
      }

   }

   private boolean matchesRevealGroup(PlayerRole role, PlayerRole group) {
      if (group.isHuman()) {
         return role.isHuman();
      } else if (group.isVampire()) {
         return role.isVampire();
      } else {
         return group.isPale() ? role.isPale() : false;
      }
   }

   public void removeFromAllTeams(Player player) {
      this.clearNameColor(player);

      for(String name : ALL_TEAM_NAMES) {
         Team team = this.scoreboard.getTeam(name);
         if (team != null) {
            team.removeEntry(player.getName());
         }
      }

   }

   public void clearAllEntries() {
      for(String name : ALL_TEAM_NAMES) {
         Team team = this.scoreboard.getTeam(name);
         if (team != null) {
            for(String e : List.copyOf(team.getEntries())) {
               team.removeEntry(e);
            }
         }
      }

      for(Player p : Bukkit.getOnlinePlayers()) {
         this.clearNameColor(p);
      }

   }

   private String getTeamName(PlayerRole role) {
      String var10000;
      switch (role) {
         case HUMAN -> var10000 = "altar_human";
         case TRUE_HUMAN -> var10000 = "altar_true_human";
         case TEMP_VAMPIRE -> var10000 = "altar_vampire";
         case TRUE_VAMPIRE -> var10000 = "altar_true_vampire";
         case TEMP_PALE -> var10000 = "altar_pale";
         case TRUE_PALE -> var10000 = "altar_true_pale";
         default -> throw new MatchException((String)null, (Throwable)null);
      }

      return var10000;
   }

   private String getRevealConfigKey(PlayerRole role) {
      if (role.isHuman()) {
         return "Human";
      } else if (role.isVampire()) {
         return "Vampire";
      } else {
         return role.isPale() ? "PaleRot" : null;
      }
   }
}
