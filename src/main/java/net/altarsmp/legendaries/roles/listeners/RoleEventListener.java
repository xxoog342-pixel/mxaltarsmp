package net.altarsmp.legendaries.roles.listeners;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.RoleManager;
import net.altarsmp.legendaries.roles.commands.SetRoleCommand;
import net.altarsmp.legendaries.roles.roles.PlayerRoleClass;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class RoleEventListener implements Listener {
   private final AltarRolesModule plugin;
   private final RoleManager roleManager;
   private final Map<PlayerRole, PlayerRoleClass> roleClasses;
   private final Map<UUID, Long> lastMovementTime = new HashMap();
   private final Map<UUID, Integer> lastBlockCoord = new HashMap();

   public RoleEventListener(AltarRolesModule plugin, RoleManager roleManager, Map<PlayerRole, PlayerRoleClass> roleClasses) {
      this.plugin = plugin;
      this.roleManager = roleManager;
      this.roleClasses = roleClasses;
   }

   private static NamespacedKey hiddenRotKey() {
      return new NamespacedKey("altarroles", "hidden_rot");
   }

   @EventHandler
   public void onPlayerInteract(PlayerInteractEvent event) {
      Player player = event.getPlayer();
      PlayerRole role = this.roleManager.getPlayerRole(player);
      PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
      if (roleClass != null) {
         roleClass.onPlayerInteract(event);
      }

   }

   @EventHandler
   public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
      if (!event.isCancelled()) {
         Player player = event.getPlayer();
         PlayerRole role = this.roleManager.getPlayerRole(player);
         PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
         if (roleClass != null) {
            roleClass.onPlayerItemConsume(event);
         }

      }
   }

   @EventHandler
   public void onEntityTarget(EntityTargetEvent event) {
      if (!event.isCancelled()) {
         Entity var3 = event.getTarget();
         if (var3 instanceof Player) {
            Player player = (Player)var3;
            PlayerRole role = this.roleManager.getPlayerRole(player);
            PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
            if (roleClass != null) {
               roleClass.onEntityTargetPlayer(event, player);
            }
         }

      }
   }

   @EventHandler
   public void onPlayerMove(PlayerMoveEvent event) {
      if (!event.isCancelled()) {
         Player player = event.getPlayer();
         UUID uuid = player.getUniqueId();
         int coord = this.getBlockCoordinate(player);
         int last = (Integer)this.lastBlockCoord.getOrDefault(uuid, -1);
         if (coord != last) {
            long now = System.currentTimeMillis();
            long lastTime = (Long)this.lastMovementTime.getOrDefault(uuid, 0L);
            if (now - lastTime >= 500L) {
               this.lastMovementTime.put(uuid, now);
               this.lastBlockCoord.put(uuid, coord);
               PlayerRole role = this.roleManager.getPlayerRole(player);
               this.handleRottingEffect(player, role);
               PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
               if (roleClass != null) {
                  roleClass.onPlayerMove(event);
               }
            }
         }

      }
   }

   private int getBlockCoordinate(Player player) {
      return player.getLocation().getBlockX() << 16 | player.getLocation().getBlockZ();
   }

   private void handleRottingEffect(Player player, PlayerRole role) {
      boolean onMoss = player.getLocation().getBlock().getType().equals(Material.PALE_MOSS_BLOCK) || player.getLocation().getBlock().getType().equals(Material.PALE_MOSS_CARPET) || player.getLocation().clone().subtract((double)0.0F, (double)1.0F, (double)0.0F).getBlock().getType().equals(Material.PALE_MOSS_BLOCK) || player.getLocation().clone().subtract((double)0.0F, (double)1.0F, (double)0.0F).getBlock().getType().equals(Material.PALE_MOSS_CARPET);
      if (onMoss && role.isTemporary() && !role.isPale() && !player.hasPotionEffect(PotionEffectType.UNLUCK)) {
         player.addPotionEffect(new PotionEffect(PotionEffectType.UNLUCK, -1, 0, false, false));
         AltarRolesModule.getLangManager().send(player, "pale.rotten_aura");
         player.playSound(player, Sound.BLOCK_CREAKING_HEART_FALL, 0.75F, 0.85F);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onjoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();
      this.plugin.getTeamManager().removeFromAllTeams(player);
      PlayerRole role = this.roleManager.getPlayerRole(player);
      PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
      if (roleClass != null && !role.isPale() && role.isTemporary() && AltarRolesModule.getAbilityStrength() == 2 && player.getPersistentDataContainer().has(hiddenRotKey(), PersistentDataType.BOOLEAN) && !AltarRolesModule.getInstance().getRoleManager().isUnconvertible(player)) {
         if (AltarRolesModule.modCommunicationManager.isEternalNightActive()) {
            return;
         }

         AltarRolesModule.getInstance().getRoleManager().setPlayerRole(player, PlayerRole.TEMP_PALE);
         roleClass = (PlayerRoleClass)this.roleClasses.get(PlayerRole.TEMP_PALE);
         role = PlayerRole.TEMP_PALE;
         SetRoleCommand.handleHiddenRot((CommandSender)null, player.getName(), false);
      }

      this.plugin.getTeamManager().updatePlayerTeam(player, role);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onPlayerLogin(PlayerLoginEvent event) {
      Player player = event.getPlayer();
      this.plugin.getTeamManager().removeFromAllTeams(player);
      PlayerRole role = this.roleManager.getPlayerRole(player);
      PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
      if (roleClass != null) {
         boolean hiddenRotConverts = !role.isPale() && role.isTemporary() && AltarRolesModule.getAbilityStrength() == 2 && player.getPersistentDataContainer().has(hiddenRotKey(), PersistentDataType.BOOLEAN) && !AltarRolesModule.getInstance().getRoleManager().isUnconvertible(player);
         if (!hiddenRotConverts) {
            Bukkit.getScheduler().runTaskLater(this.plugin.plugin(), () -> {
               if (player != null) {
                  PlayerRole r = this.roleManager.getPlayerRole(player);
                  PlayerRoleClass rc = (PlayerRoleClass)this.roleClasses.get(r);
                  rc.onPlayerLogin(event);
               }
            }, 20L);
         }

         Bukkit.getScheduler().runTaskLater(this.plugin.plugin(), () -> {
            PlayerRole r = this.roleManager.getPlayerRole(player);
            this.plugin.getTeamManager().updatePlayerTeam(player, r);
            player.getPersistentDataContainer().set(new NamespacedKey("altarroles", "altar_role"), PersistentDataType.STRING, r.toString());
         }, 100L);
      }

   }

   @EventHandler
   public void onPlayerQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();
      UUID uuid = player.getUniqueId();
      this.lastMovementTime.remove(uuid);
      this.lastBlockCoord.remove(uuid);
      PlayerRole role = this.roleManager.getPlayerRole(player);
      PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
      if (roleClass != null) {
         roleClass.onPlayerQuit(event);
      }

   }

   @EventHandler
   public void onPlayerRespawn(PlayerRespawnEvent event) {
      Player player = event.getPlayer();
      UUID uuid = player.getUniqueId();
      this.lastMovementTime.remove(uuid);
      this.lastBlockCoord.remove(uuid);
      PlayerRole role = this.roleManager.getPlayerRole(player);
      PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
      if (roleClass != null) {
         Bukkit.getScheduler().runTaskLater(this.plugin.plugin(), () -> {
            if (player != null) {
               roleClass.onPlayerRespawn(event);
            }

         }, 1L);
      }

   }

   @EventHandler
   public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
      if (!event.isCancelled()) {
         Entity role = event.getDamager();
         if (role instanceof Player) {
            Player damager = (Player)role;
            PlayerRole role = this.roleManager.getPlayerRole(damager);
            PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
            if (roleClass != null) {
               roleClass.onEntityDamageByEntity(event, damager, true);
            }
         }

         role = event.getEntity();
         if (role instanceof Player) {
            Player victim = (Player)role;
            PlayerRole role = this.roleManager.getPlayerRole(victim);
            PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
            if (roleClass != null) {
               roleClass.onEntityDamageByEntity(event, victim, false);
            }
         }

      }
   }

   @EventHandler
   public void onEntityDeath(EntityDeathEvent event) {
      if (!event.isCancelled()) {
         Player killer = event.getEntity().getKiller();
         if (killer != null) {
            PlayerRole role = this.roleManager.getPlayerRole(killer);
            PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
            if (roleClass != null) {
               roleClass.onEntityDeath(event, killer);
            }
         }

      }
   }

   @EventHandler
   public void onPlayerDeath(PlayerDeathEvent event) {
      if (!event.isCancelled()) {
         Player player = event.getEntity();
         PlayerRole role = this.roleManager.getPlayerRole(player);
         PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
         if (roleClass != null) {
            roleClass.onPlayerDeath(event);
         }

         if (player.hasPotionEffect(PotionEffectType.UNLUCK) && AltarRolesModule.getAbilityStrength() == 1) {
            player.getPersistentDataContainer().set(hiddenRotKey(), PersistentDataType.BOOLEAN, true);
         }

         Player killer = player.getKiller();
         if (killer != null && !this.roleManager.isUnconvertible(player)) {
            PlayerRole killerRole = this.roleManager.getPlayerRole(killer);
            if (AltarRolesModule.getAbilityStrength() == 2 && killerRole.isPale() && role.isTemporary() && !role.isPale()) {
               this.roleManager.setPlayerRole(player, PlayerRole.TEMP_PALE);
               AltarRolesModule.getLangManager().send(player, "conversion.to_pale", "player", killer.getName());
            } else if (killerRole.isVampire() && role.isTemporary() && !role.isVampire()) {
               this.roleManager.setPlayerRole(player, PlayerRole.TEMP_VAMPIRE);
               AltarRolesModule.getLangManager().send(player, "conversion.to_vampire", "player", killer.getName());
            }
         }

      }
   }

   @EventHandler
   public void onEntityPotionEffect(EntityPotionEffectEvent event) {
      if (!event.isCancelled()) {
         Entity var3 = event.getEntity();
         if (var3 instanceof Player) {
            Player player = (Player)var3;
            PlayerRole role = this.roleManager.getPlayerRole(player);
            PlayerRoleClass roleClass = (PlayerRoleClass)this.roleClasses.get(role);
            if (roleClass != null) {
               roleClass.onPotionEffectChange(event, player);
            }
         }

      }
   }
}
