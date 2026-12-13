package net.altarsmp.legendaries.roles.placeholders;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.RoleManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

public class AltarRolesPlaceholders extends PlaceholderExpansion {
   private final AltarRolesModule plugin;
   private final RoleManager roleManager;

   public AltarRolesPlaceholders(AltarRolesModule plugin) {
      this.plugin = plugin;
      this.roleManager = plugin.getRoleManager();
   }

   public String getIdentifier() {
      return "altarroles";
   }

   public String getAuthor() {
      return "Invic";
   }

   public String getVersion() {
      return "1.0";
   }

   public boolean persist() {
      return true;
   }

   public String onPlaceholderRequest(Player player, String params) {
      if (player == null) {
         return "";
      } else {
         PlayerRole role = this.roleManager.getPlayerRole(player);
         if (params.equalsIgnoreCase("teamname")) {
            if (role.isHuman()) {
               return "Human";
            } else if (role.isVampire()) {
               return "Vampire";
            } else {
               return role.isPale() ? "Pale Rot" : "Human";
            }
         } else if (params.equalsIgnoreCase("teamname_r")) {
            if (role.isHuman()) {
               return "Human";
            } else if (role.isVampire() && this.plugin.getConfig().getBoolean("Vampire.Revealed", false)) {
               return "Vampire";
            } else {
               return role.isPale() && this.plugin.getConfig().getBoolean("PaleRot.Revealed", false) ? "Pale Rot" : "Human";
            }
         } else if (params.equalsIgnoreCase("team_human")) {
            return this.bool(role.isHuman());
         } else if (params.equalsIgnoreCase("team_vampire")) {
            return this.bool(role.isVampire());
         } else if (params.equalsIgnoreCase("team_pale")) {
            return this.bool(role.isPale());
         } else if (params.equalsIgnoreCase("trueteam_human")) {
            return this.bool(role == PlayerRole.TRUE_HUMAN);
         } else if (params.equalsIgnoreCase("trueteam_vampire")) {
            return this.bool(role == PlayerRole.TRUE_VAMPIRE);
         } else if (params.equalsIgnoreCase("trueteam_pale")) {
            return this.bool(role == PlayerRole.TRUE_PALE);
         } else if (params.equalsIgnoreCase("human_color")) {
            return this.cfg("Human.tempColor", "WHITE");
         } else if (params.equalsIgnoreCase("human_tempcolor")) {
            return this.cfg("Human.tempColor", "WHITE");
         } else if (params.equalsIgnoreCase("human_truecolor")) {
            return this.cfg("Human.trueColor", "GRAY");
         } else if (params.equalsIgnoreCase("human_color_r")) {
            return this.revealedColor("Human", "Human.tempColor", "WHITE");
         } else if (params.equalsIgnoreCase("human_tempcolor_r")) {
            return this.revealedColor("Human", "Human.tempColor", "WHITE");
         } else if (params.equalsIgnoreCase("human_truecolor_r")) {
            return this.revealedColor("Human", "Human.trueColor", "GRAY");
         } else if (params.equalsIgnoreCase("vampire_color")) {
            return this.cfg("Vampire.tempColor", "RED");
         } else if (params.equalsIgnoreCase("vampire_tempcolor")) {
            return this.cfg("Vampire.tempColor", "RED");
         } else if (params.equalsIgnoreCase("vampire_truecolor")) {
            return this.cfg("Vampire.trueColor", "DARK_RED");
         } else if (params.equalsIgnoreCase("vampire_color_r")) {
            return this.revealedColor("Vampire", "Vampire.tempColor", "RED");
         } else if (params.equalsIgnoreCase("vampire_tempcolor_r")) {
            return this.revealedColor("Vampire", "Vampire.tempColor", "RED");
         } else if (params.equalsIgnoreCase("vampire_truecolor_r")) {
            return this.revealedColor("Vampire", "Vampire.trueColor", "DARK_RED");
         } else if (params.equalsIgnoreCase("palerot_color")) {
            return this.cfg("PaleRot.tempColor", "YELLOW");
         } else if (params.equalsIgnoreCase("palerot_tempcolor")) {
            return this.cfg("PaleRot.tempColor", "YELLOW");
         } else if (params.equalsIgnoreCase("palerot_truecolor")) {
            return this.cfg("PaleRot.trueColor", "GOLD");
         } else if (params.equalsIgnoreCase("palerot_color_r")) {
            return this.revealedColor("PaleRot", "PaleRot.tempColor", "YELLOW");
         } else if (params.equalsIgnoreCase("palerot_tempcolor_r")) {
            return this.revealedColor("PaleRot", "PaleRot.tempColor", "YELLOW");
         } else if (params.equalsIgnoreCase("palerot_truecolor_r")) {
            return this.revealedColor("PaleRot", "PaleRot.trueColor", "GOLD");
         } else if (params.equalsIgnoreCase("color")) {
            return this.resolveColor(role);
         } else {
            return params.equalsIgnoreCase("color_r") ? this.resolveRevealedColor(role) : null;
         }
      }
   }

