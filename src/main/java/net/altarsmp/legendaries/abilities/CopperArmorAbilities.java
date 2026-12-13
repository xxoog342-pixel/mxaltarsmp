package net.altarsmp.legendaries.abilities;

import java.util.HashMap;
import java.util.HashSet;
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
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;

public final class CopperArmorAbilities implements Listener {
   public static final String HELMET = "copper_helmet";
   public static final String CHESTPLATE = "copper_chestplate";
   public static final String LEGGINGS = "copper_leggings";
   public static final String BOOTS = "copper_boots";
   private static final String VISION_KEY = "copper_vision";
   private static final int TICK = 4;
   private static final int RINGS_PER_SECOND = 1;
   private static final String CHARGE_SOUND = "minecraft:block.trial_spawner.close_shutter";
   private final AltarSMP plugin;
   private BukkitTask task;
   private BukkitTask landingTask;
   private final Map<UUID, Double> peakY = new HashMap();
   private final Map<UUID, Map<PotionEffectType, Integer>> managed = new HashMap();
   private final Map<UUID, Integer> sneakTicks = new HashMap();
   private final Set<UUID> visionActive = new HashSet();
   private final Map<UUID, Integer> hits = new HashMap();
   private final Map<UUID, Location> lastPos = new HashMap();
   private boolean dealing;
   private final Map<UUID, Player> shockwaveKiller = new HashMap();
   private static final int EFFECT_TICKS = 40;

   public CopperArmorAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public boolean dealing() {
      return this.dealing;
   }

   public void start() {
      this.task = (new BukkitRunnable() {
         public void run() {
            CopperArmorAbilities.this.tick();
         }
      }).runTaskTimer(this.plugin, 20L, 4L);
      this.landingTask = (new BukkitRunnable() {
         public void run() {
            CopperArmorAbilities.this.trackLandings();
         }
      }).runTaskTimer(this.plugin, 20L, 1L);
   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
      }

      if (this.landingTask != null) {
         this.landingTask.cancel();
      }

      this.peakY.clear();

      for(Player p : Bukkit.getOnlinePlayers()) {
         this.cleanup(p);
      }

