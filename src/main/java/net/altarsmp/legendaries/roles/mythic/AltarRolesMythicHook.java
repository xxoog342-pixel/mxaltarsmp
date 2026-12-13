package net.altarsmp.legendaries.roles.mythic;

import io.lumine.mythic.bukkit.events.MythicConditionLoadEvent;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class AltarRolesMythicHook implements Listener {
   private final AltarRolesModule module;

   public AltarRolesMythicHook(AltarRolesModule module) {
      this.module = module;
   }

   @EventHandler
   public void onMythicConditionLoad(MythicConditionLoadEvent event) {
      String name = event.getConditionName();
      if (name.equalsIgnoreCase("altarRoles")) {
         event.register(new RoleCondition(event.getConfig(), this.module.plugin()));
         this.module.getLogger().info("-- Registered AltarRoles condition!");
      } else if (name.equalsIgnoreCase("postRotReveal")) {
         event.register(new PostRotRevealCondition(event.getConfig(), this.module.plugin()));
         this.module.getLogger().info("-- Registered PostRotReveal condition!");
      } else if (name.equalsIgnoreCase("isUnconvertible")) {
         event.register(new IsUnconvertibleCondition(event.getConfig(), this.module.plugin()));
         this.module.getLogger().info("-- Registered IsUnconvertible condition!");
      }

   }
}
