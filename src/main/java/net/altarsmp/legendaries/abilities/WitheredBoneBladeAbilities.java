package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class WitheredBoneBladeAbilities {
   static final String ID = "withered_bone_blade";
   private static final int BLACK = 0;
   private static final String SKULL = "☠";
   private static final String BAR = "|";
   private static final String PUDDLE_MODEL = "altarsmp:items/withered_ability";
   private static final float PUDDLE_BOTTOM = 0.375F;
   private final AltarSMP plugin;
   private final Random rng = new Random();
   private final Map<UUID, Integer> meter = new HashMap();
   private final Map<UUID, Integer> fullTicks = new HashMap();
   private final Map<UUID, Integer> leapsLeft = new HashMap();
   private final Map<UUID, BukkitTask> chainTimeout = new HashMap();
   private final List<Patch> patches = new ArrayList();
   private static final int MAX_PATCHES = 300;
   private int patchTick;
   private static final float GOO_SCALE = 1.5F;

   public WitheredBoneBladeAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      (new BukkitRunnable() {
         public void run() {
            WitheredBoneBladeAbilities.this.tickPlayers();
            WitheredBoneBladeAbilities.this.tickPatches();
         }
      }).runTaskTimer(plugin, 0L, 2L);
   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.cleanse(p, w);
      } else {
         this.leap(p, w);
      }

   }

   public void onAttack(Player p, LivingEntity victim, Weapon w) {
      this.addMeter(p, w, w.i("meter-per-hit", 2));
   }

   public void onKill(Player killer, LivingEntity victim, Weapon w) {
      this.addMeter(killer, w, w.i("meter-per-kill", 20));
      Location c = victim.getLocation().add((double)0.0F, victim.getHeight() * (double)0.5F, (double)0.0F);
      Fx.sound(c, "entity.wither_skeleton.death", 1.2F, 0.8F);
      Fx.dust(c, 0, 2.5F, 40, (double)0.5F, (double)0.5F);
      List<Blob> blobs = new ArrayList();
      int n = w.i("kill-goo-count", 8);

      for(int i = 0; i < n; ++i) {
         double a = this.rng.nextDouble() * Math.PI * (double)2.0F;
         Vector v = (new Vector(Math.cos(a), (this.rng.nextDouble() - 0.2) * 0.8, Math.sin(a))).normalize().multiply(0.35 + this.rng.nextDouble() * 0.3);
         blobs.add(new Blob(c.clone(), v));
      }

      this.flyBlobs(killer, w, blobs, 30);
   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      this.meter.remove(id);
      this.fullTicks.remove(id);
      this.leapsLeft.remove(id);
      BukkitTask t = (BukkitTask)this.chainTimeout.remove(id);
      if (t != null) {
         t.cancel();
      }

   }

   public void shutdown() {
      for(Patch pt : this.patches) {
         Fx.remove(pt.display);
      }

      this.patches.clear();
      this.meter.clear();
      this.fullTicks.clear();
      this.leapsLeft.clear();
      this.chainTimeout.values().forEach(BukkitTask::cancel);
      this.chainTimeout.clear();
   }

   private int max(Weapon w) {
      return Math.max(1, w.i("meter-max", 50));
   }

   private int meterOf(Player p) {
      return (Integer)this.meter.getOrDefault(p.getUniqueId(), 0);
   }

   private void addMeter(Player p, Weapon w, int amount) {
      if (amount > 0) {
         int before = this.meterOf(p);
         int now = Math.min(this.max(w), before + amount);
         this.meter.put(p.getUniqueId(), now);
         if (before < this.max(w) && now >= this.max(w)) {
            Fx.sound(p, "entity.wither.ambient", 0.6F, 0.6F);
            Fx.sound(p, "block.sculk_sensor.clicking", 1.0F, 0.5F);
         }

      }
   }

   private void tickPlayers() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         Weapon w = this.plugin.weapons().held(p);
         UUID id = p.getUniqueId();
         if (w != null && w.id.equals("withered_bone_blade")) {
            int max = this.max(w);
            int cur = Math.min(max, this.meterOf(p));
            boolean full = cur >= max;
            boolean warn = false;
            if (full) {
               int t = (Integer)this.fullTicks.merge(id, 2, Integer::sum);
               int limit = w.ticks("overflow-seconds", (double)5.0F);
               if (t >= limit) {
                  this.punish(p, w);
                  cur = 0;
                  full = false;
               } else if (t >= limit - 40) {
                  warn = t / 4 % 2 == 0;
               }
            } else {
               this.fullTicks.remove(id);
            }

            p.sendActionBar(Text.parse(this.bar(cur, max, warn)));
         } else {
            this.fullTicks.remove(id);
         }
      }

   }

   private String bar(int cur, int max, boolean warn) {
      StringBuilder sb = (new StringBuilder(warn ? "&c" : "&f")).append("☠").append(" &8- ");
      int filled = cur;
      sb.append("&0");

      for(int i = 0; i < filled; ++i) {
         sb.append("|");
      }

      if (filled < max) {
         sb.append("&7");

         for(int i = filled; i < max; ++i) {
            sb.append("|");
         }
      }

      return sb.toString();
   }

   private void punish(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      this.meter.put(id, 0);
      this.fullTicks.remove(id);
      Location c = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
      Fx.sound(p.getLocation(), "entity.wither.hurt", 1.0F, 0.5F);
      Fx.spawnParticle((World)p.getWorld(), Particle.SOUL, c, 30, (double)0.5F, (double)0.5F, (double)0.5F, 0.05);
      Fx.dust(c, 0, 2.5F, 40, (double)0.5F, 0.6);
      p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, w.ticks("overflow-wither-seconds", (double)5.0F), w.i("overflow-wither-amplifier", 1), false, true, true));
      p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, w.ticks("overflow-slow-seconds", (double)3.0F), 1, false, true, true));
      double dmg = w.d("overflow-damage", (double)4.0F);
      if (dmg > (double)0.0F) {
         Fx.pierce(p, dmg, (Entity)null);
      }

   }

   private void leap(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      int left = (Integer)this.leapsLeft.getOrDefault(id, 0);
      boolean newChain = left <= 0;
      if (newChain) {
         if (!this.plugin.cooldowns().ready(p, "wither_leap")) {
            return;
         }

         left = Math.max(1, w.i("max-leaps", 3));
      }

      --left;
      this.leapsLeft.put(id, left);
      p.swingMainHand();
      Vector v = p.getEyeLocation().getDirection().normalize().multiply(w.d("leap-velocity", 1.4));
      v.setY(Math.max(v.getY(), 0.3));
      p.setVelocity(v);
      p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, w.ticks("leap-speed-seconds", (double)3.0F), w.i("leap-speed-amplifier", 2), false, true, true));
      Location l = p.getLocation();
      Fx.sound(l, "entity.wither.shoot", 0.6F, 1.6F);
      Fx.sound(l, "entity.skeleton.hurt", 1.0F, 0.8F);
      Fx.dust(l.clone().add((double)0.0F, 0.6, (double)0.0F), 0, 2.5F, 25, (double)0.5F, 0.4);
      Fx.itemSpray(l, Material.BONE, 4, 0.7, 14);
      this.startRam(p, w);
      BukkitTask old = (BukkitTask)this.chainTimeout.remove(id);
      if (old != null) {
         old.cancel();
      }

      if (left <= 0) {
         this.endChain(p, w);
      } else {
         this.chainTimeout.put(id, Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            this.chainTimeout.remove(id);
            if (this.leapsLeft.containsKey(id)) {
               this.endChain(p, w);
            }

         }, (long)w.ticks("leap-chain-window-seconds", (double)1.5F)));
      }

   }

   private void endChain(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      this.leapsLeft.remove(id);
      BukkitTask t = (BukkitTask)this.chainTimeout.remove(id);
      if (t != null) {
         t.cancel();
      }

      this.plugin.cooldowns().start(p, "wither_leap", "&e&lWither Leap", Color.YELLOW, w.ticks("leap-cooldown-seconds", (double)10.0F));
   }

   private void startRam(final Player p, final Weapon w) {
      final Set<UUID> hit = new HashSet();
      final double radius = w.d("ram-radius", (double)1.5F);
      final int witherTicks = w.ticks("ram-wither-seconds", (double)2.0F);
      final int witherAmp = w.i("ram-wither-amplifier", 4);
      final double knock = w.d("ram-knockback", 0.8);
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (p.isOnline() && !p.isDead() && this.t++ < 15 && (this.t <= 5 || !p.isOnGround())) {
               Location body = p.getLocation().add((double)0.0F, 0.9, (double)0.0F);
               Fx.dust(body, 0, 2.2F, 10, 0.35, 0.45);
               if (this.t <= 10) {
                  Fx.itemSpray(p.getLocation(), Material.BONE, 2, (double)0.5F, 12);
               }

               for(Entity e : p.getWorld().getNearbyEntities(body, radius, radius, radius)) {
                  if (Fx.valid(p, e) && hit.add(e.getUniqueId())) {
                     LivingEntity le = (LivingEntity)e;
                     le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, witherTicks, witherAmp, false, true, true));
                     Vector push = le.getLocation().toVector().subtract(p.getLocation().toVector());
                     push.setY(0);
                     if (push.lengthSquared() < 1.0E-4) {
                        push = p.getEyeLocation().getDirection().setY(0);
                     }

                     le.setVelocity(push.normalize().multiply(knock).setY(0.35));
                     Location c = le.getLocation().add((double)0.0F, le.getHeight() * (double)0.5F, (double)0.0F);
                     Fx.dust(c, 0, 2.5F, 35, 0.4, (double)0.5F);
                     Fx.itemSpray(c, Material.BONE, 6, 0.8, 15);
                     Fx.sound(le.getLocation(), "entity.wither.hurt", 0.8F, 1.3F);
                     Fx.sound(le.getLocation(), "entity.skeleton.death", 0.8F, 1.2F);
                     WitheredBoneBladeAbilities.this.addMeter(p, w, w.i("meter-per-hit", 2));
                  }
               }

            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void cleanse(Player p, Weapon w) {
      if (this.meterOf(p) < this.max(w)) {
         Fx.sound(p, "entity.wither.break_block", 0.7F, 1.2F);
      } else {
         UUID id = p.getUniqueId();
         this.meter.put(id, 0);
         this.fullTicks.remove(id);
         p.swingMainHand();
         Location l = p.getLocation();
         Fx.sound(l, "entity.wither.ambient", 1.5F, 0.8F);
         Fx.sound(l, "entity.slime.jump", 1.0F, 0.5F);
         Fx.sound(l, "block.slime_block.break", 1.0F, 0.6F);
         Location start = p.getLocation().add((double)0.0F, w.d("goo-start-height", (double)1.0F), (double)0.0F);
         Fx.dust(start, 0, 3.0F, 40, (double)0.5F, 0.4);
         int count = w.i("goo-count", 32);
         double minSpeed = w.d("goo-min-speed", 0.15);
         double maxSpeed = Math.max(minSpeed, w.d("goo-max-speed", 0.4));
         double lift = w.d("goo-lift", 0.45);
         double jitter = w.d("goo-angle-jitter", 0.35);
         List<Blob> blobs = new ArrayList();

         for(int i = 0; i < count; ++i) {
            double a = (Math.PI * 2D) * (double)i / (double)count + (this.rng.nextDouble() - (double)0.5F) * jitter;
            double h = minSpeed + this.rng.nextDouble() * (maxSpeed - minSpeed);
            Vector v = new Vector(Math.cos(a) * h, lift * (0.7 + this.rng.nextDouble() * 0.6), Math.sin(a) * h);
            blobs.add(new Blob(start.clone(), v));
         }

         this.flyBlobs(p, w, blobs, 60);
      }
   }

   private void flyBlobs(final Player owner, final Weapon w, final List<Blob> blobs, final int maxAge) {
      (new BukkitRunnable() {
         int age;

         public void run() {
            if (owner.isOnline() && this.age++ < maxAge && !blobs.isEmpty()) {
               Iterator<Blob> it = blobs.iterator();

               while(it.hasNext()) {
                  Blob b = (Blob)it.next();
                  Location prev = b.pos.clone();
                  b.vel.setY(b.vel.getY() - 0.05);
                  double len = b.vel.length();
                  World world = b.pos.getWorld();
                  if (len > 1.0E-4) {
                     RayTraceResult r = world.rayTraceBlocks(prev, b.vel.clone().normalize(), len, FluidCollisionMode.NEVER, true);
                     if (r != null && r.getHitBlock() != null) {
                        WitheredBoneBladeAbilities.this.splat(owner, w, r.getHitPosition().toLocation(world), r.getHitBlockFace());
                        it.remove();
                        continue;
                     }
                  }

                  b.pos.add(b.vel);
                  Fx.dust(b.pos, 0, 3.6000001F, 3, 0.12);
                  LivingEntity victim = null;

                  for(Entity e : world.getNearbyEntities(b.pos, 0.7, 0.7, 0.7)) {
                     if (Fx.valid(owner, e)) {
                        victim = (LivingEntity)e;
                        break;
                     }
                  }

                  if (victim != null) {
                     WitheredBoneBladeAbilities.this.stick(w, victim);
                     it.remove();
                  }
               }

            } else {
               for(Blob b : blobs) {
                  Fx.dust(b.pos, 0, 2.0F, 6, 0.2);
               }

               blobs.clear();
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void splat(Player owner, Weapon w, Location at, BlockFace face) {
      Fx.sound(at, "entity.slime.squish", 0.8F, 0.8F);
      Fx.dust(at, 0, 3.75F, 12, (double)0.375F, 0.15);
      if (face == BlockFace.UP && this.patches.size() < 300) {
         float sx = (1.25F + this.rng.nextFloat() * 0.9F) * 1.5F;
         float sz = (1.25F + this.rng.nextFloat() * 0.9F) * 1.5F;
         float sy = 0.3F;
         Location pl = at.clone();
         pl.setY(at.getY() - 0.001 + (double)(0.375F * sy));
         pl.setYaw(this.rng.nextFloat() * 360.0F);
         pl.setPitch(0.0F);
         ItemDisplay d = Fx.itemDisplay(pl, Fx.modelItem(Material.PAPER, "altarsmp:items/withered_ability"), 1.0F);
         d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(sx, sy, sz), new Quaternionf()));
         this.patches.add(new Patch(owner.getUniqueId(), pl, d, w.ticks("goo-patch-seconds", (double)8.0F), (double)Math.max(sx, sz) * (double)0.375F + 0.35, w));
      }

   }

   private void stick(Weapon w, final LivingEntity victim) {
      this.applySlow(w, victim);
      Fx.sound(victim.getLocation(), "entity.slime.attack", 1.0F, 1.0F);
      Location c = victim.getLocation().add((double)0.0F, victim.getHeight() * (double)0.5F, (double)0.0F);
      Fx.dust(c, 0, 2.5F, 25, 0.4, (double)0.5F);
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (this.t++ < 12 && victim.isValid() && !victim.isDead()) {
               Fx.dust(victim.getLocation().add((double)0.0F, victim.getHeight() * (double)0.5F, (double)0.0F), 0, 2.2F, 8, 0.3, (double)0.5F);
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 5L, 5L);
   }

   private void applySlow(Weapon w, LivingEntity le) {
      int ticks = w.ticks("goo-slow-seconds", (double)4.0F);
      int amp = w.i("goo-slow-amplifier", 1);
      int witherTicks = w.ticks("goo-wither-seconds", (double)3.0F);
      int witherAmp = w.i("goo-wither-amplifier", 4);
      if (witherTicks > 0 && witherAmp >= 0) {
         PotionEffect wc = le.getPotionEffect(PotionEffectType.WITHER);
         if (wc == null || wc.getAmplifier() < witherAmp || wc.getDuration() < witherTicks) {
            le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, witherTicks, witherAmp, false, true, true));
         }
      }

      PotionEffect cur = le.getPotionEffect(PotionEffectType.SLOWNESS);
      if (cur == null || cur.getAmplifier() < amp || cur.getDuration() < ticks) {
         le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amp, false, true, true));
      }
   }

   private void tickPatches() {
      if (!this.patches.isEmpty()) {
         ++this.patchTick;
         Iterator<Patch> it = this.patches.iterator();

         while(it.hasNext()) {
            Patch pt = (Patch)it.next();
            pt.life -= 2;
            if (pt.life > 0 && pt.display.isValid()) {
               if (this.patchTick % 2 == 0) {
                  for(Entity e : pt.loc.getWorld().getNearbyEntities(pt.loc, pt.radius, 0.8, pt.radius)) {
                     if (!e.getUniqueId().equals(pt.owner) && e instanceof LivingEntity) {
                        LivingEntity le = (LivingEntity)e;
                        if (!le.isDead()) {
                           if (e instanceof Player) {
                              Player pl = (Player)e;
                              if (pl.getGameMode() == GameMode.SPECTATOR) {
                                 continue;
                              }
                           }

                           if (Fx.valid((Entity)null, e)) {
                              this.applySlow(pt.weapon, le);
                              if (this.patchTick % 8 == 0) {
                                 Fx.dust(le.getLocation().add((double)0.0F, 0.2, (double)0.0F), 0, 2.0F, 4, 0.2, 0.1);
                              }
                           }
                        }
                     }
                  }
               }
            } else {
               Fx.remove(pt.display);
               it.remove();
            }
         }

      }
   }

   private static final class Blob {
      final Location pos;
      final Vector vel;

      Blob(Location pos, Vector vel) {
         this.pos = pos;
         this.vel = vel;
      }
   }

   private static final class Patch {
      final UUID owner;
      final Location loc;
      final ItemDisplay display;
      final double radius;
      final Weapon weapon;
      int life;

      Patch(UUID owner, Location loc, ItemDisplay display, int life, double radius, Weapon weapon) {
         this.owner = owner;
         this.loc = loc;
         this.display = display;
         this.life = life;
         this.radius = radius;
         this.weapon = weapon;
      }
   }
}
