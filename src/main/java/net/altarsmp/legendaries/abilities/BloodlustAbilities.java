package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Bolt;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

public final class BloodlustAbilities {
   private static final String ID = "bloodlust";
   private static final Map<Attribute, Double> DIVE_ATTRS;
   private final AltarSMP plugin;
   private final NamespacedKey divingKey;
   private final Set<UUID> diving = new HashSet();
   private final Map<UUID, Map<Attribute, Double>> saved = new HashMap();
   private final Map<UUID, BukkitRunnable> diveTasks = new HashMap();
   private final Map<UUID, Integer> diveAge = new HashMap();
   private final Map<UUID, Set<UUID>> hiddenFrom = new HashMap();
   private BukkitTask ticker;
   private int tickCount;

   public BloodlustAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.divingKey = new NamespacedKey(plugin, "diving");
   }

   public void start() {
      this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 5L, 5L);
   }

   public void shutdown() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      for(UUID id : new ArrayList(this.diving)) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.endDive(p, false);
         }
      }

   }

   private Weapon weapon() {
      return this.plugin.weapons().get("bloodlust");
   }

   private boolean holding(Player p) {
      Weapon h = this.plugin.weapons().held(p);
      return h != null && h.id.equals("bloodlust");
   }

   public boolean isDiving(Player p) {
      return this.diving.contains(p.getUniqueId());
   }

   public int kills(Player p) {
      return (Integer)p.getPersistentDataContainer().getOrDefault(this.plugin.killsKey(), PersistentDataType.INTEGER, 0);
   }

   public void setKills(Player p, int k) {
      p.getPersistentDataContainer().set(this.plugin.killsKey(), PersistentDataType.INTEGER, Math.max(0, k));
      this.refreshLore(p);
   }

   public void refreshLore(Player p) {
      ItemStack hand = p.getInventory().getItemInMainHand();
      Weapon h = this.plugin.weapons().fromItem(hand);
      if (h != null && h.id.equals("bloodlust")) {
         h.refresh(hand, Map.of("%kills%", String.valueOf(this.kills(p))), List.of());
         p.getInventory().setItemInMainHand(hand);
      }
   }

   public void onKill(Player killer, LivingEntity victim) {
      if (victim instanceof Player) {
         Weapon w = this.weapon();
         if (w != null) {
            int k = this.kills(killer) + 1;
            killer.getPersistentDataContainer().set(this.plugin.killsKey(), PersistentDataType.INTEGER, k);
            Fx.sound(killer, "altarsmp:bloodlust.kill", 1.0F, 1.0F);
            Fx.sound(killer, "entity.zombie_villager.converted", 1.0F, 1.2F);
            Fx.itemBurst(victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), Material.REDSTONE_BLOCK, 50, (double)0.5F, 0.2);
            this.refreshLore(killer);
         }
      }
   }

   private void tick() {
      ++this.tickCount;
      Weapon w = this.weapon();
      if (w != null) {
         for(Player p : Bukkit.getOnlinePlayers()) {
            if (!this.isDiving(p) && this.holding(p)) {
               int k = this.kills(p);
               if (k >= w.i("unlock-speed", 1)) {
                  p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 1, false, false, false));
               }

               if (k >= w.i("unlock-strength", 4)) {
                  p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 40, 0, false, false, false));
               }

               if (this.tickCount % 3 == 0 && k >= w.i("unlock-tracker", 2)) {
                  this.tracker(p, w);
               }
            }
         }

      }
   }

   private void tracker(final Player p, Weapon w) {
      double range = w.d("tracker-range", (double)40.0F);
      List<Player> near = p.getWorld().getPlayers().stream().filter((ox) -> ox != p && ox.getGameMode() != GameMode.SPECTATOR && ox.getLocation().distanceSquared(p.getLocation()) <= range * range).sorted(Comparator.comparingDouble((ox) -> ox.getLocation().distanceSquared(p.getLocation()))).limit(3L).toList();
      final Particle.DustOptions blood = new Particle.DustOptions(Color.fromRGB(16711680), 0.5F);

      for(Player o : near) {
         Location origin = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
         final Vector dir = o.getLocation().toVector().subtract(origin.toVector());
         if (!(dir.lengthSquared() < 1.0E-6)) {
            dir.normalize();
            final Location start = origin.clone().add(dir.clone().multiply((double)1.0F));
            (new BukkitRunnable() {
               int age;

               public void run() {
                  if (this.age < 10 && p.isOnline()) {
                     if (this.age % 4 == 0) {
                        Location at = start.clone().add(dir.clone().multiply((double)0.5F * (double)this.age));
                        Fx.spawnParticle((Player)p, Particle.DUST, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, blood);
                        Fx.spawnParticle((Player)p, Particle.ELECTRIC_SPARK, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
                     }

                     ++this.age;
                  } else {
                     this.cancel();
                  }
               }
            }).runTaskTimer(this.plugin, 0L, 1L);
         }
      }

   }

   public void onAttack(final Player attacker, final LivingEntity victim) {
      Weapon w = this.weapon();
      if (w != null && victim != attacker) {
         if (!(Fx.RNG.nextDouble() >= w.d("bleed-chance", 0.15))) {
            if (this.plugin.cooldowns().ready(attacker, "bloodlust_bleed")) {
               this.plugin.cooldowns().start(attacker, "bloodlust_bleed", (String)null, net.kyori.adventure.bossbar.BossBar.Color.RED, w.ticks("bleed-cooldown-seconds", (double)15.0F));
               final int times = w.i("bleed-ticks", 6);
               int interval = w.i("bleed-interval", 15);
               final double dmg = w.d("bleed-damage", (double)1.0F);
               final double heal = w.d("bleed-heal", (double)1.0F);
               Fx.sound(victim.getLocation(), "altarsmp:bloodlust.hit", 1.0F, 1.0F);
               if (victim instanceof Player) {
                  Player vp = (Player)victim;
                  this.plugin.cooldowns().start(vp, "bloodlust_bleeding", (Component)Text.parse("&4&l! &c&lBLEEDING &4&l!"), net.kyori.adventure.bossbar.BossBar.Color.RED, times * interval + 1, (Runnable)null);
               }

               (new BukkitRunnable() {
                  int n;

                  public void run() {
                     if (victim.isValid() && this.n++ < times) {
                        Location vl = victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
                        Fx.sound(vl, "altarsmp:bloodlust.hit", 1.0F, 0.9F + Fx.RNG.nextFloat() * 0.2F);
                        Fx.sound(vl, "entity.player.hurt", 1.0F, 0.8F);
                        Fx.pierce(victim, dmg, attacker);
                        Fx.clearIframes(victim);
                        if (attacker.isOnline() && attacker.getWorld() == victim.getWorld() && attacker.getLocation().distanceSquared(victim.getLocation()) <= (double)400.0F) {
                           double max = attacker.getAttribute(Attribute.MAX_HEALTH).getValue();
                           attacker.setHealth(Math.min(max, attacker.getHealth() + heal));
                           Fx.sound(attacker, "entity.player.burp", 1.0F, 0.9F + Fx.RNG.nextFloat() * 0.2F);
                        }

                     } else {
                        this.cancel();
                     }
                  }
               }).runTaskTimer(this.plugin, (long)interval, (long)interval);
            }
         }
      }
   }

   public void onSwap(Player p, Weapon w) {
      int k = this.kills(p);
      if (p.isSneaking()) {
         int need = w.i("unlock-trail", 3);
         if (k < need) {
            this.locked(p, "Blood Trail", need);
         } else {
            this.dive(p, w);
         }
      } else {
         int need = w.i("unlock-hook", 5);
         if (k < need) {
            this.locked(p, "Blood Hook", need);
         } else {
            this.hook(p, w);
         }
      }

   }

   private void locked(Player p, String name, int need) {
      p.sendActionBar(Text.parse("&cYou don't have enough kills"));
   }

   private void dive(final Player p, Weapon w) {
      final UUID id = p.getUniqueId();
      if (!this.diving.contains(id) && this.plugin.cooldowns().ready(p, "bloodlust_trail")) {
         this.diving.add(id);
         p.getPersistentDataContainer().set(this.divingKey, PersistentDataType.BYTE, (byte)1);
         Fx.sound(p.getLocation(), "altarsmp:bloodlust.dive", 2.0F, 1.0F);
         Fx.itemBurst(p.getLocation(), Material.REDSTONE_BLOCK, 250, 0.1, 0.1, 0.3);
         Fx.redScreen(p, true);
         Map<Attribute, Double> orig = new HashMap();

         for(Map.Entry<Attribute, Double> e : DIVE_ATTRS.entrySet()) {
            AttributeInstance inst = p.getAttribute((Attribute)e.getKey());
            if (inst != null) {
               orig.put((Attribute)e.getKey(), inst.getBaseValue());
               inst.setBaseValue((Double)e.getValue());
            }
         }

         this.saved.put(id, orig);
         Set<UUID> hidden = new HashSet();

         for(Player o : Bukkit.getOnlinePlayers()) {
            if (o != p && (o.getGameMode() == GameMode.CREATIVE || o.getGameMode() == GameMode.SPECTATOR)) {
               o.hidePlayer(this.plugin, p);
               hidden.add(o.getUniqueId());
            }
         }

         this.hiddenFrom.put(id, hidden);
         final int duration = w.ticks("trail-duration-seconds", (double)10.0F);
         this.diveAge.put(id, 0);
         BukkitRunnable r = new BukkitRunnable() {
            int age;

            public void run() {
               if (p.isOnline() && !p.isDead() && BloodlustAbilities.this.diving.contains(id)) {
                  if (this.age >= duration) {
                     BloodlustAbilities.this.endDive(p, true);
                     this.cancel();
                  } else {
                     if (this.age % 20 == 0 && p.getWorldBorder() == null) {
                        Fx.redScreen(p, true);
                     }

                     if (this.age % 4 == 0) {
                        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 12, 3, false, false, false));
                        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 12, 0, false, false, false));
                        p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 12, 3, false, false, false));
                        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 12, 9, false, false, false));
                        Location at = p.getLocation().add((double)0.0F, 0.1, (double)0.0F);
                        Fx.itemBurst(at, Material.REDSTONE_BLOCK, 15, 0.1, 0.1, 0.1);
                        Fx.spawnParticle((World)p.getWorld(), Particle.FALLING_LAVA, at, 3, 0.1, 0.1, 0.1, (double)1.0F);
                        if (this.age >= 20) {
                           p.sendActionBar(Text.parse("&cPress &e[JUMP] &cto Exit."));
                        }
                     }

                     ++this.age;
                     BloodlustAbilities.this.diveAge.put(id, this.age);
                  }
               } else {
                  this.cancel();
               }
            }
         };
         r.runTaskTimer(this.plugin, 0L, 1L);
         this.diveTasks.put(id, r);
      }
   }

   public void onJump(Player p) {
      if (this.isDiving(p) && (Integer)this.diveAge.getOrDefault(p.getUniqueId(), 0) >= 20) {
         this.endDive(p, true);
      }

   }

   private void endDive(final Player p, boolean resurface) {
      UUID id = p.getUniqueId();
      if (this.diving.remove(id)) {
         BukkitRunnable t = (BukkitRunnable)this.diveTasks.remove(id);
         if (t != null) {
            t.cancel();
         }

         this.diveAge.remove(id);
         p.getPersistentDataContainer().remove(this.divingKey);
         Fx.redScreen(p, false);
         Map<Attribute, Double> orig = (Map)this.saved.remove(id);

         for(Map.Entry<Attribute, Double> e : DIVE_ATTRS.entrySet()) {
            AttributeInstance inst = p.getAttribute((Attribute)e.getKey());
            if (inst != null) {
               Double o = orig == null ? null : (Double)orig.get(e.getKey());
               inst.setBaseValue(o != null ? o : inst.getDefaultValue());
            }
         }

         for(PotionEffectType type : new PotionEffectType[]{PotionEffectType.SPEED, PotionEffectType.INVISIBILITY, PotionEffectType.MINING_FATIGUE, PotionEffectType.RESISTANCE}) {
            p.removePotionEffect(type);
         }

         Set<UUID> hidden = (Set)this.hiddenFrom.remove(id);
         if (hidden != null) {
            for(UUID vid : hidden) {
               Player viewer = Bukkit.getPlayer(vid);
               if (viewer != null) {
                  viewer.showPlayer(this.plugin, p);
               }
            }
         }

         Weapon w = this.weapon();
         int cd = w == null ? 1200 : w.ticks("trail-cooldown-seconds", (double)60.0F);
         this.plugin.cooldowns().start(p, "bloodlust_trail", "&4&lBlood Trail", net.kyori.adventure.bossbar.BossBar.Color.RED, cd);
         if (resurface && !p.isDead()) {
            Fx.sound(p.getLocation(), "altarsmp:bloodlust.resurface", 2.0F, 1.0F);
            (new BukkitRunnable() {
               int n;

               public void run() {
                  if (p.isOnline() && this.n++ < 10) {
                     Fx.itemBurst(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), Material.REDSTONE_BLOCK, 25, 0.2, 0.3, 0.1);
                  } else {
                     this.cancel();
                  }
               }
            }).runTaskTimer(this.plugin, 0L, 1L);
            double speed = w == null ? (double)1.5F : w.d("trail-exit-velocity", (double)1.5F);
            Vector out = p.getEyeLocation().getDirection().multiply(5).add(new Vector(0, 2, 0)).normalize().multiply(speed);
            p.setVelocity(out);
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               if (p.isOnline() && !p.isDead()) {
                  p.setVelocity(out);
               }

            }, 1L);
         }

      }
   }

   private void hook(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "bloodlust_hook")) {
         this.plugin.cooldowns().start(p, "bloodlust_hook", "&4&lBlood Hook", net.kyori.adventure.bossbar.BossBar.Color.RED, w.ticks("hook-cooldown-seconds", (double)30.0F));
         p.swingMainHand();
         Fx.sound(p.getLocation(), "altarsmp:bloodlust.resurface", 2.0F, 1.4F);
         Location start = p.getLocation().add((double)0.0F, p.getEyeHeight() * 0.62, (double)0.0F);
         Vector dir = p.getEyeLocation().getDirection().normalize();
         ItemDisplay vis = Fx.itemDisplay(start, new ItemStack(Material.REDSTONE_BLOCK), 0.75F, ItemDisplayTransform.NONE, Billboard.FIXED);
         double dmg = w.d("hook-damage", (double)8.0F);
         double pull = w.d("hook-pull", (double)5.0F);
         (new Bolt(p, start, dir.clone().multiply(w.d("hook-speed", (double)2.5F)))).life(30).maxRange((double)40.0F).radius((double)1.0F, (double)1.5F).visual(vis).hitCondition((t) -> {
            boolean var10000;
            if (t instanceof Ageable a) {
               if (!a.isAdult()) {
                  var10000 = true;
                  return !var10000;
               }
            }

            var10000 = false;
            return !var10000;
         }).onMove((b) -> Fx.spin(vis, (new Quaternionf()).rotationX((float)b.age() * 0.4F), 0.75F)).onTick((b) -> {
            int age = b.age();
            if (age >= 10 && (age - 10) % 4 == 0) {
               b.vel.multiply(0.85);
            }

            if (age % 4 == 0) {
               Fx.sound(b.loc, "block.grass.step", 1.0F, 0.5F + Fx.RNG.nextFloat() * 0.3F);
            }

            if (age % 2 == 0) {
               Fx.itemLine(Fx.hand(p, (double)1.5F, 0.3), b.loc, Material.REDSTONE, 0.35);
            }

         }).onHit((b, t) -> {
            this.pullTo(p, t, pull);
            this.chainTo(p, t);

            for(int i = 0; i < 3; ++i) {
               Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.sound(t.getLocation(), "altarsmp:bloodlust.dive", 2.0F, 0.8F), (long)i);
            }

            Fx.pierce(t, dmg, p);
            Fx.sound(t.getLocation(), "block.chain.hit", 2.0F, 1.0F);
         }).onEnd((b) -> Fx.itemBurst(b.loc.clone().add((double)0.0F, (double)1.0F, (double)0.0F), Material.REDSTONE_BLOCK, 100, (double)0.0F, (double)0.0F, 0.3)).launch(this.plugin);
      }
   }

   private void chainTo(final Player p, final LivingEntity t) {
      (new BukkitRunnable() {
         int n;

         public void run() {
            if (this.n++ < 10 && p.isOnline() && t.isValid() && p.getWorld() == t.getWorld()) {
               Fx.itemLine(Fx.hand(p, (double)1.0F, 0.3), t.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), Material.REDSTONE, 0.4);
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void pullTo(Player p, LivingEntity t, double speed) {
      Fx.hookPull(p, t, speed);
   }

   public void onQuitOrDeath(Player p) {
      this.endDive(p, false);
   }

   public void onJoin(Player p) {
      if (!this.isDiving(p) && p.getPersistentDataContainer().has(this.divingKey, PersistentDataType.BYTE)) {
         for(Attribute a : DIVE_ATTRS.keySet()) {
            AttributeInstance inst = p.getAttribute(a);
            if (inst != null) {
               inst.setBaseValue(inst.getDefaultValue());
            }
         }

         p.getPersistentDataContainer().remove(this.divingKey);
      }

   }

   static {
      DIVE_ATTRS = Map.of(Attribute.SCALE, 0.3, Attribute.SAFE_FALL_DISTANCE, (double)20.0F, Attribute.JUMP_STRENGTH, 0.05, Attribute.ENTITY_INTERACTION_RANGE, (double)0.0F, Attribute.BLOCK_INTERACTION_RANGE, (double)0.0F, Attribute.STEP_HEIGHT, (double)1.0F);
   }
}
