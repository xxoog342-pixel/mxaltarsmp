package net.altarsmp.legendaries;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.persistence.PersistentDataType;

public final class Weapon {
   private final AltarSMP plugin;
   public final String id;
   public final Material material;
   public final String display;
   public final List<String> lore;
   public final boolean notFinished;
   public final NamespacedKey itemModel;
   public final NamespacedKey tooltipStyle;
   public final float customModelData;
   public final boolean glint;
   public final int menuSlot;
   public final int arc;
   public final int season;
   public final boolean countInMenu;
   public final ConfigurationSection settings;
   public final Map<String, Integer> enchants = new LinkedHashMap();
   public final boolean hideAttributes;
   public final boolean hideUnbreakable;
   public final boolean unbreakable;
   public final boolean hideEnchants;
   public final NamespacedKey equippableModel;
   private static final Map<String, String> BASE_MATERIALS = Map.ofEntries(Map.entry("vulcan", "CROSSBOW"), Map.entry("frost_scythe", "NETHERITE_SWORD"), Map.entry("frost_scythe_throw", "NETHERITE_SWORD"), Map.entry("illusion_wand", "NETHERITE_SWORD"), Map.entry("bone_blade", "NETHERITE_SWORD"), Map.entry("bone_blade_rmb", "NETHERITE_SWORD"), Map.entry("bloodlust", "NETHERITE_SWORD"), Map.entry("shadow_blade", "NETHERITE_SWORD"), Map.entry("windweaver", "NETHERITE_SWORD"), Map.entry("copper_helmet", "NETHERITE_HELMET"), Map.entry("copper_chestplate", "NETHERITE_CHESTPLATE"), Map.entry("copper_leggings", "NETHERITE_LEGGINGS"), Map.entry("copper_boots", "NETHERITE_BOOTS"), Map.entry("copper_pickaxe", "NETHERITE_PICKAXE"), Map.entry("nightpiercer", "NETHERITE_SWORD"), Map.entry("crazy_slots", "CLAY_BALL"), Map.entry("pale_cannon_crazy", "CROSSBOW"), Map.entry("pale_cannon", "CROSSBOW"), Map.entry("hyperion", "NETHERITE_SWORD"), Map.entry("paladins_battle_axe", "NETHERITE_AXE"), Map.entry("eclipse_sword", "NETHERITE_SWORD"), Map.entry("striker", "BOW"), Map.entry("pure_blade", "NETHERITE_SWORD"), Map.entry("earth_gauntlet", "NETHERITE_SWORD"), Map.entry("withered_bone_blade", "NETHERITE_SWORD"), Map.entry("cutlass", "NETHERITE_SWORD"), Map.entry("echo", "NETHERITE_SWORD"), Map.entry("nuke_remote", "PAPER"), Map.entry("knightfall", "MACE"), Map.entry("tidebreaker", "NETHERITE_SWORD"), Map.entry("wither_symbiote", "NETHERITE_SWORD"), Map.entry("dragonrend", "NETHERITE_SWORD"), Map.entry("omen", "NETHERITE_SPEAR"), Map.entry("ancient_blade", "NETHERITE_SWORD"), Map.entry("amethyst_pickaxe", "NETHERITE_PICKAXE"), Map.entry("amethyst_axe", "NETHERITE_AXE"), Map.entry("bow_of_deception", "DEBUG_STICK"));
   private static final Set<String> BLOCK_DAMAGE_KEYS = Set.of("nuke-break-blocks", "stab-block-damage", "block-damage", "break-blocks", "cyclone-slash-cut-webs", "cyclone-slash-cut-plants");

