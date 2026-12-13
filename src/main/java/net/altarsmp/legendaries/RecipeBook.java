package net.altarsmp.legendaries;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.altarsmp.legendaries.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

public final class RecipeBook {
   private final Map<String, Drop> drops = new LinkedHashMap();
   private final AltarSMP plugin;
   private final Map<String, ConfigurationSection> defs = new LinkedHashMap();
   private final Map<String, ItemStack> overrides = new LinkedHashMap();
   private final Map<String, List<Entry>> recipes = new LinkedHashMap();
   private final File overrideFile;

   public RecipeBook(AltarSMP plugin) {
      this.plugin = plugin;
      this.overrideFile = new File(plugin.getDataFolder(), "ingredients.yml");
   }

   public void load() {
      this.defs.clear();
      this.overrides.clear();
      this.recipes.clear();
      this.drops.clear();
      YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(this.plugin.getDataFolder(), "recipes.yml"));
      ConfigurationSection ing = y.getConfigurationSection("ingredients");
      if (ing != null) {
         for(String k : ing.getKeys(false)) {
            ConfigurationSection s = ing.getConfigurationSection(k);
            if (s != null) {
               this.defs.put(k.toLowerCase(Locale.ROOT), s);
            }
         }
      }

      this.readRecipes(y.getConfigurationSection("recipes"), true);
      ConfigurationSection dr = y.getConfigurationSection("drops");
      if (dr != null) {
         for(String type : dr.getKeys(false)) {
            ConfigurationSection d = dr.getConfigurationSection(type);
            if (d != null) {
               this.drops.put(type.toUpperCase(Locale.ROOT), new Drop(d.getString("item", ""), Math.max(1, d.getInt("amount", 1)), d.getDouble("chance", (double)0.0F)));
            }
         }
      }

