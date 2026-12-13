package net.altarsmp.legendaries.recipes;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.pedestal.ItemUtil;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

public final class CustomRecipes implements Listener {
   private final AltarSMP plugin;
   private final File file;
   private final Map<String, CustomRecipe> recipes = new LinkedHashMap();

   public CustomRecipes(AltarSMP plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "custom-recipes.yml");
   }

   public void load() {
      this.unregisterAll();
      this.recipes.clear();
      if (this.file.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);
         ConfigurationSection sec = y.getConfigurationSection("recipes");
         if (sec != null) {
            for(String name : sec.getKeys(false)) {
               try {
                  ConfigurationSection s = sec.getConfigurationSection(name);
                  if (s != null) {
                     ItemStack result = decode(s.getString("result"));
                     List<ItemStack> ings = new ArrayList();

                     for(String enc : s.getStringList("ingredients")) {
                        ings.add(decode(enc));
                     }

                     ItemStack[] grid = null;
                     if (s.contains("grid")) {
                        grid = new ItemStack[9];
                        List<String> enc = s.getStringList("grid");

                        for(int i = 0; i < 9 && i < enc.size(); ++i) {
                           grid[i] = ((String)enc.get(i)).isEmpty() ? null : decode((String)enc.get(i));
                        }
                     }

                     CustomRecipe cr = new CustomRecipe(name, result, ings, grid, s.getInt("limit", 0), s.getInt("crafted", 0));
                     this.recipes.put(name, cr);
                     this.register(cr);
                  }
               } catch (Exception ex) {
                  this.plugin.getLogger().warning("Could not load recipe " + name + ": " + ex.getMessage());
               }
            }

            this.plugin.getLogger().info("Loaded " + this.recipes.size() + " custom recipe(s).");
         }
      }
   }

   public void save() {
      YamlConfiguration y = new YamlConfiguration();

      for(CustomRecipe r : this.recipes.values()) {
         String base = "recipes." + r.name;
         y.set(base + ".result", encode(r.result));
         List<String> ings = new ArrayList();

         for(ItemStack i : r.ingredients) {
            ings.add(encode(i));
         }

         y.set(base + ".ingredients", ings);
         if (r.grid != null) {
            List<String> g = new ArrayList();

            for(ItemStack i : r.grid) {
               g.add(i == null ? "" : encode(i));
            }

            y.set(base + ".grid", g);
         }

         y.set(base + ".limit", r.limit);
         y.set(base + ".crafted", r.crafted);
      }

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.file);
      } catch (IOException e) {
         this.plugin.getLogger().severe("Could not save custom-recipes.yml: " + e.getMessage());
      }

   }

   private static String encode(ItemStack item) {
      return Base64.getEncoder().encodeToString(item.serializeAsBytes());
   }

   private static ItemStack decode(String s) {
      return ItemStack.deserializeBytes(Base64.getDecoder().decode(s));
   }

   public CustomRecipe get(String name) {
      return name == null ? null : (CustomRecipe)this.recipes.get(name.toLowerCase(Locale.ROOT));
   }

   public Collection<CustomRecipe> all() {
      return this.recipes.values();
   }

   public List<String> names() {
      return List.copyOf(this.recipes.keySet());
   }

   public List<String> altarNames() {
      List<String> out = new ArrayList();

      for(CustomRecipe r : this.recipes.values()) {
         if (!r.crafting()) {
            out.add(r.name);
         }
      }

      return out;
   }

   public void add(CustomRecipe r) {
      this.recipes.put(r.name, r);
      this.register(r);
      this.save();
   }

   public boolean remove(String name) {
      CustomRecipe r = (CustomRecipe)this.recipes.remove(name.toLowerCase(Locale.ROOT));
      if (r != null) {
         this.unregister(r);
         this.save();
      }

      return r != null;
   }

   private NamespacedKey keyFor(String name) {
      return new NamespacedKey(this.plugin, "crafting_" + name.toLowerCase(Locale.ROOT));
   }

   private void unregisterAll() {
      for(CustomRecipe r : this.recipes.values()) {
         this.unregister(r);
      }

   }

   private void unregister(CustomRecipe r) {
      if (r.crafting()) {
         Bukkit.removeRecipe(this.keyFor(r.name));
      }

   }

   private void register(CustomRecipe r) {
      if (r.crafting()) {
         int minR = 3;
         int maxR = -1;
         int minC = 3;
         int maxC = -1;

         for(int i = 0; i < 9; ++i) {
            if (r.grid[i] != null) {
               minR = Math.min(minR, i / 3);
               maxR = Math.max(maxR, i / 3);
               minC = Math.min(minC, i % 3);
               maxC = Math.max(maxC, i % 3);
            }
         }

         if (maxR >= 0) {
            ItemStack out = r.result.clone();
            out.setAmount(1);
            ShapedRecipe sr = new ShapedRecipe(this.keyFor(r.name), out);
            String[] shape = new String[maxR - minR + 1];
            char next = 'A';
            List<Object[]> choices = new ArrayList();

            for(int row = minR; row <= maxR; ++row) {
               StringBuilder sb = new StringBuilder();

               for(int col = minC; col <= maxC; ++col) {
                  ItemStack it = r.grid[row * 3 + col];
                  if (it == null) {
                     sb.append(' ');
                  } else {
                     char c = next++;
                     sb.append(c);
                     choices.add(new Object[]{c, it});
                  }
               }

               shape[row - minR] = sb.toString();
            }

            sr.shape(shape);

            for(Object[] ch : choices) {
               ItemStack it = ((ItemStack)ch[1]).clone();
               it.setAmount(1);
               RecipeChoice choice = (RecipeChoice)(ItemUtil.isPlain(it) ? new RecipeChoice.MaterialChoice(it.getType()) : new RecipeChoice.ExactChoice(it));
               sr.setIngredient((Character)ch[0], choice);
            }

            try {
               Bukkit.removeRecipe(this.keyFor(r.name));
               Bukkit.addRecipe(sr);
            } catch (Exception ex) {
               Logger var22 = this.plugin.getLogger();
               String var10001 = r.name;
               var22.warning("Could not register crafting recipe " + var10001 + ": " + ex.getMessage());
            }

         }
      }
   }

   private CustomRecipe fromRecipe(Recipe rec) {
      if (rec instanceof Keyed k) {
         if (k.getKey().getNamespace().equals(this.plugin.getName().toLowerCase(Locale.ROOT))) {
            String v = k.getKey().getKey();
            if (!v.startsWith("crafting_")) {
               return null;
            }

            return (CustomRecipe)this.recipes.get(v.substring("crafting_".length()));
         }
      }

      return null;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onPrepare(PrepareItemCraftEvent e) {
      CustomRecipe r = e.getRecipe() == null ? null : this.fromRecipe(e.getRecipe());
      if (r != null && r.soldOut()) {
         e.getInventory().setResult((ItemStack)null);
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onCraft(CraftItemEvent e) {
      CustomRecipe r = this.fromRecipe(e.getRecipe());
      if (r != null && r.limited()) {
         if (r.soldOut()) {
            e.setCancelled(true);
         } else if (e.isShiftClick()) {
            e.setCancelled(true);
            e.getWhoClicked().sendMessage(AltarSMP.error("This recipe is limited, craft it with a normal click (one at a time)."));
         } else {
            this.markCrafted(r);
         }
      }
   }

   public boolean canCraft(CustomRecipe r) {
      return !r.soldOut();
   }

   public void markCrafted(CustomRecipe r) {
      ++r.crafted;
      this.save();
   }

   public ItemStack display(CustomRecipe r) {
      ItemStack it = r.result.clone();
      it.setAmount(1);
      if (r.limited()) {
         it.editMeta((m) -> {
            List<Component> lore = new ArrayList();
            if (m.lore() != null) {
               lore.addAll(m.lore());
            }

            lore.add(Text.parse("&fLimit " + r.crafted + "/" + r.limit));
            m.lore(lore);
         });
      }

      return it;
   }
}