   Weapon(AltarSMP plugin, String id, ConfigurationSection s) {
      this.plugin = plugin;
      this.id = id;
      Material m = Material.matchMaterial(s.getString("material", (String)BASE_MATERIALS.getOrDefault(id, "STICK")));
      this.material = m == null ? Material.STICK : m;
      this.display = s.getString("display", id);
      List<String> rawLore = new ArrayList(s.getStringList("lore"));
      boolean nf = false;

      for(int i = 0; i < rawLore.size(); ++i) {
         if (((String)rawLore.get(i)).replaceAll("(?i)&[0-9a-fk-or]", "").trim().equalsIgnoreCase("NOT FINISHED!!!")) {
            rawLore.remove(i);
            if (i < rawLore.size() && ((String)rawLore.get(i)).isEmpty()) {
               rawLore.remove(i);
            }

            nf = true;
            break;
         }
      }

      this.lore = rawLore;
      this.notFinished = nf;
      this.itemModel = key(s.getString("item-model"));
      this.tooltipStyle = key(s.getString("tooltip-style"));
      this.customModelData = (float)s.getDouble("custom-model-data", (double)-1.0F);
      this.glint = s.getBoolean("glint", s.getBoolean("glow", false));
      MenuLayout.Placement place = MenuLayout.of(id);
      this.menuSlot = place.slot();
      this.countInMenu = s.getBoolean("count-in-menu", true);
      this.season = Math.max(1, Math.min(AltarSMP.SEASON_ARCS.length, place.season()));
      this.arc = Math.max(1, Math.min(AltarSMP.arcsIn(this.season), place.arc()));
      ConfigurationSection st = s.getConfigurationSection("settings");
      this.settings = st != null ? st : s.createSection("settings");
      this.hideAttributes = s.getBoolean("hide-attributes", !st_bool(this.settings, "show-attributes"));
      this.hideUnbreakable = s.getBoolean("hide-unbreakable", !st_bool(this.settings, "show-unbreakable"));
      this.unbreakable = s.getBoolean("unbreakable", true);
      this.hideEnchants = s.getBoolean("hide-enchants", false);
      this.equippableModel = key(s.getString("equippable-model"));

      for(String section : new String[]{"item-enchants", "enchants"}) {
         ConfigurationSection es = s.getConfigurationSection(section);
         if (es != null) {
            for(String name : es.getKeys(false)) {
               int lvl = es.getInt(name, 0);
               if (lvl > 0) {
                  this.enchants.put(name.toLowerCase(Locale.ROOT), lvl);
               }
            }
         }
      }

   }

   private ItemUseAnimation useAnimation() {
      String name = this.str("use-animation", "TRIDENT").toUpperCase(Locale.ROOT);

      try {
         return ItemUseAnimation.valueOf(name);
      } catch (IllegalArgumentException var3) {
         return name.equals("TRIDENT") ? ItemUseAnimation.SPEAR : ItemUseAnimation.EAT;
      }
   }

   private static boolean st_bool(ConfigurationSection settings, String k) {
      return settings.getBoolean(k, false);
   }

   private static NamespacedKey key(String s) {
      return s != null && !s.isBlank() ? NamespacedKey.fromString(s) : null;
   }

   public double d(String k, double def) {
      return this.settings.getDouble(k, def);
   }

   public int i(String k, int def) {
      return this.settings.getInt(k, def);
   }

   public boolean b(String k, boolean def) {
      boolean v = this.settings.getBoolean(k, def);
      return v && BLOCK_DAMAGE_KEYS.contains(k) && !this.id.equals("nuke_remote") && !this.id.equals("pure_blade") && !this.plugin.destroyBlocks() ? false : v;
   }

   public boolean bRaw(String k, boolean def) {
      return this.settings.getBoolean(k, def);
   }

   public String str(String k, String def) {
      return this.settings.getString(k, def);
   }

   public int ticks(String k, double defSeconds) {
      return (int)Math.round(this.settings.getDouble(k, defSeconds) * (double)20.0F);
   }

   public Component displayComponent() {
      return Text.parse(this.display);
   }

   public List<Component> loreComponents(Map<String, String> placeholders, List<String> extra) {
      List<Component> out = new ArrayList();

      for(String line : this.lore) {
         out.add(Text.parse(apply(line, placeholders)));
      }

      for(String line : extra) {
         out.add(Text.parse(apply(line, placeholders)));
      }

      return out;
   }

