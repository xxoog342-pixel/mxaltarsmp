package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

public final class CrazySlotsAbilities implements Listener {
   private static final String ID = "crazy_slots";
   private static final String BONE = "bone_blade";
   private static final String BONE_RMB = "bone_blade_rmb";
   private final AltarSMP plugin;
   private final NamespacedKey untilKey;
   private BukkitTask sweeper;

   public CrazySlotsAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.untilKey = new NamespacedKey(plugin, "transformed_until");
   }

   public void start() {
      this.sweeper = Bukkit.getScheduler().runTaskTimer(this.plugin, this::sweep, 10L, 10L);
   }

   public void shutdown() {
      if (this.sweeper != null) {
         this.sweeper.cancel();
      }

      for(Player p : Bukkit.getOnlinePlayers()) {
         this.revertAll(p, true, false);
      }

   }

   private Weapon crazy() {
      return this.plugin.weapons().get("crazy_slots");
   }

   private boolean transformed(ItemStack it) {
      return it != null && !it.getType().isAir() && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(this.untilKey, PersistentDataType.LONG);
   }

   private long until(ItemStack it) {
      Long v = (Long)it.getItemMeta().getPersistentDataContainer().get(this.untilKey, PersistentDataType.LONG);
      return v == null ? 0L : v;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteract(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Weapon w = this.plugin.weapons().fromItem(e.getItem());
            if (w != null && w.id.equals("crazy_slots")) {
               e.setCancelled(true);
               this.use(e.getPlayer(), w);
            }
         }
      }
   }

   private void use(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "crazy_slots")) {
         Set<String> excluded = new HashSet(w.settings.getStringList("exclude"));
         excluded.add("crazy_slots");
         excluded.add("pale_cannon");
         excluded.add("copper_helmet");
         excluded.add("copper_chestplate");
         excluded.add("copper_leggings");
         excluded.add("copper_boots");
         excluded.add("copper_pickaxe");
         excluded.add("amethyst_pickaxe");
         excluded.add("amethyst_axe");
         excluded.add("bow_of_deception");
         excluded.add("nuke_remote");
         if (w.settings.getBoolean("include-bone-blade-rmb", false)) {
            excluded.add("bone_blade");
         } else {
            excluded.add("bone_blade_rmb");
         }

         boolean allowSeason2 = w.settings.getBoolean("allow-season-2-weapons", false);
         boolean onlyEarlyArcs = w.settings.getBoolean("only-arc-1-and-2", false);
         List<Weapon> pool = new ArrayList();

         for(Weapon x : this.plugin.weapons().all()) {
            if (!excluded.contains(x.id) && (!onlyEarlyArcs || x.arc <= 2) && (allowSeason2 || x.season < 2)) {
               pool.add(x);
            }
         }

         if (!pool.isEmpty()) {
            Weapon pick = (Weapon)pool.get(Fx.RNG.nextInt(pool.size()));
            this.transformInto(p, w, pick);
         }
      }
   }

   private void transformInto(Player p, Weapon w, Weapon pick) {
      int ticks = w.ticks("transform-seconds", (double)180.0F);
      long until = System.currentTimeMillis() + (long)ticks * 50L;
      ItemStack item = this.plugin.buildFor(p, pick);
      String plainName = PlainTextComponentSerializer.plainText().serialize(pick.displayComponent());
      item.editMeta((m) -> m.getPersistentDataContainer().set(this.untilKey, PersistentDataType.LONG, until));
      this.applyEnchants(item, w);
      p.getInventory().setItemInMainHand(item);
      p.sendMessage(Text.parse("&6Crazy Slots turned into &e" + plainName));
   }

   private void startCooldown(Player p) {
      Weapon cs = this.crazy();
      if (cs != null && p.isOnline()) {
         this.plugin.cooldowns().start(p, "crazy_slots", "&6&lCrazy Slots", Color.YELLOW, cs.ticks("cooldown-seconds", (double)60.0F));
      }
   }

   private void applyEnchants(ItemStack item, Weapon w) {
      ConfigurationSection sec = w.settings.getConfigurationSection("enchants");
      if (sec != null) {
         for(String name : sec.getKeys(false)) {
            int level = sec.getInt(name, 0);
            if (level > 0) {
               Enchantment ench = (Enchantment)Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name.toLowerCase()));
               if (ench != null && ench.canEnchantItem(item)) {
                  item.addUnsafeEnchantment(ench, level);
               }
            }
         }

      }
   }

   public boolean resetTransformed(Player p) {
      boolean any = false;

      for(ItemStack it : p.getInventory().getContents()) {
         if (this.transformed(it)) {
            any = true;
            break;
         }
      }

      if (!any) {
         return false;
      } else {
         this.revertAll(p, true, true);
         this.plugin.cooldowns().cancel(p, "crazy_slots", false);
         return true;
      }
   }

   private static Component unbold(Component c) {
      List<Component> kids = new ArrayList();

      for(Component k : c.children()) {
         kids.add(unbold(k));
      }

      return c.children(kids).decoration(TextDecoration.BOLD, false);
   }

   private void sweep() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         this.revertAll(p, false, true);
      }

   }

   private void revertAll(Player p, boolean force, boolean message) {
      Weapon cs = this.crazy();
      if (cs != null) {
         PlayerInventory inv = p.getInventory();
         ItemStack[] contents = inv.getContents();
         long now = System.currentTimeMillis();
         boolean any = false;

         for(int i = 0; i < contents.length; ++i) {
            ItemStack it = contents[i];
            if (this.transformed(it) && (force || now >= this.until(it))) {
               Weapon was = this.plugin.weapons().fromItem(it);
               inv.setItem(i, this.plugin.buildFor(p, cs));
               if (was != null && was.id.equals("illusion_wand")) {
                  this.plugin.illusion().undisguise(p, true);
               }

               any = true;
            }
         }

         if (any) {
            this.startCooldown(p);
            if (message) {
               p.sendMessage(Text.parse("&6Your weapon turned back into Crazy Slots."));
            }
         }

      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.revertAll(e.getPlayer(), true, false);
   }

   @EventHandler
   public void onDeath(PlayerDeathEvent e) {
      Weapon cs = this.crazy();
      if (cs != null) {
         Player p = e.getEntity();
         List<ItemStack> drops = e.getDrops();

         for(int i = 0; i < drops.size(); ++i) {
            ItemStack d = (ItemStack)drops.get(i);
            if (this.transformed(d)) {
               Weapon was = this.plugin.weapons().fromItem(d);
               drops.set(i, this.plugin.buildFor(p, cs));
               if (was != null && was.id.equals("illusion_wand")) {
                  this.plugin.illusion().undisguise(p, false);
               }
            }
         }

         if (e.getKeepInventory()) {
            this.revertAll(p, true, false);
         }

      }
   }

   @EventHandler
   public void onDrop(PlayerDropItemEvent e) {
      ItemStack s = e.getItemDrop().getItemStack();
      if (this.transformed(s)) {
         Weapon cs = this.crazy();
         if (cs != null) {
            Weapon was = this.plugin.weapons().fromItem(s);
            e.getItemDrop().setItemStack(this.plugin.buildFor(e.getPlayer(), cs));
            this.startCooldown(e.getPlayer());
            if (was != null && was.id.equals("illusion_wand")) {
               this.plugin.illusion().undisguise(e.getPlayer(), false);
            }

         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onClick(InventoryClickEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getType() != InventoryType.CRAFTING) {
         boolean clickedTop = e.getClickedInventory() == top;
         boolean intoTop = clickedTop && this.transformed(e.getCursor()) || e.isShiftClick() && !clickedTop && this.transformed(e.getCurrentItem()) || clickedTop && e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0 && this.transformed(e.getWhoClicked().getInventory().getItem(e.getHotbarButton())) || clickedTop && e.getClick() == ClickType.SWAP_OFFHAND && this.transformed(e.getWhoClicked().getInventory().getItemInOffHand());
         if (intoTop) {
            e.setCancelled(true);
         }

      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDrag(InventoryDragEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getType() != InventoryType.CRAFTING && this.transformed(e.getOldCursor())) {
         for(int raw : e.getRawSlots()) {
            if (raw < top.getSize()) {
               e.setCancelled(true);
               return;
            }
         }

      }
   }
}
