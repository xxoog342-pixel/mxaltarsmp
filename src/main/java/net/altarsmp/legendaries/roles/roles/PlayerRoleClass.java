package net.altarsmp.legendaries.roles.roles;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public abstract class PlayerRoleClass {
   public void onPlayerInteract(PlayerInteractEvent event) {
   }

   public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
   }

   public void onEntityTargetPlayer(EntityTargetEvent event, Player player) {
   }

   public void onPlayerMove(PlayerMoveEvent event) {
   }

   public void onPlayerLogin(PlayerLoginEvent event) {
   }

   public void onPlayerQuit(PlayerQuitEvent event) {
   }

   public void onEntityDamageByEntity(EntityDamageByEntityEvent event, Player attacker, boolean victimIsPlayer) {
   }

   public void onEntityDeath(EntityDeathEvent event, Player killer) {
   }

   public void onPlayerDeath(PlayerDeathEvent event) {
   }

   public void onPotionEffectChange(EntityPotionEffectEvent event, Player player) {
   }

   public void onPlayerRespawn(PlayerRespawnEvent event) {
   }

   public void onRoleSet(Player player) {
   }

   public void onAbilityStrengthChange(int strength) {
   }
}
