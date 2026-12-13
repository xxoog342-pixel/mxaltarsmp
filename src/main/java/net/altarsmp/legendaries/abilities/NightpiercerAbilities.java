package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class NightpiercerAbilities {
   private static final String ID = "nightpiercer";
   private static final int CRIMSON = 9112084;
   private static final int BLACK = 328965;
   private final AltarSMP plugin;
   private final NamespacedKey gainKey;
   private final NamespacedKey lossKey;
   private final Map<UUID, Long> armed = new HashMap();
   private final Map<UUID, Form> forms = new HashMap();
   private final Map<String, Mod> mods = new HashMap();
   private final Set<UUID> regenApplied = new HashSet();
   private final Set<UUID> allBats = new HashSet();
   private BukkitTask ticker;
   private BukkitTask particleTicker;
   private static final double LINE_STEP = (double)0.25F;

   public NightpiercerAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.gainKey = new NamespacedKey(plugin, "nightpiercer_bite_gain");
      this.lossKey = new NamespacedKey(plugin, "nightpiercer_bite_loss");
   }

   public void start() {
      this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickPassive, 5L, 4L);
      this.particleTicker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickPassiveParticles, 5L, 2L);
   }

   public void shutdown() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      if (this.particleTicker != null) {
         this.particleTicker.cancel();
      }

      for(UUID id : new ArrayList(this.forms.keySet())) {
         Player p = Bukkit.getPlayer(id);
         this.endForm(id, p, false);
      }

      this.forms.clear();

      for(Mod m : new ArrayList(this.mods.values())) {
         if (m.task != null) {
            m.task.cancel();
         }

         m.undo.run();
      }

      this.mods.clear();
      this.armed.clear();
   }

   public void cleanup(Player p) {
      this.endForm(p.getUniqueId(), p, false);
      this.armed.remove(p.getUniqueId());
      this.regenApplied.remove(p.getUniqueId());
   }

   public boolean isTransformed(Player p) {
      return this.forms.containsKey(p.getUniqueId());
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("nightpiercer");
   }

   private boolean holding(Player p) {
      Weapon w = this.plugin.weapons().held(p);
      return w != null && w.id.equals("nightpiercer");
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.isTransformed(p)) {
         if (p.isSneaking()) {
            this.transform(p, w);
         } else {
            this.arm(p, w);
         }

      }
   }

   public void onLeftClick(Player p, Weapon w) {
      if (this.isArmed(p)) {
         this.bite(p, w, (LivingEntity)null);
      }

   }

   public void onMelee(Player p, LivingEntity victim, Weapon w) {
      this.diveTrail(p);
      if (this.isArmed(p)) {
         this.bite(p, w, victim);
      }

   }

   private void diveTrail(Player p) {
      if (p.isSneaking() && !(p.getVelocity().getY() >= (double)0.0F)) {
         Location feet = p.getLocation();
         Vector dir = feet.getDirection().normalize();
         Vector right = new Vector(-dir.getZ(), (double)0.0F, dir.getX());
         if (right.lengthSquared() < 1.0E-6) {
            right = new Vector(1, 0, 0);
         }

         right.normalize();
         Location from = feet.clone().add((double)0.0F, (double)1.25F, (double)0.0F).add(right.multiply(0.3));
         Location to = feet.clone().add(dir.clone().multiply(5)).add((double)0.0F, (double)1.25F, (double)0.0F);
         ItemStack blood = new ItemStack(Material.REDSTONE_BLOCK);
         World world = feet.getWorld();
         Fx.line(from, to, (double)0.25F, (at) -> Fx.spawnParticle((World)world, Particle.ITEM, at, 3, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, blood));
      }
   }

   private boolean isArmed(Player p) {
      Long until = (Long)this.armed.get(p.getUniqueId());
      if (until == null) {
         return false;
      } else if (System.currentTimeMillis() > until) {
         this.armed.remove(p.getUniqueId());
         return false;
      } else {
         return true;
      }
   }

   private void arm(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "nightpiercer_bite") && !this.isArmed(p)) {
         if (!w.b("bite-requires-swing", true)) {
            p.swingMainHand();
            this.bite(p, w, (LivingEntity)null);
         } else {
            this.armed.put(p.getUniqueId(), System.currentTimeMillis() + (long)(w.d("bite-arm-seconds", (double)10.0F) * (double)1000.0F));
            Fx.sound(p, "entity.phantom.ambient", 1.0F, 1.0F);
         }
      }
   }

   private void bite(Player p, Weapon w, LivingEntity direct) {
      this.armed.remove(p.getUniqueId());
      if (this.plugin.cooldowns().ready(p, "nightpiercer_bite")) {
         this.plugin.cooldowns().start(p, "nightpiercer_bite", "&c&lCrimson Bite", Color.RED, w.ticks("bite-cooldown-seconds", (double)60.0F));
         Location eye = p.getEyeLocation();
         Vector dir = eye.getDirection().normalize();
         double range = w.d("bite-range", (double)2.5F);
         double cone = w.d("bite-cone-radians", 0.8);
         Set<LivingEntity> targets = new LinkedHashSet();
         if (direct != null && Fx.valid(p, direct)) {
            targets.add(direct);
         }

         for(Entity e : p.getNearbyEntities(range, range, range)) {
            if (Fx.valid(p, e) && !this.allBats.contains(e.getUniqueId())) {
               LivingEntity le = (LivingEntity)e;
               Vector to = le.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F).toVector().subtract(eye.toVector());
               if (to.lengthSquared() < 1.0E-6 || (double)to.angle(dir) < cone) {
                  targets.add(le);
               }
            }
         }

         double damage = w.d("bite-damage", (double)12.0F);
         double loss = w.d("bite-heart-loss", (double)4.0F);
         double gain = w.d("bite-heart-gain", (double)4.0F);
         int ticks = w.ticks("bite-duration-seconds", (double)10.0F);
         boolean stole = false;

         for(LivingEntity le : targets) {
            Fx.pierce(le, damage, p);
            if (le instanceof Player) {
               Player victim = (Player)le;
               if (!victim.isDead()) {
                  this.applyMaxHealth(victim, false, loss, ticks);
                  this.plugin.cooldowns().start(victim, "nightpiercer_bitten", (Component)Text.parse("&4&l!! &c&lBITTEN &4&l!!"), Color.RED, ticks, (Runnable)null);
                  Fx.sound(victim.getLocation(), "entity.evoker_fangs.attack", 2.0F, 1.4F);
                  Fx.sound(victim.getLocation(), "wheelsim.bloodlust.hit", 1.0F, 0.8F);
                  this.biteTrail(victim, ticks);
                  p.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, ticks, 0));
                  Fx.sound(p.getLocation(), "entity.evoker.prepare_summon", 1.0F, 1.2F);
                  AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                  if (max != null) {
                     p.setHealth(Math.min(max.getValue(), p.getHealth() + gain));
                  }

                  stole = true;
               }
            }
         }

         this.biteSlashes(p, w);
         Fx.sound(p.getLocation(), "entity.phantom.bite", 1.0F, 0.8F);
         Fx.sound(p.getLocation(), "item.trident.throw", 1.0F, 0.7F);
      }
   }

   private void biteSlashes(Player p, Weapon w) {
      ItemStack block = new ItemStack(Material.REDSTONE_BLOCK);
      ItemStack dust = new ItemStack(Material.REDSTONE);
      double scale = Math.max((double)0.5F, w.d("bite-scale", (double)1.0F));
      double arch = Math.max((double)0.0F, w.d("bite-arch", (double)0.0F));
      double[] rolls = new double[]{(double)-135.0F, (double)-45.0F, (double)135.0F, (double)45.0F};
      double[] sides = new double[]{(double)0.5F, (double)-0.5F, (double)0.5F, (double)-0.5F};
      double[] lifts = new double[]{(double)0.0F, (double)0.0F, (double)-1.0F, (double)-1.0F};

      for(int k = 0; k < rolls.length; ++k) {
         this.biteArm(p, (double)2.0F * scale, (double)60.0F, rolls[k], sides[k], lifts[k], 3, arch, (at) -> {
            Fx.spawnParticle((World)at.getWorld(), Particle.ITEM, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.005, block);
            Fx.spawnParticle((World)at.getWorld(), Particle.ITEM, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.1, dust);
         });
      }

   }

   private void biteArm(Player p, double radius, double arcDegrees, double rollDegrees, double sideOffset, double liftOffset, int ticks, double arch, Consumer<Location> onPoint) {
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

      if (liftOffset != (double)0.0F) {
         eye.add(u.clone().multiply(liftOffset));
      }

      double roll = Math.toRadians(rollDegrees);
      Vector swing = r.clone().multiply(Math.cos(roll)).add(u.clone().multiply(Math.sin(roll)));
      Vector perp = r.clone().multiply(-Math.sin(roll)).add(u.clone().multiply(Math.cos(roll)));
      if (rollDegrees > (double)90.0F) {
         perp.multiply((double)-1.0F);
      }

      int points = 34;
      int span = Math.max(1, ticks);

      for(int t = 0; t < span; ++t) {
         int from = t * 34 / span;
         int to = (t + 1) * 34 / span;
         Runnable draw = () -> {
            for(int i = from; i < to; ++i) {
               double sNorm = (double)-1.0F + (double)2.0F * (double)i / (double)33.0F;
               double theta = Math.toRadians(arcDegrees / (double)2.0F * sNorm);
               double curl = arch * radius * Math.pow(Math.max((double)0.0F, (Math.abs(sNorm) - (double)0.5F) / (double)0.5F), (double)2.0F);
               Location at = eye.clone().add(f.clone().multiply(radius * Math.cos(theta))).add(swing.clone().multiply(radius * Math.sin(theta))).add(perp.clone().multiply(curl));
               onPoint.accept(at);
            }

         };
         if (t == 0) {
            draw.run();
         } else {
            Bukkit.getScheduler().runTaskLater(this.plugin, draw, (long)t);
         }
      }

   }

   private void biteTrail(final Player victim, final int ticks) {
      (new BukkitRunnable() {
         int t = 0;

         public void run() {
            if (this.t++ < ticks && victim.isOnline() && !victim.isDead()) {
               Fx.spawnParticle((World)victim.getWorld(), Particle.ITEM, victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F, new ItemStack(Material.REDSTONE));
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void applyMaxHealth(LivingEntity e, boolean gain, double amount, int ticks) {
      AttributeInstance attr = e.getAttribute(Attribute.MAX_HEALTH);
      if (attr != null && !(amount <= (double)0.0F)) {
         NamespacedKey key = gain ? this.gainKey : this.lossKey;
         String var10000 = String.valueOf(e.getUniqueId());
         String id = var10000 + (gain ? ":gain" : ":loss");
         Mod old = (Mod)this.mods.remove(id);
         if (old != null) {
            if (old.task != null) {
               old.task.cancel();
            }

            old.undo.run();
         }

         attr.addTransientModifier(new AttributeModifier(key, gain ? amount : -amount, Operation.ADD_NUMBER));
         Mod mod = new Mod();
         mod.undo = () -> removeModifier(e, key);
         mod.task = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            this.mods.remove(id);
            mod.undo.run();
         }, (long)Math.max(1, ticks));
         this.mods.put(id, mod);
      }
   }

   private static void removeModifier(LivingEntity e, NamespacedKey key) {
      AttributeInstance attr = e.getAttribute(Attribute.MAX_HEALTH);
      if (attr != null) {
         for(AttributeModifier m : new ArrayList(attr.getModifiers())) {
            if (key.equals(m.getKey())) {
               attr.removeModifier(m);
            }
         }

      }
   }

   private void transform(final Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "nightpiercer_transform")) {
         this.plugin.cooldowns().start(p, "nightpiercer_transform", "&c&lTransformation", Color.RED, w.ticks("transform-cooldown-seconds", (double)30.0F));
         final int duration = Math.max(1, w.ticks("transform-duration-seconds", (double)1.0F));
         final double speed = w.d("transform-speed", (double)1.0F);
         final double damage = w.d("transform-damage", (double)14.0F);
         int batCount = Math.max(1, w.i("transform-bats", 12));
         final UUID id = p.getUniqueId();
         Location at = p.getLocation();
         Fx.sound(at, "entity.illusioner.mirror_move", 1.5F, 1.0F);
         Fx.sound(at, "entity.bat.takeoff", 1.5F, 1.0F);
         Fx.spawnParticle((World)p.getWorld(), Particle.SQUID_INK, at.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 30, 0.3, (double)0.5F, 0.3, (double)0.0F);
         p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration, 0, false, false, false));
         final Form form = new Form();
         this.forms.put(id, form);

         for(int i = 0; i < batCount; ++i) {
            Bat bat = (Bat)p.getWorld().spawn(at.clone().add((double)0.0F, (double)1.0F, (double)0.0F), Bat.class, (b) -> {
               b.setInvulnerable(true);
               b.setAI(false);
               b.setAwake(true);
               b.setPersistent(false);
               b.setCollidable(false);
               b.setRemoveWhenFarAway(true);
            });
            form.bats.add(bat);
            this.allBats.add(bat.getUniqueId());
         }

         for(Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(p)) {
               other.hidePlayer(this.plugin, p);
               form.hiddenFrom.add(other.getUniqueId());
            }
         }

         final Map<UUID, Integer> ram = new HashMap();
         form.task = new BukkitRunnable() {
            int age;

            public void run() {
               if (this.age < duration && p.isOnline() && !p.isDead() && NightpiercerAbilities.this.holding(p)) {
                  p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 5, 0, false, false, false));
                  p.setVelocity(p.getLocation().getDirection().normalize().multiply(speed));
                  p.setFallDistance(0.0F);
                  Location center = p.getLocation().add((double)0.0F, 0.8, (double)0.0F);
                  ThreadLocalRandom rnd = ThreadLocalRandom.current();

                  for(Bat bat : form.bats) {
                     if (bat.isValid()) {
                        bat.teleport(center.clone().add(rnd.nextDouble((double)-1.5F, (double)1.5F), rnd.nextDouble((double)-0.5F, (double)1.0F), rnd.nextDouble((double)-1.5F, (double)1.5F)));
                     }
                  }

                  ram.replaceAll((k, v) -> v - 1);
                  ram.values().removeIf((v) -> v <= 0);

                  for(Entity e : p.getNearbyEntities((double)2.0F, (double)2.0F, (double)2.0F)) {
                     if (!NightpiercerAbilities.this.allBats.contains(e.getUniqueId()) && Fx.valid(p, e)) {
                        LivingEntity le = (LivingEntity)e;
                        if (!(le.getLocation().distanceSquared(p.getLocation()) > (double)4.0F)) {
                           Vector away = le.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                           if (away.lengthSquared() < 1.0E-4) {
                              away = p.getLocation().getDirection().setY(0);
                           }

                           if (away.lengthSquared() > 1.0E-4) {
                              le.setVelocity(away.normalize().multiply((double)0.5F));
                           }

                           if (!ram.containsKey(le.getUniqueId())) {
                              ram.put(le.getUniqueId(), 10);
                              Fx.sound(le.getLocation(), "entity.zombie.attack_iron_door", 1.0F, 1.0F);
                              Fx.pierce(le, damage, p);
                           }
                        }
                     }
                  }

                  ++this.age;
               } else {
                  NightpiercerAbilities.this.endForm(id, p, true);
               }
            }
         };
         form.task.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void endForm(UUID id, Player p, boolean effects) {
      Form form = (Form)this.forms.remove(id);
      if (form != null) {
         if (form.task != null) {
            form.task.cancel();
         }

         for(Bat b : form.bats) {
            this.allBats.remove(b.getUniqueId());
            if (b.isValid()) {
               Fx.spawnParticle((World)b.getWorld(), Particle.SQUID_INK, b.getLocation(), 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.1);
               b.remove();
            }
         }

         for(UUID vid : form.hiddenFrom) {
            Player viewer = Bukkit.getPlayer(vid);
            if (viewer != null && p != null) {
               viewer.showPlayer(this.plugin, p);
            }
         }

         if (p != null) {
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
            if (effects && p.isOnline()) {
               Fx.sound(p.getLocation(), "entity.illusioner.mirror_move", 1.5F, 0.8F);
               Fx.sound(p.getLocation(), "entity.bat.takeoff", 1.5F, 0.8F);
               p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 10, 0, false, false, false));
            }

         }
      }
   }

   private static void blackDust(Location l, int count) {
      World world = l.getWorld();
      if (world != null) {
         Fx.spawnParticle((World)world, Particle.DUST, l.clone().add((double)0.0F, (double)1.0F, (double)0.0F), count, 0.7, 0.9, 0.7, (double)0.0F, new Particle.DustOptions(org.bukkit.Color.fromRGB(328965), 2.8F));
      }
   }

   private static boolean isNight(World w) {
      long t = w.getTime();
      return t >= 13000L && t < 23000L;
   }

   private void tickPassive() {
      Weapon w = this.weapon();
      if (w != null) {
         int amp = w.i("regen-amplifier", 0);
         boolean nightOnly = w.b("regen-night-only", true);

         for(Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!this.holding(p) || nightOnly && !isNight(p.getWorld())) {
               this.armed.remove(id);
               if (this.regenApplied.remove(id)) {
                  PotionEffect e = p.getPotionEffect(PotionEffectType.REGENERATION);
                  if (e != null && e.getAmplifier() == amp && e.getDuration() <= 60) {
                     p.removePotionEffect(PotionEffectType.REGENERATION);
                  }
               }
            } else {
               p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, amp, false, false, false));
               this.regenApplied.add(id);
            }
         }

      }
   }

   private void tickPassiveParticles() {
      Weapon w = this.weapon();
      if (w != null) {
         boolean nightOnly = w.b("regen-night-only", true);

         for(Player p : Bukkit.getOnlinePlayers()) {
            if (this.holding(p) && (!nightOnly || isNight(p.getWorld()))) {
               Fx.spawnParticle((World)p.getWorld(), Particle.DUST_COLOR_TRANSITION, p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 1, (double)0.25F, (double)0.5F, (double)0.25F, (double)0.0F, new Particle.DustTransition(org.bukkit.Color.fromRGB(16711680), org.bukkit.Color.fromRGB(7536897), 0.75F));
            }
         }

      }
   }

   private static final class Form {
      BukkitRunnable task;
      final List<Bat> bats = new ArrayList();
      final Set<UUID> hiddenFrom = new HashSet();
   }

   private static final class Mod {
      BukkitTask task;
      Runnable undo;
   }
}
