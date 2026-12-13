package net.altarsmp.legendaries.roles;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public final class TabIntegration {
   private final Plugin host;
   private final TeamManager teams;
   private Object api;
   private Method getPlayer;
   private Method getNameTagManager;
   private Method getTabListFormatManager;
   private Method setNtPrefix;
   private Method getNtOriginalRawPrefix;
   private Method setTlName;
   private Method getTlCustomName;
   private boolean available;
   private BukkitTask task;
   private final Set<UUID> applied = new HashSet();

   public TabIntegration(Plugin host, TeamManager teams) {
      this.host = host;
      this.teams = teams;
      this.hook();
      if (this.available) {
         this.task = Bukkit.getScheduler().runTaskTimer(host, this::syncAll, 40L, 100L);
      }

   }

   private void hook() {
      try {
         if (!Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            return;
         }

         Class<?> apiClass = Class.forName("me.neznamy.tab.api.TabAPI");
         Class<?> tabPlayer = Class.forName("me.neznamy.tab.api.TabPlayer");
         this.api = apiClass.getMethod("getInstance").invoke((Object)null);
         this.getPlayer = apiClass.getMethod("getPlayer", UUID.class);
         this.getNameTagManager = apiClass.getMethod("getNameTagManager");
         this.getTabListFormatManager = apiClass.getMethod("getTabListFormatManager");
         Class<?> nt = Class.forName("me.neznamy.tab.api.nametag.NameTagManager");
         this.setNtPrefix = nt.getMethod("setPrefix", tabPlayer, String.class);
         this.getNtOriginalRawPrefix = nt.getMethod("getOriginalRawPrefix", tabPlayer);
         Class<?> tl = Class.forName("me.neznamy.tab.api.tablist.TabListFormatManager");
         this.setTlName = tl.getMethod("setName", tabPlayer, String.class);
         this.getTlCustomName = tl.getMethod("getCustomName", tabPlayer);
         this.available = true;
      } catch (Throwable t) {
         this.available = false;
         this.host.getLogger().fine("TAB integration unavailable: " + String.valueOf(t));
      }

   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
      }

      if (this.available) {
         for(Player p : Bukkit.getOnlinePlayers()) {
            if (this.applied.contains(p.getUniqueId())) {
               this.apply(p, (NamedTextColor)null);
            }
         }
      }

      this.applied.clear();
   }

   private void syncAll() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         NamedTextColor c = this.teams.getNameColor(p);
         if (c != null || this.applied.contains(p.getUniqueId())) {
            this.sync(p, c);
         }
      }

   }

   public void apply(Player player, NamedTextColor color) {
      if (this.available) {
         if (color != null || this.applied.contains(player.getUniqueId())) {
            this.sync(player, color);
         }
      }
   }

   private void sync(Player player, NamedTextColor color) {
      try {
         Object tp = this.getPlayer.invoke(this.api, player.getUniqueId());
         if (tp == null) {
            return;
         }

         String code = color == null ? null : "&" + legacyChar(color);
         Object tl = this.getTabListFormatManager.invoke(this.api);
         if (tl != null) {
            String want = code == null ? null : code + player.getName();
            Object cur = this.getTlCustomName.invoke(tl, tp);
            if (!Objects.equals(cur, want)) {
               this.setTlName.invoke(tl, tp, want);
            }
         }

         Object nt = this.getNameTagManager.invoke(this.api);
         if (nt != null) {
            String want = null;
            if (code != null) {
               String original = (String)this.getNtOriginalRawPrefix.invoke(nt, tp);
               want = (original == null ? "" : original) + code;
            }

            this.setNtPrefix.invoke(nt, tp, want);
         }

         if (color == null) {
            this.applied.remove(player.getUniqueId());
         } else {
            this.applied.add(player.getUniqueId());
         }
      } catch (Throwable t) {
         Logger var10000 = this.host.getLogger();
         String var10001 = player.getName();
         var10000.fine("TAB colour sync failed for " + var10001 + ": " + String.valueOf(t));
      }

   }

   private static char legacyChar(NamedTextColor c) {
      if (c == NamedTextColor.BLACK) {
         return '0';
      } else if (c == NamedTextColor.DARK_BLUE) {
         return '1';
      } else if (c == NamedTextColor.DARK_GREEN) {
         return '2';
      } else if (c == NamedTextColor.DARK_AQUA) {
         return '3';
      } else if (c == NamedTextColor.DARK_RED) {
         return '4';
      } else if (c == NamedTextColor.DARK_PURPLE) {
         return '5';
      } else if (c == NamedTextColor.GOLD) {
         return '6';
      } else if (c == NamedTextColor.GRAY) {
         return '7';
      } else if (c == NamedTextColor.DARK_GRAY) {
         return '8';
      } else if (c == NamedTextColor.BLUE) {
         return '9';
      } else if (c == NamedTextColor.GREEN) {
         return 'a';
      } else if (c == NamedTextColor.AQUA) {
         return 'b';
      } else if (c == NamedTextColor.RED) {
         return 'c';
      } else if (c == NamedTextColor.LIGHT_PURPLE) {
         return 'd';
      } else {
         return (char)(c == NamedTextColor.YELLOW ? 'e' : 'f');
      }
   }
}
