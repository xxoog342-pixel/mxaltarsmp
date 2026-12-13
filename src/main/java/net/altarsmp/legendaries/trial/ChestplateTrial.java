package net.altarsmp.legendaries.trial;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.File;
import java.io.IOException;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.pedestal.ItemUtil;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public final class ChestplateTrial implements Listener {
   private static final String ORANGE = "&x&B&0&6&7&3&6";
   private static final String CFG = "coppertrial.chestplate.";
   private static final String TAG = "altarsmp_chestplate_shard";
   private static final double HOVER_HEIGHT = 1.6;
   private static final String SHARD_INGREDIENT = "lightning_in_a_bottle";
   private static final int SHARD_COUNT = 1;
   private static final Set<Material> PLATFORM_BLOCKS;
   private final AltarSMP plugin;
   private final File stateFile;
   private final NamespacedKey shardKey;
   private final Random rnd = new Random();
   private boolean active;
   private int shardsLeft;
   private String worldName;
   private int px;
   private int py;
   private int pz;
   private int platformRadius;
   private int platformDepth;
   private BukkitTask task;
   private long tickCount;
   private final Map<UUID, Long> nextStrike = new HashMap();
   private final Map<UUID, Long> launchedAt = new HashMap();
   private ItemDisplay shardDisplay;
   private TextDisplay shardLabel;
   private Interaction shardHitbox;

   public ChestplateTrial(AltarSMP plugin) {
      this.plugin = plugin;
      this.stateFile = new File(plugin.getDataFolder(), "chestplate-state.yml");
      this.shardKey = new NamespacedKey(plugin, "chestplate_shard");
   }

   private double cfgD(String key, double def) {
      return def;
   }

   private int cfgI(String key, int def) {
      return def;
   }

   private boolean cfgB(String key, boolean def) {
      return def;
   }

   public void load() {
      this.active = false;
      this.shardsLeft = 0;
      this.worldName = null;
      if (this.stateFile.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.stateFile);
         this.active = y.getBoolean("active", false);
         this.shardsLeft = Math.max(0, y.getInt("shards-left", 0));
         this.worldName = y.getString("world");
         this.px = y.getInt("x");
         this.py = y.getInt("y");
         this.pz = y.getInt("z");
         this.platformRadius = y.getInt("radius", 7);
         this.platformDepth = y.getInt("depth", 8);
         if (this.worldName == null) {
            this.active = false;
         }

      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      y.set("active", this.active);
      y.set("shards-left", this.shardsLeft);
      y.set("world", this.worldName);
      y.set("x", this.px);
      y.set("y", this.py);
      y.set("z", this.pz);
      y.set("radius", this.platformRadius);
      y.set("depth", this.platformDepth);

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.stateFile);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("Could not save chestplate-state.yml: " + ex.getMessage());
      }

   }

   public void start() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 10L);
   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = null;
      if (this.shardDisplay != null) {
         this.shardDisplay.remove();
      }

      if (this.shardLabel != null) {
         this.shardLabel.remove();
      }

      if (this.shardHitbox != null) {
         this.shardHitbox.remove();
      }

      this.shardDisplay = null;
      this.shardLabel = null;
      this.shardHitbox = null;
   }

   public boolean isActive() {
      return this.active;
   }

   public int shardsLeft() {
      return this.shardsLeft;
   }

   public boolean startEvent(Location at) {
      if (this.active) {
         return false;
      } else {
         World w = at.getWorld();
         this.worldName = w.getName();
         this.px = at.getBlockX();
         this.pz = at.getBlockZ();
         this.py = w.getMaxHeight() - Math.max(1, this.cfgI("top-offset", 4));
         this.platformRadius = Math.max(3, this.cfgI("platform-radius", 7));
         this.platformDepth = Math.max(2, this.cfgI("platform-depth", 8));
         this.shardsLeft = 1;
         this.nextStrike.clear();
         this.launchedAt.clear();
         this.buildPlatform(w);
         this.spawnShard(w);
         this.active = true;
         this.save();
         broadcast(Text.parse("&x&B&0&6&7&3&6&lThe Chestplate Shard Event has begun!"));
         broadcast(Text.parse("&fRetrieve the &x&B&0&6&7&3&6&lChestplate Shards&f from the top of the world!"));
         broadcast(Text.parse("&fLocation: &x&B&0&6&7&3&6&lX:&f " + this.px + " &x&B&0&6&7&3&6&lY:&f " + this.py + " &x&B&0&6&7&3&6&lZ:&f " + this.pz));
         broadcast(Text.parse("&fHolding a shard will make you glow and be visible to all players!"));
         return true;
      }
   }

   public boolean endEvent() {
      if (!this.active) {
         return false;
      } else {
         this.active = false;
         World w = this.worldName == null ? null : Bukkit.getWorld(this.worldName);
         if (w != null) {
            this.removeShards(w);
            if (this.cfgB("remove-platform-on-end", true)) {
               this.removePlatform(w);
            }
         }

         this.nextStrike.clear();
         this.launchedAt.clear();
         this.save();
         broadcast(Text.parse("&x&B&0&6&7&3&6&lThe Chestplate Shard Event has ended!"));
         return true;
      }
   }

   private static void broadcast(Component c) {
      Bukkit.getServer().sendMessage(c);
   }

   private void buildPlatform(World w) {
      int r = this.platformRadius;
      int depth = this.platformDepth;
      Random pr = new Random((long)this.px * 73856093L ^ (long)this.pz * 19349663L);

      for(int dx = -r; dx <= r; ++dx) {
         for(int dz = -r; dz <= r; ++dz) {
            double d = Math.sqrt((double)(dx * dx + dz * dz));
            if (!(d > (double)r + 0.4)) {
               int x = this.px + dx;
               int z = this.pz + dz;
               Material top;
               if (d <= (double)r * 0.3) {
                  top = Material.GRASS_BLOCK;
               } else if (d <= (double)r * 0.65) {
                  top = pr.nextInt(3) == 0 ? Material.COARSE_DIRT : Material.DIRT;
               } else if (pr.nextInt(7) == 0) {
                  top = Material.GRASS_BLOCK;
               } else {
                  top = pr.nextInt(5) == 0 ? Material.ANDESITE : Material.STONE;
               }

               w.getBlockAt(x, this.py, z).setType(top, false);
               w.getBlockAt(x, this.py - 1, z).setType(d > (double)r * 0.6 ? Material.STONE : Material.DIRT, false);

               for(int k = 2; k <= depth; ++k) {
                  double reach = (double)r * ((double)1.0F - (double)(k - 1) / (double)depth) + (pr.nextDouble() - (double)0.5F) * 1.2;
                  if (d > reach) {
                     break;
                  }

                  w.getBlockAt(x, this.py - k, z).setType(pr.nextInt(4) == 0 ? Material.COARSE_DIRT : Material.DIRT, false);
               }
            }
         }
      }

   }

   private void removePlatform(World w) {
      int r = this.platformRadius + 1;

      for(int dx = -r; dx <= r; ++dx) {
         for(int dz = -r; dz <= r; ++dz) {
            for(int y = this.py; y >= this.py - this.platformDepth - 1; --y) {
               Block b = w.getBlockAt(this.px + dx, y, this.pz + dz);
               if (PLATFORM_BLOCKS.contains(b.getType())) {
                  b.setType(Material.AIR, false);
               }
            }
         }
      }

   }

   private ItemStack shardItem() {
      ItemStack it = this.plugin.recipes().ingredient("lightning_in_a_bottle", 1);
      if (it == null) {
         this.plugin.getLogger().warning("Copper chestplate event: ingredient 'lightning_in_a_bottle' is missing from recipes.yml.");
         it = new ItemStack(Material.FLINT);
      }

      return it;
   }

   private Location shardLocation(World w) {
      return new Location(w, (double)this.px + (double)0.5F, (double)this.py + 1.6, (double)this.pz + (double)0.5F);
   }

   private void spawnShard(World w) {
      Location loc = this.shardLocation(w);
      if (this.shardDisplay == null || !this.shardDisplay.isValid()) {
         ItemStack item = this.shardItem();
         this.shardDisplay = (ItemDisplay)w.spawn(loc, ItemDisplay.class, (d) -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.0F, 1.0F, 1.0F), new AxisAngle4f()));
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(1.5F);
            d.setGlowing(true);
            d.setGlowColorOverride(Color.fromRGB(176, 103, 54));
            d.setPersistent(false);
            d.addScoreboardTag("altarsmp_chestplate_shard");
         });
      }

      if (this.shardLabel == null || !this.shardLabel.isValid()) {
         this.shardLabel = (TextDisplay)w.spawn(loc.clone().add((double)0.0F, 0.7, (double)0.0F), TextDisplay.class, (t) -> {
            t.text(Text.parse("&x&B&0&6&7&3&6&lChestplate Shard"));
            t.setBillboard(Billboard.CENTER);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setViewRange(1.5F);
            t.setPersistent(false);
            t.addScoreboardTag("altarsmp_chestplate_shard");
         });
      }

      if (this.shardHitbox == null || !this.shardHitbox.isValid()) {
         this.shardHitbox = (Interaction)w.spawn(loc.clone().subtract((double)0.0F, 0.45, (double)0.0F), Interaction.class, (i) -> {
            i.setInteractionWidth(0.9F);
            i.setInteractionHeight(0.9F);
            i.setResponsive(true);
            i.setPersistent(false);
            i.addScoreboardTag("altarsmp_chestplate_shard");
         });
      }

   }

   private void removeShards(World w) {
      if (this.shardDisplay != null) {
         this.shardDisplay.remove();
      }

      if (this.shardLabel != null) {
         this.shardLabel.remove();
      }

      if (this.shardHitbox != null) {
         this.shardHitbox.remove();
      }

      this.shardDisplay = null;
      this.shardLabel = null;
      this.shardHitbox = null;
      if (w.isChunkLoaded(this.px >> 4, this.pz >> 4)) {
         for(Entity e : w.getNearbyEntities(this.shardLocation(w), (double)8.0F, (double)8.0F, (double)8.0F)) {
            if (e.getScoreboardTags().contains("altarsmp_chestplate_shard") || this.isLegacyShardItem(e)) {
               e.remove();
            }
         }

      }
   }

   private boolean isLegacyShardItem(Entity e) {
      boolean var10000;
      if (e instanceof Item it) {
         if (it.getPersistentDataContainer().has(this.shardKey, PersistentDataType.BYTE)) {
            var10000 = true;
            return var10000;
         }
      }

      var10000 = false;
      return var10000;
   }

   private void ensureShards(World w) {
      if (this.shardsLeft > 0 && w.isChunkLoaded(this.px >> 4, this.pz >> 4)) {
         Chunk chunk = w.getChunkAt(this.px >> 4, this.pz >> 4);
         if (chunk.isEntitiesLoaded()) {
            for(Entity e : w.getNearbyEntities(this.shardLocation(w), (double)4.0F, (double)4.0F, (double)4.0F)) {
               if (this.isLegacyShardItem(e)) {
                  e.remove();
               }
            }

            this.spawnShard(w);
         }
      }
   }

   private void pickUp(Player p) {
      if (this.active && this.shardsLeft > 0) {
         if (p.getGameMode() != GameMode.SPECTATOR && !p.isDead()) {
            ItemStack inHand = p.getInventory().getItemInMainHand();
            if (inHand == null || inHand.getType().isAir()) {
               if (p.getInventory().firstEmpty() != -1) {
                  this.shardsLeft = Math.max(0, this.shardsLeft - 1);
                  p.getInventory().addItem(new ItemStack[]{this.shardItem()});
                  World w = p.getWorld();
                  if (this.shardsLeft <= 0) {
                     this.removeShards(w);
                  }

                  this.nextStrike.clear();
                  this.save();
                  p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0F, 0.8F);
                  broadcast(Text.parse("&x&B&0&6&7&3&6&lALERT!&f " + p.getName() + " has retrieved a Chestplate Shard!"));
                  if (this.shardsLeft > 0) {
                     broadcast(Text.parse("&7(" + this.shardsLeft + " remaining)"));
                  } else {
                     broadcast(Text.parse("&fThe weather has calmed down near that shard's location."));
                  }

                  Logger var10000 = this.plugin.getLogger();
                  String var10001 = p.getName();
                  var10000.info("Copper chestplate event: " + var10001 + " retrieved a shard (" + this.shardsLeft + " left).");
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (this.active && this.shardHitbox != null && e.getEntity().getUniqueId().equals(this.shardHitbox.getUniqueId())) {
         e.setCancelled(true);
         Entity var3 = e.getDamager();
         if (var3 instanceof Player) {
            Player p = (Player)var3;
            this.pickUp(p);
         }

      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onAttack(PrePlayerAttackEntityEvent e) {
      if (this.active && this.shardHitbox != null && e.getAttacked().getUniqueId().equals(this.shardHitbox.getUniqueId())) {
         e.setCancelled(true);
         this.pickUp(e.getPlayer());
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onClick(PlayerInteractEvent e) {
      if (this.active && this.shardsLeft > 0 && this.shardHitbox != null && this.shardHitbox.isValid()) {
         if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            Player p = e.getPlayer();
            if (p.getWorld() == this.shardHitbox.getWorld()) {
               Location eye = p.getEyeLocation();
               Vector dir = eye.getDirection();
               RayTraceResult hit = this.shardHitbox.getBoundingBox().rayTrace(eye.toVector(), dir, (double)4.5F);
               if (hit != null) {
                  double dist = eye.toVector().distance(hit.getHitPosition());
                  if (p.getWorld().rayTraceBlocks(eye, dir, dist, FluidCollisionMode.NEVER, true) == null) {
                     this.pickUp(p);
                  }
               }
            }
         }
      }
   }

   private boolean holdsShard(Player p) {
      ItemStack ref = this.plugin.recipes().ingredient("lightning_in_a_bottle", 1);
      if (ref == null) {
         return false;
      } else {
         for(ItemStack s : p.getInventory().getContents()) {
            if (s != null && !s.getType().isAir() && ItemUtil.matches(ref, s)) {
               return true;
            }
         }

         return false;
      }
   }

   private double distanceToPlatform(Player p) {
      Location l = p.getLocation();
      double dx = l.getX() - ((double)this.px + (double)0.5F);
      double dy = l.getY() - (double)this.py;
      double dz = l.getZ() - ((double)this.pz + (double)0.5F);
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private boolean onPlatform(Player p) {
      Location l = p.getLocation();
      double dx = l.getX() - ((double)this.px + (double)0.5F);
      double dz = l.getZ() - ((double)this.pz + (double)0.5F);
      return Math.sqrt(dx * dx + dz * dz) <= (double)this.platformRadius + (double)1.0F && l.getY() >= (double)(this.py - 1) && l.getY() <= (double)(this.py + 12);
   }

   private long intervalMillis(Player p) {
      double near = Math.max((double)0.5F, this.cfgD("min-interval-seconds", (double)3.0F));
      if (this.onPlatform(p)) {
         return (long)(near * (double)1000.0F);
      } else {
         double far = Math.max(near, this.cfgD("max-interval-seconds", (double)15.0F));
         double range = Math.max((double)(this.platformRadius + 1), this.cfgD("strike-range", (double)60.0F));
         double t = Math.max((double)0.0F, Math.min((double)1.0F, (this.distanceToPlatform(p) - (double)this.platformRadius) / (range - (double)this.platformRadius)));
         double secs = (near + (far - near) * t) * (0.8 + this.rnd.nextDouble() * 0.4);
         return (long)(secs * (double)1000.0F);
      }
   }

   private void tick() {
      if (this.active && this.worldName != null) {
         World w = Bukkit.getWorld(this.worldName);
         if (w != null) {
            ++this.tickCount;
            long now = System.currentTimeMillis();
            boolean storm = this.shardsLeft > 0;
            double range = this.cfgD("strike-range", (double)60.0F);

            for(Player p : w.getPlayers()) {
               if (!p.isDead()) {
                  if (this.tickCount % 2L == 0L && this.holdsShard(p)) {
                     p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false, false));
                  }

                  if (storm) {
                     GameMode gm = p.getGameMode();
                     if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE) {
                        this.nextStrike.remove(p.getUniqueId());
                     } else if (this.distanceToPlatform(p) > range) {
                        this.nextStrike.remove(p.getUniqueId());
                     } else {
                        Long due = (Long)this.nextStrike.get(p.getUniqueId());
                        if (due == null) {
                           this.nextStrike.put(p.getUniqueId(), now + (long)((double)this.intervalMillis(p) * (0.3 + this.rnd.nextDouble() * 0.4)));
                        } else if (now >= due) {
                           this.strike(p);
                           this.nextStrike.put(p.getUniqueId(), now + this.intervalMillis(p));
                        }
                     }
                  }
               }
            }

            this.nextStrike.keySet().removeIf((u) -> Bukkit.getPlayer(u) == null);
            if (this.tickCount % 20L == 0L) {
               this.ensureShards(w);
            }

         }
      }
   }

   private void strike(Player p) {
      World w = p.getWorld();
      Location loc = p.getLocation();
      w.strikeLightningEffect(loc);
      w.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 5.0F, 1.0F);
      w.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.MASTER, 2.0F, 1.0F);
      double dmg = this.cfgD("strike-damage", (double)2.0F);
      if (dmg > (double)0.0F) {
         p.damage(dmg);
      }

      if (!p.isDead()) {
         double spread = this.cfgD("launch-horizontal", 0.15);
         p.setVelocity(new Vector((this.rnd.nextDouble() - (double)0.5F) * (double)2.0F * spread, this.cfgD("launch-power", 2.4), (this.rnd.nextDouble() - (double)0.5F) * (double)2.0F * spread));
         this.launchedAt.put(p.getUniqueId(), System.currentTimeMillis());
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onFall(EntityDamageEvent e) {
      if (e.getCause() == DamageCause.FALL) {
         Entity var3 = e.getEntity();
         if (var3 instanceof Player) {
            Player p = (Player)var3;
            double secs = this.cfgD("fall-protection-seconds", (double)0.0F);
            if (secs <= (double)0.0F) {
               return;
            }

            Long at = (Long)this.launchedAt.get(p.getUniqueId());
            if (at != null && (double)(System.currentTimeMillis() - at) <= secs * (double)1000.0F) {
               e.setCancelled(true);
            }

            return;
         }
      }

   }

   static {
      PLATFORM_BLOCKS = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT, Material.STONE, Material.COBBLESTONE, Material.ANDESITE);
   }
}
