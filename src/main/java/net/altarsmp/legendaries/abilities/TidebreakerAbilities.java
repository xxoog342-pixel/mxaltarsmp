package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.Comparator;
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
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Damageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class TidebreakerAbilities implements Listener {
   private static final String STORM = "tidebreaker_stormcall";
   private static final String TIDE = "tidebreaker_tide";
   private final AltarSMP plugin;
   private final Random rng = new Random();
   private final Map<UUID, Long> noFallUntil = new HashMap();
   private final Map<Block, Saved> temp = new HashMap();
   private int tokenCounter;
   private BukkitTask passive;
   private static final double STORM_STRIKE_DAMAGE = 9.43;
   private final Map<UUID, Long> flashUntil = new HashMap();

   public TidebreakerAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
      this.passive = Bukkit.getScheduler().runTaskTimer(this.plugin, this::passiveTick, 20L, 20L);
   }

   public void shutdown() {
      if (this.passive != null) {
         this.passive.cancel();
      }

      for(Map.Entry<Block, Saved> e : new ArrayList(this.temp.entrySet())) {
         Block b = (Block)e.getKey();
         if (b.getType() == Material.WATER) {
            b.setBlockData(((Saved)e.getValue()).original(), false);
         }
      }

      this.temp.clear();
      this.noFallUntil.clear();
   }

   public void cleanup(Player p) {
      this.noFallUntil.remove(p.getUniqueId());
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("tidebreaker");
   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         float pitch = p.getEyeLocation().getPitch();
         if ((double)pitch < w.d("looking-up-pitch", (double)-35.0F)) {
            this.risingTideLaunch(p, w);
         } else {
            this.risingTideWave(p, w);
         }

      } else {
         this.stormcall(p, w);
      }
   }

   private boolean holding(Player p) {
      Weapon a = this.plugin.weapons().fromItem(p.getInventory().getItemInMainHand());
      Weapon b = this.plugin.weapons().fromItem(p.getInventory().getItemInOffHand());
      return a != null && a.id.equals("tidebreaker") || b != null && b.id.equals("tidebreaker");
   }

   private void passiveTick() {
      Weapon w = this.weapon();
      int duration = w == null ? 60 : w.i("passive-duration-ticks", 60);
      double radius = w == null ? (double)18.0F : w.d("nautilus-radius", (double)18.0F);

      for(Player p : Bukkit.getOnlinePlayers()) {
         if (this.holding(p)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, duration, 0, false, false, true));

            for(Entity e : p.getWorld().getNearbyEntities(p.getLocation(), radius, radius, radius)) {
               if (e instanceof LivingEntity) {
                  LivingEntity le = (LivingEntity)e;
                  if (isNautilus(le)) {
                     le.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration, 4, false, false, true));
                     le.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration, 2, false, false, true));
                  }
               }
            }
         }
      }

   }

   private static boolean isNautilus(LivingEntity e) {
      String n = e.getType().name();
      return n.equals("NAUTILUS") || n.equals("ZOMBIE_NAUTILUS");
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onFall(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         if (e.getCause() == DamageCause.FALL) {
            Long until = (Long)this.noFallUntil.get(p.getUniqueId());
            if (until != null && System.currentTimeMillis() <= until) {
               e.setCancelled(true);
               p.setFallDistance(0.0F);
               return;
            }

            return;
         }
      }

   }

   private void sp(World w, Particle particle, Location l, int count, double dx, double dy, double dz, double speed) {
      Fx.spawnParticle((World)w, particle, l, count, dx, dy, dz, speed, (Object)null, true);
   }

   private <T> void sp(World w, Particle particle, Location l, int count, double dx, double dy, double dz, double speed, T data) {
      Fx.spawnParticle(w, particle, l, count, dx, dy, dz, speed, data, true);
   }

   private double rnd() {
      return this.rng.nextDouble() - (double)0.5F;
   }

   private void damage(LivingEntity target, double amount, Player owner) {
      if (!(amount <= (double)0.0F) && target.isValid() && !target.isDead()) {
         double absorption = target.getAbsorptionAmount();
         if (absorption > (double)0.0F) {
            target.setAbsorptionAmount((double)0.0F);
         }

         try {
            target.setNoDamageTicks(0);
            Fx.pierce(target, amount, owner);
            Fx.clearIframes(target);
         } finally {
            if (absorption > (double)0.0F && target.isValid() && !target.isDead()) {
               target.setAbsorptionAmount(absorption);
            }

         }

      }
   }

   private void stormDamage(LivingEntity target, double amount, Player owner, Weapon w) {
      if (target instanceof Player && !w.b("stormcall-player-knockback", false)) {
         AttributeInstance kb = target.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
         if (kb == null) {
            this.damage(target, amount, owner);
         } else {
            NamespacedKey key = new NamespacedKey(this.plugin, "tidebreaker_storm_no_knockback");

            for(AttributeModifier m : new ArrayList(kb.getModifiers())) {
               if (key.equals(m.getKey())) {
                  kb.removeModifier(m);
               }
            }

            AttributeModifier block = new AttributeModifier(key, (double)1.0F, Operation.ADD_NUMBER);
            kb.addTransientModifier(block);

            try {
               this.damage(target, amount, owner);
            } finally {
               kb.removeModifier(block);
            }

         }
      } else {
         this.damage(target, amount, owner);
      }
   }

   private void thunder(World world, Location at, Weapon w, float volume) {
      String key = w.str("thunder-sound", "minecraft:block.dried_ghast.place");
      world.playSound(at, key, SoundCategory.MASTER, volume, 0.7F);
   }

   private void stormcall(final Player p, final Weapon w) {
      if (this.plugin.cooldowns().ready(p, "tidebreaker_stormcall")) {
         this.plugin.cooldowns().start(p, "tidebreaker_stormcall", "&e&l" + w.str("stormcall-bossbar-title", "Stormcall"), Color.YELLOW, w.ticks("stormcall-cooldown-seconds", (double)40.0F));
         final World world = p.getWorld();
         final double speed = w.d("stormcall-throw-speed", (double)1.25F);
         final double groundDist = w.d("stormcall-ground-trigger-distance", 1.35);
         Vector dir = p.getEyeLocation().getDirection().normalize();
         Vector right = dir.clone().crossProduct(new Vector(0, 1, 0));
         if (right.lengthSquared() < 1.0E-4) {
            right = new Vector(1, 0, 0);
         }

         right.normalize();
         final Location start = p.getEyeLocation().add(dir.clone().multiply(1.2)).add(right.multiply(0.3)).add((double)0.0F, (double)-0.25F, (double)0.0F);
         double range = w.d("stormcall-range", (double)40.0F);
         RayTraceResult rt = world.rayTraceBlocks(p.getEyeLocation(), dir, range, FluidCollisionMode.NEVER, true);
         final Location aim = rt != null ? rt.getHitPosition().toLocation(world) : p.getEyeLocation().add(dir.clone().multiply(range));
         if (rt != null && rt.getHitBlockFace() != null && rt.getHitBlockFace() != BlockFace.UP) {
            aim.subtract(rt.getHitBlockFace().getDirection().multiply((double)-0.25F));
         }

         final boolean hitBlock = rt != null;
         Vector toAim = aim.toVector().subtract(start.toVector());
         if (toAim.lengthSquared() < 1.0E-4) {
            toAim = dir.clone();
         }

         toAim.normalize();
         final double[] vel = new double[]{toAim.getX() * speed, toAim.getY() * speed, toAim.getZ() * speed};
         final int flightTicks = (int)Math.ceil(start.distance(aim) / speed) + 4;
         final float spinStep = (float)Math.toRadians(w.d("stormcall-spin-degrees-per-tick", (double)28.0F));
         final float scale = (float)w.d("stormcall-throw-scale", 1.1);
         ItemStack shown = p.getInventory().getItemInMainHand().clone();
         shown.setAmount(1);
         final ItemDisplay display = Fx.itemDisplay(start, shown, 1.0F, ItemDisplayTransform.FIXED, Billboard.FIXED);
         display.setTransformation(this.stormTransform(0.0F, scale));
         display.setGlowing(false);
         display.setInterpolationDelay(0);
         display.setInterpolationDuration(1);
         display.setTeleportDuration(2);
         world.playSound(p.getLocation(), "minecraft:item.trident.throw", 0.9F, 0.9F);
         world.playSound(p.getLocation(), "minecraft:item.trident.thunder", 0.35F, 1.8F);
         (new BukkitRunnable() {
            final Location cur = start.clone();
            int ticks;

            public void run() {
               if (!display.isValid()) {
                  this.cancel();
               } else if (!(this.cur.distance(aim) <= speed) && this.ticks < flightTicks) {
                  this.cur.add(vel[0], vel[1], vel[2]);
                  double horiz = Math.sqrt(vel[0] * vel[0] + vel[2] * vel[2]);
                  this.cur.setYaw((float)Math.toDegrees(Math.atan2(-vel[0], vel[2])));
                  this.cur.setPitch((float)(-Math.toDegrees(Math.atan2(vel[1], horiz))));
                  display.teleport(this.cur);
                  display.setTransformation(TidebreakerAbilities.this.stormTransform(spinStep * (float)this.ticks, scale));
                  display.setInterpolationDelay(0);
                  display.setInterpolationDuration(1);
                  Location tail = this.cur.clone().subtract(vel[0], vel[1], vel[2]);

                  for(int k = 0; k < 4; ++k) {
                     Location t = tail.clone().add(vel[0] * (double)k / (double)4.0F, vel[1] * (double)k / (double)4.0F, vel[2] * (double)k / (double)4.0F);
                     TidebreakerAbilities.this.sp(world, Particle.ELECTRIC_SPARK, t, 2, 0.06, 0.06, 0.06, 0.03);
                  }

                  TidebreakerAbilities.this.sp(world, Particle.CLOUD, tail, 1, 0.05, 0.05, 0.05, (double)0.0F);
                  TidebreakerAbilities.this.sp(world, Particle.DUST, this.cur, 2, 0.08, 0.08, 0.08, (double)0.0F, new Particle.DustOptions(org.bukkit.Color.fromRGB(110, 200, 255), 0.9F));
                  ++this.ticks;
               } else {
                  Location ground = hitBlock && aim.getBlock().getType().isSolid() ? TidebreakerAbilities.this.impactPoint(aim, groundDist) : null;
                  if (ground == null) {
                     Location floor = TidebreakerAbilities.this.floorBelow(aim);
                     ground = floor != null ? floor : aim.clone();
                  }

                  TidebreakerAbilities.this.detonate(display, ground, p, w);
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private Transformation stormTransform(float spin, float scale) {
      Quaternionf q = (new Quaternionf()).rotateX((float)Math.toRadians((double)90.0F)).rotateY(spin).rotateZ((float)Math.toRadians((double)42.0F));
      return new Transformation(new Vector3f(0.0F, 0.0F, 0.0F), q, new Vector3f(scale, scale, scale), new Quaternionf());
   }

   private boolean impactNear(Location cur, double dist) {
      return cur.getBlock().getType().isSolid() ? true : cur.getWorld().getBlockAt(cur.clone().subtract((double)0.0F, dist, (double)0.0F)).getType().isSolid();
   }

   private Location impactPoint(Location cur, double dist) {
      World world = cur.getWorld();
      Block hit = cur.getBlock();
      if (!hit.getType().isSolid()) {
         hit = world.getBlockAt(cur.clone().subtract((double)0.0F, dist, (double)0.0F));
      }

      if (!hit.getType().isSolid()) {
         return cur.clone();
      } else {
         Block top;
         for(top = hit; top.getY() < world.getMaxHeight() - 1 && top.getRelative(0, 1, 0).getType().isSolid(); top = top.getRelative(0, 1, 0)) {
         }

         return new Location(world, cur.getX(), (double)top.getY() + (double)1.0F, cur.getZ());
      }
   }

   private Location floorBelow(Location from) {
      World world = from.getWorld();

      for(int y = from.getBlockY(); y >= world.getMinHeight(); --y) {
         Block b = world.getBlockAt(from.getBlockX(), y, from.getBlockZ());
         if (b.getType().isSolid()) {
            return new Location(world, from.getX(), (double)y + (double)1.0F, from.getZ());
         }
      }

      return null;
   }

   private void detonate(ItemDisplay display, final Location ground, final Player owner, final Weapon w) {
      if (display.isValid()) {
         display.remove();
      }

      World world = ground.getWorld();
      int delay = Math.max(1, w.i("stormcall-impact-delay-ticks", 20));
      this.impactFlash(world, ground, w);
      this.skyCharge(world, ground, w);
      (new BukkitRunnable() {
         public void run() {
            TidebreakerAbilities.this.spawnCloud(ground.clone(), owner, w);
         }
      }).runTaskLater(this.plugin, (long)delay);
   }

   private void impactFlash(World world, Location ground, Weapon w) {
      Location l = ground.clone().add((double)0.0F, 0.18, (double)0.0F);

      try {
         this.sp(world, Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, org.bukkit.Color.fromRGB(255, 204, 0));
      } catch (RuntimeException var8) {
         try {
            this.sp(world, Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         } catch (RuntimeException var7) {
         }
      }

      this.sp(world, Particle.DUST, l, 18, 0.28, 0.05, 0.28, (double)0.0F, new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 224, 60), 1.25F));
      this.sp(world, Particle.ELECTRIC_SPARK, l, 12, 0.22, 0.08, 0.22, 0.04);
      this.thunder(world, ground, w, 20.0F);
   }

   private Location skyPoint(World world, Location ground, Weapon w) {
      double height = w.d("stormcall-sky-strike-height", (double)28.0F);
      double y = Math.max((double)world.getHighestBlockYAt(ground.getBlockX(), ground.getBlockZ()), ground.getY()) + height;
      y = Math.min(y, (double)world.getMaxHeight() - (double)4.0F);
      return new Location(world, ground.getX(), y, ground.getZ());
   }

   private void skyCharge(final World world, final Location ground, final Weapon w) {
      Location sky = this.skyPoint(world, ground, w);
      this.lightning(world, sky, ground.clone().add((double)0.0F, 0.1, (double)0.0F));
      this.thunder(world, ground, w, 9.0F);
      (new BukkitRunnable() {
         int pulses;

         public void run() {
            Location from = TidebreakerAbilities.this.skyPoint(world, ground, w).add(TidebreakerAbilities.this.rnd() * 1.2, TidebreakerAbilities.this.rnd() * 0.4, TidebreakerAbilities.this.rnd() * 1.2);
            Location to = ground.clone().add(TidebreakerAbilities.this.rnd() * 0.35, (double)0.0F, TidebreakerAbilities.this.rnd() * 0.35);
            TidebreakerAbilities.this.lightning(world, from, to);
            TidebreakerAbilities.this.sp(world, Particle.ELECTRIC_SPARK, to, 10, 0.16, 0.06, 0.16, 0.05);
            if (++this.pulses >= 3) {
               this.cancel();
            }

         }
      }).runTaskTimer(this.plugin, 5L, 5L);
   }

   private void spawnCloud(final Location ground, final Player owner, final Weapon w) {
      final World world = ground.getWorld();
      final Location cloud = ground.clone().add((double)0.0F, w.d("stormcall-cloud-height-offset", (double)10.0F), (double)0.0F);
      final double radius = w.d("stormcall-radius", (double)6.0F);
      final double dmg = w.d("stormcall-damage", 9.43);
      final int targets = w.i("stormcall-targets", 2);
      final int duration = w.i("stormcall-cloud-duration-ticks", 200);
      final int interval = w.i("stormcall-damage-interval-ticks", 10);
      final double vr = w.d("stormcall-cloud-visual-radius", 2.2);
      final double vh = w.d("stormcall-cloud-visual-height", (double)2.5F);
      final int density = w.i("stormcall-cloud-density", 96);
      final boolean ring = w.b("stormcall-show-radius-ring", true);
      final int ringPoints = w.i("stormcall-radius-ring-points", 36);
      final Particle.DustOptions core = new Particle.DustOptions(org.bukkit.Color.fromRGB(72, 72, 76), 1.65F);
      final Particle.DustOptions mid = new Particle.DustOptions(org.bukkit.Color.fromRGB(104, 104, 110), 1.25F);
      final Particle.DustOptions edge = new Particle.DustOptions(org.bukkit.Color.fromRGB(48, 48, 52), 0.85F);
      final int[] sinceStrike = new int[]{interval};
      (new BukkitRunnable() {
         int ticks;

         public void run() {
            if (this.ticks >= duration) {
               this.cancel();
            } else {
               if (ring) {
                  int pts = Math.max(ringPoints, (int)Math.ceil((Math.PI * 2D) * radius * (double)3.0F));
                  double y = ground.getY() + 0.12;

                  for(int i = 0; i < pts; ++i) {
                     double a = (Math.PI * 2D) * (double)i / (double)pts;
                     double x = ground.getX() + Math.cos(a) * radius;
                     double z = ground.getZ() + Math.sin(a) * radius;
                     TidebreakerAbilities.this.sp(world, Particle.ELECTRIC_SPARK, new Location(world, x, y, z), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
                  }
               }

               TidebreakerAbilities.this.sp(world, Particle.DUST, cloud, Math.max(12, (int)((double)density * 1.05)), vr * 0.55, vh * 0.18, vr * 0.55, (double)0.0F, core);
               TidebreakerAbilities.this.sp(world, Particle.DUST, cloud.clone().add((double)0.0F, vh * 0.18, (double)0.0F), Math.max(14, density), vr * 0.95, vh * 0.28, vr * 0.95, (double)0.0F, mid);
               TidebreakerAbilities.this.sp(world, Particle.DUST, cloud.clone().add((double)0.0F, vh * 0.18, (double)0.0F), Math.max(12, (int)((double)density * 0.82)), vr * 0.8, vh * 0.18, vr * 0.8, (double)0.0F, core);
               int edgeCount = Math.max(8, (int)((double)density * 0.6));

               for(int i = 0; i < edgeCount; ++i) {
                  double a = TidebreakerAbilities.this.rng.nextDouble() * Math.PI * (double)2.0F;
                  double r = vr * (0.72 + TidebreakerAbilities.this.rng.nextDouble() * 0.42);
                  Location l = cloud.clone().add(Math.cos(a) * r, (TidebreakerAbilities.this.rng.nextDouble() - 0.35) * vh, Math.sin(a) * r);
                  TidebreakerAbilities.this.sp(world, Particle.DUST, l, 1, 0.03, 0.03, 0.03, (double)0.0F, edge);
               }

               int[] var10000 = sinceStrike;
               var10000[0] += 5;
               if (sinceStrike[0] >= interval) {
                  sinceStrike[0] = 0;
                  TidebreakerAbilities.this.strike(world, cloud, ground, owner, radius, dmg, targets, vh, w);
               }

               this.ticks += 5;
            }
         }
      }).runTaskTimer(this.plugin, 0L, 5L);
   }

   private double ringFloor(World world, double x, double z, double refY) {
      int bx = (int)Math.floor(x);
      int bz = (int)Math.floor(z);
      int top = (int)Math.floor(refY) + 3;

      for(int y = top; y >= top - 8 && y >= world.getMinHeight(); --y) {
         Block b = world.getBlockAt(bx, y, bz);
         if (b.getType().isSolid() && !world.getBlockAt(bx, y + 1, bz).getType().isSolid()) {
            return (double)y + (double)1.0F;
         }
      }

      return refY;
   }

   private Location randomGroundPoint(World world, Location ground, double radius) {
      double a = this.rng.nextDouble() * Math.PI * (double)2.0F;
      double r = Math.pow(this.rng.nextDouble(), 1.6) * radius;
      double x = ground.getX() + Math.cos(a) * r;
      double z = ground.getZ() + Math.sin(a) * r;
      return new Location(world, x, this.ringFloor(world, x, z, ground.getY()) + 0.05, z);
   }

   private void strike(World world, Location cloud, Location ground, Player owner, double radius, double dmg, int maxTargets, double visualHeight, Weapon w) {
      List<LivingEntity> targets = new ArrayList();

      for(Entity e : world.getNearbyEntities(ground, radius, radius, radius)) {
         if (e instanceof LivingEntity le) {
            if (Fx.valid(owner, le) && !(le.getLocation().distance(ground) > radius)) {
               targets.add(le);
            }
         }
      }

      targets.sort(Comparator.comparingDouble(Damageable::getHealth).reversed());
      if (targets.size() > Math.max(1, maxTargets)) {
         targets = new ArrayList(targets.subList(0, Math.max(1, maxTargets)));
      }

      boolean flash = w.b("stormcall-hit-screen-flash", true);
      int flashTicks = w.i("stormcall-hit-flash-duration-ticks", 14);
      if (targets.isEmpty()) {
         Location to = this.randomGroundPoint(world, ground, radius);
         this.lightning(world, this.middleCloudPoint(cloud), to);
         this.sparkBurst(world, to);
         this.thunder(world, to, w, 9.0F);
      } else {
         for(LivingEntity t : targets) {
            this.stormDamage(t, dmg, owner, w);
            Location hit = t.getLocation().add((double)0.0F, t.getHeight() * 0.55, (double)0.0F);
            this.lightning(world, this.middleCloudPoint(cloud), hit);
            this.sparkBurst(world, hit);
            this.thunder(world, hit, w, 9.0F);
            if (flash && t instanceof Player) {
               Player victim = (Player)t;
               this.flashRed(victim, flashTicks);
            }
         }

      }
   }

   private Location middleCloudPoint(Location cloud) {
      return cloud.clone().add(this.rnd() * 0.18 * (double)2.0F, this.rnd() * 0.22 * (double)2.0F, this.rnd() * 0.18 * (double)2.0F);
   }

   private void sparkBurst(World world, Location at) {
      this.sp(world, Particle.ELECTRIC_SPARK, at, 12, 0.16, 0.16, 0.16, 0.06);
      this.sp(world, Particle.DUST, at, 5, 0.1, 0.1, 0.1, (double)0.0F, new Particle.DustOptions(org.bukkit.Color.fromRGB(210, 235, 255), 0.7F));
   }

   private void flashRed(Player p, int ticks) {
      Fx.redScreen(p, true);
      long until = System.currentTimeMillis() + (long)Math.max(1, ticks) * 50L;
      this.flashUntil.put(p.getUniqueId(), until);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         Long cur = (Long)this.flashUntil.get(p.getUniqueId());
         if (cur != null && cur == until) {
            this.flashUntil.remove(p.getUniqueId());
            if (p.isOnline()) {
               Fx.redScreen(p, false);
            }
         }

      }, (long)Math.max(1, ticks) + 1L);
   }

   private void lightning(World world, Location from, Location to) {
      List<Location> path = this.lightningPath(from, to);

      for(int i = 0; i < path.size() - 1; ++i) {
         this.sparkSegment(world, (Location)path.get(i), (Location)path.get(i + 1), 3);
      }

      if (path.size() > 3) {
         Location base = (Location)path.get(Math.max(1, (int)((double)path.size() * (0.3 + this.rng.nextDouble() * 0.4))));
         Vector off = (new Vector(this.rnd() * (double)2.0F, (double)-0.25F - this.rng.nextDouble() * (double)0.25F, this.rnd() * (double)2.0F)).normalize().multiply(0.28 + this.rng.nextDouble() * 0.42 + (double)1.0F);
         this.sparkSegment(world, base, base.clone().add(off), 3);
      }

      this.sp(world, Particle.ELECTRIC_SPARK, to, 8, 0.025, 0.025, 0.025, 0.01);
      this.blockBreak(world, to);
   }

   private void blockBreak(World world, Location at) {
      Block b = at.clone().subtract((double)0.0F, 0.3, (double)0.0F).getBlock();
      if (!b.getType().isSolid()) {
         b = at.getBlock();
      }

      if (b.getType().isSolid()) {
         Location l = new Location(world, at.getX(), (double)b.getY() + (double)1.0F, at.getZ());
         Fx.spawnParticle((World)world, Particle.BLOCK, l, 75, (double)0.75F, (double)0.25F, (double)0.75F, (double)0.375F, b.getBlockData());
      }
   }

   private List<Location> lightningPath(Location from, Location to) {
      Vector delta = to.toVector().subtract(from.toVector());
      double len = delta.length();
      List<Location> out = new ArrayList();
      if (len < 0.01) {
         out.add(from.clone());
         out.add(to.clone());
         return out;
      } else {
         Vector dir = delta.clone().normalize();
         Vector side = new Vector(dir.getZ(), (double)0.0F, -dir.getX());
         if (side.lengthSquared() < 0.001) {
            side = new Vector(1, 0, 0);
         }

         side.normalize();
         Vector up = side.clone().crossProduct(dir).normalize();
         int segments = Math.max(9, (int)Math.ceil(len / 0.55));
         out.add(from.clone());

         for(int i = 1; i < segments; ++i) {
            double t = (double)i / (double)segments;
            double jitter = Math.sin(Math.PI * t) * (double)0.5F;
            Location l = from.clone().add(delta.clone().multiply(t)).add(side.clone().multiply((this.rng.nextDouble() * (double)2.0F - (double)1.0F) * jitter)).add(up.clone().multiply((this.rng.nextDouble() * (double)2.0F - (double)1.0F) * jitter * 0.8));
            out.add(l);
         }

         out.add(to.clone());
         return out;
      }
   }

   private void sparkSegment(World world, Location a, Location b, int pointsPerBlock) {
      Vector d = b.toVector().subtract(a.toVector());
      double len = d.length();
      int n = Math.max(1, (int)Math.ceil(len * (double)pointsPerBlock));

      for(int i = 0; i <= n; ++i) {
         Location l = a.clone().add(d.clone().multiply((double)i / (double)n));
         this.sp(world, Particle.ELECTRIC_SPARK, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
      }

   }

   private boolean tideReady(Player p) {
      return this.plugin.cooldowns().ready(p, "tidebreaker_tide");
   }

   private void startTideCooldown(Player p, Weapon w) {
      this.plugin.cooldowns().start(p, "tidebreaker_tide", "&e&l" + w.str("rising-tide-bossbar-title", "Rising Tide"), Color.YELLOW, w.ticks("rising-tide-cooldown-seconds", (double)50.0F));
   }

   private void risingTideLaunch(final Player p, final Weapon w) {
      if (this.tideReady(p)) {
         this.startTideCooldown(p, w);
         final World world = p.getWorld();
         final int charge = w.i("launch-charge-ticks", 18);
         world.playSound(p.getLocation(), "minecraft:block.bubble_column.whirlpool_inside", 1.1F, 0.8F);
         final double cobweb = w.d("launch-cobweb-radius", 2.2);
         (new BukkitRunnable() {
            int ticks;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  Location loc = p.getLocation();
                  TidebreakerAbilities.this.launchWaterColumn(world, loc, this.ticks, w);
                  TidebreakerAbilities.this.sp(world, Particle.FALLING_WATER, loc.clone().add((double)0.0F, 0.7, (double)0.0F), 18, 0.65, 0.55, 0.65, 0.04);
                  TidebreakerAbilities.this.breakCobwebs(loc, cobweb);
                  if (++this.ticks >= charge) {
                     double up = w.d("launch-up-velocity", 1.55);
                     p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, w.i("launch-glow-ticks", 40), 0, false, false, true));
                     TidebreakerAbilities.this.launchFoamBurst(world, p.getLocation(), w);
                     TidebreakerAbilities.this.launchLift(p, world, up, w);
                     TidebreakerAbilities.this.noFallUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long)w.i("launch-no-fall-ticks", 160) * 50L);
                     TidebreakerAbilities.this.watchLanding(p, w);
                     this.cancel();
                  }
               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void launchWaterColumn(World world, Location base, int tick, Weapon w) {
      int rings = Math.max(5, w.i("launch-water-rings", 5));
      int points = Math.max(12, w.i("launch-water-points", 34));
      double step = w.d("launch-water-height-step", 0.42);
      double radius = w.d("launch-water-radius", 1.15);
      double spread = w.d("launch-charge-particle-spread", 0.42);

      for(int r = 0; r < rings; ++r) {
         double y = (double)r * step;
         double rad = radius * (0.55 + 0.35 * Math.sin((double)r + (double)tick * 0.35));

         for(int i = 0; i < points; ++i) {
            if (!(this.rng.nextDouble() > 0.2)) {
               double a = (Math.PI * 2D) * (double)i / (double)points + (double)tick * 0.4;
               Location l = base.clone().add(Math.cos(a) * rad, y + this.rng.nextDouble() * 0.28, Math.sin(a) * rad);
               Fx.spawnParticle((World)world, Particle.FALLING_WATER, l, 1, spread * 0.18, 0.035, spread * 0.18, (double)0.0F);
            }
         }
      }

      Fx.spawnParticle((World)world, Particle.SPLASH, base.clone().add((double)0.0F, 0.1, (double)0.0F), 7, 0.45, 0.025, 0.45, (double)0.0F);
   }

   private void launchFoamBurst(World world, Location at, Weapon w) {
      int points = Math.max(16, w.i("launch-foam-points", 42));
      double speed = w.d("launch-foam-speed", 0.34);
      Location c = at.clone().add((double)0.0F, 0.55, (double)0.0F);

      for(int i = 0; i < points; ++i) {
         double a = (Math.PI * 2D) * (double)i / (double)points;
         Vector v = (new Vector(Math.cos(a), 0.04, Math.sin(a))).multiply(speed);
         Fx.spawnParticle((World)world, Particle.CLOUD, c, 0, v.getX(), v.getY(), v.getZ(), (double)1.0F);
      }

      world.playSound(at, "minecraft:entity.player.splash.high_speed", 0.8F, 1.15F);
   }

   private void launchLift(final Player p, final World world, final double up, final Weapon w) {
      final int boostTicks = Math.max(6, w.i("launch-boost-ticks", 16));
      final int waterTicks = Math.max(1, w.i("launch-physical-water-ticks", 7));
      final int visualBlocks = Math.max(1, w.i("launch-visual-water-blocks", 5));
      final int life = Math.max(4, w.i("launch-physical-water-life-ticks", 8));
      p.setVelocity(new Vector((double)0.0F, up, (double)0.0F));
      (new BukkitRunnable() {
         int tick;

         public void run() {
            if (p.isOnline() && !p.isDead()) {
               Location loc = p.getLocation();
               if (this.tick < waterTicks) {
                  int height = Math.min(visualBlocks, 1 + this.tick);
                  TidebreakerAbilities.this.waterColumnBelow(loc, height, life);
               }

               TidebreakerAbilities.this.launchWaterColumn(world, loc, this.tick, w);
               if (this.tick > 0 && this.tick < boostTicks) {
                  Vector v = p.getVelocity();
                  if (v.getY() < up * 0.62) {
                     p.setVelocity(v.setY(up * 0.62));
                  }
               }

               if (++this.tick >= boostTicks) {
                  this.cancel();
               }

            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 1L, 1L);
   }

   private void waterColumnBelow(Location feet, int height, int lifeTicks) {
      Block base = feet.getBlock();

      for(int dy = 1; dy <= height; ++dy) {
         this.tempWater(base.getRelative(0, -dy, 0), lifeTicks);
      }

   }

   private void watchLanding(final Player p, final Weapon w) {
      final int maxAir = w.i("launch-max-air-ticks", 120);
      final double cobweb = w.d("launch-cobweb-radius", 2.2);
      (new BukkitRunnable() {
         int ticks;

         public void run() {
            if (p.isOnline() && !p.isDead()) {
               TidebreakerAbilities.this.breakCobwebs(p.getLocation(), cobweb);
               if (this.ticks > 8 && p.isOnGround()) {
                  TidebreakerAbilities.this.landingShockwave(p, w);
                  this.cancel();
               } else {
                  if (++this.ticks > maxAir) {
                     this.cancel();
                  }

               }
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 1L, 1L);
   }

   private void landingShockwave(final Player owner, Weapon w) {
      final World world = owner.getWorld();
      final Location center = owner.getLocation();
      final double maxRadius = w.d("landing-shockwave-radius", (double)10.0F);
      final int frames = Math.max(1, w.i("landing-shockwave-frames", 18));
      long interval = Math.max(1L, (long)w.i("landing-shockwave-interval-ticks", 1));
      final double push = w.d("landing-push-strength", 0.95);
      final double lift = w.d("landing-lift-strength", 0.28);
      final int waveHeight = Math.max(1, w.i("landing-wave-height-blocks", 2));
      final int life = Math.max(4, w.i("landing-water-life-ticks", 8));
      final double density = w.d("landing-water-density", (double)6.5F);
      final double startRadius = w.d("landing-shockwave-start-radius", (double)1.0F);
      final double dmg = w.d("shockwave-damage", (double)7.0F);
      final Set<UUID> hit = new HashSet();
      world.playSound(center, "minecraft:entity.player.splash.high_speed", 1.0F, 0.82F);
      this.landingImpact(world, center, w);
      (new BukkitRunnable() {
         int frame;

         public void run() {
            double radius = startRadius + (maxRadius - startRadius) * (double)(this.frame + 1) / (double)frames;
            int points = Math.max(24, (int)Math.round(radius * density * (double)2.0F));

            for(int i = 0; i < points; ++i) {
               double a = (Math.PI * 2D) * (double)i / (double)points + TidebreakerAbilities.this.rng.nextDouble() * 0.08;
               double dx = Math.cos(a);
               double dz = Math.sin(a);
               Location l = center.clone().add(dx * radius, 0.14, dz * radius);
               Fx.spawnParticle((World)world, Particle.FALLING_WATER, l, 1, 0.03, 0.015, 0.03, (double)0.0F);
               if (i % 3 == 0) {
                  Fx.spawnParticle((World)world, Particle.CLOUD, l.clone().add((double)0.0F, 0.08, (double)0.0F), 0, dx * 0.45, 0.025, dz * 0.45, 0.24);
               }

               if (i % 4 == 0) {
                  Block b = l.getBlock();

                  for(int dy = 0; dy < waveHeight; ++dy) {
                     TidebreakerAbilities.this.tempWater(b.getRelative(0, dy, 0), life);
                  }
               }

               if (i % 2 == 0) {
                  TidebreakerAbilities.this.floorChips(world, l, 2);
               }
            }

            TidebreakerAbilities.this.shockwaveHit(owner, center, radius, push, lift, dmg, hit);
            TidebreakerAbilities.this.breakCobwebs(center, radius);
            if (++this.frame >= frames) {
               this.cancel();
            }

         }
      }).runTaskTimer(this.plugin, 0L, interval);
   }

   private Block floorOf(Location at) {
      Block b = at.getBlock();

      for(int i = 0; i < 4; ++i) {
         if (b.getType().isSolid()) {
            return b;
         }

         b = b.getRelative(0, -1, 0);
      }

      return null;
   }

   private void floorChips(World world, Location at, int count) {
      Block floor = this.floorOf(at);
      if (floor != null) {
         Location l = new Location(world, at.getX(), (double)floor.getY() + 1.05, at.getZ());
         Fx.spawnParticle((World)world, Particle.BLOCK, l, count, (double)0.25F, 0.1, (double)0.25F, 0.08, floor.getBlockData());
      }
   }

   private void landingImpact(final World world, final Location center, Weapon w) {
      Block under = this.floorOf(center);
      if (under != null) {
         Location c = new Location(world, center.getX(), (double)under.getY() + 1.05, center.getZ());
         Fx.spawnParticle((World)world, Particle.BLOCK, c, 70, 1.3, 0.15, 1.3, 0.12, under.getBlockData());
         Fx.spawnParticle((World)world, Particle.BLOCK, c, 30, 0.4, 0.3, 0.4, 0.2, under.getBlockData());
      }

      final int columns = Math.max(1, w.i("landing-spark-ring-columns", 14));
      final double ringRadius = w.d("landing-spark-ring-radius", (double)5.0F);
      final int duration = Math.max(1, w.i("landing-spark-ring-ticks", 30));
      final double step = Math.toRadians(w.d("landing-spark-ring-degrees-per-second", (double)120.0F)) / (double)20.0F;
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (++this.t > duration) {
               this.cancel();
            } else if (this.t % 2 == 0) {
               for(int i = 0; i < columns; ++i) {
                  double a = (double)this.t * step + (double)i * ((Math.PI * 2D) / (double)columns);
                  double x = center.getX() + Math.cos(a) * ringRadius;
                  double z = center.getZ() + Math.sin(a) * ringRadius;
                  Block top = null;

                  for(int y = center.getBlockY() + 5; y >= center.getBlockY() - 9; --y) {
                     Block b = world.getBlockAt((int)Math.floor(x), y, (int)Math.floor(z));
                     if (b.getType().isSolid() && !b.getRelative(0, 1, 0).getType().isSolid()) {
                        top = b;
                        break;
                     }
                  }

                  double y = top != null ? (double)top.getY() + 1.05 : center.getY();
                  TidebreakerAbilities.this.sp(world, Particle.ELECTRIC_SPARK, new Location(world, x, y, z), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
               }

            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void shockwaveHit(Player owner, Location center, double radius, double push, double lift, double dmg, Set<UUID> hit) {
      for(Entity e : center.getWorld().getNearbyEntities(center, radius, (double)3.0F, radius)) {
         if (e instanceof LivingEntity le) {
            if (Fx.valid(owner, le) && !(le.getLocation().distanceSquared(center) > radius * radius)) {
               Vector away = le.getLocation().toVector().subtract(center.toVector()).setY(0);
               if (away.lengthSquared() < 0.001) {
                  away = new Vector(1, 0, 0);
               }

               Vector v = away.normalize().multiply(push);
               v.setY(Math.max(le.getVelocity().getY(), lift));
               le.setVelocity(v);
               if (hit.add(le.getUniqueId())) {
                  this.damage(le, dmg, owner);
               }
            }
         }
      }

   }

   private void risingTideWave(final Player p, final Weapon w) {
      if (this.tideReady(p)) {
         this.startTideCooldown(p, w);
         final World world = p.getWorld();
         final int charge = w.i("charge-ticks", 20);
         world.playSound(p.getLocation(), "minecraft:block.bubble_column.whirlpool_inside", 1.1F, 0.75F);
         (new BukkitRunnable() {
            int ticks;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  TidebreakerAbilities.this.sp(world, Particle.FALLING_WATER, p.getLocation().add((double)0.0F, 0.7, (double)0.0F), 18, 0.65, 0.55, 0.65, 0.04);
                  if (this.ticks % 5 == 0) {
                     world.playSound(p.getLocation(), "minecraft:block.bubble_column.whirlpool_ambient", 0.45F, 1.45F);
                  }

                  if (++this.ticks >= charge) {
                     TidebreakerAbilities.this.launchWave(p, TidebreakerAbilities.this.flatLook(p, w), w);
                     this.cancel();
                  }

               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private Vector flatLook(Player p, Weapon w) {
      Vector d = p.getEyeLocation().getDirection().setY(0);
      if (d.lengthSquared() < 0.001) {
         double yaw = Math.toRadians((double)p.getLocation().getYaw());
         d = new Vector(-Math.sin(yaw), (double)0.0F, Math.cos(yaw));
      }

      d.normalize();
      double snap = w.d("direction-cardinal-snap-threshold", 0.16);
      if (Math.abs(d.getX()) < snap) {
         d.setX(0);
      }

      if (Math.abs(d.getZ()) < snap) {
         d.setZ(0);
      }

      if (d.lengthSquared() < 0.001) {
         d = new Vector(0, 0, 1);
      }

      return d.normalize();
   }

   private void launchWave(final Player owner, final Vector forward, Weapon w) {
      final World world = owner.getWorld();
      Location origin = owner.getLocation();
      final Vector side = (new Vector(forward.getZ(), (double)0.0F, -forward.getX())).normalize();
      final int length = w.i("length", 16);
      final int halfWidth = w.i("half-width", 1);
      final int maxHeight = w.i("max-height", 4);
      final boolean constantHeight = w.b("constant-wave-height", false);
      final int stepEvery = Math.max(1, w.i("step-every-blocks", 2));
      long stepDelay = Math.max(1L, (long)w.i("step-delay-ticks", 2));
      int active = Math.max(3, w.i("active-slices", 6));
      final double pushStrength = w.d("push-strength", (double)2.25F);
      final double liftStrength = w.d("lift-strength", 0.18);
      final int foamParticles = w.i("foam-particles", 3);
      final double foamOut = w.d("foam-outward-speed", 0.85);
      final double foamFwd = w.d("foam-forward-speed", (double)0.0F);
      final boolean pull = w.str("hit-mode", "pull").equalsIgnoreCase("pull");
      final double nearMul = w.d("pull-near-multiplier", (double)0.25F);
      final double farMul = w.d("pull-far-multiplier", (double)1.0F);
      final double dmg = w.d("wave-damage", (double)5.0F);
      final int life = (int)(stepDelay * (long)(active + 1)) + 2;
      final Set<UUID> hit = new HashSet();
      final Location anchor = new Location(world, (double)origin.getBlockX() + (double)0.5F, (double)origin.getBlockY(), (double)origin.getBlockZ() + (double)0.5F);
      final int totalSteps = (length + stepEvery - 1) / stepEvery;
      world.playSound(origin, "minecraft:item.bucket.empty", 0.85F, 1.15F);
      (new BukkitRunnable() {
         int step;

         public void run() {
            if (owner.isOnline() && this.step < totalSteps + 1) {
               if (this.step < totalSteps) {
                  for(int s = 0; s < stepEvery; ++s) {
                     int forwardDist = this.step * stepEvery + s + 1;
                     if (forwardDist > length) {
                        break;
                     }

                     double t = Math.min((double)1.0F, (double)forwardDist / (double)Math.max(1, length));
                     int h = constantHeight ? maxHeight : Math.max(1, (int)Math.round((double)maxHeight * (0.45 + 0.55 * Math.sin(Math.PI * t))));

                     for(int off = -halfWidth; off <= halfWidth; ++off) {
                        Location col = anchor.clone().add(forward.clone().multiply(forwardDist)).add(side.clone().multiply(off));
                        Block floorBlock = TidebreakerAbilities.this.surfaceBlock(col);
                        if (floorBlock != null) {
                           for(int dy = 0; dy < h; ++dy) {
                              TidebreakerAbilities.this.tempWater(floorBlock.getRelative(0, dy, 0), life);
                           }

                           if (Math.abs(off) == halfWidth) {
                              Location foam = col.clone().add(side.clone().multiply((double)Math.signum((float)off) * 0.58));
                              foam.setY((double)floorBlock.getY() + 0.12);
                              TidebreakerAbilities.this.bottomFoam(world, foam, side.clone().multiply(Math.signum((float)off)), forward, foamParticles, foamOut, foamFwd);
                           }
                        }
                     }
                  }

                  world.playSound(anchor.clone().add(forward.clone().multiply(Math.min(length, (this.step + 1) * stepEvery))), "minecraft:item.bucket.empty", 0.85F, 1.15F);
               }

               int frontDist = Math.min(length, (this.step + 1) * stepEvery);
               Location front = anchor.clone().add(forward.clone().multiply(Math.max((double)1.0F, (double)frontDist - (double)stepEvery / (double)2.0F)));
               double reach = (double)halfWidth + 1.2 + (double)stepEvery;

               for(Entity e : world.getNearbyEntities(front, reach, (double)3.0F, reach)) {
                  if (e instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)e;
                     if (Fx.valid(owner, le)) {
                        Vector v;
                        if (pull) {
                           Vector toOwner = owner.getLocation().toVector().subtract(le.getLocation().toVector()).setY(0);
                           if (toOwner.lengthSquared() < 0.001) {
                              toOwner = forward.clone().multiply(-1);
                           }

                           double dist = le.getLocation().distance(owner.getLocation());
                           double t = Math.max(0.01, Math.min((double)1.0F, dist / (double)Math.max(1, length)));
                           double mul = nearMul + (farMul - nearMul) * t;
                           v = toOwner.normalize().multiply(pushStrength * mul);
                        } else {
                           v = forward.clone().multiply(pushStrength);
                        }

                        v.setY(Math.max(le.getVelocity().getY(), liftStrength));
                        le.setVelocity(v);
                        if (hit.add(le.getUniqueId())) {
                           TidebreakerAbilities.this.damage(le, dmg, owner);
                        }
                     }
                  }
               }

               ++this.step;
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, stepDelay);
   }

   private Block surfaceBlock(Location col) {
      World world = col.getWorld();
      int x = col.getBlockX();
      int z = col.getBlockZ();
      int y = (int)Math.floor(col.getY());

      for(int dy = 2; dy >= -3; --dy) {
         Block b = world.getBlockAt(x, y + dy, z);
         if (free(b) && !free(b.getRelative(0, -1, 0))) {
            return b;
         }
      }

      return null;
   }

   private void bottomFoam(World world, Location at, Vector outward, Vector forward, int count, double outSpeed, double fwdSpeed) {
      Vector v = outward.clone().multiply(outSpeed).add(forward.clone().multiply(fwdSpeed));

      for(int i = 0; i < count; ++i) {
         Location l = at.clone().add(outward.clone().multiply(this.rng.nextDouble() * 0.22)).add((double)0.0F, this.rng.nextDouble() * 0.14, (double)0.0F);
         Fx.spawnParticle((World)world, Particle.CLOUD, l, 0, v.getX() * 0.02, 0.02 * this.rng.nextDouble(), v.getZ() * 0.38, (double)1.0F);
      }

      Fx.spawnParticle((World)world, Particle.SPLASH, at.clone().add(outward.clone().multiply(0.42)).add((double)0.0F, 0.05, (double)0.0F), 1, 0.2, 0.04, 0.2, 0.2);
   }

   private static boolean replaceable(Block b) {
      Material m = b.getType();
      if (!m.isAir() && m != Material.WATER && m != Material.BUBBLE_COLUMN && m != Material.SEAGRASS && m != Material.TALL_SEAGRASS && m != Material.KELP && m != Material.KELP_PLANT) {
         String n = m.name();
         return n.equals("SHORT_GRASS") || n.equals("GRASS") || n.equals("TALL_GRASS") || n.equals("FERN") || n.equals("LARGE_FERN") || n.equals("DEAD_BUSH") || n.contains("BUSH") || n.contains("DRY_GRASS");
      } else {
         return true;
      }
   }

   private static boolean free(Block b) {
      Material m = b.getType();
      return replaceable(b) && m != Material.WATER && m != Material.BUBBLE_COLUMN;
   }

   private void tempWater(Block b, int lifeTicks) {
      if (replaceable(b)) {
         Saved prev = (Saved)this.temp.get(b);
         BlockData original = prev != null ? prev.original() : b.getBlockData();
         int token = ++this.tokenCounter;
         this.temp.put(b, new Saved(original, token));
         BlockData water = Material.WATER.createBlockData();
         if (water instanceof Levelled) {
            Levelled lv = (Levelled)water;
            lv.setLevel(0);
         }

         b.setBlockData(water, false);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            Saved s = (Saved)this.temp.get(b);
            if (s != null && s.token() == token) {
               this.temp.remove(b);
               if (b.getType() == Material.WATER) {
                  b.setBlockData(s.original(), false);
               }

            }
         }, (long)Math.max(1, lifeTicks));
      }
   }

   private void breakCobwebs(Location center, double radius) {
      World world = center.getWorld();
      int r = (int)Math.ceil(radius);

      for(int x = -r; x <= r; ++x) {
         for(int y = -r; y <= r; ++y) {
            for(int z = -r; z <= r; ++z) {
               Location l = center.clone().add((double)x, (double)y, (double)z);
               if (!(l.distanceSquared(center) > radius * radius)) {
                  Block b = world.getBlockAt(l);
                  if (b.getType() == Material.COBWEB) {
                     Location c = b.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F);
                     Fx.spawnParticle((World)world, Particle.BLOCK, c, 18, 0.28, 0.28, 0.28, 0.02, Material.COBWEB.createBlockData());
                     world.playSound(c, "minecraft:block.cobweb.break", 0.55F, 1.2F);
                     b.setType(Material.AIR, false);
                  }
               }
            }
         }
      }

   }

   private static record Saved(BlockData original, int token) {
   }
}
