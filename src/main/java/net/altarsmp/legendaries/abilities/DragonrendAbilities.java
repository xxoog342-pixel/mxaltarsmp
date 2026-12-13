package net.altarsmp.legendaries.abilities;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class DragonrendAbilities {
   public static final String ID = "dragonrend";
   private static final String CD_SLASH = "dragonrend_slash";
   private static final String CD_VOID = "dragonrend_void";
   private static final Particle.DustOptions DUST_PURPLE = new Particle.DustOptions(Color.fromRGB(160, 0, 255), 1.2F);
   private static final Particle.DustOptions DUST_PINK = new Particle.DustOptions(Color.fromRGB(255, 80, 200), 1.2F);
   private static final Particle.DustOptions DUST_SLASH = new Particle.DustOptions(Color.fromRGB(255, 80, 200), 1.25F);
   private static final Particle.DustOptions DUST_CHARGE = new Particle.DustOptions(Color.fromRGB(170, 0, 255), 2.2F);
   private static final double[] SLASH_ANGLES = new double[]{(double)-28.0F, (double)18.0F, (double)-12.0F, (double)30.0F, (double)6.0F, (double)-22.0F};
   private final AltarSMP plugin;
   private final Map<UUID, SlashSession> slashes = new HashMap();
   private final Map<UUID, VoidSession> voids = new HashMap();
   private final Set<UUID> victimBars = new HashSet();
   private final Map<UUID, Integer> slashCounter = new HashMap();
   private final Map<UUID, Long> lastSlash = new HashMap();
   private final Map<UUID, Integer> rateToken = new HashMap();
   private float voidRate = 14.0F;
   private final Map<UUID, BukkitTask> flashes = new HashMap();
   private final Map<UUID, BukkitTask> bounceTrails = new HashMap();
   private static final Particle.DustOptions DUST_BOUNCE_PURPLE = new Particle.DustOptions(Color.fromRGB(170, 0, 255), 1.3F);
   private static final Particle.DustOptions DUST_BOUNCE_PINK = new Particle.DustOptions(Color.fromRGB(255, 70, 200), 1.3F);
   private static final Particle.DustOptions DUST_TRAIL_MAGENTA = new Particle.DustOptions(Color.fromRGB(215, 0, 180), 1.4F);
   private static final Particle.DustOptions DUST_TRAIL_PURPLE = new Particle.DustOptions(Color.fromRGB(150, 0, 230), 1.1F);
   private double handDegPerTick = (double)4.0F;
   private static boolean rateFailed;
   private static Constructor<?> rateCtor;
   private static Method getHandle;
   private static Method sendMethod;
   private static Field connectionField;

   public DragonrendAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("dragonrend");
   }

   private boolean holding(Player p) {
      Weapon h = this.plugin.weapons().held(p);
      return h != null && "dragonrend".equals(h.id);
   }

   private static void sp(World w, Particle p, Location l, int count, double ox, double oy, double oz, double extra, Object data) {
      Fx.spawnParticle(w, p, l, count, ox, oy, oz, extra, data, true);
   }

   private static double ease(double x) {
      double i = (double)1.0F - Math.max((double)0.0F, Math.min((double)1.0F, x));
      return (double)1.0F - i * i * i;
   }

   private void setRate(Player p, float rate) {
      if (!rateFailed && p != null && p.isOnline()) {
         try {
            if (rateCtor == null) {
               Class<?> pc = Class.forName("net.minecraft.network.protocol.game.ClientboundTickingStatePacket");
               rateCtor = pc.getConstructor(Float.TYPE, Boolean.TYPE);
            }

            if (getHandle == null) {
               getHandle = p.getClass().getMethod("getHandle");
            }

            Object handle = getHandle.invoke(p);
            if (connectionField == null) {
               connectionField = handle.getClass().getField("connection");
            }

            Object conn = connectionField.get(handle);
            Object packet = rateCtor.newInstance(rate, false);
            if (sendMethod == null) {
               for(Method m : conn.getClass().getMethods()) {
                  if (m.getName().equals("send") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(packet)) {
                     sendMethod = m;
                     break;
                  }
               }
            }

            sendMethod.invoke(conn, packet);
         } catch (Throwable t) {
            rateFailed = true;
            this.plugin.getLogger().warning("Dragonrend: could not change a player's client tick rate (" + String.valueOf(t) + "). The slow-motion effect is disabled.");
         }

      }
   }

   private void restoreRate(Player p) {
      if (p != null) {
         this.setRate(p, this.victimBars.contains(p.getUniqueId()) ? this.voidRate : 20.0F);
      }
   }

   private void slowFor(Player p, float rate, int ticks) {
      UUID id = p.getUniqueId();
      int token = (Integer)this.rateToken.merge(id, 1, Integer::sum);
      this.setRate(p, rate);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         Integer cur = (Integer)this.rateToken.get(id);
         if (cur != null && cur == token) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null) {
               this.restoreRate(pl);
            }
         }

      }, (long)Math.max(1, ticks));
   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.infiniteVoid(p, w);
      } else {
         this.hypersonicSlash(p, w);
      }

   }

   public void onMelee(Player p, LivingEntity victim, Weapon w, EntityDamageByEntityEvent e) {
      SlashSession s = (SlashSession)this.slashes.get(p.getUniqueId());
      boolean window = s != null && s.windowOpen && !s.busy && this.charged(p, w);
      if (!window) {
         if (w.b("visual-slash", true)) {
            this.visualSlash(p, w);
         }

      } else {
         long now = System.currentTimeMillis();
         Long last = (Long)this.lastSlash.get(p.getUniqueId());
         e.setCancelled(true);
         if (last == null || now - last >= 250L) {
            this.executeSlash(p, w, s, victim);
         }

      }
   }

   public void onLeftClick(Player p, Weapon w) {
      SlashSession s = (SlashSession)this.slashes.get(p.getUniqueId());
      if (s != null && s.windowOpen && !s.busy) {
         long now = System.currentTimeMillis();
         Long last = (Long)this.lastSlash.get(p.getUniqueId());
         if (last == null || now - last >= 250L) {
            if (this.charged(p, w)) {
               LivingEntity target = this.findTarget(p, w.d("hypersonic-slash-range", (double)16.0F), w.d("hypersonic-slash-cone", 0.7));
               if (target != null) {
                  this.executeSlash(p, w, s, target);
               }

            }
         }
      }
   }

   private boolean charged(Player p, Weapon w) {
      return p.getAttackCooldown() >= (float)w.d("hypersonic-slash-min-charge", (double)0.5F);
   }

   private void hypersonicSlash(Player p, Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.slashes.containsKey(id)) {
         if (this.plugin.cooldowns().ready(p, "dragonrend_slash")) {
            final SlashSession s = new SlashSession();
            s.windowTicks = Math.max(1, w.i("hypersonic-slash-window-ticks", 200));
            this.slashes.put(id, s);
            final int chargeTicks = Math.max(1, w.i("hypersonic-slash-delay-ticks", 50));
            this.slowFor(p, (float)w.d("hypersonic-slash-tick-rate", (double)5.0F), chargeTicks);
            p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, SoundCategory.PLAYERS, 0.7F, 1.6F);
            s.charge = (new BukkitRunnable() {
               int n = 0;

               public void run() {
                  Player pl = Bukkit.getPlayer(id);
                  if (pl != null && DragonrendAbilities.this.slashes.get(id) == s) {
                     DragonrendAbilities.this.activationParticles(pl);
                     this.n += 2;
                     if (this.n >= chargeTicks) {
                        this.cancel();
                     }

                  } else {
                     this.cancel();
                  }
               }
            }).runTaskTimer(this.plugin, 0L, 2L);
            s.delay = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               Player pl = Bukkit.getPlayer(id);
               if (pl != null && this.slashes.get(id) == s) {
                  if (!this.holding(pl)) {
                     this.endSlash(pl, true);
                  } else {
                     this.startWindow(pl, w, s);
                  }
               }
            }, (long)chargeTicks);
         }
      }
   }

   private void startWindow(Player p, Weapon w, final SlashSession s) {
      final UUID id = p.getUniqueId();
      if (s.window != null) {
         s.window.cancel();
      }

      if (s.bar != null) {
         p.hideBossBar(s.bar);
      }

      s.total = Math.max(1, s.windowTicks);
      s.age = 0;
      s.windowOpen = true;
      s.bar = BossBar.bossBar(windowTitle(w, s.slashes), 1.0F, net.kyori.adventure.bossbar.BossBar.Color.GREEN, Overlay.PROGRESS);
      p.showBossBar(s.bar);
      s.window = (new BukkitRunnable() {
         public void run() {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && DragonrendAbilities.this.slashes.get(id) == s) {
               if (DragonrendAbilities.this.holding(pl) && ++s.age < s.total) {
                  s.bar.progress(Math.max(0.0F, Math.min(1.0F, 1.0F - (float)s.age / (float)s.total)));
               } else {
                  this.cancel();
                  DragonrendAbilities.this.endSlash(pl, true);
               }
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 1L, 1L);
   }

   private void endSlash(Player p, boolean startCooldown) {
      SlashSession s = (SlashSession)this.slashes.remove(p.getUniqueId());
      if (s != null) {
         if (s.charge != null) {
            s.charge.cancel();
         }

         if (s.delay != null) {
            s.delay.cancel();
         }

         if (s.window != null) {
            s.window.cancel();
         }

         if (s.slow != null) {
            s.slow.cancel();
         }

         if (s.bar != null) {
            p.hideBossBar(s.bar);
         }

         s.windowOpen = false;
         if (s.busy) {
            s.busy = false;
            this.restoreRate(p);
         }

         if (startCooldown) {
            Weapon w = this.weapon();
            int ticks = w == null ? 800 : w.ticks("hypersonic-slash-cooldown-seconds", (double)40.0F);
            this.plugin.cooldowns().start(p, "dragonrend_slash", "&e&lHypersonic Slash", net.kyori.adventure.bossbar.BossBar.Color.YELLOW, ticks);
         }

      }
   }

   private void executeSlash(Player p, Weapon w, SlashSession s, LivingEntity target) {
      if (!s.busy) {
         UUID id = p.getUniqueId();
         this.lastSlash.put(id, System.currentTimeMillis());
         BukkitTask oldTrail = (BukkitTask)this.bounceTrails.remove(id);
         if (oldTrail != null) {
            oldTrail.cancel();
         }

         p.resetCooldown();
         s.busy = true;
         s.windowOpen = false;
         if (s.window != null) {
            s.window.cancel();
            s.window = null;
         }

         if (s.bar != null) {
            p.hideBossBar(s.bar);
            s.bar = null;
         }

         Location hitCenter = target.getLocation().add((double)0.0F, target.getHeight() * (double)0.5F, (double)0.0F);
         Location dest = this.inFrontOf(p, w, target);
         p.teleport(dest);
         Vector away = p.getLocation().toVector().subtract(target.getLocation().toVector()).setY((double)0.0F);
         if (away.lengthSquared() < 1.0E-6) {
            away = target.getLocation().getDirection().setY((double)0.0F).multiply((double)-1.0F);
         }

         if (away.lengthSquared() < 1.0E-6) {
            away = new Vector(0, 0, -1);
         }

         Vector bounceDir = away.normalize();
         target.setNoDamageTicks(0);
         Fx.pierce(target, w.d("hypersonic-slash-damage", 24.8), p);
         target.setNoDamageTicks(0);
         ++s.slashes;
         this.slashParticles(p, w, p.getLocation().add((double)0.0F, (double)1.25F, (double)0.0F));
         Fx.sound(p.getLocation(), "minecraft:sword.slash", (float)w.d("hypersonic-slash-volume", (double)2.0F), (float)w.d("hypersonic-slash-pitch", (double)1.0F));
         this.redFlash(p, Math.max(1, w.i("hypersonic-slash-overlay-ticks", 20)), (double)0.5F);
         int slowTicks = Math.max(1, w.i("hypersonic-slash-hit-slow-ticks", 4));
         this.slowFor(p, (float)w.d("hypersonic-slash-hit-tick-rate", (double)8.0F), slowTicks);
         if (slowTicks > 1) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               Player pl = Bukkit.getPlayer(id);
               if (pl != null && this.slashes.get(id) == s && s.slow != null) {
                  this.rateToken.merge(id, 1, Integer::sum);
                  this.restoreRate(pl);
               }
            }, (long)(slowTicks - 1));
         }

         s.slow = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && this.slashes.get(id) == s) {
               this.bounce(pl, w, s, bounceDir, hitCenter, target);
            }
         }, (long)slowTicks);
      }
   }

   private void bounce(Player p, Weapon w, SlashSession s, Vector dir, Location hitCenter, LivingEntity target) {
      s.slow = null;
      this.rateToken.merge(p.getUniqueId(), 1, Integer::sum);
      this.restoreRate(p);
      double strength = w.d("hypersonic-slash-bounce-strength", 0.85);
      double up = w.d("hypersonic-slash-bounce-up", 0.45);
      p.setVelocity(dir.clone().multiply(strength).setY(up));
      p.setFallDistance(0.0F);
      this.bounceParticles(p, w, hitCenter);
      Fx.sound(p.getLocation(), "minecraft:entity.player.attack.knockback", 1.0F, 1.2F);
      Fx.sound(p.getLocation(), "minecraft:entity.firework_rocket.blast", 0.6F, 1.6F);
      this.bounceTrail(p);
      this.slowTarget(w, target);
      s.busy = false;
      s.windowTicks = Math.max(Math.max(1, w.i("hypersonic-slash-min-window-ticks", 5)), s.windowTicks / 2);
      if (this.holding(p)) {
         this.startWindow(p, w, s);
      } else {
         this.endSlash(p, true);
      }

   }

   private void bounceTrail(Player p) {
      final UUID id = p.getUniqueId();
      BukkitTask old = (BukkitTask)this.bounceTrails.remove(id);
      if (old != null) {
         old.cancel();
      }

      final Location startLoc = p.getLocation().add((double)0.0F, 0.1, (double)0.0F);
      this.bounceTrails.put(id, (new BukkitRunnable() {
         int t;
         boolean airborne;
         Location last = startLoc;

         public void run() {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline() && !pl.isDead() && this.t++ <= 80) {
               boolean ground = pl.isOnGround();
               if (!ground) {
                  this.airborne = true;
               } else if (this.airborne || this.t > 4) {
                  this.stop();
                  return;
               }

               Location now = pl.getLocation().add((double)0.0F, 0.1, (double)0.0F);
               Vector seg = now.toVector().subtract(this.last.toVector());
               double len = seg.length();
               int steps = Math.max(1, (int)Math.ceil(len / 0.3));

               for(int i = 1; i <= steps; ++i) {
                  Location at = this.last.clone().add(seg.clone().multiply((double)i / (double)steps));
                  DragonrendAbilities.sp(pl.getWorld(), Particle.DUST, at, 6, 0.1, 0.06, 0.1, (double)0.0F, DragonrendAbilities.DUST_TRAIL_MAGENTA);
                  DragonrendAbilities.sp(pl.getWorld(), Particle.DUST, at, 2, 0.2, 0.1, 0.2, (double)0.0F, DragonrendAbilities.DUST_TRAIL_PURPLE);
               }

               this.last = now;
            } else {
               this.stop();
            }
         }

         private void stop() {
            DragonrendAbilities.this.bounceTrails.remove(id);
            this.cancel();
         }
      }).runTaskTimer(this.plugin, 0L, 1L));
   }

   private void slowTarget(Weapon w, LivingEntity target) {
      if (target != null && !target.isDead() && target.isValid()) {
         int ticks = Math.max(1, w.i("hypersonic-slash-target-slow-ticks", 30));
         int amp = Math.max(0, w.i("hypersonic-slash-target-slow-amplifier", 2));
         target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amp, false, true, true));
         if (target instanceof Player) {
            Player tp = (Player)target;
            this.slowFor(tp, (float)w.d("hypersonic-slash-target-tick-rate", (double)8.0F), ticks);
         }

      }
   }

   private void bounceParticles(Player p, Weapon w, Location center) {
      World world = center.getWorld();
      if (world != null) {
         int n = Math.max(4, w.i("hypersonic-slash-bounce-particles", 28));
         sp(world, Particle.DUST, center, n, 0.55, 0.6, 0.55, (double)0.0F, DUST_BOUNCE_PURPLE);
         sp(world, Particle.DUST, center, n, 0.55, 0.6, 0.55, (double)0.0F, DUST_BOUNCE_PINK);
         Location mid = p.getLocation().add((double)0.0F, p.getHeight() * (double)0.5F, (double)0.0F);
         sp(world, Particle.DUST, mid, n / 2, 0.35, (double)0.5F, 0.35, (double)0.0F, DUST_BOUNCE_PURPLE);
         sp(world, Particle.DUST, mid, n / 2, 0.35, (double)0.5F, 0.35, (double)0.0F, DUST_BOUNCE_PINK);
         sp(world, Particle.ELECTRIC_SPARK, center, 18, 0.45, 0.55, 0.45, 0.12, (Object)null);
      }
   }

   private void redFlash(Player p, final int ticks, final double peak) {
      final UUID id = p.getUniqueId();
      BukkitTask old = (BukkitTask)this.flashes.remove(id);
      if (old != null) {
         old.cancel();
      } else if (p.getWorldBorder() != null) {
         return;
      }

      final WorldBorder border = Bukkit.createWorldBorder();
      border.setSize((double)2000.0F);
      border.setWarningTime(15);
      border.setDamageAmount((double)0.0F);
      border.setDamageBuffer((double)1000.0F);
      this.flashes.put(id, (new BukkitRunnable() {
         int age = 0;

         public void run() {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline() && this.age < ticks) {
               double fade = (double)1.0F - (double)this.age / (double)ticks;
               double intensity = Math.min(0.95, Math.max((double)0.0F, peak * fade));
               border.setCenter(pl.getLocation());
               border.setWarningDistance((int)((double)1000.0F / ((double)1.0F - intensity)));
               pl.setWorldBorder(border);
               ++this.age;
            } else {
               this.cancel();
               DragonrendAbilities.this.flashes.remove(id);
               if (pl != null && pl.isOnline()) {
                  pl.setWorldBorder((WorldBorder)null);
               }

            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L));
   }

   private void clearFlash(Player p) {
      BukkitTask t = (BukkitTask)this.flashes.remove(p.getUniqueId());
      if (t != null) {
         t.cancel();
         if (p.isOnline()) {
            p.setWorldBorder((WorldBorder)null);
         }
      }

   }

   private static Component windowTitle(Weapon w, int count) {
      String base = "&a&l\ud83d\udde1 Hypersonic Slash";
      if (count > 0) {
         base = base + " &2&lx%d".replace("%d", Integer.toString(count));
      }

      return Text.parse(base);
   }

   private Location inFrontOf(Player p, Weapon w, LivingEntity target) {
      Location tl = target.getLocation();
      Vector dir = tl.getDirection().setY((double)0.0F);
      if (dir.lengthSquared() < 1.0E-6) {
         dir = new Vector(0, 0, 1);
      }

      dir.normalize();
      double dist = w.d("hypersonic-slash-front-distance", 1.2);
      Location dest = tl.clone();

      for(double d : new double[]{dist, dist * 0.6, (double)0.0F}) {
         Location c = tl.clone().add(dir.clone().multiply(d));
         if (c.getBlock().isPassable() && c.clone().add((double)0.0F, (double)1.0F, (double)0.0F).getBlock().isPassable()) {
            dest = c;
            break;
         }
      }

      dest.setYaw(tl.getYaw() + 180.0F);
      Vector aim = tl.clone().add((double)0.0F, target.getHeight() * (double)0.5F, (double)0.0F).toVector().subtract(dest.clone().add((double)0.0F, p.getEyeHeight(), (double)0.0F).toVector());
      double flat = Math.sqrt(aim.getX() * aim.getX() + aim.getZ() * aim.getZ());
      dest.setPitch(flat < 1.0E-4 && Math.abs(aim.getY()) < 1.0E-4 ? 0.0F : (float)Math.toDegrees(-Math.atan2(aim.getY(), flat)));
      return dest;
   }

   private LivingEntity findTarget(Player p, double range, double cone) {
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection().normalize();
      LivingEntity best = null;
      double bestDot = cone;

      for(Entity e : p.getWorld().getNearbyEntities(eye, range, range, range)) {
         if (Fx.valid(p, e)) {
            LivingEntity le = (LivingEntity)e;
            Vector to = le.getLocation().add((double)0.0F, le.getHeight() * (double)0.5F, (double)0.0F).toVector().subtract(eye.toVector());
            double dist = to.length();
            if (!(dist > range) && !(dist < 1.0E-4)) {
               double dot = to.multiply((double)1.0F / dist).dot(dir);
               if (dot > bestDot) {
                  bestDot = dot;
                  best = le;
               }
            }
         }
      }

      return best;
   }

   private void visualSlash(Player p, Weapon w) {
      this.slashParticles(p, w, p.getLocation().add((double)0.0F, (double)1.25F, (double)0.0F));
      Fx.sound(p.getLocation(), "minecraft:sword.slash", (float)w.d("visual-slash-volume", 0.7), (float)w.d("visual-slash-pitch", (double)1.0F));
   }

   private void slashParticles(Player p, Weapon w, Location center) {
      World world = center.getWorld();
      if (world != null) {
         Vector fwd = p.getLocation().getDirection().setY((double)0.0F);
         if (fwd.lengthSquared() < 1.0E-4) {
            fwd = new Vector(0, 0, 1);
         }

         fwd.normalize();
         Vector right = (new Vector(-fwd.getZ(), (double)0.0F, fwd.getX())).normalize();
         Vector up = new Vector((double)0.0F, (double)1.0F, (double)0.0F);
         int n = (Integer)this.slashCounter.merge(p.getUniqueId(), 1, Integer::sum);
         double th = Math.toRadians(SLASH_ANGLES[n % SLASH_ANGLES.length]);
         double cos = Math.cos(th);
         double sin = Math.sin(th);
         Vector axis;
         Vector perp;
         if (w.b("slash-vertical", true)) {
            axis = up.clone().multiply(cos).add(right.clone().multiply(sin)).normalize();
            perp = right.clone().multiply(cos).subtract(up.clone().multiply(sin)).normalize();
         } else {
            axis = right.clone().multiply(cos).add(up.clone().multiply(sin)).normalize();
            perp = up.clone().multiply(cos).subtract(right.clone().multiply(sin)).normalize();
         }

         Location origin = center.clone().add(fwd.clone().multiply(w.d("slash-forward-offset", 1.05)));
         int points = Math.max(2, w.i("slash-particle-points", 14));
         double length = w.d("slash-length", 3.6);
         int sparkEvery = Math.max(1, w.i("slash-spark-every", 1));

         for(int i = 0; i < points; ++i) {
            double t = (double)i / (double)(points - 1);
            double s = -length / (double)2.0F + t * length;
            double bow = Math.sin(t * Math.PI);
            double curve = bow * 0.12 - 0.03;
            double push = bow * 0.62;
            Location l = origin.clone().add(axis.clone().multiply(s)).add(perp.clone().multiply(curve)).add(fwd.clone().multiply(push));
            sp(world, Particle.DUST, l, 1, 0.012, 0.012, 0.012, (double)0.0F, DUST_SLASH);
            if (i % sparkEvery == 0) {
               sp(world, Particle.ELECTRIC_SPARK, l, 1, 0.018, 0.018, 0.018, 0.012, (Object)null);
            }
         }

      }
   }

   private void activationParticles(Player p) {
      World world = p.getWorld();
      ThreadLocalRandom r = ThreadLocalRandom.current();
      Location c = p.getLocation().add((double)0.0F, p.getHeight() * (double)0.5F, (double)0.0F);
      int bursts = 1 + r.nextInt(2);

      for(int i = 0; i < bursts; ++i) {
         Location l = c.clone().add(r.nextDouble(-1.3, 1.3), r.nextDouble(-0.9, (double)1.0F), r.nextDouble(-1.3, 1.3));
         sp(world, Particle.DUST, l, 1, 0.05, 0.05, 0.05, (double)0.0F, DUST_CHARGE);
      }

      if (r.nextInt(3) == 0) {
         Location l = c.clone().add(r.nextDouble((double)-1.0F, (double)1.0F), r.nextDouble(-0.6, 0.9), r.nextDouble((double)-1.0F, (double)1.0F));
         sp(world, Particle.DUST, l, 4, 0.18, 0.18, 0.18, (double)0.0F, DUST_CHARGE);
      }

   }

   private void infiniteVoid(Player p, final Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.voids.containsKey(id)) {
         if (this.plugin.cooldowns().ready(p, "dragonrend_void")) {
            this.plugin.cooldowns().start(p, "dragonrend_void", "&e&lInfinite Void", net.kyori.adventure.bossbar.BossBar.Color.YELLOW, w.ticks("infinite-void-cooldown-seconds", (double)60.0F));
            final VoidSession v = new VoidSession();
            v.owner = id;
            v.center = p.getLocation().clone();
            v.center.setYaw(0.0F);
            v.center.setPitch(0.0F);
            v.radius = w.d("infinite-void-radius", (double)6.0F);
            v.duration = Math.max(1, w.ticks("infinite-void-duration-seconds", (double)10.0F));
            v.spawnTicks = Math.max(1, w.i("infinite-void-spawn-scale-ticks", 20));
            v.scale = (float)w.d("infinite-void-display-scale", (double)5.5F);
            v.faceLift = 0.0F;
            v.handLift = (float)w.d("infinite-void-hand-lift", 0.3);
            v.handScale = (float)w.d("infinite-void-hand-scale", 0.4);
            this.voidRate = (float)w.d("infinite-void-tick-rate", (double)12.0F);
            this.handDegPerTick = (double)4.0F;
            this.voids.put(id, v);
            Fx.sound(v.center, "minecraft:dragonrend.use", 1.2F, 1.0F);
            Location dl = v.center.clone().add((double)0.0F, w.d("infinite-void-display-y-offset", (double)0.25F), (double)0.0F);
            v.face = this.spawnDisplay(dl, w.str("infinite-void-clock-model", "altarsmp:items/clock"), w);
            v.hand = this.spawnDisplay(dl, w.str("infinite-void-hand-model", "altarsmp:items/ticks"), w);
            this.applyTransforms(v, 0.0F, 0.0F);
            this.endRodBurst(v.center, w);
            v.task = (new BukkitRunnable() {
               public void run() {
                  Player owner = Bukkit.getPlayer(id);
                  if (owner != null && owner.isOnline()) {
                     ++v.ticks;
                     if (v.ticks >= v.duration) {
                        DragonrendAbilities.this.endVoid(v, true);
                     } else {
                        DragonrendAbilities.this.voidTick(v, owner, w);
                     }
                  } else {
                     DragonrendAbilities.this.endVoid(v, false);
                  }
               }
            }).runTaskTimer(this.plugin, 1L, 1L);
         }
      }
   }

   private ItemDisplay spawnDisplay(Location l, String model, Weapon w) {
      ItemDisplay d = Fx.itemDisplay(l, Fx.modelItem(Material.PAPER, model), 0.0F, ItemDisplayTransform.NONE, Billboard.FIXED);
      d.setBrightness(new Display.Brightness(15, 15));
      d.setViewRange(3.0F);
      d.setShadowRadius(0.0F);
      d.setGlowing(true);
      d.setGlowColorOverride(Color.fromRGB(clamp(w.i("infinite-void-glow-red", 190)), clamp(w.i("infinite-void-glow-green", 15)), clamp(w.i("infinite-void-glow-blue", 135))));
      return d;
   }

   private static int clamp(int v) {
      return Math.max(0, Math.min(255, v));
   }

   private void applyTransforms(VoidSession v, float factor, float handAngleRad) {
      float s = v.scale * factor;
      if (v.face != null && v.face.isValid()) {
         v.face.setInterpolationDelay(0);
         v.face.setInterpolationDuration(1);
         v.face.setTransformation(new Transformation(new Vector3f(0.0F, v.faceLift, 0.0F), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf()));
      }

      if (v.hand != null && v.hand.isValid()) {
         v.hand.setInterpolationDelay(0);
         v.hand.setInterpolationDuration(1);
         v.hand.setTransformation(new Transformation(new Vector3f(0.0F, v.handLift, 0.0F), (new Quaternionf()).rotateY(handAngleRad), new Vector3f(s * v.handScale, s * v.handScale, s * v.handScale), new Quaternionf()));
      }

   }

   private void voidTick(VoidSession v, Player owner, Weapon w) {
      int t = v.ticks;
      World world = v.center.getWorld();
      if (world != null) {
         float factor = (float)ease((double)t / (double)v.spawnTicks);
         float angle = (float)Math.toRadians((double)Math.max(0, t - v.spawnTicks) * this.handDegPerTick);
         this.applyTransforms(v, factor, angle);
         if (t % 50 == 1) {
            Fx.sound(v.center, "minecraft:dragonrend.tick", 1.2F, 0.8F);
         }

         int slowAmp = Math.max(0, w.i("infinite-void-slowness-amplifier", 4));
         int fatigueAmp = Math.max(0, w.i("infinite-void-mining-fatigue-amplifier", 3));
         Set<UUID> inside = new HashSet();

         for(Player o : world.getNearbyPlayers(v.center, v.radius, v.radius, v.radius)) {
            if (!o.getUniqueId().equals(v.owner) && !o.isDead() && o.getGameMode() != GameMode.SPECTATOR) {
               double dx = o.getLocation().getX() - v.center.getX();
               double dz = o.getLocation().getZ() - v.center.getZ();
               if (!(dx * dx + dz * dz > v.radius * v.radius)) {
                  inside.add(o.getUniqueId());
                  o.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, slowAmp, true, false, false));
                  o.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 30, fatigueAmp, true, false, false));
                  if (v.victims.add(o.getUniqueId())) {
                     this.victimBars.add(o.getUniqueId());
                     this.setRate(o, this.voidRate);
                  } else if (t % 40 == 0) {
                     this.setRate(o, this.voidRate);
                  }
               }
            }
         }

         for(UUID vid : new ArrayList(v.victims)) {
            if (!inside.contains(vid)) {
               this.releaseVictim(vid, v);
            }
         }

      }
   }

   private void releaseVictim(UUID id, VoidSession from) {
      from.victims.remove(id);

      for(VoidSession other : this.voids.values()) {
         if (other != from && other.victims.contains(id)) {
            return;
         }
      }

      this.victimBars.remove(id);
      Player o = Bukkit.getPlayer(id);
      if (o != null) {
         this.setRate(o, 20.0F);
      }

   }

   private void endRodBurst(Location c, Weapon w) {
      int points = Math.max(8, 72);
      double speed = 0.42;
      double ySpeed = 0.075;

      for(int pulse = 0; pulse < 3; ++pulse) {
         Runnable ring = () -> {
            World world = c.getWorld();
            if (world != null) {
               Location o = c.clone().add((double)0.0F, 0.18, (double)0.0F);

               for(int i = 0; i < points; ++i) {
                  double a = (Math.PI * 2D) * (double)i / (double)points;
                  sp(world, Particle.END_ROD, o, 0, Math.cos(a) * 0.42, 0.075, Math.sin(a) * 0.42, (double)1.0F, (Object)null);
               }

            }
         };
         if (pulse == 0) {
            ring.run();
         } else {
            Bukkit.getScheduler().runTaskLater(this.plugin, ring, (long)pulse * 2L);
         }
      }

   }

   private void finishBurst(Location c, Weapon w) {
      World world = c.getWorld();
      if (world != null) {
         int points = Math.max(20, 42);
         double speed = Math.max(0.04, 0.2);
         double ySpeed = 0.22;
         Location o = c.clone().add((double)0.0F, 0.45, (double)0.0F);

         for(int i = 0; i < points; ++i) {
            double a = (Math.PI * 2D) * (double)i / (double)points;
            sp(world, Particle.END_ROD, o, 0, Math.cos(a) * speed, ySpeed, Math.sin(a) * speed, (double)1.0F, (Object)null);
         }

         sp(world, Particle.END_ROD, c.clone().add((double)0.0F, (double)0.25F, (double)0.0F), 18, 0.22, 0.45, 0.22, 0.04, (Object)null);
      }
   }

   private void endVoid(VoidSession v, boolean natural) {
      if (this.voids.remove(v.owner) != null) {
         if (v.task != null) {
            v.task.cancel();
         }

         for(UUID vid : new ArrayList(v.victims)) {
            this.releaseVictim(vid, v);
         }

         ItemDisplay face = v.face;
         ItemDisplay hand = v.hand;
         if (natural) {
            Weapon w = this.weapon();
            if (w != null) {
               this.finishBurst(v.center, w);
            }

            Fx.sound(v.center, "minecraft:dragonrend.use", 1.5F, 1.0F);

            for(ItemDisplay d : new ItemDisplay[]{face, hand}) {
               if (d != null && d.isValid()) {
                  Transformation tr = d.getTransformation();
                  d.setInterpolationDelay(0);
                  d.setInterpolationDuration(8);
                  d.setTransformation(new Transformation(tr.getTranslation(), tr.getLeftRotation(), new Vector3f(0.0F, 0.0F, 0.0F), tr.getRightRotation()));
               }
            }

            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               Fx.remove(face);
               Fx.remove(hand);
            }, 10L);
         } else {
            Fx.remove(face);
            Fx.remove(hand);
         }

      }
   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      this.endSlash(p, false);
      this.clearFlash(p);
      VoidSession own = (VoidSession)this.voids.get(id);
      if (own != null) {
         this.endVoid(own, false);
      }

      for(VoidSession v : new ArrayList(this.voids.values())) {
         if (v.victims.contains(id)) {
            this.releaseVictim(id, v);
         }
      }

      this.victimBars.remove(id);
      this.rateToken.remove(id);
      this.slashCounter.remove(id);
      this.lastSlash.remove(id);
      if (!p.isDead() && p.isOnline()) {
         this.setRate(p, 20.0F);
      }

   }

   public void shutdown() {
      for(VoidSession v : new ArrayList(this.voids.values())) {
         this.endVoid(v, false);
      }

      for(UUID id : new ArrayList(this.slashes.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.endSlash(p, false);
            this.setRate(p, 20.0F);
         }
      }

      for(UUID id : new ArrayList(this.flashes.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.clearFlash(p);
         }
      }

      for(UUID id : new ArrayList(this.victimBars)) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.setRate(p, 20.0F);
         }
      }

      this.victimBars.clear();
      this.slashes.clear();
      this.voids.clear();
   }

   private static final class SlashSession {
      int windowTicks;
      int total;
      int age;
      int slashes;
      boolean windowOpen;
      boolean busy;
      BossBar bar;
      BukkitTask charge;
      BukkitTask delay;
      BukkitTask window;
      BukkitTask slow;
   }

   private static final class VoidSession {
      UUID owner;
      Location center;
      ItemDisplay face;
      ItemDisplay hand;
      double radius;
      float scale;
      float handScale = 1.0F;
      int duration;
      int spawnTicks;
      int ticks;
      float faceLift;
      float handLift;
      BukkitTask task;
      final Set<UUID> victims = new HashSet();
   }
}
