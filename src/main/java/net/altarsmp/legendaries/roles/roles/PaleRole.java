package net.altarsmp.legendaries.roles.roles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.util.Fx;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent.Action;
import org.bukkit.event.entity.EntityPotionEffectEvent.Cause;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public class PaleRole extends PlayerRoleClass {
   private final Map<UUID, Long> lastRainMessage = new HashMap();

   private boolean backstabsEnabled() {
      return AltarRolesModule.getInstance().getConfig().getBoolean("PaleRot.Backstabs", true);
   }

   private double backstabMultiplier() {
      return AltarRolesModule.getInstance().getConfig().getDouble("PaleRot.BackstabMultiplier", (double)1.5F);
   }

   private boolean rainDebuffsEnabled() {
      return AltarRolesModule.getInstance().getConfig().getBoolean("PaleRot.RainDebuffs", true);
   }

   private List<PotionEffect> rainDebuffEffects() {
      return AltarRolesModule.getEffectRegistry().getPaleRainDebuffs();
   }

   private List<PotionEffect> mossBuffEffects() {
      return AltarRolesModule.getEffectRegistry().getPaleMossBuffs();
   }

   private List<PotionEffect> rottenFleshEffects() {
      return AltarRolesModule.getEffectRegistry().getPaleRottenFleshEffects();
   }

   public void onPlayerLogin(PlayerLoginEvent event) {
      this.initRot(event.getPlayer());
   }

   public void onRoleSet(Player player) {
      this.initRot(player);
   }

   private void sendRainMessage(Player player) {
      long now = System.currentTimeMillis();
      if (now - (Long)this.lastRainMessage.getOrDefault(player.getUniqueId(), 0L) >= 10000L) {
         this.lastRainMessage.put(player.getUniqueId(), now);
         AltarRolesModule.getLangManager().send(player, "pale.rain_debuff");
      }
   }

   private void initRot(Player player) {
      AltarRolesModule.getLangManager().send(player, "pale.set");
      this.applyRainDebuffs(player);
   }

   public void onPlayerMove(PlayerMoveEvent event) {
      Player player = event.getPlayer();
      Material here = player.getLocation().getBlock().getType();
      Material below = player.getLocation().clone().subtract((double)0.0F, (double)1.0F, (double)0.0F).getBlock().getType();
      boolean onMoss = here == Material.PALE_MOSS_BLOCK || here == Material.PALE_MOSS_CARPET || below == Material.PALE_MOSS_BLOCK || below == Material.PALE_MOSS_CARPET;
      if (onMoss) {
         for(PotionEffect buff : this.mossBuffEffects()) {
            PotionEffect current = player.getPotionEffect(buff.getType());
            if (current == null || current.getDuration() == -1 && current.getAmplifier() != buff.getAmplifier()) {
               player.removePotionEffect(buff.getType());
               player.addPotionEffect(buff);
            }
         }
      } else {
         for(PotionEffect buff : this.mossBuffEffects()) {
            PotionEffect current = player.getPotionEffect(buff.getType());
            if (current != null && current.getDuration() == -1) {
               player.removePotionEffect(buff.getType());
            }
         }
      }

      this.applyRainDebuffs(player);
   }

   private void applyRainDebuffs(Player player) {
      if (this.rainDebuffsEnabled()) {
         boolean exposed = this.isExposedToRain(player);
         List<PotionEffect> effects = this.rainDebuffEffects();
         if (exposed) {
            for(PotionEffect e : effects) {
               if (!player.hasPotionEffect(e.getType())) {
                  player.addPotionEffect(e);
                  this.sendRainMessage(player);
               }
            }
         } else {
            for(PotionEffect e : effects) {
               PotionEffect current = player.getPotionEffect(e.getType());
               if (current != null && current.getDuration() == -1) {
                  player.removePotionEffect(e.getType());
               }
            }
         }

      }
   }

   private boolean isExposedToRain(Player player) {
      if (!player.getWorld().hasStorm() && !player.getWorld().isThundering()) {
         return false;
      } else {
         int highest = player.getLocation().getWorld().getHighestBlockYAt(player.getLocation());
         return !((double)highest > player.getLocation().getY());
      }
   }

   public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
      if (event.getItem().getType() == Material.ROTTEN_FLESH) {
         Player player = event.getPlayer();
         ItemStack item = event.getItem();
         item.setAmount(item.getAmount() - 1);

         for(PotionEffect e : this.rottenFleshEffects()) {
            player.addPotionEffect(e);
         }

         player.setFoodLevel(Math.min(20, player.getFoodLevel() + 4));
         player.setSaturation(Math.min(20.0F, player.getSaturation() + 9.6F));
         AltarRolesModule.getLangManager().send(player, "pale.rotten_flesh");
         player.playSound(player.getLocation(), Sound.ENTITY_CREAKING_TWITCH, 0.3F, 1.5F);
         Bukkit.getScheduler().runTaskLater(AltarRolesModule.getInstance().plugin(), () -> player.removePotionEffect(PotionEffectType.HUNGER), 1L);
      }
   }

   public void onEntityTargetPlayer(EntityTargetEvent event, Player player) {
      if (event.getEntity().getType() == EntityType.CREAKING) {
         event.setCancelled(true);
      }

   }

   public void onPotionEffectChange(EntityPotionEffectEvent event, Player player) {
      if (event.getAction() == Action.REMOVED || event.getAction() == Action.CLEARED) {
         if (event.getCause() == Cause.MILK) {
            if (this.rainDebuffsEnabled()) {
               PotionEffectType type = event.getModifiedType();
               boolean isRainDebuff = this.rainDebuffEffects().stream().anyMatch((e) -> e.getType().equals(type));
               if (isRainDebuff && this.isExposedToRain(player)) {
                  event.setCancelled(true);
               }

            }
         }
      }
   }

   public void onEntityDamageByEntity(EntityDamageByEntityEvent event, Player attacker, boolean victimIsPlayer) {
      if (victimIsPlayer) {
         Entity var5 = event.getEntity();
         if (var5 instanceof Player) {
            Player victim = (Player)var5;
            if (this.backstabsEnabled()) {
               Vector toAttacker = attacker.getLocation().toVector().subtract(victim.getLocation().toVector()).normalize();
               Vector facing = victim.getLocation().getDirection().normalize();
               double dot = facing.dot(toAttacker);
               double angle = Math.acos(Math.max((double)-1.0F, Math.min((double)1.0F, dot)));
               if (angle > 2.0943951023931953) {
                  event.setDamage(event.getDamage() * this.backstabMultiplier());
                  victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_CREAKING_ATTACK, 0.5F, 0.5F);
                  Fx.spawnParticle((World)victim.getWorld(), Particle.WARPED_SPORE, victim.getLocation().clone().add((double)0.0F, (double)1.5F, (double)0.0F), 10, 0.3, (double)0.5F, 0.3, 0.1);
               }

            }
         }
      }
   }

   public void onEntityDeath(EntityDeathEvent event, Player killer) {
      if (!(event.getEntity() instanceof Player)) {
         Location loc = event.getEntity().getLocation();
         AreaEffectCloud cloud = (AreaEffectCloud)loc.getWorld().spawnEntity(loc, EntityType.AREA_EFFECT_CLOUD);
         cloud.setRadius(3.0F);
         cloud.setRadiusPerTick(-0.005F);
         cloud.setDuration(600);
         cloud.setColor(Color.fromRGB(8496534));
         cloud.addCustomEffect(new PotionEffect(PotionEffectType.UNLUCK, 36000, 0), true);
      }
   }
}
