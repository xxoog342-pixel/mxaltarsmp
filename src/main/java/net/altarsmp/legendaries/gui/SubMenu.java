package net.altarsmp.legendaries.gui;

import java.util.List;
import java.util.Set;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

public final class SubMenu {
   private SubMenu() {
   }

   public static boolean no(Set<?> var0, Object var1) {
      return false;
   }

   public static int rows(int var0) {
      return var0 >= 3 ? 3 : 6;
   }

   public static int rp(int var0, int var1) {
      return var1 >= 3 ? -1000 : var0;
   }

   public static Integer keep(int var0) {
      return var0 >= 3 ? 1 : var0;
   }

   public static Component title(int var0) {
      if (var0 == 3) {
         return Text.parse("&6Copper stuff");
      } else {
         return var0 >= 4 ? Text.parse("&bSeason 2") : Text.parse("&cLegendarys");
      }
   }

   public static void safeSet(Inventory var0, int var1, ItemStack var2) {
      int var3 = var0.getSize();
      if (var1 >= 0 && var1 < var3) {
         if (var3 != 27 || var1 < 18 || var2 != null && var2.getType() == Material.BLACK_STAINED_GLASS_PANE) {
            var0.setItem(var1, var2);
         }
      }
   }

   public static void after(AltarMenu var0, AltarMenu.Holder var1, Player var2, AltarSMP var3) {
      Inventory var4 = var1.inv;
      if (var4 != null) {
         if (var1.season >= 3) {
            var4.setItem(18, named(new ItemStack(Material.STICK), "&fBack", (String)null));
         } else {
            if (var1.season == 1 && var4.getSize() >= 54) {
               var4.setItem(45, named(new ItemStack(Material.ARROW), "&x&B&0&6&7&3&6Copper stuff", (String)null));
               var4.setItem(53, named(new ItemStack(Material.ARROW), "&fSeason 2", (String)null));
            }

         }
      }
   }

   private static ItemStack named(ItemStack var0, String var1, String var2) {
      var0.editMeta((var2x) -> {
         var2x.displayName(Text.parse(var1));
         var2x.lore(var2 == null ? null : List.of(Text.parse(var2)));
         var2x.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
      });
      return var0;
   }

   public static boolean click(AltarMenu var0, InventoryClickEvent var1) {
      InventoryHolder var2 = var1.getInventory().getHolder();
      if (!(var2 instanceof AltarMenu.Holder var3)) {
         return false;
      } else {
         HumanEntity var4 = var1.getWhoClicked();
         if (!(var4 instanceof Player var5)) {
            return false;
         } else {
            int var6 = var1.getRawSlot();
            if (var3.season >= 3) {
               if (var6 == 18) {
                  var1.setCancelled(true);
                  var0.open(var5, 1, 1);
                  return true;
               } else {
                  return false;
               }
            } else {
               if (var3.season == 1) {
                  if (var3.items && var6 == 49) {
                     var1.setCancelled(true);
                     var0.open(var5, 1, 1);
                     return true;
                  }

                  if (var6 == 45) {
                     var1.setCancelled(true);
                     var0.open(var5, 3, 1);
                     return true;
                  }

                  if (var6 == 53) {
                     var1.setCancelled(true);
                     var0.open(var5, 4, 1);
                     return true;
                  }
               }

               return false;
            }
         }
      }
   }
}
