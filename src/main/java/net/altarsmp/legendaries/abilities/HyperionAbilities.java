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
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.ModelEngineHook;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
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

public final class HyperionAbilities implements Listener {
   private static final String LANCE = "hyperion_lance";
   private static final String SCORCH = "hyperion_scorch";
   private static final String ARMED = "hyperion_armed";
   private static final String FIRE_TAG = "hyperion_scorch_fire";
   private static final int BLADE_COUNT = 45;
   private static final int BLADE_TICKS = 200;
   private static final double BLADE_TILT_DEG = (double)-25.0F;
   private static final double GRAVITY = 0.02;
   private static final double START_HEIGHT = 2.6;
   private static final int CRIT_EVERY_TICKS = 2;
   private static final long LAVA_TICKS = 12L;
   private static final double EDGE_GRAVITY = (double)0.5F;
   private static final double MIDDLE_FRACTION = 0.6;
   private static final long LAVA_TALL_TICKS = 6L;
   private static final int FIRST_TALL_FLAMES = 5;
   private static final long LAVA_THREE_TICKS = 4L;
   private static final long LAVA_TWO_TICKS = 8L;
   private static final double RING_START = (double)0.0F;
   private static final int LANCE_DELAY_TICKS = 20;
   private static final double LANCE_RANGE = (double)16.0F;
   private static final double LANCE_RADIUS = (double)3.0F;
   private static final int BEAM_LIFE_TICKS = 20;
   private static final float BEAM_HEIGHT = 32.0F;
   private static final int FLAMES_LANCE_TICKS = 120;
   private static final int FLAMES_SCORCH_TICKS = 80;
   private final AltarSMP plugin;
   private final Map<UUID, HolyFlame> burning = new HashMap();
   private final Map<Block, BlockData> tempLava = new HashMap();
   private final Set<UUID> fireResGiven = new HashSet();
   private BukkitTask passive;
   private final Map<UUID, Long> meleeFxAt = new HashMap();
   private static final double LAVA_VIEW = (double)96.0F;
   private static final double FLAME_DAMAGE = (double)7.0F;

