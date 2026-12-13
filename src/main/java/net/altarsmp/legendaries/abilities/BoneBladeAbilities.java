package net.altarsmp.legendaries.abilities;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Bolt;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class BoneBladeAbilities {
   static final int BONE_COLOR = 13414543;
   private final AltarSMP plugin;

   public BoneBladeAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void onRightClick(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.cage(p, w);
      } else {
         this.leap(p, w);
      }

   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.cage(p, w);
      } else {
         this.leap(p, w);
      }

   }

   public void onKill(Player killer, LivingEntity victim) {
      Location l = victim.getLocation();

      for(int i = 0; i < 3; ++i) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.itemSpray(l, Material.BONE, 10, (double)1.0F, 20), (long)i);
      }

      for(int i = 0; i < 5; ++i) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.dust(l.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 13414543, 2.0F, 5, (double)0.5F), (long)i);
      }

      Fx.sound(l, "entity.skeleton.death", 1.0F, 0.8F);
   }

   private void leap(final Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "bone_leap")) {
         this.plugin.cooldowns().start(p, "bone_leap", "&e&lSkeletal Leap", Color.WHITE, w.ticks("leap-cooldown-seconds", (double)30.0F));
         p.swingMainHand();
         Vector dir = p.getEyeLocation().getDirection();
         Vector v = dir.clone().multiply(w.d("leap-velocity", 1.8));
         v.setY(Math.max(v.getY(), 0.35));
         p.setVelocity(v);
         p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, w.ticks("leap-speed-seconds", (double)3.0F), w.i("leap-speed-amplifier", 2), false, true, true));
         Fx.sound(p.getLocation(), "entity.ender_dragon.flap", 1.0F, 1.0F);
         Fx.sound(p.getLocation(), "entity.skeleton.death", 1.0F, 0.8F);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.sound(p.getLocation(), "entity.skeleton.death", 1.0F, 0.9F), 2L);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.sound(p.getLocation(), "entity.skeleton.death", 1.0F, 1.0F), 4L);
         final double dmg = w.d("leap-damage", (double)14.0F);
         final Map<UUID, Integer> lastRam = new HashMap();
         (new BukkitRunnable() {
            int t;

            public void run() {
               if (p.isOnline() && !p.isDead() && this.t < 15) {
                  int now = this.t++;
                  if (now < 10) {
                     Fx.itemSpray(p.getLocation(), Material.BONE, 3, (double)0.5F, 10);
                     Fx.dust(p.getLocation(), 13414543, 1.0F, 5, 0.3, 0.3);
                  }

                  Location c = p.getLocation();

                  for(Entity e : p.getWorld().getNearbyEntities(c, (double)2.0F, (double)2.0F, (double)2.0F)) {
                     if (Fx.valid(p, e) && !(e.getLocation().distanceSquared(c) > (double)4.0F)) {
                        Integer last = (Integer)lastRam.get(e.getUniqueId());
                        if (last == null || now - last >= 10) {
                           lastRam.put(e.getUniqueId(), now);
                           LivingEntity le = (LivingEntity)e;
                           Vector push = le.getLocation().toVector().subtract(p.getLocation().toVector());
                           push.setY(0);
                           if (push.lengthSquared() < 1.0E-4) {
                              push = p.getEyeLocation().getDirection().setY(0);
                           }

                           push.normalize().multiply(1.2).setY(0.45);
                           le.setVelocity(push);
                           Fx.pierce(le, dmg, p);
                           Fx.sound(le.getLocation(), "entity.zombie.attack_iron_door", 1.0F, 1.0F);
                        }
                     }
                  }

               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void cage(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "bone_cage")) {
         this.plugin.cooldowns().start(p, "bone_cage", "&e&lBone Cage", Color.WHITE, w.ticks("cage-cooldown-seconds", (double)60.0F));
         p.swingMainHand();
         Fx.sound(p.getLocation(), "entity.ender_dragon.flap", 1.0F, 2.0F);
         Location start = p.getLocation().clone();
         Vector dir = p.getEyeLocation().getDirection().setY(0);
         if (dir.lengthSquared() < 1.0E-4) {
            double yaw = Math.toRadians((double)p.getLocation().getYaw());
            dir = new Vector(-Math.sin(yaw), (double)0.0F, Math.cos(yaw));
         }

         dir.normalize();
         int stunTicks = w.ticks("cage-stun-seconds", (double)3.5F);
         Bolt bolt = (new Bolt(p, start, dir.multiply(w.d("cage-speed", (double)1.5F)))).life(100).maxRange((double)1000.0F).radius((double)1.0F).tickEvery(1).glideMove(0.1).maxClimb((double)2.0F);
         bolt.onTick((b) -> {
            Fx.dust(b.loc, 13414543, 2.0F, 2, (double)0.0F);
            Fx.itemSpray(b.loc, Material.BONE, 3, (double)0.5F, 5);
            if (b.age() % 4 == 0) {
               Fx.sound(b.loc, "entity.skeleton.ambient", 1.0F, 2.0F);
            }

            b.vel.multiply(0.95);
         }).onHit((b, t) -> this.stun(p, t, w.d("cage-damage", (double)5.0F), stunTicks)).onEnd((b) -> {
            Fx.sound(b.loc, "entity.skeleton.death", 1.0F, 0.8F);
            Fx.dust(b.loc.clone().add((double)0.0F, (double)0.25F, (double)0.0F), 13414543, 2.0F, 15, 0.3, 0.3);
            Fx.itemSpray(b.loc, Material.BONE, 20, (double)0.75F, 15);
         }).launch(this.plugin);
      }
   }

   private void stun(Player owner, LivingEntity t, double damage, int ticks) {
      Fx.sound(t.getLocation(), "entity.zombie.attack_iron_door", 2.0F, 0.7F);
      Fx.itemSpray(t.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), Material.BONE, 10, (double)1.0F, 15);
      Fx.pierce(t, damage, owner);
      if (!t.isDead()) {
         this.plugin.stun().apply(t, ticks);
      }
   }
}
