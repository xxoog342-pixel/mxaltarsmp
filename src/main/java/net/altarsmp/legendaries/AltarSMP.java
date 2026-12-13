package net.altarsmp.legendaries;

import com.github.retrooper.packetevents.PacketEvents;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.altarsmp.legendaries.abilities.AmethystToolsAbilities;
import net.altarsmp.legendaries.abilities.AncientBladeAbilities;
import net.altarsmp.legendaries.abilities.BloodlustAbilities;
import net.altarsmp.legendaries.abilities.BoneBladeAbilities;
import net.altarsmp.legendaries.abilities.BowOfDeceptionAbilities;
import net.altarsmp.legendaries.abilities.ContagionSignalAbilities;
import net.altarsmp.legendaries.abilities.CopperArmorAbilities;
import net.altarsmp.legendaries.abilities.CopperPickaxeAbilities;
import net.altarsmp.legendaries.abilities.CopperVisionGlow;
import net.altarsmp.legendaries.abilities.CrazySlotsAbilities;
import net.altarsmp.legendaries.abilities.CutlassAbilities;
import net.altarsmp.legendaries.abilities.DragonrendAbilities;
import net.altarsmp.legendaries.abilities.EarthGauntletAbilities;
import net.altarsmp.legendaries.abilities.EchoAbilities;
import net.altarsmp.legendaries.abilities.EclipseAbilities;
import net.altarsmp.legendaries.abilities.FrostScytheAbilities;
import net.altarsmp.legendaries.abilities.HyperionAbilities;
import net.altarsmp.legendaries.abilities.IllusionAbilities;
import net.altarsmp.legendaries.abilities.KnightfallAbilities;
import net.altarsmp.legendaries.abilities.NightpiercerAbilities;
import net.altarsmp.legendaries.abilities.NukeRemoteAbilities;
import net.altarsmp.legendaries.abilities.OmenAbilities;
import net.altarsmp.legendaries.abilities.PaladinAbilities;
import net.altarsmp.legendaries.abilities.PaleCannonAbilities;
import net.altarsmp.legendaries.abilities.PureBladeAbilities;
import net.altarsmp.legendaries.abilities.ShadowBladeAbilities;
import net.altarsmp.legendaries.abilities.StrikerAbilities;
import net.altarsmp.legendaries.abilities.Stun;
import net.altarsmp.legendaries.abilities.StunPacketGuard;
import net.altarsmp.legendaries.abilities.TidebreakerAbilities;
import net.altarsmp.legendaries.abilities.VisionGlow;
import net.altarsmp.legendaries.abilities.VulcanAbilities;
import net.altarsmp.legendaries.abilities.WindweaverAbilities;
import net.altarsmp.legendaries.abilities.WindweaverFabricatorAbilities;
import net.altarsmp.legendaries.abilities.WitherSymbioteAbilities;
import net.altarsmp.legendaries.abilities.WitheredBoneBladeAbilities;
import net.altarsmp.legendaries.command.AltarAlias;
import net.altarsmp.legendaries.command.AltarCommand;
import net.altarsmp.legendaries.command.RecipeCommands;
import net.altarsmp.legendaries.gui.AltarMenu;
import net.altarsmp.legendaries.gui.RecipeCreatorGui;
import net.altarsmp.legendaries.gui.RecipeMenu;
import net.altarsmp.legendaries.gui.WeaponConfigDialogs;
import net.altarsmp.legendaries.gui.WeaponDialogs;
import net.altarsmp.legendaries.listener.DestroyListener;
import net.altarsmp.legendaries.listener.WeaponListener;
import net.altarsmp.legendaries.pedestal.CreatorGui;
import net.altarsmp.legendaries.pedestal.PedestalListener;
import net.altarsmp.legendaries.pedestal.PedestalManager;
import net.altarsmp.legendaries.recipes.CustomRecipes;
import net.altarsmp.legendaries.session.CraftingSession;
import net.altarsmp.legendaries.trial.BingoTrial;
import net.altarsmp.legendaries.trial.ChestplateTrial;
import net.altarsmp.legendaries.trial.CopperTrialCommand;
import net.altarsmp.legendaries.trial.CopperTrials;
import net.altarsmp.legendaries.trial.LeggingsTrial;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.ModelEngineHook;
import net.altarsmp.legendaries.util.Regions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class AltarSMP extends JavaPlugin {
   public static final int ARCS = 5;
   public static final int[] SEASON_ARCS = new int[]{5, 1};
   private NamespacedKey weaponKey;
   private NamespacedKey ingredientKey;
   private NamespacedKey killsKey;
   private NamespacedKey capTypeKey;
   private NamespacedKey capNameKey;
   private NamespacedKey capPlayerKey;
   private NamespacedKey arrowDmgKey;
   private NamespacedKey arrowFireKey;
   private WeaponRegistry weapons;
   private RecipeBook recipes;
   private CustomRecipes customRecipes;
   private RecipeMenu recipeMenu;
   private RecipeCreatorGui recipeCreator;
   private Cooldowns cooldowns;
   private Regions regions;
   private PedestalManager manager;
   private CreatorGui gui;
   private AltarMenu menu;
   private WeaponDialogs dialogs;
   private WeaponConfigDialogs configDialogs;
   private VulcanAbilities vulcan;
   private FrostScytheAbilities frost;
   private BoneBladeAbilities bone;
   private BloodlustAbilities bloodlust;
   private ShadowBladeAbilities shadow;
   private NightpiercerAbilities nightpiercer;
   private IllusionAbilities illusion;
   private PaladinAbilities paladin;
   private CopperArmorAbilities copper;
   private CopperPickaxeAbilities copperPickaxe;
   private AmethystToolsAbilities amethystTools;
   private CrazySlotsAbilities crazySlots;
   private EclipseAbilities eclipse;
   private KnightfallAbilities knightfall;
   private WindweaverAbilities windweaver;
   private WitherSymbioteAbilities witherSymbiote;
   private HyperionAbilities hyperion;
   private PaleCannonAbilities pale;
   private AncientBladeAbilities ancientBlade;
   private TidebreakerAbilities tidebreaker;
   private OmenAbilities omen;
   private StrikerAbilities striker;
   private NukeRemoteAbilities nukeRemote;
   private CutlassAbilities cutlass;
   private PureBladeAbilities pureBlade;
   private WitheredBoneBladeAbilities witheredBone;
   private EarthGauntletAbilities earthGauntlet;
   private EchoAbilities echo;
   private CopperTrials copperTrials;
   private BingoTrial bingo;
   private LeggingsTrial leggings;
   private ChestplateTrial chestplate;
   private DragonrendAbilities dragonrend;
   private BowOfDeceptionAbilities bowOfDeception;
   private Stun stun;
   private RolesBridge rolesBridge;
   private ContagionSignalAbilities contagion;
   private WindweaverFabricatorAbilities windfab;
   private CraftingSession craftingSession;
   private Object packetGuard;
   private VisionGlow visionGlow;
   private Object visionGlowListener;
   private static final Map<String, String> LEGACY_MODELS = Map.ofEntries(Map.entry("shadow_blade", "altarsmp:weapons/shadow_blade"), Map.entry("windweaver", "altarsmp:weapons/windweaver"), Map.entry("crazy_slots", "altarsmp:weapons/crazy_slots"), Map.entry("paladins_battle_axe", "altarsmp:weapons/paladin_axe"), Map.entry("eclipse_sword", "altarsmp:weapons/eclipse"), Map.entry("striker", "altarsmp:weapons/striker"), Map.entry("pure_blade", "altarsmp:weapons/pure_blade"), Map.entry("earth_gauntlet", "altarsmp:weapons/earth_gauntlet"), Map.entry("withered_bone_blade", "altarsmp:weapons/withered_bone"), Map.entry("cutlass", "altarsmp:weapons/cutlass"), Map.entry("echo", "altarsmp:weapons/echo"), Map.entry("nuke_remote", "altarsmp:weapons/nuke"), Map.entry("knightfall", "altarsmp:weapons/knightfall/lv1"), Map.entry("tidebreaker", "altarsmp:weapons/tidebreaker"), Map.entry("wither_symbiote", "altarsmp:weapons/wither_symbiote"), Map.entry("dragonrend", "altarsmp:weapons/dragonrend"), Map.entry("omen", "altarsmp:weapons/omen"), Map.entry("ancient_blade", "altarsmp:weapons/ancient_blade"), Map.entry("amethyst_pickaxe", "altarsmp:weapons/amethyst_pickaxe"), Map.entry("amethyst_axe", "altarsmp:weapons/amethyst_axe"));
   private static final String LEGACY_COPPER_FILE = "copper_armor.yml";
   private static final String[] COPPER_IDS = new String[]{"copper_helmet", "copper_chestplate", "copper_leggings", "copper_boots", "copper_pickaxe"};

   public static int arcsIn(int season) {
      return SEASON_ARCS[Math.max(1, Math.min(SEASON_ARCS.length, season)) - 1];
   }

   public void onEnable() {
      this.saveDefaultConfig();
      if (this.getConfig().contains("worldguard", true)) {
         this.getConfig().set("worldguard", (Object)null);
         this.saveConfig();
      }

      for(String f : new String[]{"weapons.yml", "weaponconfig.yml", "recipes.yml"}) {
         if (!(new File(this.getDataFolder(), f)).exists()) {
            this.saveResource(f, false);
         }
      }

      Fx.init(this);
      this.absorbLegacyCopperFile();
      this.addMissingDefaults();
      this.weaponKey = new NamespacedKey(this, "weapon");
      this.ingredientKey = new NamespacedKey(this, "ingredient");
      this.killsKey = new NamespacedKey(this, "bloodlust_kills");
      this.capTypeKey = new NamespacedKey(this, "captured_type");
      this.capNameKey = new NamespacedKey(this, "captured_name");
      this.capPlayerKey = new NamespacedKey(this, "captured_player");
      this.arrowDmgKey = new NamespacedKey(this, "arrow_damage");
      this.arrowFireKey = new NamespacedKey(this, "arrow_fire");
      this.weapons = new WeaponRegistry(this);
      this.weapons.load();
      this.recipes = new RecipeBook(this);
      this.recipes.load();
      this.customRecipes = new CustomRecipes(this);
      this.customRecipes.load();
      this.cooldowns = new Cooldowns(this);
      this.regions = new Regions(this);
      this.vulcan = new VulcanAbilities(this);
      this.frost = new FrostScytheAbilities(this);
      this.stun = new Stun(this);
      this.bone = new BoneBladeAbilities(this);
      this.bloodlust = new BloodlustAbilities(this);
      this.shadow = new ShadowBladeAbilities(this);
      this.nightpiercer = new NightpiercerAbilities(this);
      this.illusion = new IllusionAbilities(this);
      this.paladin = new PaladinAbilities(this);
      this.copper = new CopperArmorAbilities(this);
      this.copperPickaxe = new CopperPickaxeAbilities(this);
      this.amethystTools = new AmethystToolsAbilities(this);
      this.amethystTools.registerRecipes();
      this.crazySlots = new CrazySlotsAbilities(this);
      this.eclipse = new EclipseAbilities(this);
      this.knightfall = new KnightfallAbilities(this);
      this.windweaver = new WindweaverAbilities(this);
      this.witherSymbiote = new WitherSymbioteAbilities(this);
      this.hyperion = new HyperionAbilities(this);
      this.pale = new PaleCannonAbilities(this);
      this.ancientBlade = new AncientBladeAbilities(this);
      this.tidebreaker = new TidebreakerAbilities(this);
      this.omen = new OmenAbilities(this);
      this.striker = new StrikerAbilities(this);
      this.nukeRemote = new NukeRemoteAbilities(this);
      this.cutlass = new CutlassAbilities(this);
      this.pureBlade = new PureBladeAbilities(this);
      this.witheredBone = new WitheredBoneBladeAbilities(this);
      this.earthGauntlet = new EarthGauntletAbilities(this);
      this.echo = new EchoAbilities(this);
      this.dragonrend = new DragonrendAbilities(this);
      this.bowOfDeception = new BowOfDeceptionAbilities(this);
      this.copperTrials = new CopperTrials(this);
      this.copperTrials.load();
      this.bingo = new BingoTrial(this);
      this.bingo.load();
      this.leggings = new LeggingsTrial(this);
      this.leggings.load();
      this.chestplate = new ChestplateTrial(this);
      this.chestplate.load();
      this.manager = new PedestalManager(this);
      this.gui = new CreatorGui(this);
      this.manager.load();
      this.dialogs = new WeaponDialogs(this);
      this.configDialogs = new WeaponConfigDialogs(this);
      this.menu = new AltarMenu(this);
      this.recipeMenu = new RecipeMenu(this);
      this.recipeCreator = new RecipeCreatorGui(this);
      this.getServer().getPluginManager().registerEvents(this.stun, this);
      if (this.getServer().getPluginManager().getPlugin("packetevents") != null) {
         try {
            StunPacketGuard guard = new StunPacketGuard(this.stun);
            PacketEvents.getAPI().getEventManager().registerListener(guard);
            this.packetGuard = guard;
            this.getLogger().info("PacketEvents found: stunned players have their attack/use/swing packets blocked.");
            CopperVisionGlow glow = new CopperVisionGlow();
            PacketEvents.getAPI().getEventManager().registerListener(glow);
            this.visionGlow = glow;
            this.visionGlowListener = glow;
            this.getLogger().info("PacketEvents found: Copper Vision's visible-only-to-wearer glow is available.");
         } catch (Throwable t) {
            this.getLogger().warning("Could not hook PacketEvents (" + String.valueOf(t) + "); stun uses Bukkit-only locking.");
         }
      } else {
         this.getLogger().info("PacketEvents not found: stun uses Bukkit-only locking.");
      }

      this.getServer().getPluginManager().registerEvents(new WeaponListener(this), this);
      DestroyListener destroy = new DestroyListener(this);
      this.getServer().getPluginManager().registerEvents(destroy, this);
      destroy.start();
      this.getServer().getPluginManager().registerEvents(new PedestalListener(this), this);
      this.getServer().getPluginManager().registerEvents(this.gui, this);
      this.getServer().getPluginManager().registerEvents(this.menu, this);
      this.getServer().getPluginManager().registerEvents(this.crazySlots, this);
      this.getServer().getPluginManager().registerEvents(this.eclipse, this);
      this.getServer().getPluginManager().registerEvents(this.knightfall, this);
      this.getServer().getPluginManager().registerEvents(this.hyperion, this);
      this.getServer().getPluginManager().registerEvents(this.pale, this);
      this.getServer().getPluginManager().registerEvents(this.ancientBlade, this);
      this.getServer().getPluginManager().registerEvents(this.tidebreaker, this);
      this.getServer().getPluginManager().registerEvents(this.omen, this);
      this.getServer().getPluginManager().registerEvents(this.copper, this);
      this.getServer().getPluginManager().registerEvents(this.copperPickaxe, this);
      this.getServer().getPluginManager().registerEvents(this.amethystTools, this);
      this.getServer().getPluginManager().registerEvents(this.bowOfDeception, this);
      this.getServer().getPluginManager().registerEvents(this.nukeRemote, this);
      this.contagion = new ContagionSignalAbilities(this);
      ModelEngineHook.installBundledBlueprints(this);
      this.getServer().getPluginManager().registerEvents(this.contagion, this);
      this.windfab = new WindweaverFabricatorAbilities(this);
      this.getServer().getPluginManager().registerEvents(this.windfab, this);
      this.craftingSession = new CraftingSession(this);
      this.getServer().getPluginManager().registerEvents(this.craftingSession, this);
      this.getServer().getPluginManager().registerEvents(this.recipeMenu, this);
      this.getServer().getPluginManager().registerEvents(this.customRecipes, this);
      this.getServer().getPluginManager().registerEvents(this.recipeCreator, this);
      this.getServer().getPluginManager().registerEvents(this.copperTrials, this);
      this.getServer().getPluginManager().registerEvents(this.bingo, this);
      this.getServer().getPluginManager().registerEvents(this.leggings, this);
      this.getServer().getPluginManager().registerEvents(this.chestplate, this);
      PluginCommand bingoCmd = this.getCommand("altarbingo");
      if (bingoCmd != null) {
         bingoCmd.setExecutor((sender, command, label, args) -> {
            if (sender instanceof Player bp) {
               this.bingo.open(bp);
            } else {
               sender.sendMessage("Players only.");
            }

            return true;
         });
      }

      PluginCommand trialCmd = this.getCommand("altarcoppertrial");
      if (trialCmd != null) {
         CopperTrialCommand tc = new CopperTrialCommand(this);
         trialCmd.setExecutor(tc);
         trialCmd.setTabCompleter(tc);
      }

      PluginCommand cmd = this.getCommand("altarsmp");
      if (cmd != null) {
         AltarCommand exec = new AltarCommand(this);
         cmd.setExecutor(exec);
         cmd.setTabCompleter(exec);
         AltarAlias.register(exec, this);
      }

      RecipeCommands recipeCmds = new RecipeCommands(this);

      for(String c : new String[]{"altarrecipes", "altarrecipe"}) {
         PluginCommand rc = this.getCommand(c);
         if (rc != null) {
            rc.setExecutor(recipeCmds);
            rc.setTabCompleter(recipeCmds);
         }
      }

      this.getServer().getScheduler().runTask(this, () -> this.manager.spawnAllLoaded());
      this.manager.startTask();
      this.bloodlust.start();
      this.shadow.start();
      this.crazySlots.start();
      this.nightpiercer.start();
      this.paladin.start();
      this.copper.start();
      this.eclipse.start();
      this.knightfall.start();
      this.hyperion.start();
      this.pale.start();
      this.ancientBlade.start();
      this.tidebreaker.start();
      this.omen.start();
      this.copperTrials.start();
      this.bingo.start();
      this.leggings.start();
      this.chestplate.start();
      this.rolesBridge = new RolesBridge(this);
      this.getServer().getScheduler().runTask(this, () -> {
         this.rolesBridge.start();
         this.contagion.load();
         this.windfab.load();
         this.craftingSession.load();
      });
   }

   public RolesBridge roles() {
      return this.rolesBridge;
   }

   public ContagionSignalAbilities contagion() {
      return this.contagion;
   }

   public WindweaverFabricatorAbilities windfab() {
      return this.windfab;
   }

   public CraftingSession craftingSession() {
      return this.craftingSession;
   }

   private void addMissingDefaults() {
      this.mergeMissing("weapons.yml", "", true);
      this.mergeMissing("recipes.yml", "recipes", false);
      this.mergeMissing("recipes.yml", "ingredients", false);
      this.migrateRecipeLore();
      this.migrateWeapons();
      this.moveSettingsToWeaponConfig();
      this.mergeMissing("weaponconfig.yml", "", true);
      this.migrateStrikerSparks();
   }

   private static void copySection(ConfigurationSection src, ConfigurationSection dst) {
      for(String k : src.getKeys(false)) {
         Object v = src.get(k);
         if (v instanceof ConfigurationSection cs) {
            copySection(cs, dst.createSection(k));
         } else {
            dst.set(k, v);
         }
      }

   }

   private boolean mergeDeep(ConfigurationSection def, ConfigurationSection cur, String path, String file) {
      boolean changed = false;

      for(String key : def.getKeys(false)) {
         String full = path.isEmpty() ? key : path + "." + key;
         Object dv = def.get(key);
         if (!cur.contains(key)) {
            if (dv instanceof ConfigurationSection) {
               ConfigurationSection cs = (ConfigurationSection)dv;
               copySection(cs, cur.createSection(key));
            } else {
               cur.set(key, dv);
            }

            this.getLogger().info("Added missing " + full + " to " + file);
            changed = true;
         } else if (dv instanceof ConfigurationSection) {
            ConfigurationSection dcs = (ConfigurationSection)dv;
            Object var13 = cur.get(key);
            if (var13 instanceof ConfigurationSection) {
               ConfigurationSection ccs = (ConfigurationSection)var13;
               if (!key.equals("mobs")) {
                  changed |= this.mergeDeep(dcs, ccs, full, file);
               }
            }
         }
      }

      return changed;
   }

   private void mergeMissing(String file, String section, boolean deep) {
      try {
         InputStream in = this.getResource(file);
         if (in == null) {
            return;
         }

         YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
         File target = new File(this.getDataFolder(), file);
         YamlConfiguration cur = YamlConfiguration.loadConfiguration(target);
         ConfigurationSection from = (ConfigurationSection)(section.isEmpty() ? def : def.getConfigurationSection(section));
         if (from == null) {
            return;
         }

         boolean changed = false;
         if (deep) {
            changed = this.mergeDeep(from, cur, "", file);
         } else {
            for(String key : from.getKeys(false)) {
               String path = section.isEmpty() ? key : section + "." + key;
               if (!cur.contains(path)) {
                  Object v = from.get(key);
                  if (v instanceof ConfigurationSection) {
                     ConfigurationSection cs = (ConfigurationSection)v;
                     copySection(cs, cur.createSection(path));
                  } else {
                     cur.set(path, v);
                  }

                  this.getLogger().info("Added missing " + path + " to " + file);
                  changed = true;
               }
            }
         }

         if (changed) {
            cur.save(target);
         }
      } catch (Exception ex) {
         this.getLogger().warning("Could not merge defaults into " + file + ": " + ex.getMessage());
      }

   }

   private void migrateStrikerSparks() {
      try {
         File cf = new File(this.getDataFolder(), "weaponconfig.yml");
         YamlConfiguration c = YamlConfiguration.loadConfiguration(cf);
         boolean changed = false;
         if (c.getDouble("striker.stab-orbit-height", (double)-1.0F) == (double)9.0F) {
            c.set("striker.stab-orbit-height", (double)3.5F);
            changed = true;
         }

         if (c.getDouble("striker.stab-orbit-layer-gap", (double)-1.0F) == (double)1.5F) {
            c.set("striker.stab-orbit-layer-gap", 0.6);
            changed = true;
         }

         if (c.getDouble("striker.stab-orbit-arm-length", (double)-1.0F) == 0.45) {
            c.set("striker.stab-orbit-arm-length", 0.3);
            changed = true;
         }

         if (c.getDouble("striker.stab-orbit-particle-step", (double)-1.0F) == (double)0.5F) {
            c.set("striker.stab-orbit-particle-step", 0.3);
            changed = true;
         }

         if (c.getInt("withered_bone_blade.goo-count", -1) == 32) {
            c.set("withered_bone_blade.goo-count", 48);
            changed = true;
         }

         if (c.getDouble("dragonrend.infinite-void-tick-rate", (double)-1.0F) == (double)5.0F || c.getDouble("dragonrend.infinite-void-tick-rate", (double)-1.0F) == (double)14.0F) {
            c.set("dragonrend.infinite-void-tick-rate", (double)12.0F);
            changed = true;
         }

         if (c.getInt("striker.nuke-center-crater-depth", -1) == 10 || c.getInt("striker.nuke-center-crater-depth", -1) == 7) {
            c.set("striker.nuke-center-crater-depth", 6);
            changed = true;
         }

         if (c.getDouble("tidebreaker.stormcall.damage", (double)-1.0F) == (double)14.0F) {
            c.set("tidebreaker.stormcall.damage", 9.43);
            changed = true;
         }

         if (changed) {
            c.save(cf);
         }
      } catch (Exception ex) {
         this.getLogger().warning("Could not update Striker spark settings: " + ex.getMessage());
      }

   }

   private void moveSettingsToWeaponConfig() {
      try {
         File wf = new File(this.getDataFolder(), "weapons.yml");
         File cf = new File(this.getDataFolder(), "weaponconfig.yml");
         YamlConfiguration w = YamlConfiguration.loadConfiguration(wf);
         YamlConfiguration c = YamlConfiguration.loadConfiguration(cf);
         boolean changed = false;
         List<String> ids = new ArrayList(w.getKeys(false));
         ids.sort(Comparator.comparing((idx) -> WeaponRegistry.CONFIG_ALIAS.containsKey(idx) ? 1 : 0));

         for(String id : ids) {
            ConfigurationSection st = w.getConfigurationSection(id + ".settings");
            if (st != null) {
               String target = (String)WeaponRegistry.CONFIG_ALIAS.getOrDefault(id, id);
               boolean variant = !target.equals(id);

               for(String k : st.getKeys(true)) {
                  if (!st.isConfigurationSection(k)) {
                     Object v = st.get(k);
                     if (!variant) {
                        c.set(target + "." + k, v);
                     } else if (Objects.equals(c.get(target + "." + k), v)) {
                        w.set(id + ".settings." + k, (Object)null);
                        changed = true;
                     }
                  }
               }

               if (!variant) {
                  w.set(id + ".settings", (Object)null);
                  changed = true;
               }
            }
         }

         if (!c.getBoolean("display-keys-removed", false)) {
            String[][] gone = new String[][]{{"frost_scythe", "throw-scale", "throw-spin", "throw-hide-held"}, {"pale_cannon", "shot-scale"}, {"pale_cannon_crazy", "shot-scale"}, {"hyperion", "lance-style", "lance-material", "lance-item-model", "lance-custom-model-data", "lance-beam-width", "lance-beam-height"}, {"pure_blade", "shade-soul-straight", "shade-soul-item-model", "cyclone-slash-start-scale", "cyclone-slash-min-scale", "cyclone-slash-shrink-ticks", "cyclone-slash-display-ticks", "cyclone-slash-spin-degrees", "cyclone-slash-model", "cyclone-slash-item-model"}, {"paladins_battle_axe", "hologram-scale", "hologram-material", "hologram-item-model"}, {"eclipse_sword", "day-item-model", "night-item-model", "day-custom-model-data", "night-custom-model-data"}, {"striker", "stab-beam-width", "stab-grow-ticks", "stab-grow-start-width", "stab-beam-height", "stab-beam-spin-degrees-per-second", "stab-pole-width", "stab-debris"}, {"dragonrend", "infinite-void-clock-model", "infinite-void-hand-model", "infinite-void-display-scale", "infinite-void-spawn-scale-ticks", "infinite-void-display-y-offset", "infinite-void-hand-lift", "infinite-void-hand-scale", "infinite-void-glow-red", "infinite-void-glow-green", "infinite-void-glow-blue"}};

            for(String[] g : gone) {
               for(int i = 1; i < g.length; ++i) {
                  c.set(g[0] + "." + g[i], (Object)null);
               }
            }

            for(String id : c.getKeys(false)) {
               c.set(id + ".pedestal-roll-degrees", (Object)null);
            }

            c.set("display-keys-removed", true);
            changed = true;
         }

         if (changed) {
            c.save(cf);
            w.save(wf);
            this.getLogger().info("Moved weapon settings from weapons.yml to weaponconfig.yml.");
         }
      } catch (Exception ex) {
         this.getLogger().warning("Could not move weapon settings: " + ex.getMessage());
      }

   }

   private void migrateWeapons() {
      try {
         File target = new File(this.getDataFolder(), "weapons.yml");
         YamlConfiguration cur = YamlConfiguration.loadConfiguration(target);
         boolean changed = false;
         String sbTip = cur.getString("shadow_blade.tooltip-style");
         if ("altarsmp:shadow/shadow".equals(sbTip) || "altarsmp:wither/wither".equals(sbTip)) {
            cur.set("shadow_blade.tooltip-style", "altarsmp:flash/flash");
            changed = true;
         }

         for(String key : cur.getKeys(false)) {
            ConfigurationSection sec = cur.getConfigurationSection(key);
            if (sec != null) {
               for(String gone : new String[]{"season", "arc", "menu-slot"}) {
                  if (sec.contains(gone)) {
                     sec.set(gone, (Object)null);
                     changed = true;
                  }
               }
            }
         }

         List<String> npLore = new ArrayList(cur.getStringList("nightpiercer.lore"));
         if (!npLore.isEmpty() && "&4&oVampiri sunt praedatores noctis ultimi.".equals(npLore.get(0))) {
            npLore.set(0, "&8&oVampiri sunt praedatores noctis ultimi.");
            cur.set("nightpiercer.lore", npLore);
            changed = true;
         }

         for(String id : new String[]{"bone_blade", "bloodlust"}) {
            List<String> lore = new ArrayList(cur.getStringList(id + ".lore"));
            boolean lc = false;

            for(int i = 0; i < lore.size(); ++i) {
               String l = ((String)lore.get(i)).replaceAll("(ᴄʀᴏᴜᴄʜ \\+ )ꜰ$", "$1ᴏꜰꜰʜᴀɴᴅ").replaceAll("(&[0-9a-f] )ꜰ$", "$1ᴏꜰꜰʜᴀɴᴅ");
               if (!l.equals(lore.get(i))) {
                  lore.set(i, l);
                  lc = true;
               }
            }

            if (lc) {
               cur.set(id + ".lore", lore);
               changed = true;
            }
         }

         if ("RIGHT_CLICK".equalsIgnoreCase(cur.getString("frost_scythe.settings.trigger", "")) && cur.contains("frost_scythe.settings.throw-charge-ticks")) {
            cur.set("frost_scythe.settings.trigger", "CONSUME");
            cur.set("frost_scythe.settings.hold-seconds", (double)1.0F);
            cur.set("frost_scythe.settings.hold-sound", "none");
            cur.set("frost_scythe.settings.throw-speed", (double)1.5F);

            for(String k : new String[]{"throw-charge-ticks", "throw-return-damage", "return-speed", "throw-range"}) {
               cur.set("frost_scythe.settings." + k, (Object)null);
            }

            changed = true;
         }

         List<String> fsLore = new ArrayList(cur.getStringList("frost_scythe.lore"));
         if (fsLore.contains("&8⌚ 30s &3 ʀᴍʙ") && !cur.getBoolean("frost_scythe.settings.offhand-migrated", false)) {
            for(int i = 0; i < fsLore.size(); ++i) {
               if (((String)fsLore.get(i)).equals("&8⌚ 45s &3 ᴄʀᴏᴜᴄʜ + ʀᴍʙ")) {
                  fsLore.set(i, "&8⌚ 45s &3 ᴄʀᴏᴜᴄʜ + ᴏꜰꜰʜᴀɴᴅ");
               }

               if (((String)fsLore.get(i)).equals("&8⌚ 30s &3 ʀᴍʙ")) {
                  fsLore.set(i, "&8⌚ 30s &3 ᴏꜰꜰʜᴀɴᴅ");
               }
            }

            cur.set("frost_scythe.lore", fsLore);
            cur.set("frost_scythe.settings.trigger", "SWAP_HAND");
            cur.set("frost_scythe.settings.offhand-migrated", true);
            changed = true;
         }

         int cyc = cur.getInt("pure_blade.settings.cyclone-slash-ticks", 30);
         if (cyc == 50 || cyc == 40) {
            cur.set("pure_blade.settings.cyclone-slash-ticks", 30);
            if (cur.getInt("pure_blade.settings.cyclone-slash-shrink-ticks", 30) == 40) {
               cur.set("pure_blade.settings.cyclone-slash-shrink-ticks", 30);
            }

            changed = true;
         }

         if ("NETHERITE_SWORD".equalsIgnoreCase(cur.getString("crazy_slots.material"))) {
            cur.set("crazy_slots.material", "CLAY_BALL");
            changed = true;
         }

         if (cur.contains("eclipse_sword")) {
            if ("altarsmp:wither/wither".equals(cur.getString("eclipse_sword.tooltip-style"))) {
               cur.set("eclipse_sword.tooltip-style", "altarsmp:flash/flash");
               changed = true;
            }

            if (cur.getString("eclipse_sword.display", "").contains("Eclipse Sword")) {
               cur.set("eclipse_sword.display", "&f&lEclipse");
               changed = true;
            }

            if (cur.getStringList("eclipse_sword.lore").contains("&e&lSOLAR INFERNO")) {
               InputStream in = this.getResource("weapons.yml");
               if (in != null) {
                  YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                  cur.set("eclipse_sword.lore", def.getStringList("eclipse_sword.lore"));
                  changed = true;
               }
            }
         }

         if (cur.getInt("damage-rev", 0) < 1) {
            InputStream in = this.getResource("weapons.yml");
            if (in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));

               for(String path : new String[]{"cutlass.settings.thousand-cuts-hit-damage", "earth_gauntlet.settings.meteor-strike-damage", "earth_gauntlet.settings.mudslide-damage", "echo.settings.sonic-blast-damage", "eclipse_sword.settings.inferno-damage", "eclipse_sword.settings.leap-hit-damage", "eclipse_sword.settings.leap-land-damage-max", "eclipse_sword.settings.leap-land-damage-min", "eclipse_sword.settings.stars-damage", "hyperion.settings.lance-center-damage", "hyperion.settings.lance-center-damage-players", "hyperion.settings.lance-radius-damage", "hyperion.settings.lance-radius-damage-players", "hyperion.settings.scorching-damage", "knightfall.settings.grappling-hook-entity-damage", "knightfall.settings.hammer-throw-damage", "nightpiercer.settings.bite-damage", "nightpiercer.settings.transform-damage", "nuke_remote.settings.outer-damage", "paladins_battle_axe.settings.earth-damage", "paladins_battle_axe.settings.earth-direct-damage", "paladins_battle_axe.settings.stalwart-min-shockwave-damage", "pale_cannon.settings.roots-damage", "pale_cannon_crazy.settings.roots-damage", "pure_blade.settings.shade-soul-damage", "shadow_blade.settings.dagger-damage", "striker.settings.nuke-inner-damage", "striker.settings.nuke-outer-damage"}) {
                  if (def.contains(path)) {
                     cur.set(path, def.get(path));
                  }
               }

               cur.set("damage-rev", 1);
               changed = true;
            }
         }

         if (cur.getInt("hyperion-lore-rev", 0) < 1 && cur.contains("hyperion.lore")) {
            InputStream in = this.getResource("weapons.yml");
            if (in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               cur.set("hyperion.lore", def.getStringList("hyperion.lore"));
               cur.set("hyperion-lore-rev", 1);
               changed = true;
            }
         }

         if (cur.getInt("echo-pure-rev", 0) < 1) {
            cur.set("echo.settings.crater-radius", 12);
            cur.set("echo.settings.crater-depth", 7);
            cur.set("echo.settings.crater-second", false);
            cur.set("pure_blade.settings.shade-soul-dust-chance", 0.12);
            cur.set("echo-pure-rev", 1);
            changed = true;
         }

         if (cur.getBoolean("pure_blade.settings.shade-soul-straight", false)) {
            cur.set("pure_blade.settings.shade-soul-straight", false);
            changed = true;
         }

         if (cur.getInt("wither-lore-rev", 0) < 2 && cur.contains("wither_symbiote.lore")) {
            cur.set("wither-lore-rev", 2);
            InputStream in = this.getResource("weapons.yml");
            if (in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               cur.set("wither_symbiote.lore", def.getStringList("wither_symbiote.lore"));
               changed = true;
            }
         }

         if (cur.contains("paladins_battle_axe")) {
            String dn = cur.getString("paladins_battle_axe.display", "");
            if (dn.contains("Paladin's Battle Axe") && !dn.contains("&x")) {
               cur.set("paladins_battle_axe.display", "&x&E&E&B&2&1&5&lP&x&F&0&B&A&2&C&la&x&F&1&C&1&4&4&ll&x&F&3&C&9&5&B&la&x&F&5&D&1&7&3&ld&x&F&7&D&9&8&A&li&x&F&8&E&0&A&1&ln&x&F&A&E&8&B&9&l'&x&F&C&F&0&D&0&ls &f&lB&x&F&D&F&6&E&5&la&x&F&B&E&E&C&B&lt&x&F&9&E&5&B&1&lt&x&F&7&D&D&9&7&ll&x&F&6&D&4&7&D&le &x&F&4&C&C&6&3&lA&x&F&3&C&4&4&9&lx&x&F&1&B&C&2&F&le");
               changed = true;
            }

            List<String> pl = new ArrayList(cur.getStringList("paladins_battle_axe.lore"));
            boolean lc = false;

            for(int i = 0; i < pl.size(); ++i) {
               if (((String)pl.get(i)).equals("&6&lᴇᴀʀᴛʜѕʜᴀᴛᴛᴇʀ")) {
                  pl.set(i, "&x&E&E&B&2&1&5&lᴇ&x&E&F&B&7&2&4&lᴀ&x&F&0&B&C&3&3&lʀ&x&F&1&C&1&4&2&lᴛ&x&F&2&C&6&5&1&lʜ&x&F&3&C&B&6&0&lѕ&x&F&5&C&F&6&E&lʜ&x&F&6&D&4&7&D&lᴀ&x&F&7&D&9&8&C&lᴛ&x&F&8&D&E&9&B&lᴛ&x&F&9&E&3&A&A&lᴇ&x&F&A&E&8&B&9&lʀ");
                  lc = true;
               } else if (((String)pl.get(i)).equals("&6&lѕᴛᴀʟᴡᴀʀᴛ ᴀʙѕᴏʀᴘᴛɪᴏɴ")) {
                  pl.set(i, "&x&E&E&B&2&1&5&lѕ&x&E&F&B&5&1&F&lᴛ&x&E&F&B&8&2&8&lᴀ&x&F&0&B&C&3&2&lʟ&x&F&1&B&F&3&C&lᴡ&x&F&2&C&2&4&5&lᴀ&x&F&2&C&5&4&F&lʀ&x&F&3&C&8&5&9&lᴛ &x&F&4&C&B&6&2&lᴀ&x&F&4&C&F&6&C&lʙ&x&F&5&D&2&7&5&lѕ&x&F&6&D&5&7&F&lᴏ&x&F&6&D&8&8&9&lʀ&x&F&7&D&B&9&2&lᴘ&x&F&8&D&E&9&C&lᴛ&x&F&9&E&2&A&6&lɪ&x&F&9&E&5&A&F&lᴏ&x&F&A&E&8&B&9&lɴ");
                  lc = true;
               }
            }

            if (lc) {
               cur.set("paladins_battle_axe.lore", pl);
               changed = true;
            }
         }

         if ("minecraft:gold".equals(cur.getString("paladins_battle_axe.tooltip-style"))) {
            cur.set("paladins_battle_axe.tooltip-style", "altarsmp:gold/gold");
            changed = true;
         }

         if (cur.getDouble("nightpiercer.settings.bite-heart-loss", (double)4.0F) == (double)2.0F) {
            cur.set("nightpiercer.settings.bite-heart-loss", (double)4.0F);
            changed = true;
         }

         if (cur.isList("nightpiercer.lore")) {
            List<String> nl = new ArrayList(cur.getStringList("nightpiercer.lore"));
            boolean nc = false;

            for(int i = 0; i < nl.size(); ++i) {
               if (((String)nl.get(i)).contains("&f1 heart")) {
                  nl.set(i, ((String)nl.get(i)).replace("&f1 heart", "&f2 hearts"));
                  nc = true;
               }
            }

            if (nc) {
               cur.set("nightpiercer.lore", nl);
               changed = true;
            }
         }

         if (cur.contains("paladins_battle_axe.settings.stalwart-use-raw-damage") && !cur.getBoolean("paladins_battle_axe.settings.stalwart-use-raw-damage")) {
            cur.set("paladins_battle_axe.settings.stalwart-use-raw-damage", true);
            changed = true;
         }

         if (cur.getInt("striker.settings.stab-crater-height", -1) == 5) {
            cur.set("striker.settings.stab-crater-height", 64);
            changed = true;
         }

         String omenTip = cur.getString("omen.tooltip-style", "");
         if ("altarsmp:green/green".equals(omenTip) || "altarsmp:omen/omen".equals(omenTip)) {
            cur.set("omen.tooltip-style", "omen");
            changed = true;
         }

         for(Map.Entry<String, String> en : LEGACY_MODELS.entrySet()) {
            String id = (String)en.getKey();
            if (cur.contains(id + ".custom-model-data")) {
               cur.set(id + ".item-model", en.getValue());
               cur.set(id + ".custom-model-data", (Object)null);
               changed = true;
            }
         }

         if (cur.contains("paladins_battle_axe.settings.hologram-custom-model-data")) {
            cur.set("paladins_battle_axe.settings.hologram-item-model", "altarsmp:items/massive_axe");
            cur.set("paladins_battle_axe.settings.hologram-custom-model-data", (Object)null);
            changed = true;
         }

         double oldCap = cur.getDouble("paladins_battle_axe.settings.stalwart-damage-cap", (double)-1.0F);
         if (oldCap == (double)30.0F || oldCap == (double)35.0F || oldCap == (double)45.0F) {
            cur.set("paladins_battle_axe.settings.stalwart-damage-cap", (double)65.0F);
            changed = true;
         }

         InputStream in = this.getResource("weapons.yml");
         if (in != null) {
            YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));

            for(String id : new String[]{"hyperion", "pale_cannon"}) {
               if (cur.contains(id) && !cur.getString(id + ".display", "").contains("&x")) {
                  cur.set(id + ".display", def.getString(id + ".display"));
                  cur.set(id + ".lore", def.getStringList(id + ".lore"));
                  cur.set(id + ".tooltip-style", def.getString(id + ".tooltip-style"));
                  changed = true;
               }
            }

            List<String> hl = new ArrayList(cur.getStringList("hyperion.lore"));
            if (hl.remove("&7The blade turns to lava where it hits a block or a player.")) {
               cur.set("hyperion.lore", hl);
               changed = true;
            }

            if (cur.contains("hyperion.settings") && !cur.contains("hyperion.settings.scorching-requires-arming")) {
               cur.set("hyperion.settings.scorching-requires-arming", true);
               changed = true;
            }
         }

         if (cur.contains("knightfall")) {
            List<String> kl = new ArrayList(cur.getStringList("knightfall.lore"));

            for(int i = 0; i < kl.size(); ++i) {
               if (((String)kl.get(i)).replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  kl.remove(i);
                  if (i < kl.size() && ((String)kl.get(i)).isEmpty()) {
                     kl.remove(i);
                  }

                  cur.set("knightfall.lore", kl);
                  changed = true;
                  break;
               }
            }
         }

         if (cur.contains("ancient_blade")) {
            boolean stale = false;

            for(String l : cur.getStringList("ancient_blade.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("ancient_blade.lore")) {
                  cur.set("ancient_blade.lore", def.getStringList("ancient_blade.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("cutlass")) {
            boolean stale = false;

            for(String l : cur.getStringList("cutlass.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("cutlass.lore")) {
                  cur.set("cutlass.lore", def.getStringList("cutlass.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("pure_blade")) {
            boolean stale = false;

            for(String l : cur.getStringList("pure_blade.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("pure_blade.lore")) {
                  cur.set("pure_blade.lore", def.getStringList("pure_blade.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("pure_blade.settings")) {
            String[][] fix = new String[][]{{"shade-soul", "altarsmp:items/black_cubes"}, {"cyclone-slash", "altarsmp:items/slashing"}};

            for(String[] f2 : fix) {
               String key = "pure_blade.settings." + f2[0] + "-item-model";
               String curModel = cur.getString(key, "");
               if (curModel == null || curModel.isBlank()) {
                  cur.set(key, f2[1]);
                  changed = true;
               }

               for(String old : new String[]{"-material", "-custom-model-data", "-use-blocks"}) {
                  if (cur.contains("pure_blade.settings." + f2[0] + old)) {
                     cur.set("pure_blade.settings." + f2[0] + old, (Object)null);
                     changed = true;
                  }
               }
            }
         }

         if (cur.contains("withered_bone_blade")) {
            boolean stale = false;

            for(String l : cur.getStringList("withered_bone_blade.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("withered_bone_blade.lore")) {
                  cur.set("withered_bone_blade.lore", def.getStringList("withered_bone_blade.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("withered_bone_blade") && cur.getString("withered_bone_blade.display", "").equals("&l&x&6&E&6&E&6&E&lW&x&7&4&7&4&7&4&li&x&7&B&7&B&7&B&lt&x&8&1&8&1&8&1&lh&x&8&8&8&8&8&8&le&x&8&E&8&E&8&E&lr&x&9&5&9&5&9&5&le&x&9&B&9&B&9&B&ld&x&A&2&A&2&A&2&l &x&A&8&A&8&A&8&lB&x&A&2&A&2&A&2&lo&x&9&B&9&B&9&B&ln&x&9&5&9&5&9&5&le&x&8&E&8&E&8&E&l &x&8&8&8&8&8&8&lB&x&8&1&8&1&8&1&ll&x&7&B&7&B&7&B&la&x&7&4&7&4&7&4&ld&x&6&E&6&E&6&E&le")) {
            cur.set("withered_bone_blade.display", "&l&x&4&8&4&8&4&8&lW&x&4&C&4&C&4&C&li&x&5&0&5&0&5&0&lt&x&5&3&5&3&5&3&lh&x&5&7&5&7&5&7&le&x&5&B&5&B&5&B&lr&x&5&F&5&F&5&F&le&x&6&2&6&2&6&2&ld&x&6&6&6&6&6&6&l &x&6&A&6&A&6&A&lB&x&6&6&6&6&6&6&lo&x&6&2&6&2&6&2&ln&x&5&F&5&F&5&F&le&x&5&B&5&B&5&B&l &x&5&7&5&7&5&7&lB&x&5&3&5&3&5&3&ll&x&5&0&5&0&5&0&la&x&4&C&4&C&4&C&ld&x&4&8&4&8&4&8&le");
            changed = true;
         }

         if (cur.contains("withered_bone_blade")) {
            List<String> wl = cur.getStringList("withered_bone_blade.lore");
            boolean bold = false;

            for(int i = 0; i < wl.size(); ++i) {
               if (((String)wl.get(i)).contains("&f&lSpeed III")) {
                  wl.set(i, ((String)wl.get(i)).replace("&f&lSpeed III", "&fSpeed III"));
                  bold = true;
               }
            }

            if (bold) {
               cur.set("withered_bone_blade.lore", wl);
               changed = true;
            }
         }

         if (cur.contains("withered_bone_blade")) {
            boolean oldLore = false;

            for(String l : cur.getStringList("withered_bone_blade.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").contains("give them Wither V")) {
                  oldLore = true;
               }
            }

            InputStream in2 = this.getResource("weapons.yml");
            if (oldLore && in2 != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in2, StandardCharsets.UTF_8));
               if (def.contains("withered_bone_blade.lore")) {
                  cur.set("withered_bone_blade.lore", def.getStringList("withered_bone_blade.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("hyperion") && cur.getDouble("hyperion.settings.lance-beam-width", (double)0.0F) == 2.6) {
            cur.set("hyperion.settings.lance-beam-width", (double)1.0F);
            changed = true;
         }

         if (cur.contains("earth_gauntlet")) {
            boolean stale = false;

            for(String l : cur.getStringList("earth_gauntlet.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("earth_gauntlet.lore")) {
                  cur.set("earth_gauntlet.lore", def.getStringList("earth_gauntlet.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("echo")) {
            if ("&b&lEcho".equals(cur.getString("echo.display"))) {
               cur.set("echo.display", "&3&lEcho");
               changed = true;
            }

            List<String> el = new ArrayList(cur.getStringList("echo.lore"));
            boolean touched = false;

            for(int i = 0; i < el.size(); ++i) {
               String l = (String)el.get(i);
               if (l.startsWith("&b&l") || l.startsWith("&b[Offhand")) {
                  el.set(i, "&3" + l.substring(2));
                  touched = true;
               }
            }

            if (touched) {
               cur.set("echo.lore", el);
               changed = true;
            }
         }

         if (cur.contains("echo")) {
            boolean stale = false;

            for(String l : cur.getStringList("echo.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("echo.lore")) {
                  cur.set("echo.lore", def.getStringList("echo.lore"));
                  changed = true;
               }
            }
         }

         if (cur.contains("dragonrend")) {
            boolean stale = false;

            for(String l : cur.getStringList("dragonrend.lore")) {
               if (l.replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
                  stale = true;
               }
            }

            InputStream in = this.getResource("weapons.yml");
            if (stale && in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               if (def.contains("dragonrend.lore")) {
                  cur.set("dragonrend.lore", def.getStringList("dragonrend.lore"));
                  changed = true;
               }
            }
         }

         if (changed) {
            cur.save(target);
            this.getLogger().info("Updated weapons.yml (shadow_blade, nightpiercer lore, offhand wording).");
         }
      } catch (Exception ex) {
         this.getLogger().warning("Could not migrate weapons.yml: " + ex.getMessage());
      }

   }

   private void migrateRecipeLore() {
      try {
         File target = new File(this.getDataFolder(), "recipes.yml");
         if (!target.exists()) {
            return;
         }

         YamlConfiguration cur = YamlConfiguration.loadConfiguration(target);
         String fabName = "ingredients.windweaver_fabricator.name";
         if ("<gradient:#4dd0ff:#bdefff:#4dd0ff>&lWindweaver Fabricator".equals(cur.getString(fabName))) {
            cur.set(fabName, "<gradient:#afeffc:#f3fbfc:#afeffc>Windweaver Fabricator");
            cur.save(target);
         }

         String fabModel = "ingredients.windweaver_fabricator.item-model";
         if ("modelengine:windfab/group".equals(cur.getString(fabModel))) {
            cur.set(fabModel, (Object)null);
            cur.save(target);
         }

         String fabLore = "ingredients.windweaver_fabricator.lore";
         List<String> lore = new ArrayList(cur.getStringList(fabLore));
         String windName = this.windweaverDisplayName();
         boolean loreChanged = false;

         for(int i = 0; i < lore.size(); ++i) {
            if ("&7claims the &bWindweaver&7.".equals(lore.get(i))) {
               lore.set(i, "&7claims the " + windName + "&r&7.");
               loreChanged = true;
            }
         }

         if (loreChanged) {
            cur.set(fabLore, lore);
            cur.save(target);
         }

         if (!cur.isConfigurationSection("ingredients.bone_blade_shard") || cur.contains("ingredients.bone_blade_shard.lore")) {
            return;
         }

         cur.set("ingredients.bone_blade_shard.lore", List.of("&7&oPart of the remains of the Bone Blade.", "", "<!italic>&eYou may be able to make something out of this..."));
         cur.save(target);
      } catch (Exception ex) {
         this.getLogger().warning("Could not migrate recipes.yml: " + ex.getMessage());
      }

   }

   private String windweaverDisplayName() {
      String fallback = "<gradient:#afeffc:#f3fbfc:#afeffc>&lᴡɪɴᴅᴡᴇᴀᴠᴇʀ";

      try {
         File f = new File(this.getDataFolder(), "weapons.yml");
         return !f.exists() ? fallback : YamlConfiguration.loadConfiguration(f).getString("windweaver.display", fallback);
      } catch (Exception var3) {
         return fallback;
      }
   }

   private void absorbLegacyCopperFile() {
      File legacy = new File(this.getDataFolder(), "copper_armor.yml");
      if (legacy.exists()) {
         try {
            this.migrateCopper();
            YamlConfiguration from = YamlConfiguration.loadConfiguration(legacy);
            File wf = new File(this.getDataFolder(), "weapons.yml");
            File rf = new File(this.getDataFolder(), "recipes.yml");
            YamlConfiguration w = YamlConfiguration.loadConfiguration(wf);
            YamlConfiguration r = YamlConfiguration.loadConfiguration(rf);
            boolean wc = false;
            boolean rc = false;

            for(String id : COPPER_IDS) {
               if (!w.isConfigurationSection(id) && from.isConfigurationSection(id)) {
                  copySection(from.getConfigurationSection(id), w.createSection(id));
                  wc = true;
               }

               if (!r.contains("recipes." + id) && from.contains("recipes." + id)) {
                  r.set("recipes." + id, from.get("recipes." + id));
                  rc = true;
               }
            }

            if (wc) {
               w.save(wf);
            }

            if (rc) {
               r.save(rf);
            }

            File done = new File(this.getDataFolder(), "copper_armor.yml.migrated");
            if (done.exists()) {
               done.delete();
            }

            if (legacy.renameTo(done)) {
               this.getLogger().info("Moved copper_armor.yml into weapons.yml / weaponconfig.yml / recipes.yml (old file kept as copper_armor.yml.migrated).");
            }
         } catch (Exception ex) {
            this.getLogger().warning("Could not absorb copper_armor.yml: " + ex.getMessage());
         }

      }
   }

   private void migrateCopper() {
      try {
         File target = new File(this.getDataFolder(), "copper_armor.yml");
         if (!target.exists()) {
            return;
         }

         YamlConfiguration cur = YamlConfiguration.loadConfiguration(target);
         boolean changed = false;

         for(String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
            String id = "copper_" + piece;
            if (("minecraft:" + id).equals(cur.getString(id + ".item-model"))) {
               cur.set(id + ".item-model", "custom:" + id);
               changed = true;
            }

            if ("minecraft:copper".equals(cur.getString(id + ".equippable-model"))) {
               cur.set(id + ".equippable-model", "custom:copper");
               changed = true;
            }
         }

         for(String piece : new String[]{"Helmet", "Chestplate", "Leggings", "Boots"}) {
            String key = "copper_" + piece.toLowerCase() + ".display";
            if (cur.isConfigurationSection("copper_" + piece.toLowerCase()) && cur.getString(key, "").equals("<#eb9a5d>Copper " + piece)) {
               cur.set(key, "&x&B&0&6&7&3&6Copper " + piece);
               changed = true;
            }
         }

         String pd = cur.getString("copper_pickaxe.display", "");
         if (cur.isConfigurationSection("copper_pickaxe") && (pd.equals("<#eb9a5d>Copper Pickaxe") || pd.equals("<gradient:#eb9a5d:#fbe3d0>Copper Pickaxe</gradient>"))) {
            cur.set("copper_pickaxe.display", "<gradient:#eb9a5d:#f9cb9e:#eb9a5d>Copper Pickaxe</gradient>");
            changed = true;
         }

         List<Map<?, ?>> pr = cur.getMapList("recipes.copper_pickaxe");
         if (!pr.isEmpty() && "NETHERITE_PICKAXE".equals(String.valueOf(((Map)pr.get(0)).get("item")))) {
            List<Map<String, Object>> real = new ArrayList();
            real.add(Map.of("item", "STICK", "amount", 2));
            real.add(Map.of("item", "TNT", "amount", 2));
            real.add(Map.of("item", "COPPER_INGOT", "amount", 3));
            cur.set("recipes.copper_pickaxe", real);
            changed = true;
         }

         List<Map<?, ?>> hr = cur.getMapList("recipes.copper_helmet");
         boolean oldHelmet = false;

         for(Map<?, ?> m : hr) {
            if ("NETHERITE_HELMET".equals(String.valueOf(m.get("item")))) {
               oldHelmet = true;
            }
         }

         if (oldHelmet) {
            List<Map<String, Object>> nh = new ArrayList();
            nh.add(Map.of("item", "COPPER_BLOCK", "amount", 5));
            nh.add(Map.of("item", "BLAZE_POWDER", "amount", 2));
            nh.add(Map.of("item", "infrared_filter", "amount", 2));
            cur.set("recipes.copper_helmet", nh);
            changed = true;
         }

         List<String> hl = cur.getStringList("copper_helmet.lore");
         if (hl.removeIf((l) -> l.replaceAll("&[0-9a-fk-or]", "").trim().equalsIgnoreCase("Infinite Strength I"))) {
            cur.set("copper_helmet.lore", hl);
            changed = true;
         }

         List<Map<?, ?>> cr = cur.getMapList("recipes.copper_chestplate");
         List<Map<?, ?>> keep = new ArrayList();

         for(Map<?, ?> m : cr) {
            if (!"NETHERITE_CHESTPLATE".equalsIgnoreCase(String.valueOf(m.get("item")))) {
               keep.add(m);
            }
         }

         if (keep.size() != cr.size()) {
            cur.set("recipes.copper_chestplate", keep);
            changed = true;
         }

         if (changed) {
            cur.save(target);
            this.getLogger().info("Updated copper_armor.yml (copper armor is now on the Arc 3 page).");
         }
      } catch (Exception ex) {
         this.getLogger().warning("Could not migrate copper_armor.yml: " + ex.getMessage());
      }

   }

   public void onDisable() {
      if (this.contagion != null) {
         this.contagion.shutdown();
      }

      if (this.windfab != null) {
         this.windfab.shutdown();
      }

      if (this.craftingSession != null) {
         this.craftingSession.shutdown();
      }

      if (this.rolesBridge != null) {
         this.rolesBridge.shutdown();
      }

      if (this.gui != null) {
         this.gui.closeAll();
      }

      if (this.recipeCreator != null) {
         this.recipeCreator.closeAll();
      }

      if (this.manager != null) {
         this.manager.shutdown();
      }

      if (this.stun != null) {
         this.stun.shutdown();
      }

      Object var2 = this.visionGlowListener;
      if (var2 instanceof CopperVisionGlow g) {
         try {
            PacketEvents.getAPI().getEventManager().unregisterListener(g);
         } catch (Throwable var4) {
         }
      }

      var2 = this.packetGuard;
      if (var2 instanceof StunPacketGuard g) {
         try {
            PacketEvents.getAPI().getEventManager().unregisterListener(g);
         } catch (Throwable var3) {
         }
      }

      if (this.copperTrials != null) {
         this.copperTrials.shutdown();
      }

      if (this.bingo != null) {
         this.bingo.shutdown();
      }

      if (this.leggings != null) {
         this.leggings.shutdown();
      }

      if (this.chestplate != null) {
         this.chestplate.shutdown();
      }

      if (this.bloodlust != null) {
         this.bloodlust.shutdown();
      }

      if (this.crazySlots != null) {
         this.crazySlots.shutdown();
      }

      if (this.shadow != null) {
         this.shadow.shutdown();
      }

      if (this.nightpiercer != null) {
         this.nightpiercer.shutdown();
      }

      if (this.paladin != null) {
         this.paladin.shutdown();
      }

      if (this.copper != null) {
         this.copper.shutdown();
      }

      if (this.copperPickaxe != null) {
         this.copperPickaxe.shutdown();
      }

      if (this.amethystTools != null) {
         this.amethystTools.shutdown();
      }

      if (this.eclipse != null) {
         this.eclipse.shutdown();
      }

      if (this.knightfall != null) {
         this.knightfall.shutdown();
      }

      if (this.windweaver != null) {
         this.windweaver.shutdown();
      }

      if (this.witherSymbiote != null) {
         this.witherSymbiote.shutdown();
      }

      if (this.hyperion != null) {
         this.hyperion.shutdown();
      }

      if (this.pale != null) {
         this.pale.shutdown();
      }

      if (this.ancientBlade != null) {
         this.ancientBlade.shutdown();
      }

      if (this.tidebreaker != null) {
         this.tidebreaker.shutdown();
      }

      if (this.omen != null) {
         this.omen.shutdown();
      }

      if (this.striker != null) {
         this.striker.shutdown();
      }

      if (this.nukeRemote != null) {
         this.nukeRemote.shutdown();
      }

      if (this.echo != null) {
         this.echo.shutdown();
      }

      if (this.pureBlade != null) {
         this.pureBlade.shutdown();
      }

      if (this.witheredBone != null) {
         this.witheredBone.shutdown();
      }

      if (this.earthGauntlet != null) {
         this.earthGauntlet.shutdown();
      }

      if (this.dragonrend != null) {
         this.dragonrend.shutdown();
      }

      if (this.illusion != null) {
         this.illusion.shutdown();
      }

      if (this.cooldowns != null) {
         this.cooldowns.clearAll();
      }

      Fx.cleanup();
   }

   public void reloadAll() {
      this.reloadConfig();
      this.weapons.load();
      this.recipes.load();
      this.customRecipes.load();
      this.manager.reloadRecipes();
      if (this.amethystTools != null) {
         this.amethystTools.registerRecipes();
      }

   }

   public ItemStack buildFor(Player player, Weapon w) {
      int kills = "ancient_blade".equals(w.id) ? this.ancientBlade.kills(player) : this.bloodlust.kills(player);
      return w.create(Map.of("%kills%", String.valueOf(kills)), List.of());
   }

   public ItemStack buildFor(Player player, ItemStack stored) {
      Weapon w = this.weapons.fromItem(stored);
      if (w != null) {
         return this.buildFor(player, w);
      } else {
         ItemStack copy = stored.clone();
         copy.setAmount(1);
         return copy;
      }
   }

   public NamespacedKey weaponKey() {
      return this.weaponKey;
   }

   public NamespacedKey ingredientKey() {
      return this.ingredientKey;
   }

   public NamespacedKey killsKey() {
      return this.killsKey;
   }

   public NamespacedKey capTypeKey() {
      return this.capTypeKey;
   }

   public NamespacedKey capNameKey() {
      return this.capNameKey;
   }

   public NamespacedKey capPlayerKey() {
      return this.capPlayerKey;
   }

   public NamespacedKey arrowDmgKey() {
      return this.arrowDmgKey;
   }

   public NamespacedKey arrowFireKey() {
      return this.arrowFireKey;
   }

   public WeaponRegistry weapons() {
      return this.weapons;
   }

   public RecipeBook recipes() {
      return this.recipes;
   }

   public CustomRecipes customRecipes() {
      return this.customRecipes;
   }

   public RecipeMenu recipeMenu() {
      return this.recipeMenu;
   }

   public RecipeCreatorGui recipeCreator() {
      return this.recipeCreator;
   }

   public Cooldowns cooldowns() {
      return this.cooldowns;
   }

   public Regions regions() {
      return this.regions;
   }

   public PedestalManager manager() {
      return this.manager;
   }

   public CreatorGui gui() {
      return this.gui;
   }

   public AltarMenu menu() {
      return this.menu;
   }

   public WeaponDialogs dialogs() {
      return this.dialogs;
   }

   public boolean destroyBlocks() {
      return this.getConfig().getBoolean("legendaries.destroy-blocks", true);
   }

   public WeaponConfigDialogs configDialogs() {
      return this.configDialogs;
   }

   public VulcanAbilities vulcan() {
      return this.vulcan;
   }

   public FrostScytheAbilities frost() {
      return this.frost;
   }

   public BoneBladeAbilities bone() {
      return this.bone;
   }

   public BloodlustAbilities bloodlust() {
      return this.bloodlust;
   }

   public ShadowBladeAbilities shadow() {
      return this.shadow;
   }

   public NightpiercerAbilities nightpiercer() {
      return this.nightpiercer;
   }

   public IllusionAbilities illusion() {
      return this.illusion;
   }

   public PaladinAbilities paladin() {
      return this.paladin;
   }

   public CutlassAbilities cutlass() {
      return this.cutlass;
   }

   public PureBladeAbilities pureBlade() {
      return this.pureBlade;
   }

   public WitheredBoneBladeAbilities witheredBone() {
      return this.witheredBone;
   }

   public EarthGauntletAbilities earthGauntlet() {
      return this.earthGauntlet;
   }

   public EchoAbilities echo() {
      return this.echo;
   }

   public CopperTrials copperTrials() {
      return this.copperTrials;
   }

   public BingoTrial bingo() {
      return this.bingo;
   }

   public LeggingsTrial leggings() {
      return this.leggings;
   }

   public ChestplateTrial chestplate() {
      return this.chestplate;
   }

   public DragonrendAbilities dragonrend() {
      return this.dragonrend;
   }

   public BowOfDeceptionAbilities bowOfDeception() {
      return this.bowOfDeception;
   }

   public CopperArmorAbilities copper() {
      return this.copper;
   }

   public VisionGlow visionGlow() {
      return this.visionGlow;
   }

   public CopperPickaxeAbilities copperPickaxe() {
      return this.copperPickaxe;
   }

   public AmethystToolsAbilities amethystTools() {
      return this.amethystTools;
   }

   public CrazySlotsAbilities crazySlots() {
      return this.crazySlots;
   }

   public EclipseAbilities eclipse() {
      return this.eclipse;
   }

   public KnightfallAbilities knightfall() {
      return this.knightfall;
   }

   public WindweaverAbilities windweaver() {
      return this.windweaver;
   }

   public WitherSymbioteAbilities witherSymbiote() {
      return this.witherSymbiote;
   }

   public HyperionAbilities hyperion() {
      return this.hyperion;
   }

   public PaleCannonAbilities pale() {
      return this.pale;
   }

   public AncientBladeAbilities ancientBlade() {
      return this.ancientBlade;
   }

   public TidebreakerAbilities tidebreaker() {
      return this.tidebreaker;
   }

   public OmenAbilities omen() {
      return this.omen;
   }

   public StrikerAbilities striker() {
      return this.striker;
   }

   public NukeRemoteAbilities nukeRemote() {
      return this.nukeRemote;
   }

   public Stun stun() {
      return this.stun;
   }

   public static Component info(String text) {
      return Component.text(text, NamedTextColor.GREEN);
   }

   public static Component error(String text) {
      return Component.text(text, NamedTextColor.RED);
   }

   public static void send(CommandSender s, Component c) {
      s.sendMessage(c);
   }
}
