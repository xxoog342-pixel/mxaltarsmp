package net.altarsmp.legendaries.util;

import com.destroystokyo.paper.ParticleBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Fx {
   public static final Random RNG = new Random();
   private static final Set<Entity> TRACKED = new HashSet();
   private static final NamespacedKey SPRAY_KEY = NamespacedKey.fromString("altarsmp:spray");
   private static Plugin plugin;
   private static final List<DamageObserver> damageObservers = new CopyOnWriteArrayList();
   private static boolean internal;
   private static boolean trueKill;
   private static final Set<UUID> PARTICLES_OFF = ConcurrentHashMap.newKeySet();
   private static final int MAX_PARTICLES = 500;
   private static final double MAX_OFFSET = (double)64.0F;
   private static final double MAX_COORD = (double)3.0E7F;

   private Fx() {
   }

   public static void setDamageObserver(DamageObserver o) {
      if (o != null) {
         damageObservers.add(o);
      }

   }

   public static void init(Plugin p) {
      plugin = p;
      Bukkit.getScheduler().runTaskTimer(p, () -> TRACKED.removeIf((e) -> e == null || !e.isValid()), 200L, 200L);
   }

   public static void sound(Location l, String key, float vol, float pitch) {
      if (l.getWorld() != null) {
         l.getWorld().playSound(l, key, SoundCategory.PLAYERS, vol, Math.max(0.5F, pitch));
      }
   }

   public static void sound(Player p, String key, float vol, float pitch) {
      p.playSound(p.getLocation(), key, SoundCategory.PLAYERS, vol, Math.max(0.5F, pitch));
   }

   public static void redScreen(Player p, boolean on) {
      if (!on) {
         p.setWorldBorder((WorldBorder)null);
      } else {
         WorldBorder border = Bukkit.createWorldBorder();
         border.setCenter(p.getLocation());
         border.setSize((double)2000.0F);
         border.setWarningDistance(10000);
         border.setWarningTime(15);
         border.setDamageAmount((double)0.0F);
         border.setDamageBuffer((double)1000.0F);
         p.setWorldBorder(border);
      }
   }

   public static boolean valid(Entity owner, Entity e) {
      if (e != owner && e instanceof LivingEntity le) {
         if (!(e instanceof ArmorStand) && !le.isDead()) {
            boolean var10000;
            if (e instanceof Player) {
               Player p = (Player)e;
               if (p.getGameMode() == GameMode.SPECTATOR) {
                  var10000 = true;
                  return !var10000;
               }
            }

            var10000 = false;
            return !var10000;
         }
      }

      return false;
   }

   public static boolean internal() {
      return internal;
   }

   public static boolean trueKill() {
      return trueKill;
   }

   public static boolean weaponsTrueDamage() {
      return plugin != null && plugin.getConfig().getBoolean("weapon-true-damage", false);
   }

   public static void pierce(LivingEntity target, double amount, Entity source) {
      if (!target.isDead()) {
         if (weaponsTrueDamage()) {
            trueDamage(target, amount, source, true);
         } else {
            internal = true;

            try {
               if (source == null) {
                  target.damage(amount);
               } else {
                  DamageSource.Builder b = DamageSource.builder(source instanceof Player ? DamageType.PLAYER_ATTACK : DamageType.MOB_ATTACK).withCausingEntity(source).withDirectEntity(source);
                  target.damage(amount, b.build());
               }
            } finally {
               internal = false;
            }

         }
      }
   }

   public static void clearIframes(LivingEntity target) {
      if (target != null && !target.isDead() && target.isValid()) {
         target.setNoDamageTicks(0);
         target.setLastDamage((double)0.0F);
         if (plugin != null) {
            Bukkit.getScheduler().runTask(plugin, () -> {
               if (target.isValid() && !target.isDead()) {
                  target.setNoDamageTicks(0);
                  target.setLastDamage((double)0.0F);
               }

            });
         }

      }
   }

   public static void trueDamage(LivingEntity target, double amount, Entity source) {
      trueDamage(target, amount, source, false);
   }

   public static void trueDamage(LivingEntity target, double amount, Entity source, boolean shieldBlocks) {
      if (!target.isDead() && !(amount <= (double)0.0F)) {
         if (!shieldBlocks || source == null || !shieldBlocked(target, source, amount)) {
            if (target instanceof Player) {
               Player p = (Player)target;
               if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) {
                  return;
               }
            }

            if (target.getHealth() - amount <= (double)0.0F) {
               DamageSource.Builder b = DamageSource.builder(source == null ? DamageType.MAGIC : DamageType.INDIRECT_MAGIC);
               if (source != null) {
                  b.withCausingEntity(source).withDirectEntity(source);
               }

               target.setAbsorptionAmount((double)0.0F);
               target.removePotionEffect(PotionEffectType.RESISTANCE);
               internal = true;
               trueKill = true;

               try {
                  target.damage((double)1000000.0F, b.build());
               } finally {
                  internal = false;
                  trueKill = false;
               }

            } else {
               for(DamageObserver o : damageObservers) {
                  o.onDamage(target, amount, source);
               }

               target.setHealth(target.getHealth() - amount);
               target.playHurtAnimation(0.0F);
            }
         }
      }
   }

   private static boolean shieldBlocked(LivingEntity target, Entity source, double amount) {
      if (target instanceof Player p) {
         if (p.isBlocking()) {
            Vector toSource = source.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (toSource.lengthSquared() > 1.0E-6) {
               Vector look = p.getLocation().getDirection().setY(0);
               if (look.lengthSquared() > 1.0E-6 && look.normalize().dot(toSource.normalize()) <= (double)0.0F) {
                  return false;
               }
            }

            p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0F, 1.0F);
            EquipmentSlot hand = p.getActiveItemHand();
            ItemStack shield = p.getInventory().getItem(hand);
            if (shield.getType() == Material.SHIELD) {
               shield.damage(Math.max(1, 1 + (int)Math.floor(amount)), p);
            }

            return true;
         }
      }

      return false;
   }

   public static void hit(LivingEntity target, double amount, Entity source, DamageType type) {
      if (!target.isDead()) {
         DamageSource.Builder b = DamageSource.builder(type);
         if (source != null) {
            b.withCausingEntity(source).withDirectEntity(source);
         }

         target.damage(amount, b.build());
      }
   }

   public static ItemStack modelItem(Material base, String model) {
      ItemStack it = new ItemStack(base);
      NamespacedKey key = NamespacedKey.fromString(model);
      if (key != null) {
         it.editMeta((m) -> m.setItemModel(key));
      }

      return it;
   }

   public static ItemDisplay itemDisplay(Location l, ItemStack item, float scale) {
      return itemDisplay(l, item, scale, ItemDisplayTransform.FIXED, Billboard.FIXED);
   }

   public static ItemDisplay itemDisplay(Location l, ItemStack item, float scale, ItemDisplay.ItemDisplayTransform transform, Display.Billboard billboard) {
      ItemDisplay d = (ItemDisplay)l.getWorld().spawn(l, ItemDisplay.class, (e) -> {
         e.setItemStack(item);
         e.setBillboard(billboard);
         e.setItemDisplayTransform(transform);
         e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
         e.setTeleportDuration(1);
         e.setPersistent(false);
      });
      TRACKED.add(d);
      return d;
   }

   public static BlockDisplay blockDisplay(Location l, Material mat, float scale) {
      BlockDisplay d = (BlockDisplay)l.getWorld().spawn(l, BlockDisplay.class, (e) -> {
         e.setBlock(mat.createBlockData());
         e.setBillboard(Billboard.FIXED);
         float off = -scale / 2.0F;
         e.setTransformation(new Transformation(new Vector3f(off, off, off), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
         e.setTeleportDuration(1);
         e.setPersistent(false);
      });
      TRACKED.add(d);
      return d;
   }

   public static BlockDisplay blockDisplay(Location l, Material mat, float sx, float sy, float sz) {
      BlockDisplay d = (BlockDisplay)l.getWorld().spawn(l, BlockDisplay.class, (e) -> {
         e.setBlock(mat.createBlockData());
         e.setBillboard(Billboard.FIXED);
         e.setTransformation(new Transformation(new Vector3f(-sx / 2.0F, -sy / 2.0F, -sz / 2.0F), new Quaternionf(), new Vector3f(sx, sy, sz), new Quaternionf()));
         e.setTeleportDuration(1);
         e.setPersistent(false);
      });
      TRACKED.add(d);
      return d;
   }

   public static void hookPull(Player puller, LivingEntity target, double speed) {
      hookPull(puller, target, speed, 6);
   }

   public static void hookPull(final Player puller, final LivingEntity target, final double speed, final int ticks) {
      (new BukkitRunnable() {
         int n;

         public void run() {
            if (target.isValid() && !target.isDead() && puller.isOnline() && puller.getWorld() == target.getWorld() && this.n++ < ticks) {
               Vector v = puller.getLocation().toVector().subtract(target.getLocation().toVector());
               double dist = v.length();
               if (dist <= (double)2.0F) {
                  target.setVelocity(new Vector((double)0.0F, Math.min((double)0.0F, target.getVelocity().getY()), (double)0.0F));
                  this.cancel();
               } else {
                  double s = Math.min(Math.min(speed, 3.9), Math.max(0.35, dist - (double)2.0F));
                  Vector pull = v.normalize().multiply(s);
                  if (pull.getY() > (double)0.5F) {
                     pull.setY((double)0.5F);
                  }

                  if (target.isOnGround() && pull.getY() < (double)0.0F) {
                     pull.setY(0);
                  }

                  target.setVelocity(pull);
               }
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(plugin, 0L, 1L);
   }

   public static void spin(ItemDisplay d, Quaternionf rotation, float scale) {
      d.setInterpolationDelay(0);
      d.setInterpolationDuration(2);
      d.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(scale, scale, scale), new Quaternionf()));
   }

   public static void spin(BlockDisplay d, Quaternionf rotation, float scale) {
      Vector3f c = new Vector3f(scale / 2.0F, scale / 2.0F, scale / 2.0F);
      rotation.transform(c);
      c.negate();
      d.setInterpolationDelay(0);
      d.setInterpolationDuration(2);
      d.setTransformation(new Transformation(c, rotation, new Vector3f(scale, scale, scale), new Quaternionf()));
   }

   public static void remove(Entity e) {
      if (e != null) {
         TRACKED.remove(e);
         if (e.isValid()) {
            e.remove();
         }

      }
   }

   public static <T extends Entity> T track(T e) {
      if (e != null) {
         TRACKED.add(e);
      }

      return e;
   }

   public static void cleanup() {
      for(Entity e : new HashSet(TRACKED)) {
         if (e.isValid()) {
            e.remove();
         }
      }

      TRACKED.clear();
   }

   public static void dust(Location l, int rgb, float size, int count, double spread) {
      spawnParticle((World)l.getWorld(), Particle.DUST, l, count, spread, spread, spread, (double)0.0F, new Particle.DustOptions(Color.fromRGB(rgb), size));
   }

   public static void dust(Location l, int rgb, float size, int count, double hSpread, double vSpread) {
      spawnParticle((World)l.getWorld(), Particle.DUST, l, count, hSpread, vSpread, hSpread, (double)0.0F, new Particle.DustOptions(Color.fromRGB(rgb), size));
   }

   public static void itemBurst(Location l, Material m, int count, double spread, double speed) {
      spawnParticle((World)l.getWorld(), Particle.ITEM, l, count, spread, spread, spread, speed, new ItemStack(m));
   }

   public static void itemBurst(Location l, Material m, int count, double hSpread, double vSpread, double speed) {
      spawnParticle((World)l.getWorld(), Particle.ITEM, l, count, hSpread, vSpread, hSpread, speed, new ItemStack(m));
   }

   public static void sphere(Location c, double radius, int points, Particle particle, Object data) {
      for(int i = 0; i < points; ++i) {
         Vector v = new Vector(RNG.nextGaussian(), RNG.nextGaussian(), RNG.nextGaussian());
         if (!(v.lengthSquared() < 1.0E-6)) {
            v.normalize().multiply(radius);
            Location p = c.clone().add(v);
            if (data == null) {
               spawnParticle((World)p.getWorld(), particle, p, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            } else {
               spawnParticle((World)p.getWorld(), particle, p, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, data);
            }
         }
      }

   }

   public static void itemLine(Location a, Location b, Material m, double spacing) {
      World w = a.getWorld();
      if (w != null && w == b.getWorld()) {
         Vector d = b.toVector().subtract(a.toVector());
         double len = d.length();
         if (!(len < 0.001)) {
            d.normalize();
            ItemStack it = new ItemStack(m);

            for(double s = (double)0.0F; s <= len; s += spacing) {
               spawnParticle((World)w, Particle.ITEM, a.getX() + d.getX() * s, a.getY() + d.getY() * s, a.getZ() + d.getZ() * s, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, it);
            }

         }
      }
   }

   public static Location hand(Player p, double up, double side) {
      Location l = p.getLocation();
      double yaw = Math.toRadians((double)l.getYaw());
      return l.add((double)0.0F, up, (double)0.0F).add(-Math.cos(yaw) * side, (double)0.0F, -Math.sin(yaw) * side);
   }

   public static void itemSpray(Location l, Material m, int amount, double velocity, int lifeTicks) {
      World w = l.getWorld();
      if (w != null && plugin != null) {
         for(int i = 0; i < amount; ++i) {
            ItemStack stack = new ItemStack(m);
            int salt = RNG.nextInt();
            if (SPRAY_KEY != null) {
               stack.editMeta((meta) -> meta.getPersistentDataContainer().set(SPRAY_KEY, PersistentDataType.INTEGER, salt));
            }

            Vector v = (new Vector((RNG.nextDouble() - (double)0.5F) * (double)2.0F, 0.4 + RNG.nextDouble() * 0.8, (RNG.nextDouble() - (double)0.5F) * (double)2.0F)).multiply(velocity * 0.3);
            Item item = w.dropItem(l, stack, (it) -> {
               it.setVelocity(v);
               it.setPickupDelay(32767);
               it.setCanPlayerPickup(false);
               it.setCanMobPickup(false);
               it.setPersistent(false);
               it.setInvulnerable(true);
            });
            TRACKED.add(item);
            Bukkit.getScheduler().runTaskLater(plugin, () -> remove(item), (long)Math.max(1, lifeTicks));
         }

      }
   }

   public static void slash(Player p, double radius, double arcDegrees, double rollDegrees, int ticks, Consumer<Location> onPoint) {
      slash(p, radius, arcDegrees, rollDegrees, ticks, (double)0.0F, onPoint);
   }

   public static void slash(Player p, double radius, double arcDegrees, double rollDegrees, int ticks, double sideOffset, Consumer<Location> onPoint) {
      if (plugin != null) {
         Location eye = p.getEyeLocation();
         Vector f = eye.getDirection().normalize();
         Vector r = f.clone().crossProduct(new Vector(0, 1, 0));
         if (r.lengthSquared() < 1.0E-6) {
            r = new Vector(1, 0, 0);
         }

         r.normalize();
         Vector u = r.clone().crossProduct(f).normalize();
         if (sideOffset != (double)0.0F) {
            eye.add(r.clone().multiply(sideOffset));
         }

         double roll = Math.toRadians(rollDegrees);
         Vector swing = r.clone().multiply(Math.cos(roll)).add(u.clone().multiply(Math.sin(roll)));
         int points = 20;
         int span = Math.max(1, ticks);

         for(int t = 0; t < span; ++t) {
            int from = t * 20 / span;
            int to = (t + 1) * 20 / span;
            Runnable draw = () -> {
               for(int i = from; i < to; ++i) {
                  double theta = Math.toRadians(-arcDegrees / (double)2.0F + arcDegrees * (double)i / (double)19.0F);
                  Location at = eye.clone().add(f.clone().multiply(radius * Math.cos(theta))).add(swing.clone().multiply(radius * Math.sin(theta)));
                  onPoint.accept(at);
               }

            };
            if (t == 0) {
               draw.run();
            } else {
               Bukkit.getScheduler().runTaskLater(plugin, draw, (long)t);
            }
         }

      }
   }

   public static void line(Location a, Location b, double step, Consumer<Location> onPoint) {
      World w = a.getWorld();
      if (w != null && w == b.getWorld() && !(step <= (double)0.0F)) {
         Vector d = b.toVector().subtract(a.toVector());
         double len = d.length();
         if (len < 1.0E-6) {
            onPoint.accept(a.clone());
         } else {
            d.normalize();

            for(double s = (double)0.0F; s <= len + 1.0E-9; s += step) {
               onPoint.accept(new Location(w, a.getX() + d.getX() * s, a.getY() + d.getY() * s, a.getZ() + d.getZ() * s));
            }

         }
      }
   }

   public static Vector aim(Player p, Location start) {
      Vector d = target(p, (double)80.0F).toVector().subtract(start.toVector());
      return d.lengthSquared() < (double)1.0F ? p.getEyeLocation().getDirection().normalize() : d.normalize();
   }

   public static Location target(Player p, double range) {
      Location eye = p.getEyeLocation();
      RayTraceResult r = p.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.3, (e) -> valid(p, e));
      return r != null ? r.getHitPosition().toLocation(p.getWorld()) : eye.clone().add(eye.getDirection().multiply(range));
   }

   public static boolean particlesOff(UUID id) {
      return PARTICLES_OFF.contains(id);
   }

   public static void setParticlesOff(UUID id, boolean off) {
      if (off) {
         PARTICLES_OFF.add(id);
      } else {
         PARTICLES_OFF.remove(id);
      }

   }

   private static boolean finite(double... v) {
      for(double d : v) {
         if (Double.isNaN(d) || Double.isInfinite(d)) {
            return false;
         }
      }

      return true;
   }

   private static double clamp(double v, double lim) {
      return Math.max(-lim, Math.min(lim, v));
   }

   private static Object safeData(Particle part, Object data) {
      if (data instanceof Particle.DustOptions d) {
         float size = d.getSize();
         if (!Float.isFinite(size) || size < 0.01F || size > 4.0F) {
            return new Particle.DustOptions(d.getColor(), Float.isFinite(size) ? Math.max(0.01F, Math.min(4.0F, size)) : 1.0F);
         }
      } else if (data instanceof Particle.DustTransition d) {
         float size = d.getSize();
         if (!Float.isFinite(size) || size < 0.01F || size > 4.0F) {
            return new Particle.DustTransition(d.getColor(), d.getToColor(), Float.isFinite(size) ? Math.max(0.01F, Math.min(4.0F, size)) : 1.0F);
         }
      }

      return data;
   }

   private static void emit(World w, Player only, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra, Object data, boolean force) {
      if (w != null && part != null) {
         if (finite(x, y, z, dx, dy, dz, extra)) {
            if (!(Math.abs(x) > (double)3.0E7F) && !(Math.abs(z) > (double)3.0E7F) && !(Math.abs(y) > (double)3.0E7F)) {
               if (data instanceof ItemStack) {
                  ItemStack is = (ItemStack)data;
                  if (is.getType().isAir() || is.getAmount() <= 0) {
                     return;
                  }
               }

               if (data instanceof BlockData) {
                  BlockData bd = (BlockData)data;
                  if (bd.getMaterial().isAir()) {
                     return;
                  }
               }

               count = Math.max(0, Math.min(500, count));
               dx = clamp(dx, (double)64.0F);
               dy = clamp(dy, (double)64.0F);
               dz = clamp(dz, (double)64.0F);
               extra = clamp(extra, (double)20.0F);
               if (count == 0) {
                  double vmax = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) * Math.abs(extra);
                  if (vmax > (double)64.0F && vmax > (double)0.0F) {
                     extra *= (double)64.0F / vmax;
                  }
               }

               data = safeData(part, data);

               try {
                  emit0(w, only, part, x, y, z, count, dx, dy, dz, extra, data, force);
               } catch (RuntimeException ex) {
                  if (plugin != null) {
                     Logger var10000 = plugin.getLogger();
                     String var10001 = String.valueOf(part);
                     var10000.fine("Skipped a bad particle " + var10001 + ": " + ex.getMessage());
                  }
               }

            }
         }
      }
   }

   private static void emit0(World w, Player only, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra, Object data, boolean force) {
      if (only != null) {
         if (!PARTICLES_OFF.contains(only.getUniqueId())) {
            (new ParticleBuilder(part)).location(w, x, y, z).count(count).offset(dx, dy, dz).extra(extra).data(data).force(force).receivers(List.of(only)).spawn();
         }
      } else if (PARTICLES_OFF.isEmpty()) {
         w.spawnParticle(part, x, y, z, count, dx, dy, dz, extra, data, force);
      } else {
         double range = force ? (double)512.0F : (double)32.0F;
         double r2 = range * range;
         List<Player> to = new ArrayList();

         for(Player pl : w.getPlayers()) {
            if (!PARTICLES_OFF.contains(pl.getUniqueId())) {
               double ex = pl.getX() - x;
               double ey = pl.getY() - y;
               double ez = pl.getZ() - z;
               if (ex * ex + ey * ey + ez * ez <= r2) {
                  to.add(pl);
               }
            }
         }

         if (!to.isEmpty()) {
            (new ParticleBuilder(part)).location(w, x, y, z).count(count).offset(dx, dy, dz).extra(extra).data(data).force(force).receivers(to).spawn();
         }
      }
   }

   public static void spawnParticle(World w, Particle part, Location l, int count) {
      emit(w, (Player)null, part, l.getX(), l.getY(), l.getZ(), count, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, (Object)null, false);
   }

   public static void spawnParticle(World w, Particle part, Location l, int count, double dx, double dy, double dz) {
      emit(w, (Player)null, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, (double)0.0F, (Object)null, false);
   }

   public static void spawnParticle(World w, Particle part, Location l, int count, double dx, double dy, double dz, double extra) {
      emit(w, (Player)null, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, extra, (Object)null, false);
   }

   public static <T> void spawnParticle(World w, Particle part, Location l, int count, double dx, double dy, double dz, T data) {
      emit(w, (Player)null, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, (double)1.0F, data, false);
   }

   public static <T> void spawnParticle(World w, Particle part, Location l, int count, double dx, double dy, double dz, double extra, T data) {
      emit(w, (Player)null, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, extra, data, false);
   }

   public static <T> void spawnParticle(World w, Particle part, Location l, int count, double dx, double dy, double dz, double extra, T data, boolean force) {
      emit(w, (Player)null, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, extra, data, force);
   }

   public static void spawnParticle(World w, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra) {
      emit(w, (Player)null, part, x, y, z, count, dx, dy, dz, extra, (Object)null, false);
   }

   public static <T> void spawnParticle(World w, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra, T data) {
      emit(w, (Player)null, part, x, y, z, count, dx, dy, dz, extra, data, false);
   }

   public static <T> void spawnParticle(World w, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra, T data, boolean force) {
      emit(w, (Player)null, part, x, y, z, count, dx, dy, dz, extra, data, force);
   }

   public static void spawnParticle(Player pl, Particle part, Location l, int count) {
      emit(pl.getWorld(), pl, part, l.getX(), l.getY(), l.getZ(), count, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, (Object)null, false);
   }

   public static void spawnParticle(Player pl, Particle part, Location l, int count, double dx, double dy, double dz) {
      emit(pl.getWorld(), pl, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, (double)0.0F, (Object)null, false);
   }

   public static void spawnParticle(Player pl, Particle part, Location l, int count, double dx, double dy, double dz, double extra) {
      emit(pl.getWorld(), pl, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, extra, (Object)null, false);
   }

   public static <T> void spawnParticle(Player pl, Particle part, Location l, int count, double dx, double dy, double dz, T data) {
      emit(pl.getWorld(), pl, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, (double)1.0F, data, false);
   }

   public static <T> void spawnParticle(Player pl, Particle part, Location l, int count, double dx, double dy, double dz, double extra, T data) {
      emit(pl.getWorld(), pl, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, extra, data, false);
   }

   public static <T> void spawnParticle(Player pl, Particle part, Location l, int count, double dx, double dy, double dz, double extra, T data, boolean force) {
      emit(pl.getWorld(), pl, part, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, extra, data, force);
   }

   public static void spawnParticle(Player pl, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra) {
      emit(pl.getWorld(), pl, part, x, y, z, count, dx, dy, dz, extra, (Object)null, false);
   }

   public static <T> void spawnParticle(Player pl, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra, T data) {
      emit(pl.getWorld(), pl, part, x, y, z, count, dx, dy, dz, extra, data, false);
   }

   public static <T> void spawnParticle(Player pl, Particle part, double x, double y, double z, int count, double dx, double dy, double dz, double extra, T data, boolean force) {
      emit(pl.getWorld(), pl, part, x, y, z, count, dx, dy, dz, extra, data, force);
   }

   @FunctionalInterface
   public interface DamageObserver {
      void onDamage(LivingEntity var1, double var2, Entity var4);
   }
}
