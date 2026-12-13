package net.altarsmp.legendaries.abilities;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;

public final class NukeRemoteAbilities implements Listener {
   public static final String ID = "nuke_remote";
   private static final Set<Material> ALWAYS_PROTECTED;
   private static final Material[] FLOOR;
   private static final Material[] RIM;
   private static final TextColor CHAT_RED;
   private final AltarSMP plugin;
   private final List<Nuke> nukes = new ArrayList();
   private final Map<UUID, BossBar> radiusBars = new HashMap();
   private final Map<UUID, Long> doomed = new HashMap();

   public NukeRemoteAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void onSwap(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "nuke_remote")) {
         Location at = this.pickTarget(p, w.d("range", (double)400.0F));
         int fuseTicks = w.ticks("nuke-fuse-seconds", (double)30.0F);
         this.plugin.cooldowns().start(p, "nuke_remote", "&c&lNuke Remote", Color.RED, w.ticks("cooldown-seconds", (double)300.0F));
         Nuke n = new Nuke(p, at, (long)fuseTicks * 50L);
         n.sounds = w.b("sounds", true);
         n.onlyInRadius = w.b("message-only-in-radius", false);
         n.msgRadius = w.d("message-radius", w.d("crater-radius", (double)82.0F) + w.d("warning-extra-radius", (double)25.0F));
         this.nukes.add(n);
         if (n.sounds) {
            p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.5F, 0.5F);

            for(Player o : this.audience(n)) {
               o.playSound(o.getLocation(), Sound.ENTITY_WITHER_SPAWN, SoundCategory.MASTER, 0.6F, 0.5F);
            }
         }

         this.announceArea(n, fuseTicks / 20);
         this.run(n, w, fuseTicks);
      }
   }

   private Location pickTarget(Player p, double range) {
      Location eye = p.getEyeLocation();
      RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
      Location l = r != null && r.getHitPosition() != null ? r.getHitPosition().toLocation(p.getWorld()) : p.getLocation();
      int y = Math.max(p.getWorld().getMinHeight(), p.getWorld().getHighestBlockYAt(l.getBlockX(), l.getBlockZ(), HeightMap.MOTION_BLOCKING_NO_LEAVES));
      return new Location(p.getWorld(), (double)l.getBlockX() + (double)0.5F, (double)y + (double)1.0F, (double)l.getBlockZ() + (double)0.5F);
   }

   private Collection<Player> audience(Nuke n) {
      List<Player> out = new ArrayList();

      for(Player p : Bukkit.getOnlinePlayers()) {
         if (n.onlyInRadius) {
            if (!p.getWorld().equals(n.world)) {
               continue;
            }

            double dx = p.getLocation().getX() - n.at.getX();
            double dz = p.getLocation().getZ() - n.at.getZ();
            if (dx * dx + dz * dz > n.msgRadius * n.msgRadius) {
               continue;
            }
         }

         out.add(p);
      }

      return out;
   }

   private void tell(Nuke n, Component msg, float pitch) {
      float pt = Math.max(0.5F, Math.min(2.0F, pitch));

      for(Player p : this.audience(n)) {
         p.sendMessage(msg);
         if (n.sounds) {
            p.playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.MASTER, 1.0F, pt);
         }
      }

   }

   private void announceArea(Nuke n, int seconds) {
      TextComponent var10000 = Component.text("Area ", NamedTextColor.RED);
      int var10001 = n.at.getBlockX();
      Component msg = ((TextComponent)((TextComponent)((TextComponent)((TextComponent)((TextComponent)var10000.append(Component.text("[" + var10001 + " " + n.at.getBlockY() + " " + n.at.getBlockZ() + "]", NamedTextColor.YELLOW))).append(Component.newline())).append(Component.text("will be ", NamedTextColor.RED))).append(Component.text("NUKED", NamedTextColor.DARK_RED, new TextDecoration[]{TextDecoration.BOLD}))).append(Component.text(" in ", seconds == 15 ? NamedTextColor.GOLD : NamedTextColor.RED))).append(Component.text(seconds + " seconds.", seconds == 15 ? NamedTextColor.GOLD : NamedTextColor.YELLOW));
      this.tell(n, msg, 2.0F);
   }

   private void announceLanding(Nuke n, int seconds) {
      NamedTextColor numColor = seconds >= 5 ? NamedTextColor.YELLOW : NamedTextColor.DARK_RED;
      Component msg = Component.text("Nuke is landing in ", CHAT_RED).append(Component.text(seconds + (seconds == 1 ? " second." : " seconds."), numColor));
      int s = Math.max(1, Math.min(10, seconds));
      this.tell(n, msg, 2.0F - (float)(10 - s) * 0.15555555F);
   }

   private void run(final Nuke n, final Weapon w, final int fuseTicks) {
      final double radius = w.d("crater-radius", (double)82.0F);
      final double warn = radius + w.d("warning-extra-radius", (double)25.0F);
      final int dustPer = Math.max(1, w.i("dust-particles", 120));
      n.task = new BukkitRunnable() {
         int t = 0;
         int lastSecond = fuseTicks / 20;

         public void run() {
            int left = fuseTicks - this.t;
            if (left <= 0) {
               this.cancel();
               NukeRemoteAbilities.this.nukes.remove(n);
               NukeRemoteAbilities.this.detonate(n, w);
            } else {
               int sec = (int)Math.ceil((double)left / (double)20.0F);
               if (sec != this.lastSecond) {
                  this.lastSecond = sec;
                  if (sec == 15) {
                     NukeRemoteAbilities.this.announceArea(n, sec);
                  } else if (sec <= 10) {
                     NukeRemoteAbilities.this.announceLanding(n, sec);
                  }
               }

               if (this.t % 4 == 0) {
                  NukeRemoteAbilities.this.dustMarker(n, radius, dustPer, left);
               }

               if (this.t % 10 == 0) {
                  NukeRemoteAbilities.this.updateBars(warn, left);
               }

               ++this.t;
            }
         }
      };
      n.task.runTaskTimer(this.plugin, 1L, 1L);
   }

   private void dustMarker(Nuke n, double radius, int per, int leftTicks) {
      World w = n.world;
      Particle.DustOptions red = new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 20, 20), 3.0F);
      Particle.DustOptions dark = new Particle.DustOptions(org.bukkit.Color.fromRGB(150, 0, 0), 2.4F);
      double progress = (double)1.0F - (double)leftTicks / (double)Math.max(1L, n.totalMs / 50L);
      int count = (int)Math.max((double)8.0F, (double)per * ((double)1.0F + progress * (double)1.5F));

      for(int i = 0; i < count; ++i) {
         double u = Fx.RNG.nextDouble();
         double a = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
         double ring = Math.sqrt((double)1.0F - u * u);
         double x = n.at.getX() + Math.cos(a) * ring * radius;
         double z = n.at.getZ() + Math.sin(a) * ring * radius;
         double y = n.at.getY() + u * radius;
         Fx.spawnParticle((World)w, Particle.DUST, x, y, z, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, i % 3 == 0 ? dark : red, true);
      }

      int ringPoints = 90;

      for(int i = 0; i < ringPoints; ++i) {
         double a = (Math.PI * 2D) * (double)i / (double)ringPoints + (double)leftTicks * 0.02;
         double x = n.at.getX() + Math.cos(a) * radius;
         double z = n.at.getZ() + Math.sin(a) * radius;
         int gy = w.getHighestBlockYAt((int)Math.floor(x), (int)Math.floor(z), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
         Fx.spawnParticle((World)w, Particle.DUST, x, (double)gy + 0.3, z, 1, 0.1, 0.3, 0.1, (double)0.0F, red, true);
      }

   }

   private void updateBars(double warnRadius, int leftTicks) {
      Set<UUID> inside = new HashSet();

      for(Nuke n : this.nukes) {
         double wr = warnRadius;
         float prog = (float)Math.max((double)0.0F, Math.min((double)1.0F, (double)(n.endMs - System.currentTimeMillis()) / (double)Math.max(1L, n.totalMs)));

         for(Player p : n.world.getPlayers()) {
            if (p.getGameMode() != GameMode.SPECTATOR) {
               Location l = p.getLocation();
               double dx = l.getX() - n.at.getX();
               double dz = l.getZ() - n.at.getZ();
               if (!(dx * dx + dz * dz > wr * wr)) {
                  inside.add(p.getUniqueId());
                  BossBar bar = (BossBar)this.radiusBars.get(p.getUniqueId());
                  if (bar == null) {
                     bar = BossBar.bossBar(Component.text("⚠ YOU ARE IN NUKE RADIUS ⚠", NamedTextColor.RED, new TextDecoration[]{TextDecoration.BOLD}), prog, Color.RED, Overlay.NOTCHED_10);
                     this.radiusBars.put(p.getUniqueId(), bar);
                     p.showBossBar(bar);
                  }

                  bar.progress(prog);
               }
            }
         }
      }

      Iterator<Map.Entry<UUID, BossBar>> it = this.radiusBars.entrySet().iterator();

      while(it.hasNext()) {
         Map.Entry<UUID, BossBar> e = (Map.Entry)it.next();
         if (!inside.contains(e.getKey())) {
            Player p = Bukkit.getPlayer((UUID)e.getKey());
            if (p != null) {
               p.hideBossBar((BossBar)e.getValue());
            }

            it.remove();
         }
      }

   }

   private void hideAllBars() {
      for(Map.Entry<UUID, BossBar> e : this.radiusBars.entrySet()) {
         Player p = Bukkit.getPlayer((UUID)e.getKey());
         if (p != null) {
            p.hideBossBar((BossBar)e.getValue());
         }
      }

      this.radiusBars.clear();
   }

   private void detonate(Nuke n, Weapon w) {
      if (this.nukes.isEmpty()) {
         this.hideAllBars();
      } else {
         this.updateBars(w.d("crater-radius", (double)82.0F) + w.d("warning-extra-radius", (double)25.0F), 0);
      }

      World world = n.world;
      Location at = n.at;
      double radius = w.d("crater-radius", (double)82.0F);
      double killRadius = w.d("kill-radius", radius);
      double flashRadius = w.d("flash-radius", (double)240.0F);

      for(Player p : world.getPlayers()) {
         double d = p.getLocation().distance(at);
         if (d <= flashRadius || d <= killRadius) {
            this.flash(p, w);
         }
      }

      for(Player p : world.getPlayers()) {
         double d = p.getLocation().distance(at);
         if (n.sounds && d <= (double)400.0F) {
            p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.MASTER, 4.0F, 0.5F);
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.MASTER, 3.0F, 0.5F);
            p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 4.0F, 0.5F);
         }
      }

      long expiry = System.currentTimeMillis() + 10000L;

      for(Entity e : new ArrayList(world.getNearbyEntities(at, killRadius, (double)320.0F, killRadius))) {
         if (e instanceof LivingEntity le) {
            if (!(e instanceof ArmorStand) && !le.isDead()) {
               if (e instanceof Player) {
                  Player pl = (Player)e;
                  if (pl.getGameMode() == GameMode.SPECTATOR) {
                     continue;
                  }
               }

               double dx = le.getLocation().getX() - at.getX();
               double dz = le.getLocation().getZ() - at.getZ();
               double d = Math.sqrt(dx * dx + dz * dz);
               if (!(d > killRadius)) {
                  if (le instanceof Player) {
                     Player pl = (Player)le;
                     if (pl.getGameMode() == GameMode.CREATIVE) {
                        continue;
                     }

                     this.doomed.put(pl.getUniqueId(), expiry);
                  }

                  le.setNoDamageTicks(0);
                  le.setHealth((double)0.0F);
               }
            }
         }
      }

      this.mushroom(n);
      if (w.b("break-blocks", true)) {
         this.digCrater(n, w);
      }

   }

   private void flash(Player p, Weapon w) {
      Location eye = p.getEyeLocation();

      for(int i = 0; i < 4; ++i) {
         Location l = eye.clone().add(eye.getDirection().multiply(0.6 + (double)i * (double)0.5F));

         try {
            Fx.spawnParticle((Player)p, Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, org.bukkit.Color.WHITE);
         } catch (RuntimeException var7) {
            Fx.spawnParticle((Player)p, Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         }
      }

      String glyph = w.str("flash-glyph", "\uf000");
      Component block = Component.text(glyph.repeat(Math.max(1, w.i("flash-glyph-repeat", 1))), NamedTextColor.WHITE);
      p.showTitle(Title.title(block, Component.empty(), Times.times(Duration.ofMillis(0L), Duration.ofMillis((long)w.i("flash-stay-ms", 600)), Duration.ofMillis((long)w.i("flash-fade-ms", 2500)))));
      if (w.b("sounds", true)) {
         p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, SoundCategory.MASTER, 1.0F, 0.5F);
      }

   }

   private void mushroom(Nuke n) {
      final World world = n.world;
      final Location at = n.at.clone();
      (new BukkitRunnable() {
         int t = 0;

         public void run() {
            if (this.t > 80) {
               this.cancel();
            } else {
               double h = (double)this.t * 1.4;

               for(int i = 0; i < 24; ++i) {
                  double a = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
                  double r = Fx.RNG.nextDouble() * (double)5.0F;
                  Fx.spawnParticle((World)world, Particle.EXPLOSION, at.getX() + Math.cos(a) * r, at.getY() + Fx.RNG.nextDouble() * h, at.getZ() + Math.sin(a) * r, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, (Object)null, true);
               }

               for(int i = 0; i < 36; ++i) {
                  double a = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
                  double r = Fx.RNG.nextDouble() * (double)22.0F;
                  Fx.spawnParticle((World)world, Particle.EXPLOSION, at.getX() + Math.cos(a) * r, at.getY() + h + Fx.RNG.nextDouble() * (double)6.0F - (double)3.0F, at.getZ() + Math.sin(a) * r, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, (Object)null, true);
               }

               if (this.t < 40) {
                  double rr = (double)this.t * 2.2;

                  for(int i = 0; i < 90; ++i) {
                     double a = (Math.PI * 2D) * (double)i / (double)90.0F;
                     Fx.spawnParticle((World)world, Particle.EXPLOSION, at.getX() + Math.cos(a) * rr, at.getY() + (double)1.0F, at.getZ() + Math.sin(a) * rr, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, (Object)null, true);
                  }
               }

               if (this.t == 0) {
                  Fx.spawnParticle((World)world, Particle.EXPLOSION_EMITTER, at.getX(), at.getY() + (double)2.0F, at.getZ(), 12, (double)6.0F, (double)3.0F, (double)6.0F, (double)0.0F, (Object)null, true);
               }

               this.t += 2;
            }
         }
      }).runTaskTimer(this.plugin, 0L, 2L);
   }

   private void digCrater(Nuke n, Weapon w) {
      final World world = n.world;
      final int cx = n.at.getBlockX();
      final int cz = n.at.getBlockZ();
      final int radius = Math.max(8, (int)Math.round(w.d("crater-radius", (double)82.0F)));
      final int depth = Math.max(3, w.i("crater-depth", 50));
      final int up = Math.max(0, w.i("crater-clear-height", 40));
      final double jag = w.d("crater-jaggedness", 0.8);
      final boolean destroyWater = w.b("destroy-water", true);
      boolean custom = false;
      final int perTick = Math.max(50, w.i("columns-per-tick", 300));
      final Set<Material> prot = new HashSet(ALWAYS_PROTECTED);

      for(String s : w.settings.getStringList("protected-blocks")) {
         Material m = Material.matchMaterial(s);
         if (m != null) {
            prot.add(m);
         }
      }

      final List<int[]> cols = new ArrayList();
      int ri = (int)Math.ceil((double)radius * 1.2) + 2;

      for(int dx = -ri; dx <= ri; ++dx) {
         for(int dz = -ri; dz <= ri; ++dz) {
            if (dx * dx + dz * dz <= ri * ri) {
               cols.add(new int[]{dx, dz});
            }
         }
      }

      cols.sort(Comparator.comparingInt((c) -> c[0] * c[0] + c[1] * c[1]));
      double rimStart = 0.84;
      final List<int[]> rim = new ArrayList();
      (new BukkitRunnable() {
         int idx = 0;

         public void run() {
            int done = 0;

            while(this.idx < cols.size() && done < perTick) {
               int[] c = (int[])cols.get(this.idx++);
               ++done;
               int x = cx + c[0];
               int z = cz + c[1];
               double dist = Math.sqrt((double)(c[0] * c[0] + c[1] * c[1]));
               double edge = (double)radius * ((double)1.0F + (NukeRemoteAbilities.smooth((double)x, (double)z, (double)18.0F) - (double)0.5F) * 0.08);
               double t = dist / edge;
               if (t > (double)1.0F && t <= 1.2) {
                  rim.add(c);
               }

               if (!(t > 1.18)) {
                  if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                     world.getChunkAt(x >> 4, z >> 4);
                  }

                  int surface = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                  if (destroyWater) {
                     surface = NukeRemoteAbilities.clearWater(world, x, z, surface);
                  } else if (world.getBlockAt(x, surface, z).isLiquid()) {
                     continue;
                  }

                  if (!(t > 1.07)) {
                     int bowl;
                     if (t <= (double)1.0F) {
                        int bd = (int)Math.round((double)depth * ((double)1.0F - t * t) + (NukeRemoteAbilities.smooth((double)x, (double)z, (double)6.0F) - (double)0.5F) * (double)2.0F * jag);
                        bowl = Math.max(0, bd) == 0 ? surface : surface - bd;
                     } else {
                        bowl = surface;
                     }

                     if (bowl >= surface) {
                        for(int y = surface + 1; y <= surface + 10 && t <= (double)1.0F; ++y) {
                           Block b = world.getBlockAt(x, y, z);
                           if (!b.getType().isAir() && !prot.contains(b.getType()) && !b.isLiquid()) {
                              b.setType(Material.AIR, false);
                           }
                        }
                     } else {
                        int floor = Math.max(world.getMinHeight() + 1, bowl);

                        for(int y = Math.min(world.getMaxHeight() - 1, surface + up); y > floor; --y) {
                           Block b = world.getBlockAt(x, y, z);
                           Material type = b.getType();
                           if (!type.isAir() && !prot.contains(type) && !(type.getHardness() < 0.0F) && type != Material.SPAWNER && type != Material.TRIAL_SPAWNER && !(b.getState(false) instanceof Container)) {
                              b.setType(Material.AIR, false);
                           }
                        }
                     }
                  }
               }
            }

            if (this.idx >= cols.size()) {
               this.cancel();
               NukeRemoteAbilities.this.clearRimFoliage(world, cx, cz, rim, perTick, up);
            }

         }
      }).runTaskTimer(this.plugin, 2L, 1L);
   }

   private static boolean isFoliage(Material m) {
      return Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m) || m == Material.VINE || m == Material.BEE_NEST || m == Material.MANGROVE_ROOTS || m == Material.MUDDY_MANGROVE_ROOTS;
   }

   private void clearRimFoliage(final World world, final int cx, final int cz, final List<int[]> rim, final int perTick, final int up) {
      if (!rim.isEmpty()) {
         (new BukkitRunnable() {
            int idx = 0;

            public void run() {
               int done = 0;

               while(this.idx < rim.size() && done < perTick) {
                  int[] c = (int[])rim.get(this.idx++);
                  ++done;
                  int x = cx + c[0];
                  int z = cz + c[1];
                  if (world.isChunkLoaded(x >> 4, z >> 4)) {
                     int top = Math.min(world.getMaxHeight() - 1, world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES) + Math.max(up, 40));

                     for(int y = top; y > world.getMinHeight(); --y) {
                        Block b = world.getBlockAt(x, y, z);
                        Material m = b.getType();
                        if (!m.isAir()) {
                           if (NukeRemoteAbilities.isFoliage(m)) {
                              b.setType(Material.AIR, false);
                           } else if (m.isSolid() || b.isLiquid()) {
                              break;
                           }
                        }
                     }
                  }
               }

               if (this.idx >= rim.size()) {
                  this.cancel();
               }

            }
         }).runTaskTimer(this.plugin, 1L, 1L);
      }
   }

   private static boolean isWaterStuff(Block b) {
      Material m = b.getType();
      if (m != Material.WATER && m != Material.BUBBLE_COLUMN && m != Material.KELP && m != Material.KELP_PLANT && m != Material.SEAGRASS && m != Material.TALL_SEAGRASS) {
         BlockData var3 = b.getBlockData();
         boolean var10000;
         if (var3 instanceof Waterlogged) {
            Waterlogged wl = (Waterlogged)var3;
            if (wl.isWaterlogged()) {
               var10000 = true;
               return var10000;
            }
         }

         var10000 = false;
         return var10000;
      } else {
         return true;
      }
   }

   private static int clearWater(World world, int x, int z, int from) {
      int y;
      for(y = from; y < world.getMaxHeight() - 1 && isWaterStuff(world.getBlockAt(x, y + 1, z)); ++y) {
      }

      for(int min = world.getMinHeight(); y > min; --y) {
         Block b = world.getBlockAt(x, y, z);
         if (b.getType() != Material.WATER && b.getType() != Material.BUBBLE_COLUMN && b.getType() != Material.KELP && b.getType() != Material.KELP_PLANT && b.getType() != Material.SEAGRASS && b.getType() != Material.TALL_SEAGRASS) {
            BlockData var8 = b.getBlockData();
            if (var8 instanceof Waterlogged) {
               Waterlogged wl = (Waterlogged)var8;
               if (wl.isWaterlogged()) {
                  wl.setWaterlogged(false);
                  b.setBlockData(wl, false);
                  break;
               }
            }

            if (b.getType() != Material.LAVA) {
               break;
            }

            b.setType(Material.AIR, false);
         } else {
            b.setType(Material.AIR, false);
         }
      }

      return y;
   }

   private static Material pick(Material[] arr) {
      return arr[Fx.RNG.nextInt(arr.length)];
   }

   private static double smooth(double x, double z, double scale) {
      double fx = x / scale;
      double fz = z / scale;
      int x0 = (int)Math.floor(fx);
      int z0 = (int)Math.floor(fz);
      double tx = fx - (double)x0;
      double tz = fz - (double)z0;
      tx = tx * tx * ((double)3.0F - (double)2.0F * tx);
      tz = tz * tz * ((double)3.0F - (double)2.0F * tz);
      double a = noise(x0, z0);
      double b = noise(x0 + 1, z0);
      double c = noise(x0, z0 + 1);
      double d = noise(x0 + 1, z0 + 1);
      double top = a + (b - a) * tx;
      double bot = c + (d - c) * tx;
      return top + (bot - top) * tz;
   }

   private static double noise(int x, int z) {
      long h = (long)x * 73856093L ^ (long)z * 19349663L;
      h ^= h >>> 13;
      h *= 1540483477L;
      h ^= h >>> 15;
      return (double)(h & 65535L) / (double)65535.0F;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDeath(PlayerDeathEvent e) {
      Player p = e.getEntity();
      Long until = (Long)this.doomed.remove(p.getUniqueId());
      if (until != null && System.currentTimeMillis() <= until) {
         Weapon w = this.plugin.weapons().get("nuke_remote");
         String template = w == null ? "&c%victim% was evaporated by a Nuke" : w.str("death-message", "&c%victim% was evaporated by a Nuke");
         e.deathMessage(Text.parse(template).replaceText((b) -> b.matchLiteral("%victim%").replacement(p.name())));
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      BossBar bar = (BossBar)this.radiusBars.remove(e.getPlayer().getUniqueId());
      if (bar != null) {
         e.getPlayer().hideBossBar(bar);
      }

      this.doomed.remove(e.getPlayer().getUniqueId());
   }

   public void shutdown() {
      for(Nuke n : this.nukes) {
         if (n.task != null) {
            n.task.cancel();
         }
      }

      this.nukes.clear();
      this.hideAllBars();
   }

   static {
      ALWAYS_PROTECTED = Set.of(Material.BEDROCK, Material.END_PORTAL, Material.END_PORTAL_FRAME, Material.BARRIER, Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK, Material.STRUCTURE_BLOCK, Material.JIGSAW, Material.END_GATEWAY, Material.NETHER_PORTAL);
      FLOOR = new Material[]{Material.GRAVEL, Material.GRAVEL, Material.GRAVEL, Material.COBBLESTONE, Material.COBBLESTONE, Material.STONE, Material.ANDESITE, Material.DEEPSLATE, Material.COBBLED_DEEPSLATE, Material.BLACKSTONE, Material.TUFF, Material.GRAVEL};
      RIM = new Material[]{Material.TERRACOTTA, Material.RED_TERRACOTTA, Material.BROWN_TERRACOTTA, Material.COARSE_DIRT, Material.RED_TERRACOTTA, Material.BROWN_TERRACOTTA, Material.NETHERRACK, Material.MAGMA_BLOCK};
      CHAT_RED = NamedTextColor.RED;
   }

   private final class Nuke {
      final Player owner;
      final World world;
      final Location at;
      final long endMs;
      final long totalMs;
      BukkitRunnable task;
      boolean sounds = true;
      boolean onlyInRadius = false;
      double msgRadius = (double)80.0F;

      Nuke(Player owner, Location at, long totalMs) {
         this.owner = owner;
         this.world = at.getWorld();
         this.at = at;
         this.totalMs = totalMs;
         this.endMs = System.currentTimeMillis() + totalMs;
      }
   }
}
