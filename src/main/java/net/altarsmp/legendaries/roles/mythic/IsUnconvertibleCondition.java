package net.altarsmp.legendaries.roles.mythic;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public class IsUnconvertibleCondition implements IEntityCondition {
   private final String value;
   private final Plugin plugin;

   public IsUnconvertibleCondition(MythicLineConfig config, Plugin plugin) {
      this.plugin = plugin;
      this.value = config.getString("v".toUpperCase());
   }

   public boolean check(AbstractEntity entity) {
      Entity var3 = entity.getBukkitEntity();
      if (var3 instanceof Player p) {
         boolean var4 = Boolean.parseBoolean(this.value);
         return !AltarRolesModule.getInstance().getRoleManager().isUnconvertible(p) == var4;
      } else {
         return false;
      }
   }
}
