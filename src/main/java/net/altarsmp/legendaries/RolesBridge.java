package net.altarsmp.legendaries;

import java.util.logging.Logger;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.RoleManager;
import net.altarsmp.legendaries.roles.commands.SetRoleCommand;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class RolesBridge {
   private static final String CONFIG_KEY = "infection.enabled";
   private final AltarSMP plugin;
   private AltarRolesModule module;

   public RolesBridge(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
      if (this.plugin.getConfig().getBoolean("infection.enabled", false)) {
         String err = this.setEnabled(true);
         if (err != null) {
            this.plugin.getLogger().severe(err);
         }
      } else {
         this.plugin.getLogger().info("Infection (AltarRoles) is OFF. Use /altarsmp infection on to start it.");
      }

   }

   public boolean isOn() {
      return this.module != null && this.module.isEnabled();
   }

   public String roleOf(Player p) {
      if (!this.isOn()) {
         return null;
      } else {
         try {
            PlayerRole role = this.module.getRoleManager().getPlayerRole(p);
            return role != null ? role.name() : null;
         } catch (Throwable var3) {
            return null;
         }
      }
   }

   public boolean isStandalone() {
      return false;
   }

   public AltarRolesModule module() {
      return this.isOn() ? this.module : null;
   }

   public String set(boolean on) {
      this.plugin.getConfig().set("infection.enabled", on);
      this.plugin.saveConfig();
      return this.setEnabled(on);
   }

   private String setEnabled(boolean on) {
      try {
         if (on) {
            if (this.module == null) {
               this.module = new AltarRolesModule(this.plugin);
            }

            if (!this.module.isEnabled()) {
               this.module.enable();
            }

            if (!this.module.isEnabled()) {
               return "AltarRoles failed to enable (see console).";
            }

            this.plugin.getLogger().info("Infection (AltarRoles) is ON.");
         } else {
            if (this.module != null && this.module.isEnabled()) {
               this.module.disable(true);
            }

            this.plugin.getLogger().info("Infection (AltarRoles) is OFF.");
         }

         return null;
      } catch (Throwable t) {
         this.plugin.getLogger().severe("Could not switch infection " + (on ? "on" : "off") + ": " + String.valueOf(t));
         return "Failed: " + t.getMessage();
      }
   }

   public void shutdown() {
      if (this.module != null && this.module.isEnabled()) {
         this.module.disable(false);
      }

   }

   public void convertOnLegendaryKill(Player killer, Player victim, String weaponType) {
      if (this.isOn() && victim != null && weaponType != null) {
         AltarRolesModule m = this.module;
         RoleManager rm = m.getRoleManager();
         PlayerRole current = rm.getPlayerRole(victim);
         if (!rm.isUnconvertible(victim)) {
            PlayerRole target;
            boolean clearHiddenRot;
            switch (weaponType.toLowerCase()) {
               case "pale":
                  if (!AltarRolesModule.isPostRotReveal() || current.isPale()) {
                     return;
                  }

                  target = PlayerRole.TRUE_PALE;
                  clearHiddenRot = false;
                  break;
               case "vampire":
                  if (current.isVampire()) {
                     return;
                  }

                  target = PlayerRole.TRUE_VAMPIRE;
                  clearHiddenRot = true;
                  break;
               case "human":
                  if (current.isHuman()) {
                     return;
                  }

                  target = PlayerRole.TRUE_HUMAN;
                  clearHiddenRot = true;
                  break;
               default:
                  return;
            }

            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               if (this.isOn() && victim.isOnline()) {
                  if (!rm.isUnconvertible(victim)) {
                     if (clearHiddenRot) {
                        SetRoleCommand.handleHiddenRot((CommandSender)null, victim.getName(), false);
                     }

                     rm.setPlayerRole(victim, target);
                  }
               }
            }, 2L);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1.0F, 1.0F);
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               if (victim.isOnline()) {
                  victim.sendMessage("");
                  victim.sendMessage(ChatColor.translateAlternateColorCodes('&', "&8&oYou feel something about your biology has changed..."));
                  victim.sendMessage("");
               }
            }, 20L);
         }
      }
   }

   public void makeUnconvertibleVampire(Player player) {
      if (this.isOn() && player != null) {
         try {
            RoleManager rm = this.module.getRoleManager();
            SetRoleCommand.handleHiddenRot((CommandSender)null, player.getName(), false);
            rm.setPlayerRole(player, PlayerRole.TRUE_VAMPIRE);
            rm.setUnconvertible(player, true);
         } catch (Throwable t) {
            Logger var10000 = this.plugin.getLogger();
            String var10001 = player.getName();
            var10000.warning("Could not make " + var10001 + " an unconvertible vampire: " + String.valueOf(t));
         }

      }
   }
}
