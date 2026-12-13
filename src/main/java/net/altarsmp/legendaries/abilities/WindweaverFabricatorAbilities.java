package net.altarsmp.legendaries.abilities;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.ModelEngineHook;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class WindweaverFabricatorAbilities implements Listener {
   public static final String ID = "windweaver_fabricator";
   private final AltarSMP plugin;
   private final NamespacedKey itemKey;
   private final NamespacedKey entityKey;
   private final Map<UUID, Long> placeCooldown = new HashMap();
   private final List<BukkitTask> introTasks = new ArrayList();
   private final Map<UUID, Double> damage = new LinkedHashMap();
   private BukkitTask loop;
   private BossBar bar;
   private boolean active;
   private boolean vulnerable;
   private int elapsed;
   private int tick;
   private Location at;
   private UUID huskId;
   private UUID displayId;
   private double lastPct = (double)100.0F;
   private boolean meModel;
   private boolean meChecked;
   private final List<BukkitTask> previewTasks = new ArrayList();
   private double spin;
   private int frame;
   private final Map<UUID, Long> pushCooldown = new HashMap();
   private static final int JET_HOLD_TICKS = 30;
   private int jetTicks;
   private double jetAccum;
   private int sphereTick;

   public WindweaverFabricatorAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.itemKey = new NamespacedKey(plugin, "windweaver_fabricator");
      this.entityKey = new NamespacedKey(plugin, "windweaver_fabricator_entity");
      Fx.setDamageObserver(this::creditExternal);
   }

   private ConfigurationSection cfg() {
      return null;
   }

   private int buildSeconds() {
      ConfigurationSection c = this.cfg();
      return Math.max(5, c == null ? 120 : c.getInt("build-seconds", 120));
   }

   private double maxHealth() {
      ConfigurationSection c = this.cfg();
      return Math.max((double)1.0F, c == null ? (double)1024.0F : c.getDouble("health", (double)1024.0F));
   }

   private double armor() {
      ConfigurationSection c = this.cfg();
      return c == null ? (double)20.0F : c.getDouble("armor", (double)20.0F);
   }

   private double modelScale() {
      ConfigurationSection c = this.cfg();
      return Math.max((double)0.25F, Math.min((double)6.0F, c == null ? (double)1.0F : c.getDouble("model-scale", (double)1.0F)));
   }

   private double hitboxScale() {
      ConfigurationSection c = this.cfg();
      return Math.max((double)0.25F, Math.min((double)6.0F, c == null ? (double)1.0F : c.getDouble("hitbox-scale", (double)1.0F)));
   }

   private double sphereRadius() {
      ConfigurationSection c = this.cfg();
      return Math.max((double)0.5F, Math.min((double)24.0F, c == null ? (double)14.0F : c.getDouble("sphere.radius-blocks", (double)14.0F)));
   }

   private double sphereHeight() {
      ConfigurationSection c = this.cfg();
      return Math.max((double)0.0F, c == null ? (double)1.75F : c.getDouble("sphere.height-blocks", (double)1.75F));
   }

   private int spherePoints() {
      ConfigurationSection c = this.cfg();
      return Math.max(6, Math.min(160, c == null ? 160 : c.getInt("sphere.points", 160)));
   }

   private int sphereInterval() {
      ConfigurationSection c = this.cfg();
      return Math.max(1, Math.min(20, c == null ? 3 : c.getInt("sphere.interval-ticks", 3)));
   }

   private double cfgD(String path, double def) {
      ConfigurationSection c = this.cfg();
      return c == null ? def : c.getDouble(path, def);
   }

   private String anim(String key, String def) {
      ConfigurationSection c = this.cfg();
      return c == null ? def : c.getString("animations." + key, def);
   }

   public ItemStack buildItem() {
      ItemStack it = this.plugin.recipes().ingredient("windweaver_fabricator", 1);
      if (it != null && this.plugin.recipes().isCustom("windweaver_fabricator")) {
         return it;
      } else {
         ItemStack fb = new ItemStack(Material.PAPER);
         fb.editMeta((m) -> {
            m.displayName(Text.parse("<gradient:#afeffc:#f3fbfc:#afeffc>Windweaver Fabricator"));
            m.lore(List.of(Text.parse("&b&nLeft-Click an Altar to start fabricating.")));
            m.setTooltipStyle(new NamespacedKey("altarsmp", "blue/blue"));
            m.setEnchantmentGlintOverride(true);
            m.getPersistentDataContainer().set(this.plugin.ingredientKey(), PersistentDataType.STRING, "windweaver_fabricator");
         });
         return fb;
      }
   }

   public boolean isItem(ItemStack it) {
      if (it != null && it.hasItemMeta()) {
         PersistentDataContainer pdc = it.getItemMeta().getPersistentDataContainer();
         return "windweaver_fabricator".equals(pdc.get(this.plugin.ingredientKey(), PersistentDataType.STRING)) || pdc.has(this.itemKey, PersistentDataType.BYTE);
      } else {
         return false;
      }
   }

   public boolean isActive() {
      return this.active;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onLeftClick(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND && e.getAction() == Action.LEFT_CLICK_BLOCK) {
         if (this.isItem(e.getItem())) {
            e.setCancelled(true);
            Player p = e.getPlayer();
            long now = System.currentTimeMillis();
            if (now - (Long)this.placeCooldown.getOrDefault(p.getUniqueId(), 0L) >= 1000L) {
               this.placeCooldown.put(p.getUniqueId(), now);
               Block b = e.getClickedBlock();
               if (b != null && b.getType() == this.plugin.manager().pedestalMaterial()) {
                  if (this.active) {
                     p.sendMessage(Text.parse("&cA Windweaver Fabricator is already running."));
                  } else {
                     e.getItem().setAmount(e.getItem().getAmount() - 1);
                     this.place(b.getLocation().add((double)0.5F, (double)1.0F, (double)0.5F));
                  }
               } else {
                  p.sendMessage(Text.parse("&cThis item must be placed on an Altar!"));
               }
            }
         }
      }
   }

   @EventHandler
   public void onCraft(PrepareItemCraftEvent e) {
      for(ItemStack it : e.getInventory().getMatrix()) {
         if (this.isItem(it)) {
            e.getInventory().setResult((ItemStack)null);
            return;
         }
      }

   }

   private void place(Location loc) {
      this.at = loc;
      this.active = true;
      this.vulnerable = false;
      this.elapsed = 0;
      this.tick = 0;
      this.lastPct = (double)100.0F;
      this.damage.clear();
      World w = loc.getWorld();
      double max = this.maxHealth();
      Husk husk = (Husk)w.spawn(loc, Husk.class, (h) -> {
         h.setAI(false);
         h.setSilent(true);
         h.setInvisible(true);
         h.setCollidable(false);
         h.setPersistent(true);
         h.setRemoveWhenFarAway(false);
         h.setCanPickupItems(false);
         h.setShouldBurnInDay(false);
         h.getEquipment().clear();
         h.setLootTable((LootTable)null);
         AttributeInstance hp = h.getAttribute(Attribute.MAX_HEALTH);
         if (hp != null) {
            hp.setBaseValue(max);
         }

         h.setHealth(max);
         AttributeInstance sc = h.getAttribute(Attribute.SCALE);
         if (sc != null) {
            sc.setBaseValue(this.hitboxScale());
         }

         AttributeInstance ar = h.getAttribute(Attribute.ARMOR);
         if (ar != null) {
            ar.setBaseValue(this.armor());
         }

         h.setCustomNameVisible(false);
         h.getPersistentDataContainer().set(this.entityKey, PersistentDataType.BYTE, (byte)1);
      });
      this.huskId = husk.getUniqueId();
      this.meChecked = true;
      this.meModel = false;
      this.spawnDisplay();
      this.startBurst(loc);
      this.sound(Sound.ITEM_SPYGLASS_USE, 0.8F, 1.0F);
      this.later(2, () -> this.sound(Sound.ENTITY_IRON_GOLEM_REPAIR, 1.0F, 1.0F));
      this.later(8, () -> this.sound(Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 1.2F, 1.5F));
      Locale var10001 = Locale.US;
      Object[] var10003 = new Object[]{this.at.getX(), this.at.getY(), this.at.getZ()};
      this.say("\n&8» &aThe Windweaver Blade is being crafted!\n&8» &2Coordinates: &a&n" + String.format(var10001, "%.1f, %.1f, %.1f", var10003) + "\n");
      this.ping();
      this.later(80, () -> {
         this.say("\n&8» &aAfter &e&n2 minutes&r&a, the fabricator will become &cvulnerable&a.\n".replace("2 minutes", formatDuration(this.buildSeconds())));
         this.ping();
      });
      this.startAmbient();
      this.startLoop();
      this.save();
   }

   private static String formatDuration(int seconds) {
      if (seconds % 60 == 0) {
         int m = seconds / 60;
         return m + (m == 1 ? " minute" : " minutes");
      } else {
         return seconds + " seconds";
      }
   }

   private void startLoop() {
      if (this.loop != null) {
         this.loop.cancel();
      }

      this.loop = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 5L, 5L);
   }

   private void tick() {
      if (this.active) {
         Entity husk = Bukkit.getEntity(this.huskId);
         if (husk != null && husk.isValid()) {
            ++this.tick;
            this.ensureDisplay();
            if (husk instanceof LivingEntity) {
               LivingEntity le = (LivingEntity)husk;
               le.setFireTicks(0);
               if (!this.vulnerable) {
                  double max = this.maxHealth();
                  if (le.getHealth() < max) {
                     le.setHealth(max);
                  }
               } else if (this.tick % 2 == 0) {
                  double pct = le.getHealth() / this.maxHealth() * (double)100.0F;
                  this.checkThresholds(pct);
                  this.updateBar(pct);
               }
            }

            if (this.tick % 4 == 0) {
               ++this.elapsed;
               if (this.elapsed % 10 == 0) {
                  this.save();
               }

               if (!this.vulnerable) {
                  this.announceProgress();
                  if (this.elapsed >= this.buildSeconds()) {
                     this.finishFabricating();
                  }
               }

            }
         } else {
            if (this.at.getWorld().isChunkLoaded(this.at.getBlockX() >> 4, this.at.getBlockZ() >> 4)) {
               this.vanished();
            }

         }
      }
   }

   private double pct(LivingEntity le) {
      return Math.max((double)0.0F, Math.min((double)100.0F, le.getHealth() / this.maxHealth() * (double)100.0F));
   }

   private void whiteDust(double healthPct, double mult) {
      if (this.at != null) {
         World w = this.at.getWorld();
         if (w != null) {
            double base = this.cfgD("dust.base", (double)6.0F);
            double per = this.cfgD("dust.per-missing-percent", 0.9);
            int n = (int)Math.round((base + ((double)100.0F - healthPct) * per) * mult);
            if (n > 0) {
               Location c = this.at.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F);
               float size = (float)this.cfgD("dust.size", 1.4);
               Fx.spawnParticle((World)w, Particle.DUST, c, n, 0.9, 1.1, 0.9, (double)0.0F, new Particle.DustOptions(Color.WHITE, size));
            }
         }
      }
   }

   private void announceProgress() {
      int total = this.buildSeconds();
      int pct25 = total * 25 / 100;
      int pct50 = total * 50 / 100;
      int pct90 = total * 90 / 100;
      String m = null;
      if (this.elapsed == pct25) {
         m = "\n&8» &cThe Windweaver is 25% Crafted.\n";
      } else if (this.elapsed == pct50) {
         m = "\n&8» &cThe Windweaver is 50% Crafted.\n";
      } else if (this.elapsed == pct90) {
         m = "\n&8» &aThe Windweaver is 90% Crafted.\n";
      }

      if (m != null) {
         this.say(m);
         this.ping();
      }
   }

   private void finishFabricating() {
      this.vulnerable = true;
      this.lastPct = (double)100.0F;
      this.say("\n&8» &aThe Windweaver has been fabricated!\n&8» &e&nBreak the fabricator to obtain the sword!\n");
      this.everyone(Sound.BLOCK_BEACON_ACTIVATE, 2.0F, 1.2F);
      this.everyone(Sound.ENTITY_WIND_CHARGE_WIND_BURST, 2.0F, 0.8F);
      World w = this.at.getWorld();
      Fx.spawnParticle((World)w, Particle.GUST_EMITTER_LARGE, this.at.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 1);
      w.playSound(this.at, Sound.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.HOSTILE, 4.0F, 0.7F);
      this.startFx(this.at.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F));
      Entity h = Bukkit.getEntity(this.huskId);
      this.showBar();
      this.save();
   }

   private boolean isFabricator(Entity e) {
      return this.active && this.huskId != null && e != null && e.getUniqueId().equals(this.huskId);
   }

   private static Player resolvePlayer(Entity damager) {
      if (damager instanceof Player p) {
         return p;
      } else {
         if (damager instanceof Projectile pr) {
            ProjectileSource var3 = pr.getShooter();
            if (var3 instanceof Player p) {
               return p;
            }
         }

         return null;
      }
   }

   private void creditExternal(LivingEntity target, double amount, Entity source) {
      if (this.isFabricator(target)) {
         this.triggerJets();
         if (this.vulnerable) {
            Player p = resolvePlayer(source);
            if (p != null) {
               this.addDamage(p, Math.min(amount, target.getHealth()));
            }
         }
      }
   }

   private void addDamage(Player p, double amount) {
      if (!(amount <= (double)0.0F)) {
         this.damage.merge(p.getUniqueId(), amount, Double::sum);
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onDamageGate(EntityDamageEvent e) {
      if (this.isFabricator(e.getEntity())) {
         if (e instanceof EntityDamageByEntityEvent) {
            EntityDamageByEntityEvent by = (EntityDamageByEntityEvent)e;
            Entity var4 = by.getDamager();
            if (var4 instanceof Player) {
               Player hitter = (Player)var4;
               Bukkit.getScheduler().runTask(this.plugin, () -> this.pushBack(hitter));
            }
         }

         if (e.getCause() != DamageCause.SUFFOCATION) {
            this.triggerJets();
         }

         if (e.getCause() == DamageCause.SUFFOCATION || !this.vulnerable) {
            e.setCancelled(true);
         }

      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (this.isFabricator(e.getEntity()) && this.vulnerable) {
         LivingEntity le = (LivingEntity)e.getEntity();
         World w = le.getWorld();
         w.playSound(le.getLocation(), Sound.BLOCK_CHAIN_BREAK, SoundCategory.HOSTILE, 2.0F, 1.2F);
         w.playSound(le.getLocation(), Sound.ENTITY_IRON_GOLEM_HURT, SoundCategory.HOSTILE, 2.0F, 1.5F);
         if (e instanceof EntityDamageByEntityEvent) {
            EntityDamageByEntityEvent byEntity = (EntityDamageByEntityEvent)e;
            Player p = resolvePlayer(byEntity.getDamager());
            if (p != null) {
               this.addDamage(p, Math.min(e.getFinalDamage(), le.getHealth()));
            }
         }

         double after = (le.getHealth() - e.getFinalDamage()) / this.maxHealth() * (double)100.0F;
         this.checkThresholds(after);
         this.updateBar(Math.max((double)0.0F, after));
      }
   }

   private void checkThresholds(double pct) {
      for(int threshold : new int[]{66, 33, 10}) {
         if (this.lastPct > (double)threshold && pct <= (double)threshold) {
            this.integrityWarning(threshold);
         }
      }

      this.lastPct = pct;
   }

   private void integrityWarning(int pct) {
      String var10000;
      switch (pct) {
         case 33 -> var10000 = "\n&8» &6Fabricator is at &e&n33%&r&6 integrity!\n";
         case 66 -> var10000 = "\n&8» &eFabricator is at &e&n66%&r&e integrity!\n";
         default -> var10000 = "\n&8» &cFabricator is at &c&n10%&r&c integrity!\n";
      }

      String msg = var10000;
      float pitch = pct == 66 ? 1.0F : (pct == 33 ? 0.9F : 0.8F);
      this.say(msg);

      for(Player p : Bukkit.getOnlinePlayers()) {
         p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, SoundCategory.MASTER, 5.0F, 0.5F);
         p.playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.MASTER, 3.0F, pitch);
      }

      this.at.getWorld().playSound(this.at, Sound.BLOCK_CONDUIT_DEACTIVATE, SoundCategory.HOSTILE, 3.0F, 1.0F);
   }

   @EventHandler
   public void onDeath(EntityDeathEvent e) {
      if (this.isFabricator(e.getEntity()) && this.vulnerable) {
         Location l = e.getEntity().getLocation();
         World w = l.getWorld();
         this.destroyFx(this.at != null ? this.at : l);
         e.getDrops().clear();
         e.setDroppedExp(0);
         Player killer = e.getEntity().getKiller();
         if (killer != null && this.damage.isEmpty()) {
            this.addDamage(killer, (double)1.0F);
         }

         this.say("\n&8» &c&lTHE FABRICATOR HAS BEEN DESTROYED!\n");
         this.everyone(Sound.ENTITY_WITHER_DEATH, 2.0F, 1.3F);
         this.award(l);
         this.cleanup(true);
      }
   }

   private void award(Location where) {
      Weapon w = this.plugin.weapons().get("windweaver");
      if (w == null) {
         this.plugin.getLogger().warning("Windweaver Fabricator destroyed but the 'windweaver' weapon is missing.");
      } else {
         List<Map.Entry<UUID, Double>> ranked = new ArrayList(this.damage.entrySet());
         ranked.sort((a, b) -> Double.compare((Double)b.getValue(), (Double)a.getValue()));

         for(Map.Entry<UUID, Double> en : ranked) {
            Player p = Bukkit.getPlayer((UUID)en.getKey());
            if (p != null && p.isOnline()) {
               for(ItemStack rest : p.getInventory().addItem(new ItemStack[]{this.plugin.buildFor(p, w)}).values()) {
                  p.getWorld().dropItemNaturally(p.getLocation(), rest);
               }

               p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 1.0F, 1.0F);
               p.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.MASTER, 1.0F, 1.0F);
               return;
            }
         }

         where.getWorld().dropItemNaturally(where.clone().add((double)0.0F, (double)1.0F, (double)0.0F), w.create());
      }
   }

   private void vanished() {
      this.say("\n&8» &cThe fabricator has vanished.\n");
      this.cleanup(false);
   }

   public boolean cancel() {
      if (!this.active) {
         return false;
      } else {
         this.cleanup(true);
         return true;
      }
   }

   public void cleanup(boolean removeEntity) {
      this.active = false;
      this.vulnerable = false;
      if (this.loop != null) {
         this.loop.cancel();
      }

      this.loop = null;
      this.introTasks.forEach(BukkitTask::cancel);
      this.introTasks.clear();
      if (this.bar != null) {
         for(Player p : Bukkit.getOnlinePlayers()) {
            p.hideBossBar(this.bar);
         }

         this.bar = null;
      }

      Entity h = this.huskId == null ? null : Bukkit.getEntity(this.huskId);
      if (h != null) {
         ModelEngineHook.remove(h);
      }

      if (h != null && removeEntity) {
         h.remove();
      }

      Entity d = this.displayId == null ? null : Bukkit.getEntity(this.displayId);
      if (d != null) {
         d.remove();
      }

      this.huskId = null;
      this.displayId = null;
      this.damage.clear();
      File f = this.file();
      if (f.exists()) {
         f.delete();
      }

   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      if (this.bar != null) {
         e.getPlayer().showBossBar(this.bar);
      }

   }

   private Component barTitle(double pct) {
      int shown = (int)Math.max((double)0.0F, Math.min((double)100.0F, Math.ceil(pct)));
      return Text.parse("&f&lꜰᴀʙʀɪᴄᴀᴛᴏʀ ʜᴇᴀʟᴛʜ &8&l- &d&l" + shown + "% ʜᴘ");
   }

   private void showBar() {
      double pct = (double)100.0F;
      Entity h = this.huskId == null ? null : Bukkit.getEntity(this.huskId);
      if (h instanceof LivingEntity le) {
         pct = le.getHealth() / this.maxHealth() * (double)100.0F;
      }

      if (this.bar == null) {
         this.bar = BossBar.bossBar(this.barTitle(pct), (float)Math.max((double)0.0F, Math.min((double)1.0F, pct / (double)100.0F)), net.kyori.adventure.bossbar.BossBar.Color.PURPLE, Overlay.PROGRESS);
      }

      for(Player p : Bukkit.getOnlinePlayers()) {
         p.showBossBar(this.bar);
      }

   }

   private void updateBar(double pct) {
      if (this.bar != null) {
         this.bar.name(this.barTitle(pct));
         this.bar.progress((float)Math.max((double)0.0F, Math.min((double)1.0F, pct / (double)100.0F)));
      }
   }

   private void spawnDisplay() {
      ItemStack model = this.buildItem();
      float s = (float)this.modelScale();
      ItemDisplay d = (ItemDisplay)this.at.getWorld().spawn(this.at.clone().add((double)0.0F, (double)0.5F * (double)s, (double)0.0F), ItemDisplay.class, (e) -> {
         e.setItemStack(model);
         e.setBillboard(Billboard.FIXED);
         e.setItemDisplayTransform(ItemDisplayTransform.NONE);
         e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf()));
         e.setPersistent(false);
         e.setRotation(0.0F, 0.0F);
         e.getPersistentDataContainer().set(this.entityKey, PersistentDataType.BYTE, (byte)1);
      });
      this.displayId = d.getUniqueId();
   }

   private void ensureDisplay() {
      if (this.displayId == null || Bukkit.getEntity(this.displayId) == null) {
         this.spawnDisplay();
      }
   }

   private void startAmbient() {
      BukkitTask t = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         if (this.active && this.at != null) {
            if (Math.random() < (double)0.25F) {
               this.at.getWorld().playSound(this.at, Sound.BLOCK_CONDUIT_AMBIENT_SHORT, SoundCategory.HOSTILE, 1.5F, 1.3F + (float)Math.random() * 0.2F);
            }

         }
      }, 5L, 5L);
      this.introTasks.add(t);
      this.introTasks.add(Bukkit.getScheduler().runTaskTimer(this.plugin, this::sphere, 1L, 1L));
   }

   public void previewDome(Location base, boolean hot, int ticks) {
      int[] frame = new int[]{0};
      double[] spin = new double[]{(double)0.0F};
      BukkitTask[] self = new BukkitTask[1];
      self[0] = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         if (frame[0] * 2 < ticks && base.getWorld() != null) {
            spin[0] += 0.06;
            int var10002 = frame[0]++;
            this.renderSphere(base, spin[0], frame[0]);
            this.spawnJets(base, hot ? 6 : 2);
         } else {
            if (self[0] != null) {
               self[0].cancel();
            }

            this.previewTasks.remove(self[0]);
         }
      }, 0L, 2L);
      this.previewTasks.add(self[0]);
   }

   public void previewBurst(Location base) {
      this.startBurst(base);
      this.startFx(base.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F));
   }

   public void stopPreviews() {
      this.previewTasks.forEach(BukkitTask::cancel);
      this.previewTasks.clear();
   }

   private void triggerJets() {
      this.jetTicks = 30;
   }

   private double healthPct() {
      Entity h = this.huskId == null ? null : Bukkit.getEntity(this.huskId);
      if (h instanceof LivingEntity le) {
         return Math.max((double)0.0F, Math.min((double)100.0F, le.getHealth() / this.maxHealth() * (double)100.0F));
      } else {
         return (double)100.0F;
      }
   }

   private void sphere() {
      if (this.active && this.at != null) {
         World w = this.at.getWorld();
         if (w != null && w.isChunkLoaded(this.at.getBlockX() >> 4, this.at.getBlockZ() >> 4)) {
            if (++this.sphereTick % 2 == 0) {
               this.spin += 0.06;
               ++this.frame;
               this.renderSphere(this.at, this.spin, this.frame);
            }

            if (this.jetTicks > 0) {
               --this.jetTicks;
               this.jetAccum += (double)1.0F + (double)2.0F * ((double)1.0F - this.healthPct() / (double)100.0F);
               int n = (int)this.jetAccum;
               this.jetAccum -= (double)n;
               this.spawnJets(this.at, n);
            } else {
               this.jetAccum = (double)0.0F;
            }

         }
      }
   }

   private void renderSphere(Location base, double spinAngle, int f) {
      if (f % this.sphereInterval() == 0) {
         World w = base.getWorld();
         double r = this.sphereRadius();
         Location center = base.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F);
         int arcs = 16;
         int dots = Math.max(16, this.spherePoints() / 9);
         double twist = 1.6;
         Location l = center.clone();

         for(int i = 0; i < arcs; ++i) {
            double start = (Math.PI * 2D) * (double)i / (double)arcs + spinAngle;

            for(int d = 0; d <= dots; ++d) {
               double t = (double)d / (double)dots;
               double theta = t * Math.PI;
               double phi = start + twist * theta;
               double wave = (double)1.0F + 0.045 * Math.sin(theta * (double)9.0F + spinAngle * (double)5.0F + (double)i * 0.9);
               double rr = r * wave;
               double sy = Math.sin(theta);
               l.setX(center.getX() + Math.cos(phi) * sy * rr);
               l.setY(center.getY() + Math.cos(theta) * rr);
               l.setZ(center.getZ() + Math.sin(phi) * sy * rr);
               Fx.spawnParticle((World)w, Particle.SMALL_GUST, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }
         }

      }
   }

   private void spawnJets(Location base, int jets) {
      World w = base.getWorld();
      double r = this.sphereRadius();
      Location center = base.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F);

      for(int j = 0; j < jets; ++j) {
         Vector3f d = randomDir();

         for(double t : new double[]{(double)0.25F, 0.55, 0.85}) {
            Location l = center.clone().add((double)d.x * r * t, (double)d.y * r * t, (double)d.z * r * t);
            Fx.spawnParticle((World)w, Particle.SMALL_GUST, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         }

         Fx.spawnParticle((World)w, Particle.CLOUD, center, 0, (double)d.x, (double)d.y, (double)d.z, 0.22);
      }

   }

   private static Vector3f randomDir() {
      double u = Math.random() * (double)2.0F - (double)1.0F;
      double th = Math.random() * Math.PI * (double)2.0F;
      double s = Math.sqrt((double)1.0F - u * u);
      return new Vector3f((float)(Math.cos(th) * s), (float)u, (float)(Math.sin(th) * s));
   }

   private void startBurst(Location base) {
      World w = base.getWorld();
      Location center = base.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F);
      double r = this.sphereRadius();
      Fx.spawnParticle((World)w, Particle.GUST_EMITTER_LARGE, center, 1);
      w.playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.HOSTILE, 3.0F, 0.7F);
      w.playSound(center, Sound.ENTITY_BREEZE_SHOOT, SoundCategory.HOSTILE, 2.0F, 0.8F);

      for(int step = 0; step < 6; ++step) {
         BukkitTask t = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            double rr = r * (0.4 + (double)step * 0.35);
            int pts = 10 + step * 4;

            for(int i = 0; i < pts; ++i) {
               double a = (Math.PI * 2D) * (double)i / (double)pts + (double)step * 0.3;
               Location l = center.clone().add(Math.cos(a) * rr, -0.4 + (double)step * 0.15, Math.sin(a) * rr);
               Fx.spawnParticle((World)w, Particle.SMALL_GUST, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }

            for(int i = 0; i < 8; ++i) {
               Vector3f d = randomDir();
               Fx.spawnParticle((World)w, Particle.CLOUD, center, 0, (double)d.x, (double)d.y, (double)d.z, (double)0.5F);
            }

         }, 2L + (long)step * 3L);
         this.introTasks.add(t);
      }

   }

   private void pushBack(Player p) {
      if (this.active && this.at != null && p.isOnline() && p.getWorld() == this.at.getWorld()) {
         double strength = this.cfgD("hit-knockback", 1.3);
         if (!(strength <= (double)0.0F)) {
            if (!(Math.random() >= this.cfgD("hit-knockback-chance", 0.2))) {
               pushAway(p, this.at.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F), strength, 0.45);
               p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_DEFLECT, SoundCategory.HOSTILE, 1.0F, 1.1F);
               Fx.spawnParticle((World)p.getWorld(), Particle.GUST, p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }
         }
      }
   }

   private static void pushAway(Player p, Location from, double strength, double lift) {
      Vector v = p.getLocation().toVector().subtract(from.toVector()).setY(0);
      if (v.lengthSquared() < 1.0E-4) {
         v = p.getLocation().getDirection().multiply(-1).setY(0);
      }

      if (v.lengthSquared() < 1.0E-4) {
         v = new Vector(1, 0, 0);
      }

      v.normalize().multiply(strength).setY(lift);
      p.setVelocity(v);
   }

   private void startFx(Location center) {
      World w = center.getWorld();
      if (w != null) {
         ConfigurationSection c = this.cfg();
         int n = Math.max(0, c == null ? 900 : c.getInt("start-fx.cloud-particles", 900));
         double power = Math.max(0.1, c == null ? (double)1.0F : c.getDouble("start-fx.power", (double)1.0F));

         for(int i = 0; i < n; ++i) {
            double theta = Fx.RNG.nextDouble() * Math.PI * (double)2.0F;
            double phi = Math.acos(Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F);
            double speed = (0.35 + Fx.RNG.nextDouble() * 0.85) * (0.8 + power * 1.8);
            double dx = Math.sin(phi) * Math.cos(theta) * speed;
            double dy = Math.sin(phi) * Math.sin(theta) * speed;
            double dz = Math.cos(phi) * speed;
            Fx.spawnParticle((World)w, Particle.CLOUD, center, 0, dx, dy, dz, (double)1.0F);
         }

         w.playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.HOSTILE, 4.0F, 0.8F);
         if (c == null || c.getBoolean("start-fx.wither-death", true)) {
            float vol = (float)(c == null ? (double)2.0F : c.getDouble("start-fx.wither-volume", (double)2.0F));
            double range = Math.max((double)16.0F, this.sphereRadius() + (double)40.0F);

            for(Player p : w.getPlayers()) {
               if (p.getLocation().distanceSquared(center) <= range * range) {
                  p.playSound(center, Sound.ENTITY_WITHER_DEATH, SoundCategory.HOSTILE, vol, 1.0F);
               }
            }
         }

      }
   }

   private void destroyFx(Location base) {
      World w = base.getWorld();
      Location c = base.clone().add((double)0.0F, this.sphereHeight(), (double)0.0F);
      w.playSound(c, Sound.ENTITY_WITHER_DEATH, SoundCategory.HOSTILE, 2.0F, 1.3F);
      w.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 2.0F, 0.5F);
      Fx.spawnParticle((World)w, Particle.GUST_EMITTER_LARGE, c, 1);
      Fx.spawnParticle((World)w, Particle.EXPLOSION_EMITTER, c, 1);
   }

   private void later(int ticks, Runnable r) {
      this.introTasks.removeIf(BukkitTask::isCancelled);
      BukkitTask t = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (this.active) {
            r.run();
         }

      }, (long)Math.max(1, ticks));
      this.introTasks.add(t);
   }

   private static String bold(String legacy) {
      return "&l" + legacy.replaceAll("(&[0-9a-fA-FrR])", "$1&l");
   }

   private void say(String legacy) {
      Component c = Text.parse(bold(legacy));

      for(Player p : Bukkit.getOnlinePlayers()) {
         p.sendMessage(c);
      }

   }

   private void ping() {
      this.everyone(Sound.BLOCK_NOTE_BLOCK_BIT, 5.0F, 0.5F);
   }

   private void everyone(Sound s, float vol, float pitch) {
      for(Player p : Bukkit.getOnlinePlayers()) {
         p.playSound(p.getLocation(), s, SoundCategory.MASTER, vol, pitch);
      }

   }

   private void sound(Sound s, float pitch, float vol) {
      this.at.getWorld().playSound(this.at, s, SoundCategory.HOSTILE, Math.max(1.0F, vol), pitch);
   }

   private File file() {
      return new File(this.plugin.getDataFolder(), "windweaver_fabricator.yml");
   }

   public void save() {
      if (this.active && this.at != null) {
         YamlConfiguration y = new YamlConfiguration();
         y.set("world", this.at.getWorld().getName());
         y.set("x", this.at.getX());
         y.set("y", this.at.getY());
         y.set("z", this.at.getZ());
         y.set("husk", this.huskId == null ? null : this.huskId.toString());
         y.set("elapsed", this.elapsed);
         y.set("vulnerable", this.vulnerable);
         y.set("last-pct", this.lastPct);

         for(Map.Entry<UUID, Double> en : this.damage.entrySet()) {
            y.set("damage." + String.valueOf(en.getKey()), en.getValue());
         }

         try {
            y.save(this.file());
         } catch (IOException ex) {
            this.plugin.getLogger().warning("Could not save windweaver_fabricator.yml: " + ex.getMessage());
         }

      }
   }

   public void load() {
      File f = this.file();
      if (f.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
         World w = Bukkit.getWorld(y.getString("world", ""));
         String h = y.getString("husk");
         if (w != null && h != null) {
            this.at = new Location(w, y.getDouble("x"), y.getDouble("y"), y.getDouble("z"));
            this.huskId = UUID.fromString(h);
            this.elapsed = y.getInt("elapsed", 0);
            this.vulnerable = y.getBoolean("vulnerable", false);
            this.lastPct = y.getDouble("last-pct", (double)100.0F);
            this.damage.clear();
            ConfigurationSection d = y.getConfigurationSection("damage");
            if (d != null) {
               for(String k : d.getKeys(false)) {
                  try {
                     this.damage.put(UUID.fromString(k), d.getDouble(k));
                  } catch (IllegalArgumentException var9) {
                  }
               }
            }

            this.active = true;
            this.meChecked = false;
            this.startAmbient();
            if (this.vulnerable) {
               this.showBar();
            }

            this.startLoop();
            Logger var10000 = this.plugin.getLogger();
            String var10001 = this.vulnerable ? "vulnerable" : this.elapsed + "/" + this.buildSeconds() + "s";
            var10000.info("Resumed the Windweaver Fabricator (" + var10001 + ").");
         } else {
            f.delete();
         }
      }
   }

   public void shutdown() {
      this.stopPreviews();
      this.save();
      this.introTasks.forEach(BukkitTask::cancel);
      this.introTasks.clear();
      if (this.loop != null) {
         this.loop.cancel();
      }

      this.loop = null;
      if (this.bar != null) {
         for(Player p : Bukkit.getOnlinePlayers()) {
            p.hideBossBar(this.bar);
         }
      }

      Entity d = this.displayId == null ? null : Bukkit.getEntity(this.displayId);
      if (d != null) {
         d.remove();
      }

   }
}
