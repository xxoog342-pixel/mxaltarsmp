package net.altarsmp.legendaries;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;

public final class WeaponRegistry {
   private final AltarSMP plugin;
   private YamlConfiguration weaponConfig = new YamlConfiguration();
   private YamlConfiguration weaponDefaults = new YamlConfiguration();
   private final Map<String, Weapon> weapons = new LinkedHashMap();
   public static final String CONFIG_FILE = "weaponconfig.yml";
   public static final String DEFAULTS_FILE = "weaponconfig-defaults.yml";
   public static final Map<String, String> CONFIG_ALIAS = Map.of("bone_blade_rmb", "bone_blade", "frost_scythe_throw", "frost_scythe", "pale_cannon_crazy", "pale_cannon");
   private static final Set<String> GROUPS = Set.of("backstab", "bite", "bleed", "burst", "cage", "cataclysm", "cloak", "cloud", "crater", "cyclone-slash", "dagger", "deep-connection", "earth", "echolocation", "effect", "explosion", "goo", "grappling-hook", "hammer-throw", "hook", "hypersonic-slash", "ice", "infection", "inferno", "infinite-void", "lance", "leap", "max", "meteor-strike", "meter", "mudslide", "night", "nuke", "overflow", "parry", "presence", "ram", "rampage", "ring", "roots", "scatter", "scorching", "shade-soul", "shadows", "shift", "shoot", "shot", "shriek", "sonic-blast", "stab", "stalwart", "stars", "stormcall", "thousand-cuts", "throw", "tightened-grip", "trail", "transform", "unlock", "upgrade", "wrath");
   public static final Map<String, Map<String, Object>> FIXED = Map.ofEntries(Map.entry("copper_pickaxe", Map.ofEntries(Map.entry("pedestal-roll-degrees", 0), Map.entry("size", 1))), Map.entry("amethyst_pickaxe", Map.ofEntries(Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("crafting-recipe", true), Map.entry("max-blocks", 64), Map.entry("max-range", 32), Map.entry("blocks-per-tick", 4))), Map.entry("amethyst_axe", Map.ofEntries(Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("crafting-recipe", true), Map.entry("max-blocks", 128), Map.entry("max-range", 32))), Map.entry("hyperion", Map.ofEntries(Map.entry("lance-ring-sparks", 64), Map.entry("lance-ring-radius", (double)3.0F), Map.entry("scorching-lava-blocks", true), Map.entry("scorching-block", "FIRE"), Map.entry("scorching-requires-arming", true))), Map.entry("shadow_blade", Map.ofEntries(Map.entry("feet-trail-particles", 6), Map.entry("feet-trail-size", 2.8), Map.entry("slash-particles", true), Map.entry("leap-darkness", true), Map.entry("leap-end-impulse", 0.6), Map.entry("dagger-gravity", 0.03), Map.entry("backstab-beam-ticks", 10))), Map.entry("windweaver", Map.ofEntries(Map.entry("burst-charge-particles", 25), Map.entry("leap-min-y", 0.3), Map.entry("burst-crouch-wait-ticks", 10), Map.entry("burst-min-charge-percent", 5))), Map.entry("pure_blade", Map.ofEntries(Map.entry("shade-soul-beam-cube-scale", 0.55), Map.entry("shade-soul-charge-cube-scale", (double)0.75F), Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("shade-soul-charge-zoom", (double)0.5F), Map.entry("cyclone-slash-cut-webs", true), Map.entry("cyclone-slash-cut-plants", true))), Map.entry("eclipse_sword", Map.ofEntries(Map.entry("night-start-tick", 13000), Map.entry("night-end-tick", 23999), Map.entry("stars-model", "altarsmp:items/star"), Map.entry("stars-model-scale", (double)1.0F), Map.entry("stars-aim-assist-degrees", (double)14.0F), Map.entry("stars-count", 10), Map.entry("stars-speed", 1.3), Map.entry("stars-blast-radius", (double)2.5F), Map.entry("stars-knockback", (double)0.25F), Map.entry("stars-field-ticks", 50), Map.entry("stars-field-radius", (double)6.0F), Map.entry("stars-field-density", 6), Map.entry("stars-impact-flash", true), Map.entry("stars-head-sparks", 8), Map.entry("stars-turn-degrees", (double)16.0F), Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("other-dimension-night", false), Map.entry("inferno-wave-ticks", 10), Map.entry("leap-min-charge-seconds", 0.4), Map.entry("leap-min-speed", (double)1.0F), Map.entry("leap-min-lift", 0.3), Map.entry("leap-max-flight-ticks", 100), Map.entry("stars-launch-interval-ticks", 3), Map.entry("stars-launch-phase-ticks", 16), Map.entry("stars-windup-speed", 0.18), Map.entry("stars-acceleration", 0.09), Map.entry("stars-proximity", 1.2), Map.entry("stars-lock-radius", (double)8.0F), Map.entry("stars-max-ticks", 100), Map.entry("stars-reset-hit-delay", true), Map.entry("stars-rise-height", (double)2.0F), Map.entry("stars-head-size", 0.6))), Map.entry("striker", Map.ofEntries(Map.entry("stab-particle-scale", (double)0.5F), Map.entry("stab-orbit-every-ticks", 3), Map.entry("stab-orbit-particle-step", 0.3), Map.entry("stab-orbit-degrees-per-second", (double)120.0F), Map.entry("nuke-firework-particles", 60), Map.entry("show-unbreakable", true), Map.entry("nuke-star-gravity", 0.012), Map.entry("nuke-star-max-ticks", 1200), Map.entry("nuke-rise-height", (double)40.0F), Map.entry("nuke-rise-ticks", 20), Map.entry("nuke-sky-burst", false), Map.entry("nuke-fall-ticks", 16), Map.entry("nuke-star-start-height", (double)40.0F), Map.entry("nuke-impact-count", 40), Map.entry("nuke-center-crater-radius", 15), Map.entry("nuke-center-crater-depth", 6), Map.entry("nuke-crater-height", 8), Map.entry("nuke-crater-jaggedness", 1.6), Map.entry("min-draw", 0.9), Map.entry("stab-beam-below", (double)4.0F), Map.entry("stab-warning-radius", (double)5.0F), Map.entry("stab-warning-fade-in-seconds", 0.1), Map.entry("stab-warning-stay-seconds", (double)1.0F), Map.entry("stab-warning-fade-out-seconds", 0.4), Map.entry("stab-warning-include-shooter", true), Map.entry("stab-orbit-columns", 12), Map.entry("stab-orbit-radius", (double)5.0F), Map.entry("stab-orbit-height", (double)3.5F), Map.entry("stab-orbit-layer-gap", 0.6), Map.entry("stab-orbit-arm-length", 0.3), Map.entry("stab-launch", (double)1.0F))), Map.entry("nuke_remote", Map.ofEntries(Map.entry("dust-particles", 120), Map.entry("show-unbreakable", false), Map.entry("crater-jaggedness", 0.8), Map.entry("columns-per-tick", 300), Map.entry("warning-extra-radius", 25), Map.entry("flash-radius", 240), Map.entry("flash-glyph", "\uf000"), Map.entry("flash-glyph-repeat", 1), Map.entry("flash-stay-ms", 600), Map.entry("flash-fade-ms", 2500), Map.entry("message-only-in-radius", false), Map.entry("message-radius", 107), Map.entry("death-message", "&c%victim% was evaporated by a Nuke"))), Map.entry("dragonrend", Map.ofEntries(Map.entry("slash-particle-points", 14), Map.entry("slash-spark-every", 1), Map.entry("slash-forward-offset", 1.05), Map.entry("hypersonic-slash-bounce-particles", 16), Map.entry("visual-slash-volume", 0.7), Map.entry("visual-slash-pitch", (double)1.0F), Map.entry("show-unbreakable", false), Map.entry("show-attributes", true), Map.entry("hypersonic-slash-min-window-ticks", 5), Map.entry("hypersonic-slash-cone", 0.7), Map.entry("hypersonic-slash-front-distance", 1.2), Map.entry("hypersonic-slash-tick-rate", (double)5.0F), Map.entry("hypersonic-slash-hit-tick-rate", (double)8.0F), Map.entry("hypersonic-slash-min-charge", (double)0.5F), Map.entry("hypersonic-slash-bounce-strength", 0.85), Map.entry("hypersonic-slash-bounce-up", 0.45), Map.entry("hypersonic-slash-target-tick-rate", (double)8.0F), Map.entry("hypersonic-slash-overlay-ticks", 20), Map.entry("slash-length", 3.6), Map.entry("slash-vertical", true))), Map.entry("tidebreaker", Map.ofEntries(Map.entry("stormcall-radius-ring-points", 36), Map.entry("launch-water-points", 24), Map.entry("launch-foam-points", 42), Map.entry("launch-water-height-step", 0.45), Map.entry("foam-particles", 3), Map.entry("thunder-sound", "minecraft:block.dried_ghast.place"), Map.entry("stormcall-cloud-visual-radius", 2.2), Map.entry("stormcall-cloud-visual-height", (double)2.5F), Map.entry("stormcall-cloud-height-offset", (double)10.0F), Map.entry("launch-visual-water-blocks", 5), Map.entry("stormcall-bossbar-title", "Stormcall"), Map.entry("stormcall-impact-delay-ticks", 20), Map.entry("stormcall-ground-trigger-distance", 1.35), Map.entry("stormcall-sky-strike-height", (double)28.0F), Map.entry("stormcall-cloud-density", 96), Map.entry("stormcall-damage-interval-ticks", 10), Map.entry("stormcall-show-radius-ring", true), Map.entry("stormcall-hit-screen-flash", true), Map.entry("stormcall-hit-flash-duration-ticks", 14), Map.entry("looking-up-pitch", (double)-35.0F), Map.entry("launch-charge-ticks", 18), Map.entry("launch-boost-ticks", 16), Map.entry("launch-glow-ticks", 40), Map.entry("launch-no-fall-ticks", 160), Map.entry("launch-max-air-ticks", 120), Map.entry("launch-cobweb-radius", 2.2), Map.entry("launch-water-rings", 4), Map.entry("launch-water-radius", 0.7), Map.entry("launch-physical-water-ticks", 7), Map.entry("launch-physical-water-life-ticks", 8), Map.entry("launch-foam-speed", 0.34), Map.entry("landing-shockwave-frames", 18), Map.entry("landing-shockwave-interval-ticks", 1), Map.entry("landing-shockwave-start-radius", (double)1.0F), Map.entry("landing-push-strength", 0.95), Map.entry("landing-lift-strength", 0.28), Map.entry("landing-wave-height-blocks", 2), Map.entry("landing-water-life-ticks", 8), Map.entry("landing-water-density", (double)6.5F), Map.entry("charge-ticks", 20), Map.entry("length", 16), Map.entry("half-width", 1), Map.entry("max-height", 4), Map.entry("constant-wave-height", false), Map.entry("step-every-blocks", 2), Map.entry("step-delay-ticks", 2), Map.entry("active-slices", 6), Map.entry("foam-outward-speed", 0.85), Map.entry("foam-forward-speed", (double)0.0F), Map.entry("push-strength", (double)2.25F), Map.entry("lift-strength", 0.18), Map.entry("direction-cardinal-snap-threshold", 0.16), Map.entry("hit-mode", "pull"), Map.entry("pull-near-multiplier", (double)0.25F), Map.entry("pull-far-multiplier", (double)1.0F))), Map.entry("ancient_blade", Map.ofEntries(Map.entry("presence-mark-ring-points", 28), Map.entry("slash-particles", true), Map.entry("show-unbreakable", false), Map.entry("show-attributes", true), Map.entry("echolocation-swirl-ticks", 40), Map.entry("echolocation-swirl-max-radius", 4.8), Map.entry("presence-warmup-ticks", 40), Map.entry("presence-hit-window-ticks", 100), Map.entry("presence-darkness-ticks", 200), Map.entry("presence-mark-ring-interval-ticks", 8), Map.entry("presence-mark-ring-radius", 0.55), Map.entry("cataclysm-launch-up-velocity", 1.4), Map.entry("cataclysm-lift-ticks", 10), Map.entry("cataclysm-projectile-gravity", 0.012), Map.entry("cataclysm-projectile-max-ticks", 240), Map.entry("cataclysm-sculk-restore-ticks", 100), Map.entry("cataclysm-split-count", 10), Map.entry("cataclysm-split-steps", 18))), Map.entry("bow_of_deception", Map.ofEntries(Map.entry("show-unbreakable", false), Map.entry("show-attributes", false), Map.entry("hold-seconds", 1.6), Map.entry("use-animation", "EAT"), Map.entry("consume-particles", true), Map.entry("drop-held-item", true), Map.entry("drop-armor", true))), Map.entry("vulcan", Map.ofEntries(Map.entry("wrath-recoil", (double)1.0F), Map.entry("wrath-gravity", 0.01))), Map.entry("frost_scythe", Map.ofEntries(Map.entry("trigger", "SWAP_HAND"), Map.entry("throw-gravity", 0.002))), Map.entry("bloodlust", Map.ofEntries(Map.entry("bleed-interval", 15), Map.entry("trail-exit-velocity", (double)1.5F))), Map.entry("nightpiercer", Map.ofEntries(Map.entry("bite-requires-swing", false), Map.entry("bite-cone-radians", 0.8), Map.entry("bite-scale", (double)1.0F), Map.entry("bite-arch", (double)0.0F), Map.entry("transform-bats", 12))), Map.entry("crazy_slots", Map.ofEntries(Map.entry("show-unbreakable", true))), Map.entry("pale_cannon", Map.ofEntries(Map.entry("show-unbreakable", true), Map.entry("shot-gravity", 0.03))), Map.entry("copper_helmet", Map.ofEntries(Map.entry("visible-only-to-wearer", true), Map.entry("water-breathing", true))), Map.entry("copper_leggings", Map.ofEntries(Map.entry("death-message", "%victim% was caught in %killer%'s shockwave"))), Map.entry("withered_bone_blade", Map.ofEntries(Map.entry("show-unbreakable", false), Map.entry("goo-count", 48), Map.entry("goo-min-speed", 0.15), Map.entry("goo-max-speed", 0.4), Map.entry("goo-lift", 0.45), Map.entry("goo-angle-jitter", 0.35), Map.entry("goo-start-height", (double)1.0F), Map.entry("kill-goo-count", 8))), Map.entry("paladins_battle_axe", Map.ofEntries(Map.entry("swing-speed-bonus", (double)0.5F), Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("earth-ring-ticks", 1), Map.entry("stalwart-use-raw-damage", true))), Map.entry("cutlass", Map.ofEntries(Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("thousand-cuts-slowness-window-ticks", 10), Map.entry("thousand-cuts-lunge", (double)1.5F))), Map.entry("earth_gauntlet", Map.ofEntries(Map.entry("show-unbreakable", true), Map.entry("show-attributes", true), Map.entry("mudslide-delay-ticks", 13), Map.entry("mud-restore-per-step", 2))), Map.entry("knightfall", Map.ofEntries(Map.entry("show-unbreakable", false), Map.entry("grappling-hook-entity-ray-size", 0.9), Map.entry("chain-segment-length", 0.22), Map.entry("hammer-throw-turning-delay-ticks", 15), Map.entry("upgrade-1-ability", "Bat Hook"), Map.entry("upgrade-2-ability", "Hammer Throw"))), Map.entry("echo", Map.ofEntries(Map.entry("show-unbreakable", false), Map.entry("show-attributes", false), Map.entry("sonic-blast-charge-ticks", 30), Map.entry("sonic-blast-flight-ticks", 30), Map.entry("sonic-blast-recoil", (double)1.0F), Map.entry("tunnel-width", (double)2.5F), Map.entry("tunnel-height", (double)3.5F), Map.entry("destroy-containers", false))), Map.entry("wither_symbiote", Map.ofEntries(Map.entry("show-unbreakable", false), Map.entry("show-attributes", true), Map.entry("infection-pass-radius", (double)2.5F), Map.entry("infection-pass-lock-ticks", 40), Map.entry("infection-detonation-delay-ticks", 10), Map.entry("infection-detonation-tick-rate", (double)5.0F), Map.entry("infection-detonation-overlay-peak", 0.9), Map.entry("infection-detonation-overlay-ticks", 40), Map.entry("infection-overlay-base", 0.05), Map.entry("infection-overlay-beat", 0.18), Map.entry("rampage-hit-bonus-lockout-ticks", 10), Map.entry("rampage-saturation-drain-per-second", (double)0.75F), Map.entry("rampage-web-break-radius", (double)2.25F), Map.entry("rampage-exit-effect-ticks", 120), Map.entry("rampage-exit-health-loss", (double)3.0F), Map.entry("rampage-exit-damage-ticks", 6))), Map.entry("omen", Map.ofEntries(Map.entry("show-unbreakable", false), Map.entry("show-attributes", true), Map.entry("vault.cooldown-title", "&e&lOmen Vault"), Map.entry("vault.beam-start-height", 1.15), Map.entry("vault.beam-start-offset", (double)0.75F), Map.entry("vault.flash-rgb", 7139980), Map.entry("vault.star-radius", (double)3.0F), Map.entry("vault.star-particles-per-step", 1), Map.entry("vault.star-duration-ticks", 2), Map.entry("vault.ring-points", 48), Map.entry("vault.star-show-ticks", 6), Map.entry("vault.star-redraw-ticks", 2), Map.entry("vault.star-above-ring", (double)0.5F), Map.entry("vault.ring-spin", 0.045), Map.entry("vault.ring-height", 0.35), Map.entry("vault.scatter-count", 6), Map.entry("vault.impact-flame-count", 90), Map.entry("vault.impact-wisp-count", 32), Map.entry("conjuring.cooldown-title", "&e&lOminous Conjruing"), Map.entry("conjuring.hitbox", 1.15), Map.entry("conjuring.step", 0.14), Map.entry("conjuring.particles-per-step", 2), Map.entry("conjuring.spread", 0.05), Map.entry("conjuring.belly-offset", -0.7), Map.entry("conjuring.start-offset", 0.6), Map.entry("conjuring.min-attack-cooldown", (double)1.0F), Map.entry("conjuring.shield-break-ticks", 100), Map.entry("conjuring.flash-rgb", 6023920), Map.entry("conjuring.starfield-per-tick", 10), Map.entry("conjuring.starfield-radius", (double)14.0F), Map.entry("conjuring.impact-flame-count", 25))));
   private static final Set<String> SKIP = Set.of("recipes", "ingredients");

