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
import java.util.List;
import java.util.Map;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.RecipeBook;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.WeaponRegistry;
import net.altarsmp.legendaries.pedestal.ItemUtil;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickCallback.Options;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class WeaponDialogs {
   private static final ClickCallback.Options OPTIONS = (ClickCallback.Options)Options.builder().uses(-1).lifetime(Duration.ofMinutes(30L)).build();
   private final AltarSMP plugin;

   public WeaponDialogs(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void openList(Player p) {
      List<ActionButton> buttons = new ArrayList();

      for(Weapon w : this.plugin.weapons().all()) {
         buttons.add(ActionButton.create(Text.parse(Text.cleanName(w.display)), Component.text("Recipe and settings", NamedTextColor.GRAY), 150, DialogAction.customClick((view, audience) -> {
            if (audience instanceof Player viewer) {
               this.openDetail(viewer, w);
            }

         }, OPTIONS)));
      }

      ActionButton back = ActionButton.create(Component.text("Back to menu", NamedTextColor.GRAY), (Component)null, 150, DialogAction.customClick((view, audience) -> {
         if (audience instanceof Player viewer) {
            this.plugin.menu().open(viewer);
         }

      }, OPTIONS));
      List<DialogBody> body = new ArrayList();
      body.add(DialogBody.plainMessage(Component.text("Pick a legendary to see its recipe and settings.", NamedTextColor.GRAY), 300));
      Dialog dialog = Dialog.create((factory) -> ((DialogRegistryEntry.Builder)factory.empty()).base(DialogBase.builder(Text.parse("&6Legendary Weapons")).canCloseWithEscape(true).body(body).build()).type(DialogType.multiAction(buttons, back, 2)));
      p.showDialog(dialog);
   }

   public void openDetail(Player p, Weapon w) {
      List<DialogBody> body = new ArrayList();
      ItemStack icon = this.plugin.buildFor(p, w);
      body.add(DialogBody.item(icon).showTooltip(false).build());
      List<RecipeBook.Entry> entries = this.plugin.recipes().entries(w.id);
      if (entries != null && !entries.isEmpty()) {
         List<Component> lines = new ArrayList();

         for(RecipeBook.Entry e : entries) {
            ItemStack ing = this.plugin.recipes().ingredient(e.item(), e.amount());
            Component name = (Component)(ing == null ? Component.text(e.item(), NamedTextColor.RED) : ItemUtil.ingredientName(ing).colorIfAbsent(NamedTextColor.WHITE));
            lines.add(Component.textOfChildren(new ComponentLike[]{Component.text(e.amount() + "x ", NamedTextColor.GRAY), name}));
         }

         body.add(DialogBody.plainMessage(section("Pedestal recipe", Component.join(JoinConfiguration.newlines(), lines)), 320));
      }

      List<Component> cfg = new ArrayList();
      cfg.add(kv("material", w.material.name()));
      cfg.add(kv("item-model", String.valueOf(w.itemModel)));

      for(String key : w.settings.getKeys(true)) {
         if (!key.equals("mobs") && !key.startsWith("mobs.") && !w.settings.isConfigurationSection(key) && !((Map)WeaponRegistry.FIXED.getOrDefault(WeaponRegistry.CONFIG_ALIAS.getOrDefault(w.id, w.id), Map.of())).containsKey(key)) {
            cfg.add(kv(key, String.valueOf(w.settings.get(key))));
         }
      }

      ConfigurationSection mobs = w.settings.getConfigurationSection("mobs");
      if (mobs != null) {
         cfg.add(kv("mobs", mobs.getKeys(false).size() + " entries (see weaponconfig.yml)"));
      }

      body.add(DialogBody.plainMessage(section("Configuration", Component.join(JoinConfiguration.newlines(), cfg)), 320));
      ActionButton back = ActionButton.create(Component.text("Back", NamedTextColor.GRAY), (Component)null, 120, DialogAction.customClick((view, audience) -> {
         if (audience instanceof Player viewer) {
            this.openList(viewer);
         }

      }, OPTIONS));
      ActionButton close = ActionButton.create(Component.text("Close", NamedTextColor.RED), (Component)null, 120, (DialogAction)null);
      Dialog dialog = Dialog.create((factory) -> ((DialogRegistryEntry.Builder)factory.empty()).base(DialogBase.builder(Text.parse(Text.cleanName(w.display))).canCloseWithEscape(true).body(body).build()).type(DialogType.confirmation(back, close)));
      p.showDialog(dialog);
   }

   private static Component section(String title, Component content) {
      return Component.textOfChildren(new ComponentLike[]{Component.text(title, NamedTextColor.GOLD), Component.newline(), content});
   }

   private static Component kv(String key, String value) {
      return Component.textOfChildren(new ComponentLike[]{Component.text(key + ": ", NamedTextColor.GRAY), Component.text(value, NamedTextColor.WHITE)});
   }
}
