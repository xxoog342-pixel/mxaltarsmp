package net.altarsmp.legendaries.roles;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Logger;
import net.altarsmp.legendaries.roles.commands.AltarRoleCommand;
import net.altarsmp.legendaries.roles.listeners.RoleEventListener;
import net.altarsmp.legendaries.roles.listeners.RoleNameChatListener;
import net.altarsmp.legendaries.roles.mythic.AltarRolesMythicHook;
import net.altarsmp.legendaries.roles.orange.ModCommunicationManager;
import net.altarsmp.legendaries.roles.placeholders.AltarRolesPlaceholders;
import net.altarsmp.legendaries.roles.roles.HumanRole;
import net.altarsmp.legendaries.roles.roles.PaleRole;
import net.altarsmp.legendaries.roles.roles.PlayerRoleClass;
import net.altarsmp.legendaries.roles.roles.VampireRole;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

public class AltarRolesModule {
   private static AltarRolesModule instance;
   private static int abilityStrength = 1;
   private static boolean postRotReveal = false;
   private static Map<PlayerRole, PlayerRoleClass> roleClasses = new EnumMap(PlayerRole.class);
   private static RoleEffectRegistry effectRegistry;
   private static LangManager langManager;
   public static ModCommunicationManager modCommunicationManager;
   private final JavaPlugin host;
   private final File dataFolder;
   private FileConfiguration config;
   private RoleManager roleManager;
   private TeamManager teamManager;
   private RoleEventListener roleListener;
   private RoleNameChatListener chatNameListener;
   private Listener mythicHook;
   private AltarRolesPlaceholders placeholders;
   private boolean enabled;

   public AltarRolesModule(JavaPlugin host) {
      this.host = host;
      this.dataFolder = new File(host.getDataFolder(), "roles");
   }

   public static AltarRolesModule getInstance() {
      return instance;
   }

   public static int getAbilityStrength() {
      return abilityStrength;
   }

   public static void setAbilityStrength(int s) {
      abilityStrength = s;
   }

   public static boolean isPostRotReveal() {
      return postRotReveal;
   }

   public static void setPostRotReveal(boolean v) {
      postRotReveal = v;
   }

   public static Map<PlayerRole, PlayerRoleClass> getRoleClasses() {
      return roleClasses;
   }

   public static RoleEffectRegistry getEffectRegistry() {
      return effectRegistry;
   }

   public static LangManager getLangManager() {
      return langManager;
   }

   public JavaPlugin plugin() {
      return this.host;
   }

   public RoleManager getRoleManager() {
      return this.roleManager;
   }

   public TeamManager getTeamManager() {
      return this.teamManager;
   }

   public Logger getLogger() {
      return this.host.getLogger();
   }