   public WeaponRegistry(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void load() {
      this.weapons.clear();
      this.weaponConfig = YamlConfiguration.loadConfiguration(new File(this.plugin.getDataFolder(), "weaponconfig.yml"));
      this.weaponDefaults = new YamlConfiguration();

      try {
         InputStream in = this.plugin.getResource("weaponconfig-defaults.yml");

         try {
            if (in != null) {
               this.weaponDefaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
         } catch (Throwable var5) {
            if (in != null) {
               try {
                  in.close();
               } catch (Throwable var4) {
                  var5.addSuppressed(var4);
               }
            }

            throw var5;
         }

         if (in != null) {
            in.close();
         }
      } catch (IOException ex) {
         this.plugin.getLogger().warning("Could not read weaponconfig-defaults.yml: " + ex.getMessage());
      }

      this.read(new File(this.plugin.getDataFolder(), "weapons.yml"), false);
      this.plugin.getLogger().info("Loaded " + this.weapons.size() + " weapon(s).");
   }

   private void read(File f, boolean keepExisting) {
      if (f.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(f);

         for(String key : y.getKeys(false)) {
            if (!SKIP.contains(key)) {
               ConfigurationSection s = y.getConfigurationSection(key);
               if (s != null && (!keepExisting || !this.weapons.containsKey(key))) {
                  try {
                     this.applyWeaponConfig(key, s);
                     this.weapons.put(key, new Weapon(this.plugin, key, s));
                  } catch (Exception ex) {
                     this.plugin.getLogger().warning("Could not load weapon " + key + ": " + ex.getMessage());
                  }
               }
            }
         }

      }
   }

   private void applyWeaponConfig(String id, ConfigurationSection s) {
      ConfigurationSection st = s.getConfigurationSection("settings");
      if (st == null) {
         st = s.createSection("settings");
      }

      Map<String, Object> fixed = (Map)FIXED.get(CONFIG_ALIAS.getOrDefault(id, id));
      if (fixed != null) {
         Objects.requireNonNull(st);
         fixed.forEach(st::set);
      }

      String section = (String)CONFIG_ALIAS.getOrDefault(id, id);
      applySection(this.weaponConfig.getConfigurationSection(section), st, fixed);
      applySection(this.weaponDefaults.getConfigurationSection(section), st, fixed);
   }

   private static void applySection(ConfigurationSection base, ConfigurationSection st, Map<String, Object> fixed) {
      if (base != null) {
         for(String k : base.getKeys(true)) {
            if (!base.isConfigurationSection(k) && !st.isSet(k) && (fixed == null || !fixed.containsKey(k))) {
               int dot = k.indexOf(46);
               String key = dot > 0 && GROUPS.contains(k.substring(0, dot)) ? k.replace('.', '-') : k;
               if (key.equals(k) || !st.isSet(key) && (fixed == null || !fixed.containsKey(key))) {
                  st.set(key, base.get(k));
               }
            }
         }

      }
   }

   public Weapon get(String id) {
      return id == null ? null : (Weapon)this.weapons.get(id);
   }

   public Collection<Weapon> all() {
      return this.weapons.values();
   }

   public List<String> ids() {
      return List.copyOf(this.weapons.keySet());
   }

   public Weapon fromItem(ItemStack item) {
      if (item != null && !item.getType().isAir() && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         String id = (String)meta.getPersistentDataContainer().get(this.plugin.weaponKey(), PersistentDataType.STRING);
         return id == null ? null : (Weapon)this.weapons.get(id);
      } else {
         return null;
      }
   }

   public boolean modernize(ItemStack item) {
      if (item != null && !item.getType().isAir() && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         if (!meta.hasCustomModelData()) {
            return false;
         } else {
            String id = (String)meta.getPersistentDataContainer().get(this.plugin.weaponKey(), PersistentDataType.STRING);
            Weapon w = id == null ? null : (Weapon)this.weapons.get(id);
            if (w != null && w.itemModel != null) {
               if (!(w.d("day-custom-model-data", (double)-1.0F) >= (double)0.0F) && !(w.d("night-custom-model-data", (double)-1.0F) >= (double)0.0F)) {
                  NamespacedKey model = w.itemModel;
                  if (id.equals("knightfall")) {
                     int lvl = Math.max(1, Math.min(3, (Integer)meta.getPersistentDataContainer().getOrDefault(new NamespacedKey(this.plugin, "knightfall_level"), PersistentDataType.INTEGER, 1)));
                     NamespacedKey k = NamespacedKey.fromString(w.str("level-" + lvl + "-item-model", "altarsmp:weapons/knightfall/lv" + lvl));
                     if (k != null) {
                        model = k;
                     }
                  }

                  item.editMeta((m) -> {
                     m.setItemModel(model);
                     m.setCustomModelDataComponent((CustomModelDataComponent)null);
                  });
                  return true;
               } else {
                  return false;
               }
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public void modernize(Player p) {
      PlayerInventory inv = p.getInventory();
      ItemStack[] contents = inv.getContents();
      boolean any = false;

      for(int i = 0; i < contents.length; ++i) {
         if (this.modernize(contents[i])) {
            inv.setItem(i, contents[i]);
            any = true;
         }
      }

      if (any) {
         p.updateInventory();
      }

   }

   public Weapon held(Player p) {
      return this.fromItem(p.getInventory().getItemInMainHand());
   }
}
