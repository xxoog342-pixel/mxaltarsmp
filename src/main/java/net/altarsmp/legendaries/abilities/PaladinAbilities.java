package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.entity.TextDisplay.TextAlignment;
import org.bukkit.event.entity.EntityDamageEvent;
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

public final class PaladinAbilities {
   public static final String ID = "paladins_battle_axe";
   private static final int GOLD = 16768050;
   private static final float HOVER = 10.5F;
   private static final int SLAM_START = 24;
   private static final int EMERGE_STEPS = 7;
   private static final int EMERGE_STEP_TICKS = 2;
   private static final int HIT_IMMUNITY_TICKS = 10;
   private final AltarSMP plugin;
   private final NamespacedKey swingKey;
   private final Set<UUID> swingApplied = new HashSet();
   private final Map<UUID, Stalwart> stalwarts = new HashMap();
   private BukkitTask ticker;
   private static final float HEAD_Y = -0.34375F;
   private static final float STRETCH_X = 2.40234F;
   private static final float STRETCH_Y = 2.53906F;
   private static final float STRETCH_Z = 2.58789F;
   private static final int RISE_LIFE = 10;
   private static final int MAX_RISERS = 170;

   public PaladinAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.swingKey = new NamespacedKey(plugin, "paladin_swing_speed");
   }

   public void start() {
      this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickPassive, 5L, 5L);
   }

   public void shutdown() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      for(Player p : Bukkit.getOnlinePlayers()) {
         this.removeSwing(p);
      }

      this.swingApplied.clear();

      for(Stalwart s : this.stalwarts.values()) {
         Fx.remove(s.label);
      }

      this.stalwarts.clear();
   }

   public void cleanup(Player p) {
      this.removeSwing(p);
      this.swingApplied.remove(p.getUniqueId());
      Stalwart s = (Stalwart)this.stalwarts.remove(p.getUniqueId());
      if (s != null) {
         Fx.remove(s.label);
         p.removePotionEffect(PotionEffectType.GLOWING);
         this.plugin.cooldowns().cancel(p, "paladin_stalwart_active", false);
      }

   }

   public boolean isAbsorbing(Player p) {
      return this.stalwarts.containsKey(p.getUniqueId());
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("paladins_battle_axe");
   }

   private boolean holding(Player p) {
      Weapon w = this.plugin.weapons().held(p);
      return w != null && w.id.equals("paladins_battle_axe");
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         if (p.isSneaking()) {
            this.stalwart(p, w);
         } else {
            this.earthShatter(p, w);
         }

      }
   }

   private void tickPassive() {
      Weapon w = this.weapon();
      if (w != null) {
         double bonus = w.d("swing-speed-bonus", (double)0.5F);

         for(Player p : Bukkit.getOnlinePlayers()) {
            if (bonus != (double)0.0F && this.holding(p)) {
               this.applySwing(p, bonus);
            } else if (this.swingApplied.remove(p.getUniqueId())) {
               this.removeSwing(p);
            }
         }

      }
   }

   private void applySwing(Player p, double bonus) {
      AttributeInstance attr = p.getAttribute(Attribute.ATTACK_SPEED);
      if (attr != null) {
         for(AttributeModifier m : new ArrayList(attr.getModifiers())) {
            if (this.swingKey.equals(m.getKey())) {
               if (m.getAmount() == bonus) {
                  this.swingApplied.add(p.getUniqueId());
                  return;
               }

               attr.removeModifier(m);
            }
         }

         attr.addTransientModifier(new AttributeModifier(this.swingKey, bonus, Operation.ADD_NUMBER));
         this.swingApplied.add(p.getUniqueId());
      }
   }

   private void removeSwing(Player p) {
      AttributeInstance attr = p.getAttribute(Attribute.ATTACK_SPEED);
      if (attr != null) {
         for(AttributeModifier m : new ArrayList(attr.getModifiers())) {
            if (this.swingKey.equals(m.getKey())) {
               attr.removeModifier(m);
            }
         }

      }
   }

   private void earthShatter(final Player p, final Weapon w) {
      if (this.plugin.cooldowns().ready(p, "paladin_earthshatter")) {
         final Location target = this.findTarget(p, w.d("earth-range", (double)40.0F));
         if (target == null) {
            p.sendActionBar(Text.parse("&c&nNo target in range"));
         } else {
            this.plugin.cooldowns().start(p, "paladin_earthshatter", "&6&lEarthshatter", Color.YELLOW, w.ticks("earth-cooldown-seconds", (double)45.0F));
            p.swingMainHand();
            final World world = target.getWorld();
            final double groundY = target.getY();
            final float scale = (float)w.d("hologram-scale", (double)3.0F);
            Vector toOwner = p.getLocation().toVector().subtract(target.toVector());
            toOwner.setY(0);
            if (toOwner.lengthSquared() < 0.001) {
               toOwner = new Vector(0, 0, 1);
            }

            float yaw = (float)Math.toDegrees(Math.atan2(-toOwner.getX(), toOwner.getZ()));
            world.playSound(target, Sound.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 1.0F, 0.5F);
            world.playSound(target, Sound.ENTITY_BREEZE_CHARGE, SoundCategory.PLAYERS, 1.0F, 0.5F);
            world.playSound(target, Sound.ENTITY_IRON_GOLEM_STEP, SoundCategory.PLAYERS, 1.0F, 0.6F);
            p.playSound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 1.0F, 0.5F);
            p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_CHARGE, SoundCategory.PLAYERS, 1.0F, 0.5F);
            ItemStack item = hologramItem(w);
            Location spawn = target.clone();
            spawn.setYaw(yaw);
            spawn.setPitch(0.0F);
            final ItemDisplay display = Fx.itemDisplay(spawn, item, 0.01F, ItemDisplayTransform.NONE, Billboard.FIXED);
            display.setBrightness(new Display.Brightness(15, 15));
            pose(display, 0.0F, 0.0F, 0.0F, 0.01F, 0);
            final double radius = (double)Math.max(2, Math.min(w.i("earth-radius", 8), 12));
            final Particle.DustOptions trailGold = new Particle.DustOptions(org.bukkit.Color.fromRGB(16768050), 1.0F);
            (new BukkitRunnable() {
               int t = 0;
               double axeY = (double)0.0F;
               double axeStep = (double)0.0F;
               int axeLeft = 0;

               private void move(double to, int ticks) {
                  this.axeStep = (to - this.axeY) / (double)ticks;
                  this.axeLeft = ticks;
               }

               private void trail() {
                  if (this.axeLeft > 0) {
                     double from = this.axeY;
                     this.axeY += this.axeStep;
                     --this.axeLeft;
                     double len = Math.abs(this.axeY - from);
                     int n = Math.max(1, (int)Math.ceil(len / 0.3));

                     for(int i = 1; i <= n; ++i) {
                        double y = from + (this.axeY - from) * (double)i / (double)n;
                        Fx.spawnParticle((World)world, Particle.DUST, target.clone().add((double)0.0F, y, (double)0.0F), 2, 0.3, 0.3, 0.3, (double)0.0F, trailGold);
                     }

                  }
               }

               public void run() {
                  ++this.t;
                  if (!display.isValid()) {
                     this.cancel();
                  } else {
                     this.trail();
                     if (this.t <= 23) {
                        PaladinAbilities.this.pillar(world, target);
                        int emergeTicks = 14;
                        if (this.t <= emergeTicks && (this.t - 1) % 2 == 0) {
                           float f = (float)((this.t - 1) / 2 + 1) / 7.0F;
                           PaladinAbilities.pose(display, 10.5F * f, 0.0F, 360.0F * f, 0.01F + (scale - 0.01F) * f, 2);
                           this.move((double)(10.5F * f), 2);
                        }
                     } else if (this.t < 33) {
                        PaladinAbilities.this.pillar(world, target);
                        if (this.t == 24) {
                           PaladinAbilities.pose(display, 8.0F, 0.0F, 360.0F, scale, 4);
                           this.move((double)8.0F, 4);
                        } else if (this.t == 28) {
                           PaladinAbilities.pose(display, 4.0F, 0.0F, 360.0F, scale, 3);
                           this.move((double)4.0F, 3);
                        } else if (this.t == 31) {
                           PaladinAbilities.pose(display, 1.2F, 0.0F, 360.0F, scale, 2);
                           this.move(1.2, 2);
                        }
                     } else if (this.t == 33) {
                        PaladinAbilities.this.impact(p, w, world, target, groundY, radius);
                     } else if (this.t == 47) {
                        PaladinAbilities.pose(display, 1.2F, 0.0F, 360.0F, 0.01F, 10);
                     } else if (this.t >= 58) {
                        Fx.remove(display);
                        this.cancel();
                     }

                  }
               }
            }).runTaskTimer(this.plugin, 2L, 1L);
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

      return new Location(world, l.getX(), l.getY(), l.getZ());
   }

   private static ItemStack hologramItem(Weapon w) {
      Material m = Material.matchMaterial(w.settings.getString("hologram-material", "CLAY_BALL"));
      return Fx.modelItem(m == null ? Material.CLAY_BALL : m, w.str("hologram-item-model", "altarsmp:items/massive_axe"));
   }

   private static void pose(ItemDisplay d, float y, float tilt, float spin, float scale, int ticks) {
      Quaternionf q = (new Quaternionf()).rotateY((float)Math.toRadians((double)spin)).rotateX((float)Math.toRadians((double)tilt));
      Vector3f size = new Vector3f(2.40234F * scale, 2.53906F * scale, 2.58789F * scale);
      Vector3f centre = new Vector3f(0.0F, -0.34375F * size.y, 0.0F);
      q.transform(centre);
      Vector3f at = (new Vector3f(0.0F, y, 0.0F)).sub(centre);
      d.setInterpolationDelay(0);
      d.setInterpolationDuration(ticks);
      d.setTransformation(new Transformation(at, q, size, new Quaternionf()));
   }

   private void pillar(World world, Location target) {
      for(double y = 0.1; y <= (double)2.0F; y += 0.2) {
         Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, target.clone().add((double)0.0F, y, (double)0.0F), 1, 0.03, (double)0.0F, 0.03, (double)0.0F);
      }

   }

   private void impact(Player p, Weapon w, World world, Location target, double groundY, double radius) {
      world.playSound(target, Sound.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 3.5F, 0.5F);
      world.playSound(target, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 2.0F, 0.6F);
      world.playSound(target, Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 2.0F, 0.5F);
      this.flash(world, target);
      this.holyBurst(world, target);
      BlockData ground = this.groundData(world, target);
      Fx.spawnParticle((World)world, Particle.BLOCK, target.clone().add((double)0.0F, 0.3, (double)0.0F), 150, (double)2.5F, 0.2, (double)2.5F, 0.35, ground);
      Set<UUID> hit = new HashSet();
      double dr = w.d("earth-direct-radius", 1.6);
      double dd = w.d("earth-direct-damage", (double)12.0F);

      for(Entity e : world.getNearbyEntities(target.clone().add((double)0.0F, (double)4.0F, (double)0.0F), dr, (double)7.0F, dr)) {
         if (Fx.valid(p, e)) {
            LivingEntity le = (LivingEntity)e;
            Location l = le.getLocation();
            double dx = l.getX() - target.getX();
            double dz = l.getZ() - target.getZ();
            if (!(dx * dx + dz * dz > dr * dr) && !(l.getY() < groundY - (double)1.0F)) {
               Fx.pierce(le, dd, p);
               le.setVelocity(new Vector((double)0.0F, 0.9, (double)0.0F));
               hit.add(le.getUniqueId());
            }
         }
      }

      this.wave(p, w, world, target, groundY, (int)radius, hit);
   }

   private void flash(World world, Location target) {
      org.bukkit.Color white = Particle.FLASH.getDataType() == org.bukkit.Color.class ? org.bukkit.Color.WHITE : null;
      Fx.spawnParticle((World)world, Particle.FLASH, target.clone().add((double)0.0F, (double)1.5F, (double)0.0F), 9, 0.6, (double)1.5F, 0.6, (double)0.0F, white, true);
   }

   private void holyBurst(World world, Location target) {
      Location c = target.clone().add((double)0.0F, 1.2, (double)0.0F);
      int count = 72;

      for(int i = 0; i < count; ++i) {
         double a = (Math.PI * 2D) * (double)i / (double)count + (Fx.RNG.nextDouble() - (double)0.5F) * (double)0.25F;
         double speed = 0.18 + Fx.RNG.nextDouble() * 0.28;
         double vx = Math.cos(a) * speed;
         double vz = Math.sin(a) * speed;
         double roll = Fx.RNG.nextDouble();
         double vy = roll < 0.4 ? (double)0.25F + Fx.RNG.nextDouble() * 0.35 : (roll < 0.7 ? -0.05 + Fx.RNG.nextDouble() * 0.15 : -0.15 - Fx.RNG.nextDouble() * 0.3);
         spark(world, Particle.FIREWORK, c, vx, vy, vz, (double)1.0F);
         spark(world, Particle.END_ROD, c, vx, vy, vz, 0.85);
         spark(world, Particle.ELECTRIC_SPARK, c, vx, vy, vz, 1.15);
      }

   }

   private static void spark(World world, Particle particle, Location at, double vx, double vy, double vz, double speed) {
      Fx.spawnParticle((World)world, particle, at, 0, vx * speed, vy * speed, vz * speed, (double)1.0F, (Object)null, true);
   }

   private BlockData groundData(World world, Location target) {
      Block b = world.getBlockAt(target.getBlockX(), (int)Math.round(target.getY()) - 1, target.getBlockZ());
      return b.getType().isAir() ? Material.COBBLESTONE.createBlockData() : b.getBlockData();
   }

   private void wave(final Player p, Weapon w, final World world, final Location center, final double groundY, final int radius, final Set<UUID> hit) {
      final double damage = w.d("earth-damage", (double)7.0F);
      final double knock = w.d("earth-knockback", 0.85);
      final int ticksPerRing = Math.max(1, w.i("earth-ring-ticks", 1));
      final List<Rise> rises = new ArrayList();
      final Particle.DustOptions gold = new Particle.DustOptions(org.bukkit.Color.fromRGB(16768050), 1.6F);
      (new BukkitRunnable() {
         int tick = 0;
         int r = 1;

         public void run() {
            if (this.r <= radius && this.tick % ticksPerRing == 0) {
               this.ring(this.r);
               ++this.r;
            }

            ++this.tick;
            Iterator<Rise> it = rises.iterator();

            while(it.hasNext()) {
               Rise rs = (Rise)it.next();
               ++rs.age;
               if (rs.age < 10 && rs.display.isValid()) {
                  double off = rs.height * Math.sin(Math.PI * (double)rs.age / (double)10.0F);
                  rs.display.teleport(rs.base.clone().add((double)0.0F, off, (double)0.0F));
               } else {
                  Fx.remove(rs.display);
                  it.remove();
               }
            }

            if (this.r > radius && rises.isEmpty()) {
               this.cancel();
            }

         }

         private void ring(int ringR) {
            double step = 1.6 / (double)ringR;

            for(double a = Fx.RNG.nextDouble() * step; a < (Math.PI * 2D) && rises.size() < 170; a += step) {
               int bx = (int)Math.floor(center.getX() + Math.cos(a) * (double)ringR);
               int bz = (int)Math.floor(center.getZ() + Math.sin(a) * (double)ringR);
               Block surface = PaladinAbilities.surfaceAt(world, bx, bz, (int)groundY + 2);
               if (surface != null) {
                  Location base = new Location(world, (double)bx + (double)0.5F, (double)surface.getY() + (double)0.5F, (double)bz + (double)0.5F);
                  BlockDisplay d = Fx.blockDisplay(base, surface.getType(), 0.98F);
                  rises.add(new Rise(d, base, 0.6 + Fx.RNG.nextDouble() * (double)0.5F));
                  if (Fx.RNG.nextInt(4) == 0) {
                     Fx.spawnParticle((World)world, Particle.DUST, base.clone().add((double)0.0F, 0.9, (double)0.0F), 2, 0.3, 0.1, 0.3, (double)0.0F, gold);
                  }
               }
            }

            if (ringR % 2 == 0) {
               world.playSound(center, Sound.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.5F, 0.6F);
            }

            for(Entity e : world.getNearbyEntities(center, (double)ringR + (double)1.5F, (double)4.0F, (double)ringR + (double)1.5F)) {
               if (Fx.valid(p, e) && !hit.contains(e.getUniqueId())) {
                  LivingEntity le = (LivingEntity)e;
                  Location l = le.getLocation();
                  double dx = l.getX() - center.getX();
                  double dz = l.getZ() - center.getZ();
                  double dist = Math.sqrt(dx * dx + dz * dz);
                  if (!(dist > (double)ringR + 0.6) && !(dist < (double)ringR - (double)1.0F) && !(Math.abs(l.getY() - groundY) > (double)3.5F) && (PaladinAbilities.grounded(le) || !(dist > (double)2.5F))) {
                     hit.add(le.getUniqueId());
                     Fx.pierce(le, damage, p);
                     if (!le.isDead()) {
                        Vector out = new Vector(dx, (double)0.0F, dz);
                        if (out.lengthSquared() < 1.0E-4) {
                           out = new Vector(0, 0, 1);
                        }

                        out.normalize().multiply(0.3).setY(knock);
                        le.setVelocity(out);
                        Fx.dust(le.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 16768050, 1.5F, 10, 0.4);
                     }
                  }
               }
            }

         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private static Block surfaceAt(World world, int x, int z, int fromY) {
      for(int y = fromY; y >= fromY - 6; --y) {
         Block b = world.getBlockAt(x, y, z);
         Material m = b.getType();
         if (m.isSolid() && m.isOccluding() && b.getRelative(0, 1, 0).isPassable()) {
            return b;
         }
      }

      return null;
   }

   private static boolean grounded(LivingEntity le) {
      return !le.getLocation().clone().subtract((double)0.0F, 0.15, (double)0.0F).getBlock().isPassable();
   }

   private void stalwart(final Player p, Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.stalwarts.containsKey(id)) {
         if (this.plugin.cooldowns().ready(p, "paladin_stalwart")) {
            int duration = Math.max(1, w.ticks("stalwart-duration-seconds", (double)5.0F));
            p.swingMainHand();
            final Stalwart st = new Stalwart();
            this.stalwarts.put(id, st);
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration, w.i("stalwart-resistance-amplifier", 0), false, true, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, duration, 0, false, false, true));
            p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.5F, 2.0F);
            st.label = (TextDisplay)p.getWorld().spawn(labelSpot(p), TextDisplay.class, (d) -> {
               d.setBillboard(Billboard.CENTER);
               d.setAlignment(TextAlignment.CENTER);
               d.setBackgroundColor(org.bukkit.Color.fromARGB(Math.max(0, Math.min(255, w.i("stalwart-label-background-alpha", 70))), 0, 0, 0));
               d.setShadowed(true);
               d.setSeeThrough(false);
               d.setPersistent(false);
               d.setTeleportDuration(1);
               d.text(chargeText((double)0.0F));
            });
            Fx.track(st.label);
            st.shown = 0;
            p.sendActionBar(chargeBar((double)0.0F, false));
            this.plugin.cooldowns().start(p, "paladin_stalwart_active", (Component)Text.parse("&6&l‼ &e&lSTALWART ABSORPTION &6&l‼"), Color.RED, duration, () -> this.release(p));
            (new BukkitRunnable() {
               int t = 0;

               public void run() {
                  Stalwart s = (Stalwart)PaladinAbilities.this.stalwarts.get(id);
                  if (s == st && p.isOnline() && !p.isDead()) {
                     if (s.label != null && s.label.isValid()) {
                        s.label.teleport(PaladinAbilities.labelSpot(p));
                        int now = (int)Math.floor(s.absorbed);
                        if (now != s.shown) {
                           s.shown = now;
                           s.label.text(PaladinAbilities.chargeText(s.absorbed));
                        }
                     }

                     if (this.t % 4 == 0) {
                        p.sendActionBar(PaladinAbilities.chargeBar(s.absorbed, false));
                     }

                     ++this.t;
                  } else {
                     this.cancel();
                  }
               }
            }).runTaskTimer(this.plugin, 0L, 1L);
         }
      }
   }

   public void onMelee(Player p) {
      Fx.sound(p.getLocation(), "item.trident.throw", 1.0F, 0.5F);
      Fx.sound(p.getLocation(), "entity.player.attack.sweep", 1.0F, 0.8F);
      Particle.DustOptions lightYellow = new Particle.DustOptions(org.bukkit.Color.fromRGB(16768050), 1.0F);
      Fx.slash(p, (double)2.0F, (double)45.0F, -Fx.RNG.nextDouble() * (double)180.0F, 2, (at) -> {
         if (Fx.RNG.nextBoolean()) {
            Fx.spawnParticle((World)at.getWorld(), Particle.DUST, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, lightYellow);
         }

         Fx.spawnParticle((World)at.getWorld(), Particle.CRIT, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.05);
      });
   }

   private static Location labelSpot(Player p) {
      return p.getLocation().add((double)0.0F, p.getHeight() + 0.55, (double)0.0F);
   }

   private static String chargeLine(double v, boolean underline) {
      String u = underline ? "&n" : "";
      return "&6" + u + "Damage Absorbed: &e" + u + fmt(v);
   }

   private static Component chargeText(double v) {
      return Text.parse("&6" + fmt(v) + " &c❤");
   }

   private static Component chargeBar(double v, boolean underline) {
      return Text.parse(chargeLine(v, underline));
   }

   public void onDamaged(Player p, EntityDamageEvent e) {
      Stalwart s = (Stalwart)this.stalwarts.get(p.getUniqueId());
      if (s != null) {
         switch (e.getCause()) {
            case VOID:
            case KILL:
            case SUICIDE:
            case WORLD_BORDER:
               return;
            default:
               Weapon w = this.weapon();
               boolean raw = w != null && w.b("stalwart-use-raw-damage", true);
               double dmg = raw ? e.getDamage() : e.getFinalDamage();
               if (!(dmg <= (double)0.0F)) {
                  double ratio = w == null ? (double)1.0F : w.d("stalwart-absorption-ratio", (double)1.0F);
                  double add = dmg * ratio;
                  double cap = damageCap(w);
                  if (cap > (double)0.0F) {
                     add = Math.min(add, Math.max((double)0.0F, cap - s.absorbed));
                  }

                  s.absorbed += add;
                  p.getWorld().playSound(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 0.8F, 1.2F);
                  this.refresh(p, s, false);
               }
         }
      }
   }

   private static double damageCap(Weapon w) {
      return w == null ? (double)0.0F : w.d("stalwart-damage-cap", (double)65.0F);
   }

   private void refresh(Player p, Stalwart s, boolean underline) {
      if (s.label != null && s.label.isValid()) {
         int now = (int)Math.floor(s.absorbed);
         if (now != s.shown) {
            s.shown = now;
            s.label.text(chargeText(s.absorbed));
         }
      }

      p.sendActionBar(chargeBar(s.absorbed, underline));
   }

   private void release(Player p) {
      Stalwart s = (Stalwart)this.stalwarts.remove(p.getUniqueId());
      if (s != null && p.isOnline() && !p.isDead()) {
         Weapon w = this.weapon();
         if (w != null) {
            this.plugin.cooldowns().start(p, "paladin_stalwart", "&6&lStalwart Absorption", Color.YELLOW, w.ticks("stalwart-cooldown-seconds", (double)45.0F));
            double cap = damageCap(w);
            double min = w.d("stalwart-min-shockwave-damage", (double)4.0F);
            double mult = w.d("stalwart-release-multiplier", (double)1.0F);
            double stored = cap > (double)0.0F ? Math.min(s.absorbed, cap) : s.absorbed;
            double dmg = Math.max(min, stored * mult);
            double radius = w.d("stalwart-release-radius", (double)12.0F);
            p.sendActionBar(chargeBar(Math.min(s.absorbed, cap > (double)0.0F ? cap : s.absorbed), true));
            Fx.remove(s.label);
            p.removePotionEffect(PotionEffectType.GLOWING);
            Location c = p.getLocation();
            World world = c.getWorld();
            world.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.5F, 1.0F);
            world.playSound(c, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.0F, 0.8F);

            for(int i = 0; i < 6; ++i) {
               double a = (Math.PI / 3D) * (double)i;
               Fx.spawnParticle((World)world, Particle.EXPLOSION, c.clone().add(Math.cos(a) * (double)1.5F, (double)1.0F, Math.sin(a) * (double)1.5F), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }

            for(Entity e : world.getNearbyEntities(c, radius, radius, radius)) {
               if (Fx.valid(p, e)) {
                  LivingEntity le = (LivingEntity)e;
                  if (!(le.getLocation().distanceSquared(c) > radius * radius)) {
                     Vector before = le.getVelocity();
                     shockwaveHit(p, le, dmg);
                     if (!le.isDead()) {
                        le.setVelocity(before);
                     }
                  }
               }
            }

         }
      }
   }

   private static void shockwaveHit(Player owner, LivingEntity le, double dmg) {
      double hp = le.getHealth() + le.getAbsorptionAmount();
      le.setNoDamageTicks(0);
      Fx.pierce(le, dmg, owner);
      if (!le.isDead()) {
         if (le.getHealth() + le.getAbsorptionAmount() >= hp) {
            le.setNoDamageTicks(0);
            Fx.trueDamage(le, dmg, owner, true);
         }

      }
   }

   private static String fmt(double v) {
      return String.valueOf((int)Math.floor(v));
   }

   private static final class Stalwart {
      double absorbed;
      TextDisplay label;
      int shown = -1;
      int lastTick = -1073741824;
      double lastDamage;
   }

   private static final class Rise {
      final BlockDisplay display;
      final Location base;
      final double height;
      int age;

      Rise(BlockDisplay display, Location base, double height) {
         this.display = display;
         this.base = base;
         this.height = height;
      }
   }
}