      this.managed.clear();
      this.sneakTicks.clear();
      this.visionActive.clear();
      this.hits.clear();
      this.lastPos.clear();
   }

   private Weapon piece(ItemStack item, String id) {
      Weapon w = this.plugin.weapons().fromItem(item);
      return w != null && w.id.equals(id) ? w : null;
   }

   private void tick() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         if (!p.isDead()) {
            PlayerInventory inv = p.getInventory();
            Weapon helmet = this.piece(inv.getHelmet(), "copper_helmet");
            Weapon chest = this.piece(inv.getChestplate(), "copper_chestplate");
            Weapon boots = this.piece(inv.getBoots(), "copper_boots");
            if (helmet == null && chest == null && boots == null) {
               UUID id = p.getUniqueId();
               if (!this.managed.containsKey(id) && !this.sneakTicks.containsKey(id) && !this.lastPos.containsKey(id)) {
                  continue;
               }
            }

            this.sync(p, PotionEffectType.WATER_BREATHING, 0, helmet != null && helmet.b("water-breathing", true));
            this.sync(p, PotionEffectType.STRENGTH, 0, helmet != null);
            this.vision(p, helmet);
            this.sync(p, PotionEffectType.RESISTANCE, chest == null ? 0 : chest.i("resistance-amplifier", 0), chest != null);
            if (boots != null) {
               int amp = this.standingOnCopper(p) ? boots.i("copper-speed-amplifier", 3) : boots.i("speed-amplifier", 2);
               this.sync(p, PotionEffectType.SPEED, amp, true);
               this.sync(p, PotionEffectType.FIRE_RESISTANCE, 0, true);
               if (boots.b("trail-particles", true)) {
                  this.trail(p);
               }
            } else {
               this.sync(p, PotionEffectType.SPEED, 0, false);
               this.sync(p, PotionEffectType.FIRE_RESISTANCE, 0, false);
               this.lastPos.remove(p.getUniqueId());
            }
         }
      }

   }

   private void sync(Player p, PotionEffectType type, int amp, boolean want) {
      UUID id = p.getUniqueId();
      Map<PotionEffectType, Integer> mine = (Map)this.managed.get(id);
      Integer owned = mine == null ? null : (Integer)mine.get(type);
      if (want) {
         p.addPotionEffect(new PotionEffect(type, 40, amp, false, false, false));
         ((Map)this.managed.computeIfAbsent(id, (k) -> new HashMap())).put(type, amp);
      } else if (owned != null) {
         removeOurs(p, type, owned);
         this.forget(id, type);
      }
   }

   private static void removeOurs(Player p, PotionEffectType type, int amp) {
      PotionEffect cur = p.getPotionEffect(type);
      if (cur != null && cur.getAmplifier() == amp && cur.getDuration() <= 40) {
         p.removePotionEffect(type);
      }

   }

   private void forget(UUID id, PotionEffectType type) {
      Map<PotionEffectType, Integer> m = (Map)this.managed.get(id);
      if (m != null) {
         m.remove(type);
         if (m.isEmpty()) {
            this.managed.remove(id);
         }

      }
   }

   private void cleanup(Player p) {
      UUID id = p.getUniqueId();
      Map<PotionEffectType, Integer> m = (Map)this.managed.remove(id);
      if (m != null) {
         for(Map.Entry<PotionEffectType, Integer> e : m.entrySet()) {
            removeOurs(p, (PotionEffectType)e.getKey(), (Integer)e.getValue());
         }
      }

      this.sneakTicks.remove(id);
      this.hits.remove(id);
      this.lastPos.remove(id);
      this.visionActive.remove(id);
      VisionGlow glow = this.plugin.visionGlow();
      if (glow != null) {
         glow.clear(p);
      }

   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.peakY.remove(e.getPlayer().getUniqueId());
      this.cleanup(e.getPlayer());
   }

   @EventHandler
   public void onDeath(PlayerDeathEvent e) {
      UUID id = e.getEntity().getUniqueId();
      Player killer = (Player)this.shockwaveKiller.get(id);
      if (killer != null) {
         Weapon w = this.piece(killer.getInventory().getLeggings(), "copper_leggings");
         String template = w == null ? "%victim% was caught in %killer%'s shockwave" : w.settings.getString("death-message", "%victim% was caught in %killer%'s shockwave");
         Component msg = Text.parse(template).replaceText((b) -> b.matchLiteral("%victim%").replacement(e.getEntity().name())).replaceText((b) -> b.matchLiteral("%killer%").replacement(killer.name()));
         e.deathMessage(msg);
      }

      this.sneakTicks.remove(id);
      this.hits.remove(id);
      this.managed.remove(id);
   }

   private void vision(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      if (w != null && p.isSneaking() && !this.visionActive.contains(id) && !this.plugin.regions().blocked(p, w)) {
         int t = (Integer)this.sneakTicks.getOrDefault(id, 0);
         if (!this.plugin.cooldowns().ready(p, "copper_vision")) {
            this.sneakTicks.put(id, 1);
         } else {
            int need = Math.max(4, w.ticks("charge-seconds", (double)10.0F));
            t += 4;
            if (t >= need) {
               this.sneakTicks.remove(id);
               this.activateVision(p, w);
            } else {
               int ringTotal = Math.max(1, need * 1 / 20);
               int prevRings = t <= 4 ? 0 : (t - 4 - 1) * ringTotal / need + 1;
               int rings = (t - 1) * ringTotal / need + 1;
               int n = rings - prevRings;

               for(int i = 0; i < n; ++i) {
                  long delay = (long)i * 4L / (long)n;
                  if (delay == 0L) {
                     Fx.sound(p, "minecraft:block.trial_spawner.close_shutter", 1.0F, 1.0F);
                  } else {
                     Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                        if (p.isOnline() && this.sneakTicks.containsKey(id)) {
                           Fx.sound(p, "minecraft:block.trial_spawner.close_shutter", 1.0F, 1.0F);
                        }

                     }, delay);
                  }
               }

               this.sneakTicks.put(id, t);
            }
         }
      } else {
         if (this.sneakTicks.remove(id) != null && !this.visionActive.contains(id)) {
            p.stopSound("minecraft:block.trial_spawner.close_shutter", SoundCategory.PLAYERS);
         }

      }
   }

   private void activateVision(final Player p, Weapon w) {
      final UUID id = p.getUniqueId();
      this.plugin.cooldowns().start(p, "copper_vision", (Component)((Component)null), Color.YELLOW, w.ticks("cooldown-seconds", (double)30.0F), (Runnable)null);
      this.visionActive.add(id);
      Location l = p.getLocation();
      p.getWorld().strikeLightningEffect(l);
      Fx.sound(l, "entity.lightning_bolt.thunder", 4.0F, 1.0F);
      Fx.sound(p, "minecraft:entity.elder_guardian.curse", 1.0F, 1.0F);
      final int total = Math.max(10, w.ticks("glow-seconds", (double)15.0F));
      final double radius = w.d("radius", (double)100.0F);
      final boolean onlyWearer = w.b("visible-only-to-wearer", true);
      final VisionGlow glow = this.plugin.visionGlow();
      if (onlyWearer && glow == null) {
         this.plugin.getLogger().warning("Copper Vision: visible-only-to-wearer needs PacketEvents (not installed), so nobody glows.");
      }

      (new BukkitRunnable() {
         int left = total;
         final Set<UUID> shown = new HashSet();

         public void run() {
            if (p.isOnline() && !p.isDead() && this.left > 0) {
               Location from = p.getLocation();

               for(Player t : p.getWorld().getPlayers()) {
                  if (t != p && t.getGameMode() != GameMode.SPECTATOR) {
                     boolean inRange = radius <= (double)0.0F || t.getLocation().distanceSquared(from) <= radius * radius;
                     if (!inRange) {
                        if (onlyWearer && this.shown.remove(t.getUniqueId()) && glow != null) {
                           glow.hide(p, t);
                        }
                     } else if (onlyWearer) {
                        if (glow != null) {
                           glow.show(p, t);
                           this.shown.add(t.getUniqueId());
                        }
                     } else {
                        PotionEffect cur = t.getPotionEffect(PotionEffectType.GLOWING);
                        boolean longer = cur != null && (cur.getDuration() == -1 || cur.getDuration() >= 25);
                        if (!longer) {
                           t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 25, 0, false, false, false));
                        }
                     }
                  }
               }

               this.left -= 10;
            } else {
               this.finish();
            }
         }

         private void finish() {
            this.cancel();
            CopperArmorAbilities.this.visionActive.remove(id);
            if (onlyWearer && glow != null) {
               glow.clear(p);
            }

            this.shown.clear();
         }
      }).runTaskTimer(this.plugin, 0L, 10L);
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onAttack(EntityDamageByEntityEvent e) {
      if (!this.dealing && !Fx.internal() && e.getCause() == DamageCause.ENTITY_ATTACK) {
         Entity var4 = e.getDamager();
         if (var4 instanceof Player) {
            Player p = (Player)var4;
            var4 = e.getEntity();
            if (var4 instanceof Player) {
               Player victim = (Player)var4;
               if (victim != p) {
                  Weapon w = this.piece(p.getInventory().getChestplate(), "copper_chestplate");
                  if (w == null) {
                     return;
                  }

                  int n = (Integer)this.hits.merge(p.getUniqueId(), 1, Integer::sum);
                  if (n < Math.max(1, w.i("hits-required", 7))) {
                     return;
                  }

                  this.hits.put(p.getUniqueId(), 0);
                  Bukkit.getScheduler().runTask(this.plugin, () -> this.lightningRing(p, victim, w));
                  return;
               }
            }
         }

      }
   }

   private void lightningRing(Player p, LivingEntity target, Weapon w) {
      if (p.isOnline() && !p.isDead()) {
         double radius = w.d("ring-radius", (double)5.0F);
         int strikes = Math.max(1, w.i("ring-strikes", 8));
         double damage = w.d("lightning-damage", (double)6.0F);
         double reach = w.d("strike-radius", (double)2.0F);
         Location center = p.getLocation();
         World world = center.getWorld();
         Set<UUID> hit = new HashSet();
         this.dealing = true;

         try {
            for(int i = 0; i < strikes; ++i) {
               double a = (Math.PI * 2D) * (double)i / (double)strikes;
               Location at = center.clone().add(radius * Math.cos(a), (double)0.0F, radius * Math.sin(a));
               world.strikeLightningEffect(at);

               for(Entity ent : world.getNearbyEntities(at, reach, (double)2.5F, reach)) {
                  if (Fx.valid(p, ent) && hit.add(ent.getUniqueId())) {
                     Fx.trueDamage((LivingEntity)ent, damage, p);
                  }
               }
            }
         } finally {
            this.dealing = false;
         }

      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         EntityDamageEvent.DamageCause cause = e.getCause();
         if (cause == DamageCause.LIGHTNING) {
            if (this.piece(p.getInventory().getChestplate(), "copper_chestplate") != null) {
               e.setCancelled(true);
            }

         } else {
            if (cause == DamageCause.FALL) {
               Weapon w = this.piece(p.getInventory().getLeggings(), "copper_leggings");
               if (w == null) {
                  return;
               }

               e.setCancelled(true);
            }

         }
      }
   }

   @EventHandler
   public void onTeleport(PlayerTeleportEvent e) {
      this.peakY.remove(e.getPlayer().getUniqueId());
   }

   private void trackLandings() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         UUID id = p.getUniqueId();
         Weapon w = p.isDead() ? null : this.piece(p.getInventory().getLeggings(), "copper_leggings");
         GameMode gm = p.getGameMode();
         if (w != null && gm != GameMode.CREATIVE && gm != GameMode.SPECTATOR && !p.isFlying() && !p.isGliding() && !p.isInsideVehicle() && !p.isClimbing()) {
            Location loc = p.getLocation();
            Block in = loc.getBlock();
            Material inType = in.getType();
            Material below = loc.clone().subtract((double)0.0F, 0.2, (double)0.0F).getBlock().getType();
            if (!in.isLiquid() && !p.isInWater() && inType != Material.COBWEB && inType != Material.POWDER_SNOW && inType != Material.BUBBLE_COLUMN && below != Material.SLIME_BLOCK && below != Material.HONEY_BLOCK) {
               double y = loc.getY();
               if (!p.isOnGround()) {
                  this.peakY.merge(id, y, Math::max);
               } else {
                  Double peak = (Double)this.peakY.remove(id);
                  if (peak != null) {
                     double fall = peak - y;
                     if (fall >= w.d("min-fall-distance", (double)3.0F)) {
                        this.shockwave(p, w, fall);
                     }
                  }
               }
            } else {
               this.peakY.remove(id);
            }
         } else {
            this.peakY.remove(id);
         }
      }

   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onCombust(EntityCombustByEntityEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         if (e.getCombuster() instanceof LightningStrike) {
            if (this.piece(p.getInventory().getChestplate(), "copper_chestplate") != null) {
               e.setCancelled(true);
            }

            return;
         }
      }

   }

   private void shockwave(Player p, Weapon w, double fall) {
      double radius = w.d("radius", (double)10.0F);
      double damage = Math.max((double)0.0F, fall) * w.d("damage-per-block", (double)3.5F) * w.d("damage-multiplier", (double)1.0F);
      double cap = w.d("max-damage", (double)0.0F);
      if (cap > (double)0.0F) {
         damage = Math.min(damage, cap);
      }

      Location loc = p.getLocation();
      World world = loc.getWorld();
      this.dealing = true;

      try {
         for(Entity ent : world.getNearbyEntities(loc, radius, radius, radius)) {
            if (Fx.valid(p, ent)) {
               LivingEntity le = (LivingEntity)ent;
               BoundingBox bb = le.getBoundingBox();
               double cx = Math.max(bb.getMinX(), Math.min(loc.getX(), bb.getMaxX()));
               double cy = Math.max(bb.getMinY(), Math.min(loc.getY(), bb.getMaxY()));
               double cz = Math.max(bb.getMinZ(), Math.min(loc.getZ(), bb.getMaxZ()));
               double d = Math.sqrt(square(cx - loc.getX()) + square(cy - loc.getY()) + square(cz - loc.getZ()));
               if (!(d > radius)) {
                  if (le instanceof Player) {
                     Player victim = (Player)le;
                     this.shockwaveKiller.put(victim.getUniqueId(), p);
                  }

                  try {
                     Fx.hit(le, damage, p, DamageType.MACE_SMASH);
                  } finally {
                     this.shockwaveKiller.remove(le.getUniqueId());
                  }
               }
            }
         }
      } finally {
         this.dealing = false;
      }

      Fx.sound(loc, fall > (double)5.0F ? "item.mace.smash_ground_heavy" : "item.mace.smash_ground", 1.0F, 1.0F);
      Fx.sound(loc, "entity.generic.explode", 0.6F, 1.3F);
      Fx.spawnParticle((World)world, Particle.EXPLOSION_EMITTER, loc.clone().add((double)0.0F, (double)0.5F, (double)0.0F), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
      this.shockRing(world, loc, radius);
   }

   private static double square(double v) {
      return v * v;
   }

   private void shockRing(World world, Location center, double radius) {
      Block below = center.clone().subtract((double)0.0F, (double)1.0F, (double)0.0F).getBlock();
      if (!below.getType().isAir()) {
         Fx.spawnParticle((World)world, Particle.DUST_PILLAR, center, 40, radius / (double)2.0F, 0.1, radius / (double)2.0F, 0.1, below.getBlockData());
      }
   }

   private boolean standingOnCopper(Player p) {
      Location l = p.getLocation();
      return l.getBlock().getType().name().contains("COPPER") || l.clone().subtract((double)0.0F, 0.1, (double)0.0F).getBlock().getType().name().contains("COPPER");
   }

   private void trail(Player p) {
      Location now = p.getLocation();
      Location prev = (Location)this.lastPos.put(p.getUniqueId(), now);
      if (prev != null && prev.getWorld() != null && prev.getWorld().equals(now.getWorld())) {
         if (!(prev.distanceSquared(now) < 0.01)) {
            Fx.spawnParticle((World)now.getWorld(), Particle.FLAME, now.getX(), now.getY() + 0.1, now.getZ(), 3, 0.15, 0.02, 0.15, 0.01);
         }
      }
   }
}
