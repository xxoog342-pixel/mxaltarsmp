package net.altarsmp.legendaries.roles.mythic;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import org.bukkit.plugin.Plugin;

public class PostRotRevealCondition implements IEntityCondition {
   private final String value;
   private final Plugin plugin;

   public PostRotRevealCondition(MythicLineConfig config, Plugin plugin) {
      this.plugin = plugin;
      this.value = config.getString("v".toUpperCase());
   }

   public boolean check(AbstractEntity entity) {
      return AltarRolesModule.isPostRotReveal() == Boolean.parseBoolean(this.value);
   }
}
