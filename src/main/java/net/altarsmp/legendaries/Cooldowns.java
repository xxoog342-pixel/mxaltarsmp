package net.altarsmp.legendaries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

public final class Cooldowns {
   private final Map<UUID, Map<String, Entry>> map = new HashMap();
   private final Map<UUID, Long> lastSwitch = new HashMap();
   private static final Set<String> ABILITY_KEYS = Set.of("bone_leap", "bone_cage", "shadow_leap", "shadow_daggers", "shadow_backstab", "frost_throw", "frost_ice", "vulcan_wrath", "bloodlust_trail", "bloodlust_hook", "bloodlust_bleed", "illusion_ability", "nightpiercer_bite", "nightpiercer_transform", "paladin_earthshatter", "paladin_stalwart", "cutlass_parry", "cutlass_cuts", "pure_shade_soul", "pure_cyclone_slash", "copper_vision", "eclipse_inferno", "eclipse_leap", "eclipse_stars", "eclipse_shadows", "windweaver_leap", "windweaver_burst", "symbiote_infection", "symbiote_rampage", "hyperion_lance", "hyperion_scorch", "hyperion_armed", "pale_roots", "tidebreaker_stormcall", "tidebreaker_tide", "striker_stab", "striker_nuke", "nuke_remote", "ancient_presence", "ancient_presence_window", "ancient_cataclysm", "echo_blast", "echo_shriek", "knightfall_hook", "knightfall_throw", "omen_vault", "omen_conjuring", "omen_conjuring_cd", "earth_meteor", "earth_meteor_active", "earth_mudslide", "earth_pull", "earth_muddied", "dragonrend_slash", "dragonrend_void", "crazy_slots", "wither_leap");

   public void markSwitch(Player p) {
      this.lastSwitch.put(p.getUniqueId(), System.currentTimeMillis());
   }

   public boolean swapSettled(Player p) {
      Long t = (Long)this.lastSwitch.get(p.getUniqueId());
      if (t == null) {
         return true;
      } else {
         AttributeInstance speed = p.getAttribute(Attribute.ATTACK_SPEED);
         double perSecond = speed == null ? (double)4.0F : Math.max(0.1, speed.getValue());
         long needed = (long)((double)1000.0F / perSecond);
         return System.currentTimeMillis() - t >= needed;
      }
   }

   public Cooldowns(AltarSMP plugin) {
      Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
   }

   public boolean ready(Player p, String key) {
      Entry e = this.entry(p.getUniqueId(), key);
      return e == null || System.currentTimeMillis() >= e.end;
   }

   public boolean active(Player p, String key) {
      return !this.ready(p, key);
   }

   public void start(Player p, String key, String label, BossBar.Color color, int ticks) {
      this.start(p, key, (String)label, color, ticks, (Runnable)null);
   }

   public void start(Player p, String key, String label, BossBar.Color color, int ticks, Runnable onEnd) {
      Component var10003;
      if (label == null) {
         var10003 = null;
      } else {
         String var7 = label.replaceAll("(?i)&[0-9a-f]", "");
         var10003 = Text.parse("&e" + var7.replace("&r", "&e"));
      }

      this.start(p, key, var10003, Color.YELLOW, true, ticks, onEnd);
   }

   public void start(Player p, String key, Component title, BossBar.Color color, int ticks, Runnable onEnd) {
      this.start(p, key, title, color, true, ticks, onEnd);
   }

   private void start(Player p, String key, Component title, BossBar.Color color, boolean unused, int ticks, Runnable onEnd) {
      this.cancel(p, key, false);
      Entry e = new Entry();
      e.start = System.currentTimeMillis();
      e.end = e.start + (long)ticks * 50L;
      e.onEnd = onEnd;
      if (title != null) {
         e.bar = BossBar.bossBar(title, 1.0F, color, Overlay.PROGRESS);
         p.showBossBar(e.bar);
      }

      ((Map)this.map.computeIfAbsent(p.getUniqueId(), (k) -> new HashMap())).put(key, e);
   }

   public void title(Player p, String key, Component title) {
      Entry e = this.entry(p.getUniqueId(), key);
      if (e != null && e.bar != null) {
         e.bar.name(title);
      }

   }

   public void cancel(Player p, String key, boolean runEnd) {
      Map<String, Entry> m = (Map)this.map.get(p.getUniqueId());
      if (m != null) {
         Entry e = (Entry)m.remove(key);
         if (e != null) {
            if (e.bar != null) {
               p.hideBossBar(e.bar);
            }

            if (runEnd && e.onEnd != null) {
               e.onEnd.run();
            }

         }
      }
   }

   public int resetAbilities(Player p) {
      int n = 0;

      for(String k : ABILITY_KEYS) {
         if (!this.ready(p, k)) {
            this.cancel(p, k, false);
            ++n;
         }
      }

      return n;
   }

   public void clear(Player p) {
      this.lastSwitch.remove(p.getUniqueId());
      Map<String, Entry> m = (Map)this.map.remove(p.getUniqueId());
      if (m != null) {
         for(Entry e : m.values()) {
            if (e.bar != null) {
               p.hideBossBar(e.bar);
            }
         }

      }
   }

   public void clearAll() {
      for(UUID id : new ArrayList(this.map.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.clear(p);
         }
      }

      this.map.clear();
   }

   private Entry entry(UUID id, String key) {
      Map<String, Entry> m = (Map)this.map.get(id);
      return m == null ? null : (Entry)m.get(key);
   }

   private void tick() {
      long now = System.currentTimeMillis();
      List<Runnable> finished = new ArrayList();
      Iterator<Map.Entry<UUID, Map<String, Entry>>> it = this.map.entrySet().iterator();

      while(it.hasNext()) {
         Map.Entry<UUID, Map<String, Entry>> pe = (Map.Entry)it.next();
         Player p = Bukkit.getPlayer((UUID)pe.getKey());
         if (p == null) {
            it.remove();
         } else {
            Iterator<Map.Entry<String, Entry>> eit = ((Map)pe.getValue()).entrySet().iterator();

            while(eit.hasNext()) {
               Entry e = (Entry)((Map.Entry)eit.next()).getValue();
               if (now >= e.end) {
                  if (e.bar != null) {
                     p.hideBossBar(e.bar);
                  }

                  if (e.onEnd != null) {
                     finished.add(e.onEnd);
                  }

                  eit.remove();
               } else if (e.bar != null) {
                  float prog = (float)(e.end - now) / (float)Math.max(1L, e.end - e.start);
                  e.bar.progress(Math.max(0.0F, Math.min(1.0F, prog)));
               }
            }

            if (((Map)pe.getValue()).isEmpty()) {
               it.remove();
            }
         }
      }

      finished.forEach(Runnable::run);
   }

   private static final class Entry {
      long start;
      long end;
      BossBar bar;
      Runnable onEnd;
   }
}
