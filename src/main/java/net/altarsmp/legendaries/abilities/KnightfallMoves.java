package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Cooldowns;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class KnightfallMoves {
   static final String CD_HOOK = "knightfall_hook";
   static final String CD_THROW = "knightfall_throw";
   private static final BlockData CHAIN = chainData();
   private static final Particle CRUMBLE = crumbleParticle();
   private final AltarSMP plugin;
   private final Map<UUID, Integer> hookCharges = new HashMap();
   private final Map<UUID, Long> hookNext = new HashMap();
   private final Map<UUID, BukkitRunnable> pulls = new HashMap();
   private final Map<UUID, Flight> flights = new HashMap();
   private static final Particle.DustOptions KILL_BLACK_BIG = new Particle.DustOptions(Color.fromRGB(0), 3.0F);
   private static final Particle.DustOptions KILL_BLACK_MID = new Particle.DustOptions(Color.fromRGB(328968), 2.0F);
   private static final int TELEPORT_TICKS = 2;
   private static final Transformation HAMMER_POSE = new Transformation(new Vector3f(), (new Quaternionf()).rotateX(((float)Math.PI / 2F)).rotateY((float)Math.PI), new Vector3f(1.0F, 1.0F, 1.0F), new Quaternionf());

   private static BlockData chainData() {
      Material m = Material.matchMaterial("IRON_CHAIN");
      if (m == null) {
         m = Material.matchMaterial("CHAIN");
      }

      return (m != null ? m : Material.IRON_BARS).createBlockData();
   }

   private static Particle crumbleParticle() {
      try {
         return Particle.valueOf("BLOCK_CRUMBLE");
      } catch (IllegalArgumentException var1) {
         return Particle.BLOCK;
      }
   }

   KnightfallMoves(AltarSMP plugin) {
      this.plugin = plugin;
   }

   void shutdown() {
      for(BukkitRunnable r : new ArrayList(this.pulls.values())) {
         r.cancel();
      }

      this.pulls.clear();

      for(Flight f : new ArrayList(this.flights.values())) {
         f.abort();
      }

      this.flights.clear();
   }

   private void drawChain(Location a, Location b, double seg) {
      World w = a.getWorld();
      if (w != null && w == b.getWorld()) {
         seg = Math.max(0.22, seg);
         Vector delta = b.toVector().subtract(a.toVector());
         double len = Math.max(0.001, delta.length());
         Vector dir = delta.clone().normalize();
         int n = (int)Math.max((double)1.0F, Math.ceil(len / seg));

         for(int i = 0; i <= n; ++i) {
            Location l = a.clone().add(dir.clone().multiply((double)i * seg));
            Fx.spawnParticle((World)w, CRUMBLE, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, CHAIN);
         }

      }
   }

   private int maxCharges(Weapon w) {
      return Math.max(1, w.i("grappling-hook-max-charges", 3));
   }

   private int charges(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "knightfall_hook")) {
         this.hookCharges.remove(p.getUniqueId());
         this.hookNext.remove(p.getUniqueId());
         return this.maxCharges(w);
      } else {
         return (Integer)this.hookCharges.getOrDefault(p.getUniqueId(), this.maxCharges(w));
      }
   }

   private void hookBar(Player p, Weapon w, int charges, long remainingMs) {
      UUID id = p.getUniqueId();
      int ticks = (int)Math.max(1L, remainingMs / 50L);
      Cooldowns var10000 = this.plugin.cooldowns();
      int var10003 = Math.max(1, this.maxCharges(w) - charges);
      var10000.start(p, "knightfall_hook", (Component)Text.parse("&e&lGrappling Hook &6&lx" + var10003), net.kyori.adventure.bossbar.BossBar.Color.YELLOW, ticks, () -> {
         Player pl = Bukkit.getPlayer(id);
         if (pl != null) {
            int c = (Integer)this.hookCharges.getOrDefault(id, this.maxCharges(w)) + 1;
            if (c >= this.maxCharges(w)) {
               this.hookCharges.remove(id);
               this.hookNext.remove(id);
            } else {
               this.hookCharges.put(id, c);
               long cd = (long)Math.max(1, w.i("grappling-hook-cooldown-seconds", 10)) * 1000L;
               this.hookNext.put(id, System.currentTimeMillis() + cd);
               this.hookBar(pl, w, c, cd);
            }
         }
      });
   }

   void hook(Player p, Weapon w) {
      int c = this.charges(p, w);
      if (c > 0) {
         Location eye = p.getEyeLocation();
         Vector dir = eye.getDirection().normalize();
         double range = w.d("grappling-hook-range", (double)30.0F);
         World world = p.getWorld();
         double entityRay = Math.max(0.1, w.d("grappling-hook-entity-ray-size", 0.9));
         RayTraceResult narrow = world.rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, entityRay, (e) -> !e.equals(p) && !(e instanceof Projectile) && Fx.valid(p, e));
         RayTraceResult wide = world.rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, (double)2.0F, (e) -> e instanceof Projectile && !e.equals(p));
         RayTraceResult hit;
         if (narrow != null && wide != null) {
            double dn = eye.toVector().distanceSquared(narrow.getHitPosition());
            double dw = eye.toVector().distanceSquared(wide.getHitPosition());
            hit = dw < dn ? wide : narrow;
         } else {
            hit = narrow != null ? narrow : wide;
         }

         if (hit != null) {
            Location target = null;
            LivingEntity hooked = null;
            boolean floor = false;
            if (hit.getHitBlock() != null) {
               target = hit.getHitPosition().toLocation(world);
               floor = hit.getHitBlockFace() == BlockFace.UP;
            } else if (hit.getHitEntity() != null) {
               Entity ent = hit.getHitEntity();
               if (ent instanceof LivingEntity) {
                  LivingEntity le = (LivingEntity)ent;
                  if (!Fx.valid(p, le)) {
                     return;
                  }

                  target = ent.getLocation().add((double)0.0F, le instanceof Player ? le.getEyeHeight() : ent.getHeight() / (double)2.0F, (double)0.0F);
                  hooked = le;
                  Fx.pierce(le, w.d("grappling-hook-entity-damage", (double)2.0F), p);
                  Fx.sound(target, "minecraft:entity.generic.explode", 1.0F, 1.2F);
               } else if (ent instanceof Projectile) {
                  target = ent.getLocation().add((double)0.0F, ent.getHeight() / (double)2.0F, (double)0.0F);
               }
            }

            if (target != null) {
               UUID id = p.getUniqueId();
               long cd = (long)Math.max(1, w.i("grappling-hook-cooldown-seconds", 10)) * 1000L;
               long now = System.currentTimeMillis();
               if (c >= this.maxCharges(w)) {
                  this.hookNext.put(id, now + cd);
               }

               this.hookCharges.put(id, c - 1);
               this.hookBar(p, w, c - 1, Math.max(50L, (Long)this.hookNext.getOrDefault(id, now + cd) - now));
               p.swingMainHand();
               Fx.sound(p.getLocation(), "minecraft:entity.iron_golem.hurt", 1.0F, 2.0F);
               Fx.sound(p.getLocation(), "minecraft:item.armor.equip_chain", 1.0F, 2.0F);
               BukkitRunnable old = (BukkitRunnable)this.pulls.remove(id);
               if (old != null) {
                  old.cancel();
               }

               this.startPull(p, w, target, floor, hooked);
            }
         }
      }
   }

   private void startPull(final Player p, Weapon w, final Location target, boolean floor, final LivingEntity hooked) {
      World world = target.getWorld();
      if (hooked == null) {
         Fx.spawnParticle((World)world, CRUMBLE, target, 25, (double)0.25F, (double)0.25F, (double)0.25F, 0.05, CHAIN);
      } else {
         Fx.spawnParticle((World)world, CRUMBLE, target, 40, 0.35, 0.6, 0.35, 0.05, CHAIN);
      }

      Fx.sound(target, "minecraft:block.chain.break", 1.0F, 1.5F);
      final double seg = w.d("chain-segment-length", 0.22);
      final UUID id = p.getUniqueId();
      final boolean head = hooked instanceof Player;
      final boolean bounce = floor || head;
      BukkitRunnable r = new BukkitRunnable() {
         int ticks;
         int stuck;
         Location last = p.getLocation();

         private void leap(boolean flat) {
            if (flat) {
               Vector v = p.getLocation().getDirection().setY(0).normalize().multiply((double)0.5F).setY(1.1);
               p.setVelocity(v);
            } else {
               p.setVelocity(new Vector((double)0.0F, 1.2, (double)0.0F));
            }

         }

         public void run() {
            if (p.isOnline() && !p.isDead() && p.getWorld().equals(target.getWorld())) {
               if (hooked != null && hooked.isValid() && hooked.getWorld().equals(target.getWorld())) {
                  target.setX(hooked.getLocation().getX());
                  target.setY(hooked.getLocation().getY() + (head ? hooked.getEyeHeight() : hooked.getHeight() / (double)2.0F));
                  target.setZ(hooked.getLocation().getZ());
               }

               Location loc = p.getLocation();
               KnightfallMoves.this.drawChain(loc.clone().add((double)0.0F, (double)1.0F, (double)0.0F), target, seg);
               if (hooked != null && hooked.isValid()) {
                  Fx.spawnParticle((World)target.getWorld(), KnightfallMoves.CRUMBLE, target, 4, 0.3, (double)0.5F, 0.3, 0.02, KnightfallMoves.CHAIN);
               }

               p.getWorld().playSound(loc, Sound.BLOCK_CHAIN_STEP, 2.0F, 0.9F);
               if (head && hooked.isValid() && p.getBoundingBox().overlaps(hooked.getBoundingBox())) {
                  Fx.sound(loc, "minecraft:block.chain.break", 2.0F, 1.0F);
                  Fx.spawnParticle((World)target.getWorld(), Particle.EXPLOSION, target, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
                  this.leap(true);
                  KnightfallMoves.this.pulls.remove(id, this);
                  this.cancel();
               } else if (!(loc.distanceSquared(target) < (double)2.5F) && !(p.getEyeLocation().distanceSquared(target) < (double)2.5F)) {
                  if (this.ticks > 0 && this.ticks % 5 == 0) {
                     if (loc.distanceSquared(this.last) < 0.2) {
                        if (++this.stuck >= 2) {
                           this.leap(bounce);
                           KnightfallMoves.this.pulls.remove(id, this);
                           this.cancel();
                           return;
                        }
                     } else {
                        this.stuck = 0;
                     }

                     this.last = loc;
                  }

                  Vector pull = target.toVector().subtract(loc.toVector());
                  double len = pull.length();
                  if (len > 0.001) {
                     pull.normalize().multiply(Math.min(1.6, (double)0.5F + len * 0.12));
                     p.setVelocity(pull);
                  }

                  if (this.ticks > 60) {
                     KnightfallMoves.this.pulls.remove(id, this);
                     this.cancel();
                  } else {
                     ++this.ticks;
                  }
               } else {
                  Fx.sound(loc, "minecraft:block.chain.break", 2.0F, 1.0F);
                  if (bounce) {
                     this.leap(true);
                  }

                  KnightfallMoves.this.pulls.remove(id, this);
                  this.cancel();
               }
            } else {
               KnightfallMoves.this.pulls.remove(id, this);
               this.cancel();
            }
         }
      };
      this.pulls.put(id, r);
      r.runTaskTimer(this.plugin, 0L, 1L);
   }

   void throwHammer(Player p, Weapon w, ItemStack hand) {
      UUID id = p.getUniqueId();
      if (!this.flights.containsKey(id) && this.plugin.cooldowns().ready(p, "knightfall_throw")) {
         this.plugin.cooldowns().start(p, "knightfall_throw", "&e&lHammer Throw", net.kyori.adventure.bossbar.BossBar.Color.YELLOW, Math.max(1, w.i("hammer-throw-cooldown-seconds", 30)) * 20);
         ItemStack item = hand.clone();
         item.setAmount(1);
         Fx.sound(p.getLocation(), "minecraft:item.trident.throw", 1.0F, 0.5F);
         Fx.sound(p.getLocation(), "minecraft:item.armor.equip_chain", 1.0F, 2.0F);
         Location eye = p.getEyeLocation();
         Vector dir = eye.getDirection().normalize();
         ItemDisplay display = Fx.itemDisplay(eye.clone(), item, 1.0F, ItemDisplayTransform.NONE, Billboard.FIXED);
         display.setInterpolationDelay(0);
         display.setInterpolationDuration(0);
         display.setTeleportDuration(2);
         display.setTransformation(HAMMER_POSE);
         Flight f = new Flight(p, display, eye.clone(), dir, w.d("hammer-throw-range", (double)45.0F), w.d("hammer-throw-damage", (double)7.0F), w.d("hammer-throw-flight-speed", 1.7), w.d("hammer-throw-return-speed", 1.7), Math.max(1, w.i("hammer-throw-turning-delay-ticks", 15)), w.d("chain-segment-length", 0.22));
         f.pull = w.d("hammer-throw-pull", (double)5.0F);
         f.pullTicks = Math.max(6, w.i("hammer-throw-pull-ticks", 20));
         this.flights.put(id, f);
         f.run();
         if (this.flights.get(id) == f) {
            f.runTaskTimer(this.plugin, 1L, 1L);
         }

      }
   }

   private void hammerKillFx(final Location at) {
      final World w = at.getWorld();
      if (w != null) {
         Fx.spawnParticle((World)w, Particle.DUST, at, 45, 0.55, 0.8, 0.55, (double)0.0F, KILL_BLACK_BIG);
         Fx.spawnParticle((World)w, Particle.DUST, at, 30, 0.7, 0.9, 0.7, (double)0.0F, KILL_BLACK_MID);
         Fx.spawnParticle((World)w, Particle.SQUID_INK, at, 25, (double)0.5F, 0.7, (double)0.5F, 0.08);
         Fx.spawnParticle((World)w, Particle.ELECTRIC_SPARK, at, 70, (double)1.5F, (double)1.5F, (double)1.5F, 0.3);
         Fx.spawnParticle((World)w, Particle.POOF, at, 6, 0.4, 0.6, 0.4, 0.02);
         Fx.sound(at, "minecraft:entity.bat.takeoff", 1.0F, 0.8F);
         Fx.sound(at, "minecraft:entity.bat.ambient", 1.2F, 0.7F);
         (new BukkitRunnable() {
            int t;

            public void run() {
               if (this.t >= 20) {
                  this.cancel();
               } else {
                  if (this.t < 20) {
                     int n = Math.max(2, 14 - this.t / 2);
                     Fx.spawnParticle((World)w, Particle.DUST, at.clone().add((double)0.0F, (double)this.t * 0.01, (double)0.0F), n, 0.6, 0.8, 0.6, (double)0.0F, KnightfallMoves.KILL_BLACK_BIG);
                     if (this.t % 2 == 0) {
                        Fx.spawnParticle((World)w, Particle.DUST, at, 2, (double)0.5F, 0.7, (double)0.5F, (double)0.0F, KnightfallMoves.KILL_BLACK_MID);
                     }
                  }

                  Fx.spawnParticle(w, Particle.ELECTRIC_SPARK, at.clone().add((double)0.0F, (double)0.5F + (double)this.t * 0.02, (double)0.0F), this.t < 12 ? 6 : 3, 1.8, 1.8, 1.8, 0.2);
                  if (this.t % 4 == 1 && Fx.RNG.nextDouble() < (double)0.75F) {
                     float pitch = 0.6F + Fx.RNG.nextFloat() * 0.9F;
                     Fx.sound(at, "minecraft:entity.bat.ambient", Math.max(0.3F, 1.1F - (float)this.t / 30.0F), pitch);
                  }

                  if (this.t == 8) {
                     Fx.sound(at, "minecraft:entity.bat.loop", 0.6F, 0.8F + Fx.RNG.nextFloat() * 0.4F);
                  }

                  ++this.t;
               }
            }
         }).runTaskTimer(this.plugin, 1L, 1L);
      }
   }

   private final class Flight extends BukkitRunnable {
      final Player player;
      final ItemDisplay display;
      final Vector dir;
      final double maxDist;
      final double damage;
      final double flightSpeed;
      final double returnSpeed;
      final double seg;
      final int turnDelay;
      Location curr;
      int state;
      int timer;
      double traveled;
      LivingEntity caught;
      double pull = (double)5.0F;
      int pullTicks = 20;
      float spinAngle;

      Flight(Player player, ItemDisplay display, Location start, Vector dir, double maxDist, double damage, double flightSpeed, double returnSpeed, int turnDelay, double seg) {
         this.player = player;
         this.display = display;
         this.curr = start;
         this.dir = dir;
         this.maxDist = maxDist;
         this.damage = damage;
         this.flightSpeed = flightSpeed;
         this.returnSpeed = returnSpeed;
         this.turnDelay = turnDelay;
         this.seg = seg;
      }

      void abort() {
         this.cancel();
         Fx.remove(this.display);
      }

      private void finish() {
         Fx.remove(this.display);
         if (this.caught != null) {
            this.caught.setFallDistance(0.0F);
         }

         KnightfallMoves.this.flights.remove(this.player.getUniqueId(), this);
         this.cancel();
      }

      private void turn() {
         this.state = 1;
         this.timer = this.turnDelay;
      }

      private void place() {
         this.curr.setDirection(this.dir);
         this.display.teleport(this.curr);
         this.spinAngle += 0.6F;
         this.display.setInterpolationDelay(0);
         this.display.setInterpolationDuration(2);
         this.display.setTransformation(new Transformation(new Vector3f(), (new Quaternionf()).rotateY(this.spinAngle).rotateX(((float)Math.PI / 2F)).rotateY((float)Math.PI), new Vector3f(1.0F, 1.0F, 1.0F), new Quaternionf()));
      }

      public void run() {
         if (this.player.isOnline() && !this.player.isDead() && this.display.isValid()) {
            Location anchor = this.player.getEyeLocation().subtract((double)0.0F, 0.2, (double)0.0F);
            KnightfallMoves.this.drawChain(anchor, this.curr, this.seg);
            World world = this.curr.getWorld();
            if (this.state != 0) {
               if (this.caught != null && this.caught.getLocation().getBlock().getType() == Material.COBWEB) {
                  Fx.sound(this.player.getLocation(), "minecraft:block.chain.break", 1.0F, 1.0F);
                  this.caught.setFallDistance(0.0F);
                  this.caught = null;
               }

               Vector vec = anchor.toVector().subtract(this.curr.toVector());
               double speed = this.state == 1 ? this.returnSpeed / (double)3.0F : this.returnSpeed;
               if (this.state == 1 && --this.timer <= 0) {
                  this.state = 2;
               }

               if (vec.length() < (double)2.0F) {
                  if (this.caught != null) {
                     this.caught.setFallDistance(0.0F);
                     this.caught.setVelocity(new Vector(0, 0, 0));
                     this.caught = null;
                  }

                  this.finish();
               } else {
                  this.curr.add(vec.normalize().multiply(speed));
                  this.place();
                  if (this.caught != null && !this.caught.isDead()) {
                     this.caught.setFallDistance(0.0F);
                  }

               }
            } else {
               LivingEntity target = null;

               for(Entity e : world.getNearbyEntities(this.curr, 1.4, 1.4, 1.4)) {
                  if (!e.equals(this.player) && !e.equals(this.display) && !e.isDead() && e instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)e;
                     if (Fx.valid(this.player, le)) {
                        target = le;
                        break;
                     }
                  }
               }

               if (target != null) {
                  Location deathAt = target.getLocation().add((double)0.0F, target.getHeight() * (double)0.5F, (double)0.0F);
                  Fx.pierce(target, this.damage, this.player);
                  Fx.sound(this.curr, "minecraft:entity.player.attack.crit", 1.0F, 0.5F);
                  if (target.isDead() || target.getHealth() <= (double)0.0F) {
                     KnightfallMoves.this.hammerKillFx(deathAt);
                  }

                  this.caught = target;
                  Fx.hookPull(this.player, target, this.pull, this.pullTicks);
                  this.turn();
               } else {
                  RayTraceResult r = world.rayTrace(this.curr, this.dir.clone(), this.flightSpeed + 0.2, FluidCollisionMode.NEVER, true, (double)0.0F, (ex) -> false);
                  if (r != null && r.getHitBlock() != null) {
                     this.curr = r.getHitPosition().toLocation(world).subtract(this.dir.clone().multiply(0.65));
                     this.place();
                     this.turn();
                  }
               }

               if (this.state == 0) {
                  this.traveled += this.flightSpeed;
                  this.curr.add(this.dir.clone().multiply(this.flightSpeed));
                  this.place();
               }

               if (this.traveled >= this.maxDist && this.state == 0) {
                  this.turn();
               }

            }
         } else {
            this.finish();
         }
      }
   }
}
