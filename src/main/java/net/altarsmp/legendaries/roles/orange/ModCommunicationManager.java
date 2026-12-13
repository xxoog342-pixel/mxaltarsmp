package net.altarsmp.legendaries.roles.orange;

import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.altarsmp.legendaries.roles.PlayerRole;
import net.altarsmp.legendaries.roles.commands.SetRoleCommand;
import net.altarsmp.legendaries.util.VineOverlay;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameRule;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class ModCommunicationManager implements Listener {
   private final AltarRolesModule plugin;
   private boolean bloodMoonActive = false;
   private boolean eternalNightActive = false;

   public ModCommunicationManager(AltarRolesModule plugin) {
      this.plugin = plugin;
      this.loadState();
   }

   public void initialize() {
      this.plugin.plugin().getServer().getPluginManager().registerEvents(this, this.plugin.plugin());
      if (this.eternalNightActive) {
         this.applyEternalNightState();
      }

      this.plugin.getLogger().info("Event manager initialized: blood moon=" + this.bloodMoonActive + ", eternal night=" + this.eternalNightActive);
   }

   public void shutdown() {
      HandlerList.unregisterAll(this);
   }

   public void reloadState() {
      this.loadState();
   }

   private void loadState() {
      this.bloodMoonActive = this.plugin.getConfig().getBoolean("Events.BloodMoonActive", false);
      this.eternalNightActive = this.plugin.getConfig().getBoolean("Events.EternalNightActive", false);
   }

   private void saveState() {
      this.plugin.getConfig().set("Events.BloodMoonActive", this.bloodMoonActive);
      this.plugin.getConfig().set("Events.EternalNightActive", this.eternalNightActive);
      this.plugin.saveConfig();
   }

   @EventHandler
   public void onPlayerJoin(PlayerJoinEvent event) {
      if (this.eternalNightActive) {
         Bukkit.getScheduler().runTaskLater(this.plugin.plugin(), this::applyEternalNightState, 5L);
      }

   }

   public void startBloodMoon(CommandSender sender) {
      if (this.bloodMoonActive) {
         sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "Blood moon is already active!");
      } else {
         this.bloodMoonActive = true;
         this.saveState();
         AltarRolesModule.setPostRotReveal(true);
         AltarRolesModule.setAbilityStrength(2);
         if (AltarRolesModule.getInstance().getConfig().getBoolean("Events.BloodMoon.AutoRevealPaleRot", true)) {
            AltarRolesModule.getInstance().getConfig().set("PaleRot.Revealed", true);
            AltarRolesModule.getInstance().saveConfig();
            AltarRolesModule.getInstance().getTeamManager().applyRevealForRole(PlayerRole.TEMP_PALE);
            AltarRolesModule.getInstance().getTeamManager().applyRevealForRole(PlayerRole.TRUE_PALE);
            AltarRolesModule.getLangManager().broadcast("event.pale_rot_revealed");
            this.freezeRevealedPaleRots();
         }

         for(World world : Bukkit.getWorlds()) {
            world.setTime(18000L);
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
         }

         AltarRolesModule.getLangManager().broadcast("event.blood_moon_rise");
         this.onBloodMoonStart();
         sender.sendMessage(String.valueOf(ChatColor.GREEN) + "Blood moon started!");
         this.plugin.getLogger().info("Blood moon started by " + sender.getName());
      }
   }

   public void endBloodMoon(CommandSender sender) {
      if (!this.bloodMoonActive) {
         sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "Blood moon is not active!");
      } else {
         this.bloodMoonActive = false;
         this.saveState();
         AltarRolesModule.setAbilityStrength(1);

         for(World world : Bukkit.getWorlds()) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
         }

         AltarRolesModule.getLangManager().broadcast("event.blood_moon_fade");
         sender.sendMessage(String.valueOf(ChatColor.GREEN) + "Blood moon ended!");
         this.plugin.getLogger().info("Blood moon ended by " + sender.getName());
      }
   }

   public void resetBloodMoon(CommandSender sender) {
      this.bloodMoonActive = false;
      this.saveState();
      AltarRolesModule.setAbilityStrength(1);
      AltarRolesModule.setPostRotReveal(false);

      for(World world : Bukkit.getWorlds()) {
         world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
      }

      sender.sendMessage(String.valueOf(ChatColor.GREEN) + "Blood moon effects reset!");
      this.plugin.getLogger().info("Blood moon effects reset by " + sender.getName());
   }

   public void startEternalNight(CommandSender sender) {
      if (this.eternalNightActive) {
         sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "Eternal night is already active!");
      } else {
         AltarRolesModule.setAbilityStrength(2);
         this.eternalNightActive = true;
         this.saveState();
         if (AltarRolesModule.getInstance().getConfig().getBoolean("Events.EternalNight.AutoRevealVampires", true)) {
            AltarRolesModule.getInstance().getConfig().set("Vampire.Revealed", true);
            AltarRolesModule.getInstance().getTeamManager().applyRevealForRole(PlayerRole.TEMP_VAMPIRE);
            AltarRolesModule.getInstance().getTeamManager().applyRevealForRole(PlayerRole.TRUE_VAMPIRE);
            AltarRolesModule.getLangManager().broadcast("event.vampire_revealed");
            AltarRolesModule.getInstance().saveConfig();
         }

         this.applyEternalNightState();
         AltarRolesModule.getLangManager().broadcast("event.eternal_night_start");
         sender.sendMessage(String.valueOf(ChatColor.GREEN) + "Eternal night started!");
         this.plugin.getLogger().info("Eternal night started by " + sender.getName());
      }
   }

   public void endEternalNight(CommandSender sender) {
      if (!this.eternalNightActive) {
         sender.sendMessage(String.valueOf(ChatColor.YELLOW) + "Eternal night is not active!");
      } else {
         AltarRolesModule.setAbilityStrength(1);
         this.eternalNightActive = false;
         this.saveState();

         for(World world : Bukkit.getWorlds()) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
         }

         AltarRolesModule.getLangManager().broadcast("event.eternal_night_end");
         sender.sendMessage(String.valueOf(ChatColor.GREEN) + "Eternal night ended!");
         this.plugin.getLogger().info("Eternal night ended by " + sender.getName());
      }
   }

   private void applyEternalNightState() {
      for(World world : Bukkit.getWorlds()) {
         world.setTime(18000L);
         world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
      }

   }

   private void applyPaleStiffness(Player player) {
      VineOverlay.show(this.plugin.plugin(), player, 140, 30, (double)1.0F, 20);
   }

   private void freezeRevealedPaleRots() {
      for(Player player : Bukkit.getOnlinePlayers()) {
         if (AltarRolesModule.getInstance().getRoleManager().getPlayerRole(player).isPale()) {
            this.applyPaleStiffness(player);
         }
      }

   }

   public boolean isBloodMoonActive() {
      return this.bloodMoonActive;
   }

   public boolean isEternalNightActive() {
      return this.eternalNightActive;
   }

   public void onBloodMoonStart() {
      int nauseaSeconds = AltarRolesModule.getInstance().getConfig().getInt("Events.BloodMoon.MutationNauseaSeconds", 4);
      int darknessSeconds = AltarRolesModule.getInstance().getConfig().getInt("Events.BloodMoon.MutationDarknessSeconds", 4);
      Bukkit.getScheduler().runTaskLater(this.plugin.plugin(), () -> {
         for(final Player player : Bukkit.getOnlinePlayers()) {
            boolean hiddenRot = player.getPersistentDataContainer().has(new NamespacedKey("altarroles", "hidden_rot"));
            PlayerRole role = AltarRolesModule.getInstance().getRoleManager().getPlayerRole(player);
            if (hiddenRot && !role.isPale() && role.isTemporary() && !AltarRolesModule.getInstance().getRoleManager().isUnconvertible(player)) {
               AltarRolesModule.getLangManager().send(player, "conversion.mutation");
               player.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, nauseaSeconds * 20, 0, false, true));
               player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, darknessSeconds * 20, 0, false, true));
               (new BukkitRunnable() {
                  public void run() {
                     if (!player.isOnline()) {
                        this.cancel();
                     } else {
                        AltarRolesModule.getInstance().getRoleManager().setPlayerRole(player, PlayerRole.TEMP_PALE);
                        SetRoleCommand.handleHiddenRot((CommandSender)null, player.getName(), false);
                        ModCommunicationManager.this.applyPaleStiffness(player);
                        this.cancel();
                     }
                  }
               }).runTaskLater(this.plugin.plugin(), (long)Math.max(nauseaSeconds, darknessSeconds) * 20L);
               this.plugin.getLogger().info("Applied blood moon mutation to " + player.getName());
            }
         }

      }, 10L);
   }
}
