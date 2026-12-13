package net.altarsmp.legendaries.abilities;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class CutlassAbilities {
   private static final String ACTIVE = "cutlass_parry_active";
   private static final String COOLDOWN = "cutlass_parry";
   private static final String CUTS_COOLDOWN = "cutlass_cuts";
   private final AltarSMP plugin;
   private final Map<UUID, Parry> parries = new HashMap();
   private final Map<UUID, BukkitTask> cutting = new HashMap();

   public CutlassAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("cutlass");
   }

   public boolean parrying(Player p) {
      return this.parries.containsKey(p.getUniqueId());
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         if (p.isSneaking()) {
            this.parry(p, w);
         } else {
            this.thousandCuts(p, w);
         }

      }
   }

   public boolean cutting(Player p) {
      return this.cutting.containsKey(p.getUniqueId());
   }

   private static Component title(int charges) {
      return Text.parse("&6&l‼ &e&lPARRY x" + charges + " &6&l‼");
   }

   private void parry(Player p, Weapon w) {
      if (!this.parrying(p) && this.plugin.cooldowns().ready(p, "cutlass_parry")) {
         UUID id = p.getUniqueId();
         int ticks = Math.max(1, w.ticks("parry-duration-seconds", (double)7.0F));
         Parry st = new Parry();
         st.charges = Math.max(1, w.i("parry-blocks", 3));
         this.parries.put(id, st);
         this.plugin.cooldowns().start(p, "cutlass_parry_active", (Component)title(st.charges), Color.RED, ticks, () -> this.end(p));
         int level = w.i("parry-slowness-level", 1);
         if (level > 0) {
            st.slowAmplifier = level - 1;
            st.slowed = true;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks + 10, st.slowAmplifier, false, false, true));
         }

         p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0F, 2.0F);
      }
   }

   private void end(Player p) {
      Parry st = (Parry)this.parries.remove(p.getUniqueId());
      if (st != null) {
         if (st.slowed) {
            PotionEffect cur = p.getPotionEffect(PotionEffectType.SLOWNESS);
            if (cur != null && cur.getAmplifier() == st.slowAmplifier) {
               p.removePotionEffect(PotionEffectType.SLOWNESS);
            }
         }

         this.plugin.cooldowns().cancel(p, "cutlass_parry_active", false);
         if (p.isOnline() && !p.isDead()) {
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, SoundCategory.PLAYERS, 1.0F, 1.0F);
            Weapon w = this.weapon();
            this.plugin.cooldowns().start(p, "cutlass_parry", "&e&lParry", Color.YELLOW, w == null ? 600 : w.ticks("parry-cooldown-seconds", (double)30.0F));
         }
      }
   }

   public void cleanup(Player p) {
      this.cancelCuts(p);
      Parry st = (Parry)this.parries.remove(p.getUniqueId());
      this.plugin.cooldowns().cancel(p, "cutlass_parry_active", false);
      if (st != null && st.slowed) {
         p.removePotionEffect(PotionEffectType.SLOWNESS);
      }

   }

   private void thousandCuts(final Player p, Weapon w) {
      if (!this.cutting(p) && this.plugin.cooldowns().ready(p, "cutlass_cuts")) {
         UUID id = p.getUniqueId();
         final int duration = Math.max(1, w.i("thousand-cuts-duration-ticks", 30));
         final int slowLevel = Math.max(0, w.i("thousand-cuts-slowness-level", 2) - 1);
         final int slowTicks = Math.max(1, w.ticks("thousand-cuts-slowness-seconds", (double)3.0F));
         final int slowWindow = Math.max(0, w.i("thousand-cuts-slowness-window-ticks", 10));
         final int every = Math.max(1, w.i("thousand-cuts-slash-every-ticks", 2));
         final double reach = w.d("thousand-cuts-reach", (double)3.0F);
         final double slowRadius = w.d("thousand-cuts-slowness-radius", (double)1.5F);
         final double hitDamage = w.d("thousand-cuts-hit-damage", (double)1.0F);
         final double lunge = w.d("thousand-cuts-lunge", (double)1.5F);
         this.plugin.cooldowns().start(p, "cutlass_cuts", "&e&lThousand Cuts", Color.YELLOW, w.ticks("thousand-cuts-cooldown-seconds", (double)45.0F));
         p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0F, 2.0F);
         BukkitTask task = (new BukkitRunnable() {
            int ticks = 0;

            public void run() {
               if (p.isOnline() && !p.isDead()) {
                  if (this.ticks >= duration) {
                     Vector dash = p.getLocation().getDirection().normalize().multiply(lunge).setY(0.2);
                     p.setVelocity(dash);
                     p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, SoundCategory.PLAYERS, 1.0F, 1.0F);
                     CutlassAbilities.this.cancelCuts(p);
                  } else {
                     Weapon held = CutlassAbilities.this.plugin.weapons().held(p);
                     if (held != null && held.id.equals("cutlass")) {
                        if (this.ticks <= slowWindow) {
                           for(Entity near : p.getNearbyEntities(slowRadius, slowRadius, slowRadius)) {
                              if (Fx.valid(p, near)) {
                                 ((LivingEntity)near).addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowTicks, slowLevel, false, false, true));
                              }
                           }
                        }

                        if (this.ticks % every == 0) {
                           p.swingMainHand();
                           CutlassAbilities.this.slashEffect(p);
                           RayTraceResult hit = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), reach, (e) -> Fx.valid(p, e));
                           if (hit != null) {
                              Entity var4 = hit.getHitEntity();
                              if (var4 instanceof LivingEntity) {
                                 LivingEntity target = (LivingEntity)var4;
                                 CutlassAbilities.this.cut(p, target, hitDamage);
                                 Vector push = p.getLocation().getDirection().setY(0).normalize().multiply(0.2).setY(0.1);
                                 target.setVelocity(target.getVelocity().add(push));
                              }
                           }
                        }

                        ++this.ticks;
                     } else {
                        CutlassAbilities.this.cancelCuts(p);
                     }
                  }
               } else {
                  CutlassAbilities.this.cancelCuts(p);
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
         this.cutting.put(id, task);
      }
   }

   public void cancelCuts(Player p) {
      BukkitTask t = (BukkitTask)this.cutting.remove(p.getUniqueId());
      if (t != null) {
         t.cancel();
      }

   }

   private void cut(Player p, LivingEntity target, double damage) {
      target.setNoDamageTicks(0);
      Fx.pierce(target, damage, p);
      ItemStack held = p.getInventory().getItemInMainHand();
      if (held.hasItemMeta()) {
         int fire = held.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
         if (fire > 0) {
            target.setFireTicks(Math.max(target.getFireTicks(), fire * 4 * 20));
         }
      }

   }

   public static void slashSound(Player p) {
      slashSound(p, 1.0F);
   }

   public static void slashSound(Player p, float volume) {
      p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, volume, 2.0F);
   }

   private void slashEffect(Player p) {
      slashSound(p);
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection().normalize();
      Vector right = dir.clone().crossProduct(new Vector(0, 1, 0)).normalize();
      Vector up = dir.clone().crossProduct(right).normalize();
      double tilt = Math.toRadians((Math.random() * (double)60.0F + (double)15.0F) * (double)(Math.random() > (double)0.5F ? 1 : -1));
      Vector axis = right.clone().multiply(Math.cos(tilt)).add(up.clone().multiply(Math.sin(tilt)));
      double radius = (double)2.0F;
      double halfArc = (double)65.0F;
      int points = 35;

      for(int i = 0; i < 35; ++i) {
         double a = Math.toRadians((double)-65.0F + (double)i * (double)130.0F / (double)34.0F);
         Vector off = dir.clone().multiply(Math.cos(a)).add(axis.clone().multiply(Math.sin(a))).multiply((double)2.0F);
         Location at = eye.clone().add(off);
         Fx.spawnParticle((World)p.getWorld(), Particle.CRIT, at, 1, 0.03, 0.03, 0.03, (double)0.0F);
         Fx.spawnParticle((World)p.getWorld(), Particle.ELECTRIC_SPARK, at, 1, 0.03, 0.03, 0.03, (double)0.0F);
      }

   }

   public void onMelee(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
      if (!this.cutting(p)) {
         if (!(e.getFinalDamage() <= (double)0.0F)) {
            this.slashEffect(p);
            if (!(p.getCooledAttackStrength(0.0F) < 0.85F)) {
               if (ThreadLocalRandom.current().nextInt(100) < 20) {
                  Vector away = victim.getLocation().toVector().subtract(p.getLocation().toVector());
                  if (away.lengthSquared() < 1.0E-4) {
                     away = p.getLocation().getDirection();
                  }

                  victim.setVelocity(away.normalize().multiply(0.55).setY(0.2));
               }

            }
         }
      }
   }

   public void onDamaged(Player p, EntityDamageEvent e) {
      Parry st = (Parry)this.parries.get(p.getUniqueId());
      if (st != null && !Fx.trueKill()) {
         if (e instanceof EntityDamageByEntityEvent) {
            EntityDamageByEntityEvent ee = (EntityDamageByEntityEvent)e;
            Entity damager = ee.getDamager();
            if (damager instanceof Player) {
               Player ap = (Player)damager;
               if (e.getCause() == DamageCause.ENTITY_ATTACK && ap.getCooledAttackStrength(0.0F) < 0.8F) {
                  e.setCancelled(true);
                  return;
               }
            }

            e.setCancelled(true);
            long now = System.currentTimeMillis();
            if (now >= st.graceUntil) {
               st.graceUntil = now + 500L;
               --st.charges;
               p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0F, 0.8F);
               if (st.charges <= 0) {
                  this.plugin.cooldowns().cancel(p, "cutlass_parry_active", true);
               } else {
                  this.plugin.cooldowns().title(p, "cutlass_parry_active", title(st.charges));
               }

            }
         }
      }
   }

   private static final class Parry {
      int charges;
      long graceUntil;
      boolean slowed;
      int slowAmplifier;
   }
}
