package net.altarsmp.legendaries.pedestal;

import com.destroystokyo.paper.profile.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextDecoration.State;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public final class ItemUtil {
   private ItemUtil() {
   }

   public static Component name(ItemStack item) {
      ItemMeta meta = item.getItemMeta();
      Component c;
      if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
         c = meta.displayName();
      } else if (meta != null && meta.hasItemName()) {
         c = meta.itemName();
      } else {
         c = Component.translatable(item.getType().translationKey());
      }

      return c.decorationIfAbsent(TextDecoration.ITALIC, State.FALSE);
   }

   public static Component ingredientName(ItemStack item) {
      return (Component)(item.getType() == Material.WRITABLE_BOOK ? Component.translatable(Material.WRITABLE_BOOK.translationKey()) : name(item));
   }

   public static boolean isPlain(ItemStack item) {
      ItemMeta m = item.getItemMeta();
      if (m == null) {
         return true;
      } else {
         return !m.hasDisplayName() && !m.hasItemName() && !m.hasLore() && !m.hasCustomModelData() && !m.hasItemModel() && !m.hasEnchants() && m.getPersistentDataContainer().isEmpty();
      }
   }

   public static boolean matches(ItemStack ingredient, ItemStack candidate) {
      if (candidate != null && ingredient.getType() == candidate.getType()) {
         if (ingredient.getType() == Material.WRITABLE_BOOK) {
            return true;
         } else {
            if (ingredient.getType() == Material.PLAYER_HEAD) {
               ItemMeta var3 = ingredient.getItemMeta();
               if (var3 instanceof SkullMeta) {
                  SkullMeta want = (SkullMeta)var3;
                  if (want.getPlayerProfile() != null && want.getPlayerProfile().getName() != null) {
                     ItemMeta var4 = candidate.getItemMeta();
                     boolean var10000;
                     if (var4 instanceof SkullMeta) {
                        SkullMeta have = (SkullMeta)var4;
                        if (want.getPlayerProfile().getName().equalsIgnoreCase(headOwner(have))) {
                           var10000 = true;
                           return var10000;
                        }
                     }

                     var10000 = false;
                     return var10000;
                  }
               }
            }

            ItemMeta im = ingredient.getItemMeta();
            if (im != null && im.hasItemModel()) {
               ItemMeta cm = candidate.getItemMeta();
               return cm != null && cm.hasItemModel() && im.getItemModel().equals(cm.getItemModel());
            } else {
               return isPlain(ingredient) ? isPlain(candidate) : candidate.isSimilar(ingredient);
            }
         }
      } else {
         return false;
      }
   }

   private static String headOwner(SkullMeta m) {
      PlayerProfile prof = m.getPlayerProfile();
      if (prof == null) {
         return null;
      } else if (prof.getName() != null) {
         return prof.getName();
      } else if (prof.getId() != null) {
         OfflinePlayer off = Bukkit.getOfflinePlayer(prof.getId());
         return off.getName();
      } else {
         return null;
      }
   }

   public static int count(PlayerInventory inv, ItemStack ingredient) {
      int total = 0;

      for(ItemStack s : inv.getStorageContents()) {
         if (s != null && matches(ingredient, s)) {
            total += s.getAmount();
         }
      }

      return total;
   }

   public static void take(PlayerInventory inv, ItemStack ingredient, int amount) {
      ItemStack[] contents = inv.getStorageContents();

      for(int i = 0; i < contents.length && amount > 0; ++i) {
         ItemStack s = contents[i];
         if (s != null && matches(ingredient, s)) {
            int t = Math.min(amount, s.getAmount());
            amount -= t;
            if (t >= s.getAmount()) {
               contents[i] = null;
            } else {
               s.setAmount(s.getAmount() - t);
            }
         }
      }

      inv.setStorageContents(contents);
   }

   public static boolean isUprightTool(Material m) {
      String n = m.name();
      return n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_PICKAXE") || n.endsWith("_SHOVEL") || n.endsWith("_HOE");
   }
}
