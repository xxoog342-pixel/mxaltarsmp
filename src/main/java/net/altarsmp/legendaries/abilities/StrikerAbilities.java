package net.altarsmp.legendaries.abilities;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class StrikerAbilities {
   public static final String ID = "striker";
   private static final String STAB = "striker_stab";
   private final AltarSMP plugin;
   private final Map<UUID, Mode> modes = new HashMap();
   private static final int BEAM_UPDATE_TICKS = 2;
   private static final Set<Material> ALWAYS_PROTECTED;

   public StrikerAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void shutdown() {
      this.modes.clear();
   }

   public void cleanup(Player p) {
      this.modes.remove(p.getUniqueId());
   }

   private Mode mode(Player p) {
      return (Mode)this.modes.getOrDefault(p.getUniqueId(), StrikerAbilities.Mode.STAB);
   }

   public void onSwap(Player p, Weapon w) {
      Mode next = this.mode(p) == StrikerAbilities.Mode.STAB ? StrikerAbilities.Mode.NUKE : StrikerAbilities.Mode.STAB;
      this.modes.put(p.getUniqueId(), next);
      p.sendActionBar(Text.parse(next == StrikerAbilities.Mode.STAB ? "&eMode: &cStab Shot" : "&eMode: &aNuke Shot"));
      p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, SoundCategory.PLAYERS, 0.8F, next == StrikerAbilities.Mode.STAB ? 0.8F : 1.4F);
   }

   public void onShoot(Player p, Weapon w, EntityShootBowEvent e) {
      if (p.isSneaking()) {
         if (!this.plugin.stun().isStunned((Entity)p)) {
            if (!((double)e.getForce() < w.d("min-draw", 0.9))) {
               if (this.mode(p) == StrikerAbilities.Mode.NUKE) {
                  if (this.plugin.cooldowns().ready(p, "striker_nuke")) {
                     this.plugin.cooldowns().start(p, "striker_nuke", "&a&lNuke Shot", Color.GREEN, w.ticks("nuke-cooldown-seconds", (double)120.0F));
                     Location from = e.getProjectile().getLocation();
                     Vector dir = e.getProjectile().getVelocity();
                     e.setCancelled(true);
                     p.updateInventory();
                     this.launchStar(p, w, from, dir);
                  }
               } else if (this.plugin.cooldowns().ready(p, "striker_stab")) {
                  Location target = this.findTarget(p, w.d("stab-range", (double)100.0F));
                  e.setCancelled(true);
                  p.updateInventory();
                  if (target == null) {
                     p.sendActionBar(Text.parse("&c&nNo target in range"));
                  } else {
                     this.plugin.cooldowns().start(p, "striker_stab", "&c&lStab Shot", Color.YELLOW, w.ticks("stab-cooldown-seconds", (double)90.0F));
                     this.stab(p, w, target);
                  }
               }
            }
         }
      }
   }

   private void launchStar(final Player shooter, final Weapon w, Location from, Vector aim) {
      final World world = from.getWorld();
      if (aim.lengthSquared() < 1.0E-6) {
         aim = shooter.getEyeLocation().getDirection();
      }

      final Vector vel = aim.clone().normalize().multiply(w.d("nuke-star-speed", (double)2.0F));
      final double gravity = w.d("nuke-star-gravity", 0.012);
      final int maxTicks = Math.max(1, w.i("nuke-star-max-ticks", 1200));
      final Location cur = from.clone();
      Fx.sound(from, "entity.firework_rocket.launch", 1.0F, 1.3F);
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (shooter.isOnline() && ++this.t <= maxTicks) {
               vel.setY(vel.getY() - gravity);
               double len = vel.length();
               RayTraceResult hit = world.rayTraceBlocks(cur, vel.clone().normalize(), len, FluidCollisionMode.NEVER, true);
               if (hit == null && cur.getY() < (double)(world.getMinHeight() - 16)) {
                  this.cancel();
               } else {
                  Vector step = vel.clone();

                  for(int k = 0; k < 5; ++k) {
                     Location l = cur.clone().add(step.clone().multiply((double)k / (double)5.0F));
                     Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, l, 2, 0.05, 0.05, 0.05, 0.02);
                  }

                  if (hit != null) {
                     this.cancel();
                     Location at = hit.getHitPosition().toLocation(world);
                     StrikerAbilities.starBurst(world, at);
                     StrikerAbilities.this.riseStar(shooter, w, at);
                  } else {
                     cur.add(vel);
                     StrikerAbilities.starBurst(world, cur);
                  }
               }
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 1L, 1L);
   }

   private void riseStar(final Player shooter, final Weapon w, final Location at) {
      final World world = at.getWorld();
      double rise = Math.max((double)4.0F, w.d("nuke-rise-height", (double)40.0F));
      final int riseTicks = Math.max(2, w.i("nuke-rise-ticks", 20));
      RayTraceResult up = world.rayTraceBlocks(at.clone().add((double)0.0F, (double)0.5F, (double)0.0F), new Vector(0, 1, 0), rise, FluidCollisionMode.NEVER, true);
      final double apexY = at.getY() + (up != null ? Math.max((double)1.0F, up.getHitPosition().getY() - at.getY() - (double)1.0F) : rise);
      final double x = at.getX();
      final double z = at.getZ();
      final double y0 = at.getY();
      Fx.sound(at, "entity.firework_rocket.launch", 1.2F, 0.8F);
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (!shooter.isOnline()) {
               this.cancel();
            } else {
               ++this.t;
               double frac = Math.min((double)1.0F, (double)this.t / (double)riseTicks);
               double prevY = y0 + (apexY - y0) * Math.max((double)0.0F, (double)(this.t - 1) / (double)riseTicks);
               double y = y0 + (apexY - y0) * frac;

               for(double yy = prevY; yy <= y; yy += (double)0.5F) {
                  StrikerAbilities.starBurst(world, new Location(world, x, yy, z));
                  Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, new Location(world, x, yy - (double)1.0F, z), 2, 0.03, 0.4, 0.03, 0.01);
               }

               Location now = new Location(world, x, y, z);
               Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, now, 8, 0.45, 0.45, 0.45, 0.15);
               if (this.t % 3 == 1) {
                  Fx.sound(now, "entity.firework_rocket.twinkle", 1.0F, 0.7F + 0.8F * (float)frac);
               }

               if (this.t >= riseTicks) {
                  this.cancel();
                  Location top = new Location(world, x, apexY, z);
                  if (w.b("nuke-sky-burst", false)) {
                     Fx.spawnParticle(world, Particle.FIREWORK, top, w.i("nuke-firework-particles", 60), (double)0.0F, (double)0.0F, (double)0.0F, (double)0.25F);
                     Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, top, 30, 0.2, 0.2, 0.2, 0.3);
                     Fx.sound(top, "entity.firework_rocket.blast_far", 1.5F, 1.2F);
                     Fx.sound(top, "entity.firework_rocket.twinkle_far", 1.5F, 1.0F);
                  }

                  StrikerAbilities.this.starFall(shooter, w, at, top.getY());
               }

            }
         }
      }).runTaskTimer(this.plugin, 1L, 1L);
   }

   private static void starBurst(World world, Location l) {
      Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, l, 10, 0.12, 0.12, 0.12, 0.05);
   }

   private void starFall(Player shooter, final Weapon w, final Location at, double skyY) {
      final World world = at.getWorld();
      final int radius = Math.max(8, w.i("nuke-radius", 40));
      int total = Math.max(1, w.i("nuke-impact-count", 40));
      int centerRadius = Math.max(1, w.i("nuke-center-crater-radius", 15));
      int centerDepth = Math.max(1, w.i("nuke-center-crater-depth", 6));
      double innerDamage = w.d("nuke-inner-damage", (double)8.0F);
      double outerDamage = w.d("nuke-outer-damage", (double)4.0F);
      int innerRadius = w.i("nuke-inner-radius", 20);
      final boolean breakBlocks = w.b("nuke-break-blocks", true);
      final Random rng = Fx.RNG;
      final boolean skyBurst = w.b("nuke-sky-burst", false);

      for(int i = 0; i < (skyBurst ? 120 : 0); ++i) {
         Location l = new Location(world, at.getX() + (rng.nextDouble() - (double)0.5F) * (double)radius, skyY + rng.nextDouble() * (double)15.0F, at.getZ() + (rng.nextDouble() - (double)0.5F) * (double)radius);
         Fx.spawnParticle((World)world, Particle.FIREWORK, l, 5, (double)1.0F, (double)2.0F, (double)1.0F, 0.1);
      }

      world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3.0F, 0.8F);
      world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3.0F, 1.2F);
      List<Impact> impacts = new ArrayList();
      int cx = at.getBlockX();
      int cz = at.getBlockZ();
      impacts.add(new Impact(groundAt(world, cx, cz), centerRadius, centerDepth));
      int rest = Math.max(0, total - 1);
      int ringA = rest / 5;
      int ringB = rest * 3 / 10;
      int ringC = rest - ringA - ringB;

      for(int i = 0; i < ringA; ++i) {
         double a = rng.nextDouble() * Math.PI * (double)2.0F;
         double d = (double)3.0F + rng.nextDouble() * (double)9.0F;
         impacts.add(new Impact(groundAt(world, (int)Math.floor((double)cx + Math.cos(a) * d), (int)Math.floor((double)cz + Math.sin(a) * d)), 7 + rng.nextInt(2), 4 + rng.nextInt(2)));
      }

      for(int i = 0; i < ringB; ++i) {
         double a = rng.nextDouble() * Math.PI * (double)2.0F;
         double d = (double)12.0F + rng.nextDouble() * (double)radius * 0.35;
         impacts.add(new Impact(groundAt(world, (int)Math.floor((double)cx + Math.cos(a) * d), (int)Math.floor((double)cz + Math.sin(a) * d)), 8 + rng.nextInt(3), 4 + rng.nextInt(2)));
      }

      for(int i = 0; i < ringC; ++i) {
         double a = (double)i * ((Math.PI * 2D) / (double)ringC) + (rng.nextDouble() - (double)0.5F) * 0.3;
         double d = (double)radius * (double)0.75F + rng.nextDouble() * (double)radius * (double)0.25F;
         impacts.add(new Impact(groundAt(world, (int)Math.floor((double)cx + Math.cos(a) * d), (int)Math.floor((double)cz + Math.sin(a) * d)), 9 + rng.nextInt(3), 4 + rng.nextInt(3)));
      }

      final Particle.DustOptions white = new Particle.DustOptions(org.bukkit.Color.WHITE, 2.0F);
      (new BukkitRunnable() {
         int n;

         public void run() {
            if (skyBurst && this.n++ < 15) {
               Location l = at.clone().add((rng.nextDouble() - (double)0.5F) * (double)radius, (double)20.0F + rng.nextDouble() * (double)10.0F, (rng.nextDouble() - (double)0.5F) * (double)radius);
               world.playSound(l, Sound.ENTITY_FIREWORK_ROCKET_BLAST_FAR, 1.5F, 0.7F + rng.nextFloat() * 0.8F);
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 3L);
      int[] landTick = new int[impacts.size()];
      int tick = 20;

      for(int i = 0; i < landTick.length; ++tick) {
         int batch = 1 + rng.nextInt(2);

         for(int k = 0; k < batch && i < landTick.length; ++i) {
            landTick[i] = tick;
            ++k;
         }
      }

      final int fall = Math.max(6, w.i("nuke-fall-ticks", 16));
      double slant = Math.toRadians(w.d("nuke-star-tilt-degrees", (double)28.0F));
      double skyHeight = w.d("nuke-star-start-height", (double)40.0F);
      double heading = rng.nextDouble() * Math.PI * (double)2.0F;
      double offX = Math.cos(heading) * Math.tan(slant) * skyHeight;
      double offZ = Math.sin(heading) * Math.tan(slant) * skyHeight;

      for(int i = 0; i < impacts.size(); ++i) {
         final Impact im = (Impact)impacts.get(i);
         int land = landTick[i];
         final Vector from = new Vector(im.at().getX() + offX, Math.max(im.at().getY() + skyHeight, skyY), im.at().getZ() + offZ);
         final Vector step = (new Vector(im.at().getX(), im.at().getY(), im.at().getZ())).subtract(from).multiply((double)1.0F / (double)fall);
         final Vector dir = step.clone().normalize();
         final double stepLen = step.length();
         (new BukkitRunnable() {
            final Vector pos = from.clone();
            int t;

            public void run() {
               ++this.t;
               Vector a = this.pos.clone();
               RayTraceResult hit = world.rayTraceBlocks(new Location(world, a.getX(), a.getY(), a.getZ()), dir, stepLen, FluidCollisionMode.NEVER, true);
               Vector b = hit != null ? hit.getHitPosition() : a.clone().add(step);
               double len = a.distance(b);
               int steps = Math.max(1, (int)Math.ceil(len / 0.4));

               for(int k = 0; k <= steps; ++k) {
                  Vector pt = a.clone().add(b.clone().subtract(a).multiply((double)k / (double)steps));
                  Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, pt.getX(), pt.getY(), pt.getZ(), 1, 0.03, 0.03, 0.03, (double)0.0F, (Object)null, true);
               }

               if (hit != null && hit.getHitBlock() != null) {
                  this.cancel();
                  Location at = new Location(world, b.getX(), (double)hit.getHitBlock().getY() + (double)1.0F, b.getZ());
                  StrikerAbilities.this.impact(world, new Impact(at, im.radius(), im.depth()), white, breakBlocks, w);
               } else {
                  this.pos.add(step);
                  if (this.pos.getY() < (double)(world.getMinHeight() - 16) || this.t > fall * 6) {
                     this.cancel();
                  }

               }
            }
         }).runTaskTimer(this.plugin, (long)Math.max(1, land - fall), 1L);
      }

      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (shooter.isOnline()) {
            this.starFallDamage(shooter, at, innerDamage, outerDamage, innerRadius, radius);
         }

      }, (long)(tick + 4));
   }

   private static Location groundAt(World world, int x, int z) {
      world.getChunkAt(x >> 4, z >> 4).load();
      int y = world.getHighestBlockYAt(x, z);
      return new Location(world, (double)x + (double)0.5F, (double)y + (double)1.0F, (double)z + (double)0.5F);
   }

   private void impact(World world, Impact im, Particle.DustOptions white, boolean breakBlocks, Weapon w) {
      Location at = im.at();
      double r = (double)im.radius();
      Random rng = Fx.RNG;
      Fx.spawnParticle((World)world, Particle.GUST, at, 75 + rng.nextInt(30), r * 0.4, (double)1.5F, r * 0.4, 0.15, (Object)null, true);
      Fx.spawnParticle((World)world, Particle.GUST, at.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 38, r * 0.3, (double)0.5F, r * 0.3, 0.1);
      Fx.spawnParticle((World)world, Particle.GUST, at.clone().add((double)0.0F, (double)0.5F, (double)0.0F), 20, r * 0.6, 0.3, r * 0.6, 0.2);
      Fx.spawnParticle((World)world, Particle.EXPLOSION_EMITTER, at, 2, (double)0.5F, 0.3, (double)0.5F, (double)0.0F, (Object)null, true);
      world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2F, 0.6F + rng.nextFloat());
      world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.5F, 0.7F + rng.nextFloat() * 0.4F);
      world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.6F, 0.8F + rng.nextFloat() * 0.4F);
      if (breakBlocks) {
         this.carve(world, at, im.radius(), im.depth(), w);
      }

   }

   private void carve(World world, Location at, int radius, int depth, Weapon w) {
      Set<Material> prot = new HashSet(ALWAYS_PROTECTED);

      for(String s : w.settings.getStringList("nuke-protected-blocks")) {
         Material m = Material.matchMaterial(s);
         if (m != null) {
            prot.add(m);
         }
      }

      int bx = at.getBlockX();
      int bz = at.getBlockZ();
      int top = at.getBlockY() - 1;
      int up = Math.max(0, w.i("nuke-crater-height", 8));
      double jag = w.d("nuke-crater-jaggedness", 1.6);
      int ri = radius + 2;

      for(int dx = -ri; dx <= ri; ++dx) {
         for(int dz = -ri; dz <= ri; ++dz) {
            double t = Math.sqrt((double)(dx * dx + dz * dz)) / ((double)radius * ((double)1.0F + (Fx.RNG.nextDouble() - (double)0.5F) * 0.2));
            if (!(t > (double)1.0F)) {
               int bd = (int)Math.round((double)depth * ((double)1.0F - t * t) + (Fx.RNG.nextDouble() - (double)0.5F) * (double)2.0F * jag);
               if (bd > 0) {
                  int floor = Math.max(world.getMinHeight(), top - bd + 1);

                  for(int y = Math.min(world.getMaxHeight() - 1, top + up); y >= floor; --y) {
                     Block b = world.getBlockAt(bx + dx, y, bz + dz);
                     Material type = b.getType();
                     if (!type.isAir() && !b.isLiquid() && !prot.contains(type) && !(type.getHardness() < 0.0F) && type != Material.SPAWNER && type != Material.TRIAL_SPAWNER && (!type.isInteractable() || !(b.getState(false) instanceof Container))) {
                        b.setType(Material.AIR, false);
                     }
                  }
               }
            }
         }
      }

   }

   private void starFallDamage(Player owner, Location centre, double inner, double outer, int innerRadius, int radius) {
      World world = centre.getWorld();

      for(Entity e : world.getNearbyEntities(centre, (double)(radius + 1), (double)51.0F, (double)(radius + 1))) {
         if (Fx.valid(owner, e)) {
            LivingEntity le = (LivingEntity)e;
            double dist = le.getLocation().distance(centre);
            if (!(dist > (double)radius)) {
               le.setNoDamageTicks(0);
               Fx.pierce(le, dist <= (double)innerRadius ? inner : outer, owner);
            }
         }
      }

   }

   private Location findTarget(Player p, double range) {
      World world = p.getWorld();
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection();
      RayTraceResult er = world.rayTraceEntities(eye, dir, range, 0.6, (e) -> Fx.valid(p, e));
      RayTraceResult br = world.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
      double ed = er != null && er.getHitEntity() != null ? er.getHitPosition().distance(eye.toVector()) : Double.MAX_VALUE;
      double bd = br != null && br.getHitBlock() != null ? br.getHitPosition().distance(eye.toVector()) : Double.MAX_VALUE;
      if (ed < Double.MAX_VALUE && ed <= bd) {
         return floorBelow(er.getHitEntity().getLocation());
      } else {
         return bd < Double.MAX_VALUE ? br.getHitBlock().getLocation().add((double)0.5F, (double)1.0F, (double)0.5F) : null;
      }
   }

   private static Location floorBelow(Location l) {
      World world = l.getWorld();
      int x = l.getBlockX();
      int z = l.getBlockZ();
      int y = l.getBlockY();

      for(int i = 0; i < 8; ++i) {
         Block b = world.getBlockAt(x, y - i, z);
         if (!b.isPassable()) {
            return new Location(world, (double)x + (double)0.5F, (double)b.getY() + (double)1.0F, (double)z + (double)0.5F);
         }
      }

      return new Location(world, (double)x + (double)0.5F, l.getY(), (double)z + (double)0.5F);
   }

   private static ItemStack modelItem(Material m, String model) {
      return Fx.modelItem(m, model);
   }

   private static double fxScale(Weapon w) {
      return Math.max(0.05, Math.min((double)2.0F, w.d("stab-particle-scale", (double)0.5F)));
   }

   private static int sc(Weapon w, int n) {
      return Math.max(1, (int)Math.round((double)n * fxScale(w)));
   }

   private static int bedrockFloor(World world, Location ground) {
      int x = ground.getBlockX();
      int z = ground.getBlockZ();
      int min = world.getMinHeight();

      for(int y = Math.min(ground.getBlockY(), world.getMaxHeight() - 1); y >= min; --y) {
         if (world.getBlockAt(x, y, z).getType() == Material.BEDROCK) {
            return y + 1;
         }
      }

      return min;
   }

   private void stab(final Player p, final Weapon w, final Location ground) {
      final World world = ground.getWorld();
      float width = (float)w.d("stab-beam-width", (double)4.0F);
      float above = (float)w.d("stab-beam-height", (double)64.0F);
      final int floorY = w.b("stab-to-bedrock", true) ? bedrockFloor(world, ground) : Math.max(world.getMinHeight(), (int)Math.floor(ground.getY() - w.d("stab-beam-below", (double)4.0F)));
      float below = (float)(ground.getY() - (double)floorY);
      float height = below + above;
      final ItemDisplay display = Fx.itemDisplay(ground, modelItem(Material.RED_CONCRETE, "altarsmp:items/red_beam"), 1.0F, ItemDisplayTransform.NONE, Billboard.FIXED);
      display.setBrightness(new Display.Brightness(15, 15));
      display.setViewRange(3.0F);
      display.setDisplayWidth(width * 2.0F);
      display.setDisplayHeight(height);
      int growTicks = Math.max(0, w.i("stab-grow-ticks", 10));
      float startWidth = growTicks > 0 ? Math.min(width, (float)w.d("stab-grow-start-width", 0.1)) : width;
      final Beam beam = new Beam(display, startWidth, below, above, (float)w.d("stab-beam-spin-degrees-per-second", (double)120.0F));
      if (growTicks > 0) {
         beam.narrow(width, growTicks);
      }

      beam.apply(0);
      this.warn(p, w, ground);
      final int fuse = Math.max(1, w.i("stab-fuse-ticks", 60));
      final int orbitColumns = Math.max(1, w.i("stab-orbit-columns", 12));
      final double orbitRadius = w.d("stab-orbit-radius", (double)5.0F);
      (new BukkitRunnable() {
         public void run() {
            if (!display.isValid()) {
               this.cancel();
            } else {
               beam.tick();
            }
         }
      }).runTaskTimer(this.plugin, 2L, 2L);
      (new BukkitRunnable() {
         int t = 0;
         double ringRadius = (double)0.0F;
         int spin = 20;

         public void run() {
            if (!display.isValid()) {
               Fx.remove(display);
               this.cancel();
            } else {
               ++this.t;
               StrikerAbilities.this.sparkRing(world, ground, this.ringRadius, this.spin, orbitColumns);
               if (this.ringRadius < orbitRadius) {
                  this.ringRadius = Math.min(orbitRadius, this.ringRadius + (double)0.5F);
               } else {
                  --this.spin;
               }

               if (this.t >= fuse) {
                  this.cancel();
                  StrikerAbilities.this.detonate(p, w, ground, beam, floorY);
               }

            }
         }
      }).runTaskTimer(this.plugin, 1L, 1L);
   }

   private void warn(Player shooter, Weapon w, Location ground) {
      double radius = Math.max(w.d("stab-warning-radius", (double)5.0F), w.d("stab-beam-width", (double)4.0F) / (double)2.0F);
      Title title = Title.title(Component.empty(), Text.parse("&cWARNING: &eSTAB SHOT IMMINENT"), Times.times(Duration.ofMillis(Math.round(w.d("stab-warning-fade-in-seconds", 0.1) * (double)1000.0F)), Duration.ofMillis(Math.round(w.d("stab-warning-stay-seconds", (double)1.0F) * (double)1000.0F)), Duration.ofMillis(Math.round(w.d("stab-warning-fade-out-seconds", 0.4) * (double)1000.0F))));
      boolean includeShooter = w.b("stab-warning-include-shooter", true);

      for(Player other : ground.getWorld().getPlayers()) {
         if ((other != shooter || includeShooter) && (other.getGameMode() != GameMode.SPECTATOR || other == shooter)) {
            double dx = other.getLocation().getX() - ground.getX();
            double dz = other.getLocation().getZ() - ground.getZ();
            if (!(dx * dx + dz * dz > radius * radius)) {
               other.showTitle(title);
            }
         }
      }

   }

   private void sparkRing(World world, Location ground, double radius, int spinDegrees, int columns) {
      for(int i = 0; i < columns; ++i) {
         double a = Math.toRadians((double)spinDegrees + (double)i * ((double)360.0F / (double)columns));
         double x = ground.getX() + radius * Math.cos(a);
         double z = ground.getZ() + radius * Math.sin(a);

         for(double h = (double)0.0F; h < (double)2.0F; h += 0.2) {
            Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, x, ground.getY() + h, z, 0, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, (Object)null, true);
         }
      }

   }

   private void detonate(Player owner, Weapon w, Location ground, Beam beam, int floorY) {
      World world = ground.getWorld();
      Location centre = ground.clone();
      world.playSound(centre, "minecraft:entity.dragon_fireball.explode", SoundCategory.PLAYERS, 4.0F, 1.0F);
      float pole = (float)w.d("stab-pole-width", 0.15);
      ItemDisplay display = beam.display;
      display.setItemStack(modelItem(Material.CLAY_BALL, "altarsmp:items/white_beam"));
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (display.isValid()) {
            beam.narrow(pole, 4);
         }

      }, 1L);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.remove(display), 6L);
      this.damage(owner, w, centre);
      this.explosionFx(w, centre);
      this.whiteBurst(w, centre);
      this.shake(w, centre);
      this.crater(w, centre, floorY);
   }

   private void damage(Player owner, Weapon w, Location centre) {
      World world = centre.getWorld();
      double radius = w.d("stab-radius", (double)7.0F);
      double direct = Math.min(radius, w.d("stab-direct-radius", (double)3.0F));
      double full = w.d("stab-damage", (double)40.0F);
      double edge = w.d("stab-edge-damage", (double)12.0F);
      double launch = w.d("stab-launch", (double)1.0F);

      for(Entity e : world.getNearbyEntities(centre, radius, (double)24.0F, radius)) {
         if (Fx.valid(owner, e)) {
            LivingEntity le = (LivingEntity)e;
            Location l = le.getLocation();
            double dx = l.getX() - centre.getX();
            double dz = l.getZ() - centre.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (!(dist > radius)) {
               double amount = dist <= direct ? full : full + (edge - full) * ((dist - direct) / Math.max(0.001, radius - direct));
               le.setNoDamageTicks(0);
               Fx.pierce(le, amount, owner);
               le.setNoDamageTicks(0);
               if (!le.isDead() && !(launch <= (double)0.0F)) {
                  Vector out = new Vector(dx, (double)0.0F, dz);
                  if (out.lengthSquared() < 1.0E-4) {
                     out = new Vector(0, 0, 1);
                  }

                  out.normalize().multiply(0.45).setY(launch);
                  le.setVelocity(out);
               }
            }
         }
      }

   }

   private void whiteBurst(Weapon w, Location centre) {
      World world = centre.getWorld();
      if (world != null) {
         double inner = w.d("stab-burst-inner-radius", (double)3.0F);
         double outer = w.d("stab-burst-outer-radius", (double)7.0F);
         double spacing = Math.max(0.15, w.d("stab-burst-spacing", (double)0.5F));
         Location origin = centre.clone().add((double)0.0F, (double)0.5F, (double)0.0F);
         cloudRing(world, origin, inner, spacing);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> cloudRing(world, origin, outer, spacing), 4L);
      }
   }

   private static void cloudRing(World world, Location origin, double radius, double spacing) {
      if (!(radius <= (double)0.0F)) {
         int n = Math.max(8, (int)Math.floor((Math.PI * 2D) * radius / spacing));

         for(int i = 1; i <= n; ++i) {
            double a = (Math.PI * 2D) * (double)i / (double)n;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            Location start = origin.clone().add(dx * 0.1, (double)0.0F, dz * 0.1);
            Fx.spawnParticle((World)world, Particle.CLOUD, start, 0, dx * radius, (double)0.0F, dz * radius, 0.1, (Object)null, true);
         }

      }
   }

   private void explosionFx(Weapon w, final Location centre) {
      final World world = centre.getWorld();
      double pillarHeight = (double)30.0F;
      final double beamHalf = w.d("stab-beam-width", (double)4.0F) / (double)2.0F;
      BlockData groundData = groundData(world, centre);
      Fx.spawnParticle(world, Particle.EXPLOSION_EMITTER, centre.clone().add((double)0.0F, (double)1.0F, (double)0.0F), sc(w, 4), beamHalf, 0.4, beamHalf, (double)0.0F);
      Fx.spawnParticle((World)world, Particle.BLOCK, centre.clone().add((double)0.0F, (double)0.5F, (double)0.0F), sc(w, 220), beamHalf, 0.3, beamHalf, 0.45, groundData);
      Fx.spawnParticle((World)world, Particle.WHITE_ASH, centre.clone().add((double)0.0F, (double)1.5F, (double)0.0F), sc(w, 400), beamHalf * (double)2.5F, (double)2.5F, beamHalf * (double)2.5F, 0.6, (Object)null, true);
      Fx.spawnParticle((World)world, Particle.WHITE_ASH, centre.clone().add((double)0.0F, (double)4.0F, (double)0.0F), sc(w, 250), (double)4.0F, (double)5.0F, (double)4.0F, 0.3, (Object)null, true);
      final int pillarPuffs = sc(w, 2);
      final int footPuffs = sc(w, 7);
      final int sweepOneIn = Math.max(1, (int)Math.round((double)3.0F / fxScale(w)));
      (new BukkitRunnable() {
         int t = 0;

         public void run() {
            double top = Math.min((double)30.0F, (double)3.0F * (double)(this.t + 1));

            for(double y = Math.max((double)0.0F, top - (double)3.0F); y <= top; y += (double)2.0F) {
               for(int i = 0; i < pillarPuffs; ++i) {
                  Location at = centre.clone().add((Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * beamHalf * 0.6, y, (Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * beamHalf * 0.6);
                  Fx.spawnParticle((World)world, Particle.EXPLOSION, at, 0, (double)1.0F + Fx.RNG.nextDouble() * 2.2, (double)0.0F, (double)0.0F, (double)1.0F);
               }

               if (Fx.RNG.nextInt(sweepOneIn) == 0) {
                  Fx.spawnParticle((World)world, Particle.SWEEP_ATTACK, centre.getX() + (Fx.RNG.nextDouble() - (double)0.5F) * beamHalf * 1.4, centre.getY() + y, centre.getZ() + (Fx.RNG.nextDouble() - (double)0.5F) * beamHalf * 1.4, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
               }
            }

            if (this.t < 8) {
               for(int i = 0; i < footPuffs; ++i) {
                  double a = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
                  double r = beamHalf * 0.8 + Fx.RNG.nextDouble() * (double)4.5F;
                  Fx.spawnParticle((World)world, Particle.EXPLOSION, centre.clone().add(Math.cos(a) * r, 0.4 + Fx.RNG.nextDouble() * 1.6, Math.sin(a) * r), 0, (double)1.5F + Fx.RNG.nextDouble() * (double)2.5F, (double)0.0F, (double)0.0F, (double)1.0F);
               }
            }

            ++this.t;
            if (this.t >= 14) {
               this.cancel();
            }

         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private static BlockData groundData(World world, Location centre) {
      Block b = world.getBlockAt(centre.getBlockX(), (int)Math.round(centre.getY()) - 1, centre.getBlockZ());
      return b.getType().isAir() ? Material.STONE.createBlockData() : b.getBlockData();
   }

   private void shake(Weapon w, Location centre) {
      final double radius = w.d("stab-shake-radius", (double)20.0F);
      if (!(radius <= (double)0.0F)) {
         final double viewRadius = Math.max(radius, (double)64.0F);
         final double cosView = Math.cos(Math.toRadians((double)35.0F));
         final int ticks = Math.max(2, w.i("stab-shake-ticks", 16));
         double degrees = (double)0.5F;
         boolean hurt = false;
         final Location focus = centre.clone().add((double)0.0F, (double)2.0F, (double)0.0F);
         final World world = centre.getWorld();
         final Map<UUID, float[]> nudged = new HashMap();
         (new BukkitRunnable() {
            int t;

            public void run() {
               ++this.t;
               boolean last = this.t >= ticks;

               for(Player p : world.getPlayers()) {
                  float[] undo = (float[])nudged.remove(p.getUniqueId());
                  if (undo != null) {
                     Location l = p.getLocation();
                     p.setRotation(l.getYaw() - undo[0], StrikerAbilities.clampPitch(l.getPitch() - undo[1]));
                  }

                  if (!last && p.getGameMode() != GameMode.SPECTATOR) {
                     Location eye = p.getEyeLocation();
                     double dist = eye.distance(focus);
                     double reach;
                     if (dist <= radius) {
                        reach = radius;
                     } else {
                        if (!(dist <= viewRadius)) {
                           continue;
                        }

                        Vector to = focus.toVector().subtract(eye.toVector()).normalize();
                        if (eye.getDirection().dot(to) < cosView) {
                           continue;
                        }

                        RayTraceResult block = world.rayTraceBlocks(eye, to, dist, FluidCollisionMode.NEVER, true);
                        if (block != null) {
                           continue;
                        }

                        reach = viewRadius;
                     }

                     double strength = ((double)1.0F - dist / reach * 0.6) * ((double)1.0F - (double)(this.t - 1) / (double)ticks);
                     if (this.t % 2 == 1) {
                        float dy = (float)((Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * (double)0.5F * strength);
                        float dp = (float)((Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * (double)0.5F * strength);
                        Location l = p.getLocation();
                        float newPitch = StrikerAbilities.clampPitch(l.getPitch() + dp);
                        p.setRotation(l.getYaw() + dy, newPitch);
                        nudged.put(p.getUniqueId(), new float[]{dy, newPitch - l.getPitch()});
                     }
                  }
               }

               if (last) {
                  this.cancel();
               }

            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private static float clampPitch(float pitch) {
      return Math.max(-90.0F, Math.min(90.0F, pitch));
   }

   private void crater(Weapon w, final Location centre, int floorY) {
      if (w.b("stab-block-damage", true)) {
         final World world = centre.getWorld();
         final double radius = w.d("stab-crater-radius", (double)5.0F);
         final int up = Math.max(0, w.i("stab-crater-height", 64));
         double taper = 0.3;
         int layersPerTick = Integer.MAX_VALUE;
         final int surfaceY = (int)Math.floor(centre.getY()) - 1;
         final int bottom = Math.min(surfaceY, w.b("stab-to-bedrock", true) ? floorY : surfaceY - Math.max(1, w.i("stab-crater-depth", 14)));
         final int depth = Math.max(1, surfaceY - bottom);
         final int cx = centre.getBlockX();
         final int cz = centre.getBlockZ();
         final Set<Material> protectedTypes = new HashSet(ALWAYS_PROTECTED);

         for(String s : w.settings.getStringList("stab-protected-blocks")) {
            Material m = Material.matchMaterial(s);
            if (m != null) {
               protectedTypes.add(m);
            }
         }

         final double flare = Math.max((double)1.0F, 1.35);
         final int flareDepth = Math.max(1, 4);
         final List<Dug> dug = new ArrayList();
         final int maxDebris = Math.max(0, sc(w, w.i("stab-debris", 40)));
         int ri = (int)Math.ceil(radius * flare) + 2;
         double maxR = radius * flare + (double)0.5F;
         final List<int[]> cells = new ArrayList();

         for(int dx = -ri; dx <= ri; ++dx) {
            for(int dz = -ri; dz <= ri; ++dz) {
               if ((double)(dx * dx + dz * dz) <= maxR * maxR) {
                  cells.add(new int[]{dx, dz});
               }
            }
         }

         long budgetNanos = 0L;
         (new Runnable() {
            final int topY = Math.min(world.getMaxHeight() - 1, surfaceY + up);
            int y = Math.max(world.getMinHeight(), bottom);
            boolean thrown = false;

            public void run() {
               long deadline = Long.MAX_VALUE;
               int done = 0;

               while(done < Integer.MAX_VALUE && this.y <= this.topY) {
                  double below = (double)Math.max(0, surfaceY - this.y + 1);
                  double r = radius * ((double)1.0F - 0.3 * Math.min((double)1.0F, below / (double)depth));
                  if (below < (double)flareDepth) {
                     r += radius * (flare - (double)1.0F) * ((double)1.0F - below / (double)flareDepth);
                  }

                  for(int[] c : cells) {
                     int dx = c[0];
                     int dz = c[1];
                     double rr = r + (Fx.RNG.nextDouble() - (double)0.5F) * 0.9;
                     if (!((double)(dx * dx + dz * dz) > rr * rr)) {
                        Block b = world.getBlockAt(cx + dx, this.y, cz + dz);
                        Material type = b.getType();
                        if (!type.isAir() && !b.isLiquid() && !protectedTypes.contains(type) && !(type.getHardness() < 0.0F) && type != Material.SPAWNER && type != Material.TRIAL_SPAWNER && (!type.isInteractable() || !(b.getState(false) instanceof Container))) {
                           if (dug.size() < maxDebris * 6 && type.isSolid() && type.isOccluding() && this.y >= surfaceY - 3) {
                              dug.add(new Dug(b.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F), b.getBlockData()));
                           }

                           b.setType(Material.AIR, false);
                        }
                     }
                  }

                  ++this.y;
                  ++done;
                  if (System.nanoTime() > deadline) {
                     break;
                  }
               }

               if (!this.thrown && this.y > surfaceY) {
                  this.thrown = true;
                  StrikerAbilities.this.debris(centre, dug, maxDebris);
               }

               if (this.y > this.topY && !this.thrown) {
                  StrikerAbilities.this.debris(centre, dug, maxDebris);
               }

            }
         }).run();
      }
   }

   private void debris(Location centre, List<Dug> dug, int max) {
      if (!dug.isEmpty() && max > 0) {
         Collections.shuffle(dug, Fx.RNG);
         final int count = Math.min(max, dug.size());
         final BlockDisplay[] displays = new BlockDisplay[count];
         final BlockData[] blockData = new BlockData[count];
         final Vector[] vel = new Vector[count];
         final Location[] pos = new Location[count];
         final float[] size = new float[count];
         final Quaternionf[] rot = new Quaternionf[count];
         final Vector3f[] axis = new Vector3f[count];
         final float[] spin = new float[count];

         for(int i = 0; i < count; ++i) {
            Dug d = (Dug)dug.get(i);
            pos[i] = d.at().clone();
            Vector out = new Vector(pos[i].getX() - centre.getX(), (double)0.0F, pos[i].getZ() - centre.getZ());
            if (out.lengthSquared() < 1.0E-4) {
               out = new Vector(Fx.RNG.nextDouble() - (double)0.5F, (double)0.0F, Fx.RNG.nextDouble() - (double)0.5F);
            }

            out.normalize().multiply(0.1 + Fx.RNG.nextDouble() * 0.35);
            vel[i] = out.setY(0.9 + Fx.RNG.nextDouble() * 1.1);
            size[i] = 0.3F + Fx.RNG.nextFloat() * 0.9F;
            rot[i] = (new Quaternionf()).rotateXYZ(Fx.RNG.nextFloat() * 6.28F, Fx.RNG.nextFloat() * 6.28F, Fx.RNG.nextFloat() * 6.28F);
            axis[i] = new Vector3f(Fx.RNG.nextFloat() - 0.5F, Fx.RNG.nextFloat() - 0.5F, Fx.RNG.nextFloat() - 0.5F);
            if (axis[i].lengthSquared() < 1.0E-4F) {
               axis[i].set(0.0F, 1.0F, 0.0F);
            }

            axis[i].normalize();
            spin[i] = (Fx.RNG.nextFloat() * 0.35F + 0.1F) * (Fx.RNG.nextBoolean() ? 1.0F : -1.0F);
            BlockData data = d.data();
            blockData[i] = data;
            Transformation start = tumble(size[i], rot[i]);
            displays[i] = (BlockDisplay)Fx.track((BlockDisplay)pos[i].getWorld().spawn(pos[i], BlockDisplay.class, (e) -> {
               e.setBlock(data);
               e.setBillboard(Billboard.FIXED);
               e.setTransformation(start);
               e.setTeleportDuration(1);
               e.setPersistent(false);
            }));
         }

         (new BukkitRunnable() {
            int age = 0;

            public void run() {
               ++this.age;
               boolean any = false;

               for(int i = 0; i < count; ++i) {
                  BlockDisplay d = displays[i];
                  if (d != null) {
                     boolean landed = this.age > 12 && !pos[i].getBlock().isPassable();
                     if (d.isValid() && this.age <= 100 && !landed) {
                        any = true;
                        pos[i].add(vel[i]);
                        vel[i].setY(vel[i].getY() - 0.05).multiply(0.99);
                        d.teleport(pos[i]);
                        rot[i].rotateAxis(spin[i], axis[i].x, axis[i].y, axis[i].z);
                        d.setInterpolationDelay(0);
                        d.setInterpolationDuration(1);
                        d.setTransformation(StrikerAbilities.tumble(size[i], rot[i]));
                     } else {
                        if (landed && d.isValid()) {
                           Fx.spawnParticle((World)pos[i].getWorld(), Particle.BLOCK, pos[i], Math.max(3, (int)(size[i] * 10.0F)), (double)size[i] * 0.3, (double)size[i] * 0.3, (double)size[i] * 0.3, 0.05, blockData[i]);
                        }

                        Fx.remove(d);
                        displays[i] = null;
                     }
                  }
               }

               if (!any) {
                  this.cancel();
               }

            }
         }).runTaskTimer(this.plugin, 1L, 1L);
      }
   }

   private static Transformation tumble(float size, Quaternionf q) {
      Vector3f offset = (new Vector3f(-size / 2.0F, -size / 2.0F, -size / 2.0F)).rotate(q);
      return new Transformation(offset, new Quaternionf(q), new Vector3f(size, size, size), new Quaternionf());
   }

   static {
      ALWAYS_PROTECTED = Set.of(Material.BEDROCK, Material.END_PORTAL, Material.END_PORTAL_FRAME, Material.BARRIER, Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK, Material.STRUCTURE_BLOCK, Material.JIGSAW, Material.END_GATEWAY);
   }

   private static enum Mode {
      NUKE,
      STAB;

      // $FF: synthetic method
      private static Mode[] $values() {
         return new Mode[]{NUKE, STAB};
      }
   }

   private static record Impact(Location at, int radius, int depth) {
   }

   private static final class Beam {
      final ItemDisplay display;
      final float height;
      final float below;
      final float radiansPerUpdate;
      float width;
      float targetWidth;
      float widthStep;
      float angle;

      Beam(ItemDisplay display, float width, float below, float above, float degreesPerSecond) {
         this.display = display;
         this.below = below;
         this.height = below + above;
         this.width = width;
         this.targetWidth = width;
         this.radiansPerUpdate = (float)Math.toRadians((double)degreesPerSecond) * 2.0F / 20.0F;
      }

      void narrow(float to, int ticks) {
         this.targetWidth = to;
         this.widthStep = Math.abs(this.width - to) / (float)Math.max(1, ticks / 2);
      }

      void apply(int interpolationTicks) {
         this.display.setInterpolationDelay(0);
         this.display.setInterpolationDuration(interpolationTicks);
         this.display.setTransformation(new Transformation(new Vector3f(0.0F, this.height / 2.0F - this.below, 0.0F), (new Quaternionf()).rotateY(this.angle), new Vector3f(this.width, this.height, this.width), new Quaternionf()));
      }

      void tick() {
         this.angle = (this.angle + this.radiansPerUpdate) % ((float)Math.PI * 2F);
         if (this.width > this.targetWidth) {
            this.width = Math.max(this.targetWidth, this.width - this.widthStep);
         } else if (this.width < this.targetWidth) {
            this.width = Math.min(this.targetWidth, this.width + this.widthStep);
         }

         this.apply(2);
      }
   }

   private static record Dug(Location at, BlockData data) {
   }
}
