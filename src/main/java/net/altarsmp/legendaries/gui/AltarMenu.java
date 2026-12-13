package net.altarsmp.legendaries.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class AltarMenu implements Listener {
   private static final int WEAPON_SLOTS = 45;
   private final AltarSMP plugin;
   private final Map<UUID, Integer> lastArc = new HashMap();
   private final Map<UUID, Integer> lastSeason = new HashMap();
   private final Set<UUID> lastItems = new HashSet();
   private final Set<UUID> configMode = new HashSet();
   private static final int ITEMS_SLOT = 49;
   private static final int COMPARATOR_SLOT = 53;
   private static final String HINT = "&8» ";
   private static final Set<String> GIVE_ONLY = Set.of("pale_cannon", "bone_blade_rmb", "frost_scythe_throw");
   private static final String[][][] ARC_ROWS = new String[][][]{{{"vulcan", "-", "frost_scythe", "illusion_wand", "bone_blade", "-", "bloodlust"}, {"pale_cannon_crazy", "-", "hyperion", "nightpiercer", "crazy_slots", "-", "contagion_signal"}, {"shadow_blade", "-", "windweaver"}, {"withered_bone_blade", "-", "pure_blade", "paladins_battle_axe", "cutlass", "-", "earth_gauntlet"}, {"knightfall", "-", "echo", "eclipse_sword", "striker", "-", "nuke_remote"}}, {{"wither_symbiote", "dragonrend", "tidebreaker", "omen", "ancient_blade"}, {"amethyst_pickaxe", "amethyst_axe", "bow_of_deception", "potion:strength"}}, {{"copper_helmet", "copper_chestplate", "copper_leggings", "copper_boots", "copper_pickaxe"}}, {{"amethyst_pickaxe", "-", "-", "-", "-", "-", "-", "-", "amethyst_axe"}, {"wither_symbiote", "dragonrend", "tidebreaker", "omen", "ancient_blade", "bow_of_deception", "potion:strength"}}};
   private static final int[][] ROW_POS = new int[][]{{1, 2, 0, 3, 4}, {1, 3}, {1}, {0, 1}};
   private static final String[] SEASON_ICONS = new String[]{"-", "-"};
   private static final Object[][] SWORD_ENCHANTS = new Object[][]{{"sharpness", 5}, {"sweeping_edge", 3}, {"fire_aspect", 2}, {"looting", 3}, {"unbreaking", 3}, {"mending", 1}};

   public AltarMenu(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void open(Player p) {
      this.open(p, (Integer)this.lastSeason.getOrDefault(p.getUniqueId(), 1), (Integer)this.lastArc.getOrDefault(p.getUniqueId(), 1));
   }

   public void openConfig(Player p) {
      if (WeaponConfigDialogs.canEdit(p)) {
         this.configMode.add(p.getUniqueId());
      }

      this.open(p);
   }

   public void open(Player p, int arc) {
      this.open(p, 1, arc);
   }

   public void open(Player p, int season, int arc) {
      FileConfiguration c = this.plugin.getConfig();
      int rows = SubMenu.rows(season);
      int size = rows * 9;
      Holder h = new Holder();
      h.season = Math.max(1, Math.min(4, season));
      h.arc = clampArc(h.season, arc);
      h.repeaterSlot = SubMenu.rp((rows - 1) * 9 + 4, season);
      h.inv = Bukkit.createInventory(h, size, SubMenu.title(season));
      h.items = SubMenu.no(this.lastItems, p.getUniqueId());
      this.render(h, p);
      this.lastArc.put(p.getUniqueId(), h.arc);
      this.lastSeason.put(p.getUniqueId(), SubMenu.keep(h.season));
      p.openInventory(h.inv);
   }

   private static int clampArc(int season, int arc) {
      return Math.max(1, Math.min(AltarSMP.arcsIn(season), arc));
   }

   private void render(Holder h, Player p) {
      FileConfiguration c = this.plugin.getConfig();
      Inventory inv = h.inv;
      int size = inv.getSize();
      inv.clear();
      h.slots.clear();
      if (h.items) {
         this.renderItems(h, p);
      }

      int count = 0;
      if (!h.items) {
         HashSet placed = new HashSet();
         placed.add("copper_helmet");
         placed.add("copper_chestplate");
         placed.add("copper_leggings");
         placed.add("copper_boots");
         placed.add("copper_pickaxe");
         String[][] rows = ARC_ROWS[h.season - 1];

         for(int r = 0; r < rows.length; ++r) {
            String[] row = rows[r];
            int start = ROW_POS[h.season - 1][r] * 9 + (9 - row.length) / 2;

            for(int i = 0; i < row.length; ++i) {
               if (this.put(h, p, start + i, row[i])) {
                  placed.add(row[i]);
                  ++count;
               }
            }
         }

         for(Weapon w : this.plugin.weapons().all()) {
            if (w.season == h.season && !placed.contains(w.id) && !GIVE_ONLY.contains(w.id)) {
               int slot = this.firstFree(h);
               if (slot < 0) {
                  break;
               }

               if (this.put(h, p, slot, w.id)) {
                  ++count;
               }
            }
         }
      }

      if (count == 0 && !h.items) {
         ItemStack none = new ItemStack(Material.GRAY_DYE);
         none.editMeta((m) -> {
            m.displayName(Text.parse("&7Nothing here yet"));
            m.lore(List.of(Text.parse("&8Season " + h.season), Component.empty(), Text.parse("&7Check back in a later update.")));
         });
         SubMenu.safeSet(inv, 13, none);
      }

      ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);

      for(int i = 0; i < size; ++i) {
         if (inv.getItem(i) == null) {
            SubMenu.safeSet(inv, i, filler);
         }
      }

      SubMenu.safeSet(inv, 49, this.itemsButton(h.items));
      if (WeaponConfigDialogs.canEdit(p)) {
         SubMenu.safeSet(inv, 47, this.comparatorButton(this.configMode.contains(p.getUniqueId())));
      }

      for(int sn = 1; sn <= AltarSMP.SEASON_ARCS.length; ++sn) {
         SubMenu.safeSet(inv, this.seasonSlot(h, sn), this.seasonButton(p, sn, sn == h.season));
      }

      SubMenu.after(this, h, p, this.plugin);
   }

   private static Component title() {
      return Text.parse("&6ʟᴇɢᴇɴᴅᴀʀɪᴇꜱ");
   }

   private boolean put(Holder h, Player p, int slot, String id) {
      boolean cfg = this.configMode.contains(p.getUniqueId());
      ItemStack it;
      switch (id) {
         case "contagion_signal":
            it = this.plugin.contagion().buildItem();
            break;
         case "windweaver_fabricator":
            it = this.plugin.windfab().buildItem();
            break;
         case "potion:strength":
            it = strengthPotion();
            break;
         default:
            Weapon w = this.plugin.weapons().get(id);
            if (w == null || GIVE_ONLY.contains(w.id)) {
               return false;
            }

            it = this.plugin.buildFor(p, w);
            it.editMeta((m) -> {
               List<Component> lore = new ArrayList();
               if (w.notFinished) {
                  lore.add(Text.parse("&cNot finished"));
                  lore.add(Component.empty());
               }

               if (m.lore() != null) {
                  lore.addAll(m.lore());
               }

               m.lore(lore);
            });
      }

      h.inv.setItem(slot, it);
      h.slots.put(slot, id);
      return true;
   }

   private static void addHint(ItemStack it, String hint) {
      it.editMeta((m) -> {
         List<Component> lore = m.lore() != null ? new ArrayList(m.lore()) : new ArrayList();
         lore.add(Component.empty());
         lore.add(Text.parse(hint));
         m.lore(lore);
      });
   }

   private static ItemStack pane(Material m) {
      ItemStack pane = new ItemStack(m);
      pane.editMeta((meta) -> {
         meta.displayName(Component.space());
         meta.setHideTooltip(true);
      });
      return pane;
   }

   private static void click(Player p) {
      p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4F, 1.5F);
   }

   private int seasonSlot(Holder h, int season) {
      return h.repeaterSlot + (season == 1 ? -4 : 4);
   }

   private ItemStack seasonButton(Player p, int season, boolean selected) {
      Weapon icon = season - 1 < SEASON_ICONS.length ? this.plugin.weapons().get(SEASON_ICONS[season - 1]) : null;
      ItemStack it = icon != null ? this.plugin.buildFor(p, icon) : new ItemStack(Material.GOLDEN_SWORD);
      it.setAmount(1);
      it.editMeta((m) -> {
         m.displayName(Text.parse("&7Season " + season));
         m.lore((List)null);
         m.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
         if (selected) {
            m.setEnchantmentGlintOverride(true);
         }

      });
      return it;
   }

   private ItemStack comparatorButton(boolean on) {
      ItemStack it = new ItemStack(Material.COMPARATOR);
      it.editMeta((m) -> {
         m.displayName(Text.parse(on ? "&fWeapon Config &a(ON)" : "&fWeapon Config &7(OFF)"));
         if (on) {
            m.setEnchantmentGlintOverride(true);
         }

         m.setTooltipStyle(NamespacedKey.fromString("altarsmp:gold/gold"));
      });
      return it;
   }

   private ItemStack itemsButton(boolean selected) {
      ItemStack it = this.plugin.recipes().ingredient("warden_heart", 1);
      if (it == null) {
         it = new ItemStack(Material.ECHO_SHARD);
      }

      it = it.clone();
      it.setAmount(1);
      it.editMeta((m) -> {
         m.displayName(Text.parse("&7Ingredients"));
         m.lore((List)null);
         if (selected) {
            m.setEnchantmentGlintOverride(true);
         }

      });
      return it;
   }

   private void renderItems(Holder h, Player p) {
      int slot = 0;

      for(String key : this.plugin.recipes().customKeys()) {
         if (slot >= 45) {
            break;
         }

         ItemStack it = this.plugin.recipes().ingredient(key, 1);
         if (it != null) {
            it = it.clone();
            it.setAmount(1);
            h.inv.setItem(slot, it);
            h.slots.put(slot, "item:" + key);
            ++slot;
         }
      }

   }

   private static ItemStack strengthPotion() {
      ItemStack it = new ItemStack(Material.SPLASH_POTION);
      it.editMeta((m) -> {
         m.displayName(Component.text("Splash Potion of Strength").decoration(TextDecoration.ITALIC, false));
         if (m instanceof PotionMeta pm) {
            pm.addCustomEffect(new PotionEffect(PotionEffectType.STRENGTH, 9600, 1), true);
         }

      });
      return it;
   }

   private int firstFree(Holder h) {
      for(int i = 0; i < 45; ++i) {
         if (!h.slots.containsKey(i)) {
            return i;
         }
      }

      return -1;
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (!SubMenu.click(this, e)) {
         InventoryHolder var3 = e.getInventory().getHolder();
         if (var3 instanceof Holder) {
            Holder h = (Holder)var3;
            e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getTopInventory()) {
               HumanEntity var4 = e.getWhoClicked();
               if (var4 instanceof Player) {
                  Player p = (Player)var4;
                  int slot = e.getRawSlot();
                  if (slot == 47) {
                     if (!WeaponConfigDialogs.canEdit(p)) {
                        p.sendMessage(Text.parse("&cYou don't have permission to edit weapon configs."));
                     } else {
                        if (!this.configMode.remove(p.getUniqueId())) {
                           this.configMode.add(p.getUniqueId());
                        }

                        click(p);
                        this.render(h, p);
                     }
                  } else if (slot == 49) {
                     if (!h.items) {
                        h.items = true;
                        this.lastItems.add(p.getUniqueId());
                        click(p);
                        this.render(h, p);
                     }

                  } else {
                     for(int sn = 1; sn <= AltarSMP.SEASON_ARCS.length; ++sn) {
                        if (slot == this.seasonSlot(h, sn)) {
                           if (sn != h.season) {
                              h.season = sn;
                              h.arc = 1;
                              h.items = false;
                              this.lastItems.remove(p.getUniqueId());
                              this.lastSeason.put(p.getUniqueId(), sn);
                              this.lastArc.put(p.getUniqueId(), 1);
                              click(p);
                              this.render(h, p);
                           }

                           return;
                        }
                     }

                     String id = (String)h.slots.get(slot);
                     if (id != null) {
                        if (id.equals("contagion_signal")) {
                           for(ItemStack r : p.getInventory().addItem(new ItemStack[]{this.plugin.contagion().buildItem()}).values()) {
                              p.getWorld().dropItemNaturally(p.getLocation(), r);
                           }

                           p.playSound(p.getLocation(), "entity.item.pickup", 1.0F, 1.0F);
                        } else if (id.equals("windweaver_fabricator")) {
                           for(ItemStack r : p.getInventory().addItem(new ItemStack[]{this.plugin.windfab().buildItem()}).values()) {
                              p.getWorld().dropItemNaturally(p.getLocation(), r);
                           }

                           p.playSound(p.getLocation(), "entity.item.pickup", 1.0F, 1.0F);
                        } else if (id.equals("potion:strength")) {
                           for(ItemStack r : p.getInventory().addItem(new ItemStack[]{strengthPotion()}).values()) {
                              p.getWorld().dropItemNaturally(p.getLocation(), r);
                           }

                           p.playSound(p.getLocation(), "entity.item.pickup", 1.0F, 1.0F);
                        } else if (id.startsWith("item:")) {
                           ItemStack ing = this.plugin.recipes().ingredient(id.substring(5), 1);
                           if (ing != null) {
                              if (e.isShiftClick()) {
                                 ing.setAmount(Math.max(1, ing.getMaxStackSize()));
                              }

                              Map<Integer, ItemStack> rest = p.getInventory().addItem(new ItemStack[]{ing});

                              for(ItemStack r : rest.values()) {
                                 p.getWorld().dropItemNaturally(p.getLocation(), r);
                              }

                              p.playSound(p.getLocation(), "entity.item.pickup", 1.0F, 1.0F);
                           }
                        } else {
                           Weapon w = this.plugin.weapons().get(id);
                           if (w != null) {
                              if (this.configMode.contains(p.getUniqueId())) {
                                 this.plugin.configDialogs().openAbilities(p, w.id);
                              } else {
                                 ItemStack item = this.plugin.buildFor(p, w);
                                 preEnchantSword(item);
                                 Map<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack[]{item});

                                 for(ItemStack rest : left.values()) {
                                    p.getWorld().dropItemNaturally(p.getLocation(), rest);
                                 }

                                 p.playSound(p.getLocation(), "entity.item.pickup", 1.0F, 1.0F);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void preEnchantSword(ItemStack item) {
      if (item != null && item.getType().name().endsWith("_SWORD")) {
         item.editMeta((m) -> {
            for(Object[] e : SWORD_ENCHANTS) {
               Enchantment ench = (Enchantment)Registry.ENCHANTMENT.get(NamespacedKey.minecraft((String)e[0]));
               if (ench != null && !m.hasEnchant(ench)) {
                  m.addEnchant(ench, (Integer)e[1], true);
               }
            }

         });
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getInventory().getHolder() instanceof Holder) {
         e.setCancelled(true);
      }

   }

   private static final class Holder implements InventoryHolder {
      Inventory inv;
      int arc = 1;
      int season = 1;
      boolean items;
      int repeaterSlot;
      final Map<Integer, String> slots = new HashMap();

      public Inventory getInventory() {
         return this.inv;
      }
   }
}
