package net.altarsmp.legendaries.pedestal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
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
import org.bukkit.inventory.meta.ItemMeta;

public final class CreatorGui implements Listener {
   private static final int SIZE = 45;
   private static final int RESULT_SLOT = 13;
   private static final int CONFIRM_SLOT = 40;
   private static final int ING_FIRST = 27;
   private static final int ING_LAST = 35;
   private final AltarSMP plugin;
   private final Map<UUID, Session> sessions = new HashMap();

   public CreatorGui(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void open(Player player, ItemStack result, Location location) {
      ItemStack res = result.clone();
      res.setAmount(1);
      String plain = PlainTextComponentSerializer.plainText().serialize(ItemUtil.name(res));
      GuiHolder holder = new GuiHolder();
      Inventory inv = Bukkit.createInventory(holder, 45, Component.text("Pedestal: " + plain));
      holder.inv = inv;
      inv.setItem(10, pane(Material.RED_STAINED_GLASS_PANE));
      inv.setItem(11, pane(Material.YELLOW_STAINED_GLASS_PANE));
      inv.setItem(12, pane(Material.LIME_STAINED_GLASS_PANE));
      inv.setItem(13, res);
      inv.setItem(14, pane(Material.LIME_STAINED_GLASS_PANE));
      inv.setItem(15, pane(Material.YELLOW_STAINED_GLASS_PANE));
      inv.setItem(16, pane(Material.RED_STAINED_GLASS_PANE));
      ItemStack confirm = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
      ItemMeta m = confirm.getItemMeta();
      m.displayName(Component.text("Create altar", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
      m.lore(List.of((TextComponent)Component.text("Put the required items in the row above,", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false), (TextComponent)Component.text("then click here.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false), (TextComponent)Component.text("Leave the row empty for a free altar.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)));
      confirm.setItemMeta(m);
      inv.setItem(40, confirm);
      this.sessions.put(player.getUniqueId(), new Session(res, location));
      player.openInventory(inv);
   }

   public void closeAll() {
      for(UUID id : new ArrayList(this.sessions.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.closeInventory();
         }
      }

   }

   private static ItemStack pane(Material mat) {
      ItemStack it = new ItemStack(mat);
      ItemMeta m = it.getItemMeta();
      m.displayName(Component.text(" "));
      m.setHideTooltip(true);
      it.setItemMeta(m);
      return it;
   }

   private static boolean isIngredientSlot(int slot) {
      return slot >= 27 && slot <= 35;
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getHolder() instanceof GuiHolder) {
         HumanEntity var4 = e.getWhoClicked();
         if (var4 instanceof Player) {
            Player player = (Player)var4;
            Session session = (Session)this.sessions.get(player.getUniqueId());
            if (session != null && e.getAction() != InventoryAction.COLLECT_TO_CURSOR) {
               int raw = e.getRawSlot();
               if (raw >= 0) {
                  if (raw < 45) {
                     if (raw == 40) {
                        e.setCancelled(true);
                        this.confirm(player, session, top);
                     } else if (!isIngredientSlot(raw)) {
                        e.setCancelled(true);
                     }

                  } else {
                     if (e.isShiftClick()) {
                        e.setCancelled(true);
                        ItemStack cur = e.getCurrentItem();
                        if (cur == null || cur.getType().isAir()) {
                           return;
                        }

                        ItemStack rest = addToIngredientRow(top, cur.clone());
                        e.setCurrentItem(rest != null && rest.getAmount() > 0 ? rest : null);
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
      if (e.getView().getTopInventory().getHolder() instanceof GuiHolder) {
         for(int raw : e.getRawSlots()) {
            if (raw < 45 && !isIngredientSlot(raw)) {
               e.setCancelled(true);
               return;
            }
         }

      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      if (e.getInventory().getHolder() instanceof GuiHolder) {
         HumanEntity var3 = e.getPlayer();
         if (var3 instanceof Player) {
            Player player = (Player)var3;
            this.sessions.remove(player.getUniqueId());

            for(int var7 = 27; var7 <= 35; ++var7) {
               ItemStack it = e.getInventory().getItem(var7);
               if (it != null && !it.getType().isAir()) {
                  e.getInventory().setItem(var7, (ItemStack)null);

                  for(ItemStack rest : player.getInventory().addItem(new ItemStack[]{it}).values()) {
                     player.getWorld().dropItemNaturally(player.getLocation(), rest);
                  }
               }
            }

         }
      }
   }

   private void confirm(Player player, Session session, Inventory top) {
      List<ItemStack> ingredients = new ArrayList();

      for(int slot = 27; slot <= 35; ++slot) {
         ItemStack it = top.getItem(slot);
         if (it != null && !it.getType().isAir()) {
            boolean merged = false;

            for(ItemStack existing : ingredients) {
               if (sameIngredient(existing, it)) {
                  existing.setAmount(existing.getAmount() + it.getAmount());
                  merged = true;
                  break;
               }
            }

            if (!merged) {
               ingredients.add(it.getType() == Material.WRITABLE_BOOK ? new ItemStack(Material.WRITABLE_BOOK, it.getAmount()) : it.clone());
            }
         }
      }

      if (!session.location().getBlock().isEmpty() && !session.location().getBlock().isReplaceable()) {
         player.sendMessage(AltarSMP.error("There's no free space for a pedestal there."));
      } else if (this.plugin.manager().at(session.location()) != null) {
         player.sendMessage(AltarSMP.error("There is already an altar there."));
      } else {
         this.plugin.manager().create(session.result(), ingredients, session.location());
         player.sendMessage(AltarSMP.info("Altar created."));
         Bukkit.getScheduler().runTask(this.plugin, () -> player.closeInventory());
      }
   }

   private static boolean sameIngredient(ItemStack a, ItemStack b) {
      if (a.getType() != b.getType()) {
         return false;
      } else if (a.getType() == Material.WRITABLE_BOOK) {
         return true;
      } else {
         return ItemUtil.isPlain(a) && ItemUtil.isPlain(b) ? true : a.isSimilar(b);
      }
   }

   private static ItemStack addToIngredientRow(Inventory inv, ItemStack stack) {
      for(int slot = 27; slot <= 35 && stack.getAmount() > 0; ++slot) {
         ItemStack cur = inv.getItem(slot);
         if (cur != null && !cur.getType().isAir() && cur.isSimilar(stack) && cur.getAmount() < cur.getMaxStackSize()) {
            int move = Math.min(stack.getAmount(), cur.getMaxStackSize() - cur.getAmount());
            cur.setAmount(cur.getAmount() + move);
            stack.setAmount(stack.getAmount() - move);
         }
      }

      for(int slot = 27; slot <= 35 && stack.getAmount() > 0; ++slot) {
         ItemStack cur = inv.getItem(slot);
         if (cur == null || cur.getType().isAir()) {
            inv.setItem(slot, stack.clone());
            stack.setAmount(0);
         }
      }

      return stack;
   }

   private static record Session(ItemStack result, Location location) {
   }

   private static final class GuiHolder implements InventoryHolder {
      Inventory inv;

      public Inventory getInventory() {
         return this.inv;
      }
   }
}
