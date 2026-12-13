package net.altarsmp.legendaries.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.WeaponRegistry;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickCallback.Options;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class WeaponConfigDialogs {
   public static final String PERMISSION = "altarsmp.config";
   private static final String GENERAL = "";
   private static final TextColor ACCENT;
   private static final TextColor MUTED;
   private static final TextColor OK;
   private static final ClickCallback.Options OPTIONS;
   private final AltarSMP plugin;
   public static final Map<String, String> PLUGIN_SECTIONS;
   private static final Set<String> HIDDEN_GROUPS;
   private static final Map<String, Set<String>> ONLY_KEYS;
   private static final Map<String, String> ABILITY_NAMES;
   private static final int WIDTH = 200;

   public WeaponConfigDialogs(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public static boolean canEdit(CommandSender p) {
      return p.hasPermission("altarsmp.config");
   }

   public Target weaponTarget(String weaponId) {
      Weapon w = this.plugin.weapons().get(weaponId);
      return w == null ? null : new Target(w.id, true, "weaponconfig.yml", sectionId(w.id), Text.parse(Text.cleanName(w.display)));
   }

   public Target rootTarget() {
      return new Target("config", false, "config.yml", "", Component.text("Config", NamedTextColor.WHITE));
   }

   private static String full(Target t, String key) {
      return t.base().isEmpty() ? key : t.base() + "." + key;
   }

   public Target pluginTarget(String sectionPath) {
      if (sectionPath != null && !sectionPath.isBlank()) {
         String path = (String)PLUGIN_SECTIONS.getOrDefault(sectionPath.toLowerCase(Locale.ROOT), sectionPath);
         Component title = (Component)(path.equals("windweaver-fabricator") ? Text.parse("<gradient:#afeffc:#f3fbfc:#afeffc>Windweaver Fabricator") : Component.text(pretty(path), NamedTextColor.WHITE));
         return new Target(path, false, "config.yml", path, title);
      } else {
         return null;
      }
   }

   public Target resolve(String id) {
      if (id == null) {
         return null;
      } else {
         String l = id.toLowerCase(Locale.ROOT);
         if (l.startsWith("plugin:")) {
            return this.pluginTarget(id.substring(7));
         } else {
            return PLUGIN_SECTIONS.containsKey(l) ? this.pluginTarget(l) : this.weaponTarget(l);
         }
      }
   }

   private File file(Target t) {
      return new File(this.plugin.getDataFolder(), t.fileName());
   }

   private static String sectionId(String weaponId) {
      return (String)WeaponRegistry.CONFIG_ALIAS.getOrDefault(weaponId, weaponId);
   }

   private ConfigurationSection root(Target t) {
      YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file(t));

      try {
         InputStream in = this.plugin.getResource(t.fileName());

         try {
            if (in != null) {
               YamlConfiguration def = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
               ConfigurationSection ds = (ConfigurationSection)(t.base().isEmpty() ? def : def.getConfigurationSection(t.base()));
               if (ds != null) {
                  for(String k : ds.getKeys(true)) {
                     if (!ds.isConfigurationSection(k)) {
                        String full = full(t, k);
                        if (!y.contains(full)) {
                           y.set(full, ds.get(k));
                        }
                     }
                  }
               }
            }
         } catch (Throwable var11) {
            if (in != null) {
               try {
                  in.close();
               } catch (Throwable var10) {
                  var11.addSuppressed(var10);
               }
            }

            throw var11;
         }

         if (in != null) {
            in.close();
         }
      } catch (IOException var12) {
      }

      if (t.base().isEmpty()) {
         y.set("infection", (Object)null);
         y.set("break-requires-admin", (Object)null);
         y.set("windweaver-fabricator", (Object)null);
         y.set("crazy-slots", (Object)null);
         y.set("destroy.below-y", (Object)null);
         y.set("pedestal", (Object)null);
         y.set("worldguard", (Object)null);
         return y;
      } else {
         ConfigurationSection sec = y.getConfigurationSection(t.base());
         if (sec != null) {
            for(String g : HIDDEN_GROUPS) {
               int c = g.indexOf(58);
               if (g.substring(0, c).equals(t.base())) {
                  sec.set(g.substring(c + 1), (Object)null);
               }
            }

            for(Map.Entry<String, Set<String>> o : ONLY_KEYS.entrySet()) {
               int c = ((String)o.getKey()).indexOf(58);
               if (((String)o.getKey()).substring(0, c).equals(t.base())) {
                  ConfigurationSection g = sec.getConfigurationSection(((String)o.getKey()).substring(c + 1));
                  if (g != null) {
                     for(String k : new ArrayList(g.getKeys(true))) {
                        if (!g.isConfigurationSection(k) && !((Set)o.getValue()).contains(k)) {
                           g.set(k, (Object)null);
                        }
                     }
                  }
               }
            }
         }

         return sec;
      }
   }

   private static String abilityName(Target t, String group) {
      if (group.equals("")) {
         return "General";
      } else {
         String var3;
         if (t.weapon()) {
            Map var10000 = ABILITY_NAMES;
            String var10001 = t.base();
            var3 = (String)var10000.get(var10001 + ":" + group);
         } else {
            var3 = null;
         }

         String full = var3;
         return full != null ? full : pretty(group);
      }
   }

   private static String pretty(String key) {
      StringBuilder sb = new StringBuilder();

      for(String part : key.split("[-_.]")) {
         if (!part.isEmpty()) {
            if (sb.length() > 0) {
               sb.append(' ');
            }

            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase(Locale.ROOT));
         }
      }

      return sb.toString();
   }

   private static Kind kindOf(Object v) {
      if (v instanceof Boolean) {
         return WeaponConfigDialogs.Kind.BOOL;
      } else if (!(v instanceof Integer) && !(v instanceof Long)) {
         if (v instanceof Number) {
            return WeaponConfigDialogs.Kind.DOUBLE;
         } else {
            return v instanceof String ? WeaponConfigDialogs.Kind.STRING : null;
         }
      } else {
         return WeaponConfigDialogs.Kind.INT;
      }
   }

   private static void collect(ConfigurationSection sec, String prefix, boolean recurse, List<Entry> out) {
      for(String k : sec.getKeys(false)) {
         Object v = sec.get(k);
         String path = prefix.isEmpty() ? k : prefix + "." + k;
         if (v instanceof ConfigurationSection child) {
            if (recurse) {
               collect(child, path, true, out);
            }
         } else {
            Kind kind = kindOf(v);
            if (kind != null) {
               out.add(new Entry("k" + out.size(), path, pretty(path), kind, v));
            }
         }
      }

   }

   private List<Entry> entries(ConfigurationSection root, String group) {
      List<Entry> out = new ArrayList();
      if (root == null) {
         return out;
      } else {
         if (group.equals("")) {
            collect(root, "", false, out);
         } else {
            ConfigurationSection g = root.getConfigurationSection(group);
            if (g != null) {
               List<Entry> inner = new ArrayList();
               collect(g, group, true, inner);

               for(Entry e : inner) {
                  String shown = e.path().substring(group.length() + 1);
                  out.add(new Entry("k" + out.size(), e.path(), pretty(shown), e.kind(), e.current()));
               }
            }
         }

         return out;
      }
   }

   public List<String> paths(Target t) {
      List<Entry> all = new ArrayList();
      ConfigurationSection r = this.root(t);
      if (r != null) {
         collect(r, "", true, all);
      }

      List<String> out = new ArrayList();

      for(Entry e : all) {
         out.add(e.path());
      }

      return out;
   }

   public Object get(Target t, String path) {
      ConfigurationSection r = this.root(t);
      return r == null ? null : r.get(path);
   }

   private static String show(Object v) {
      if (v instanceof Double d) {
         if (d == Math.rint(d) && Math.abs(d) < 1.0E12) {
            return String.valueOf(d);
         }
      }

      return String.valueOf(v);
   }

   private static Component title(Target t) {
      return Component.textOfChildren(new ComponentLike[]{Component.text("Configure ", NamedTextColor.WHITE), t.title()});
   }

   private static ActionButton button(Component label, Component tooltip, int width, Player p, Consumer<Player> run) {
      return ActionButton.create(label, tooltip, width, DialogAction.customClick((view, audience) -> {
         if (audience instanceof Player viewer) {
            viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.4F, 1.4F);
            run.accept(viewer);
         }

      }, OPTIONS));
   }

   public void openAbilities(Player p, String weaponId) {
      Target t = this.resolve(weaponId);
      if (t != null) {
         this.open(p, t);
      }

   }

   public void open(Player p, Target t) {
      if (!canEdit(p)) {
         p.sendMessage(Text.parse("&cYou don't have permission to edit configs."));
      } else {
         ConfigurationSection root = this.root(t);
         List<ActionButton> buttons = new ArrayList();
         if (root != null) {
            this.addSection(buttons, p, t, root, "");

            for(String k : root.getKeys(false)) {
               if (root.isConfigurationSection(k)) {
                  this.addSection(buttons, p, t, root, k);
               }
            }
         }

         ActionButton back = button(Component.text("Back", NamedTextColor.GRAY), (Component)null, 200, p, (v) -> {
            if (!t.weapon() && !t.base().equals("windweaver-fabricator")) {
               v.closeInventory();
            } else {
               this.plugin.menu().openConfig(v);
            }

         });
         DialogType type = (DialogType)(buttons.isEmpty() ? DialogType.notice(back) : DialogType.multiAction(buttons, back, 1));
         List<DialogBody> body = buttons.isEmpty() ? List.of(DialogBody.plainMessage(Component.text("Nothing to edit here.", MUTED), 200)) : List.of();
         Dialog dialog = Dialog.create((factory) -> ((DialogRegistryEntry.Builder)factory.empty()).base(DialogBase.builder(title(t)).canCloseWithEscape(true).body(body).build()).type(type));
         p.showDialog(dialog);
      }
   }

   private void addSection(List<ActionButton> buttons, Player p, Target t, ConfigurationSection root, String group) {
      List<Entry> entries = this.entries(root, group);
      if (!entries.isEmpty()) {
         String section = abilityName(t, group);
         TextComponent var10001 = Component.text("— " + section + " —", NamedTextColor.YELLOW);
         int var10002 = entries.size();
         buttons.add(button(var10001, Component.text("Edit all " + var10002 + (entries.size() == 1 ? " setting" : " settings") + " in this section", MUTED), 200, p, (v) -> this.openEditor(v, t, group, (String)null, Map.of())));

         for(Entry e : entries) {
            buttons.add(button(Component.textOfChildren(new ComponentLike[]{icon(e), Component.text("  " + settingName(t, group, e), ACCENT)}), Component.text("Current: " + show(e.current()), MUTED), 200, p, (v) -> this.openEditor(v, t, group, e.path(), Map.of())));
         }

      }
   }

   private static String settingName(Target t, String group, Entry e) {
      String key = group.equals("") ? e.path() : e.path().substring(group.length() + 1);
      if (key.endsWith("cooldown-seconds") || key.endsWith("duration-seconds")) {
         key = key.substring(0, key.length() - "-seconds".length());
      }

      return group.equals("") ? pretty(key) : abilityName(t, group) + " " + pretty(key);
   }

   private static Component icon(Entry e) {
      if (e.kind() == WeaponConfigDialogs.Kind.BOOL) {
         boolean on = (Boolean)e.current();
         return Component.text(on ? "✔" : "✖", (TextColor)(on ? OK : NamedTextColor.RED));
      } else {
         String key = e.path().substring(e.path().lastIndexOf(46) + 1).toLowerCase(Locale.ROOT);
         if (has(key, "cooldown")) {
            return Component.text("⌛", NamedTextColor.GOLD);
         } else if (has(key, "damage")) {
            return Component.text("⚔", NamedTextColor.AQUA);
         } else if (has(key, "health", "heal")) {
            return Component.text("❤", NamedTextColor.RED);
         } else if (has(key, "range", "radius", "distance", "reach")) {
            return Component.text("\ud83c\udff9", NamedTextColor.GOLD);
         } else if (has(key, "duration", "seconds", "ticks", "minutes")) {
            return Component.text("✦", NamedTextColor.LIGHT_PURPLE);
         } else {
            return has(key, "speed", "level", "amplifier", "knockback", "pull") ? Component.text("⚡", NamedTextColor.AQUA) : Component.text("✎", MUTED);
         }
      }
   }

   private static boolean has(String key, String... words) {
      for(String word : words) {
         if (key.contains(word)) {
            return true;
         }
      }

      return false;
   }

   private void openEditor(Player p, Target t, String group, String only, Map<String, String> typed) {
      if (canEdit(p)) {
         List<Entry> entries = this.entries(this.root(t), group);
         if (only != null) {
            entries.removeIf((ex) -> !ex.path().equals(only));
         }

         if (entries.isEmpty()) {
            this.open(p, t);
         } else {
            List<DialogInput> inputs = new ArrayList();

            for(Entry e : entries) {
               Component label = Component.text(only == null ? e.label() : settingName(t, group, e), NamedTextColor.WHITE);
               if (e.kind() == WeaponConfigDialogs.Kind.BOOL) {
                  boolean initial = typed.containsKey(e.key()) ? Boolean.parseBoolean((String)typed.get(e.key())) : (Boolean)e.current();
                  inputs.add(DialogInput.bool(e.key(), label).initial(initial).build());
               } else {
                  String initial = typed.containsKey(e.key()) ? (String)typed.get(e.key()) : show(e.current());
                  String var10000;
                  switch (e.kind().ordinal()) {
                     case 1 -> var10000 = " (whole number)";
                     case 2 -> var10000 = " (number)";
                     default -> var10000 = "";
                  }

                  String hint = var10000;
                  inputs.add(DialogInput.text(e.key(), Component.textOfChildren(new ComponentLike[]{label, Component.text(hint, MUTED)})).width(260).initial(initial).maxLength(256).build());
               }
            }

            ActionButton save = ActionButton.create(Component.text("Save", OK), Component.text("Write changes and apply them", MUTED), 120, DialogAction.customClick((view, audience) -> {
               if (audience instanceof Player viewer) {
                  this.save(viewer, t, group, only, entries, view);
               }

            }, OPTIONS));
            ActionButton back = button(Component.text("Back", NamedTextColor.GRAY), (Component)null, 120, p, (v) -> this.open(v, t));
            Component heading = (Component)(only != null ? title(t) : Component.textOfChildren(new ComponentLike[]{title(t), Component.text(" - " + abilityName(t, group), NamedTextColor.WHITE)}));
            Dialog dialog = Dialog.create((factory) -> ((DialogRegistryEntry.Builder)factory.empty()).base(DialogBase.builder(heading).canCloseWithEscape(true).inputs(inputs).build()).type(DialogType.confirmation(save, back)));
            p.showDialog(dialog);
         }
      }
   }

   private void save(Player p, Target t, String group, String only, List<Entry> entries, DialogResponseView view) {
      if (canEdit(p)) {
         Map<String, Object> changes = new LinkedHashMap();
         Map<String, String> typed = new LinkedHashMap();
         List<String> errors = new ArrayList();

         for(Entry e : entries) {
            if (e.kind() == WeaponConfigDialogs.Kind.BOOL) {
               Boolean b = view.getBoolean(e.key());
               boolean val = b != null ? b : (Boolean)e.current();
               typed.put(e.key(), String.valueOf(val));
               if (val != (Boolean)e.current()) {
                  changes.put(e.path(), val);
               }
            } else {
               String s = view.getText(e.key());
               if (s == null) {
                  s = show(e.current());
               }

               typed.put(e.key(), s);

               Object parsed;
               try {
                  parsed = parse(e.kind(), s);
               } catch (IllegalArgumentException ex) {
                  String var10001 = e.label();
                  errors.add(var10001 + ": " + ex.getMessage());
                  continue;
               }

               if (!same(parsed, e.current())) {
                  changes.put(e.path(), parsed);
               }
            }
         }

         if (errors.isEmpty()) {
            if (changes.isEmpty()) {
               p.sendMessage(Text.parse("&8» &7Nothing changed."));
               this.afterSave(p, t, group, only);
            } else {
               Bukkit.getScheduler().runTask(this.plugin, () -> {
                  String err = this.write(t, changes, p.getName());
                  if (err != null) {
                     p.sendMessage(Text.parse("&8» &c" + err));
                  } else {
                     int var10001 = changes.size();
                     p.sendMessage(Text.parse("&8» &aSaved &f" + var10001 + (changes.size() == 1 ? " &asetting." : " &asettings.")));
                     p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6F, 1.4F);
                     this.afterSave(p, t, group, only);
                  }
               });
            }
         } else {
            for(String msg : errors) {
               p.sendMessage(Text.parse("&8» &c" + msg));
            }

            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6F, 0.6F);
            this.openEditor(p, t, group, only, typed);
         }
      }
   }

   private void afterSave(Player p, Target t, String group, String only) {
      if (only != null) {
         this.open(p, t);
      } else {
         this.openEditor(p, t, group, (String)null, Map.of());
      }

   }

   private static boolean same(Object a, Object b) {
      if (a instanceof Number x) {
         if (b instanceof Number y) {
            return x.doubleValue() == y.doubleValue();
         }
      }

      return String.valueOf(a).equals(String.valueOf(b));
   }

   private static Object parse(Kind kind, String raw) {
      String s = raw.trim();
      switch (kind.ordinal()) {
         case 0:
            if (!s.equalsIgnoreCase("true") && !s.equalsIgnoreCase("on") && !s.equalsIgnoreCase("yes")) {
               if (!s.equalsIgnoreCase("false") && !s.equalsIgnoreCase("off") && !s.equalsIgnoreCase("no")) {
                  throw new IllegalArgumentException("must be true or false");
               }

               return false;
            }

            return true;
         case 3:
            return raw;
         default:
            double d;
            try {
               d = Double.parseDouble(s);
            } catch (NumberFormatException var7) {
               throw new IllegalArgumentException("\"" + s + "\" is not a number");
            }

            if (!Double.isNaN(d) && !Double.isInfinite(d)) {
               if (kind == WeaponConfigDialogs.Kind.INT) {
                  if (d != Math.rint(d)) {
                     throw new IllegalArgumentException("must be a whole number");
                  } else {
                     long whole = (long)d;
                     return whole >= -2147483648L && whole <= 2147483647L ? (int)whole : whole;
                  }
               } else {
                  return d;
               }
            } else {
               throw new IllegalArgumentException("\"" + s + "\" is not a valid number");
            }
      }
   }

   private static Object guess(String raw) {
      String s = raw.trim();
      if (!s.equalsIgnoreCase("true") && !s.equalsIgnoreCase("false")) {
         if (s.matches("-?\\d+")) {
            try {
               return Integer.parseInt(s);
            } catch (NumberFormatException var3) {
            }
         }

         return s.matches("-?\\d*\\.\\d+|-?\\d+\\.\\d*") ? Double.parseDouble(s) : raw;
      } else {
         return Boolean.parseBoolean(s);
      }
   }

   private String write(Target t, Map<String, Object> changes, String who) {
      File f = this.file(t);
      YamlConfiguration y = YamlConfiguration.loadConfiguration(f);

      for(Map.Entry<String, Object> c : changes.entrySet()) {
         y.set(full(t, (String)c.getKey()), c.getValue());
      }

      try {
         y.save(f);
      } catch (IOException ex) {
         Logger var10000 = this.plugin.getLogger();
         String var10001 = t.fileName();
         var10000.warning("Could not save " + var10001 + ": " + ex.getMessage());
         return "Could not save " + t.fileName() + ". Check the console.";
      }

      this.plugin.reloadAll();
      this.plugin.getLogger().info(who + " changed " + changes.size() + " setting(s) of " + t.base() + " in " + t.fileName() + ": " + String.valueOf(changes));
      return null;
   }

   public Component set(Target t, String path, String raw, String who) {
      Object current = this.get(t, path);
      if (current instanceof ConfigurationSection) {
         return Text.parse("&8» &c" + path + " is a section, pick one of its keys.");
      } else {
         Object value;
         if (current == null) {
            if (t.weapon()) {
               return Text.parse("&8» &cUnknown setting &f" + path + "&c for " + t.id() + ".");
            }

            value = guess(raw);
         } else {
            Kind k = kindOf(current);
            if (k == null) {
               return Text.parse("&8» &c" + path + " can't be edited from a command.");
            }

            try {
               value = parse(k, raw);
            } catch (IllegalArgumentException ex) {
               return Text.parse("&8» &c" + path + ": " + ex.getMessage());
            }
         }

         String err = this.write(t, Map.of(path, value), who);
         if (err != null) {
            return Text.parse("&8» &c" + err);
         } else {
            String var10000 = t.id();
            return Text.parse("&8» &a" + var10000 + " &8› &f" + path + " &7= &e" + show(value) + (current == null ? "" : " &8(was " + show(current) + ")"));
         }
      }
   }

   static {
      ACCENT = NamedTextColor.WHITE;
      MUTED = NamedTextColor.GRAY;
      OK = NamedTextColor.GREEN;
      OPTIONS = (ClickCallback.Options)Options.builder().uses(-1).lifetime(Duration.ofMinutes(30L)).build();
      PLUGIN_SECTIONS = Map.of();
      HIDDEN_GROUPS = Set.of("eclipse_sword:night");
      ONLY_KEYS = Map.of("eclipse_sword:stars", Set.of("damage", "range", "cooldown-seconds"));
      ABILITY_NAMES = Map.ofEntries(Map.entry("vulcan:wrath", "Vulcan's Wrath"), Map.entry("vulcan:scatter", "Scattershot"), Map.entry("frost_scythe:throw", "Scythe Throw"), Map.entry("frost_scythe:ice", "Command of Ice"), Map.entry("illusion_wand:mobs", "Mob Disguises"), Map.entry("bone_blade:leap", "Skeletal Leap"), Map.entry("bone_blade:cage", "Bone Cage"), Map.entry("bloodlust:unlock", "Kill Unlocks"), Map.entry("bloodlust:bleed", "Infection"), Map.entry("bloodlust:trail", "Blood Trail"), Map.entry("bloodlust:hook", "Blood Hook"), Map.entry("nightpiercer:bite", "Crimson Bite"), Map.entry("nightpiercer:transform", "Transformation"), Map.entry("crazy_slots:enchants", "Crazy Slots Enchants"), Map.entry("pale_cannon:shoot", "Pale Cannon"), Map.entry("pale_cannon:shot", "Cannon Shot"), Map.entry("pale_cannon:explosion", "Cannon Explosion"), Map.entry("pale_cannon:roots", "Pale Roots"), Map.entry("pale_cannon:cloud", "Pale Rot Cloud"), Map.entry("pale_cannon:effect", "Pale Rot Effect"), Map.entry("hyperion:lance", "Holy Lance"), Map.entry("hyperion:scorching", "Scorching Blade"), Map.entry("shadow_blade:leap", "Shadow Leap"), Map.entry("shadow_blade:dagger", "Shadow Daggers"), Map.entry("shadow_blade:backstab", "Backstab"), Map.entry("windweaver:leap", "Wind Leap"), Map.entry("windweaver:burst", "Wind Burst"), Map.entry("copper_chestplate:ring", "Static Shock"), Map.entry("copper_leggings:max", "Shockwave"), Map.entry("paladins_battle_axe:earth", "Earthshatter"), Map.entry("paladins_battle_axe:stalwart", "Stalwart Absorption"), Map.entry("pure_blade:shade-soul", "Shade Soul"), Map.entry("pure_blade:cyclone-slash", "Cyclone Slash"), Map.entry("earth_gauntlet:meteor-strike", "Meteor Strike"), Map.entry("earth_gauntlet:mudslide", "Mudslide"), Map.entry("withered_bone_blade:leap", "Wither Leap"), Map.entry("withered_bone_blade:ram", "Wither Ram"), Map.entry("withered_bone_blade:meter", "Wither Cleansing Meter"), Map.entry("withered_bone_blade:overflow", "Wither Overflow"), Map.entry("withered_bone_blade:goo", "Wither Sludge"), Map.entry("cutlass:thousand-cuts", "Thousand Cuts"), Map.entry("cutlass:parry", "Parry"), Map.entry("eclipse_sword:night", "Night Cycle"), Map.entry("eclipse_sword:inferno", "Solar Inferno"), Map.entry("eclipse_sword:leap", "Solar Leap"), Map.entry("eclipse_sword:stars", "Moonlit Stars"), Map.entry("eclipse_sword:shadows", "Moonlit Shadows"), Map.entry("striker:nuke", "Nuke Shot"), Map.entry("striker:stab", "Stab Shot"), Map.entry("echo:sonic-blast", "Sonic Blast"), Map.entry("echo:shriek", "Echo Shriek"), Map.entry("nuke_remote:crater", "Nuke Launch"), Map.entry("knightfall:grappling-hook", "Grappling Hook"), Map.entry("knightfall:hammer-throw", "Hammer Throw"), Map.entry("knightfall:cloak", "Cloak"), Map.entry("knightfall:unlock", "Kill Unlocks"), Map.entry("knightfall:upgrade", "Hammer Upgrades"), Map.entry("tidebreaker:stormcall", "Stormcall"), Map.entry("wither_symbiote:infection", "Symbiote Infection"), Map.entry("wither_symbiote:rampage", "Symbiote Rampage"), Map.entry("dragonrend:hypersonic-slash", "Hypersonic Slash"), Map.entry("dragonrend:infinite-void", "Infinite Void"), Map.entry("omen:vault", "Vault Omen"), Map.entry("omen:conjuring", "Ominous Conjuring"), Map.entry("ancient_blade:deep-connection", "Deep Connection"), Map.entry("ancient_blade:echolocation", "Echolocation"), Map.entry("ancient_blade:shift", "Swift"), Map.entry("ancient_blade:presence", "Presence"), Map.entry("ancient_blade:tightened-grip", "Tightened Grip"), Map.entry("ancient_blade:cataclysm", "Unyielding Darkness"));
   }

   private static enum Kind {
      BOOL,
      INT,
      DOUBLE,
      STRING;

      // $FF: synthetic method
      private static Kind[] $values() {
         return new Kind[]{BOOL, INT, DOUBLE, STRING};
      }
   }

   private static record Entry(String key, String path, String label, Kind kind, Object current) {
   }

   public static record Target(String id, boolean weapon, String fileName, String base, Component title) {
   }
}
