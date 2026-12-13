package net.altarsmp.legendaries.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.pedestal.ItemUtil;
import net.altarsmp.legendaries.recipes.CustomRecipe;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickCallback.Options;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class RecipeMenu implements Listener {
   private static final int SIZE = 54;
   private static final int PREV_SLOT = 45;
   private static final int NEXT_SLOT = 53;
   private static final ClickCallback.Options OPTIONS = (ClickCallback.Options)Options.builder().uses(-1).lifetime(Duration.ofMinutes(30L)).build();
   private static final int[] INNER = interior();
   private static final int[] PLAIN = plain();
   private final AltarSMP plugin;
   private static final int[] DETAIL_GRID = new int[]{2, 3, 4, 11, 12, 13, 20, 21, 22};
   private static final int DETAIL_RESULT = 15;
   private static final int[] DETAIL_GRID_BLUE = new int[]{10, 11, 12, 19, 20, 21, 28, 29, 30};
   private static final int DETAIL_RESULT_BLUE = 24;

   public RecipeMenu(AltarSMP plugin) {
      this.plugin = plugin;
   }

   private static int[] interior() {
      int[] a = new int[28];
      int i = 0;

      for(int row = 1; row <= 4; ++row) {
         for(int col = 1; col <= 7; ++col) {
            a[i++] = row * 9 + col;
         }
      }

      return a;
   }

   private static int[] plain() {
      int[] a = new int[45];

      for(int i = 0; i < 45; a[i] = i++) {
      }

      return a;
   }

   private List<Entry> entries(Player p) {
      List<Entry> out = new ArrayList();

      for(CustomRecipe r : this.plugin.customRecipes().all()) {
         out.add(new Entry(r.name, this.plugin.customRecipes().display(r), r.copyIngredients(), r.limited() ? "Limit " + r.crafted + "/" + r.limit : null, r.grid));
      }

      return out;
   }

   public void open(Player p) {
      this.open(p, 0);
   }

   public void open(Player p, int page) {
      boolean decorated = true;
      int[] slots = decorated ? INNER : PLAIN;
      List<Entry> entries = this.entries(p);
      int pages = Math.max(1, (int)Math.ceil((double)entries.size() / (double)slots.length));
      page = Math.max(0, Math.min(pages - 1, page));
      Holder h = new Holder();
      h.page = page;
      h.decorated = decorated;
      Inventory inv = Bukkit.createInventory(h, 54, Text.parse("Recipe List"));
      h.inv = inv;
      if (decorated) {
         ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
         pane.editMeta((m) -> {
            m.displayName(Component.space());
            m.setHideTooltip(true);
         });
         Set<Integer> inner = new HashSet();

         for(int s : INNER) {
            inner.add(s);
         }

         for(int i = 0; i < 54; ++i) {
            if (!inner.contains(i)) {
               inv.setItem(i, pane);
            }
         }

         ItemStack close = new ItemStack(Material.BARRIER);
         close.editMeta((m) -> m.displayName(Text.parse("&c&lClose")));
         inv.setItem(0, close);
      }

      for(int i = 0; i < slots.length; ++i) {
         int idx = page * slots.length + i;
         if (idx >= entries.size()) {
            break;
         }

         inv.setItem(slots[i], ((Entry)entries.get(idx)).icon());
         h.bySlot.put(slots[i], (Entry)entries.get(idx));
      }

      if (page > 0) {
         inv.setItem(45, arrow("&ePrevious page"));
      }

      if (page < pages - 1) {
         inv.setItem(53, arrow("&eNext page"));
      }

      p.openInventory(inv);
   }

   private static ItemStack arrow(String name) {
      ItemStack it = new ItemStack(Material.ARROW);
      it.editMeta((m) -> m.displayName(Text.parse(name)));
      return it;
   }

   @EventHandler
   public void onDetailClick(InventoryClickEvent e) {
      if (e.getInventory().getHolder() instanceof DetailHolder) {
         e.setCancelled(true);
      }

   }

   @EventHandler
   public void onDetailDrag(InventoryDragEvent e) {
      if (e.getInventory().getHolder() instanceof DetailHolder) {
         e.setCancelled(true);
      }

   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      InventoryHolder var3 = e.getInventory().getHolder();
      if (var3 instanceof Holder h) {
         e.setCancelled(true);
         if (e.getClickedInventory() == e.getView().getTopInventory()) {
            HumanEntity var4 = e.getWhoClicked();
            if (var4 instanceof Player) {
               Player p = (Player)var4;
               int var8 = e.getRawSlot();
               int page = h.page;
               if (h.decorated && var8 == 0) {
                  Bukkit.getScheduler().runTask(this.plugin, () -> p.closeInventory());
               } else if (var8 == 45 && page > 0) {
                  Bukkit.getScheduler().runTask(this.plugin, () -> this.open(p, page - 1));
               } else if (var8 == 53 && h.inv.getItem(53) != null && h.inv.getItem(53).getType() == Material.ARROW) {
                  Bukkit.getScheduler().runTask(this.plugin, () -> this.open(p, page + 1));
               } else {
                  Entry entry = (Entry)h.bySlot.get(var8);
                  if (entry != null) {
                     Bukkit.getScheduler().runTask(this.plugin, () -> {
                        p.closeInventory();
                        this.openDetail(p, entry, page);
                     });
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getInventory().getHolder() instanceof Holder) {
         e.setCancelled(true);
      }

   }

   private void openDetail(Player p, Entry entry, int page) {
      boolean crafting = entry.grid() != null;
      if (!crafting && entry.ingredients().size() > DETAIL_GRID.length) {
         this.openDialogDetail(p, entry, page);
      } else {
         boolean blue = true;
         int[] gridSlots = blue ? DETAIL_GRID_BLUE : DETAIL_GRID;
         DetailHolder h = new DetailHolder();
         Inventory inv = Bukkit.createInventory(h, blue ? 54 : 27, Component.text("Crafting"));
         h.inv = inv;
         if (blue) {
            ItemStack pane = new ItemStack(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
            pane.editMeta((m) -> {
               m.displayName(Component.space());
               m.setHideTooltip(true);
            });

            for(int i = 0; i < 54; ++i) {
               inv.setItem(i, pane);
            }

            for(int slot : gridSlots) {
               inv.setItem(slot, (ItemStack)null);
            }
         }

         if (crafting) {
            for(int i = 0; i < 9; ++i) {
               ItemStack it = entry.grid()[i];
               if (it != null) {
                  inv.setItem(gridSlots[i], it.clone());
               }
            }
         } else {
            for(int i = 0; i < entry.ingredients().size(); ++i) {
               inv.setItem(gridSlots[i], ((ItemStack)entry.ingredients().get(i)).clone());
            }
         }

         inv.setItem(blue ? 24 : 15, entry.icon().clone());
         p.openInventory(inv);
      }
   }

   private void openDialogDetail(Player p, Entry entry, int page) {
      List<DialogBody> body = new ArrayList();
      body.add(DialogBody.item(entry.icon()).description(DialogBody.plainMessage(Text.parse("&7Hover the item for details."))).showTooltip(true).build());
      List<Component> lines = new ArrayList();
      String heading = "Ingredients";
      if (entry.grid() != null) {
         heading = "Crafting table recipe";

         for(int row = 0; row < 3; ++row) {
            List<Component> cells = new ArrayList();

            for(int col = 0; col < 3; ++col) {
               ItemStack it = entry.grid()[row * 3 + col];
               cells.add(it == null ? Component.text("-", NamedTextColor.DARK_GRAY) : ItemUtil.ingredientName(it).colorIfAbsent(NamedTextColor.WHITE));
            }

            lines.add(Component.join(JoinConfiguration.separator(Component.text("  |  ", NamedTextColor.DARK_GRAY)), cells));
         }
      } else {
         for(ItemStack ing : entry.ingredients()) {
            lines.add(Component.textOfChildren(new ComponentLike[]{Component.text(ing.getAmount() + "x ", NamedTextColor.GRAY), ItemUtil.ingredientName(ing).colorIfAbsent(NamedTextColor.WHITE)}));
         }
      }

      if (entry.limitText() != null) {
         lines.add(Component.empty());
         lines.add(Text.parse("&f" + entry.limitText()));
      }

      body.add(DialogBody.plainMessage(Component.textOfChildren(new ComponentLike[]{Component.text(heading, NamedTextColor.GOLD, new TextDecoration[]{TextDecoration.BOLD}), Component.newline(), Component.join(JoinConfiguration.newlines(), lines)}), 320));
      ActionButton back = ActionButton.create(Component.text("Back"), (Component)null, 120, DialogAction.customClick((view, audience) -> {
         if (audience instanceof Player viewer) {
            this.open(viewer, page);
         }

      }, OPTIONS));
      ActionButton close = ActionButton.create(Component.text("Close"), (Component)null, 120, (DialogAction)null);
      Component title = (Component)(entry.icon().getItemMeta() != null && entry.icon().getItemMeta().displayName() != null ? entry.icon().getItemMeta().displayName() : Component.text(entry.id()));
      Dialog dialog = Dialog.create((factory) -> ((DialogRegistryEntry.Builder)factory.empty()).base(DialogBase.builder(title).canCloseWithEscape(true).body(body).build()).type(DialogType.confirmation(back, close)));
      p.showDialog(dialog);
   }

   private static record Entry(String id, ItemStack icon, List<ItemStack> ingredients, String limitText, ItemStack[] grid) {
   }

   private static final class Holder implements InventoryHolder {
      Inventory inv;
      int page;
      boolean decorated;
      final Map<Integer, Entry> bySlot = new HashMap();

      public Inventory getInventory() {
         return this.inv;
      }
   }

   private static final class DetailHolder implements InventoryHolder {
      Inventory inv;

      public Inventory getInventory() {
         return this.inv;
      }
   }
}
