package net.altarsmp.legendaries.pedestal;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.recipes.CustomRecipe;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextDecoration.State;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.entity.TextDisplay.TextAlignment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PedestalManager {
   private final AltarSMP plugin;
   private final Map<UUID, Pedestal> pedestals = new LinkedHashMap();
   private final File file;
   private BukkitTask task;
   private int tickCount;
   private boolean open = true;
   private static final double FROST_TEXT_HEIGHT = (double)3.5F;
   private static final Map<String, Double> ROLL = Map.ofEntries(Map.entry("frost_scythe", (double)0.0F), Map.entry("frost_scythe_throw", (double)0.0F), Map.entry("illusion_wand", (double)0.0F), Map.entry("bone_blade", (double)0.0F), Map.entry("bone_blade_rmb", (double)0.0F), Map.entry("bloodlust", (double)0.0F), Map.entry("hyperion", (double)0.0F), Map.entry("nightpiercer", (double)0.0F), Map.entry("windweaver", (double)0.0F), Map.entry("amethyst_pickaxe", (double)0.0F), Map.entry("amethyst_axe", (double)0.0F), Map.entry("bow_of_deception", (double)0.0F));

   public PedestalManager(AltarSMP plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "pedestals.yml");
   }

   private float defScale() {
      return 1.0F;
   }

   private double defItemHeight() {
      return 1.9;
   }

   private float defRot(String axis) {
      return 0.0F;
   }

   private float defSpin() {
      return 90.0F;
   }

   private double defTextHeight() {
      return (double)3.0F;
   }

   public boolean isOpen() {
      return this.open;
   }

   public void setOpen(boolean open) {
      this.open = open;
      this.save();
   }

   public void load() {
      this.pedestals.clear();
      if (this.file.exists()) {
         YamlConfiguration cfg = YamlConfiguration.loadConfiguration(this.file);
         this.open = cfg.getBoolean("altars-open", true);
         ConfigurationSection sec = cfg.getConfigurationSection("pedestals");
         if (sec != null) {
            for(String key : sec.getKeys(false)) {
               try {
                  ConfigurationSection s = sec.getConfigurationSection(key);
                  if (s != null) {
                     ItemStack result = decode(s.getString("result"));
                     List<ItemStack> ings = new ArrayList();

                     for(String enc : s.getStringList("ingredients")) {
                        ings.add(decode(enc));
                     }

                     Pedestal p = new Pedestal(UUID.fromString(key), s.getString("world"), s.getInt("x"), s.getInt("y"), s.getInt("z"), result, ings, s.getBoolean("used"), (float)s.getDouble("item-scale", (double)this.defScale()), s.getDouble("item-height", this.defItemHeight()), s.getDouble("text-height", this.defTextHeight()), (float)s.getDouble("rotation-x", (double)this.defRot("x")), (float)s.getDouble("rotation-y", s.getDouble("rotation", (double)this.defRot("y"))), (float)s.getDouble("rotation-z", (double)this.defRot("z")), (float)s.getDouble("spin-speed", (double)this.defSpin()));
                     p.weaponId = s.getString("weapon");
                     p.customRecipe = s.getString("custom");
                     if (("frost_scythe".equals(p.weaponId) || "frost_scythe_throw".equals(p.weaponId)) && p.textHeight == (double)3.0F) {
                        p.textHeight = (double)3.5F;
                     }

                     this.refreshFromRecipe(p);
                     this.pedestals.put(p.id, p);
                  }
               } catch (Exception ex) {
                  this.plugin.getLogger().warning("Could not load pedestal " + key + ": " + ex.getMessage());
               }
            }

            this.plugin.getLogger().info("Loaded " + this.pedestals.size() + " pedestal(s).");
         }
      }
   }

   public void save() {
      YamlConfiguration cfg = new YamlConfiguration();
      cfg.set("altars-open", this.open);

      for(Pedestal p : this.pedestals.values()) {
         String base = "pedestals." + String.valueOf(p.id);
         cfg.set(base + ".world", p.worldName);
         cfg.set(base + ".x", p.x);
         cfg.set(base + ".y", p.y);
         cfg.set(base + ".z", p.z);
         cfg.set(base + ".used", p.used);
         if (p.weaponId != null) {
            cfg.set(base + ".weapon", p.weaponId);
         }

         if (p.customRecipe != null) {
            cfg.set(base + ".custom", p.customRecipe);
         }

         cfg.set(base + ".item-scale", (double)p.itemScale);
         cfg.set(base + ".item-height", p.itemHeight);
         cfg.set(base + ".text-height", p.textHeight);
         cfg.set(base + ".rotation-x", (double)p.rotX);
         cfg.set(base + ".rotation-y", (double)p.rotY);
         cfg.set(base + ".rotation-z", (double)p.rotZ);
         cfg.set(base + ".spin-speed", (double)p.spinSpeed);
         cfg.set(base + ".result", encode(p.result));
         List<String> ings = new ArrayList();

         for(ItemStack i : p.ingredients) {
            ings.add(encode(i));
         }

         cfg.set(base + ".ingredients", ings);
      }

      try {
         this.plugin.getDataFolder().mkdirs();
         cfg.save(this.file);
      } catch (IOException e) {
         this.plugin.getLogger().severe("Could not save pedestals.yml: " + e.getMessage());
      }

   }

   private static String encode(ItemStack item) {
      return Base64.getEncoder().encodeToString(item.serializeAsBytes());
   }

   private static ItemStack decode(String s) {
      return ItemStack.deserializeBytes(Base64.getDecoder().decode(s));
   }

   public Collection<Pedestal> all() {
      return this.pedestals.values();
   }

   public Pedestal at(Block block) {
      return this.at(block.getLocation());
   }

   public Pedestal at(Location loc) {
      for(Pedestal p : this.pedestals.values()) {
         if (p.worldName.equals(loc.getWorld().getName()) && p.x == loc.getBlockX() && p.y == loc.getBlockY() && p.z == loc.getBlockZ()) {
            return p;
         }
      }

      return null;
   }

   public Pedestal lookingAt(Player player) {
      Block b = player.getTargetBlockExact(6);
      return b == null ? null : this.at(b.getLocation());
   }

   public Material pedestalMaterial() {
      return material(this.plugin.getConfig().getString("pedestal-block", this.plugin.getConfig().getString("pedestal.block")), Material.STRUCTURE_BLOCK);
   }

   public Pedestal create(ItemStack result, List<ItemStack> ingredients, Location loc) {
      ItemStack res = result.clone();
      res.setAmount(1);
      Pedestal p = new Pedestal(UUID.randomUUID(), loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), res, ingredients, false, this.defScale(), this.defItemHeight(), this.defTextHeight(), this.defRot("x"), this.defRot("y"), this.defRot("z"), this.defSpin());
      this.pedestals.put(p.id, p);
      this.save();
      this.spawn(p);
      return p;
   }

   public Pedestal createForWeapon(String weaponId, ItemStack result, List<ItemStack> ingredients, Location loc) {
      Pedestal p = this.create(result, ingredients, loc);
      p.weaponId = weaponId;
      p.consume = this.plugin.recipes().consumeFlags(weaponId);
      this.applyWeaponHeights(p);
      this.spawn(p);
      this.save();
      return p;
   }

   private void applyWeaponHeights(Pedestal p) {
      if ("frost_scythe".equals(p.weaponId) || "frost_scythe_throw".equals(p.weaponId)) {
         p.textHeight = (double)3.5F;
      }

   }

   public Pedestal createForCustom(String recipeName, ItemStack result, List<ItemStack> ingredients, Location loc) {
      Pedestal p = this.create(result, ingredients, loc);
      p.customRecipe = recipeName;
      this.save();
      return p;
   }

   public int unlinkCustom(String recipeName) {
      int n = 0;

      for(Pedestal p : this.pedestals.values()) {
         if (recipeName.equals(p.customRecipe)) {
            p.customRecipe = null;
            ++n;
         }
      }

      if (n > 0) {
         this.save();
      }

      return n;
   }

   public boolean refreshFromRecipe(Pedestal p) {
      if (p.customRecipe != null) {
         CustomRecipe r = this.plugin.customRecipes().get(p.customRecipe);
         if (r == null) {
            return false;
         } else {
            p.result = r.result.clone();
            p.ingredients = r.copyIngredients();
            p.consume = null;
            return true;
         }
      } else if (p.weaponId == null) {
         return false;
      } else {
         Weapon w = this.plugin.weapons().get(p.weaponId);
         List<ItemStack> ings = this.plugin.recipes().build(p.weaponId);
         if (ings == null) {
            return false;
         } else {
            ItemStack res;
            if (w != null) {
               res = w.create(Map.of("%kills%", "0"), List.of());
            } else {
               res = this.plugin.recipes().ingredient(p.weaponId, 1);
               if (res == null) {
                  return false;
               }
            }

            p.result = res;
            p.ingredients = ings;
            p.consume = this.plugin.recipes().consumeFlags(p.weaponId);
            return true;
         }
      }
   }

   public void reloadRecipes() {
      for(Pedestal p : this.pedestals.values()) {
         this.refreshFromRecipe(p);
         this.spawn(p);
      }

      this.save();
   }

   public void remove(Pedestal p) {
      this.despawn(p);
      World w = p.world();
      if (w != null && w.isChunkLoaded(p.x >> 4, p.z >> 4)) {
         Block b = w.getBlockAt(p.x, p.y, p.z);
         if (b.getType() == this.pedestalMaterial()) {
            b.setType(Material.AIR, false);
         }
      }

      this.pedestals.remove(p.id);
      this.save();
   }

   public void applyEdit(Pedestal p) {
      this.save();
      World w = p.world();
      if (!p.used && w != null && w.isChunkLoaded(p.x >> 4, p.z >> 4)) {
         this.removeShowcase(p);
         this.spawnShowcase(p, w);
      }
   }

   public void reset(Pedestal p) {
      p.used = false;
      this.save();
      this.spawn(p);
   }

   public void spawnAllLoaded() {
      for(Pedestal p : this.pedestals.values()) {
         this.spawn(p);
      }

   }

   public void onChunkLoad(Chunk chunk) {
      String w = chunk.getWorld().getName();

      for(Pedestal p : this.pedestals.values()) {
         if (p.inChunk(w, chunk.getX(), chunk.getZ())) {
            Bukkit.getScheduler().runTask(this.plugin, () -> this.spawn(p));
         }
      }

   }

   public void onChunkUnload(Chunk chunk) {
      String w = chunk.getWorld().getName();

      for(Pedestal p : this.pedestals.values()) {
         if (p.inChunk(w, chunk.getX(), chunk.getZ())) {
            this.despawn(p);
         }
      }

   }

   public void spawn(Pedestal p) {
      this.despawn(p);
      World w = p.world();
      if (w != null && w.isChunkLoaded(p.x >> 4, p.z >> 4)) {
         Block block = w.getBlockAt(p.x, p.y, p.z);
         if (block.getType() != this.pedestalMaterial()) {
            block.setType(this.pedestalMaterial(), false);
         }

         if (!p.used) {
            this.spawnShowcase(p, w);
         }

      }
   }

   private float showcaseRoll(ItemStack shown) {
      Weapon w = this.plugin.weapons().fromItem(shown);
      if (w == null) {
         return 0.0F;
      } else {
         String mat = w.material.name();
         boolean diagonal = mat.endsWith("_SWORD") || mat.endsWith("_AXE") || mat.endsWith("_PICKAXE") || mat.endsWith("_SPEAR") || mat.equals("TRIDENT");
         return (float)w.d("pedestal-roll-degrees", (Double)ROLL.getOrDefault(w.id, diagonal ? (double)45.0F : (double)0.0F));
      }
   }

   private void spawnShowcase(Pedestal p, World w) {
      float scale = p.itemScale;
      double itemY = p.itemHeight;
      double holoY = p.textHeight;
      ItemStack shown = p.result.clone();
      shown.setAmount(1);
      p.roll = this.showcaseRoll(shown);
      ItemDisplay item = (ItemDisplay)w.spawn(new Location(w, (double)p.x + (double)0.5F, (double)p.y + itemY, (double)p.z + (double)0.5F), ItemDisplay.class, (d) -> {
         d.setItemStack(shown);
         d.setItemDisplayTransform(ItemDisplayTransform.FIXED);
         d.setBillboard(Billboard.FIXED);
         d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
         d.setPersistent(false);
      });
      p.itemDisplay = item.getUniqueId();
      p.parts.add(p.itemDisplay);
      TextDisplay text = (TextDisplay)w.spawn(new Location(w, (double)p.x + (double)0.5F, (double)p.y + holoY, (double)p.z + (double)0.5F), TextDisplay.class, (d) -> {
         d.text(this.hologram(p));
         d.setBillboard(Billboard.CENTER);
         d.setDefaultBackground(false);
         d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
         d.setShadowed(true);
         d.setAlignment(TextAlignment.CENTER);
         d.setLineWidth(400);
         d.setPersistent(false);
      });
      p.textDisplay = text.getUniqueId();
      p.parts.add(p.textDisplay);
   }

   private static Material material(String name, Material fallback) {
      Material m = name == null ? null : Material.matchMaterial(name);
      return m != null && m.isBlock() ? m : fallback;
   }

   private Component hologram(Pedestal p) {
      List<Component> lines = new ArrayList();

      for(ItemStack ing : p.ingredients) {
         lines.add(Component.textOfChildren(new ComponentLike[]{Component.text(ing.getAmount() + "x ", NamedTextColor.WHITE), ItemUtil.ingredientName(ing).colorIfAbsent(NamedTextColor.WHITE)}));
      }

      lines.add(ItemUtil.name(p.result).colorIfAbsent(NamedTextColor.GRAY));
      return Component.join(JoinConfiguration.newlines(), lines);
   }

   public void despawn(Pedestal p) {
      for(UUID id : p.parts) {
         Entity e = Bukkit.getEntity(id);
         if (e != null) {
            e.remove();
         }
      }

      p.parts.clear();
      p.itemDisplay = null;
      p.textDisplay = null;
   }

   private void removeShowcase(Pedestal p) {
      for(UUID id : new UUID[]{p.itemDisplay, p.textDisplay}) {
         if (id != null) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) {
               e.remove();
            }

            p.parts.remove(id);
         }
      }

      p.itemDisplay = null;
      p.textDisplay = null;
   }

   public void startTask() {
      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         this.tickCount += 2;

         for(Pedestal p : this.pedestals.values()) {
            if (!p.used && p.itemDisplay != null) {
               Entity e = Bukkit.getEntity(p.itemDisplay);
               if (e instanceof ItemDisplay) {
                  ItemDisplay d = (ItemDisplay)e;
                  p.angle += (float)Math.toRadians((double)(p.spinSpeed * 0.1F));
                  if (!d.getWorld().getNearbyPlayers(d.getLocation(), (double)64.0F).isEmpty()) {
                     float zTilt = (float)Math.toRadians((double)(p.rotZ + p.roll));
                     Quaternionf q = (new Quaternionf()).rotationY((float)Math.toRadians((double)p.rotY) + p.angle).rotateX((float)Math.toRadians((double)p.rotX)).rotateZ(zTilt);
                     float bob = (float)Math.sin((double)this.tickCount * 0.08) * 0.06F;
                     d.setInterpolationDelay(0);
                     d.setInterpolationDuration(2);
                     d.setTransformation(new Transformation(new Vector3f(0.0F, bob, 0.0F), q, new Vector3f(p.itemScale, p.itemScale, p.itemScale), new Quaternionf()));
                  }
               }
            }
         }

      }, 2L, 2L);
   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
      }

      for(Pedestal p : this.pedestals.values()) {
         this.despawn(p);
      }

      this.save();
   }

   public void tryCraft(Player player, Pedestal p) {
      if (!player.hasPermission("altarsmp.pedestal.use")) {
         player.sendMessage(Component.text("You don't have permission to use pedestals.", NamedTextColor.RED));
      } else if (!this.open) {
         player.sendMessage(Component.text("The altar's aren't open", NamedTextColor.RED));
      } else if (p.used) {
         player.sendMessage(Component.text("This pedestal has already been used!", NamedTextColor.RED));
      } else {
         CustomRecipe customRecipe = p.customRecipe == null ? null : this.plugin.customRecipes().get(p.customRecipe);
         if (customRecipe != null && !this.plugin.customRecipes().canCraft(customRecipe)) {
            player.sendMessage(Component.text("This recipe has reached its limit (" + customRecipe.crafted + "/" + customRecipe.limit + ").", NamedTextColor.RED));
         } else {
            PlayerInventory inv = player.getInventory();
            List<Missing> missing = new ArrayList();

            for(ItemStack ing : p.ingredients) {
               int lacking = ing.getAmount() - ItemUtil.count(inv, ing);
               if (lacking > 0) {
                  missing.add(new Missing(ItemUtil.ingredientName(ing).colorIfAbsent(NamedTextColor.WHITE), lacking));
               }
            }

            if (!missing.isEmpty()) {
               for(Component line : missingLines(missing)) {
                  player.sendMessage(line);
               }

            } else {
               for(int i = 0; i < p.ingredients.size(); ++i) {
                  if (p.consume == null || i >= p.consume.size() || (Boolean)p.consume.get(i)) {
                     ItemStack ing = (ItemStack)p.ingredients.get(i);
                     ItemUtil.take(inv, ing, ing.getAmount());
                  }
               }

               if (customRecipe != null) {
                  this.plugin.customRecipes().markCrafted(customRecipe);
               }

               ItemStack reward = this.plugin.buildFor(player, p.result);
               Map<Integer, ItemStack> leftover = inv.addItem(new ItemStack[]{reward});

               for(ItemStack rest : leftover.values()) {
                  player.getWorld().dropItemNaturally(player.getLocation(), rest);
               }

               if (this.plugin.getConfig().getBoolean("sound-to-everyone", false)) {
                  for(Player online : Bukkit.getOnlinePlayers()) {
                     online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
                  }
               } else {
                  player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
               }

               Weapon crafted = this.plugin.weapons().fromItem(p.result);
               if (crafted != null && crafted.id.equals("crazy_slots")) {
                  this.plugin.roles().makeUnconvertibleVampire(player);
               }

               if (crafted != null && crafted.id.equals("copper_helmet")) {
                  this.plugin.copperTrials().endHelmet();
               }

               Component craftedName = crafted != null && crafted.id.equals("pale_cannon") ? jumbledGradient("pwrttg ciwqkas", 15429930, 9539985) : ItemUtil.name(p.result).colorIfAbsent(NamedTextColor.WHITE).decorationIfAbsent(TextDecoration.BOLD, State.FALSE);
               Bukkit.broadcast(Component.textOfChildren(new ComponentLike[]{Component.text(player.getName(), NamedTextColor.WHITE, new TextDecoration[]{TextDecoration.BOLD}), Component.text(" has crafted the ", NamedTextColor.GOLD, new TextDecoration[]{TextDecoration.BOLD}), craftedName, Component.text("!", NamedTextColor.GOLD, new TextDecoration[]{TextDecoration.BOLD})}));
               World strikeWorld = p.world();
               if (strikeWorld != null) {
                  strikeWorld.strikeLightningEffect(new Location(strikeWorld, (double)p.x + (double)0.5F, (double)p.y + (double)1.5F, (double)p.z + (double)0.5F));
               }

               p.used = true;
               this.removeShowcase(p);
               this.save();
            }
         }
      }
   }

   private static Component jumbledGradient(String text, int from, int to) {
      Component out = Component.empty();
      int n = Math.max(1, text.length() - 1);

      for(int i = 0; i < text.length(); ++i) {
         float t = (float)i / (float)n;
         int r = Math.round((float)(from >> 16 & 255) * (1.0F - t) + (float)(to >> 16 & 255) * t);
         int g = Math.round((float)(from >> 8 & 255) * (1.0F - t) + (float)(to >> 8 & 255) * t);
         int b = Math.round((float)(from & 255) * (1.0F - t) + (float)(to & 255) * t);
         out = out.append(((TextComponent)Component.text(String.valueOf(text.charAt(i)), TextColor.color(r, g, b)).decoration(TextDecoration.OBFUSCATED, false)).decoration(TextDecoration.BOLD, false));
      }

      return out;
   }

   static List<Component> missingLines(List<Missing> missing) {
      List<Component> lines = new ArrayList();

      for(Missing m : missing) {
         lines.add(((TextComponent)Component.text("You don't have enough ", NamedTextColor.WHITE).append(m.name())).append(Component.text("!", NamedTextColor.WHITE)));
      }

      return lines;
   }

   private static record Missing(Component name, int amount) {
   }
}
