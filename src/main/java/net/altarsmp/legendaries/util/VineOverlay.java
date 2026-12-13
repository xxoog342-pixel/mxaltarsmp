package net.altarsmp.legendaries.util;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public final class VineOverlay {
   private static final Key FONT = Key.key("altarsmp", "vine_overlay");
   private static final String GLYPH = "\ue001";
   private static final Map<UUID, BukkitTask> TASKS = new HashMap();

   private VineOverlay() {
   }

   public static String glyph() {
      return "\ue001";
   }

   public static Component component() {
      return ((TextComponent)((TextComponent)Component.text("\ue001").font(FONT)).color(NamedTextColor.WHITE)).shadowColor(ShadowColor.none());
   }

   public static void show(Plugin plugin, Player pl, int holdTicks, int fadeTicks) {
      show(plugin, pl, holdTicks, fadeTicks, (double)0.0F, 20);
   }

   public static void show(Plugin plugin, Player pl, int holdTicks, int fadeTicks, double freezeDamage, int damageEveryTicks) {
      if (pl != null && pl.isOnline()) {
         cancel(pl.getUniqueId(), false);
         pl.setFreezeTicks(0);
         pl.showTitle(Title.title(component(), Component.empty(), Times.times(Duration.ZERO, Duration.ofMillis((long)holdTicks * 50L), Duration.ofMillis((long)Math.max(0, fadeTicks) * 50L))));
         UUID id = pl.getUniqueId();
         int every = Math.max(1, damageEveryTicks);
         int[] age = new int[]{0};
         BukkitTask[] self = new BukkitTask[1];
         self[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int var10003 = age[0];
            int var10000 = age[0];
            age[0] = var10003 + 1;
            int t = var10000;
            if (pl.isOnline() && !pl.isDead() && t < holdTicks) {
               if (freezeDamage > (double)0.0F && t > 0 && t % every == 0 && pl.getHealth() - freezeDamage > (double)0.5F) {
                  pl.damage(freezeDamage, DamageSource.builder(DamageType.FREEZE).build());
               }

            } else {
               if (pl.isOnline() && pl.isDead()) {
                  pl.clearTitle();
               }

               self[0].cancel();
               TASKS.remove(id, self[0]);
            }
         }, 0L, 1L);
         TASKS.put(id, self[0]);
      }
   }

   public static void cancel(UUID id, boolean clearTitle) {
      BukkitTask t = (BukkitTask)TASKS.remove(id);
      if (t != null) {
         t.cancel();
      }

      if (clearTitle) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.clearTitle();
         }
      }

   }

   public static void cancelAll() {
      for(BukkitTask t : TASKS.values()) {
         t.cancel();
      }

      TASKS.clear();
   }
}
