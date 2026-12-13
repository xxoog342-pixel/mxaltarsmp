package net.altarsmp.legendaries.roles.mythic;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public class RoleCondition implements IEntityCondition {
   private final String role;
   private final Plugin plugin;

   public RoleCondition(MythicLineConfig config, Plugin plugin) {
      this.plugin = plugin;
      this.role = config.getString("role".toUpperCase());

      try {
         PlayerRole.valueOf(this.role);
      } catch (IllegalArgumentException e) {
         throw new IllegalArgumentException("Invalid role: " + this.role, e);
      }
   }

   public boolean check(AbstractEntity entity) {
      Entity var3 = entity.getBukkitEntity();
      if (var3 instanceof Player p) {
         PlayerRole r = AltarRolesModule.getInstance().getRoleManager().getPlayerRole(p);
         return r == null ? false : r.toString().equalsIgnoreCase(this.role);
      } else {
         return false;
      }
   }
}
