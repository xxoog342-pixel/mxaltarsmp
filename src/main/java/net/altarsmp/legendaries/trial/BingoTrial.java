package net.altarsmp.legendaries.trial;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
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
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public final class BingoTrial implements Listener {
   private static final String ORANGE = "&x&B&0&6&7&3&6";
   private static final String OBJ = "&x&B&0&6&7&3&6&l";
   private static final String CARD_NAME = "&x&B&0&6&7&3&6Bingo Card";
   private final AltarSMP plugin;
   private final File stateFile;
   private final NamespacedKey cardKey;
   private final List<BingoObjective> objectives = new ArrayList();
   private boolean active;
   private long endMillis;
   private long durationMillis;
   private final Map<UUID, Map<String, Long>> progress = new HashMap();
   private final Set<UUID> pendingPrize = new HashSet();
   private boolean progressHidden;
   private BossBar bar;
   private Scoreboard board;
   private final Map<UUID, Scoreboard> previousBoards = new HashMap();
   private BukkitTask task;

   public BingoTrial(AltarSMP plugin) {
      this.plugin = plugin;
      this.stateFile = new File(plugin.getDataFolder(), "bingo-state.yml");
      this.cardKey = new NamespacedKey(plugin, "bingo_card");
   }

   public void load() {
      this.objectives.clear();
      this.objectives.addAll(BingoObjectives.ALL);
      this.progress.clear();
      this.pendingPrize.clear();
      this.active = false;
      if (this.stateFile.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.stateFile);
         this.active = y.getBoolean("active", false);
         this.endMillis = y.getLong("end-millis", 0L);
         this.durationMillis = y.getLong("duration-millis", 0L);
         ConfigurationSection sec = y.getConfigurationSection("progress");
         if (sec != null) {
            for(String u : sec.getKeys(false)) {
               try {
                  Map<String, Long> done = new LinkedHashMap();
                  ConfigurationSection ps = sec.getConfigurationSection(u);
                  if (ps != null) {
                     for(String id : ps.getKeys(false)) {
                        done.put(id, ps.getLong(id));
                     }
                  }

                  this.progress.put(UUID.fromString(u), done);
               } catch (IllegalArgumentException var10) {
               }
            }
         }

         for(String u : y.getStringList("pending-prize")) {
            try {
               this.pendingPrize.add(UUID.fromString(u));
            } catch (IllegalArgumentException var9) {
            }
         }
      }

   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      y.set("active", this.active);
      y.set("end-millis", this.endMillis);
      y.set("duration-millis", this.durationMillis);

      for(Map.Entry<UUID, Map<String, Long>> e : this.progress.entrySet()) {
         for(Map.Entry<String, Long> d : ((Map)e.getValue()).entrySet()) {
            y.set("progress." + String.valueOf(e.getKey()) + "." + (String)d.getKey(), d.getValue());
         }
      }

      y.set("pending-prize", this.pendingPrize.stream().map(UUID::toString).toList());

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.stateFile);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("Could not save bingo-state.yml: " + ex.getMessage());
      }

   }

   public void start() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
      if (this.active) {
         this.progressHidden = this.shouldHide(this.endMillis - System.currentTimeMillis());
         Bukkit.getScheduler().runTask(this.plugin, this::showToEveryone);
      }

   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = null;
      this.hideFromEveryone();
   }

   public boolean isActive() {
      return this.active;
   }

   public int total() {
      return this.objectives.size();
   }

   private int count(UUID u) {
      Map<String, Long> m = (Map)this.progress.get(u);
      return m == null ? 0 : m.size();
   }

   public boolean startEvent() {
      if (this.active) {
         return false;
      } else {
         long minutes = 60L;
         this.durationMillis = minutes * 60000L;
         this.endMillis = System.currentTimeMillis() + this.durationMillis;
         this.progress.clear();
         this.active = true;
         this.progressHidden = false;
         this.save();
         Bukkit.getServer().sendMessage(Text.parse("&fA &x&B&0&6&7&3&6&lBingo Event&f has started!"));
         Bukkit.getServer().sendMessage(Text.parse("&fComplete objectives to fill your bingo card and win the &x&B&0&6&7&3&6&lCopper Boots&f!"));
         Bukkit.getServer().sendMessage(Text.parse("&fRight-click your bingo card or use /bingo to view your progress!"));

         for(Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.MASTER, 0.4F, 1.4F);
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
         this.progressHidden = false;
         List<UUID> ranking = this.ranking();
         this.hideFromEveryone();
         this.removeAllCards();
         if (!award) {
            Bukkit.getServer().sendMessage(Text.parse("&x&B&0&6&7&3&6&lThe Bingo Event has been cancelled!"));
            Bukkit.getServer().sendMessage(Text.parse("&fThere is no winner."));
         } else {
            Bukkit.getServer().sendMessage(Text.parse("     &x&B&0&6&7&3&6&lBINGO EVENT RESULTS"));
            String[] places = new String[]{"1st", "2nd", "3rd"};

            for(int i = 0; i < Math.min(3, ranking.size()); ++i) {
               UUID u = (UUID)ranking.get(i);
               Bukkit.getServer().sendMessage(Text.parse("&x&B&0&6&7&3&6&l" + places[i] + " Place:&f " + this.name(u) + " - " + this.count(u) + "/" + this.total() + " objectives"));
            }

            if (!ranking.isEmpty() && this.count((UUID)ranking.get(0)) != 0) {
               UUID win = (UUID)ranking.get(0);
               Server var10000 = Bukkit.getServer();
               String var10001 = this.name(win);
               var10000.sendMessage(Text.parse("&x&B&0&6&7&3&6&l" + var10001 + "&f has won the Copper Boots!"));
               this.givePrize(win);
            } else {
               Bukkit.getServer().sendMessage(Text.parse("&fNobody completed an objective, so nobody wins the &x&B&0&6&7&3&6&lCopper Boots&f."));
            }
         }

         this.progress.clear();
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
         Weapon w = this.plugin.weapons().get("copper_boots");
         if (w == null) {
            this.plugin.getLogger().warning("Bingo: the prize weapon 'copper_boots' does not exist.");
         } else {
            ItemStack boots = this.plugin.buildFor(p, w);

            for(ItemStack left : p.getInventory().addItem(new ItemStack[]{boots}).values()) {
               p.getWorld().dropItemNaturally(p.getLocation(), left);
            }

            p.sendMessage(Text.parse("&x&B&0&6&7&3&6&lYou have received the Copper Boots!"));
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 1.0F, 1.0F);
         }
      }
   }

   private List<UUID> ranking() {
      Set<UUID> all = new HashSet(this.progress.keySet());

      for(Player p : Bukkit.getOnlinePlayers()) {
         all.add(p.getUniqueId());
      }

      List<UUID> list = new ArrayList(all);
      list.sort(Comparator.comparingInt(this::count).reversed().thenComparingLong(this::lastTime).thenComparing(this::name, String.CASE_INSENSITIVE_ORDER));
      return list;
   }

   private long lastTime(UUID u) {
      Map<String, Long> m = (Map)this.progress.get(u);
      return m != null && !m.isEmpty() ? m.values().stream().mapToLong(Long::longValue).max().orElse(Long.MAX_VALUE) : Long.MAX_VALUE;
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
         long remaining = this.endMillis - System.currentTimeMillis();
         if (remaining <= 0L) {
            this.finish(true);
         } else {
            if (!this.progressHidden && this.shouldHide(remaining)) {
               this.progressHidden = true;
               Bukkit.getServer().sendMessage(Text.parse("&x&B&0&6&7&3&6&lPlayer progress is now hidden until the event ends!"));
               this.hideScoreboard();
            }

            this.updateBar(remaining);
            this.updateSidebar();
            this.scanObtain();
         }
      }
   }

   private boolean shouldHide(long remaining) {
      long threshold = 900000L;
      return threshold > 0L && this.durationMillis > threshold && remaining <= threshold;
   }

   private void hideScoreboard() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         Scoreboard prev = (Scoreboard)this.previousBoards.remove(p.getUniqueId());
         if (this.board != null && p.getScoreboard() == this.board) {
            p.setScoreboard(prev != null ? prev : Bukkit.getScoreboardManager().getMainScoreboard());
         }
      }

      this.board = null;
   }

   private void updateBar(long remaining) {
      if (this.bar != null) {
         long secs = (remaining + 999L) / 1000L;
         BossBar var10000 = this.bar;
         Object[] var10002 = new Object[]{secs / 60L, secs % 60L};
         var10000.name(Text.parse("&x&B&0&6&7&3&6&lBingo Time Remaining: " + String.format("%02d:%02d", var10002)));
         this.bar.progress((float)Math.max((double)0.0F, Math.min((double)1.0F, this.durationMillis <= 0L ? (double)1.0F : (double)remaining / (double)this.durationMillis)));
      }
   }

   private void updateSidebar() {
      if (this.board != null) {
         Objective obj = this.board.getObjective("bingo");
         if (obj != null) {
            for(String e : new ArrayList(this.board.getEntries())) {
               this.board.resetScores(e);
            }

            List<UUID> ranking = this.ranking();
            int shown = 10;

            for(int i = 0; i < ranking.size() && i < shown; ++i) {
               UUID u = (UUID)ranking.get(i);
               String line = i + 1 + ". " + this.name(u) + " - " + this.count(u) + "/" + this.total();
               obj.getScore(line).setScore(16 - i);
            }

         }
      }
   }

   private void scanObtain() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         Map<String, Long> done = (Map)this.progress.get(p.getUniqueId());

         for(BingoObjective o : this.objectives) {
            if (o.type().equals("obtain") && (done == null || !done.containsKey(o.id()))) {
               Material m = Material.matchMaterial(o.target());
               if (m != null && p.getInventory().containsAtLeast(new ItemStack(m), o.amount())) {
                  this.complete(p, o);
                  Map<String, Long> after = (Map)this.progress.get(p.getUniqueId());
                  if (after != null && after.containsKey(o.id())) {
                     p.getInventory().removeItem(new ItemStack[]{new ItemStack(m, o.amount())});
                  }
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

         if (this.board == null && !this.progressHidden) {
            this.board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = this.board.registerNewObjective("bingo", Criteria.DUMMY, Text.parse("&x&B&0&6&7&3&6&lBingo Progress"));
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

         this.giveCard(p);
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

   private ItemStack createCard() {
      ItemStack item = new ItemStack(BingoObjectives.CARD_MATERIAL);
      item.editMeta((meta) -> {
         meta.displayName(Text.parse("&x&B&0&6&7&3&6Bingo Card"));
         meta.lore(List.of(Text.parse("&fRIGHT CLICK To view your Bingo Card!").decoration(TextDecoration.ITALIC, false)));
         NamespacedKey style = NamespacedKey.fromString("altarsmp:copper/copper");
         if (style != null) {
            meta.setTooltipStyle(style);
         }

         meta.setMaxStackSize(1);
         meta.setEnchantmentGlintOverride(true);
         meta.getPersistentDataContainer().set(this.cardKey, PersistentDataType.BYTE, (byte)1);
      });
      return item;
   }

   private boolean isCard(ItemStack item) {
      return item != null && !item.getType().isAir() && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(this.cardKey, PersistentDataType.BYTE);
   }

   private boolean hasCard(Player p) {
      for(ItemStack s : p.getInventory().getContents()) {
         if (this.isCard(s)) {
            return true;
         }
      }

      return this.isCard(p.getItemOnCursor());
   }

   private void giveCard(Player p) {
      if (!this.hasCard(p)) {
         for(ItemStack left : p.getInventory().addItem(new ItemStack[]{this.createCard()}).values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), left);
         }

      }
   }

   private void removeAllCards() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         ItemStack[] c = p.getInventory().getContents();

         for(int i = 0; i < c.length; ++i) {
            if (this.isCard(c[i])) {
               p.getInventory().setItem(i, (ItemStack)null);
            }
         }

         if (this.isCard(p.getItemOnCursor())) {
            p.setItemOnCursor((ItemStack)null);
         }
      }

   }

   private void complete(Player p, BingoObjective o) {
      if (this.active) {
         Map<String, Long> done = (Map)this.progress.computeIfAbsent(p.getUniqueId(), (k) -> new LinkedHashMap());
         if (!done.containsKey(o.id())) {
            done.put(o.id(), System.currentTimeMillis());
            this.save();
            int n = done.size();
            int total = this.total();
            Component self = Text.parse("&x&B&0&6&7&3&6&lObjective Complete! &x&B&0&6&7&3&6&l" + o.name() + "&r &7(" + n + "/" + total + ")");
            String var10000 = p.getName();
            Component others = Text.parse("&x&B&0&6&7&3&6&l" + var10000 + "&r&x&B&0&6&7&3&6&l completed: &x&B&0&6&7&3&6&l" + o.name() + "&r &7(" + n + "/" + total + ")");

            for(Player online : Bukkit.getOnlinePlayers()) {
               online.sendMessage(online.equals(p) ? self : others);
            }

            this.celebrate(p);
            this.updateSidebar();
            if (n >= total) {
               Bukkit.getScheduler().runTask(this.plugin, () -> this.finish(true));
            }

         }
      }
   }

   private void celebrate(final Player p) {
      final World w = p.getWorld();
      w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.0F, 1.3F);
      Location c = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
      Fx.spawnParticle((World)w, Particle.WAX_ON, c, 45, 0.8, 0.8, 0.8, (double)0.5F);
      Fx.spawnParticle((World)w, Particle.FIREWORK, c, 12, (double)0.5F, 0.6, (double)0.5F, 0.08);
      final Particle.DustOptions yellow = new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 205, 40), 1.4F);
      final Particle.DustOptions orange = new Particle.DustOptions(org.bukkit.Color.fromRGB(235, 154, 93), 1.4F);
      (new BukkitRunnable() {
         int t = 0;

         public void run() {
            if (this.t < 24 && p.isOnline()) {
               Location base = p.getLocation();

               for(int k = 0; k < 2; ++k) {
                  double a = (double)this.t * (double)0.5F + (double)k * Math.PI;
                  Location l = base.clone().add(Math.cos(a) * 0.9, 0.1 + (double)this.t * 0.09, Math.sin(a) * 0.9);
                  Fx.spawnParticle((World)w, Particle.DUST, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, k == 0 ? yellow : orange);
               }

               if (this.t % 3 == 0) {
                  Fx.spawnParticle((World)w, Particle.WAX_ON, base.clone().add((double)0.0F, 0.2 + (double)this.t * 0.09, (double)0.0F), 3, 0.6, 0.1, 0.6, 0.3);
               }

               ++this.t;
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onKill(EntityDeathEvent e) {
      if (this.active) {
         Player killer = e.getEntity().getKiller();
         if (killer != null) {
            LivingEntity var4 = e.getEntity();
            if (var4 instanceof Player) {
               Player victim = (Player)var4;
               if (victim.equals(killer) || this.sameTeam(killer, victim)) {
                  return;
               }
            }

            String type = e.getEntity() instanceof Player ? "PLAYER" : e.getEntityType().name();

            for(BingoObjective o : this.objectives) {
               if (o.type().equals("kill") && o.target().equalsIgnoreCase(type)) {
                  this.complete(killer, o);
               }
            }

         }
      }
   }

   private boolean sameTeam(Player a, Player b) {
      List<Scoreboard> boards = new ArrayList();
      boards.add(Bukkit.getScoreboardManager().getMainScoreboard());
      Scoreboard pa = (Scoreboard)this.previousBoards.get(a.getUniqueId());
      if (pa != null) {
         boards.add(pa);
      }

      Scoreboard cur = a.getScoreboard();
      if (cur != null && cur != this.board) {
         boards.add(cur);
      }

      for(Scoreboard sb : boards) {
         Team ta = sb.getEntryTeam(a.getName());
         Team tb = sb.getEntryTeam(b.getName());
         if (ta != null && ta.equals(tb)) {
            return true;
         }
      }

      return false;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onUse(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (this.isCard(e.getItem())) {
               e.setCancelled(true);
               this.open(e.getPlayer());
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDrop(PlayerDropItemEvent e) {
      if (this.isCard(e.getItemDrop().getItemStack())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDeath(PlayerDeathEvent e) {
      e.getDrops().removeIf(this::isCard);
   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      Player p = e.getPlayer();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (this.active && p.isOnline()) {
            this.giveCard(p);
         }

      }, 5L);
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline()) {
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

   public void open(Player p) {
      if (!this.active) {
         p.sendMessage(AltarSMP.error("There is no Bingo Event running right now."));
      } else {
         Menu holder = new Menu();
         Inventory inv = Bukkit.createInventory(holder, 54, Text.parse("&x&B&0&6&7&3&6Bingo Board"));
         holder.inv = inv;
         this.fill(inv, p);
         p.openInventory(inv);
         p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.MASTER, 0.8F, 1.0F);
      }
   }

   private ItemStack named(Material m, String name, List<String> lore, boolean glow) {
      ItemStack it = new ItemStack(m);
      it.editMeta((meta) -> {
         meta.displayName(Text.parse(name));
         if (!lore.isEmpty()) {
            meta.lore(lore.stream().map(Text::parse).toList());
         }

         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
         if (glow) {
            meta.setEnchantmentGlintOverride(true);
         }

      });
      return it;
   }

   private void fill(Inventory inv, Player p) {
      Map<String, Long> done = (Map)this.progress.getOrDefault(p.getUniqueId(), Map.of());
      ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
      pane.editMeta((meta) -> {
         meta.displayName(Text.parse("&r"));
         meta.setHideTooltip(true);
      });

      for(int row = 0; row < 6; ++row) {
         for(int col = 0; col < 9; ++col) {
            if (col == 8 || row == 5) {
               inv.setItem(row * 9 + col, pane.clone());
            }
         }
      }

      for(int i = 0; i < this.objectives.size() && i < 40; ++i) {
         BingoObjective o = (BingoObjective)this.objectives.get(i);
         boolean has = done.containsKey(o.id());
         List<String> lore = new ArrayList();
         if (!o.summary().isBlank()) {
            lore.add("&f" + o.summary());
         }

         if (!o.description().isBlank()) {
            lore.add("");
            lore.add("&7Goal: " + o.description());
         }

         lore.add("");
         lore.add(has ? "&a✔ Completed" : "&c✘ Not Completed");
         inv.setItem(i / 8 * 9 + i % 8, this.named(has ? Material.BARRIER : o.icon(), "&x&B&0&6&7&3&6&l" + o.name(), lore, false));
      }

   }

   @EventHandler
   public void onCommandSend(PlayerCommandSendEvent e) {
      e.getCommands().remove("bingo");
      e.getCommands().remove("altarsmp:bingo");
   }

   @EventHandler
   public void onMenuClick(InventoryClickEvent e) {
      if (e.getView().getTopInventory().getHolder() instanceof Menu) {
         e.setCancelled(true);
      }

   }

   @EventHandler
   public void onMenuDrag(InventoryDragEvent e) {
      if (e.getView().getTopInventory().getHolder() instanceof Menu) {
         e.setCancelled(true);
      }

   }

   public static record BingoObjective(String id, String name, String summary, String description, String type, String target, Material icon, int amount) {
   }

   private static final class Menu implements InventoryHolder {
      private Inventory inv;

      public Inventory getInventory() {
         return this.inv;
      }
   }
}
