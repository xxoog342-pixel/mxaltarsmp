package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PureBladeAbilities {
   private static final String SHADE_CD = "pure_shade_soul";
   private static final String CYCLONE_CD = "pure_cyclone_slash";
   private static final Vector UP = new Vector(0, 1, 0);
   private static final NamespacedKey ZOOM_KEY = new NamespacedKey("altarsmp", "pure_blade_charge_zoom");
   private final AltarSMP plugin;
   private final Map<UUID, BukkitTask> charging = new HashMap();
   private final Map<UUID, Cyclone> cyclones = new HashMap();

   public PureBladeAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         if (p.isSneaking()) {
            this.cycloneSlash(p, w);
         } else {
            this.shadeSoul(p, w);
         }

      }
   }

   public boolean busy(Player p) {
      return this.charging.containsKey(p.getUniqueId()) || this.cyclones.containsKey(p.getUniqueId());
   }

   private void bar(Player p, String key, String name, int ticks) {
      this.plugin.cooldowns().start(p, key, "&e&l" + name, Color.YELLOW, ticks);
   }

   private void zoomIn(Player p, double amount) {
      this.zoomOut(p);
      if (!(amount <= (double)0.0F)) {
         AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
         if (inst != null) {
            inst.addTransientModifier(new AttributeModifier(ZOOM_KEY, -Math.min(0.9, amount), Operation.ADD_SCALAR));
         }
      }
   }

   private void zoomOut(Player p) {
      AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
      if (inst != null) {
         for(AttributeModifier m : new ArrayList(inst.getModifiers())) {
            if (ZOOM_KEY.equals(m.getKey())) {
               inst.removeModifier(m);
            }
         }

      }
   }

   private ItemStack effectItem(Weapon w, String prefix, String defaultModel) {
      return Fx.modelItem(Material.CLAY_BALL, w.str(prefix + "-item-model", defaultModel));
   }

   private void shadeSoul(final Player p, final Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.charging.containsKey(id) && this.plugin.cooldowns().ready(p, "pure_shade_soul")) {
         this.bar(p, "pure_shade_soul", "Shade Soul", w.ticks("shade-soul-cooldown-seconds", (double)45.0F));
         final int chargeTicks = Math.max(0, w.i("shade-soul-charge-ticks", 30));
         final float chargeCubeScale = (float)Math.max(0.1, w.d("shade-soul-charge-cube-scale", (double)0.75F));
         final CubeField field = new CubeField(w);
         p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.PLAYERS, 1.0F, 1.0F);
         this.zoomIn(p, w.d("shade-soul-charge-zoom", (double)0.5F));
         BukkitTask task = (new BukkitRunnable() {
            int ticks = 0;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  if (this.ticks >= chargeTicks) {
                     PureBladeAbilities.this.charging.remove(id);
                     PureBladeAbilities.this.zoomOut(p);
                     this.cancel();
                     PureBladeAbilities.this.fireShadow(p, w, field);
                  } else {
                     ThreadLocalRandom r = ThreadLocalRandom.current();
                     if (r.nextDouble() < 0.4) {
                        Vector out = new Vector(r.nextDouble() - (double)0.5F, r.nextDouble() - (double)0.5F, r.nextDouble() - (double)0.5F);
                        if (out.lengthSquared() < 1.0E-4) {
                           out = new Vector(0, 1, 0);
                        }

                        Location from = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F).add(out.clone().multiply((double)3.0F));
                        out.normalize().multiply(0.05);
                        float size = (0.3F + r.nextFloat() * 0.9F) * chargeCubeScale;
                        int life = 14 + r.nextInt(10);
                        field.add(p.getWorld(), from, out, size, size / (float)life * 1.3F, 4, life, true);
                     }

                     field.tick();
                     ++this.ticks;
                  }
               } else {
                  PureBladeAbilities.this.charging.remove(id);
                  PureBladeAbilities.this.zoomOut(p);
                  field.clear();
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
         this.charging.put(id, task);
      }
   }

   private void fireShadow(final Player p, Weapon w, final CubeField field) {
      p.swingMainHand();
      final World world = p.getWorld();
      final Location eye = p.getEyeLocation();
      final Vector dir = eye.getDirection().normalize();
      Location body = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
      flash(world, body);
      world.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 1.0F, 1.0F);
      Fx.dust(eye.clone().add(dir), 0, 1.5F, 24, (double)0.5F);
      this.glowBurst(p);
      final int flight = Math.max(1, w.i("shade-soul-flight-ticks", 20));
      final double speed = w.d("shade-soul-speed", 1.35);
      final double hitRadius = w.d("shade-soul-hit-radius", 1.3);
      final double damage = w.d("shade-soul-damage", (double)4.0F);
      final int effectTicks = Math.max(1, w.ticks("shade-soul-effect-seconds", (double)5.0F));
      final int slowAmp = Math.max(0, w.i("shade-soul-slowness-level", 2) - 1);
      final float cubeScale = (float)w.d("shade-soul-beam-cube-scale", 0.55);
      final Set<UUID> hit = new HashSet();
      final Vector side = new Vector(dir.getZ(), (double)0.0F, -dir.getX());
      if (side.lengthSquared() < 1.0E-4) {
         side.setX(1);
      }

      side.normalize();
      (new BukkitRunnable() {
         int tick = 0;

         public void run() {
            boolean flying = this.tick < flight && p.isOnline() && !p.isDead();
            if (flying) {
               ThreadLocalRandom r = ThreadLocalRandom.current();
               Location pos = eye.clone().add(dir.clone().multiply(speed * (double)(this.tick + 1)));
               Location main = pos.clone().add((r.nextDouble() - (double)0.5F) * 0.4, (r.nextDouble() - (double)0.5F) * 0.4, (r.nextDouble() - (double)0.5F) * 0.4);
               field.add(world, main, PureBladeAbilities.drift(r, side), 0.9F * cubeScale, 0.05F * cubeScale, 6, 25 + r.nextInt(20), false);
               if (r.nextBoolean()) {
                  Location extra = pos.clone().add((r.nextDouble() - (double)0.5F) * 2.6, (r.nextDouble() - (double)0.5F) * 2.6, (r.nextDouble() - (double)0.5F) * 2.6);
                  field.add(world, extra, PureBladeAbilities.drift(r, side), (0.25F + r.nextFloat() * 0.5F) * cubeScale, 0.05F * cubeScale, 6, 25 + r.nextInt(20), false);
               }

               for(Entity near : world.getNearbyEntities(pos, hitRadius, hitRadius, hitRadius)) {
                  if (Fx.valid(p, near) && !hit.contains(near.getUniqueId())) {
                     LivingEntity le = (LivingEntity)near;
                     hit.add(le.getUniqueId());
                     Fx.pierce(le, damage, p);
                     le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, effectTicks, 0, false, false, true));
                     le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, effectTicks, slowAmp, false, false, true));
                     world.playSound(le.getLocation(), Sound.ENTITY_VEX_HURT, SoundCategory.PLAYERS, 1.0F, 0.5F);
                  }
               }
            }

            field.tick();
            ++this.tick;
            if (!flying && field.empty()) {
               this.cancel();
            } else if (!flying && this.tick > flight + 80) {
               field.clear();
               this.cancel();
            }

         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void glowBurst(final LivingEntity le) {
      (new BukkitRunnable() {
         int t = 0;

         public void run() {
            if (this.t < 20 && le.isValid()) {
               World world = le.getWorld();
               Location mid = le.getLocation().add((double)0.0F, le.getHeight() * (double)0.5F, (double)0.0F);
               if (this.t % 3 == 0) {
                  try {
                     Fx.spawnParticle((World)world, Particle.FLASH, mid, 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F, org.bukkit.Color.fromRGB(13628660));
                  } catch (RuntimeException var4) {
                     Fx.spawnParticle((World)world, Particle.FLASH, mid, 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F);
                  }
               }

               Fx.dust(mid, 14284791, 2.4F, 4, (double)0.5F);
               Fx.dust(le.getLocation().add((double)0.0F, 0.15, (double)0.0F), 15910130, 1.8F, 3, 0.45, 0.1);
               ++this.t;
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private static Vector drift(ThreadLocalRandom r, Vector side) {
      double s = (double)(r.nextBoolean() ? 1 : -1) * (0.008 + r.nextDouble() * 0.012);
      double y = (double)(r.nextBoolean() ? 1 : -1) * (0.006 + r.nextDouble() * 0.01);
      return side.clone().multiply(s * ((double)0.5F + r.nextDouble())).setY(y);
   }

   private static void flash(World world, Location at) {
      for(int i = 0; i < 3; ++i) {
         try {
            Fx.spawnParticle((World)world, Particle.FLASH, at, 1, 0.2, (double)0.5F, 0.2, (double)0.0F, org.bukkit.Color.WHITE);
         } catch (RuntimeException var4) {
            Fx.spawnParticle((World)world, Particle.FLASH, at, 1, 0.2, (double)0.5F, 0.2, (double)0.0F);
         }
      }

   }

   private void cycloneSlash(final Player p, Weapon w) {
      UUID id = p.getUniqueId();
      if (!this.cyclones.containsKey(id) && this.plugin.cooldowns().ready(p, "pure_cyclone_slash")) {
         this.bar(p, "pure_cyclone_slash", "Cyclone Slash", w.ticks("cyclone-slash-cooldown-seconds", (double)30.0F));
         p.getWorld().playSound(p.getLocation(), Sound.BLOCK_TRIAL_SPAWNER_OMINOUS_ACTIVATE, SoundCategory.PLAYERS, 1.0F, 1.0F);
         final Cyclone st = new Cyclone();
         this.cyclones.put(id, st);
         int amp = Math.max(0, w.i("cyclone-slash-speed-amplifier", 6));
         int speedTicks = Math.max(1, w.ticks("cyclone-slash-speed-seconds", (double)3.0F));
         PotionEffect prev = p.getPotionEffect(PotionEffectType.SPEED);
         if (prev == null || prev.getAmplifier() <= amp) {
            st.prevSpeed = prev;
            st.speedAmp = amp;
            st.speedApplied = true;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, speedTicks, amp, false, false, true));
            int prevRemaining = prev == null ? 0 : (prev.getDuration() < 0 ? -1 : Math.max(0, prev.getDuration() - speedTicks));
            st.speedTask = Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.restoreSpeed(p, st, prevRemaining), (long)speedTicks);
         }

         final float startScale = (float)w.d("cyclone-slash-start-scale", (double)12.0F);
         final float minScale = (float)w.d("cyclone-slash-min-scale", (double)3.0F);
         final int shrinkTicks = Math.max(1, w.i("cyclone-slash-shrink-ticks", 30));
         final int totalTicks = Math.max(shrinkTicks, w.i("cyclone-slash-ticks", 50));
         final int displayTicks = Math.max(totalTicks, w.i("cyclone-slash-display-ticks", 34));
         final double spin = w.d("cyclone-slash-spin-degrees", (double)65.0F);
         final double damage = w.d("cyclone-slash-damage", (double)12.0F);
         final int hitEvery = Math.max(1, w.i("cyclone-slash-hit-every-ticks", 10));
         final boolean cutWebs = w.b("cyclone-slash-cut-webs", true);
         final boolean cutPlants = w.b("cyclone-slash-cut-plants", true);
         final boolean model = w.b("cyclone-slash-model", true);
         Location at = p.getLocation();
         at.setPitch(0.0F);
         at.setYaw(0.0F);
         if (model) {
            st.display = Fx.itemDisplay(at, this.effectItem(w, "cyclone-slash", "altarsmp:items/slashing"), startScale, ItemDisplayTransform.NONE, Billboard.FIXED);
            st.display.setPersistent(false);
            p.addPassenger(st.display);
         }

         st.task = (new BukkitRunnable() {
            int ticks = 0;
            float yaw = 0.0F;
            float scale = startScale;

            public void run() {
               boolean displayLost = model && (st.display == null || !st.display.isValid());
               if (p.isOnline() && !p.isDead() && this.ticks <= displayTicks && !displayLost) {
                  World world = p.getWorld();
                  boolean active = this.ticks <= totalTicks;
                  if (active && this.ticks % 2 == 0) {
                     world.playSound(p.getLocation(), Sound.ENTITY_BREEZE_CHARGE, SoundCategory.PLAYERS, 1.0F, (float)(0.8 + ThreadLocalRandom.current().nextDouble() * 0.3));
                  }

                  if (this.ticks <= shrinkTicks) {
                     this.scale -= (startScale - minScale) / (float)shrinkTicks;
                  }

                  this.yaw += (float)spin;
                  if (this.yaw >= 360.0F) {
                     this.yaw -= 360.0F;
                  }

                  if (st.display != null) {
                     float lift = 0.45F + (this.scale - minScale) * 0.5F;
                     st.display.setInterpolationDelay(0);
                     st.display.setInterpolationDuration(1);
                     st.display.setTransformation(new Transformation(new Vector3f(0.0F, lift, 0.0F), (new Quaternionf()).rotateY((float)Math.toRadians((double)this.yaw)), new Vector3f(this.scale, this.scale, this.scale), new Quaternionf()));
                  }

                  Location base = p.getLocation();
                  base.setPitch(0.0F);
                  double radius = (double)this.scale / (double)2.0F + 0.2;
                  Location centre = base.clone().add((double)0.0F, (double)1.25F, (double)0.0F);
                  if (active) {
                     PureBladeAbilities.spiral(world, centre, radius, this.yaw);
                  }

                  if (active && cutWebs && this.ticks % 2 == 0) {
                     PureBladeAbilities.this.cut(p, base, radius, cutPlants);
                  }

                  if (active && this.ticks % hitEvery == 0) {
                     PureBladeAbilities.this.pulse(p, centre, radius, damage);
                  }

                  ++this.ticks;
               } else {
                  PureBladeAbilities.this.stopCyclone(p, true);
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private static void spiral(World world, Location centre, double radius, float yawDeg) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      double base = -Math.toRadians((double)yawDeg);
      int arms = 5;
      int points = 10;
      double sweep = Math.toRadians((double)65.0F);

      for(int arm = 0; arm < 5; ++arm) {
         double armOffset = (double)arm * 1.2566370614359172;

         for(int i = 0; i < 10; ++i) {
            double t = (double)(i + 1) / (double)10.0F;
            double a = base + armOffset + t * sweep;
            Location l = centre.clone().add(Math.cos(a) * radius, (double)0.0F, Math.sin(a) * radius);
            if (i % 2 == 0) {
               Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            } else {
               Fx.spawnParticle((World)world, Particle.CRIT, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }
         }
      }

      for(int i = 0; i < 4; ++i) {
         double a = r.nextDouble() * Math.PI * (double)2.0F;
         double d = radius * (0.35 + r.nextDouble() * (double)0.75F);
         Location l = centre.clone().add(Math.cos(a) * d, -0.8 + r.nextDouble() * (double)0.75F, Math.sin(a) * d);
         Fx.spawnParticle((World)world, Particle.CLOUD, l, 1, 0.08, 0.05, 0.08, 0.02);
      }

   }

   private void pulse(Player p, Location centre, double radius, double damage) {
      double reach = radius + (double)1.0F;

      for(Entity e : p.getWorld().getNearbyEntities(centre, reach, (double)3.0F, reach)) {
         if (Fx.valid(p, e)) {
            double dx = e.getLocation().getX() - centre.getX();
            double dz = e.getLocation().getZ() - centre.getZ();
            if (!(dx * dx + dz * dz > reach * reach)) {
               LivingEntity le = (LivingEntity)e;
               le.setNoDamageTicks(0);
               Fx.pierce(le, damage, p);
            }
         }
      }

   }

   private void cut(Player p, Location base, double radius, boolean plants) {
      World world = p.getWorld();
      int r = (int)Math.ceil(radius);
      int bx = base.getBlockX();
      int by = base.getBlockY();
      int bz = base.getBlockZ();

      for(int x = -r; x <= r; ++x) {
         for(int z = -r; z <= r; ++z) {
            if (!((double)(x * x + z * z) > (radius + (double)0.5F) * (radius + (double)0.5F))) {
               for(int y = 0; y <= 2; ++y) {
                  if (world.isChunkLoaded(bx + x >> 4, bz + z >> 4)) {
                     Block b = world.getBlockAt(bx + x, by + y, bz + z);
                     Material m = b.getType();
                     if (m != Material.AIR && (m == Material.COBWEB || plants && foliage(m))) {
                        BlockBreakEvent ev = new BlockBreakEvent(b, p);
                        Bukkit.getPluginManager().callEvent(ev);
                        if (!ev.isCancelled()) {
                           b.breakNaturally();
                        }
                     }
                  }
               }
            }
         }
      }

   }

   private static boolean foliage(Material m) {
      return m == Material.SHORT_GRASS || m == Material.TALL_GRASS || m == Material.FERN || m == Material.LARGE_FERN || m == Material.DEAD_BUSH || m == Material.VINE || Tag.FLOWERS.isTagged(m);
   }

   private void restoreSpeed(Player p, Cyclone st, int prevRemaining) {
      if (st.speedApplied) {
         st.speedApplied = false;
         if (p.isOnline()) {
            PotionEffect cur = p.getPotionEffect(PotionEffectType.SPEED);
            if (cur != null && cur.getAmplifier() == st.speedAmp) {
               p.removePotionEffect(PotionEffectType.SPEED);
            }

            PotionEffect prev = st.prevSpeed;
            if (prev != null && (prevRemaining > 0 || prevRemaining == -1) && !p.isDead()) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, prevRemaining, prev.getAmplifier(), prev.isAmbient(), prev.hasParticles(), prev.hasIcon()));
            }

         }
      }
   }

   private void stopCyclone(Player p, boolean sound) {
      Cyclone st = (Cyclone)this.cyclones.remove(p.getUniqueId());
      if (st != null) {
         if (st.task != null) {
            st.task.cancel();
         }

         if (st.display != null) {
            p.removePassenger(st.display);
            Fx.remove(st.display);
         }

         if (sound && p.isOnline()) {
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_CHARGE, SoundCategory.PLAYERS, 1.0F, 1.0F);
         }

      }
   }

   public void onMelee(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
      if (!(e.getFinalDamage() <= (double)0.0F)) {
         this.slashEffect(p, victim);
      }
   }

   private void slashEffect(Player p, LivingEntity victim) {
      Weapon w = this.plugin.weapons().get("pure_blade");
      CutlassAbilities.slashSound(p, w == null ? 1.5F : (float)w.d("slash-sound-volume", (double)1.5F));
      World world = p.getWorld();
      Vector dir = p.getLocation().getDirection().normalize();
      Vector side = dir.clone().crossProduct(UP);
      if (side.lengthSquared() < 1.0E-4) {
         side = new Vector(1, 0, 0);
      }

      side.normalize();
      Vector up = side.clone().crossProduct(dir).normalize();
      double tilt = ThreadLocalRandom.current().nextDouble() * Math.PI;
      Vector axis = side.clone().multiply(Math.cos(tilt)).add(up.clone().multiply(Math.sin(tilt)));
      Location centre = victim.getLocation().add((double)0.0F, Math.max(0.8, victim.getHeight() * 0.55), (double)0.0F).subtract(dir.clone().multiply(0.8));
      Particle.DustOptions white = new Particle.DustOptions(org.bukkit.Color.WHITE, 0.9F);
      double half = 1.4;

      for(double t = -1.4; t <= 1.4000009999999998; t += 0.14) {
         double bow = 0.35 * ((double)1.0F - t * t / 1.9599999999999997);
         Location at = centre.clone().add(axis.clone().multiply(t)).add(dir.clone().multiply(bow));
         Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         Fx.spawnParticle((World)world, Particle.DUST, at, 1, 0.02, 0.02, 0.02, (double)0.0F, white);
      }

   }

   public void cleanup(Player p) {
      BukkitTask t = (BukkitTask)this.charging.remove(p.getUniqueId());
      if (t != null) {
         t.cancel();
      }

      this.zoomOut(p);
      Cyclone st = (Cyclone)this.cyclones.get(p.getUniqueId());
      if (st != null) {
         if (st.speedTask != null) {
            st.speedTask.cancel();
         }

         this.restoreSpeed(p, st, 0);
         this.stopCyclone(p, false);
      }

   }

   public void shutdown() {
      for(BukkitTask t : this.charging.values()) {
         t.cancel();
      }

      this.charging.clear();

      for(Player pl : Bukkit.getOnlinePlayers()) {
         this.zoomOut(pl);
      }

      for(Cyclone st : this.cyclones.values()) {
         if (st.task != null) {
            st.task.cancel();
         }

         if (st.speedTask != null) {
            st.speedTask.cancel();
         }
      }

      this.cyclones.clear();
   }

   private static final class Cube {
      Display display;
      final Location loc;
      final Vector vel;
      float size;
      final float shrink;
      final int hold;
      final int life;
      final boolean calm;
      int age;
      float rx;
      float ry;
      float rz;
      final float sx;
      final float sy;
      final float sz;

      Cube(Location loc, Vector vel, float size, float shrink, int hold, int life, boolean calm, boolean straight) {
         this.loc = loc;
         this.vel = vel;
         this.size = size;
         this.shrink = shrink;
         this.hold = hold;
         this.life = life;
         this.calm = calm;
         ThreadLocalRandom r = ThreadLocalRandom.current();
         this.rx = straight ? 0.0F : (float)((r.nextDouble() - (double)0.5F) * 1.2);
         this.ry = straight ? 0.0F : (float)((r.nextDouble() - (double)0.5F) * 1.2);
         this.rz = straight ? 0.0F : (float)((r.nextDouble() - (double)0.5F) * 1.2);
         this.sx = straight ? 0.0F : (float)((r.nextDouble() - (double)0.5F) * 0.06);
         this.sy = straight ? 0.0F : (float)((r.nextDouble() - (double)0.5F) * 0.06);
         this.sz = straight ? 0.0F : (float)((r.nextDouble() - (double)0.5F) * 0.06);
      }
   }

   private final class CubeField {
      final List<Cube> cubes = new ArrayList();
      final ItemStack item;
      final double dustChance;
      final boolean straight;

      CubeField(Weapon w) {
         this.item = PureBladeAbilities.this.effectItem(w, "shade-soul", "altarsmp:items/black_cubes");
         this.dustChance = w.d("shade-soul-dust-chance", 0.12);
         this.straight = true;
      }

      void add(World world, Location at, Vector vel, float size, float shrink, int hold, int life, boolean calm) {
         Cube c = new Cube(at.clone(), vel, size, shrink, hold, life, calm, this.straight);
         c.display = Fx.itemDisplay(at, this.item, size, ItemDisplayTransform.NONE, Billboard.FIXED);
         c.display.setTeleportDuration(3);
         this.cubes.add(c);
      }

      void tick() {
         Iterator<Cube> it = this.cubes.iterator();

         while(it.hasNext()) {
            Cube c = (Cube)it.next();
            ++c.age;
            if (c.age > c.hold) {
               c.size = Math.max(0.01F, c.size - c.shrink);
            }

            if (c.age < c.life && !(c.size <= 0.02F) && c.display != null && c.display.isValid()) {
               c.loc.add(c.vel);
               if (!c.calm && c.age <= c.hold) {
                  c.loc.add((double)0.0F, Math.sin((double)c.age * 0.35) * 0.01, (double)0.0F);
               }

               c.display.teleport(c.loc);
               c.rx += c.sx;
               c.ry += c.sy;
               c.rz += c.sz;
               Quaternionf q = (new Quaternionf()).rotationXYZ(c.rx, c.ry, c.rz);
               Display var5 = c.display;
               if (var5 instanceof ItemDisplay) {
                  ItemDisplay id = (ItemDisplay)var5;
                  Fx.spin(id, q, c.size);
               }

               if (ThreadLocalRandom.current().nextDouble() < (c.age <= c.hold ? this.dustChance : this.dustChance * (double)0.5F)) {
                  Fx.dust(c.loc, 0, 1.6F, 1, 0.3);
               }
            } else {
               Fx.remove(c.display);
               it.remove();
            }
         }

      }

      boolean empty() {
         return this.cubes.isEmpty();
      }

      void clear() {
         for(Cube c : this.cubes) {
            Fx.remove(c.display);
         }

         this.cubes.clear();
      }
   }

   private static final class Cyclone {
      ItemDisplay display;
      BukkitTask task;
      BukkitTask speedTask;
      PotionEffect prevSpeed;
      int speedAmp = -1;
      boolean speedApplied;
   }
}
