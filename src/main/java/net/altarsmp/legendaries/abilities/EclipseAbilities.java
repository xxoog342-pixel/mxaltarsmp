package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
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
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public final class EclipseAbilities implements Listener {
   public static final String ID = "eclipse_sword";
   private static final int ORANGE = 16747546;
   private final AltarSMP plugin;
   private final Map<UUID, BukkitRunnable> infernos = new HashMap();
   private final Map<UUID, BukkitRunnable> leapCharges = new HashMap();
   private final Map<UUID, BukkitRunnable> leapFlights = new HashMap();
   private final Map<UUID, Shadow> shadows = new HashMap();
   private final Set<Salvo> salvos = new HashSet();
   private BukkitTask ticker;

   public EclipseAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
      this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::updateModels, 20L, 20L);
   }

   public void shutdown() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      for(BukkitRunnable r : new ArrayList(this.infernos.values())) {
         r.cancel();
      }

      this.infernos.clear();

      for(BukkitRunnable r : new ArrayList(this.leapCharges.values())) {
         r.cancel();
      }

      this.leapCharges.clear();

      for(BukkitRunnable r : new ArrayList(this.leapFlights.values())) {
         r.cancel();
      }

      this.leapFlights.clear();

      for(UUID id : new ArrayList(this.shadows.keySet())) {
         this.endShadow(id, Bukkit.getPlayer(id), false);
      }

      this.shadows.clear();

      for(Salvo s : new ArrayList(this.salvos)) {
         s.cancel();
      }

      this.salvos.clear();
   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      BukkitRunnable r = (BukkitRunnable)this.infernos.remove(id);
      if (r != null) {
         r.cancel();
      }

      r = (BukkitRunnable)this.leapCharges.remove(id);
      if (r != null) {
         r.cancel();
      }

      r = (BukkitRunnable)this.leapFlights.remove(id);
      if (r != null) {
         r.cancel();
      }

      this.endShadow(id, p, false);
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("eclipse_sword");
   }

   public boolean isNight(World world, Weapon w) {
      if (world.getEnvironment() != Environment.NORMAL) {
         return w != null && w.b("other-dimension-night", false);
      } else {
         long t = world.getTime() % 24000L;
         long from = w == null ? 13000L : (long)w.i("night-start-tick", 13000);
         long to = w == null ? 23999L : (long)w.i("night-end-tick", 23999);
         return t >= from && t <= to;
      }
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         boolean night = this.isNight(p.getWorld(), w);
         boolean sneak = p.isSneaking();
         if (night) {
            if (sneak) {
               this.shadows(p, w);
            } else {
               this.stars(p, w);
            }
         } else if (sneak) {
            this.startLeapCharge(p, w);
         } else {
            this.inferno(p, w);
         }

      }
   }

   private void inferno(final Player p, final Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.infernos.containsKey(id) && this.plugin.cooldowns().ready(p, "eclipse_inferno")) {
         this.plugin.cooldowns().start(p, "eclipse_inferno", "&e&lSolar Inferno", Color.YELLOW, w.ticks("inferno-cooldown-seconds", (double)40.0F));
         final int delay = Math.max(1, w.ticks("inferno-delay-seconds", (double)3.0F));
         Fx.sound(p, "entity.tnt.primed", 1.0F, 1.0F);
         BukkitRunnable task = new BukkitRunnable() {
            int age;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  if (this.age >= delay) {
                     EclipseAbilities.this.infernos.remove(id);
                     this.cancel();
                     EclipseAbilities.this.releaseInferno(p, w);
                  } else {
                     EclipseAbilities.this.chargeSpiral(p, this.age, delay);
                     ++this.age;
                  }
               } else {
                  EclipseAbilities.this.infernos.remove(id);
                  this.cancel();
               }
            }
         };
         this.infernos.put(id, task);
         task.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void chargeSpiral(Player p, int age, int delay) {
      World world = p.getWorld();
      Location feet = p.getLocation().add((double)0.0F, 0.05, (double)0.0F);
      double pct = (double)age / (double)delay;
      Fx.spawnParticle(world, Particle.FLAME, feet, 2 + (int)Math.round(pct * (double)4.0F), (double)0.25F, 0.02, (double)0.25F, 0.01);
      if (age % 2 == 0) {
         Fx.spawnParticle((World)world, Particle.SMOKE, feet, 1, (double)0.25F, 0.02, (double)0.25F, 0.01);
      }

      if (age % 4 == 0) {
         Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, feet, 1, 0.2, 0.02, 0.2, 0.01);
      }

   }

   private void releaseInferno(final Player p, Weapon w) {
      final World world = p.getWorld();
      final Location c = p.getLocation().add((double)0.0F, 0.2, (double)0.0F);
      final double radius = Math.max((double)1.0F, w.d("inferno-radius", (double)8.0F));
      final double damage = w.d("inferno-damage", (double)8.0F);
      final int fire = w.ticks("inferno-fire-seconds", (double)3.0F);
      final int waveTicks = Math.max(1, w.i("inferno-wave-ticks", 10));
      final double knock = w.d("inferno-knockback", 0.8);
      Fx.sound(c, "entity.generic.explode", 1.5F, 0.8F);
      Fx.sound(c, "entity.blaze.shoot", 1.5F, 0.6F);
      this.solarBurst(c, radius);
      final Set<UUID> hit = new HashSet();
      (new BukkitRunnable() {
         int t;

         public void run() {
            double cur = radius * (double)(this.t + 1) / (double)waveTicks;
            int points = (int)Math.max((double)10.0F, cur * (double)4.0F);

            for(int i = 0; i < points; ++i) {
               double a = (Math.PI * 2D) * (double)i / (double)points + (double)this.t * 0.3;
               Location at = c.clone().add(Math.cos(a) * cur, 0.15 + Fx.RNG.nextDouble() * 0.4, Math.sin(a) * cur);
               Fx.spawnParticle((World)world, Particle.FLAME, at, 1, 0.05, 0.15, 0.05, 0.02);
               if (i % 8 == 0) {
                  Fx.spawnParticle((World)world, Particle.SMOKE, at.clone().add((double)0.0F, 0.3, (double)0.0F), 1, 0.05, 0.05, 0.05, 0.01);
               }
            }

            for(Entity e : world.getNearbyEntities(c, cur, (double)4.0F, cur)) {
               if (Fx.valid(p, e) && !hit.contains(e.getUniqueId()) && !(e.getLocation().distanceSquared(c) > cur * cur)) {
                  hit.add(e.getUniqueId());
                  LivingEntity le = (LivingEntity)e;
                  Fx.pierce(le, damage, p);
                  le.setFireTicks(Math.max(le.getFireTicks(), fire));
                  Vector kb = le.getLocation().toVector().subtract(c.toVector()).setY(0);
                  if (kb.lengthSquared() < 1.0E-4) {
                     kb = new Vector(0, 0, 0);
                  } else {
                     kb.normalize().multiply(knock);
                  }

                  kb.setY(0.45);
                  le.setVelocity(kb);
                  Fx.spawnParticle((World)world, Particle.FLAME, le.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 15, 0.3, 0.4, 0.3, 0.05);
                  EclipseAbilities.this.burnColumn(le, fire);
               }
            }

            ++this.t;
            if (this.t >= waveTicks) {
               this.cancel();
            }

         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void solarBurst(final Location c, double radius) {
      final World world = c.getWorld();
      if (world != null) {
         final double spread = Math.min(3.2, 1.2 + radius * (double)0.25F);
         (new BukkitRunnable() {
            int t;

            public void run() {
               for(int i = 0; i < 2; ++i) {
                  Location at = c.clone().add((Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * spread, 0.6 + Fx.RNG.nextDouble() * 1.8, (Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * spread);
                  Fx.spawnParticle((World)world, Particle.EXPLOSION, at, 0, (double)1.0F + Fx.RNG.nextDouble() * (double)2.5F, (double)0.0F, (double)0.0F, (double)1.0F);
               }

               ++this.t;
               if (this.t >= 5) {
                  this.cancel();
               }

            }
         }).runTaskTimer(this.plugin, 0L, 1L);
         Location mid = c.clone().add((double)0.0F, (double)1.0F, (double)0.0F);

         for(int i = 0; i < 150; ++i) {
            Vector d = new Vector(Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian() * 0.8 + (double)0.25F, Fx.RNG.nextGaussian());
            if (!(d.lengthSquared() < 1.0E-6)) {
               d.normalize();
               Fx.spawnParticle((World)world, Particle.FLAME, mid, 0, d.getX(), d.getY(), d.getZ(), 0.12 + Fx.RNG.nextDouble() * 0.38);
            }
         }

         Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, mid, 60, (double)0.5F, (double)0.5F, (double)0.5F, 0.22);
         Fx.spawnParticle((World)world, Particle.LAVA, mid, 14, spread * (double)0.5F, 0.4, spread * (double)0.5F, (double)0.0F);
         Fx.spawnParticle((World)world, Particle.SMOKE, mid, 24, spread * 0.4, (double)0.5F, spread * 0.4, 0.08);
         Fx.spawnParticle((World)world, Particle.GUST, c.clone().add((double)0.0F, (double)0.5F, (double)0.0F), 3, (double)0.5F, 0.1, (double)0.5F, (double)0.0F);
      }
   }

   private void burnColumn(final LivingEntity le, int fireTicks) {
      final int total = Math.max(20, Math.min(fireTicks, 100));
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (le.isValid() && !le.isDead() && this.t < total) {
               World world = le.getWorld();
               Location l = le.getLocation();
               double h = Math.max((double)1.0F, le.getHeight());
               Fx.spawnParticle((World)world, Particle.FLAME, l.clone().add((double)0.0F, h * (double)0.5F, (double)0.0F), 3, (double)0.25F, h * 0.45, (double)0.25F, 0.01);
               if (this.t % 3 == 0) {
                  Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, l.clone().add((double)0.0F, h * 0.4, (double)0.0F), 1, 0.2, h * 0.4, 0.2, 0.01);
               }

               this.t += 2;
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 2L);
   }

   private void startLeapCharge(final Player p, final Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.leapCharges.containsKey(id) && !this.leapFlights.containsKey(id) && this.plugin.cooldowns().ready(p, "eclipse_leap")) {
         final double maxSec = Math.max((double)0.5F, w.d("leap-max-charge-seconds", (double)3.0F));
         final double minSec = w.d("leap-min-charge-seconds", 0.4);
         final long start = System.currentTimeMillis();
         Fx.sound(p.getLocation(), "entity.tnt.primed", 1.0F, 1.0F);
         BukkitRunnable task = new BukkitRunnable() {
            int age;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  double secs = (double)(System.currentTimeMillis() - start) / (double)1000.0F;
                  double pct = Math.min((double)1.0F, secs / maxSec);
                  if (this.age >= 2 && !p.isSneaking()) {
                     EclipseAbilities.this.leapCharges.remove(id);
                     this.cancel();
                     EclipseAbilities.this.releaseLeap(p, w, secs, pct, minSec);
                  } else {
                     EclipseAbilities.this.chargeSphere(p, pct);
                     ++this.age;
                  }
               } else {
                  EclipseAbilities.this.leapCharges.remove(id);
                  this.cancel();
               }
            }
         };
         this.leapCharges.put(id, task);
         task.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void chargeSphere(Player p, double pct) {
      World world = p.getWorld();
      Location c = p.getLocation().add((double)0.0F, 0.9, (double)0.0F);
      double r = 0.8 + pct * (double)1.0F;
      int n = 4 + (int)(pct * (double)10.0F);

      for(int i = 0; i < n; ++i) {
         double theta = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
         double phi = Math.acos((double)2.0F * Fx.RNG.nextDouble() - (double)1.0F);
         Location at = c.clone().add(r * Math.sin(phi) * Math.cos(theta), r * Math.cos(phi), r * Math.sin(phi) * Math.sin(theta));
         Fx.spawnParticle((World)world, Particle.FLAME, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.02);
         if (i % 3 == 0) {
            Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.02);
         }
      }

   }

   private void releaseLeap(final Player p, final Weapon w, double secs, final double pct, double minSec) {
      if (!(secs < minSec)) {
         final UUID id = p.getUniqueId();
         double cdMin = w.d("leap-cooldown-min-seconds", (double)15.0F);
         double cdMax = w.d("leap-cooldown-max-seconds", (double)30.0F);
         this.plugin.cooldowns().start(p, "eclipse_leap", "&e&lSolar Leap", Color.YELLOW, (int)Math.round((cdMin + (cdMax - cdMin) * pct) * (double)20.0F));
         double sMin = w.d("leap-min-speed", (double)1.0F);
         double sMax = w.d("leap-max-speed", 2.2);
         double speed = sMin + pct * (sMax - sMin);
         Vector dir = p.getEyeLocation().getDirection();
         Vector v = (new Vector(dir.getX(), Math.max(dir.getY(), w.d("leap-min-lift", 0.3)), dir.getZ())).normalize().multiply(speed);
         p.setVelocity(v);
         p.setFallDistance(0.0F);
         final World world = p.getWorld();
         Fx.sound(p.getLocation(), "entity.breeze.jump", 1.5F, 1.2F);
         Fx.sound(p.getLocation(), "entity.blaze.shoot", 1.0F, 0.8F);
         Fx.spawnParticle((World)world, Particle.FLAME, p.getLocation().add((double)0.0F, 0.3, (double)0.0F), 40, (double)0.5F, 0.2, (double)0.5F, 0.08);
         final double hitDamage = w.d("leap-hit-damage", (double)4.0F);
         final int maxAge = Math.max(20, w.i("leap-max-flight-ticks", 100));
         final Set<UUID> hit = new HashSet();
         BukkitRunnable flight = new BukkitRunnable() {
            int age;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  p.setFallDistance(0.0F);
                  EclipseAbilities.this.leapAura(world, p.getLocation().add((double)0.0F, 0.9, (double)0.0F));

                  for(Entity e : p.getNearbyEntities(1.2, 1.2, 1.2)) {
                     if (Fx.valid(p, e) && hit.add(e.getUniqueId())) {
                        LivingEntity le = (LivingEntity)e;
                        Fx.pierce(le, hitDamage, p);
                        Fx.spawnParticle((World)world, Particle.CRIT, le.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 15, 0.3, 0.4, 0.3, 0.1);
                     }
                  }

                  boolean landed = this.age >= 4 && EclipseAbilities.isGrounded(p);
                  if (landed) {
                     EclipseAbilities.this.leapFlights.remove(id);
                     this.cancel();
                     EclipseAbilities.this.land(p, w, pct);
                  } else if (this.age >= maxAge) {
                     EclipseAbilities.this.leapFlights.remove(id);
                     this.cancel();
                  } else {
                     ++this.age;
                  }
               } else {
                  EclipseAbilities.this.leapFlights.remove(id);
                  this.cancel();
               }
            }
         };
         this.leapFlights.put(id, flight);
         flight.runTaskTimer(this.plugin, 2L, 1L);
      }
   }

   private void leapAura(World world, Location c) {
      double r = 1.3;
      int n = 22;

      for(int i = 0; i < 22; ++i) {
         double theta = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
         double phi = Math.acos((double)2.0F * Fx.RNG.nextDouble() - (double)1.0F);
         Location at = c.clone().add(1.3 * Math.sin(phi) * Math.cos(theta), 1.3 * Math.cos(phi), 1.3 * Math.sin(phi) * Math.sin(theta));
         Particle type = i % 6 == 0 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME;
         Fx.spawnParticle((World)world, type, at, 1, 0.05, 0.05, 0.05, 0.01);
      }

   }

   private static boolean isGrounded(Player p) {
      return p.isOnGround() || p.isInWater() || p.isInLava();
   }

   private void land(Player p, Weapon w, double pct) {
      World world = p.getWorld();
      Location c = p.getLocation();
      double radius = w.d("leap-land-radius-min", (double)3.5F) + pct * (w.d("leap-land-radius-max", (double)6.5F) - w.d("leap-land-radius-min", (double)3.5F));
      double damage = w.d("leap-land-damage-min", (double)4.0F) + pct * (w.d("leap-land-damage-max", (double)10.0F) - w.d("leap-land-damage-min", (double)4.0F));
      p.setFallDistance(0.0F);
      Fx.spawnParticle((World)world, Particle.FLAME, c.clone().add((double)0.0F, 0.3, (double)0.0F), 80, radius * 0.35, 0.2, radius * 0.35, 0.12);
      Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, c.clone().add((double)0.0F, 0.3, (double)0.0F), 30, radius * 0.3, 0.2, radius * 0.3, 0.08);
      Fx.spawnParticle((World)world, Particle.LAVA, c.clone().add((double)0.0F, (double)0.5F, (double)0.0F), 20, radius * 0.3, 0.2, radius * 0.3, (double)0.0F);

      for(Entity e : p.getNearbyEntities(radius, radius, radius)) {
         if (Fx.valid(p, e)) {
            LivingEntity le = (LivingEntity)e;
            if (!(le.getLocation().distanceSquared(c) > radius * radius)) {
               Fx.pierce(le, damage, p);
               Vector kb = le.getLocation().toVector().subtract(c.toVector()).setY(0);
               if (kb.lengthSquared() < 1.0E-4) {
                  kb = new Vector(0, 0, 0);
               } else {
                  kb.normalize().multiply(0.9);
               }

               kb.setY(0.6);
               le.setVelocity(kb);
            }
         }
      }

   }

   private void stars(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "eclipse_stars")) {
         this.plugin.cooldowns().start(p, "eclipse_stars", "&f&lMoonlit Stars", Color.YELLOW, w.ticks("stars-cooldown-seconds", (double)40.0F));
         Fx.sound(p, "entity.evoker.cast_spell", 1.0F, 1.6F);
         Fx.sound(p, "block.amethyst_block.resonate", 1.0F, 1.5F);
         Salvo s = new Salvo(p, w);
         this.salvos.add(s);
         s.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void shadows(final Player p, Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.shadows.containsKey(id) && this.plugin.cooldowns().ready(p, "eclipse_shadows")) {
         this.plugin.cooldowns().start(p, "eclipse_shadows", "&f&lMoonlit Shadows", Color.YELLOW, w.ticks("shadows-cooldown-seconds", (double)30.0F));
         final int duration = Math.max(1, w.ticks("shadows-duration-seconds", (double)4.0F));
         this.shadowBurst(p.getLocation());
         Fx.sound(p.getLocation(), "entity.enderman.teleport", 1.0F, 0.8F);
         Fx.sound(p.getLocation(), "item.chorus_fruit.teleport", 1.0F, 0.6F);
         Shadow sh = new Shadow();
         this.shadows.put(id, sh);

         for(Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(p)) {
               other.hidePlayer(this.plugin, p);
               sh.hiddenFrom.add(other.getUniqueId());
            }
         }

         sh.task = new BukkitRunnable() {
            int age;

            public void run() {
               if (p.isOnline() && !p.isDead() && this.age < duration) {
                  p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 5, 0, false, false, false));
                  if (this.age % 10 == 0) {
                     p.sendActionBar(KnightfallAbilities.invisibleBar());
                  }

                  ++this.age;
               } else {
                  EclipseAbilities.this.endShadow(id, p, p.isOnline() && !p.isDead());
               }
            }
         };
         sh.task.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   public boolean reveal(Player p) {
      if (!this.shadows.containsKey(p.getUniqueId())) {
         return false;
      } else {
         this.endShadow(p.getUniqueId(), p, false);
         return true;
      }
   }

   private void endShadow(UUID id, Player p, boolean effects) {
      Shadow sh = (Shadow)this.shadows.remove(id);
      if (sh != null) {
         if (sh.task != null) {
            sh.task.cancel();
         }

         for(UUID vid : sh.hiddenFrom) {
            Player viewer = Bukkit.getPlayer(vid);
            if (viewer != null && p != null) {
               viewer.showPlayer(this.plugin, p);
            }
         }

         if (p != null) {
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
            if (effects) {
               this.shadowBurst(p.getLocation());
               Fx.sound(p.getLocation(), "entity.enderman.teleport", 1.0F, 1.2F);
            }

         }
      }
   }

   private void shadowBurst(Location l) {
      World world = l.getWorld();
      if (world != null) {
         Fx.spawnParticle((World)world, Particle.SQUID_INK, l.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 40, 0.4, 0.7, 0.4, 0.05);
         Fx.spawnParticle((World)world, Particle.DUST, l.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 40, (double)0.5F, 0.8, (double)0.5F, (double)0.0F, new Particle.DustOptions(org.bukkit.Color.fromRGB(657940), 2.2F));
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player joining = e.getPlayer();

      for(Map.Entry<UUID, Shadow> en : this.shadows.entrySet()) {
         Player cloaked = Bukkit.getPlayer((UUID)en.getKey());
         if (cloaked != null && !cloaked.equals(joining)) {
            joining.hidePlayer(this.plugin, cloaked);
            ((Shadow)en.getValue()).hiddenFrom.add(joining.getUniqueId());
         }
      }

   }

   private void updateModels() {
      Weapon w = this.weapon();
      if (w != null) {
         String day = w.str("day-item-model", "");
         String night = w.str("night-item-model", "");
         NamespacedKey dayKey = !day.isBlank() && !night.isBlank() ? NamespacedKey.fromString(day) : null;
         NamespacedKey nightKey = !day.isBlank() && !night.isBlank() ? NamespacedKey.fromString(night) : null;
         float dayCmd = (float)w.d("day-custom-model-data", (double)-1.0F);
         float nightCmd = (float)w.d("night-custom-model-data", (double)-1.0F);
         boolean useModel = dayKey != null && nightKey != null;
         boolean useCmd = dayCmd >= 0.0F && nightCmd >= 0.0F;
         if (useModel || useCmd) {
            for(Player p : Bukkit.getOnlinePlayers()) {
               boolean nightNow = this.isNight(p.getWorld(), w);

               for(ItemStack it : p.getInventory().getContents()) {
                  if (it != null && !it.getType().isAir()) {
                     Weapon held = this.plugin.weapons().fromItem(it);
                     if (held != null && held.id.equals("eclipse_sword")) {
                        ItemMeta meta = it.getItemMeta();
                        if (meta != null) {
                           NamespacedKey wantModel = useModel ? (nightNow ? nightKey : dayKey) : null;
                           float wantCmd = nightNow ? nightCmd : dayCmd;
                           boolean modelDiffers = wantModel != null && !wantModel.equals(meta.getItemModel());
                           boolean cmdDiffers = false;
                           if (useCmd) {
                              List<Float> floats = meta.getCustomModelDataComponent().getFloats();
                              cmdDiffers = floats.isEmpty() || (Float)floats.get(0) != wantCmd;
                           }

                           if (modelDiffers || cmdDiffers) {
                              it.editMeta((m) -> {
                                 if (modelDiffers) {
                                    m.setItemModel(wantModel);
                                 }

                                 if (cmdDiffers) {
                                    CustomModelDataComponent c = m.getCustomModelDataComponent();
                                    c.setFloats(List.of(wantCmd));
                                    m.setCustomModelDataComponent(c);
                                 }

                              });
                           }
                        }
                     }
                  }
               }
            }

         }
      }
   }

   private static final class Shadow {
      BukkitRunnable task;
      final Set<UUID> hiddenFrom = new HashSet();
   }

   private static final class Star {
      final Location pos;
      Vector dir;
      double speed;
      int age;
      LivingEntity lock;
      ItemDisplay display;

      Star(Location pos, Vector dir, double speed) {
         this.pos = pos;
         this.dir = dir;
         this.speed = speed;
      }
   }

   private static final class Field {
      final Location at;
      int left;

      Field(Location at, int left) {
         this.at = at;
         this.left = left;
      }
   }

   private final class Salvo extends BukkitRunnable {
      final Player owner;
      final int count;
      final int interval;
      final int launchTicks;
      final int maxAge;
      final double maxSpeed;
      final double windupSpeed;
      final double accel;
      final double turnDeg;
      final double proximity;
      final double lockRadius;
      final double blastRadius;
      final double damage;
      final double range;
      final double knock;
      final float spawnPitch;
      final boolean resetIframes;
      final double headScale;
      final String starModel;
      final double aimCone;
      final double riseHeight;
      double hoverY;
      final boolean impactFlash;
      final double fieldRadius;
      final int fieldDensity;
      final Map<UUID, Vector> lastSeen = new HashMap();
      final Map<UUID, Vector> velocity = new HashMap();
      final int fieldTicks;
      final List<Field> fields = new ArrayList();
      final List<Star> stars = new ArrayList();
      int age;
      int launched;
      Location aim;
      LivingEntity candidate;

      Salvo(Player owner, Weapon w) {
         this.owner = owner;
         this.count = Math.max(1, w.i("stars-count", 10));
         this.interval = Math.max(1, w.i("stars-launch-interval-ticks", 3));
         this.launchTicks = Math.max(1, w.i("stars-launch-phase-ticks", 16));
         this.maxAge = Math.max(10, w.i("stars-max-ticks", 100));
         this.maxSpeed = w.d("stars-speed", 1.3);
         this.windupSpeed = Math.max(0.02, w.d("stars-windup-speed", 0.18));
         this.accel = Math.max(0.01, w.d("stars-acceleration", 0.09));
         this.turnDeg = Math.max((double)1.0F, w.d("stars-turn-degrees", (double)16.0F));
         this.proximity = Math.max((double)0.0F, w.d("stars-proximity", 1.2));
         this.aimCone = Math.toRadians(Math.max((double)1.0F, w.d("stars-aim-assist-degrees", (double)14.0F)));
         this.spawnPitch = (float)w.d("stars-spawn-sound-pitch", 1.1);
         this.lockRadius = w.d("stars-lock-radius", (double)8.0F);
         this.blastRadius = w.d("stars-blast-radius", (double)2.5F);
         this.damage = w.d("stars-damage", (double)2.0F);
         this.range = w.d("stars-range", (double)60.0F);
         this.knock = w.d("stars-knockback", (double)0.25F);
         this.resetIframes = w.b("stars-reset-hit-delay", true);
         this.headScale = Math.max(0.1, w.d("stars-model-scale", (double)1.0F));
         this.starModel = w.str("stars-model", "altarsmp:items/star");
         this.riseHeight = Math.max((double)0.5F, w.d("stars-rise-height", (double)2.0F));
         this.hoverY = owner.getEyeLocation().getY() + this.riseHeight;
         this.fieldTicks = Math.max(0, w.i("stars-field-ticks", 50));
         this.impactFlash = w.b("stars-impact-flash", true);
         this.fieldRadius = Math.max((double)1.0F, w.d("stars-field-radius", (double)6.0F));
         this.fieldDensity = Math.max(1, w.i("stars-field-density", 6));
         this.aim = Fx.target(owner, this.range);
      }

      public synchronized void cancel() throws IllegalStateException {
         for(Star st : this.stars) {
            this.removeDisplay(st);
         }

         super.cancel();
      }

      public void run() {
         if (this.owner.isOnline() && !this.owner.isDead()) {
            this.aim = Fx.target(this.owner, this.range);
            this.hoverY = this.owner.getEyeLocation().getY() + this.riseHeight;
         }

         this.candidate = this.nearestToAim();
         Set<UUID> seen = new HashSet();
         this.track(this.candidate, seen);

         for(Star st : this.stars) {
            this.track(st.lock, seen);
         }

         this.tickFields();
         if (this.launched < this.count && this.age % this.interval == 0) {
            this.launch();
         }

         Iterator<Star> it = this.stars.iterator();

         while(it.hasNext()) {
            Star st = (Star)it.next();
            if (!this.step(st)) {
               this.removeDisplay(st);
               it.remove();
            }
         }

         ++this.age;
         if (this.launched >= this.count && this.stars.isEmpty() && this.fields.isEmpty()) {
            this.cancel();
            EclipseAbilities.this.salvos.remove(this);
         } else if (this.age > this.count * this.interval + this.maxAge + this.fieldTicks + 40) {
            this.cancel();
            EclipseAbilities.this.salvos.remove(this);
         }

      }

      private void tickFields() {
         Iterator<Field> fi = this.fields.iterator();

         while(fi.hasNext()) {
            Field f = (Field)fi.next();
            World world = f.at.getWorld();
            if (world != null && f.left-- > 0) {
               double fade = Math.min((double)1.0F, (double)f.left / (double)20.0F + 0.3);
               int n = (int)Math.ceil((double)this.fieldDensity * fade);

               for(int i = 0; i < n; ++i) {
                  double a = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
                  double r = Math.sqrt(Fx.RNG.nextDouble()) * this.fieldRadius;
                  Location l = f.at.clone().add(Math.cos(a) * r, (double)0.5F + Fx.RNG.nextDouble() * (double)4.0F, Math.sin(a) * r);
                  this.starParticle(world, l, (double)0.0F, (double)-1.0F, (double)0.0F, 0.02 + Fx.RNG.nextDouble() * 0.03);
                  if (i % 2 == 0) {
                     Fx.spawnParticle((World)world, Particle.CRIT, l, 0, (double)0.0F, (double)-1.0F, (double)0.0F, 0.03);
                  }
               }
            } else {
               fi.remove();
            }
         }

      }

      private void starParticle(World world, Location l, double x, double y, double z, double speed) {
         Fx.spawnParticle((World)world, Particle.FIREWORK, l, 0, x, y, z, speed);
      }

      private void track(LivingEntity e, Set<UUID> seen) {
         if (e != null && e.isValid() && seen.add(e.getUniqueId())) {
            Vector now = e.getLocation().toVector();
            Vector prev = (Vector)this.lastSeen.put(e.getUniqueId(), now);
            if (prev != null) {
               Vector v = now.clone().subtract(prev);
               Vector old = (Vector)this.velocity.get(e.getUniqueId());
               this.velocity.put(e.getUniqueId(), old == null ? v : old.multiply((double)0.5F).add(v.multiply((double)0.5F)));
            }
         }
      }

      private void addField(Location at) {
         if (this.fieldTicks > 0) {
            for(Field f : this.fields) {
               if (f.at.getWorld() == at.getWorld() && f.at.distanceSquared(at) < (double)9.0F) {
                  f.left = this.fieldTicks;
                  return;
               }
            }

            this.fields.add(new Field(at.clone(), this.fieldTicks));
         }
      }

      private LivingEntity nearestToAim() {
         if (this.aim.getWorld() == null) {
            return null;
         } else {
            if (this.owner.isOnline() && !this.owner.isDead()) {
               Location eye = this.owner.getEyeLocation();
               Vector look = eye.getDirection().normalize();
               LivingEntity best = null;
               double bestScore = Double.MAX_VALUE;

               for(Entity e : this.owner.getWorld().getNearbyEntities(eye, this.range, this.range, this.range)) {
                  if (Fx.valid(this.owner, e)) {
                     LivingEntity le = (LivingEntity)e;
                     Vector to = le.getLocation().add((double)0.0F, le.getHeight() * 0.6, (double)0.0F).toVector().subtract(eye.toVector());
                     double dist = to.length();
                     if (!(dist < (double)0.5F) && !(dist > this.range)) {
                        double ang = (double)look.angle(to);
                        double cone = this.aimCone + Math.atan((double)1.0F / dist);
                        if (!(ang > cone) && this.owner.hasLineOfSight(le)) {
                           double score = ang * (le instanceof Player ? 0.6 : (double)1.0F) + dist * 0.002;
                           if (score < bestScore) {
                              bestScore = score;
                              best = le;
                           }
                        }
                     }
                  }
               }

               if (best != null) {
                  return best;
               }
            }

            LivingEntity bestPlayer = null;
            LivingEntity bestOther = null;
            double bp = this.lockRadius * this.lockRadius;
            double bo = bp;

            for(Entity e : this.aim.getWorld().getNearbyEntities(this.aim, this.lockRadius, this.lockRadius, this.lockRadius)) {
               if (Fx.valid(this.owner, e)) {
                  double d = e.getLocation().add((double)0.0F, ((LivingEntity)e).getHeight() * (double)0.5F, (double)0.0F).distanceSquared(this.aim);
                  if (e instanceof Player) {
                     if (d < bp) {
                        bp = d;
                        bestPlayer = (LivingEntity)e;
                     }
                  } else if (d < bo) {
                     bo = d;
                     bestOther = (LivingEntity)e;
                  }
               }
            }

            return bestPlayer != null ? bestPlayer : bestOther;
         }
      }

      private void launch() {
         int idx = this.launched++;
         Location eye = this.owner.getEyeLocation();
         Vector fwd = eye.getDirection().normalize();
         Vector right = new Vector(-fwd.getZ(), (double)0.0F, fwd.getX());
         if (right.lengthSquared() < 1.0E-6) {
            right = new Vector(1, 0, 0);
         }

         right.normalize();
         double side = (double)(idx % 2 == 0 ? 1 : -1) * (0.35 + 0.1 * (double)(idx / 2));
         Location pos = eye.clone().add(right.clone().multiply(side)).add((double)0.0F, 0.15 + 0.05 * (double)(idx / 2), (double)0.0F).add(fwd.clone().multiply((double)1.0F));
         Vector v = right.clone().multiply(side * 0.9).add(new Vector((double)0.0F, 0.8 + Fx.RNG.nextDouble() * 0.4, (double)0.0F)).add(fwd.clone().multiply(0.3)).normalize();
         Star star = new Star(pos, v, this.windupSpeed * (double)0.5F);
         star.display = this.spawnStarDisplay(pos);
         this.stars.add(star);
         Fx.sound(pos, "block.trial_spawner.spawn_item", 0.8F, this.spawnPitch + Fx.RNG.nextFloat() * 0.06F);
      }

      private boolean step(Star s) {
         World world = s.pos.getWorld();
         if (world == null) {
            return false;
         } else {
            ++s.age;
            if (s.age <= this.launchTicks) {
               s.speed = Math.min(this.windupSpeed, s.speed + 0.02);
            } else {
               s.speed = Math.min(this.maxSpeed, s.speed + this.accel);
               if (s.lock != null && (!s.lock.isValid() || s.lock.isDead() || s.lock.getWorld() != world)) {
                  s.lock = null;
               }

               if (s.lock == null || !(s.lock instanceof Player) && this.candidate instanceof Player) {
                  s.lock = this.candidate;
               }

               Location tp;
               if (s.lock != null) {
                  tp = s.lock.getLocation().add((double)0.0F, s.lock.getHeight() * 0.6, (double)0.0F);
                  Vector tv = (Vector)this.velocity.get(s.lock.getUniqueId());
                  if (tv != null) {
                     double ticks = Math.min((double)10.0F, tp.distance(s.pos) / Math.max(0.4, s.speed));
                     tp.add(tv.clone().multiply(ticks * (double)1.0F));
                  }
               } else {
                  tp = this.aim;
               }

               Vector desired = tp.toVector().subtract(s.pos.toVector());
               double dist = desired.length();
               if (dist > 0.001) {
                  desired.multiply((double)1.0F / dist);
                  double ease = Math.min((double)1.0F, 0.35 + (double)(s.age - this.launchTicks) / (double)8.0F);
                  double maxTurn = Math.toRadians(this.turnDeg) * ease;
                  if (s.lock != null) {
                     maxTurn *= (double)1.0F + Math.max((double)0.0F, (double)12.0F - dist) * 0.05;
                  }

                  double angle = (double)s.dir.angle(desired);
                  if (angle <= maxTurn) {
                     s.dir = desired;
                  } else {
                     Vector axis = s.dir.clone().crossProduct(desired);
                     if (axis.lengthSquared() < 1.0E-8) {
                        axis = (new Vector(0, 1, 0)).crossProduct(s.dir);
                     }

                     if (axis.lengthSquared() < 1.0E-8) {
                        axis = new Vector(1, 0, 0);
                     }

                     s.dir = s.dir.clone().rotateAroundNonUnitAxis(axis, maxTurn).normalize();
                  }

                  if (s.lock == null) {
                     s.dir.add((new Vector(Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian())).multiply(0.02)).normalize();
                  }
               }
            }

            double len = s.speed;
            RayTraceResult rt = world.rayTrace(s.pos, s.dir, len, FluidCollisionMode.NEVER, true, 0.35, (e) -> Fx.valid(this.owner, e));
            if (s.lock != null && this.proximity > (double)0.0F && s.age > this.launchTicks) {
               RayTraceResult near = s.lock.getBoundingBox().expand(this.proximity).rayTrace(s.pos.toVector(), s.dir, len);
               if (near != null && (rt == null || near.getHitPosition().distanceSquared(s.pos.toVector()) < rt.getHitPosition().distanceSquared(s.pos.toVector()))) {
                  rt = near;
               }
            }

            if (rt != null) {
               Location at = rt.getHitPosition().toLocation(world);
               this.trail(world, s.pos, s.dir, s.pos.distance(at));
               this.explode(at);
               return false;
            } else {
               this.trail(world, s.pos, s.dir, len);
               s.pos.add(s.dir.clone().multiply(len));
               if (s.age <= this.launchTicks && s.pos.getY() > this.hoverY) {
                  s.pos.setY(this.hoverY);
               }

               this.head(s);
               if (s.age >= this.maxAge) {
                  Fx.spawnParticle((World)world, Particle.FIREWORK, s.pos, 8, 0.1, 0.1, 0.1, 0.12);
                  Fx.spawnParticle((World)world, Particle.CRIT, s.pos, 6, 0.1, 0.1, 0.1, 0.1);
                  return false;
               } else {
                  return true;
               }
            }
         }
      }

      private ItemDisplay spawnStarDisplay(Location at) {
         World world = at.getWorld();
         if (world == null) {
            return null;
         } else {
            ItemStack item = Fx.modelItem(Material.PAPER, this.starModel);
            return (ItemDisplay)world.spawn(at, ItemDisplay.class, (e) -> {
               e.setItemStack(item);
               e.setItemDisplayTransform(ItemDisplayTransform.FIXED);
               e.setBillboard(Billboard.CENTER);
               e.setBrightness(new Display.Brightness(15, 15));
               e.setShadowRadius(0.0F);
               e.setViewRange(1.5F);
               e.setTeleportDuration(1);
               e.setInterpolationDelay(0);
               e.setInterpolationDuration(1);
               e.setTransformation(this.starTransform(this.headScale));
               e.setPersistent(false);
            });
         }
      }

      private Transformation starTransform(double scale) {
         float sc = (float)scale;
         return new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(sc, sc, sc), new AxisAngle4f());
      }

      private void headFlash(Location at) {
         World world = at.getWorld();
         if (world != null) {
            try {
               Fx.spawnParticle((World)world, Particle.FLASH, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, org.bukkit.Color.fromRGB(15918847));
            } catch (RuntimeException var4) {
               Fx.spawnParticle((World)world, Particle.FLASH, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }

         }
      }

      private void head(Star s) {
         ItemDisplay td = s.display;
         if (td != null && td.isValid()) {
            td.teleport(s.pos);
            double beat = this.heartbeat(s.age);
            td.setInterpolationDelay(0);
            td.setInterpolationDuration(1);
            td.setTransformation(this.starTransform(this.headScale * beat));
         } else {
            s.display = this.spawnStarDisplay(s.pos);
         }
      }

      private double heartbeat(int age) {
         int period = 9;
         double t = (double)(age % 9) / (double)9.0F;
         double lub = Math.max(Math.exp(-Math.pow(t / 0.14, (double)2.0F)), Math.exp(-Math.pow((t - (double)1.0F) / 0.14, (double)2.0F)));
         double dub = 0.7 * Math.exp(-Math.pow((t - 0.38) / 0.12, (double)2.0F));
         return 0.7 + 0.45 * Math.max(lub, dub);
      }

      private void removeDisplay(Star s) {
         if (s.display != null) {
            if (s.display.isValid()) {
               s.display.remove();
            }

            s.display = null;
         }

      }

      private void trail(World world, Location from, Vector dir, double length) {
         for(double d = (double)0.0F; d < length; d += 0.3) {
            Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, from.clone().add(dir.clone().multiply(d)), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         }

      }

      private void impactFx(World world, Location at) {
         if (this.impactFlash) {
            this.headFlash(at);
            this.headFlash(at.clone().add((double)0.0F, 0.4, (double)0.0F));
         }

         Fx.spawnParticle((World)world, Particle.END_ROD, at, 6, 0.1, 0.1, 0.1, 0.05);
         Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, at, 10, 0.15, 0.15, 0.15, 0.1);

         for(int i = 0; i < 28; ++i) {
            Vector d = new Vector(Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian());
            if (!(d.lengthSquared() < 1.0E-6)) {
               d.normalize();
               this.starParticle(world, at, d.getX(), d.getY(), d.getZ(), 0.12 + Fx.RNG.nextDouble() * 0.18);
            }
         }

         for(int i = 0; i < 18; ++i) {
            Vector d = new Vector(Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian(), Fx.RNG.nextGaussian());
            if (!(d.lengthSquared() < 1.0E-6)) {
               d.normalize();
               Location l = at.clone().add(d.clone().multiply((double)0.5F + Fx.RNG.nextDouble() * (double)2.5F));
               Fx.spawnParticle((World)world, Particle.CRIT, l, 0, d.getX(), d.getY(), d.getZ(), 0.3);
            }
         }

         for(int i = 0; i < 12; ++i) {
            this.starParticle(world, at, (Fx.RNG.nextDouble() - (double)0.5F) * 0.15, (double)1.0F, (Fx.RNG.nextDouble() - (double)0.5F) * 0.15, (double)0.25F + Fx.RNG.nextDouble() * 0.3);
         }

         this.addField(at);
      }

      private void explode(Location at) {
         World world = at.getWorld();
         if (world != null) {
            this.impactFx(world, at);
            Fx.sound(at, "entity.firework_rocket.blast_far", 1.0F, 0.9F + Fx.RNG.nextFloat() * 0.3F);

            for(Entity e : world.getNearbyEntities(at, this.blastRadius, this.blastRadius, this.blastRadius)) {
               if (Fx.valid(this.owner, e)) {
                  LivingEntity le = (LivingEntity)e;
                  if (!(le.getLocation().add((double)0.0F, le.getHeight() / (double)2.0F, (double)0.0F).distanceSquared(at) > this.blastRadius * this.blastRadius)) {
                     if (this.resetIframes) {
                        le.setNoDamageTicks(0);
                     }

                     Fx.pierce(le, this.damage, this.owner);
                     Vector kb = le.getLocation().toVector().subtract(at.toVector()).setY(0);
                     if (kb.lengthSquared() > 1.0E-4) {
                        kb.normalize().multiply(this.knock).setY(0.12);
                        le.setVelocity(le.getVelocity().add(kb));
                     }
                  }
               }
            }

         }
      }
   }
}
