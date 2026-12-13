package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class WindweaverAbilities {
   public static final String ID = "windweaver";
   private static final String LEAP_KEY = "windweaver_leap";
   private static final String BURST_KEY = "windweaver_burst";
   private final AltarSMP plugin;
   private final Map<UUID, Charge> charges = new HashMap();
   private final Map<UUID, BukkitRunnable> trails = new HashMap();
   private final Map<UUID, BukkitRunnable> barClears = new HashMap();

   public WindweaverAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void shutdown() {
      for(Charge c : new ArrayList(this.charges.values())) {
         if (c.task != null) {
            c.task.cancel();
         }
      }

      this.charges.clear();

      for(BukkitRunnable r : new ArrayList(this.trails.values())) {
         r.cancel();
      }

      this.trails.clear();

      for(BukkitRunnable r : new ArrayList(this.barClears.values())) {
         r.cancel();
      }

      this.barClears.clear();
   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      Charge c = (Charge)this.charges.remove(id);
      if (c != null && c.task != null) {
         c.task.cancel();
      }

      BukkitRunnable t = (BukkitRunnable)this.trails.remove(id);
      if (t != null) {
         t.cancel();
      }

      BukkitRunnable b = (BukkitRunnable)this.barClears.remove(id);
      if (b != null) {
         b.cancel();
      }

   }

   private boolean holding(Player p) {
      Weapon w = this.plugin.weapons().held(p);
      return w != null && w.id.equals("windweaver");
   }

   public void onRightClick(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         this.leap(p, w);
      }
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         if (!this.charges.containsKey(p.getUniqueId())) {
            if (this.plugin.cooldowns().ready(p, "windweaver_burst")) {
               this.startCharge(p, w);
            }
         }
      }
   }

   private void leap(final Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "windweaver_leap")) {
         final UUID id = p.getUniqueId();
         World world = p.getWorld();
         this.plugin.cooldowns().start(p, "windweaver_leap", "&f&lWind Leap", Color.YELLOW, w.ticks("leap-cooldown-seconds", (double)15.0F));
         Vector dir = p.getLocation().getDirection().normalize();
         Vector v = dir.clone().multiply(w.d("leap-velocity", 1.6));
         double minY = w.d("leap-min-y", 0.3);
         if (v.getY() < minY) {
            v.setY(minY);
         }

         Fx.sound(p.getLocation(), "entity.wind_charge.wind_burst", 1.0F, 0.8F);
         p.setVelocity(v);
         p.setFallDistance(0.0F);
         int speedTicks = Math.max(1, w.ticks("leap-speed-seconds", (double)3.0F));
         int speedAmp = Math.max(0, w.i("leap-speed-amplifier", 3));
         p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, speedTicks, speedAmp, false, false, true));
         Location at = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);

         for(int i = 0; i < 5; ++i) {
            Location pt = at.clone().add((Fx.RNG.nextDouble() - (double)0.5F) * (double)0.5F, (Fx.RNG.nextDouble() - (double)0.5F) * (double)0.5F, (Fx.RNG.nextDouble() - (double)0.5F) * (double)0.5F);
            Fx.spawnParticle((World)world, Particle.GUST, pt, 1, 0.02, 0.02, 0.02, (double)0.0F);
         }

         BukkitRunnable old = (BukkitRunnable)this.trails.remove(id);
         if (old != null) {
            old.cancel();
         }

         BukkitRunnable trail = new BukkitRunnable() {
            int age;

            public void run() {
               ++this.age;
               if (p.isOnline() && !p.isDead() && this.age <= 200) {
                  if (this.age > 5 && WindweaverAbilities.isGrounded(p)) {
                     WindweaverAbilities.this.trails.remove(id);
                     this.cancel();
                  } else {
                     Location loc = p.getLocation().add((double)0.0F, 0.95, (double)0.0F);
                     Vector back = p.getLocation().getDirection().normalize().multiply(-0.3);
                     Location tail = loc.clone().add(back);
                     World wd = tail.getWorld();
                     if (wd != null) {
                        Fx.spawnParticle((World)wd, Particle.CLOUD, tail, 2, 0.15, 0.12, 0.15, 0.01);
                        Fx.spawnParticle((World)wd, Particle.SMALL_GUST, tail, 1, 0.1, 0.1, 0.1, 0.01);
                     }
                  }
               } else {
                  WindweaverAbilities.this.trails.remove(id);
                  this.cancel();
               }
            }
         };
         this.trails.put(id, trail);
         trail.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private static boolean isGrounded(Player p) {
      return p.isOnGround();
   }

   private void startCharge(final Player p, final Weapon w) {
      final UUID id = p.getUniqueId();
      final Charge c = new Charge();
      this.charges.put(id, c);
      Fx.sound(p.getLocation(), "entity.breeze.inhale", 1.0F, 0.8F);
      final double chargeTicks = Math.max((double)1.0F, w.d("burst-charge-seconds", (double)5.0F) * (double)20.0F);
      final int waitTicks = Math.max(0, w.i("burst-crouch-wait-ticks", 10));
      final int particles = Math.max(0, w.i("burst-charge-particles", 25));
      c.task = new BukkitRunnable() {
         public void run() {
            if (p.isOnline() && !p.isDead() && WindweaverAbilities.this.holding(p)) {
               if (p.isSneaking()) {
                  c.crouched = true;
                  ++c.ticks;
                  if (c.percent < 100) {
                     c.progress = Math.min((double)100.0F, c.progress + (double)100.0F / chargeTicks);
                     c.percent = (int)Math.min((double)100.0F, Math.floor(c.progress + 1.0E-9));
                     if (c.ticks % 12 == 0) {
                        Fx.sound(p.getLocation(), "entity.breeze.idle_ground", 1.0F, 1.2F);
                     }

                     WindweaverAbilities.this.chargeParticles(p, particles);
                  }

                  WindweaverAbilities.this.bar(p, c.percent);
               } else if (!c.crouched) {
                  if (++c.waited > waitTicks) {
                     WindweaverAbilities.this.charges.remove(id);
                     this.cancel();
                  }
               } else {
                  WindweaverAbilities.this.charges.remove(id);
                  this.cancel();
                  WindweaverAbilities.this.release(p, w, c);
               }

            } else {
               WindweaverAbilities.this.charges.remove(id);
               this.cancel();
               if (p.isOnline()) {
                  WindweaverAbilities.this.clearBar(p);
               }

            }
         }
      };
      c.task.runTaskTimer(this.plugin, 0L, 1L);
   }

   private void chargeParticles(Player p, int count) {
      Location base = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
      World world = base.getWorld();
      if (world != null) {
         for(int i = 0; i < count; ++i) {
            double r = 1.6 + Fx.RNG.nextDouble();
            double theta = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
            double phi = Math.acos(Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F);
            Location pt = base.clone().add(r * Math.sin(phi) * Math.cos(theta), r * Math.sin(phi) * Math.sin(theta), r * Math.cos(phi));
            Fx.spawnParticle((World)world, Particle.SMALL_GUST, pt, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            if (Fx.RNG.nextDouble() < 0.08) {
               Fx.spawnParticle((World)world, Particle.CLOUD, pt, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }
         }

      }
   }

   private void release(Player p, Weapon w, Charge c) {
      int percent = Math.max(0, Math.min(100, c.percent));
      int minPercent = w.i("burst-min-charge-percent", 5);
      if (percent < minPercent) {
         p.sendActionBar(Text.parse("&cCharge longer for Wind Burst!"));
         this.clearBarLater(p, 20L);
      } else {
         double power = (double)percent / (double)100.0F;
         double cdMin = w.d("burst-cooldown-min-seconds", (double)15.0F);
         double cdMax = w.d("burst-cooldown-max-seconds", (double)30.0F);
         this.plugin.cooldowns().start(p, "windweaver_burst", "&f&lWind Burst", Color.YELLOW, (int)Math.round((cdMin + (cdMax - cdMin) * power) * (double)20.0F));
         double knockback = w.d("burst-knockback", 3.6);
         double upward = w.d("burst-upward", 1.2);
         double radius = Math.max((double)1.0F, w.d("burst-radius", (double)25.0F));
         int cloudMax = Math.max(0, w.i("burst-cloud-particles", 1200));
         Location center = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
         World world = center.getWorld();
         if (world != null) {
            Fx.sound(center, "entity.wind_charge.wind_burst", 1.0F, 0.8F);
            int n = Math.max(80, (int)((double)cloudMax * power));

            for(int i = 0; i < n; ++i) {
               double theta = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
               double phi = Math.acos(Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F);
               double speed = (0.35 + Fx.RNG.nextDouble() * 0.85) * (0.8 + power * 1.8);
               double dx = Math.sin(phi) * Math.cos(theta) * speed;
               double dy = Math.sin(phi) * Math.sin(theta) * speed;
               double dz = Math.cos(phi) * speed;
               Fx.spawnParticle((World)world, Particle.CLOUD, center, 0, dx, dy, dz, (double)1.0F);
            }

            for(Entity e : world.getNearbyEntities(center, radius, radius, radius)) {
               if (Fx.valid(p, e)) {
                  LivingEntity le = (LivingEntity)e;
                  double dist = le.getLocation().distance(center);
                  double factor = Math.max((double)0.0F, (double)1.0F - dist / radius) * power;
                  if (!(factor <= (double)0.0F)) {
                     Vector away = le.getLocation().toVector().subtract(center.toVector());
                     if (away.lengthSquared() == (double)0.0F) {
                        away = new Vector(0, 1, 0);
                     } else {
                        away.normalize();
                     }

                     Vector kb = away.multiply(knockback * factor);
                     kb.setY(upward * factor + 0.35);
                     le.setVelocity(le.getVelocity().add(kb));
                  }
               }
            }

            this.bar(p, percent);
            this.clearBarLater(p, 20L);
         }
      }
   }

   private void bar(Player p, int percent) {
      int filled = Math.max(0, Math.min(10, percent / 10));
      StringBuilder bars = new StringBuilder();

      for(int i = 0; i < 10; ++i) {
         bars.append(i < filled ? "&a&l|" : "&c&l|");
      }

      String text = percent >= 100 ? "&a&l100%" : (percent < 30 ? "&c" + percent + "%" : "&a" + percent + "%");
      p.sendActionBar(Text.parse(text + " " + String.valueOf(bars)));
   }

   private void clearBar(Player p) {
      p.sendActionBar(Text.parse(" "));
   }

   private void clearBarLater(final Player p, long ticks) {
      final UUID id = p.getUniqueId();
      BukkitRunnable old = (BukkitRunnable)this.barClears.remove(id);
      if (old != null) {
         old.cancel();
      }

      BukkitRunnable r = new BukkitRunnable() {
         public void run() {
            WindweaverAbilities.this.barClears.remove(id);
            if (p.isOnline()) {
               WindweaverAbilities.this.clearBar(p);
            }

         }
      };
      this.barClears.put(id, r);
      r.runTaskLater(this.plugin, ticks);
   }

   private static final class Charge {
      BukkitRunnable task;
      double progress;
      int percent;
      int ticks;
      boolean crouched;
      int waited;
   }
}
