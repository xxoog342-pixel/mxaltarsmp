package net.altarsmp.legendaries.util;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class Bolt {
   public final Player owner;
   public Location loc;
   public Vector vel;
   private final Location origin;
   private double gravity;
   private double drag = (double)1.0F;
   private double hitH = (double)1.0F;
   private double hitV = (double)1.0F;
   private double maxRange = (double)40.0F;
   private int life = 100;
   private int age;
   private int tickEvery = 1;
   private boolean stopOnEntity = true;
   private boolean stopOnBlock = true;
   private Entity visual;
   private Consumer<Bolt> onTick;
   private Consumer<Bolt> onEnd;
   private Consumer<Bolt> onMove;
   private BiConsumer<Bolt, LivingEntity> onHit;
   private Predicate<LivingEntity> filter = (e) -> true;
   private final Set<UUID> alreadyHit = new HashSet();
   private BukkitRunnable task;
   private boolean done;
   private boolean hug;
   private double hugOffset = (double)0.5F;
   private boolean mud;
   private double travelled;
   private double curveAt;
   private double curveRate;
   private int curveSign;
   private boolean curving;
   private boolean noCurve;
   private boolean glide;
   private double maxClimb = Double.MAX_VALUE;
   private double lastSurface = Double.NaN;

   public Bolt(Player owner, Location start, Vector velocityPerTick) {
      this.owner = owner;
      this.loc = start.clone();
      this.origin = start.clone();
      this.vel = velocityPerTick.clone();
   }

   public Bolt gravity(double g) {
      this.gravity = g;
      return this;
   }

   public Bolt drag(double d) {
      this.drag = d;
      return this;
   }

   public Bolt radius(double r) {
      this.hitH = r;
      this.hitV = r;
      return this;
   }

   public Bolt radius(double horizontal, double vertical) {
      this.hitH = horizontal;
      this.hitV = vertical;
      return this;
   }

   public Bolt life(int ticks) {
      this.life = ticks;
      return this;
   }

   public Bolt maxRange(double blocks) {
      this.maxRange = blocks;
      return this;
   }

   public Bolt tickEvery(int ticks) {
      this.tickEvery = Math.max(1, ticks);
      return this;
   }

   public Bolt stopOnEntity(boolean b) {
      this.stopOnEntity = b;
      return this;
   }

   public Bolt stopOnBlock(boolean b) {
      this.stopOnBlock = b;
      return this;
   }

   public Bolt visual(Entity e) {
      this.visual = e;
      return this;
   }

   public Bolt hugSurface(double heightAboveGround) {
      this.hug = true;
      this.hugOffset = heightAboveGround;
      return this;
   }

   public Bolt mudslideMove(double heightAboveGround) {
      this.mud = true;
      this.hugOffset = heightAboveGround;
      this.curveAt = 0.55 + ThreadLocalRandom.current().nextDouble() * 0.2;
      return this;
   }

   public Bolt glideMove(double heightAboveGround) {
      this.mudslideMove(heightAboveGround);
      this.glide = true;
      this.noCurve = true;
      return this;
   }

   public Bolt maxClimb(double blocks) {
      this.maxClimb = blocks;
      return this;
   }

   public Bolt noCurve() {
      this.noCurve = true;
      return this;
   }

   public Bolt onMove(Consumer<Bolt> c) {
      this.onMove = c;
      return this;
   }

   public Bolt onTick(Consumer<Bolt> c) {
      this.onTick = c;
      return this;
   }

   public Bolt onHit(BiConsumer<Bolt, LivingEntity> c) {
      this.onHit = c;
      return this;
   }

   public Bolt onEnd(Consumer<Bolt> c) {
      this.onEnd = c;
      return this;
   }

   public Bolt hitCondition(Predicate<LivingEntity> p) {
      this.filter = p;
      return this;
   }

   public int age() {
      return this.age;
   }

   public Bolt launch(Plugin plugin) {
      this.task = new BukkitRunnable() {
         public void run() {
            if (Bolt.this.done) {
               this.cancel();
            } else {
               World w = Bolt.this.loc.getWorld();
               if (Bolt.this.hug || Bolt.this.mud) {
                  Bolt.this.vel.setY(0);
               }

               label114: {
                  double len = Bolt.this.vel.length();
                  if (len > 1.0E-6) {
                     Vector dir = Bolt.this.vel.clone().normalize();
                     int steps = Math.max(1, (int)Math.ceil(len / (Bolt.this.mud ? (double)0.25F : (double)0.5F)));
                     double stepLen = len / (double)steps;

                     for(int i = 0; i < steps; ++i) {
                        if (Bolt.this.stopOnBlock && !Bolt.this.hug && !Bolt.this.mud) {
                           RayTraceResult br = w.rayTraceBlocks(Bolt.this.loc, dir, stepLen, FluidCollisionMode.NEVER, true);
                           if (br != null) {
                              Bolt.this.loc = br.getHitPosition().toLocation(w, Bolt.this.loc.getYaw(), Bolt.this.loc.getPitch());
                              Bolt.this.finish();
                              return;
                           }
                        }

                        if (Bolt.this.glide) {
                           if (!Bolt.this.glideAdvance(w, dir, stepLen)) {
                              Bolt.this.finish();
                              return;
                           }
                        } else if (Bolt.this.mud) {
                           if (!Bolt.this.mudAdvance(w, dir, stepLen)) {
                              Bolt.this.finish();
                              return;
                           }
                        } else {
                           Bolt.this.loc.add(dir.clone().multiply(stepLen));
                           if (Bolt.this.hug && !Bolt.this.snapToGround(w)) {
                              Bolt.this.finish();
                              return;
                           }
                        }

                        LivingEntity hit = Bolt.this.firstHit(w);
                        if (hit != null) {
                           Bolt.this.alreadyHit.add(hit.getUniqueId());
                           if (Bolt.this.onHit != null) {
                              Bolt.this.onHit.accept(Bolt.this, hit);
                           }

                           if (Bolt.this.stopOnEntity) {
                              Bolt.this.finish();
                              return;
                           }
                        }

                        if (Bolt.this.mud) {
                           if (Bolt.this.travelled >= Bolt.this.maxRange) {
                              break label114;
                           }
                        } else if (Bolt.this.loc.distanceSquared(Bolt.this.origin) >= Bolt.this.maxRange * Bolt.this.maxRange) {
                           break label114;
                        }
                     }
                  }

                  Bolt.this.vel.setY(Bolt.this.vel.getY() - Bolt.this.gravity);
                  Bolt.this.vel.multiply(Bolt.this.drag);
                  if (Bolt.this.vel.lengthSquared() > 1.0E-8) {
                     Bolt.this.loc.setDirection(Bolt.this.vel);
                  }

                  if (Bolt.this.visual != null && Bolt.this.visual.isValid()) {
                     Bolt.this.visual.teleport(Bolt.this.loc);
                  }

                  if (Bolt.this.onMove != null) {
                     Bolt.this.onMove.accept(Bolt.this);
                  }

                  if (Bolt.this.onTick != null && Bolt.this.age % Bolt.this.tickEvery == 0) {
                     Bolt.this.onTick.accept(Bolt.this);
                  }

                  if (++Bolt.this.age >= Bolt.this.life) {
                     Bolt.this.finish();
                  }

                  return;
               }

               Bolt.this.finish();
            }
         }
      };
      this.task.runTaskTimer(plugin, 0L, 1L);
      return this;
   }

   private static boolean solidAt(World w, int x, int y, int z) {
      return w.getBlockAt(x, y, z).getType().isSolid();
   }

   private boolean glideAdvance(World w, Vector dir, double step) {
      double nx = this.loc.getX() + dir.getX() * step;
      double nz = this.loc.getZ() + dir.getZ() * step;
      int bx = (int)Math.floor(nx);
      int bz = (int)Math.floor(nz);
      int minY = w.getMinHeight();
      if (Double.isNaN(this.lastSurface)) {
         int sx = (int)Math.floor(this.loc.getX());
         int sz = (int)Math.floor(this.loc.getZ());
         this.lastSurface = Math.floor(this.loc.getY());

         for(int y = (int)Math.floor(this.loc.getY()) + 1; y >= Math.max(minY, (int)Math.floor(this.loc.getY()) - 8); --y) {
            if (solidAt(w, sx, y, sz) && !solidAt(w, sx, y + 1, sz)) {
               this.lastSurface = (double)y + (double)1.0F;
               break;
            }
         }
      }

      int surface = (int)Math.floor(this.lastSurface + 1.0E-6);
      int climb = (int)Math.floor(this.maxClimb + 1.0E-6);
      boolean wall = true;

      for(int k = 0; k <= climb; ++k) {
         if (!solidAt(w, bx, surface + k, bz)) {
            wall = false;
            break;
         }
      }

      if (wall) {
         return false;
      } else {
         int top = surface + climb - 1;
         int bottom = Math.max(minY, surface - 6);

         for(int gy = top; gy >= bottom; --gy) {
            if (solidAt(w, bx, gy, bz) && !solidAt(w, bx, gy + 1, bz)) {
               this.loc.setX(nx);
               this.loc.setZ(nz);
               this.loc.setY((double)gy + (double)1.0F + this.hugOffset);
               this.lastSurface = (double)gy + (double)1.0F;
               this.travelled += step;
               return true;
            }
         }

         this.loc.setX(nx);
         this.loc.setZ(nz);
         this.loc.subtract((double)0.0F, step, (double)0.0F);
         this.lastSurface = Math.floor(this.loc.getY());
         this.travelled += step;
         return this.loc.getY() > (double)minY;
      }
   }

   private boolean mudAdvance(World w, Vector dir, double step) {
      double nx = this.loc.getX() + dir.getX() * step;
      double nz = this.loc.getZ() + dir.getZ() * step;
      int bx = (int)Math.floor(nx);
      int bz = (int)Math.floor(nz);
      if (this.glide && !Double.isNaN(this.lastSurface) && this.maxClimb < (double)64.0F) {
         int base = (int)Math.floor(this.lastSurface + 1.0E-6);
         boolean wall = true;

         for(int k = 0; k <= (int)Math.floor(this.maxClimb + 1.0E-6); ++k) {
            if (!w.getBlockAt(bx, base + k, bz).getType().isSolid()) {
               wall = false;
               break;
            }
         }

         if (wall) {
            return false;
         }
      }

      int top = (int)Math.floor(this.loc.getY() + (double)3.0F);
      int bottom = Math.max(w.getMinHeight(), (int)Math.floor(this.loc.getY() - (double)4.0F));
      int groundY = Integer.MIN_VALUE;

      for(int y = top; y >= bottom; --y) {
         if (w.getBlockAt(bx, y, bz).getType().isSolid()) {
            groundY = y;
            break;
         }
      }

      boolean climbing = false;
      if (groundY != Integer.MIN_VALUE) {
         double targetY = (double)groundY + (double)1.0F + this.hugOffset;
         if (Double.isNaN(this.lastSurface)) {
            this.lastSurface = (double)groundY + (double)1.0F;
         }

         if (this.glide && targetY > this.loc.getY() + 0.2) {
            if ((double)groundY + (double)1.0F - this.lastSurface > this.maxClimb + 1.0E-6) {
               return false;
            }

            climbing = true;
            this.loc.setX(nx);
            this.loc.setZ(nz);
            this.loc.setY(Math.min(targetY, this.loc.getY() + step * (double)2.0F));
            this.travelled += step;
         } else if (targetY > this.loc.getY() + 0.2) {
            if ((double)groundY + (double)1.0F - this.lastSurface > this.maxClimb + 1.0E-6) {
               return false;
            }

            climbing = true;
            double climb = step * 0.45;
            this.loc.add((double)0.0F, climb, (double)0.0F);
            this.travelled += climb;
         } else {
            this.loc.setX(nx);
            this.loc.setZ(nz);
            this.loc.setY(targetY);
            this.lastSurface = (double)groundY + (double)1.0F;
            this.travelled += step;
         }
      } else {
         this.loc.setX(nx);
         this.loc.setZ(nz);
         this.loc.subtract((double)0.0F, step, (double)0.0F);
         this.travelled += step;
         if (this.loc.getY() <= (double)w.getMinHeight()) {
            return false;
         }
      }

      if (!this.noCurve && !climbing && this.travelled / this.maxRange >= this.curveAt) {
         if (!this.curving) {
            this.curving = true;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            this.curveSign = r.nextBoolean() ? 1 : -1;
            this.curveRate = 0.015 + r.nextDouble() * 0.015;
         }

         double angle = (double)this.curveSign * this.curveRate * (step / 0.225);
         dir.rotateAroundY(angle);
         this.vel.rotateAroundY(angle);
      }

      return true;
   }

   private boolean snapToGround(World w) {
      Location top = this.loc.clone().add((double)0.0F, (double)1.0F, (double)0.0F);
      if (!top.getBlock().isPassable()) {
         return false;
      } else {
         RayTraceResult r = w.rayTraceBlocks(top, new Vector(0, -1, 0), (double)8.0F, FluidCollisionMode.NEVER, true);
         if (r == null) {
            this.loc.add((double)0.0F, (double)-0.5F, (double)0.0F);
            return this.loc.getY() > (double)w.getMinHeight();
         } else {
            this.loc.setY(r.getHitPosition().getY() + this.hugOffset);
            return true;
         }
      }
   }

   private LivingEntity firstHit(World w) {
      LivingEntity best = null;
      double bestD = Double.MAX_VALUE;

      for(Entity e : w.getNearbyEntities(this.loc, this.hitH, this.hitV, this.hitH)) {
         if (Fx.valid(this.owner, e) && !this.alreadyHit.contains(e.getUniqueId())) {
            LivingEntity le = (LivingEntity)e;
            if (this.filter.test(le)) {
               double d = le.getLocation().add((double)0.0F, le.getHeight() / (double)2.0F, (double)0.0F).distanceSquared(this.loc);
               if (d < bestD) {
                  bestD = d;
                  best = le;
               }
            }
         }
      }

      return best;
   }

   public void stop() {
      this.finish();
   }

   private void finish() {
      if (!this.done) {
         this.done = true;
         if (this.task != null) {
            this.task.cancel();
         }

         Fx.remove(this.visual);
         if (this.onEnd != null) {
            this.onEnd.accept(this);
         }

      }
   }
}
