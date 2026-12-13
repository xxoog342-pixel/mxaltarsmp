package net.altarsmp.legendaries.roles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class RoleEffectRegistry {
   private final AltarRolesModule plugin;
   private List<PotionEffect> vampireNightBuffs = new ArrayList();
   private List<PotionEffect> vampireNightBuffsStrength2 = new ArrayList();
   private List<PotionEffect> vampireDayDebuffs = new ArrayList();
   private List<PotionEffect> vampireKillEffects = new ArrayList();
   private List<PotionEffect> vampireHeadEffects = new ArrayList();
   private List<PotionEffect> paleRainDebuffs = new ArrayList();
   private List<PotionEffect> paleMossBuffs = new ArrayList();
   private List<PotionEffect> paleRottenFleshEffects = new ArrayList();
   private Set<PotionEffectType> allManagedTypes = new HashSet();

   public RoleEffectRegistry(AltarRolesModule plugin) {
      this.plugin = plugin;
      this.reload();
   }

   public void reload() {
      FileConfiguration cfg = this.plugin.getConfig();
      this.vampireNightBuffs = this.parse(cfg, "Vampire.NightBuffEffects", "Vampire night buffs");
      this.vampireNightBuffsStrength2 = this.parse(cfg, "Vampire.NightBuffEffectsStrength2", "Vampire night buffs (strength 2)");
      this.vampireDayDebuffs = this.parse(cfg, "Vampire.DayDebuffEffects", "Vampire day debuffs");
      this.vampireKillEffects = this.parseTimed(cfg, "Vampire.KillEffects", "Vampire kill effects");
      this.vampireHeadEffects = this.parseTimed(cfg, "Vampire.HeadEffects", "Vampire head effects");
      this.paleRainDebuffs = this.parse(cfg, "PaleRot.RainDebuffEffects", "PaleRot rain debuffs");
      this.paleMossBuffs = this.parse(cfg, "PaleRot.MossBuffEffects", "PaleRot moss buffs");
      this.paleRottenFleshEffects = this.parseTimed(cfg, "PaleRot.RottenFleshEffects", "PaleRot rotten flesh effects");
      if (this.paleRainDebuffs.isEmpty()) {
         this.plugin.getLogger().warning("[RoleEffectRegistry] PaleRot.RainDebuffEffects resolved to nothing — falling back to WEAKNESS 0.");
         this.paleRainDebuffs = Collections.singletonList(new PotionEffect(PotionEffectType.WEAKNESS, -1, 0, false, true));
      }

      this.allManagedTypes = new HashSet();

      for(List<PotionEffect> list : Arrays.asList(this.vampireNightBuffs, this.vampireNightBuffsStrength2, this.vampireDayDebuffs, this.paleRainDebuffs, this.paleMossBuffs)) {
         for(PotionEffect e : list) {
            this.allManagedTypes.add(e.getType());
         }
      }

   }

   public List<PotionEffect> getVampireNightBuffs(int strength) {
      return strength == 2 ? this.vampireNightBuffsStrength2 : this.vampireNightBuffs;
   }

   public List<PotionEffect> getVampireDayDebuffs() {
      return this.vampireDayDebuffs;
   }

   public List<PotionEffect> getVampireKillEffects() {
      return this.vampireKillEffects;
   }

   public List<PotionEffect> getVampireHeadEffects() {
      return this.vampireHeadEffects;
   }

   public List<PotionEffect> getPaleRainDebuffs() {
      return this.paleRainDebuffs;
   }

   public List<PotionEffect> getPaleMossBuffs() {
      return this.paleMossBuffs;
   }

   public List<PotionEffect> getPaleRottenFleshEffects() {
      return this.paleRottenFleshEffects;
   }

   public Set<PotionEffectType> getAllManagedTypes() {
      return Collections.unmodifiableSet(this.allManagedTypes);
   }

   private List<PotionEffect> parse(FileConfiguration cfg, String path, String label) {
      return this.parseEffects(cfg, path, label, -1, false);
   }

   private List<PotionEffect> parseTimed(FileConfiguration cfg, String path, String label) {
      return this.parseEffects(cfg, path, label, 20, true);
   }

   private List<PotionEffect> parseEffects(FileConfiguration cfg, String path, String label, int defaultDuration, boolean timed) {
      List<String> lines = cfg.getStringList(path);
      List<PotionEffect> out = new ArrayList();

      for(String line : lines) {
         String[] parts = line.trim().split("\\s+");
         if (parts.length >= 1) {
            PotionEffectType type = (PotionEffectType)Registry.EFFECT.get(NamespacedKey.minecraft(parts[0].toLowerCase()));
            if (type == null) {
               this.plugin.getLogger().warning("[" + label + "] Unknown potion effect '" + parts[0] + "' in " + path + " — skipping.");
            } else {
               int amplifier = 0;
               if (parts.length >= 2) {
                  try {
                     amplifier = Integer.parseInt(parts[1]);
                  } catch (NumberFormatException var16) {
                     this.plugin.getLogger().warning("[" + label + "] Invalid amplifier '" + parts[1] + "' for " + parts[0] + " — defaulting to 0.");
                  }
               }

               int duration = defaultDuration;
               if (timed && parts.length >= 3) {
                  try {
                     duration = Math.max(1, Integer.parseInt(parts[2]) * 20);
                  } catch (NumberFormatException var15) {
                     this.plugin.getLogger().warning("[" + label + "] Invalid duration seconds '" + parts[2] + "' for " + parts[0] + " — defaulting to " + defaultDuration / 20 + "s.");
                  }
               }

               out.add(new PotionEffect(type, duration, amplifier, false, true));
            }
         }
      }

      return out;
   }
}