   public File getDataFolder() {
      return this.dataFolder;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public FileConfiguration getConfig() {
      if (this.config == null) {
         this.reloadConfig();
      }

      return this.config;
   }

   public void saveConfig() {
      try {
         this.getConfig().save(new File(this.dataFolder, "config.yml"));
      } catch (IOException e) {
         this.getLogger().severe("Could not save roles/config.yml: " + String.valueOf(e));
      }

   }

   public void reloadConfig() {
      this.saveDefaultConfig();
      this.config = YamlConfiguration.loadConfiguration(new File(this.dataFolder, "config.yml"));
   }

   private void saveDefaultConfig() {
      if (!(new File(this.dataFolder, "config.yml")).exists()) {
         this.saveResource("config.yml", false);
      }

   }

   public void saveResource(String name, boolean replace) {
      File out = new File(this.dataFolder, name);
      if (!out.exists() || replace) {
         if (!this.dataFolder.exists() && !this.dataFolder.mkdirs()) {
            this.getLogger().warning("Cannot create " + String.valueOf(this.dataFolder));
         } else {
            try {
               InputStream in = this.host.getResource("roles/" + name);

               label70: {
                  try {
                     if (in == null) {
                        this.getLogger().warning("Bundled roles/" + name + " is missing from the jar.");
                        break label70;
                     }

                     Files.copy(in, out.toPath(), new CopyOption[]{StandardCopyOption.REPLACE_EXISTING});
                  } catch (Throwable var8) {
                     if (in != null) {
                        try {
                           in.close();
                        } catch (Throwable var7) {
                           var8.addSuppressed(var7);
                        }
                     }

                     throw var8;
                  }

                  if (in != null) {
                     in.close();
                  }

                  return;
               }

               if (in != null) {
                  in.close();
               }

            } catch (IOException e) {
               this.getLogger().warning("Could not save roles/" + name + ": " + String.valueOf(e));
            }
         }
      }
   }

   public void enable() {
      if (!this.enabled) {
         instance = this;
         this.reloadConfig();
         effectRegistry = new RoleEffectRegistry(this);
         this.roleManager = new RoleManager(this);
         this.teamManager = new TeamManager(this);
         this.roleManager.loadRoles();
         langManager = new LangManager(this);
         this.initializeRoleClasses();
         AltarRoleCommand cmd = new AltarRoleCommand(this, this.roleManager);
         PluginCommand pc = this.host.getCommand("altarroles");
         if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
         } else {
            this.getLogger().warning("Command 'altarroles' is not declared in plugin.yml.");
         }

         this.roleListener = new RoleEventListener(this, this.roleManager, roleClasses);
         Bukkit.getPluginManager().registerEvents(this.roleListener, this.host);
         this.chatNameListener = new RoleNameChatListener(this);
         Bukkit.getPluginManager().registerEvents(this.chatNameListener, this.host);
         if (Bukkit.getPluginManager().isPluginEnabled("MythicMobs")) {
            try {
               this.mythicHook = new AltarRolesMythicHook(this);
               Bukkit.getPluginManager().registerEvents(this.mythicHook, this.host);
            } catch (Throwable t) {
               this.mythicHook = null;
               this.getLogger().warning("Could not hook MythicMobs conditions: " + String.valueOf(t));
            }
         }

         modCommunicationManager = new ModCommunicationManager(this);
         modCommunicationManager.initialize();
         if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
               this.placeholders = new AltarRolesPlaceholders(this);
               this.placeholders.register();
            } catch (Throwable t) {
               this.placeholders = null;
               this.getLogger().warning("Could not register PlaceholderAPI expansion: " + String.valueOf(t));
            }
         }

         this.enabled = true;
      }
   }

   public void disable(boolean cleanUp) {
      if (this.enabled) {
         this.enabled = false;

         try {
            this.roleManager.saveRoles();
         } catch (Throwable t) {
            this.getLogger().warning("Could not save roles: " + String.valueOf(t));
         }

         if (modCommunicationManager != null) {
            modCommunicationManager.shutdown();
         }

         if (this.roleListener != null) {
            HandlerList.unregisterAll(this.roleListener);
         }

         if (this.chatNameListener != null) {
            HandlerList.unregisterAll(this.chatNameListener);
         }

         if (this.mythicHook != null) {
            HandlerList.unregisterAll(this.mythicHook);
         }

         if (this.placeholders != null) {
            try {
               this.placeholders.unregister();
            } catch (Throwable var3) {
            }

            this.placeholders = null;
         }

         PluginCommand pc = this.host.getCommand("altarroles");
         if (pc != null) {
            pc.setExecutor((CommandExecutor)null);
            pc.setTabCompleter((TabCompleter)null);
         }

         if (cleanUp) {
            this.cleanUpPlayers();
         }

         if (this.teamManager != null) {
            this.teamManager.shutdown();
         }

         modCommunicationManager = null;
         this.roleListener = null;
         this.chatNameListener = null;
         this.mythicHook = null;
      }
   }

   private void cleanUpPlayers() {
      try {
         for(Player p : Bukkit.getOnlinePlayers()) {
            PlayerRole role = this.roleManager.getPlayerRole(p);
            if (role != null && (role.isVampire() || role.isPale())) {
               for(PotionEffectType type : effectRegistry.getAllManagedTypes()) {
                  p.removePotionEffect(type);
               }
            }
         }

         this.teamManager.clearAllEntries();
      } catch (Throwable t) {
         this.getLogger().fine("Infection clean-up skipped: " + String.valueOf(t));
      }

   }

   private void initializeRoleClasses() {
      roleClasses = new EnumMap(PlayerRole.class);
      VampireRole vampire = new VampireRole();
      PaleRole pale = new PaleRole();
      HumanRole human = new HumanRole();
      roleClasses.put(PlayerRole.TEMP_VAMPIRE, vampire);
      roleClasses.put(PlayerRole.TRUE_VAMPIRE, vampire);
      roleClasses.put(PlayerRole.TEMP_PALE, pale);
      roleClasses.put(PlayerRole.TRUE_PALE, pale);
      roleClasses.put(PlayerRole.HUMAN, human);
      roleClasses.put(PlayerRole.TRUE_HUMAN, human);
   }
}
