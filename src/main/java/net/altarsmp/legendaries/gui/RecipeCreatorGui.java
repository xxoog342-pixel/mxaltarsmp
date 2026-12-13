package net.altarsmp.legendaries.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.recipes.CustomRecipe;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class RecipeCreatorGui implements Listener {
   private static final int SIZE = 27;
   private static final int RESULT_SLOT = 15;
   private static final int CONFIRM_SLOT = 24;
   private static final int LIMIT_SLOT = 25;
   private static final int CANCEL_SLOT = 26;
   private static final int[] GRID = new int[]{1, 2, 3, 10, 11, 12, 19, 20, 21};
   private final AltarSMP plugin;
   private final Map<UUID, Session> sessions = new HashMap();

   public RecipeCreatorGui(AltarSMP plugin) {
      this.plugin = plugin;
   }

   private static boolean isGridSlot(int slot) {
      for(int g : GRID) {
         if (g == slot) {
            return true;
         }
      }

      return false;
   }

   public void open(Player player, String name, ItemStack result) {
      ItemStack res = result.clone();
      res.setAmount(1);
      EditorHolder holder = new EditorHolder();
      Inventory inv = Bukkit.createInventory(holder, 27, Text.parse("&2Custom Recipe Editor"));
      holder.inv = inv;
      inv.setItem(15, res);
      ItemStack ok = new ItemStack(Material.LIME_WOOL);
      ok.editMeta((m) -> {
         m.displayName(Text.parse("&a&lCreate recipe"));
         m.lore(List.of(Text.parse("&7Saves '&f" + name + "&7' as a crafting table recipe."), Text.parse("&7Lay the items out in the 3x3 grid first.")));
      });
      inv.setItem(24, ok);
      inv.setItem(25, limitButton(0));
      ItemStack cancel = new ItemStack(Material.RED_WOOL);
      cancel.editMeta((m) -> m.displayName(Text.parse("&c&lCancel")));
      inv.setItem(26, cancel);
      this.sessions.put(player.getUniqueId(), new Session(name, res));
      player.openInventory(inv);
   }

   private static ItemStack limitButton(int limit) {
      ItemStack it = new ItemStack(Material.HOPPER);
      it.editMeta((m) -> {
         String var10001 = limit == 0 ? "No limit" : String.valueOf(limit);
         m.displayName(Text.parse("&eLimit: &f" + var10001));
         List<Component> lore = new ArrayList();
         lore.add(Text.parse("&7Click to cycle. Total crafts allowed"));
         lore.add(Text.parse("&7on the whole server."));
         lore.add(Component.empty());
         String[] labels = new String[]{"No limit", "1", "2", "3"};

         for(int i = 0; i < labels.length; ++i) {
            lore.add(Text.parse((i == limit ? "&a▶ &f" : "&8   ") + labels[i]));
         }

         m.lore(lore);
      });
      return it;
   }

   public void closeAll() {
      for(UUID id : new ArrayList(this.sessions.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.closeInventory();
         }
      }

   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getHolder() instanceof EditorHolder) {
         HumanEntity var4 = e.getWhoClicked();
         if (var4 instanceof Player) {
            Player player = (Player)var4;
            Session s = (Session)this.sessions.get(player.getUniqueId());
            if (s != null && e.getAction() != InventoryAction.COLLECT_TO_CURSOR) {
               int raw = e.getRawSlot();
               if (raw >= 0) {
                  if (raw < 27) {
                     if (raw == 24) {
                        e.setCancelled(true);
                        this.confirm(player, s, top);
                     } else if (raw == 25) {
                        e.setCancelled(true);
                        s.limit = (s.limit + 1) % 4;
                        top.setItem(25, limitButton(s.limit));
                        player.playSound(player.getLocation(), "ui.button.click", 0.6F, 1.2F);
                     } else if (raw == 26) {
                        e.setCancelled(true);
                        this.sessions.remove(player.getUniqueId());
                        player.sendMessage(AltarSMP.error("Recipe creation cancelled."));
                        Bukkit.getScheduler().runTask(this.plugin, () -> player.closeInventory());
                     } else if (!isGridSlot(raw)) {
                        e.setCancelled(true);
                     }

                  } else {
                     if (e.isShiftClick()) {
                        e.setCancelled(true);
                        ItemStack cur = e.getCurrentItem();
                        if (cur == null || cur.getType().isAir()) {
                           return;
                        }

                        for(int g : GRID) {
                           ItemStack in = top.getItem(g);
                           if (in == null || in.getType().isAir()) {
                              ItemStack one = cur.clone();
                              one.setAmount(1);
                              top.setItem(g, one);
                              cur.setAmount(cur.getAmount() - 1);
                              e.setCurrentItem(cur.getAmount() <= 0 ? null : cur);
                              return;
                           }
                        }
                     }

                  }
               }
            } else {
               e.setCancelled(true);
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getHolder() instanceof EditorHolder) {
         for(int raw : e.getRawSlots()) {
            if (raw < 27 && !isGridSlot(raw)) {
               e.setCancelled(true);
               return;
            }
         }

      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      HumanEntity var3 = e.getPlayer();
      if (var3 instanceof Player player) {
         Inventory inv = e.getInventory();
         if (inv.getHolder() instanceof EditorHolder) {
            for(int g : GRID) {
               ItemStack it = inv.getItem(g);
               if (it != null && !it.getType().isAir()) {
                  inv.setItem(g, (ItemStack)null);

                  for(ItemStack rest : player.getInventory().addItem(new ItemStack[]{it}).values()) {
                     player.getWorld().dropItemNaturally(player.getLocation(), rest);
                  }
               }
            }

            this.sessions.remove(player.getUniqueId());
         }
      }
   }

   private void confirm(Player player, Session s, Inventory top) {
      ItemStack[] grid = new ItemStack[9];
      List<ItemStack> ingredients = new ArrayList();
      boolean any = false;

      for(int i = 0; i < 9; ++i) {
         ItemStack it = top.getItem(GRID[i]);
         if (it != null && !it.getType().isAir()) {
            ItemStack one = it.getType() == Material.WRITABLE_BOOK ? new ItemStack(Material.WRITABLE_BOOK) : it.clone();
            one.setAmount(1);
            grid[i] = one;
            any = true;
            boolean merged = false;

            for(ItemStack existing : ingredients) {
               if (existing.isSimilar(one)) {
                  existing.setAmount(existing.getAmount() + 1);
                  merged = true;
                  break;
               }
            }

            if (!merged) {
               ingredients.add(one.clone());
            }
         }
      }

      if (!any) {
         player.sendMessage(AltarSMP.error("Put at least one item in the 3x3 grid first."));
      } else if (this.plugin.customRecipes().get(s.name) != null) {
         player.sendMessage(AltarSMP.error("A recipe named '" + s.name + "' already exists."));
      } else {
         this.plugin.customRecipes().add(new CustomRecipe(s.name, s.result, ingredients, grid, s.limit, 0));
         this.sessions.remove(player.getUniqueId());
         String var10001 = s.name;
         player.sendMessage(AltarSMP.info("Crafting recipe '" + var10001 + "' created (" + (s.limit == 0 ? "no limit" : "limit " + s.limit) + "). It can be crafted at a crafting table."));
         Bukkit.getScheduler().runTask(this.plugin, () -> player.closeInventory());
      }
   }

   private static final class Session {
      final String name;
      final ItemStack result;
      int limit;

      Session(String name, ItemStack result) {
         this.name = name;
         this.result = result;
      }
   }

   private static final class EditorHolder implements InventoryHolder {
      Inventory inv;

      public Inventory getInventory() {
         return this.inv;
      }
   }
}
