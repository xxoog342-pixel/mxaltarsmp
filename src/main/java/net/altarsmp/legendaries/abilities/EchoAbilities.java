package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EchoAbilities {
   public static final String ID = "echo";
   private static final String CD_BLAST = "echo_blast";
   private static final String CD_SHRIEK = "echo_shriek";
   private static final Set<Material> ALWAYS_PROTECTED;
   private final AltarSMP plugin;
   private final Set<ItemDisplay> displays = new HashSet();

   public EchoAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void shutdown() {
      for(ItemDisplay d : new ArrayList(this.displays)) {
         d.remove();
      }

      this.displays.clear();
   }

   private static void sp(World w, Particle p, Location l, int count, double ox, double oy, double oz, double extra) {
      Fx.spawnParticle((World)w, p, l, count, ox, oy, oz, extra, (Object)null, true);
   }

   private static void sp(World w, Particle p, Location l, int count, double ox, double oy, double oz, double extra, int data) {
      Fx.spawnParticle((World)w, p, l, count, ox, oy, oz, extra, data, true);
   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.shriek(p, w);
      } else {
         this.sonicBlast(p, w);
      }

   }

   private void sonicBlast(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "echo_blast")) {
         this.plugin.cooldowns().start(p, "echo_blast", "&5&lSonic Blast", Color.PURPLE, w.ticks("sonic-blast-cooldown-seconds", (double)40.0F));
         p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.PLAYERS, 2.0F, 1.0F);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline() && !p.isDead()) {
               this.fireBlast(p, w);
            }

         }, (long)Math.max(1, w.i("sonic-blast-charge-ticks", 30)));
      }
   }

   private void fireBlast(final Player p, Weapon w) {
      Weapon held = this.plugin.weapons().held(p);
      if (held != null && "echo".equals(held.id)) {
         Location eye = p.getEyeLocation();
         Vector dir = eye.getDirection().normalize();
         final World world = eye.getWorld();
         p.setVelocity(dir.clone().multiply(-w.d("sonic-blast-recoil", (double)1.0F)));
         p.swingMainHand();
         world.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 1.0F, 1.0F);
         sp(world, Particle.SONIC_BOOM, eye.clone().add(dir.clone().multiply((double)1.5F)), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         double speed = w.d("sonic-blast-speed", (double)2.0F);
         final double damage = w.d("sonic-blast-damage", (double)10.0F);
         double range = Math.max((double)1.0F, w.d("sonic-blast-range", (double)30.0F));
         final int maxTicks = Math.max(1, (int)Math.ceil(range / Math.max(0.1, speed)));
         final boolean breakBlocks = w.b("break-blocks", true);
         final double tunnelWidth = Math.max((double)0.5F, w.d("tunnel-width", (double)2.5F));
         final double tunnelHeight = Math.max((double)0.5F, w.d("tunnel-height", (double)3.5F));
         final boolean destroyContainers = w.b("destroy-containers", false);
         final Set<Material> protectedTypes = protectedTypes(w);
         final ItemDisplay sword = (ItemDisplay)world.spawn(eye.clone().add(dir.clone().multiply((double)0.5F)), ItemDisplay.class, (d) -> {
            d.setItemStack(w.create());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setPersistent(false);
            d.setTransformation(new Transformation(new Vector3f(0.0F, 0.0F, 0.0F), new Quaternionf(new AxisAngle4f((float)Math.toRadians((double)90.0F), 1.0F, 0.0F, 0.0F)), new Vector3f(1.5F, 1.5F, 1.5F), new Quaternionf()));
         });
         this.displays.add(sword);
         final Vector step = dir.clone().multiply(speed);
         final Set<UUID> struck = new HashSet();
         final Set<Long> done = new HashSet();
         (new BukkitRunnable() {
            int age = 0;
            int solidTicks = 0;

            private void end() {
               sword.remove();
               EchoAbilities.this.displays.remove(sword);
               this.cancel();
            }

            public void run() {
               if (sword.isValid() && this.age < maxTicks) {
                  sword.setTeleportDuration(2);
                  sword.setInterpolationDelay(0);
                  sword.setInterpolationDuration(2);
                  Location prev = sword.getLocation();
                  Location at = prev.clone().add(step);
                  if (breakBlocks) {
                     EchoAbilities.tunnel(world, prev, at, tunnelWidth, tunnelHeight, destroyContainers, protectedTypes, done);
                  }

                  sword.teleport(at);
                  Transformation tr = sword.getTransformation();
                  tr.getLeftRotation().rotateY((float)Math.toRadians((double)30.0F));
                  sword.setTransformation(tr);
                  EchoAbilities.sp(world, Particle.SHRIEK, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, 0);
                  EchoAbilities.sp(world, Particle.SOUL_FIRE_FLAME, at, 8, (double)0.0F, (double)0.0F, (double)0.0F, 0.2);

                  for(Entity e : world.getNearbyEntities(at, (double)2.0F, (double)2.0F, (double)2.0F)) {
                     if (e instanceof LivingEntity) {
                        LivingEntity le = (LivingEntity)e;
                        if (!e.equals(p) && !(e instanceof Display) && !(e instanceof ArmorStand)) {
                           if (le instanceof Player) {
                              Player pl = (Player)le;
                              if (pl.getGameMode() == GameMode.SPECTATOR) {
                                 continue;
                              }
                           }

                           if (struck.add(le.getUniqueId())) {
                              Fx.trueDamage(le, damage, p);
                              Location hit = le.getLocation().add((double)0.0F, le.getHeight() / (double)2.0F, (double)0.0F);
                              EchoAbilities.sp(world, Particle.SHRIEK, hit, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, 0);
                              EchoAbilities.sp(world, Particle.SONIC_BOOM, hit, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
                              EchoAbilities.sp(world, Particle.SOUL_FIRE_FLAME, hit, 24, (double)0.5F, 0.6, (double)0.5F, 0.15);
                           }
                        }
                     }
                  }

                  if (at.getBlock().getType().isSolid()) {
                     ++this.solidTicks;
                     EchoAbilities.sp(world, Particle.SHRIEK, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, 0);
                     world.playSound(at, Sound.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.PLAYERS, 0.8F, 1.2F);
                     if (this.solidTicks > 3) {
                        this.end();
                        return;
                     }
                  }

                  ++this.age;
               } else {
                  this.end();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      } else {
         this.plugin.cooldowns().cancel(p, "echo_blast", false);
      }
   }

   private static Set<Material> protectedTypes(Weapon w) {
      Set<Material> prot = new HashSet(ALWAYS_PROTECTED);

      for(String s : w.settings.getStringList("protected-blocks")) {
         Material m = Material.matchMaterial(s);
         if (m != null) {
            prot.add(m);
         }
      }

      return prot;
   }

   private static void tunnel(World world, Location from, Location to, double width, double height, boolean destroyContainers, Set<Material> prot, Set<Long> done) {
      Vector line = to.toVector().subtract(from.toVector());
      double len = line.length();
      int samples = Math.max(1, (int)Math.ceil(len / (double)0.5F));
      int rw = (int)Math.ceil(width);
      int rh = (int)Math.ceil(height);
      double w2 = width * width;
      double h2 = height * height;

      for(int s = 0; s <= samples; ++s) {
         double cx = from.getX() + line.getX() * (double)s / (double)samples;
         double cy = from.getY() + line.getY() * (double)s / (double)samples;
         double cz = from.getZ() + line.getZ() * (double)s / (double)samples;
         int bx = (int)Math.floor(cx);
         int by = (int)Math.floor(cy);
         int bz = (int)Math.floor(cz);

         for(int dx = -rw; dx <= rw; ++dx) {
            for(int dy = -rh; dy <= rh; ++dy) {
               for(int dz = -rw; dz <= rw; ++dz) {
                  int x = bx + dx;
                  int y = by + dy;
                  int z = bz + dz;
                  double ex = (double)x + (double)0.5F - cx;
                  double ey = (double)y + (double)0.5F - cy;
                  double ez = (double)z + (double)0.5F - cz;
                  if (!((ex * ex + ez * ez) / w2 + ey * ey / h2 > (double)1.0F) && y >= world.getMinHeight() && y < world.getMaxHeight() && world.isChunkLoaded(x >> 4, z >> 4) && done.add((long)(x & 67108863) << 38 | (long)(z & 67108863) << 12 | (long)y & 4095L)) {
                     Block b = world.getBlockAt(x, y, z);
                     Material type = b.getType();
                     if (!type.isAir() && !prot.contains(type) && !(type.getHardness() < 0.0F) && (destroyContainers || !(b.getState(false) instanceof Container))) {
                        b.setType(Material.AIR, false);
                     }
                  }
               }
            }
         }
      }

   }

   private void shriek(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "echo_shriek")) {
         this.plugin.cooldowns().start(p, "echo_shriek", "&5&lEcho Shriek", Color.PURPLE, w.ticks("echo-shriek-cooldown-seconds", (double)60.0F));
         final World world = p.getWorld();
         final Location origin = p.getLocation().add((double)0.0F, (double)0.5F, (double)0.0F);
         int effectTicks = Math.max(1, w.i("shriek-effect-ticks", 200));
         double effectRadius = w.d("shriek-effect-radius", (double)7.0F);
         double revealRadius = w.d("shriek-reveal-radius", (double)16.0F);
         world.playSound(p.getLocation(), Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.PLAYERS, 2.0F, 1.0F);
         world.playSound(p.getLocation(), Sound.ENTITY_WARDEN_AMBIENT, SoundCategory.PLAYERS, 0.8F, 0.5F);
         sp(world, Particle.SHRIEK, origin.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, 0);
         sp(world, Particle.SONIC_BOOM, origin.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         (new BukkitRunnable() {
            int t = 0;

            public void run() {
               if (this.t >= 15) {
                  this.cancel();
               } else {
                  double r = (double)0.5F + (double)this.t * 0.8;
                  int n = 30 + this.t * 4;

                  for(int i = 0; i < n; ++i) {
                     double a = (Math.PI * 2D) * (double)i / (double)n;
                     Location l = origin.clone().add(Math.cos(a) * r, (double)0.0F, Math.sin(a) * r);
                     EchoAbilities.sp(world, Particle.SOUL_FIRE_FLAME, l, 2, 0.1, 0.05, 0.1, 0.01);
                     if (i % 2 == 0) {
                        EchoAbilities.sp(world, Particle.SOUL_FIRE_FLAME, l, 0, Math.cos(a), 0.3, Math.sin(a), 0.3);
                     }

                     EchoAbilities.sp(world, Particle.SCULK_SOUL, l, 1, 0.1, 0.05, 0.1, 0.005);
                  }

                  Location inner = origin.clone().add((double)0.0F, 0.4, (double)0.0F);

                  for(int i = 0; i < n / 2; ++i) {
                     double a = (Math.PI * 2D) * (double)i / ((double)n / (double)2.0F);
                     EchoAbilities.sp(world, Particle.SCULK_SOUL, inner.clone().add(Math.cos(a) * r * 0.8, (double)0.0F, Math.sin(a) * r * 0.8), 1, 0.1, 0.1, 0.1, 0.005);
                  }

                  for(int i = 0; i < 5 + this.t; ++i) {
                     double dx = (Math.random() - (double)0.5F) * r * (double)2.0F;
                     double dy = Math.random() * (double)1.5F;
                     double dz = (Math.random() - (double)0.5F) * r * (double)2.0F;
                     EchoAbilities.sp(world, Particle.SCULK_CHARGE_POP, origin.clone().add(dx, dy, dz), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
                  }

                  if (this.t % 5 == 0) {
                     world.playSound(origin, Sound.BLOCK_SCULK_CATALYST_BLOOM, SoundCategory.PLAYERS, 0.5F, 0.3F + (float)this.t * 0.05F);
                  }

                  ++this.t;
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);

         for(Player o : world.getNearbyPlayers(p.getLocation(), effectRadius, effectRadius, effectRadius)) {
            if (!o.equals(p) && o.getGameMode() != GameMode.SPECTATOR) {
               o.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, effectTicks, 1, false, false, true));
               o.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, effectTicks, 1, false, false, true));
               o.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, effectTicks, 0, false, false, false));
            }
         }

         for(LivingEntity mob : world.getNearbyLivingEntities(p.getLocation(), effectRadius)) {
            if (!(mob instanceof Player) && !(mob instanceof ArmorStand) && !mob.equals(p)) {
               mob.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, effectTicks, 0, false, false, false));
            }
         }

         for(Player o : world.getNearbyPlayers(p.getLocation(), revealRadius, revealRadius, revealRadius)) {
            if (!o.equals(p) && o.getGameMode() != GameMode.SPECTATOR) {
               o.removePotionEffect(PotionEffectType.INVISIBILITY);
               if (this.plugin.illusion().isDisguised(o)) {
                  this.plugin.illusion().undisguise(o, true);
               }

               this.plugin.eclipse().reveal(o);
            }
         }

      }
   }

   static {
      ALWAYS_PROTECTED = Set.of(Material.BEDROCK, Material.END_PORTAL, Material.END_PORTAL_FRAME, Material.BARRIER, Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK, Material.STRUCTURE_BLOCK, Material.JIGSAW, Material.END_GATEWAY, Material.NETHER_PORTAL, Material.SPAWNER, Material.TRIAL_SPAWNER, Material.VAULT);
   }
}