   private static String apply(String line, Map<String, String> ph) {
      for(Map.Entry<String, String> e : ph.entrySet()) {
         line = line.replace((CharSequence)e.getKey(), (CharSequence)e.getValue());
      }

      return line;
   }

   public ItemStack create() {
      return this.create(Map.of("%kills%", "0"), List.of());
   }

   public ItemStack create(Map<String, String> placeholders, List<String> extraLore) {
      ItemStack item = new ItemStack(this.material);
      item.editMeta((m) -> {
         m.displayName(this.displayComponent());
         m.lore(this.loreComponents(placeholders, extraLore));
         if (this.itemModel != null) {
            m.setItemModel(this.itemModel);
         }

         if (this.tooltipStyle != null) {
            m.setTooltipStyle(this.tooltipStyle);
         }

         if (this.customModelData >= 0.0F) {
            CustomModelDataComponent cmd = m.getCustomModelDataComponent();
            cmd.setFloats(List.of(this.customModelData));
            m.setCustomModelDataComponent(cmd);
         }

         m.setUnbreakable(this.unbreakable);
         if (this.hideAttributes) {
            m.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
         }

         if (this.hideUnbreakable) {
            m.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_UNBREAKABLE});
         }

         if (this.hideEnchants) {
            m.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ENCHANTS});
         }

         for(Map.Entry<String, Integer> en : this.enchants.entrySet()) {
            String k = (String)en.getKey();
            NamespacedKey ek = NamespacedKey.fromString(k.contains(":") ? k : "minecraft:" + k);
            Enchantment ench = ek == null ? null : (Enchantment)Registry.ENCHANTMENT.get(ek);
            if (ench == null) {
               this.plugin.getLogger().warning("Weapon " + this.id + ": unknown enchantment '" + k + "'");
            } else {
               m.addEnchant(ench, (Integer)en.getValue(), true);
            }
         }

         if (this.glint) {
            m.setEnchantmentGlintOverride(true);
         }

         if (this.equippableModel != null) {
            EquippableComponent eq = m.getEquippable();
            EquipmentSlot slot = armorSlot(this.material);
            if (slot != null) {
               eq.setSlot(slot);
            }

            eq.setModel(this.equippableModel);
            m.setEquippable(eq);
         }

         m.getPersistentDataContainer().set(this.plugin.weaponKey(), PersistentDataType.STRING, this.id);
      });
      double hold = this.settings.getDouble("hold-seconds", (double)0.0F);
      if (hold > (double)0.0F && !"SWAP_HAND".equalsIgnoreCase(this.settings.getString("trigger", ""))) {
         Consumable.Builder cb = Consumable.consumable().consumeSeconds((float)hold).animation(this.useAnimation()).hasConsumeParticles(this.settings.getBoolean("consume-particles", false));
         String snd = this.settings.getString("hold-sound", (String)null);
         if (snd != null && !snd.isBlank()) {
            cb.sound(Key.key(snd.equalsIgnoreCase("none") ? "minecraft:intentionally_empty" : snd));
         }

         item.setData(DataComponentTypes.CONSUMABLE, (Consumable)cb.build());
      }

      return item;
   }

   private static EquipmentSlot armorSlot(Material m) {
      String n = m.name();
      if (n.endsWith("_HELMET")) {
         return EquipmentSlot.HEAD;
      } else if (n.endsWith("_CHESTPLATE")) {
         return EquipmentSlot.CHEST;
      } else if (n.endsWith("_LEGGINGS")) {
         return EquipmentSlot.LEGS;
      } else {
         return n.endsWith("_BOOTS") ? EquipmentSlot.FEET : null;
      }
   }

   public void refresh(ItemStack item, Map<String, String> placeholders, List<String> extraLore) {
      item.editMeta((m) -> m.lore(this.loreComponents(placeholders, extraLore)));
   }
}
