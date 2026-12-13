package net.altarsmp.legendaries.roles;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.altarsmp.legendaries.roles.roles.PlayerRoleClass;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class RoleManager {
   private static final NamespacedKey KEY_UNCONVERTIBLE = new NamespacedKey("altarroles", "unconvertible");
   private final AltarRolesModule plugin;
   private final Map<UUID, PlayerRole> playerRoles = new HashMap();
   private final Set<UUID> unconvertiblePlayers = new HashSet();
   private final File rolesFile;
   private FileConfiguration rolesConfig;

   public RoleManager(AltarRolesModule plugin) {
      this.plugin = plugin;
      this.rolesFile = new File(plugin.getDataFolder(), "roles.yml");
      this.rolesConfig = YamlConfiguration.loadConfiguration(this.rolesFile);
   }

   public void loadRoles() {
      if (!this.rolesFile.exists()) {
         try {
            this.plugin.getDataFolder().mkdirs();
            this.rolesFile.createNewFile();
         } catch (IOException e) {
            e.printStackTrace();
            return;
         }
      }

      this.rolesConfig = YamlConfiguration.loadConfiguration(this.rolesFile);
      if (this.rolesConfig.getConfigurationSection("roles") != null) {
         for(String uuidString : this.rolesConfig.getConfigurationSection("roles").getKeys(false)) {
            try {
               UUID uuid = UUID.fromString(uuidString);
               String roleString = this.rolesConfig.getString("roles." + uuidString);
               PlayerRole role = PlayerRole.valueOf(roleString);
               this.playerRoles.put(uuid, role);
            } catch (Exception e) {
               e.printStackTrace();
            }
         }
      }

      for(String uuidString : this.rolesConfig.getStringList("unconvertible")) {
         try {
            this.unconvertiblePlayers.add(UUID.fromString(uuidString));
         } catch (IllegalArgumentException var6) {
         }
      }

      int strength = this.rolesConfig.getInt("abilityStrength", 1);
      AltarRolesModule.setAbilityStrength(strength);
      boolean reveal = this.rolesConfig.getBoolean("postRotReveal", false);
      AltarRolesModule.setPostRotReveal(reveal);
   }

   public void saveRoles() {
      for(Map.Entry<UUID, PlayerRole> entry : this.playerRoles.entrySet()) {
         this.rolesConfig.set("roles." + ((UUID)entry.getKey()).toString(), ((PlayerRole)entry.getValue()).name());
      }

      List<String> list = new ArrayList();

      for(UUID id : this.unconvertiblePlayers) {
         list.add(id.toString());
      }

      this.rolesConfig.set("unconvertible", list);

      try {
         this.rolesConfig.save(this.rolesFile);
      } catch (IOException e) {
         e.printStackTrace();
      }

   }

   public void saveAbilityStrength(int strength) {
      this.rolesConfig.set("abilityStrength", strength);

      try {
         this.rolesConfig.save(this.rolesFile);
      } catch (IOException e) {
         e.printStackTrace();
      }

   }

   public void savePostRotReveal(boolean value) {
      this.rolesConfig.set("postRotReveal", value);

      try {
         this.rolesConfig.save(this.rolesFile);
      } catch (IOException e) {
         e.printStackTrace();
      }

   }

   public void setPlayerRole(UUID uuid, PlayerRole role) {
      this.playerRoles.put(uuid, role);
      this.saveRoles();
      Player player = Bukkit.getPlayer(uuid);
      PlayerRoleClass roleClass = (PlayerRoleClass)AltarRolesModule.getRoleClasses().get(role);
      if (roleClass != null && player != null) {
         for(PotionEffectType type : AltarRolesModule.getEffectRegistry().getAllManagedTypes()) {
            PotionEffect pe = player.getPotionEffect(type);
            if (pe != null && pe.getDuration() == -1) {
               player.removePotionEffect(type);
            }
         }

         roleClass.onRoleSet(player);
      }

      if (player != null) {
         AltarRolesModule.getInstance().getTeamManager().updatePlayerTeam(player, role);
      }

   }

   public void setPlayerRole(Player player, PlayerRole role) {
      this.setPlayerRole(player.getUniqueId(), role);
   }

   public void setPlayerRole(OfflinePlayer player, PlayerRole role) {
      this.setPlayerRole(player.getUniqueId(), role);
   }

   public PlayerRole getPlayerRole(UUID uuid) {
      return (PlayerRole)this.playerRoles.getOrDefault(uuid, PlayerRole.HUMAN);
   }

   public PlayerRole getPlayerRole(Player player) {
      return this.getPlayerRole(player.getUniqueId());
   }

   public PlayerRole getPlayerRole(OfflinePlayer player) {
      return this.getPlayerRole(player.getUniqueId());
   }

   public Map<UUID, PlayerRole> getAllRoles() {
      return new HashMap(this.playerRoles);
   }

   public void removePlayerRole(UUID uuid) {
      this.setPlayerRole(uuid, PlayerRole.HUMAN);
   }

   public void setOfflinePlayerRole(UUID uuid, PlayerRole role) {
      this.rolesConfig.set("roles." + uuid.toString(), role.name());

      try {
         this.rolesConfig.save(this.rolesFile);
      } catch (IOException e) {
         Logger var10000 = this.plugin.getLogger();
         String var10001 = String.valueOf(uuid);
         var10000.warning("Failed to set offline player role for " + var10001 + " to " + role.name());
         e.printStackTrace();
      }

      this.playerRoles.put(uuid, role);
   }

   public void setOfflinePlayerRole(OfflinePlayer player, PlayerRole role) {
      this.setOfflinePlayerRole(player.getUniqueId(), role);
   }

   public void processAllOfflineAndOnlinePlayers(PlayerRole role) {
      this.rolesConfig = YamlConfiguration.loadConfiguration(this.rolesFile);
      if (this.rolesConfig.getConfigurationSection("roles") != null) {
         for(String uuidString : this.rolesConfig.getConfigurationSection("roles").getKeys(false)) {
            try {
               UUID uuid = UUID.fromString(uuidString);
               Player online = Bukkit.getPlayer(uuid);
               if (online == null) {
                  this.setOfflinePlayerRole(uuid, role);
               } else {
                  this.setPlayerRole(online, role);
               }
            } catch (Exception e) {
               this.plugin.getLogger().warning("Failed to process player with UUID: " + uuidString);
               e.printStackTrace();
            }
         }
      }

      for(Player online : Bukkit.getOnlinePlayers()) {
         if (!this.rolesConfig.contains("roles." + String.valueOf(online.getUniqueId()))) {
            this.setPlayerRole(online, role);
         }
      }

   }

   public boolean isUnconvertible(UUID uuid) {
      if (this.unconvertiblePlayers.contains(uuid)) {
         return true;
      } else {
         Player p = Bukkit.getPlayer(uuid);
         return p != null ? p.getPersistentDataContainer().has(KEY_UNCONVERTIBLE, PersistentDataType.BOOLEAN) : false;
      }
   }

   public boolean isUnconvertible(Player player) {
      return this.isUnconvertible(player.getUniqueId());
   }

   public void setUnconvertible(UUID uuid, boolean value) {
      if (value) {
         this.unconvertiblePlayers.add(uuid);
      } else {
         this.unconvertiblePlayers.remove(uuid);
      }

      Player p = Bukkit.getPlayer(uuid);
      if (p != null) {
         if (value) {
            p.getPersistentDataContainer().set(KEY_UNCONVERTIBLE, PersistentDataType.BOOLEAN, true);
         } else {
            p.getPersistentDataContainer().remove(KEY_UNCONVERTIBLE);
         }
      }

      this.saveRoles();
   }

   public void setUnconvertible(Player player, boolean value) {
      this.setUnconvertible(player.getUniqueId(), value);
   }

   public Set<UUID> getUnconvertiblePlayers() {
      return Collections.unmodifiableSet(this.unconvertiblePlayers);
   }
}
