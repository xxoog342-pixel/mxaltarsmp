package net.altarsmp.legendaries.util;

import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import org.bukkit.entity.Player;

public final class Regions {
   private final boolean present;

   public Regions(AltarSMP plugin) {
      boolean ok = plugin.getServer().getPluginManager().getPlugin("WorldGuard") != null;
      if (ok) {
         try {
            WorldGuardImpl.init();
         } catch (Throwable t) {
            plugin.getLogger().warning("WorldGuard found but could not be hooked: " + String.valueOf(t));
            ok = false;
         }
      }

      this.present = ok;
      if (ok) {
         plugin.getLogger().info("WorldGuard hooked: abilities are disabled in regions with pvp deny.");
      }

   }

   public boolean hooked() {
      return this.present;
   }

   public boolean blocked(Player p, Weapon w) {
      return w != null && this.blocked(p, w.id);
   }

   public boolean blocked(Player p, String weaponId) {
      if (this.present && p != null) {
         try {
            return !WorldGuardImpl.pvpAllowed(p);
         } catch (Throwable var4) {
            return false;
         }
      } else {
         return false;
      }
   }
}
