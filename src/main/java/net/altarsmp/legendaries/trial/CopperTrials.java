package net.altarsmp.legendaries.trial;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.pedestal.ItemUtil;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Vault;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

public final class CopperTrials implements Listener {
   public static final String HELMET = "helmet";
   public static final String BOOTS = "boots";
   public static final String LEGGINGS = "leggings";
   public static final String CHESTPLATE = "chestplate";
   public static final List<String> TRIALS = List.of("helmet", "chestplate", "leggings", "boots");
   public static final String FRAGMENT_KEY = "infrared_filter";
   private static final String ORANGE = "&x&B&0&6&7&3&6";
   private final AltarSMP plugin;
   private final File file;
   private boolean helmetActive;
   private int helmetFound;
   private BukkitTask glowTask;
   private BukkitTask locationTask;

   public CopperTrials(AltarSMP plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "coppertrials.yml");
   }

   public void load() {
      if (this.file.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);
         this.helmetActive = y.getBoolean("helmet.active", false);
         this.helmetFound = Math.max(0, y.getInt("helmet.found", 0));
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      y.set("helmet.active", this.helmetActive);
      y.set("helmet.found", this.helmetFound);

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.file);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("Could not save coppertrials.yml: " + ex.getMessage());
      }

   }

   public void start() {
      if (this.glowTask != null) {
         this.glowTask.cancel();
      }

      this.glowTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickGlow, 20L, 20L);
      if (this.locationTask != null) {
         this.locationTask.cancel();
      }

      this.locationTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::broadcastHolders, 1200L, 1200L);
   }

   public void shutdown() {
      if (this.glowTask != null) {
         this.glowTask.cancel();
      }

      this.glowTask = null;
      if (this.locationTask != null) {
         this.locationTask.cancel();
      }

      this.locationTask = null;
   }

   public boolean isActive(String trial) {
      return "helmet".equals(trial) && this.helmetActive;
   }

   public int helmetFound() {
      return this.helmetFound;
   }

   public int maxFragments() {
      return Math.max(1, this.plugin.getConfig().getInt("coppertrial.helmet.max-fragments", 5));
   }

   public boolean startHelmet() {
      if (this.helmetActive) {
         return false;
      } else {
         this.helmetActive = true;
         this.helmetFound = 0;
         this.save();
         int max = this.maxFragments();
         broadcast(Text.parse("&x&B&0&6&7&3&6&lThe Copper Helmet Fragment Event has begun!"));
         broadcast(Text.parse("&fYou can now discover &x&B&0&6&7&3&6&lHelmet Fragments&f from &x&B&0&6&7&3&6&lOminous Trial Chambers Vaults&f!"));
         broadcast(Text.parse("&fOnly &x&B&0&6&7&3&6&l" + max + "&f fragments can be retrieved. Holding a fragment will make you glow and be visible to all players!"));
         return true;
      }
   }

   public boolean endHelmet() {
      if (!this.helmetActive) {
         return false;
      } else {
         this.helmetActive = false;
         this.save();
         return true;
      }
   }

   private static void broadcast(Component c) {
      Bukkit.getServer().sendMessage(c);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onVaultLoot(BlockDispenseLootEvent e) {
      if (this.helmetActive) {
         Block block = e.getBlock();
         if (block.getType() == Material.VAULT) {
            BlockData var4 = block.getBlockData();
            if (var4 instanceof Vault) {
               Vault vault = (Vault)var4;
               if (vault.isOminous()) {
                  if (e.getPlayer() == null) {
                     return;
                  }

                  int max = this.maxFragments();
                  if (this.helmetFound >= max) {
                     return;
                  }

                  double chance = Math.max((double)0.0F, Math.min((double)1.0F, this.plugin.getConfig().getDouble("coppertrial.helmet.chance", (double)0.25F)));
                  if (Math.random() >= chance) {
                     return;
                  }

                  ItemStack fragment = this.plugin.recipes().ingredient("infrared_filter", 1);
                  if (fragment == null) {
                     this.plugin.getLogger().warning("Copper helmet trial: ingredient 'infrared_filter' is missing from recipes.yml.");
                     return;
                  }

                  List<ItemStack> loot = new ArrayList(e.getDispensedLoot());
                  loot.add(fragment);
                  e.setDispensedLoot(loot);
                  ++this.helmetFound;
                  this.save();
                  broadcast(Text.parse("&x&B&0&6&7&3&6&lA Helmet Fragment has spawned!"));
                  broadcast(Text.parse("&7(" + this.helmetFound + "/" + max + ")"));
                  this.plugin.getLogger().info("Copper helmet trial: " + e.getPlayer().getName() + " found a fragment (" + this.helmetFound + "/" + max + ").");
                  return;
               }
            }

         }
      }
   }

   private boolean isFragment(ItemStack item) {
      if (item != null && !item.getType().isAir()) {
         ItemStack ref = this.plugin.recipes().ingredient("infrared_filter", 1);
         return ref != null && ItemUtil.matches(ref, item);
      } else {
         return false;
      }
   }

   private boolean holdsFragment(Player p) {
      PlayerInventory inv = p.getInventory();
      if (!this.isFragment(inv.getItemInMainHand()) && !this.isFragment(inv.getItemInOffHand())) {
         for(ItemStack s : inv.getContents()) {
            if (this.isFragment(s)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static String dimensionName(World world) {
      String var10000;
      switch (world.getEnvironment()) {
         case NORMAL -> var10000 = "Overworld";
         case NETHER -> var10000 = "Nether";
         case THE_END -> var10000 = "End";
         default -> var10000 = world.getName();
      }

      return var10000;
   }

   private void broadcastHolders() {
      if (this.helmetActive) {
         for(Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isDead() && this.holdsFragment(p)) {
               Location l = p.getLocation();
               String var10000 = p.getName();
               broadcast(Text.parse("&x&B&0&6&7&3&6&l" + var10000 + "&f has a &x&B&0&6&7&3&6&lHelmet Fragment&f in the &x&B&0&6&7&3&6&l" + dimensionName(l.getWorld()) + "&f at (" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ() + ")"));
            }
         }

      }
   }

   private void tickGlow() {
      if (this.helmetActive) {
         for(Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isDead() && this.holdsFragment(p)) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false, false));
            }
         }

      }
   }
}
