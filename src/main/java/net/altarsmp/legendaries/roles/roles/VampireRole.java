package net.altarsmp.legendaries.roles.roles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.util.Fx;
import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class VampireRole extends PlayerRoleClass {
   private final Map<UUID, Long> lastHeadConsumptionTime = new HashMap();

   private boolean sunBurnsEnabled() {
      return AltarRolesModule.getInstance().getConfig().getBoolean("Vampire.SunBurns", true);
   }

   private int sunBurnSkyLightThreshold() {
      return AltarRolesModule.getInstance().getConfig().getInt("Vampire.SunBurnSkyLightThreshold", 13);
   }

   private boolean consumeHeadsEnabled() {
      return AltarRolesModule.getInstance().getConfig().getBoolean("Vampire.ConsumeHeads", true);
   }

   private int headCooldownSeconds() {
      return AltarRolesModule.getInstance().getConfig().getInt("Vampire.HeadCooldown", 30);
   }

   private List<PotionEffect> headEffects() {
      return AltarRolesModule.getEffectRegistry().getVampireHeadEffects();
   }

   private List<PotionEffect> nightBuffEffects() {
      return AltarRolesModule.getEffectRegistry().getVampireNightBuffs(AltarRolesModule.getAbilityStrength());
   }

   private List<PotionEffect> dayDebuffEffects() {
      return AltarRolesModule.getEffectRegistry().getVampireDayDebuffs();
   }

   private List<PotionEffect> killEffects() {
      return AltarRolesModule.getEffectRegistry().getVampireKillEffects();
   }

   public void onPlayerInteract(PlayerInteractEvent event) {
      if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
         if (this.consumeHeadsEnabled()) {
            Player player = event.getPlayer();
            if (!player.isSneaking()) {
               ItemStack main = player.getInventory().getItemInMainHand();
               ItemStack off = player.getInventory().getItemInOffHand();
               if (main.getType() == Material.PLAYER_HEAD) {
                  event.setCancelled(true);
                  if (this.canConsumeHead(player)) {
                     this.consumeHead(player, main);
                  }
               } else if (off.getType() == Material.PLAYER_HEAD) {
                  event.setCancelled(true);
                  if (this.canConsumeHead(player)) {
                     this.consumeHead(player, off);
                  }
               }

            }
         }
      }
   }

   private boolean canConsumeHead(Player player) {
      long now = System.currentTimeMillis();
      long last = (Long)this.lastHeadConsumptionTime.getOrDefault(player.getUniqueId(), 0L);
      long cooldownMs = (long)this.headCooldownSeconds() * 1000L;
      if (now - last < cooldownMs) {
         return false;
      } else {
         this.lastHeadConsumptionTime.put(player.getUniqueId(), now);
         player.setCooldown(Material.PLAYER_HEAD, this.headCooldownSeconds() * 20);
         return true;
      }
   }

   private void consumeHead(Player player, ItemStack head) {
      player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_BURP, 1.0F, 1.0F);
      player.playSound(player.getLocation(), Sound.ENTITY_PHANTOM_BITE, 1.0F, 1.0F);
      head.setAmount(head.getAmount() - 1);

      for(PotionEffect effect : this.headEffects()) {
         player.addPotionEffect(effect);
      }

      player.setFoodLevel(Math.min(20, player.getFoodLevel() + 4));
      player.setSaturation(Math.min(20.0F, player.getSaturation() + 4.5F));
      player.getWorld().playEffect(player.getLocation().clone().add((double)0.5F, (double)1.0F, (double)0.5F), Effect.STEP_SOUND, Material.REDSTONE_BLOCK);
      AltarRolesModule.getLangManager().send(player, "vampire.head_consume");
   }

   public void onPlayerLogin(PlayerLoginEvent event) {
      Player player = event.getPlayer();
      AltarRolesModule.getLangManager().send(player, "vampire.set");
      this.applyVampireEffects(player);
   }

   public void onPlayerRespawn(PlayerRespawnEvent event) {
      this.applyVampireEffects(event.getPlayer());
   }

   public void onRoleSet(Player player) {
      AltarRolesModule.getLangManager().send(player, "vampire.set");
      this.applyVampireEffects(player);
   }

   public void onPlayerMove(PlayerMoveEvent event) {
      Player player = event.getPlayer();
      long time = player.getWorld().getTime();
      boolean isDay = time >= 0L && time < 12000L;
      if (isDay) {
         if (this.sunBurnsEnabled()) {
            byte skyLight = player.getLocation().getBlock().getLightFromSky();
            if (skyLight > this.sunBurnSkyLightThreshold() && !player.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE) && player.getFireTicks() == -20 && !this.isRaining(player.getWorld())) {
               player.setFireTicks(1000);
            }
         }

         if (AltarRolesModule.getAbilityStrength() == 2) {
            this.applyEffectList(player, this.dayDebuffEffects(), true);
         }
      } else if (AltarRolesModule.getAbilityStrength() == 2) {
         this.removeEffectList(player, this.dayDebuffEffects());
      }

      this.applyVampireEffects(player);
   }

   public void onEntityDeath(EntityDeathEvent event, Player killer) {
      long time = killer.getWorld().getTime();
      boolean isDay = time >= 0L && time < 12000L;
      if (!isDay) {
         for(PotionEffect effect : this.killEffects()) {
            killer.addPotionEffect(effect);
         }
      }

   }

   public void onPotionEffectChange(EntityPotionEffectEvent event, Player player) {
      if (event.getAction() == org.bukkit.event.entity.EntityPotionEffectEvent.Action.REMOVED || event.getAction() == org.bukkit.event.entity.EntityPotionEffectEvent.Action.CLEARED) {
         PotionEffectType type = event.getModifiedType();
         if (this.shouldProtectEffect(player, type)) {
            event.setCancelled(true);
            this.applyVampireEffects(player);
         }

      }
   }

   private boolean shouldProtectEffect(Player player, PotionEffectType type) {
      PotionEffect current = player.getPotionEffect(type);
      if (current != null && current.getDuration() == -1) {
         long time = player.getWorld().getTime();
         boolean isDay = time >= 0L && time < 12000L;
         if (!isDay) {
            for(PotionEffect e : this.nightBuffEffects()) {
               if (e.getType().equals(type) && current.getAmplifier() == e.getAmplifier()) {
                  return true;
               }
            }
         }

         if (isDay && AltarRolesModule.getAbilityStrength() == 2) {
            for(PotionEffect e : this.dayDebuffEffects()) {
               if (e.getType().equals(type) && current.getAmplifier() == e.getAmplifier()) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private void applyVampireEffects(Player player) {
      long time = player.getWorld().getTime();
      boolean isNight = time >= 12000L || time < 0L;
      if (isNight) {
         this.removeEffectList(player, this.dayDebuffEffects());
         this.applyEffectList(player, this.nightBuffEffects(), false);
      } else {
         this.removeEffectList(player, this.nightBuffEffects());
         if (AltarRolesModule.getAbilityStrength() != 2) {
            this.removeEffectList(player, this.dayDebuffEffects());
         }
      }

   }

   private void applyEffectList(Player player, List<PotionEffect> effects, boolean silent) {
      boolean changed = false;

      for(PotionEffect effect : effects) {
         PotionEffect current = player.getPotionEffect(effect.getType());
         boolean needs = current == null || current.getDuration() == -1 && current.getAmplifier() != effect.getAmplifier();
         if (needs) {
            player.removePotionEffect(effect.getType());
            player.addPotionEffect(effect);
            changed = true;
         }
      }

      if (!silent && changed) {
         AltarRolesModule.getLangManager().send(player, "vampire.night_buff");
         player.playSound(player.getLocation(), Sound.ENTITY_PHANTOM_BITE, 1.0F, 0.65F);
         Fx.spawnParticle((World)player.getWorld(), Particle.SMOKE, player.getLocation().clone().add((double)0.5F, (double)1.0F, (double)0.5F), 10, 0.2, 0.2, 0.2, 0.01);
      }

   }

   private void removeEffectList(Player player, List<PotionEffect> effects) {
      for(PotionEffect effect : effects) {
         PotionEffect current = player.getPotionEffect(effect.getType());
         if (current != null && current.getDuration() == -1) {
            player.removePotionEffect(effect.getType());
         }
      }

   }

   private boolean isRaining(World world) {
      return world.hasStorm() || world.isThundering();
   }
}