   private String resolveColor(PlayerRole role) {
      if (role == PlayerRole.TRUE_HUMAN) {
         return this.cfg("Human.trueColor", "GRAY");
      } else if (role == PlayerRole.HUMAN) {
         return this.cfg("Human.tempColor", "WHITE");
      } else if (role == PlayerRole.TRUE_VAMPIRE) {
         return this.cfg("Vampire.trueColor", "DARK_RED");
      } else if (role == PlayerRole.TEMP_VAMPIRE) {
         return this.cfg("Vampire.tempColor", "RED");
      } else if (role == PlayerRole.TRUE_PALE) {
         return this.cfg("PaleRot.trueColor", "GOLD");
      } else {
         return role == PlayerRole.TEMP_PALE ? this.cfg("PaleRot.tempColor", "YELLOW") : "";
      }
   }

   private String resolveRevealedColor(PlayerRole role) {
      if (role == PlayerRole.TRUE_HUMAN) {
         return this.revealedColor("Human", "Human.trueColor", "GRAY");
      } else if (role == PlayerRole.HUMAN) {
         return this.revealedColor("Human", "Human.tempColor", "WHITE");
      } else if (role == PlayerRole.TRUE_VAMPIRE) {
         return this.revealedColor("Vampire", "Vampire.trueColor", "DARK_RED");
      } else if (role == PlayerRole.TEMP_VAMPIRE) {
         return this.revealedColor("Vampire", "Vampire.tempColor", "RED");
      } else if (role == PlayerRole.TRUE_PALE) {
         return this.revealedColor("PaleRot", "PaleRot.trueColor", "GOLD");
      } else {
         return role == PlayerRole.TEMP_PALE ? this.revealedColor("PaleRot", "PaleRot.tempColor", "YELLOW") : "WHITE";
      }
   }

   private String revealedColor(String teamKey, String colorPath, String def) {
      String name = this.plugin.getConfig().getBoolean(teamKey + ".Revealed", false) ? this.plugin.getConfig().getString(colorPath, def) : "WHITE";
      return this.colorOrWhite(name);
   }

   private String cfg(String path, String def) {
      return this.colorOrWhite(this.plugin.getConfig().getString(path, def));
   }

   private String colorOrWhite(String name) {
      ChatColor color;
      try {
         color = ChatColor.valueOf(name.toUpperCase());
      } catch (IllegalArgumentException var4) {
         color = null;
      }

      if (color == null) {
         this.plugin.getLogger().warning("You have a misconfigured chat color in your config: " + name.toUpperCase());
         return ChatColor.WHITE.toString();
      } else {
         return color.toString();
      }
   }

   private String bool(boolean b) {
      return b ? "TRUE" : "FALSE";
   }
}
