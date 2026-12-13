package net.altarsmp.legendaries.trial;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public final class LeggingsTrial implements Listener {
   private static final String ORANGE = "&x&B&0&6&7&3&6";
   private static final String TAG = "altarsmp_leggings_core";
   private static final String CFG = "coppertrial.leggings.";
   private static final Set<String> CONFIGURABLE = Set.of("duration-minutes", "location-interval-seconds");
   private final AltarSMP plugin;
   private final File stateFile;
   private final NamespacedKey coreKey;
   private boolean active;
   private long endMillis;
   private long durationMillis;
   private final Map<UUID, Long> hold = new LinkedHashMap();
   private final Set<UUID> pendingPrize = new HashSet();
   private Location groundLoc;
   private Location origin;
   private YamlConfiguration pendingState;
   private UUID holder;
   private ItemDisplay groundDisplay;
   private Interaction groundHitbox;
   private ItemDisplay orbit;
   private long lastTickMillis;
   private long nextLocationMillis;
   private long tickCount;
   private BossBar bar;
   private Scoreboard board;
   private final Map<UUID, Scoreboard> previousBoards = new HashMap();
   private BukkitTask task;

   public LeggingsTrial(AltarSMP plugin) {
      this.plugin = plugin;
      this.stateFile = new File(plugin.getDataFolder(), "leggings-state.yml");
      this.coreKey = new NamespacedKey(plugin, "leggings_core");
   }

   private double cfgD(String key, double def) {
      return def;
   }

   private int cfgI(String key, int def) {
      return CONFIGURABLE.contains(key) ? this.plugin.getConfig().getInt("coppertrial.leggings." + key, def) : def;
   }

   private String cfgS(String key, String def) {
      return def;
   }

   private boolean cfgB(String key, boolean def) {
      return def;
   }

   private ItemStack coreItem() {
      ItemStack it = this.plugin.recipes().ingredient(this.cfgS("core-ingredient", "enhanced_heavy_core"), 1);
      if (it == null) {
         it = new ItemStack(Material.HEAVY_CORE);
      }

      it.editMeta((m) -> m.lore(List.of(Text.parse("&fA copper core radiating with gravitational energy."), Component.empty(), Text.parse("&fHold the longest to claim the Copper Leggings!"))));
      return it;
   }

   private boolean isCoreItem(ItemStack s) {
      return s != null && !s.getType().isAir() && s.hasItemMeta() ? s.getItemMeta().getPersistentDataContainer().has(this.coreKey, PersistentDataType.BYTE) : false;
   }

   private boolean hasCoreItem(Player p) {
      for(ItemStack s : p.getInventory().getContents()) {
         if (this.isCoreItem(s)) {
            return true;
         }
      }

      return this.isCoreItem(p.getItemOnCursor());
   }

   private void giveCoreItem(Player p) {
      this.removeCoreItems(p);
      ItemStack core = this.coreItem();
      core.editMeta((m) -> m.getPersistentDataContainer().set(this.coreKey, PersistentDataType.BYTE, (byte)1));
      PlayerInventory inv = p.getInventory();
      if (inv.firstEmpty() != -1) {
         inv.addItem(new ItemStack[]{core});
      } else {
         ItemStack old = inv.getItemInMainHand();
         inv.setItemInMainHand(core);
         if (old != null && !old.getType().isAir()) {
            p.getWorld().dropItemNaturally(p.getLocation(), old);
         }
      }

   }

   private void removeCoreItems(Player p) {
      PlayerInventory inv = p.getInventory();
      ItemStack[] all = inv.getContents();

      for(int i = 0; i < all.length; ++i) {
         if (this.isCoreItem(all[i])) {
            inv.setItem(i, (ItemStack)null);
         }
      }

      if (this.isCoreItem(p.getItemOnCursor())) {
         p.setItemOnCursor((ItemStack)null);
      }

   }

   public void load() {
      this.hold.clear();
      this.pendingPrize.clear();
      this.active = false;
      this.groundLoc = null;
      this.origin = null;
      this.pendingState = null;
      if (this.stateFile.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.stateFile);
         this.active = y.getBoolean("active", false);
         this.endMillis = y.getLong("end-millis", 0L);
         this.durationMillis = y.getLong("duration-millis", 0L);
         ConfigurationSection sec = y.getConfigurationSection("hold");
         if (sec != null) {
            for(String u : sec.getKeys(false)) {
               try {
                  this.hold.put(UUID.fromString(u), sec.getLong(u));
               } catch (IllegalArgumentException var7) {
               }
            }
         }

         for(String u : y.getStringList("pending-prize")) {
            try {
               this.pendingPrize.add(UUID.fromString(u));
            } catch (IllegalArgumentException var6) {
            }
         }

         this.pendingState = y;
      }
   }

   private static Location readLoc(YamlConfiguration y, String path) {
      if (!y.isSet(path + ".world")) {
         return null;
      } else {
         World w = Bukkit.getWorld(y.getString(path + ".world", ""));
         return w == null ? null : new Location(w, y.getDouble(path + ".x"), y.getDouble(path + ".y"), y.getDouble(path + ".z"));
      }
   }

   private static void writeLoc(YamlConfiguration y, String path, Location l) {
      if (l != null && l.getWorld() != null) {
         y.set(path + ".world", l.getWorld().getName());
         y.set(path + ".x", l.getX());
         y.set(path + ".y", l.getY());
         y.set(path + ".z", l.getZ());
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      y.set("active", this.active);
      y.set("end-millis", this.endMillis);
      y.set("duration-millis", this.durationMillis);

      for(Map.Entry<UUID, Long> e : this.hold.entrySet()) {
         y.set("hold." + String.valueOf(e.getKey()), e.getValue());
      }

      y.set("pending-prize", this.pendingPrize.stream().map(UUID::toString).toList());
      Location core = this.groundLoc;
      if (core == null && this.holder != null) {
         Player h = Bukkit.getPlayer(this.holder);
         if (h != null) {
            core = this.coreSpot(h.getLocation());
         }
      }

      writeLoc(y, "core", core);
      writeLoc(y, "origin", this.origin);

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.stateFile);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("Could not save leggings-state.yml: " + ex.getMessage());
      }

   }

   public void start() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 1L, 1L);
      if (this.active) {
         this.lastTickMillis = System.currentTimeMillis();
         this.nextLocationMillis = this.lastTickMillis + this.intervalMillis();
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (this.active) {
               if (this.pendingState != null) {
                  this.groundLoc = readLoc(this.pendingState, "core");
                  this.origin = readLoc(this.pendingState, "origin");
                  this.pendingState = null;
               }

               if (this.groundLoc == null) {
                  this.groundLoc = this.origin;
               }

               if (this.groundLoc != null) {
                  this.placeGround(this.groundLoc);
               }

               this.showToEveryone();
            }
         });
      }

   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = null;
      if (this.active) {
         this.save();
      }

      this.removeOrbit();
      this.removeGround();
      this.releaseTicket();
      Player h = this.holder == null ? null : Bukkit.getPlayer(this.holder);
      if (h != null) {
         h.removePotionEffect(PotionEffectType.GLOWING);
         this.removeCoreItems(h);
      }

      this.holder = null;
      this.hideFromEveryone();
   }

   public boolean isActive() {
      return this.active;
   }

   private long intervalMillis() {
      return (long)Math.max(1, this.cfgI("location-interval-seconds", 30)) * 1000L;
   }

   public boolean startEvent(Location at) {
      if (this.active) {
         return false;
      } else {
         long minutes = (long)Math.max(1, this.cfgI("duration-minutes", 30));
         this.durationMillis = minutes * 60000L;
         this.endMillis = System.currentTimeMillis() + this.durationMillis;
         this.lastTickMillis = System.currentTimeMillis();
         this.nextLocationMillis = this.lastTickMillis + this.intervalMillis();
         this.tickCount = 0L;
         this.hold.clear();
         this.holder = null;
         this.active = true;
         World w = at.getWorld();
         Location center = new Location(w, (double)at.getBlockX() + (double)0.5F, (double)at.getBlockY() + this.cfgD("spawn-height", (double)2.0F), (double)at.getBlockZ() + (double)0.5F);
         this.origin = center.clone();
         this.placeGround(center);
         this.save();
         Bukkit.getServer().sendMessage(Text.parse("&fA &x&B&0&6&7&3&6&lCopper Infused Heavy Core&f has spawned!"));
         Server var10000 = Bukkit.getServer();
         int var10001 = at.getBlockX();
         var10000.sendMessage(Text.parse("&fLocation: &x&B&0&6&7&3&6&lX: " + var10001 + " Y: " + at.getBlockY() + " Z: " + at.getBlockZ()));
         Bukkit.getServer().sendMessage(Text.parse("&fPunch players to steal the core! Whoever holds it longest receives the &x&B&0&6&7&3&6&lCopper Leggings&f!"));

         for(Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.BLOCK_TRIAL_SPAWNER_OMINOUS_ACTIVATE, SoundCategory.MASTER, 1.0F, 1.0F);
         }

         this.showToEveryone();
         return true;
      }
   }

   public boolean endEvent() {
      return this.finish(true);
   }

   public boolean cancelEvent() {
      return this.finish(false);
   }

   private boolean finish(boolean award) {
      if (!this.active) {
         return false;
      } else {
         this.active = false;
         List<UUID> ranking = this.ranking();
         Player h = this.holder == null ? null : Bukkit.getPlayer(this.holder);
         if (h != null) {
            h.removePotionEffect(PotionEffectType.GLOWING);
            this.removeCoreItems(h);
         }

         this.holder = null;
         this.removeOrbit();
         this.removeGround();
         this.releaseTicket();
         this.groundLoc = null;
         this.hideFromEveryone();
         if (!award) {
            Bukkit.getServer().sendMessage(Text.parse("&x&B&0&6&7&3&6&lThe Copper Core Event has been cancelled!"));
            Bukkit.getServer().sendMessage(Text.parse("&fThere is no winner."));
         } else if (ranking.isEmpty()) {
            Bukkit.getServer().sendMessage(Text.parse("&fNobody held the core, so nobody wins the &x&B&0&6&7&3&6&lCopper Leggings&f."));
         } else {
            UUID win = (UUID)ranking.get(0);
            long secs = this.seconds(win);
            Server var10000 = Bukkit.getServer();
            String var10001 = this.name(win);
            var10000.sendMessage(Text.parse("&x&B&0&6&7&3&6&l" + var10001 + "&f has won the event!"));
            var10000 = Bukkit.getServer();
            Object[] var10002 = new Object[]{secs / 60L, secs % 60L};
            var10000.sendMessage(Text.parse("&fTotal holding time: &x&B&0&6&7&3&6&l" + String.format("%d:%02d", var10002)));
            this.givePrize(win);
         }

         this.hold.clear();
         this.origin = null;
         this.save();
         return true;
      }
   }

   private void givePrize(UUID u) {
      Player p = Bukkit.getPlayer(u);
      if (p == null) {
         this.pendingPrize.add(u);
      } else {
         this.pendingPrize.remove(u);
         Weapon w = this.plugin.weapons().get(this.cfgS("prize", "copper_leggings"));
         if (w == null) {
            this.plugin.getLogger().warning("Leggings event: the prize weapon '" + this.cfgS("prize", "copper_leggings") + "' does not exist.");
         } else {
            ItemStack leggings = this.plugin.buildFor(p, w);

            for(ItemStack left : p.getInventory().addItem(new ItemStack[]{leggings}).values()) {
               p.getWorld().dropItemNaturally(p.getLocation(), left);
            }

            p.sendMessage(Text.parse("&x&B&0&6&7&3&6&lYou have received the Copper Leggings!"));
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 1.0F, 1.0F);
         }
      }
   }

   private long millis(UUID u) {
      return (Long)this.hold.getOrDefault(u, 0L);
   }

   private long seconds(UUID u) {
      return this.millis(u) / 1000L;
   }

   private List<UUID> ranking() {
      List<UUID> list = new ArrayList();

      for(Map.Entry<UUID, Long> e : this.hold.entrySet()) {
         if ((Long)e.getValue() >= 1000L) {
            list.add((UUID)e.getKey());
         }
      }

      list.sort((a, b) -> Long.compare(this.millis(b), this.millis(a)));
      return list;
   }

   private String name(UUID u) {
      Player p = Bukkit.getPlayer(u);
      if (p != null) {
         return p.getName();
      } else {
         OfflinePlayer o = Bukkit.getOfflinePlayer(u);
         return o.getName() == null ? "Unknown" : o.getName();
      }
   }

   private void tick() {
      if (this.active) {
         long now = System.currentTimeMillis();
         long remaining = this.endMillis - now;
         if (remaining <= 0L) {
            this.finish(true);
         } else {
            long dt = Math.max(0L, Math.min(now - this.lastTickMillis, 5000L));
            this.lastTickMillis = now;
            ++this.tickCount;
            Player h = this.holder == null ? null : Bukkit.getPlayer(this.holder);
            if (this.holder != null && h == null) {
               Location last = this.orbit != null && this.orbit.isValid() ? this.orbit.getLocation() : this.origin;
               this.dropCore(last, (Player)null);
            } else if (h != null) {
               this.hold.merge(this.holder, dt, Long::sum);
               if (this.orbit == null || !this.orbit.isValid()) {
                  this.spawnOrbit(h);
               }

               this.updateOrbit(h);
               if (this.tickCount % 10L == 0L) {
                  this.applyGlow(h);
               }

               if (this.tickCount % 20L == 0L && !this.hasCoreItem(h)) {
                  this.giveCoreItem(h);
               }

               if (now >= this.nextLocationMillis) {
                  this.nextLocationMillis = now + this.intervalMillis();
                  Location l = h.getLocation();
                  Server var10000 = Bukkit.getServer();
                  String var10001 = h.getName();
                  var10000.sendMessage(Text.parse("&x&B&0&6&7&3&6&l" + var10001 + "&f has the core in the " + worldName(l.getWorld()) + " at (" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ() + ")"));
               }
            } else if (this.groundLoc != null) {
               if (this.tickCount % 20L == 0L) {
                  this.ensureGroundEntities();
                  if (this.origin != null && this.groundLoc.getY() < (double)this.groundLoc.getWorld().getMinHeight()) {
                     this.placeGround(this.origin);
                  }
               }

               if (this.tickCount % 2L == 0L) {
                  Location c = this.groundLoc.clone();
                  Fx.spawnParticle((World)this.groundLoc.getWorld(), Particle.FLAME, c, 2, 0.2, 0.2, 0.2, 0.01);
               }
            }

            if (this.tickCount % 20L == 0L) {
               this.updateBar(remaining);
               this.updateSidebar();
            }

            if (this.tickCount % 200L == 0L) {
               this.save();
            }

         }
      }
   }

   private static String worldName(World w) {
      String var10000;
      switch (w.getEnvironment()) {
         case NORMAL -> var10000 = "Overworld";
         case NETHER -> var10000 = "Nether";
         case THE_END -> var10000 = "End";
         default -> var10000 = w.getName();
      }

      return var10000;
   }

   private ItemDisplay spawnDisplay(Location at, float scale) {
      ItemStack item = this.coreItem();
      return (ItemDisplay)at.getWorld().spawn(at, ItemDisplay.class, (d) -> {
         d.setItemStack(item);
         d.setItemDisplayTransform(ItemDisplayTransform.FIXED);
         d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f()));
         d.setBrightness(new Display.Brightness(15, 15));
         d.setTeleportDuration(1);
         d.setViewRange(1.5F);
         d.setPersistent(false);
         d.addScoreboardTag("altarsmp_leggings_core");
      });
   }

   private void placeGround(Location center) {
      this.removeGround();
      this.removeOrbit();
      this.releaseTicket();
      this.groundLoc = center.clone();
      this.groundLoc.getWorld().addPluginChunkTicket(this.groundLoc.getBlockX() >> 4, this.groundLoc.getBlockZ() >> 4, this.plugin);
      this.ensureGroundEntities();
   }

   private void ensureGroundEntities() {
      if (this.groundLoc != null) {
         World w = this.groundLoc.getWorld();
         if (w.isChunkLoaded(this.groundLoc.getBlockX() >> 4, this.groundLoc.getBlockZ() >> 4)) {
            if (this.groundDisplay == null || !this.groundDisplay.isValid()) {
               this.groundDisplay = this.spawnDisplay(this.groundLoc, (float)this.cfgD("ground-scale", (double)1.0F));
            }

            if (this.groundHitbox == null || !this.groundHitbox.isValid()) {
               this.groundHitbox = (Interaction)w.spawn(this.groundLoc.clone().subtract((double)0.0F, 0.45, (double)0.0F), Interaction.class, (i) -> {
                  i.setInteractionWidth(0.9F);
                  i.setInteractionHeight(0.9F);
                  i.setResponsive(true);
                  i.setPersistent(false);
                  i.addScoreboardTag("altarsmp_leggings_core");
               });
            }

         }
      }
   }

   private void removeGround() {
      if (this.groundDisplay != null) {
         this.groundDisplay.remove();
      }

      if (this.groundHitbox != null) {
         this.groundHitbox.remove();
      }

      this.groundDisplay = null;
      this.groundHitbox = null;
   }

   private void releaseTicket() {
      if (this.groundLoc != null && this.groundLoc.getWorld() != null) {
         this.groundLoc.getWorld().removePluginChunkTicket(this.groundLoc.getBlockX() >> 4, this.groundLoc.getBlockZ() >> 4, this.plugin);
      }

   }

   private void spawnOrbit(Player p) {
      this.removeOrbit();
      this.orbit = this.spawnDisplay(this.orbitLocation(p), (float)this.cfgD("orbit-scale", (double)0.5F));
   }

   private void removeOrbit() {
      if (this.orbit != null) {
         this.orbit.remove();
      }

      this.orbit = null;
   }

   private Location orbitLocation(Player p) {
      Location base = p.getLocation();
      double a = (double)this.tickCount * this.cfgD("orbit-speed", (double)0.25F);
      double r = this.cfgD("orbit-radius", 0.7);
      double height = (p.isSneaking() ? (double)1.5F : 1.8) + this.cfgD("orbit-height", 0.6);
      Location l = new Location(base.getWorld(), base.getX() + Math.cos(a) * r, base.getY() + height, base.getZ() + Math.sin(a) * r);
      l.setYaw((float)Math.toDegrees(a));
      return l;
   }

   private void updateOrbit(Player p) {
      Location l = this.orbitLocation(p);
      this.orbit.teleport(l);
      World w = l.getWorld();
      Fx.spawnParticle((World)w, Particle.FLAME, l, 2, 0.12, 0.12, 0.12, 0.01);
      Fx.spawnParticle((World)w, Particle.FLAME, p.getLocation().add((double)0.0F, 0.1, (double)0.0F), 1, (double)0.25F, 0.05, (double)0.25F, (double)0.0F);
   }

   private void applyGlow(Player p) {
      p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false, false));
   }

   private Location coreSpot(Location from) {
      World w = from.getWorld();
      RayTraceResult r = w.rayTraceBlocks(from.clone().add((double)0.0F, (double)0.5F, (double)0.0F), new Vector(0, -1, 0), (double)400.0F, FluidCollisionMode.ALWAYS, true);
      if (r == null) {
         return this.origin != null ? this.origin.clone() : from.clone();
      } else {
         return new Location(w, from.getX(), r.getHitPosition().getY() + this.cfgD("floor-offset", (double)0.5F), from.getZ());
      }
   }

   private void pickUp(Player p) {
      if (this.active && this.holder == null && this.groundLoc != null) {
         if (p.getGameMode() != GameMode.SPECTATOR && !p.isDead()) {
            this.removeGround();
            this.releaseTicket();
            this.groundLoc = null;
            this.holder = p.getUniqueId();
            this.lastTickMillis = System.currentTimeMillis();
            this.spawnOrbit(p);
            this.applyGlow(p);
            this.giveCoreItem(p);
            Bukkit.getServer().sendMessage(Text.parse("&x&B&0&6&7&3&6&lALERT!&f " + p.getName() + " has picked up the Copper Infused Heavy Core!"));
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0F, 0.8F);
            this.save();
         }
      }
   }

   private void steal(Player victim, Player thief) {
      if (this.active && this.holder != null && this.holder.equals(victim.getUniqueId())) {
         if (thief.getGameMode() != GameMode.SPECTATOR && !thief.isDead()) {
            victim.removePotionEffect(PotionEffectType.GLOWING);
            this.removeCoreItems(victim);
            this.holder = thief.getUniqueId();
            this.applyGlow(thief);
            this.giveCoreItem(thief);
            if (this.orbit == null || !this.orbit.isValid()) {
               this.spawnOrbit(thief);
            }

            victim.sendMessage(Text.parse("&c" + thief.getName() + " stole the core from you!"));
            thief.sendMessage(Text.parse("&aYou stole the core from " + victim.getName() + "!"));
            Server var10000 = Bukkit.getServer();
            String var10001 = thief.getName();
            var10000.sendMessage(Text.parse("&x&B&0&6&7&3&6&lALERT!&f " + var10001 + " has stolen the core from " + victim.getName() + "!"));
            thief.playSound(thief.getLocation(), Sound.ENTITY_BLAZE_HURT, SoundCategory.PLAYERS, 1.0F, 1.2F);
            victim.playSound(victim.getLocation(), Sound.ENTITY_BLAZE_HURT, SoundCategory.PLAYERS, 1.0F, 0.7F);
            this.save();
         }
      }
   }

   private void dropCore(Location at, Player announceFor) {
      if (this.holder != null) {
         Player h = Bukkit.getPlayer(this.holder);
         if (h != null) {
            h.removePotionEffect(PotionEffectType.GLOWING);
            this.removeCoreItems(h);
         }

         this.holder = null;
         this.removeOrbit();
         if (at == null) {
            at = this.origin;
         }

         if (at != null) {
            Location floor = this.coreSpot(at);
            this.placeGround(floor);
            if (announceFor != null && this.cfgB("announce-drop", true)) {
               Server var10000 = Bukkit.getServer();
               String var10001 = announceFor.getName();
               var10000.sendMessage(Text.parse("&x&B&0&6&7&3&6&lALERT!&f " + var10001 + " has dropped the Copper Infused Heavy Core at (" + floor.getBlockX() + ", " + floor.getBlockY() + ", " + floor.getBlockZ() + ")!"));
            }

            this.save();
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (this.active) {
         if (this.groundHitbox != null && e.getEntity().getUniqueId().equals(this.groundHitbox.getUniqueId())) {
            e.setCancelled(true);
            Entity var7 = e.getDamager();
            if (var7 instanceof Player) {
               Player p = (Player)var7;
               this.pickUp(p);
            }

         } else if (this.holder != null) {
            Entity var3 = e.getEntity();
            if (var3 instanceof Player) {
               Player victim = (Player)var3;
               if (victim.getUniqueId().equals(this.holder)) {
                  Entity var4 = e.getDamager();
                  if (var4 instanceof Player) {
                     Player thief = (Player)var4;
                     if (!thief.equals(victim)) {
                        this.steal(victim, thief);
                        return;
                     }
                  }

                  return;
               }
            }

         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onAttack(PrePlayerAttackEntityEvent e) {
      if (this.active && this.groundHitbox != null) {
         if (e.getAttacked().getUniqueId().equals(this.groundHitbox.getUniqueId())) {
            e.setCancelled(true);
            this.pickUp(e.getPlayer());
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onClick(PlayerInteractEvent e) {
      if (this.active && this.holder == null && this.groundHitbox != null && this.groundHitbox.isValid()) {
         if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            Player p = e.getPlayer();
            if (p.getWorld() == this.groundHitbox.getWorld()) {
               Location eye = p.getEyeLocation();
               Vector dir = eye.getDirection();
               RayTraceResult hit = this.groundHitbox.getBoundingBox().rayTrace(eye.toVector(), dir, (double)4.5F);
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

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDrop(PlayerDropItemEvent e) {
      if (this.isCoreItem(e.getItemDrop().getItemStack())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onInventoryClick(InventoryClickEvent e) {
      if (e.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
         boolean core = this.isCoreItem(e.getCurrentItem()) || this.isCoreItem(e.getCursor());
         if (!core && e.getClick() == ClickType.NUMBER_KEY) {
            HumanEntity var4 = e.getWhoClicked();
            if (var4 instanceof Player) {
               Player p = (Player)var4;
               core = this.isCoreItem(p.getInventory().getItem(e.getHotbarButton()));
            }
         }

         if (!core && e.getClick() == ClickType.SWAP_OFFHAND) {
            HumanEntity var6 = e.getWhoClicked();
            if (var6 instanceof Player) {
               Player p = (Player)var6;
               core = this.isCoreItem(p.getInventory().getItemInOffHand());
            }
         }

         if (core) {
            e.setCancelled(true);
         }

      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onInventoryDrag(InventoryDragEvent e) {
      if (e.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
         if (this.isCoreItem(e.getOldCursor())) {
            e.setCancelled(true);
         }

      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onInteractEntity(PlayerInteractEntityEvent e) {
      if (e.getRightClicked() instanceof ItemFrame || e.getRightClicked() instanceof ArmorStand) {
         if (this.isCoreItem(e.getPlayer().getInventory().getItem(e.getHand()))) {
            e.setCancelled(true);
         }

      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onQuit(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      if (this.active && this.holder != null && this.holder.equals(p.getUniqueId())) {
         this.dropCore(p.getLocation(), p);
      }

      Scoreboard prev = (Scoreboard)this.previousBoards.remove(p.getUniqueId());
      if (this.board != null && p.getScoreboard() == this.board) {
         p.setScoreboard(prev != null ? prev : Bukkit.getScoreboardManager().getMainScoreboard());
      }

   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent e) {
      Player p = e.getEntity();
      e.getDrops().removeIf(this::isCoreItem);
      if (this.active && this.holder != null && this.holder.equals(p.getUniqueId())) {
         this.dropCore(p.getLocation(), p);
      } else {
         this.removeCoreItems(p);
      }

   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline()) {
            if (!this.active || this.holder == null || !this.holder.equals(p.getUniqueId())) {
               this.removeCoreItems(p);
            }

            if (this.active) {
               this.showTo(p);
            }

            if (this.pendingPrize.contains(p.getUniqueId())) {
               this.givePrize(p.getUniqueId());
               this.save();
            }

         }
      }, 10L);
   }

   private void updateBar(long remaining) {
      if (this.bar != null) {
         long secs = (remaining + 999L) / 1000L;
         String time = String.format("%02d:%02d", secs / 60L, secs % 60L);
         this.bar.name(Text.parse("&x&B&0&6&7&3&6&l" + this.cfgS("bossbar-title", "Event Time Remaining: %time%").replace("%time%", time)));
         this.bar.progress((float)Math.max((double)0.0F, Math.min((double)1.0F, this.durationMillis <= 0L ? (double)1.0F : (double)remaining / (double)this.durationMillis)));
      }
   }

   private void updateSidebar() {
      if (this.board != null) {
         Objective obj = this.board.getObjective("leggings");
         if (obj != null) {
            int shown = Math.max(1, Math.min(15, this.cfgI("sidebar-entries", 10)));
            List<UUID> ranking = this.ranking();

            for(int i = 0; i < 15; ++i) {
               String key = "rank" + i;
               if (i < shown && i < ranking.size()) {
                  UUID u = (UUID)ranking.get(i);
                  Score line = obj.getScore(key);
                  line.setScore(shown + 1 - i);
                  line.customName(Text.parse("&x&B&0&6&7&3&6" + (i + 1) + ". &f" + this.name(u) + " - " + this.seconds(u) + "s"));
               } else {
                  this.board.resetScores(key);
               }
            }

         }
      }
   }

   private void showToEveryone() {
      if (this.active) {
         if (this.bar == null) {
            this.bar = BossBar.bossBar(Component.empty(), 1.0F, Color.PURPLE, Overlay.PROGRESS);
         }

         if (this.board == null) {
            this.board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = this.board.registerNewObjective("leggings", Criteria.DUMMY, Text.parse("&x&B&0&6&7&3&6&lTime Held"));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
         }

         this.updateBar(Math.max(0L, this.endMillis - System.currentTimeMillis()));
         this.updateSidebar();

         for(Player p : Bukkit.getOnlinePlayers()) {
            this.showTo(p);
         }

      }
   }

   private void showTo(Player p) {
      if (this.bar != null) {
         p.showBossBar(this.bar);
         if (this.board != null && p.getScoreboard() != this.board) {
            this.previousBoards.putIfAbsent(p.getUniqueId(), p.getScoreboard());
            p.setScoreboard(this.board);
         }

      }
   }

   private void hideFromEveryone() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         if (this.bar != null) {
            p.hideBossBar(this.bar);
         }

         Scoreboard prev = (Scoreboard)this.previousBoards.remove(p.getUniqueId());
         if (this.board != null && p.getScoreboard() == this.board) {
            p.setScoreboard(prev != null ? prev : Bukkit.getScoreboardManager().getMainScoreboard());
         }
      }

      this.previousBoards.clear();
      this.bar = null;
      this.board = null;
   }
}
