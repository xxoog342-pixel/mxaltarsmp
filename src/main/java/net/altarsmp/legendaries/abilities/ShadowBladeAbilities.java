package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Bolt;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ShadowBladeAbilities {
   private static final int BLACK = 328965;
   private static final String ID = "shadow_blade";
   private static final BlockData BLACK_BLOCK;
   private final AltarSMP plugin;
   private final Map<UUID, Leap> leaps = new HashMap();
   private final Set<UUID> speedApplied = new HashSet();
   private BukkitTask ticker;
   private BukkitTask trailTicker;
   private final Map<UUID, Location> lastPos = new HashMap();
   private static final int X_TICKS = 6;
   private static final double X_DISTANCE = (double)2.0F;
   private static final double X_HALF_LENGTH = (double)1.25F;
   private static final double X_STEP = 0.15;

   public ShadowBladeAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
      this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickPassive, 5L, 5L);
      this.trailTicker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickTrail, 2L, 2L);
   }

   private void tickTrail() {
      Weapon w = this.weapon();
      if (w != null && w.b("feet-trail", true)) {
         int count = Math.max(1, w.i("feet-trail-particles", 6));
         float size = (float)w.d("feet-trail-size", 2.8);
         Set<UUID> seen = new HashSet();

         for(Player p : Bukkit.getOnlinePlayers()) {
            if (this.holding(p) && !p.isDead() && !p.isInvisible() && p.getGameMode() != GameMode.SPECTATOR) {
               UUID id = p.getUniqueId();
               seen.add(id);
               Location at = p.getLocation();
               Location prev = (Location)this.lastPos.put(id, at);
               boolean moved = prev != null && prev.getWorld() == at.getWorld() && prev.distanceSquared(at) > 9.0E-4;
               if (moved) {
                  Location feet = at.clone().add((double)0.0F, 0.12, (double)0.0F);
                  Fx.spawnParticle((World)at.getWorld(), Particle.DUST, feet, count, 0.32, 0.05, 0.32, (double)0.0F, new Particle.DustOptions(Color.fromRGB(328965), size));
                  if (Fx.RNG.nextInt(2) == 0) {
                     Fx.spawnParticle((World)at.getWorld(), Particle.BLOCK, feet, 2, (double)0.25F, 0.03, (double)0.25F, (double)0.0F, BLACK_BLOCK);
                  }
               }
            }
         }

         this.lastPos.keySet().retainAll(seen);
      } else {
         this.lastPos.clear();
      }
   }

   public void shutdown() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      if (this.trailTicker != null) {
         this.trailTicker.cancel();
      }

      this.lastPos.clear();

      for(UUID id : new ArrayList(this.leaps.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.endLeap(p, false, false);
         }
      }

      this.leaps.clear();
   }

   public void cleanup(Player p) {
      this.endLeap(p, false, false);
      this.speedApplied.remove(p.getUniqueId());
      this.lastPos.remove(p.getUniqueId());
   }

   public boolean isLeaping(Player p) {
      return this.leaps.containsKey(p.getUniqueId());
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("shadow_blade");
   }

   private boolean holding(Player p) {
      Weapon w = this.plugin.weapons().held(p);
      return w != null && w.id.equals("shadow_blade");
   }

   public boolean onRightClick(Player p, Weapon w) {
      Leap l = (Leap)this.leaps.get(p.getUniqueId());
      if (l != null) {
         if (l.age >= 2) {
            this.endLeap(p, true, true);
         }

         return true;
      } else {
         return !p.isSneaking() ? false : this.startLeap(p, w);
      }
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.isLeaping(p)) {
         this.daggers(p, w);
      }
   }

   private boolean startLeap(final Player p, Weapon w) {
      if (!this.plugin.cooldowns().ready(p, "shadow_leap")) {
         return false;
      } else {
         UUID id = p.getUniqueId();
         final int duration = Math.max(2, w.ticks("leap-duration-seconds", (double)1.0F));
         Location origin = p.getLocation();
         Fx.sound(origin, "entity.enderman.teleport", 1.0F, 0.8F);
         Fx.dust(origin.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 328965, 2.5F, 60, (double)0.5F);
         final Leap l = new Leap();
         this.leaps.put(id, l);
         Fx.redScreen(p, true);
         p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration + 10, 0, false, false, false));
         if (w.b("leap-darkness", true)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, duration + 10, 0, false, false, false));
         }

         for(Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(p)) {
               other.hidePlayer(this.plugin, p);
               l.hiddenFrom.add(other.getUniqueId());
            }
         }

         l.bar = BossBar.bossBar(Text.parse("&f&l! INVISIBLE !"), 1.0F, net.kyori.adventure.bossbar.BossBar.Color.WHITE, Overlay.PROGRESS);
         p.showBossBar(l.bar);
         final double max = w.d("leap-max-distance", (double)14.0F);
         l.task = new BukkitRunnable() {
            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  ++l.age;
                  if (l.age >= duration) {
                     ShadowBladeAbilities.this.endLeap(p, true, true);
                  } else {
                     if (p.getWorldBorder() == null) {
                        Fx.redScreen(p, true);
                     }

                     l.bar.progress(Math.max(0.0F, 1.0F - (float)l.age / (float)duration));
                     Location dest = ShadowBladeAbilities.this.destination(p, max);
                     Fx.spawnParticle((Player)p, Particle.DUST, dest.clone().add((double)0.0F, 0.1, (double)0.0F), 12, (double)0.25F, 0.05, (double)0.25F, (double)0.0F, new Particle.DustOptions(Color.fromRGB(328965), 2.0F));
                     Fx.spawnParticle((Player)p, Particle.DUST, dest.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 8, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F, new Particle.DustOptions(Color.fromRGB(328965), 1.5F));
                     Fx.dust(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 328965, 2.0F, 4, 0.35);
                  }
               } else {
                  ShadowBladeAbilities.this.endLeap(p, false, false);
               }
            }
         };
         l.task.runTaskTimer(this.plugin, 1L, 1L);
         return true;
      }
   }

   private void endLeap(Player p, boolean teleport, boolean cooldown) {
      Leap l = (Leap)this.leaps.remove(p.getUniqueId());
      if (l != null) {
         if (l.task != null) {
            l.task.cancel();
         }

         if (l.bar != null) {
            p.hideBossBar(l.bar);
         }

         Fx.redScreen(p, false);
         p.removePotionEffect(PotionEffectType.INVISIBILITY);
         p.removePotionEffect(PotionEffectType.DARKNESS);

         for(UUID vid : l.hiddenFrom) {
            Player viewer = Bukkit.getPlayer(vid);
            if (viewer != null) {
               viewer.showPlayer(this.plugin, p);
            }
         }

         Weapon w = this.weapon();
         if (teleport && p.isOnline() && !p.isDead() && w != null) {
            Location from = p.getLocation();
            Location dest = this.destination(p, w.d("leap-max-distance", (double)14.0F));
            dest.setYaw(from.getYaw());
            dest.setPitch(from.getPitch());
            Fx.dust(from.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 328965, 2.5F, 40, (double)0.5F);
            p.teleport(dest);
            Fx.dust(dest.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 328965, 2.5F, 60, (double)0.5F);
            blackBurst(dest.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 30, (double)0.5F);
            Fx.sound(dest, "item.trident.throw", 1.0F, 1.3F);
            p.swingMainHand();
            double impulse = w.d("leap-end-impulse", 0.6);
            if (impulse > (double)0.0F) {
               p.setVelocity(dest.getDirection().normalize().multiply(impulse).setY(0.2));
            }
         }

         if (cooldown && p.isOnline() && !p.isDead()) {
            int ticks = w == null ? 600 : w.ticks("leap-cooldown-seconds", (double)30.0F);
            this.plugin.cooldowns().start(p, "shadow_leap", "&f&lShadow Leap", net.kyori.adventure.bossbar.BossBar.Color.WHITE, ticks);
         }

      }
   }

   private Location destination(Player p, double max) {
      World world = p.getWorld();
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection().normalize();
      RayTraceResult r = world.rayTraceBlocks(eye, dir, max, FluidCollisionMode.NEVER, true);
      if (r != null && r.getHitBlockFace() == BlockFace.UP) {
         Location onFloor = r.getHitPosition().toLocation(world);
         if (fits(onFloor)) {
            return onFloor;
         }
      }

      double start = r == null ? max : Math.max((double)0.0F, eye.toVector().distance(r.getHitPosition()) - 0.4);

      for(double d = start; d >= (double)0.0F; d -= (double)0.25F) {
         Location feet = eye.clone().add(dir.clone().multiply(d)).subtract((double)0.0F, 1.62, (double)0.0F);
         if (fits(feet)) {
            return feet;
         }
      }

      return p.getLocation();
   }

   private static boolean fits(Location feet) {
      BoundingBox box = BoundingBox.of(feet.clone().add((double)0.0F, 0.9, (double)0.0F), 0.29, 0.89, 0.29);
      return !feet.getWorld().hasCollisionsIn(box);
   }

   private void daggers(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "shadow_daggers")) {
         this.plugin.cooldowns().start(p, "shadow_daggers", "&f&lShadow Daggers", net.kyori.adventure.bossbar.BossBar.Color.WHITE, w.ticks("dagger-cooldown-seconds", (double)45.0F));
         p.swingMainHand();
         Location eye = p.getEyeLocation();
         Fx.sound(eye, "item.trident.throw", 1.0F, 1.2F);
         blackBurst(eye.clone().add(eye.getDirection().multiply(0.9)).subtract((double)0.0F, (double)0.25F, (double)0.0F), 24, 0.35);
         this.daggerX(p);
         Location start = eye.clone().add(eye.getDirection().multiply(0.8)).subtract((double)0.0F, 0.2, (double)0.0F);
         Vector aim = Fx.aim(p, start);
         double spread = Math.toRadians(w.d("dagger-spread-degrees", (double)7.0F));
         double speed = w.d("dagger-speed", 1.4);

         for(int i = -1; i <= 1; ++i) {
            Vector v = aim.clone().rotateAroundY((double)i * spread).normalize().multiply(speed);
            this.throwDagger(p, w, start, v);
         }

      }
   }

   private void throwDagger(Player p, Weapon w, Location start, Vector vel) {
      ItemStack item = new ItemStack(w.material);
      String modelOverride = w.str("dagger-item-model", "");
      NamespacedKey model = !modelOverride.isBlank() ? NamespacedKey.fromString(modelOverride) : w.itemModel;
      float cmd = (float)w.d("dagger-custom-model-data", (double)w.customModelData);
      item.editMeta((m) -> {
         if (model != null) {
            m.setItemModel(model);
         }

         if (cmd >= 0.0F) {
            CustomModelDataComponent c = m.getCustomModelDataComponent();
            c.setFloats(List.of(cmd));
            m.setCustomModelDataComponent(c);
         }

      });
      ItemDisplay disp = Fx.itemDisplay(start, item, 0.6F);
      disp.setInterpolationDuration(1);
      double damage = w.d("dagger-damage", (double)2.0F);
      int slow = w.ticks("dagger-slow-seconds", (double)4.0F);
      int slowAmp = w.i("dagger-slow-amplifier", 1);
      int blind = w.ticks("dagger-blind-seconds", (double)2.0F);
      (new Bolt(p, start, vel)).gravity(w.d("dagger-gravity", 0.03)).radius(0.35).maxRange((double)200.0F).life(60).visual(disp).onTick((b) -> {
         if (disp.isValid()) {
            float spin = (float)b.age() * 0.7F;
            disp.setTransformation(new Transformation(new Vector3f(), (new Quaternionf()).rotateX(spin).rotateY((float)Math.toRadians((double)-90.0F)).rotateZ((float)Math.toRadians((double)-45.0F)), new Vector3f(0.6F, 0.6F, 0.6F), new Quaternionf()));
            disp.setInterpolationDelay(0);
         }

         Fx.dust(b.loc, 328965, 1.4F, 3, 0.08);
         Fx.spawnParticle((World)b.loc.getWorld(), Particle.BLOCK, b.loc, 2, 0.08, 0.08, 0.08, (double)0.0F, BLACK_BLOCK);
         if (b.age() % 2 == 0) {
            Fx.spawnParticle((World)b.loc.getWorld(), Particle.ELECTRIC_SPARK, b.loc, 1, 0.05, 0.05, 0.05, 0.02);
         }

      }).onHit((b, t) -> {
         Fx.sound(t.getLocation(), "block.sponge.absorb", 1.0F, 0.8F);
         Fx.sound(t.getLocation(), "entity.experience_orb.pickup", 3.0F, 0.7F);
         Fx.dust(t.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 328965, 2.0F, 20, 0.35);
         blackBurst(t.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 25, 0.35);
         Fx.spawnParticle((World)t.getWorld(), Particle.ELECTRIC_SPARK, t.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 12, 0.3, 0.4, 0.3, 0.05);
         Fx.pierce(t, damage, p);
         if (!t.isDead()) {
            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slow, slowAmp, false, true, true));
            t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, blind, 0, false, true, true));
         }
      }).onEnd((b) -> {
         Fx.dust(b.loc, 328965, 1.8F, 10, 0.2);
         blackBurst(b.loc, 8, 0.2);
      }).launch(this.plugin);
   }

   private void slash(Player p, LivingEntity victim) {
      Vector dir = p.getLocation().getDirection().normalize();
      Location center = victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F).subtract(dir.clone().multiply(0.8));
      Fx.sound(center, "item.trident.throw", 1.0F, 1.2F);
      Vector right = dir.clone().crossProduct(new Vector(0, 1, 0));
      if (right.lengthSquared() < 1.0E-6) {
         right = new Vector(1, 0, 0);
      }

      right.normalize();
      Vector up = right.clone().crossProduct(dir).normalize();
      double angle = Fx.RNG.nextDouble() * Math.PI;
      double cos = Math.cos(angle);
      double sin = Math.sin(angle);
      World world = center.getWorld();
      int i = 0;

      for(double t = -1.4; t <= 1.4; t += 0.05) {
         Vector off = right.clone().multiply(t * cos).add(up.clone().multiply(t * sin)).add(dir.clone().multiply(-(t * t) * (double)0.25F)).multiply(1.15);
         Location pt = center.clone().add(off);
         Fx.spawnParticle((World)world, Particle.BLOCK, pt, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, BLACK_BLOCK);
         if (i % 2 == 0) {
            Fx.spawnParticle((World)world, Particle.CRIT, pt, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         }

         ++i;
      }

   }

   private void daggerX(Player p) {
      Location eye = p.getEyeLocation();
      Vector f = eye.getDirection().normalize();
      Vector r0 = f.clone().crossProduct(new Vector(0, 1, 0));
      if (r0.lengthSquared() < 1.0E-6) {
         r0 = new Vector(1, 0, 0);
      }

      Vector r = r0.normalize();
      Vector u = r.clone().crossProduct(f).normalize();
      Location center = eye.clone().add(f.clone().multiply((double)2.0F));
      double[] rolls = new double[]{(double)45.0F, (double)135.0F};

      for(int t = 0; t < 6; ++t) {
         Runnable draw = () -> {
            if (p.isOnline() && !p.isDead()) {
               for(double roll : rolls) {
                  double rad = Math.toRadians(roll);
                  Vector arm = r.clone().multiply(Math.cos(rad)).add(u.clone().multiply(Math.sin(rad))).multiply((double)1.25F);
                  Fx.line(center.clone().subtract(arm), center.clone().add(arm), 0.15, (at) -> Fx.spawnParticle((World)at.getWorld(), Particle.BLOCK, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, BLACK_BLOCK));
               }

            }
         };
         if (t == 0) {
            draw.run();
         } else {
            Bukkit.getScheduler().runTaskLater(this.plugin, draw, (long)t);
         }
      }

   }

   private static void blackBurst(Location l, int count, double spread) {
      World world = l.getWorld();
      if (world != null) {
         Fx.spawnParticle((World)world, Particle.BLOCK, l, count, spread, spread, spread, 0.05, BLACK_BLOCK);
      }
   }

   private void tickPassive() {
      Weapon w = this.weapon();
      if (w != null) {
         int amp = w.i("speed-amplifier", 1);

         for(Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (this.holding(p)) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, amp, false, false, false));
               this.speedApplied.add(id);
            } else if (this.speedApplied.remove(id)) {
               PotionEffect e = p.getPotionEffect(PotionEffectType.SPEED);
               if (e != null && e.getAmplifier() == amp && e.getDuration() <= 40) {
                  p.removePotionEffect(PotionEffectType.SPEED);
               }
            }
         }

      }
   }

   public void onAttack(Player p, LivingEntity victim, Weapon w) {
      if (w.b("slash-particles", true)) {
         this.slash(p, victim);
      }

      if (isBehind(p, victim, w.d("backstab-angle-degrees", (double)110.0F))) {
         if (this.plugin.cooldowns().ready(p, "shadow_backstab")) {
            if (!(Fx.RNG.nextDouble() >= w.d("backstab-chance", 0.3))) {
               this.plugin.cooldowns().start(p, "shadow_backstab", (String)null, net.kyori.adventure.bossbar.BossBar.Color.WHITE, w.ticks("backstab-cooldown-seconds", (double)4.0F));
               Location vloc = victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
               Fx.sound(vloc, "entity.enderman.teleport", 1.0F, 0.5F);
               double radius = w.d("backstab-pull-radius", (double)5.0F);
               double strength = w.d("backstab-pull-strength", 1.1);
               Location pl = p.getLocation();
               List<LivingEntity> pulled = new ArrayList();
               if (Fx.valid(p, victim) && victim.getWorld().equals(p.getWorld()) && victim.getLocation().distanceSquared(pl) <= radius * radius) {
                  Vector to = pl.toVector().subtract(victim.getLocation().toVector());
                  to.setY(0);
                  double dist = to.length();
                  if (dist >= (double)1.5F) {
                     victim.setVelocity(to.normalize().multiply(Math.min(strength, Math.max(0.3, dist * 0.4))).setY((double)0.25F));
                     Fx.dust(victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 328965, 2.0F, 12, 0.3);
                     pulled.add(victim);
                  }
               }

               if (!pulled.isEmpty()) {
                  this.chains(p, pulled, w.i("backstab-beam-ticks", 10));
               }

            }
         }
      }
   }

   private void chains(final Player p, final List<LivingEntity> pulled, final int ticks) {
      (new BukkitRunnable() {
         int age;

         public void run() {
            if (p.isOnline() && !p.isDead() && this.age++ < ticks) {
               Location from = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);

               for(LivingEntity le : pulled) {
                  if (le.isValid() && !le.isDead()) {
                     ShadowBladeAbilities.beam(le.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), from);
                  }
               }

            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private static void beam(Location a, Location b) {
      if (a.getWorld() != null && a.getWorld().equals(b.getWorld())) {
         Vector d = b.toVector().subtract(a.toVector());
         double len = d.length();
         if (!(len < (double)0.5F)) {
            d.normalize();

            for(double t = (double)0.0F; t < len; t += 0.2) {
               Location pt = a.clone().add(d.clone().multiply(t));
               Fx.spawnParticle((World)pt.getWorld(), Particle.CRIT, pt, 1, 0.05, 0.05, 0.05, (double)0.0F);
            }

         }
      }
   }

   private static boolean isBehind(Player attacker, LivingEntity victim, double coneDegrees) {
      Vector facing = victim.getEyeLocation().getDirection().setY(0);
      Vector toAttacker = attacker.getLocation().toVector().subtract(victim.getLocation().toVector()).setY(0);
      if (!(facing.lengthSquared() < 1.0E-6) && !(toAttacker.lengthSquared() < 1.0E-6)) {
         double dot = facing.normalize().multiply(-1).dot(toAttacker.normalize());
         return dot >= Math.cos(Math.toRadians(coneDegrees / (double)2.0F));
      } else {
         return false;
      }
   }

   static {
      BLACK_BLOCK = Material.BLACK_CONCRETE.createBlockData();
   }

   private static final class Leap {
      BukkitRunnable task;
      BossBar bar;
      final Set<UUID> hiddenFrom = new HashSet();
      int age;
   }
}
