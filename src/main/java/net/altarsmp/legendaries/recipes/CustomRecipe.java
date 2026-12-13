package net.altarsmp.legendaries.recipes;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.inventory.ItemStack;

public final class CustomRecipe {
   public final String name;
   public final ItemStack result;
   public final List<ItemStack> ingredients;
   public final ItemStack[] grid;
   public final int limit;
   public int crafted;

   public CustomRecipe(String name, ItemStack result, List<ItemStack> ingredients, int limit, int crafted) {
      this(name, result, ingredients, (ItemStack[])null, limit, crafted);
   }

   public CustomRecipe(String name, ItemStack result, List<ItemStack> ingredients, ItemStack[] grid, int limit, int crafted) {
      this.name = name;
      this.grid = grid;
      ItemStack r = result.clone();
      r.setAmount(1);
      this.result = r;
      this.ingredients = ingredients;
      this.limit = Math.max(0, Math.min(3, limit));
      this.crafted = Math.max(0, crafted);
   }

   public boolean crafting() {
      return this.grid != null;
   }

   public boolean limited() {
      return this.limit > 0;
   }

   public boolean soldOut() {
      return this.limit > 0 && this.crafted >= this.limit;
   }

   public List<ItemStack> copyIngredients() {
      List<ItemStack> out = new ArrayList();

      for(ItemStack i : this.ingredients) {
         out.add(i.clone());
      }

      return out;
   }
}