      if (this.overrideFile.exists()) {
         YamlConfiguration o = YamlConfiguration.loadConfiguration(this.overrideFile);
         ConfigurationSection sec = o.getConfigurationSection("ingredients");
         if (sec != null) {
            for(String k : sec.getKeys(false)) {
               try {
                  this.overrides.put(k.toLowerCase(Locale.ROOT), ItemStack.deserializeBytes(Base64.getDecoder().decode(sec.getString(k))));
               } catch (Exception ex) {
                  this.plugin.getLogger().warning("Bad saved ingredient '" + k + "': " + ex.getMessage());
               }
            }
         }
      }

   }

   private void readRecipes(ConfigurationSection rec, boolean overwrite) {
      if (rec != null) {
         for(String weaponId : rec.getKeys(false)) {
            if (overwrite || !this.recipes.containsKey(weaponId)) {
               List<Entry> list = new ArrayList();

               for(Map<?, ?> m : rec.getMapList(weaponId)) {
                  Object item = m.get("item");
                  Object amt = m.get("amount");
                  if (item != null) {
                     int var10000;
                     if (amt instanceof Number) {
                        Number n = (Number)amt;
                        var10000 = n.intValue();
                     } else {
                        var10000 = 1;
                     }

                     int a;
                     label42: {
                        a = var10000;
                        Object cons = m.get("consume");
                        if (cons instanceof Boolean) {
                           Boolean b = (Boolean)cons;
                           if (!b) {
                              var10000 = 0;
                              break label42;
                           }
                        }

                        var10000 = 1;
                     }

                     boolean consume = (boolean)var10000;
                     list.add(new Entry(String.valueOf(item), Math.max(1, a), consume));
                  }
               }

               this.recipes.put(weaponId, list);
            }
         }

      }
   }

   public Drop drop(String entityType) {
      return (Drop)this.drops.get(entityType);
   }

   public Set<String> customKeys() {
      return Collections.unmodifiableSet(this.defs.keySet());
   }

   public boolean hasOverride(String key) {
      return this.overrides.containsKey(key.toLowerCase(Locale.ROOT));
   }

   public boolean isCustom(String key) {
      return this.defs.containsKey(key.toLowerCase(Locale.ROOT));
   }

   public List<Entry> entries(String weaponId) {
      return (List)this.recipes.get(weaponId);
   }

   public List<String> recipeIds() {
      return List.copyOf(this.recipes.keySet());
   }

   public List<Boolean> consumeFlags(String id) {
      List<Entry> list = (List)this.recipes.get(id);
      if (list == null) {
         return null;
      } else {
         List<Boolean> out = new ArrayList();

         for(Entry e : list) {
            out.add(e.consume());
         }

         return out;
      }
   }

   public void setOverride(String key, ItemStack item) {
      ItemStack copy = item.clone();
      copy.setAmount(1);
      this.overrides.put(key.toLowerCase(Locale.ROOT), copy);
      YamlConfiguration o = new YamlConfiguration();

      for(Map.Entry<String, ItemStack> e : this.overrides.entrySet()) {
         o.set("ingredients." + (String)e.getKey(), Base64.getEncoder().encodeToString(((ItemStack)e.getValue()).serializeAsBytes()));
      }

      try {
         this.plugin.getDataFolder().mkdirs();
         o.save(this.overrideFile);
      } catch (IOException ex) {
         this.plugin.getLogger().severe("Could not save ingredients.yml: " + ex.getMessage());
      }

   }

   public ItemStack ingredient(String key, int amount) {
      String lower = key.toLowerCase(Locale.ROOT);
      ItemStack base = (ItemStack)this.overrides.get(lower);
      if (base == null && this.defs.containsKey(lower)) {
         base = this.fallback(lower, (ConfigurationSection)this.defs.get(lower));
      }

      if (base == null) {
         Material m = Material.matchMaterial(key);
         if (m == null || m.isAir()) {
            return null;
         }

         base = new ItemStack(m);
      }

      ItemStack out = base.clone();
      out.setAmount(amount);
      return out;
   }

   private ItemStack fallback(String key, ConfigurationSection s) {
      Material m = Material.matchMaterial(s.getString("material", "PAPER"));
      ItemStack item = new ItemStack(m == null ? Material.PAPER : m);
      item.editMeta((meta) -> {
         meta.displayName(Text.parse(s.getString("name", key)));
         List<String> lore = s.getStringList("lore");
         if (!lore.isEmpty()) {
            meta.lore(lore.stream().map(Text::parse).toList());
         }

         String model = s.getString("item-model", "");
         if (!model.isBlank()) {
            NamespacedKey k = NamespacedKey.fromString(model);
            if (k != null) {
               meta.setItemModel(k);
            }
         }

         String style = s.getString("tooltip-style", "");
         if (!style.isBlank()) {
            NamespacedKey k = NamespacedKey.fromString(style);
            if (k != null) {
               meta.setTooltipStyle(k);
            }
         }

         String owner = s.getString("owner", "");
         if (!owner.isBlank() && meta instanceof SkullMeta skull) {
            skull.setPlayerProfile(Bukkit.createProfile(owner));
         }

         int stack = s.getInt("stack-size", 0);
         if (stack > 0 && stack <= 99) {
            meta.setMaxStackSize(stack);
         }

         meta.setUnbreakable(true);
         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ENCHANTS});
         if (s.getBoolean("glint", s.getBoolean("glow", false))) {
            meta.setEnchantmentGlintOverride(true);
         }

         meta.getPersistentDataContainer().set(this.plugin.ingredientKey(), PersistentDataType.STRING, key);
      });
      return item;
   }

   public List<ItemStack> build(String weaponId) {
      List<Entry> list = (List)this.recipes.get(weaponId);
      if (list != null && !list.isEmpty()) {
         List<ItemStack> out = new ArrayList();

         for(Entry e : list) {
            ItemStack it = this.ingredient(e.item(), e.amount());
            if (it == null) {
               this.plugin.getLogger().warning("Recipe '" + weaponId + "': unknown ingredient '" + e.item() + "'");
               return null;
            }

            out.add(it);
         }

         return out;
      } else {
         return null;
      }
   }

   public static record Entry(String item, int amount, boolean consume) {
   }

   public static record Drop(String item, int amount, double chance) {
   }
}