   public HyperionAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
      this.passive = Bukkit.getScheduler().runTaskTimer(this.plugin, this::passiveTick, 20L, 20L);
   }

   public void shutdown() {
      if (this.passive != null) {
         this.passive.cancel();
      }

      for(HolyFlame f : new ArrayList(this.burning.values())) {
         f.stop();
      }

      this.burning.clear();
      this.restoreLava();

      for(UUID id : this.fireResGiven) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
         }
      }

      this.fireResGiven.clear();
   }

   public void cleanup(Player p) {
      this.plugin.cooldowns().cancel(p, "hyperion_armed", false);
      this.fireResGiven.remove(p.getUniqueId());
      HolyFlame f = (HolyFlame)this.burning.get(p.getUniqueId());
      if (f != null) {
         f.stop();
      }

   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.arm(p, w);
      } else {
         this.holyLance(p, w);
      }

   }

   public boolean isArmed(Player p) {
      return this.plugin.cooldowns().active(p, "hyperion_armed");
   }

   public void onMelee(Player p) {
      long now = System.currentTimeMillis();
      if (now - (Long)this.meleeFxAt.getOrDefault(p.getUniqueId(), 0L) >= 500L) {
         this.meleeFxAt.put(p.getUniqueId(), now);
         Fx.sound(p.getLocation(), "item.trident.throw", 1.0F, 0.5F);
         Fx.sound(p.getLocation(), "entity.player.attack.sweep", 1.0F, 0.8F);
         Fx.slash(p, (double)2.0F, (double)45.0F, -Fx.RNG.nextDouble() * (double)180.0F, 2, (at) -> {
            if (Fx.RNG.nextBoolean()) {
               Fx.spawnParticle((World)at.getWorld(), Particle.FLAME, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.005);
            }

            Fx.spawnParticle((World)at.getWorld(), Particle.CRIT, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.05);
         });
      }
   }

   public void onLeftClick(Player p, Weapon w) {
      boolean needsArm = w.b("scorching-requires-arming", true);
      if (needsArm) {
         if (!this.isArmed(p)) {
            return;
         }

         this.plugin.cooldowns().cancel(p, "hyperion_armed", true);
      } else {
         if (!this.plugin.cooldowns().ready(p, "hyperion_scorch")) {
            return;
         }

         this.startScorchCooldown(p, w);
      }

      (new ScorchingBlade(p, w)).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void startScorchCooldown(Player p, Weapon w) {
      this.plugin.cooldowns().start(p, "hyperion_scorch", "&e&lScorching Blade", Color.YELLOW, w.ticks("scorching-cooldown-seconds", (double)30.0F));
      Fx.sound(p.getLocation(), "block.fire.extinguish", 1.5F, 0.5F);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onFireBlockLand(EntityChangeBlockEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof FallingBlock fb) {
         if (fb.getScoreboardTags().contains("hyperion_scorch_fire")) {
            e.setCancelled(true);
            Fx.remove(fb);
         }
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onFire(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player) {
         Player p = (Player)var3;
         switch (e.getCause()) {
            case FIRE:
            case FIRE_TICK:
            case LAVA:
            case HOT_FLOOR:
               Weapon w = this.plugin.weapons().held(p);
               if (w == null || !w.id.equals("hyperion")) {
                  return;
               } else {
                  e.setCancelled(true);
                  p.setFireTicks(0);
               }
            default:
         }
      }
   }

   private void passiveTick() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         Weapon w = this.plugin.weapons().held(p);
         boolean holding = w != null && w.id.equals("hyperion");
         if (holding) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 60, 0, false, false, true));
            this.fireResGiven.add(p.getUniqueId());
         } else if (this.fireResGiven.remove(p.getUniqueId())) {
            PotionEffect cur = p.getPotionEffect(PotionEffectType.FIRE_RESISTANCE);
            if (cur != null && cur.getDuration() <= 60) {
               p.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
            }
         }
      }

   }

   private void arm(final Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "hyperion_scorch") && !this.isArmed(p)) {
         this.plugin.cooldowns().start(p, "hyperion_armed", (Component)Text.parse("&6&l!! &e&lSCORCHING &6&l!!"), Color.RED, w.ticks("scorching-armed-seconds", (double)10.0F), () -> this.startScorchCooldown(p, w));
         Location feet = p.getLocation();
         World world = feet.getWorld();

         for(int i = 0; i < 64; ++i) {
            double a = (Math.PI * 2D) * (double)i / (double)64.0F;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            Location from = feet.clone().add(dx * (double)0.0F, 0.1, dz * (double)0.0F);
            Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, from, 0, dx, (double)0.0F, dz, 0.05);
            Fx.spawnParticle((World)world, Particle.FLAME, from, 0, dx, (double)0.0F, dz, 0.1);
            Fx.spawnParticle((World)world, Particle.FLAME, from, 0, dx, (double)0.0F, dz, 0.2);
         }

         Fx.sound(feet, "entity.blaze.shoot", 1.5F, 0.7F + (float)Fx.RNG.nextDouble() * 0.1F);
         (new BukkitRunnable() {
            public void run() {
               if (p.isOnline() && !p.isDead() && HyperionAbilities.this.isArmed(p)) {
                  Fx.spawnParticle((World)p.getWorld(), Particle.CRIT, p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F);
               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void fakeLava(Block b, long duration) {
      Material m = b.getType();
      if (m.isAir() || b.isPassable() && !b.isLiquid()) {
         if (!this.tempLava.containsKey(b)) {
            this.tempLava.put(b, b.getBlockData());
            World w = b.getWorld();
            Location loc = b.getLocation();
            BlockData lava = Material.LAVA.createBlockData();

            for(Player pl : w.getPlayers()) {
               if (pl.getLocation().distanceSquared(loc) <= (double)9216.0F) {
                  pl.sendBlockChange(loc, lava);
               }
            }

            Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.clearFakeLava(b), duration);
         }
      }
   }

   private void clearFakeLava(Block b) {
      if (this.tempLava.remove(b) != null) {
         World w = b.getWorld();
         Location loc = b.getLocation();
         BlockData real = b.getBlockData();

         for(Player pl : w.getPlayers()) {
            if (pl.getLocation().distanceSquared(loc) <= (double)36864.0F) {
               pl.sendBlockChange(loc, real);
            }
         }

      }
   }

   private void restoreLava() {
      for(Block b : new ArrayList(this.tempLava.keySet())) {
         this.clearFakeLava(b);
      }

      this.tempLava.clear();
   }

   private void burn(LivingEntity target, Player attacker, int durationTicks, boolean lance) {
      HolyFlame old = (HolyFlame)this.burning.remove(target.getUniqueId());
      if (old != null) {
         old.stop();
      }

      HolyFlame f = new HolyFlame(target, attacker, durationTicks, lance);
      this.burning.put(target.getUniqueId(), f);
      f.runTaskTimer(this.plugin, 0L, 1L);
   }

   private void holyLance(final Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "hyperion_lance")) {
         this.plugin.cooldowns().start(p, "hyperion_lance", "&e&lHoly Lance", Color.YELLOW, w.ticks("lance-cooldown-seconds", (double)60.0F));
         final Location tl = this.lanceTarget(p);
         final World world = tl.getWorld();
         Fx.sound(tl, "block.beacon.power_select", 2.0F, 1.2F);
         final double ringRadius = w.d("lance-ring-radius", (double)3.0F);
         final int points = Math.max(8, w.i("lance-ring-sparks", 64));
         (new BukkitRunnable() {
            int t = 0;

            public void run() {
               if (this.t >= 20) {
                  this.cancel();
               } else {
                  for(int i = 0; i < points; ++i) {
                     double a = (Math.PI * 2D) * (double)i / (double)points;
                     Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, tl.clone().add(Math.cos(a) * ringRadius, 0.1, Math.sin(a) * ringRadius), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
                  }

                  Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, tl, 3, (double)0.0F, (double)0.0F, (double)0.0F, 0.8);
                  if (p.isOnline()) {
                     Fx.spawnParticle((World)p.getWorld(), Particle.ELECTRIC_SPARK, p.getLocation().add((double)0.0F, (double)2.5F, (double)0.0F), 5, (double)0.0F, (double)0.0F, (double)0.0F, 0.3);
                  }

                  ++this.t;
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.lanceImpact(p, w, tl), 20L);
      }
   }

   private Location lanceTarget(Player p) {
      Location eye = p.getEyeLocation();
      World world = p.getWorld();
      RayTraceResult br = world.rayTraceBlocks(eye, eye.getDirection(), (double)16.0F, FluidCollisionMode.NEVER, true);
      Entity te = p.getTargetEntity(16);
      Location out;
      if (te == null || br != null && !(te.getLocation().distanceSquared(eye) <= br.getHitPosition().distanceSquared(eye.toVector()))) {
         if (br != null) {
            out = br.getHitPosition().toLocation(world);
         } else {
            out = eye.clone().add(eye.getDirection().multiply((double)16.0F));
         }
      } else {
         out = te.getLocation().add((double)0.0F, te.getHeight() / (double)2.0F, (double)0.0F);
      }

      out.setYaw(0.0F);
      out.setPitch(0.0F);
      return out;
   }

   private void lanceImpact(Player p, Weapon w, Location tl) {
      World world = tl.getWorld();
      if (world != null) {
         this.spawnBeam(tl);
         Fx.spawnParticle((World)world, Particle.ITEM, tl, 300, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.5F, new ItemStack(Material.COARSE_DIRT));
         Fx.spawnParticle((World)world, Particle.DUST, tl.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 50, (double)1.5F, (double)0.5F, (double)1.5F, (double)0.0F, new Particle.DustOptions(org.bukkit.Color.fromRGB(16109917), 2.0F));
         Fx.spawnParticle((World)world, Particle.FLAME, tl, 20, (double)0.0F, (double)0.0F, (double)0.0F, 0.1);
         Fx.spawnParticle((World)world, Particle.SOUL_FIRE_FLAME, tl, 20, (double)0.0F, (double)0.0F, (double)0.0F, 0.1);
         Fx.sound(tl, "entity.generic.explode", 2.0F, 0.5F);
         Fx.sound(tl, "block.beacon.deactivate", 2.0F, 1.2F);
         Fx.sound(tl, "block.conduit.deactivate", 2.0F, 1.2F);
         Fx.sound(tl, "entity.lightning_bolt.thunder", 2.0F, 2.0F);
         double damage = w.d("lance-damage", (double)14.0F);
         double radius = w.d("lance-radius", (double)3.0F);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            for(Entity e : world.getNearbyEntities(tl, radius, radius, radius)) {
               if (e instanceof LivingEntity le) {
                  if (Fx.valid(p, le) && !(le.getLocation().distanceSquared(tl) > radius * radius)) {
                     Fx.pierce(le, damage, p);
                     this.burn(le, p, 120, true);
                  }
               }
            }

         }, 1L);
      }
   }

   private void spawnBeam(Location tl) {
      World world = tl.getWorld();
      if (ModelEngineHook.hasBlueprint("altarsmp_beam")) {
         ArmorStand stand = (ArmorStand)Fx.track((ArmorStand)world.spawn(tl, ArmorStand.class, (a) -> {
            a.setMarker(true);
            a.setVisible(false);
            a.setGravity(false);
            a.setInvulnerable(true);
            a.setSilent(true);
            a.setPersistent(false);
         }));
         if (ModelEngineHook.apply(stand, "altarsmp_beam", "start", true)) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               ModelEngineHook.remove(stand);
               Fx.remove(stand);
            }, 20L);
            return;
         }

         Fx.remove(stand);
      }

      this.vanillaBeam(tl);
   }

   private void vanillaBeam(Location tl) {
      BlockDisplay beam = (BlockDisplay)Fx.track((BlockDisplay)tl.getWorld().spawn(tl, BlockDisplay.class, (d) -> {
         d.setBlock(Material.WHITE_CONCRETE.createBlockData());
         d.setPersistent(false);
         d.setBrightness(new Display.Brightness(15, 15));
         d.setTransformation(beamTransform(1.0F, 1.0F, 0.0F));
      }));
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> beamStage(beam, 2, 1.0F, 32.0F, 54.0F), 1L);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> beamStage(beam, 4, 1.0F, 32.0F, 126.0F), 3L);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> beamStage(beam, 3, 0.01F, 32.0F, 180.0F), 7L);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.remove(beam), 12L);
   }

   private static Transformation beamTransform(float width, float height, float rotYDeg) {
      Quaternionf q = (new Quaternionf()).rotateY((float)Math.toRadians((double)rotYDeg));
      Vector3f t = (new Vector3f(-width / 2.0F, 0.0F, -width / 2.0F)).rotate(q);
      return new Transformation(t, q, new Vector3f(width, height, width), new Quaternionf());
   }

   private static void beamStage(BlockDisplay d, int duration, float width, float height, float rotYDeg) {
      if (d.isValid()) {
         d.setInterpolationDelay(0);
         d.setInterpolationDuration(duration);
         d.setTransformation(beamTransform(width, height, rotYDeg));
      }
   }

   private final class ScorchingBlade extends BukkitRunnable {
      private final Player shooter;
      private final double damage;
      private final boolean lavaBlocks;
      private final FallingBlock[] blocks = new FallingBlock[45];
      private final Set<UUID> hit = new HashSet();
      private final Location cur;
      private final Vector dir;
      private final Vector tilt;
      private double width = (double)1.25F;
      private final boolean[] landed = new boolean[45];
      private final Location[] last = new Location[45];
      private final double[] dropY = new double[45];
      private final double[] dropVy = new double[45];
      private boolean splash;
      private int landedCount;
      private double vy;
      private int ticks;

      ScorchingBlade(Player shooter, Weapon w) {
         this.shooter = shooter;
         this.damage = w.d("scorching-damage", (double)10.0F);
         this.lavaBlocks = w.b("scorching-lava-blocks", true);
         this.cur = shooter.getLocation().add((double)0.0F, 2.6, (double)0.0F);
         Vector d = shooter.getEyeLocation().getDirection().normalize();
         if (d.lengthSquared() == (double)0.0F) {
            d = new Vector(1, 0, 0);
         }

         this.dir = d;
         Vector up = new Vector(0, 1, 0);
         if (Math.abs(this.dir.getY()) > 0.99) {
            up = new Vector(1, 0, 0);
         }

         Vector right = up.clone().crossProduct(this.dir).normalize();
         double a = Math.toRadians((double)-25.0F);
         this.tilt = right.clone().multiply(Math.cos(a)).add(up.clone().multiply(Math.sin(a))).normalize();
         Fx.sound(this.cur, "item.trident.throw", 1.5F, 0.5F);
         Fx.sound(this.cur, "entity.player.attack.sweep", 1.5F, 0.8F);
         Fx.sound(this.cur, "entity.evoker.prepare_summon", 1.5F, 1.2F);
         Material flame = Material.matchMaterial(w.str("scorching-block", "FIRE"));
         Material flameBlock = flame != null && flame.isBlock() && !flame.isAir() ? flame : Material.FIRE;

         for(int i = 0; i < 45; ++i) {
            FallingBlock fb = this.cur.getWorld().spawnFallingBlock(this.cur.clone().subtract((double)0.0F, (double)0.5F, (double)0.0F), flameBlock.createBlockData());
            fb.setGravity(false);
            fb.setDropItem(false);
            fb.setCancelDrop(true);
            fb.setHurtEntities(false);
            fb.setInvulnerable(true);
            fb.setPersistent(false);
            fb.setVelocity(new Vector(0, 0, 0));
            fb.addScoreboardTag("hyperion_scorch_fire");
            this.blocks[i] = (FallingBlock)Fx.track(fb);
         }

      }

      public void run() {
         if (!this.shooter.isOnline()) {
            for(int i = 0; i < 45; ++i) {
               if (this.blocks[i] != null) {
                  Fx.remove(this.blocks[i]);
               }

               this.blocks[i] = null;
            }

            this.cancel();
         } else {
            World world = this.cur.getWorld();
            boolean flying = this.ticks < 200;
            boolean anyFlying = false;
            if (flying) {
               this.vy -= 0.02;
               this.cur.add(this.dir.clone().multiply(1.2)).add((double)0.0F, this.vy, (double)0.0F);
               if (this.ticks < 60) {
                  this.width += 0.95;
               }
            }

            List<LivingEntity> cands = null;
            List<BoundingBox> boxes = null;
            if (flying) {
               double reach = this.width / (double)2.0F + (double)4.0F;
               cands = new ArrayList();
               boxes = new ArrayList();

               for(Entity en : world.getNearbyEntities(this.cur, reach, (double)8.0F, reach)) {
                  if (en != this.shooter && en instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)en;
                     if (Fx.valid(this.shooter, le)) {
                        cands.add(le);
                        boxes.add(le.getBoundingBox().clone().expand((double)0.5F));
                     }
                  }
               }
            }

            int alive = 0;

            for(int i = 0; i < 45; ++i) {
               FallingBlock d = this.blocks[i];
               if (d != null) {
                  if (!d.isValid()) {
                     if (flying && !this.landed[i]) {
                        this.land(i, this.last[i] != null ? this.last[i] : this.cur);
                     }

                     this.blocks[i] = null;
                  } else {
                     ++alive;
                     if (!flying) {
                        Fx.remove(d);
                        this.blocks[i] = null;
                     } else {
                        anyFlying = true;
                        double t = (double)-1.0F + (double)2.0F * (double)i / (double)44.0F;
                        double lateral = t * (this.width / (double)2.0F);
                        double fwd = -(t * t - (double)1.0F) * 1.3;
                        double[] var10000 = this.dropVy;
                        var10000[i] -= 0.01 * t * t;
                        var10000 = this.dropY;
                        var10000[i] += this.dropVy[i];
                        Location l = this.cur.clone().add(this.tilt.clone().multiply(lateral)).add(this.dir.clone().multiply(fwd)).add((double)0.0F, this.dropY[i], (double)0.0F);
                        Block lb = l.getBlock();
                        if (this.ticks > 0 && !lb.isPassable() && !lb.isLiquid()) {
                           this.land(i, this.last[i] != null ? this.last[i] : l);
                        } else {
                           Location now = d.getLocation();
                           d.setVelocity(new Vector(l.getX() - now.getX(), l.getY() - (double)0.5F - now.getY(), l.getZ() - now.getZ()));
                           this.last[i] = l;
                           if (this.ticks % 2 == 0) {
                              Fx.spawnParticle((World)world, Particle.CRIT, l, 1, 0.3, 0.3, 0.3, (double)0.0F);
                           }

                           double mx = l.getX() + this.dir.getX() * 0.65;
                           double my = l.getY() + this.dir.getY() * 0.65;
                           double mz = l.getZ() + this.dir.getZ() * 0.65;
                           double ex = l.getX() + this.dir.getX() * 1.3;
                           double ey = l.getY() + this.dir.getY() * 1.3;
                           double ez = l.getZ() + this.dir.getZ() * 1.3;

                           for(int k = 0; k < cands.size(); ++k) {
                              BoundingBox bb = (BoundingBox)boxes.get(k);
                              if (bb.contains(l.getX(), l.getY(), l.getZ()) || bb.contains(mx, my, mz) || bb.contains(ex, ey, ez)) {
                                 LivingEntity le = (LivingEntity)cands.get(k);
                                 if (this.hit.add(le.getUniqueId())) {
                                    Fx.pierce(le, this.damage, this.shooter);
                                    HyperionAbilities.this.burn(le, this.shooter, 80, false);
                                 }

                                 this.land(i, l);
                                 break;
                              }
                           }
                        }
                     }
                  }
               }
            }

            ++this.ticks;
            if (alive == 0) {
               this.cancel();
            }

         }
      }

      private void land(int i, Location at) {
         FallingBlock d = this.blocks[i];
         if (d != null && !this.landed[i]) {
            this.landed[i] = true;
            Fx.remove(d);
            this.blocks[i] = null;
            Fx.spawnParticle((World)at.getWorld(), Particle.FLAME, at, 2, (double)0.0F, (double)0.0F, (double)0.0F, 0.1);
            if (this.lavaBlocks) {
               Block base = at.getBlock();
               HyperionAbilities.this.fakeLava(base, 12L);
               Block second = base.getRelative(BlockFace.UP);
               Block third = base.getRelative(0, 2, 0);
               Bukkit.getScheduler().runTaskLater(HyperionAbilities.this.plugin, () -> HyperionAbilities.this.fakeLava(second, 8L), 2L);
               Bukkit.getScheduler().runTaskLater(HyperionAbilities.this.plugin, () -> HyperionAbilities.this.fakeLava(third, 4L), 4L);
            }

            if (!this.splash) {
               this.splash = true;
               Fx.sound(at, "entity.blaze.shoot", 0.5F, 0.7F + (float)Fx.RNG.nextDouble() * 0.1F);
            }

         }
      }
   }

   private final class HolyFlame extends BukkitRunnable {
      private final LivingEntity target;
      private final Player attacker;
      private BossBar bar;
      private int ticks;
      private boolean stopped;
      private final int maxTicks;

      HolyFlame(LivingEntity target, Player attacker, int maxTicks, boolean lance) {
         this.target = target;
         this.attacker = attacker;
         this.maxTicks = maxTicks;
         Fx.sound(target.getLocation(), "entity.illusioner.prepare_blindness", 1.0F, 0.8F);
         Fx.sound(target.getLocation(), "entity.blaze.shoot", 1.0F, 0.8F);
         if (target instanceof Player vp) {
            this.bar = BossBar.bossBar(Text.parse(lance ? "&4&l!! &c&lHALLOWED FLAMES &4&l!!" : "&6&l!! &e&lHALLOWED FLAMES &6&l!!"), 1.0F, Color.RED, Overlay.PROGRESS);
            vp.showBossBar(this.bar);
         }

      }

      public void run() {
         if (this.ticks < this.maxTicks && !this.target.isDead() && this.target.isValid()) {
            this.target.setFireTicks(10);
            if (this.ticks % 20 == 0) {
               Location at = this.target.getLocation();
               Fx.sound(at, "entity.player.hurt_on_fire", 1.0F, 0.8F);
               Fx.sound(at, "entity.player.hurt_on_fire", 1.0F, 0.6F);
               Fx.sound(at, "entity.illusioner.prepare_blindness", 1.0F, 2.0F);
               Vector keep = this.target.getVelocity();
               Fx.pierce(this.target, (double)7.0F, this.attacker != null && this.attacker.isValid() ? this.attacker : null);
               this.target.setVelocity(keep);
               Fx.clearIframes(this.target);
            }

            if (this.bar != null) {
               this.bar.progress(Math.max(0.0F, 1.0F - (float)this.ticks / (float)this.maxTicks));
            }

            Location l = this.target.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
            if (Fx.RNG.nextBoolean()) {
               Fx.spawnParticle((World)this.target.getWorld(), Particle.FLAME, l, 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F);
            }

            if (Fx.RNG.nextBoolean()) {
               Fx.spawnParticle((World)this.target.getWorld(), Particle.SOUL_FIRE_FLAME, l, 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F);
            }

            ++this.ticks;
         } else {
            this.stop();
         }
      }

      void stop() {
         if (!this.stopped) {
            this.stopped = true;
            if (this.bar != null) {
               LivingEntity var2 = this.target;
               if (var2 instanceof Player) {
                  Player vp = (Player)var2;
                  vp.hideBossBar(this.bar);
               }
            }

            HyperionAbilities.this.burning.remove(this.target.getUniqueId(), this);
            this.cancel();
         }
      }
   }
}
