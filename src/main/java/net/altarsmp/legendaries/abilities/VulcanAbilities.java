package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Bolt;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.AbstractArrow.PickupStatus;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class VulcanAbilities {
   private final AltarSMP plugin;
   private static final Set<Material> NO_EFFECT;
   private static final int MAX_CRATER_DISPLAYS = 150;
   private static final long CRATER_DISPLAY_TICKS = 160L;

   public VulcanAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void onShoot(Player p, Weapon w) {
      if (p.isSneaking() && this.plugin.cooldowns().ready(p, "vulcan_wrath")) {
         this.wrath(p, w);
      } else {
         this.scatter(p, w);
      }

   }

   private void scatter(Player p, Weapon w) {
      Location eye = p.getEyeLocation();
      Fx.sound(eye, "entity.blaze.shoot", 1.0F, 0.8F);
      Fx.sound(eye, "entity.warden.sonic_boom", 1.0F, 1.5F);
      Fx.sound(eye, "entity.generic.extinguish_fire", 1.0F, 1.0F);
      Fx.sound(eye, "item.crossbow.shoot", 1.0F, 0.5F);
      double spread = Math.toRadians(w.d("scatter-spread-degrees", (double)4.0F));
      double speed = w.d("scatter-arrow-speed", (double)2.5F);
      Vector dir = eye.getDirection();
      this.arrow(p, eye, dir.clone(), speed, w.d("scatter-center-damage", (double)14.0F), w.ticks("scatter-fire-seconds", (double)5.0F), 3);
      double side = w.d("scatter-side-damage", (double)10.0F);
      this.arrow(p, eye, dir.clone().rotateAroundY(spread), speed, side, 0, 0);
      this.arrow(p, eye, dir.clone().rotateAroundY(-spread), speed, side, 0, 0);
   }

   private void arrow(Player p, Location eye, Vector dir, double speed, double damage, int fireTicks, int pierce) {
      Location start = eye.clone().add(dir.clone().multiply(0.8));
      final Arrow a = (Arrow)p.getWorld().spawn(start, Arrow.class, (ar) -> {
         ar.setShooter(p);
         ar.setVelocity(dir.clone().multiply(speed));
         ar.setDamage((double)0.0F);
         ar.setCritical(false);
         ar.setPickupStatus(PickupStatus.DISALLOWED);
         ar.setPierceLevel(pierce);
         ar.setPersistent(false);
         ar.getPersistentDataContainer().set(this.plugin.arrowDmgKey(), PersistentDataType.DOUBLE, damage);
         ar.getPersistentDataContainer().set(this.plugin.arrowFireKey(), PersistentDataType.INTEGER, fireTicks);
      });
      final boolean center = fireTicks > 0;
      (new BukkitRunnable() {
         int t;
         int stuck;

         public void run() {
            if (!a.isValid() || this.t++ > 120 || a.isInBlock() && ++this.stuck > 60) {
               if (a.isValid()) {
                  a.remove();
               }

               this.cancel();
            } else if (!a.isInBlock()) {
               Location l = a.getLocation();
               if (center) {
                  Fx.spawnParticle((World)l.getWorld(), Particle.FLAME, l, 3, 0.05, 0.05, 0.05, 0.01);
               } else {
                  Fx.spawnParticle((World)l.getWorld(), Particle.SOUL_FIRE_FLAME, l, 2, 0.05, 0.05, 0.05, 0.01);
               }

               Fx.spawnParticle((World)l.getWorld(), Particle.CRIT, l, 1, 0.05, 0.05, 0.05, (double)0.0F);
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   public void onArrowHit(ProjectileHitEvent e) {
      Projectile var3 = e.getEntity();
      if (var3 instanceof Arrow a) {
         Double dmg = (Double)a.getPersistentDataContainer().get(this.plugin.arrowDmgKey(), PersistentDataType.DOUBLE);
         if (dmg != null) {
            Entity var5 = e.getHitEntity();
            if (var5 instanceof LivingEntity) {
               LivingEntity target = (LivingEntity)var5;
               ProjectileSource var6 = a.getShooter();
               if (var6 instanceof Player) {
                  Player shooter = (Player)var6;
                  if (target != shooter && Fx.valid(shooter, target)) {
                     Integer fire = (Integer)a.getPersistentDataContainer().get(this.plugin.arrowFireKey(), PersistentDataType.INTEGER);
                     Fx.pierce(target, dmg, shooter);
                     if (!target.isDead()) {
                        target.playHurtAnimation(0.0F);
                     }

                     if (fire != null && fire > 0) {
                        target.setFireTicks(fire);
                     }

                  } else {
                     e.setCancelled(true);
                  }
               }
            }
         }
      }
   }

   private void wrath(Player p, Weapon w) {
      this.plugin.cooldowns().start(p, "vulcan_wrath", "&6&lVulcan's Wrath", Color.YELLOW, w.ticks("wrath-cooldown-seconds", (double)45.0F));
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection();
      Fx.sound(eye, "item.crossbow.shoot", 1.0F, 0.5F);
      Fx.sound(eye, "entity.warden.sonic_boom", 1.0F, 1.0F);
      Vector recoil = dir.clone().multiply(-w.d("wrath-recoil", (double)1.0F));
      recoil.setY(Math.max(recoil.getY(), (double)0.25F));
      p.setVelocity(recoil);
      Location start = eye.clone().add(dir.clone().multiply(1.2));
      dir = Fx.aim(p, start);
      BlockDisplay vis = Fx.blockDisplay(start, Material.MAGMA_BLOCK, 0.9F);
      (new Bolt(p, start, dir.clone().multiply(w.d("wrath-speed", (double)1.75F)))).gravity(w.d("wrath-gravity", 0.01)).life(120).maxRange((double)100.0F).radius(0.6).visual(vis).tickEvery(2).onTick((b) -> {
         Location at = b.loc.clone();
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.spawnParticle((World)at.getWorld(), Particle.FLAME, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.05), 3L);
      }).onEnd((b) -> {
         Location at = b.loc.clone();
         if (b.vel.lengthSquared() > 1.0E-6) {
            at.add(b.vel.clone().normalize().multiply(0.8));
         }

         this.explode(p, w, at);
      }).launch(this.plugin);
   }

   private void explode(Player owner, Weapon w, Location at) {
      World world = at.getWorld();
      double r = w.d("wrath-radius", (double)4.0F);
      boolean effects = !NO_EFFECT.contains(at.getBlock().getType());
      if (effects) {
         Fx.spawnParticle((World)world, Particle.EXPLOSION_EMITTER, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         Fx.sound(at, "entity.generic.explode", 3.0F, 0.5F);

         for(int i = 0; i < 3; ++i) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.spawnParticle((World)world, Particle.FLAME, at, 50, (double)0.0F, (double)0.0F, (double)0.0F, 0.3), (long)i);
         }
      }

      for(Entity e : world.getNearbyEntities(at, r, r, r)) {
         if (Fx.valid(owner, e)) {
            LivingEntity le = (LivingEntity)e;
            if (!(le.getLocation().distance(at) > r + (double)1.0F)) {
               le.damage(w.d("wrath-damage", (double)30.0F), owner);
               le.setFireTicks(w.ticks("wrath-fire-seconds", (double)10.0F));
            }
         }
      }

      if (effects && w.settings.getBoolean("wrath-block-damage", true)) {
         boolean real = this.plugin.destroyBlocks();
         int[] shown = new int[]{0};
         Set<Material> protectedTypes = new HashSet(NO_EFFECT);

         for(String s : w.settings.getStringList("protected-blocks")) {
            Material m = Material.matchMaterial(s);
            if (m != null) {
               protectedTypes.add(m);
            }
         }

         int ri = (int)Math.ceil(r);
         Block centre = at.getBlock();
         double lavaChance = 0.2;
         double magmaChance = 0.4;
         double stackChance = (double)0.25F;
         double fireChance = 0.45;
         BlockFace[] faces = new BlockFace[]{BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.DOWN};
         List<Block> targets = new ArrayList();
         List<Block> openFaces = new ArrayList();

         for(int x = -ri; x <= ri; ++x) {
            for(int y = -ri; y <= ri; ++y) {
               for(int z = -ri; z <= ri; ++z) {
                  if (!((double)(x * x + y * y + z * z) > r * r)) {
                     Block b = centre.getRelative(x, y, z);
                     Material t = b.getType();
                     if (!Tag.LEAVES.isTagged(t) && (b.isLiquid() || !b.isPassable()) && !protectedTypes.contains(t) && !(t.getHardness() < 0.0F)) {
                        List<Block> options = new ArrayList(6);

                        for(BlockFace f : faces) {
                           Block n = b.getRelative(f);
                           if (n.isPassable() && !n.isLiquid()) {
                              options.add(n);
                           }
                        }

                        if (!options.isEmpty()) {
                           Block up = b.getRelative(BlockFace.UP);
                           Block open = options.contains(up) ? up : (Block)options.get(Fx.RNG.nextInt(options.size()));
                           targets.add(b);
                           openFaces.add(open);
                        }
                     }
                  }
               }
            }
         }

         for(int i = 0; i < targets.size(); ++i) {
            Block ground = (Block)targets.get(i);
            Block above = (Block)openFaces.get(i);
            Material gm = null;
            if (Fx.RNG.nextDouble() < lavaChance) {
               gm = Material.LAVA;
            }

            if (Fx.RNG.nextDouble() < magmaChance) {
               gm = Material.MAGMA_BLOCK;
            }

            if (gm != null) {
               this.place(ground, gm, real, gm == Material.LAVA, shown);
            }

            if (above.isPassable() && !above.isLiquid()) {
               if (gm != Material.LAVA && Fx.RNG.nextDouble() < stackChance) {
                  this.place(above, Material.MAGMA_BLOCK, real, false, shown);
                  above = above.getRelative(above.getFace(ground) == null ? BlockFace.UP : above.getFace(ground).getOppositeFace());
                  if (!above.isPassable() || above.isLiquid()) {
                     continue;
                  }
               }

               if (gm != Material.LAVA && Fx.RNG.nextDouble() < fireChance) {
                  this.place(above, Material.FIRE, real, false, shown);
               }
            }
         }

      }
   }

   private void place(Block b, Material m, boolean real, boolean physics, int[] shown) {
      if (real) {
         b.setType(m, physics);
      } else {
         int var10003 = shown[0];
         int var10000 = shown[0];
         shown[0] = var10003 + 1;
         if (var10000 < 150) {
            Location c = b.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F);
            BlockDisplay d = Fx.blockDisplay(c, m == Material.LAVA ? Material.MAGMA_BLOCK : m, m == Material.FIRE ? 1.0F : 1.01F);
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.remove(d), 160L);
         }
      }
   }

   static {
      NO_EFFECT = Set.of(Material.BEDROCK, Material.END_PORTAL, Material.END_PORTAL_FRAME, Material.BARRIER, Material.COMMAND_BLOCK, Material.END_GATEWAY);
   }
}
