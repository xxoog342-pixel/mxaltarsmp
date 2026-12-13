package net.altarsmp.legendaries.abilities;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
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
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ContagionSignalAbilities implements Listener {
   public static final String ID = "contagion_signal";
   private static final int RITUAL_SECONDS = 600;
   private static final double MAX_HEALTH = (double)1024.0F;
   private static final double ARMOR = (double)20.0F;
   private static final String BLUEPRINT = "altarsmp_contagion_signal";
   private static final String ITEM_MODEL = "altarsmp:items/s1_a2/contagion_signal";
   private final AltarSMP plugin;
   private final NamespacedKey itemKey;
   private final NamespacedKey entityKey;
   private final Map<UUID, Long> placeCooldown = new HashMap();
   private final List<BukkitTask> introTasks = new ArrayList();
   private BukkitTask loop;
   private BossBar bar;
   private boolean active;
   private boolean introDone;
   private int elapsed;
   private int tick;
   private Location at;
   private UUID huskId;
   private UUID displayId;
   private UUID barId;
   private String target = "TRUE_HUMAN";
   private String pretty = "&f&lHUMAN";
   private double lastPct = (double)100.0F;
   private boolean meModel;
   private boolean meChecked;

   public ContagionSignalAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.itemKey = new NamespacedKey(plugin, "contagion_signal");
      this.entityKey = new NamespacedKey(plugin, "contagion_signal_entity");
   }

   public ItemStack buildItem() {
      ItemStack it = new ItemStack(Material.PAPER);
      it.editMeta((m) -> {
         m.displayName(Text.parse("<gradient:#577d59:#31de37:#577d59>&lContagion Signal"));
         m.lore(List.of(Text.parse("&8&oA piece of unfathomable technology that can change the world as we know it."), Text.parse(""), Text.parse("&7Defend the Contagion Signal for 10 minutes to complete the ritual."), Text.parse("&7After the 10 minutes is over, there is no going back."), Text.parse(""), Text.parse("&a&nLeft-Click an Altar to commence the ritual.")));
         NamespacedKey model = NamespacedKey.fromString("altarsmp:items/s1_a2/contagion_signal");
         if (model != null) {
            m.setItemModel(model);
         }

         m.setTooltipStyle(new NamespacedKey("altarsmp", "green/green"));
         m.setEnchantmentGlintOverride(true);
         m.getPersistentDataContainer().set(this.itemKey, PersistentDataType.BYTE, (byte)1);
      });
      return it;
   }

   public boolean isItem(ItemStack it) {
      return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(this.itemKey, PersistentDataType.BYTE);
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
                     p.sendMessage(Text.parse("&cA Contagion Ritual is already underway."));
                  } else {
                     String role = this.plugin.roles() == null ? null : this.plugin.roles().roleOf(p);
                     if (role == null) {
                        role = "HUMAN";
                     }

                     if (role.contains("PALE")) {
                        this.target = "TRUE_PALE";
                        this.pretty = "&e&lPALE ROT";
                     } else if (role.contains("VAMPIRE")) {
                        this.target = "TRUE_VAMPIRE";
                        this.pretty = "&c&lVAMPIRE";
                     } else {
                        this.target = "TRUE_HUMAN";
                        this.pretty = "&f&lHUMAN";
                     }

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
      this.introDone = false;
      this.elapsed = 0;
      this.tick = 0;
      this.lastPct = (double)100.0F;
      World w = loc.getWorld();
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
            hp.setBaseValue((double)1024.0F);
         }

         h.setHealth((double)1024.0F);
         AttributeInstance ar = h.getAttribute(Attribute.ARMOR);
         if (ar != null) {
            ar.setBaseValue((double)20.0F);
         }

         h.customName(this.nameFor((double)100.0F));
         h.setCustomNameVisible(false);
         h.getPersistentDataContainer().set(this.entityKey, PersistentDataType.BYTE, (byte)1);
      });
      this.huskId = husk.getUniqueId();
      this.meChecked = true;
      this.meModel = ModelEngineHook.apply(husk, "altarsmp_contagion_signal", "start");
      this.spawnHealthBar();
      this.startAmbient();
      if (!this.meModel) {
         this.spawnDisplay();
      }

      this.sound(Sound.ITEM_SPYGLASS_USE, 0.8F, 1.0F);
      this.later(1, () -> this.sound(Sound.ITEM_SPYGLASS_USE, 0.9F, 1.0F));
      this.later(2, () -> this.sound(Sound.ITEM_SPYGLASS_USE, 1.0F, 1.0F));
      this.later(14, () -> {
         this.sound(Sound.ENTITY_IRON_GOLEM_REPAIR, 1.0F, 1.0F);

         for(int i = 0; i < 40; ++i) {
            int d = i * 5;
            this.later(d, () -> this.sound(Sound.ITEM_SPYGLASS_USE, 0.8F, 1.0F));
         }

         this.later(10, () -> this.sound(Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 1.5F, 1.0F));
         this.later(15, () -> this.sound(Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 1.2F, 1.0F));
         this.say("\n&8» &2# &aSUCCESSFULLY DOCKED TO ALTAR. &eBEGIN BOOTING SEQUENCE.\n");
         this.ping();
      });
      this.later(64, () -> {
         this.say("\n&8» &2# &2CONTAGION RITUAL TUNED TO &a&n" + this.pretty + "&r&2.\n");
         this.ping();
      });
      this.later(114, () -> {
         int var10001 = this.at.getBlockX();
         this.say("\n&8» &2# &2INPUTTING COORDINATES... &ax" + var10001 + " y" + this.at.getBlockY() + " z" + this.at.getBlockZ() + "\n");
         this.ping();
      });
      this.later(214, () -> {
         this.sound(Sound.BLOCK_CONDUIT_ACTIVATE, 1.0F, 1.0F);
         this.sound(Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.0F, 1.0F);
         this.say("\n&8» &2# &aBOOTING SEQUENCE COMPLETED. &c&lCOMMENCING RITUAL.\n");
         this.ping();
      });
      this.later(224, () -> {
         for(int i = 0; i < 10; ++i) {
            this.later(i, () -> Fx.spawnParticle((World)this.at.getWorld(), Particle.ENCHANT, this.at.clone().add((double)0.0F, (double)1.5F, (double)0.0F), 100, (double)0.0F, (double)0.0F, (double)0.0F, (double)5.0F));
         }

      });
      this.later(244, () -> {
         this.sound(Sound.BLOCK_BEACON_ACTIVATE, 1.0F, 1.0F);
         this.at.getWorld().playSound(this.at, Sound.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.MASTER, 15.0F, 1.0F);
      });
      this.later(274, this::beginRitual);
      this.save();
   }

   private void beginRitual() {
      this.introDone = true;
      int var10001 = this.at.getBlockX();
      this.say("\n&8» &2# &c&lTHE CONTAGION RITUAL HAS BEGUN.&r \n&aRITUAL WILL COMPLETE IN T-MINUS 10 MINUTES.\n\n&6x" + var10001 + " y" + this.at.getBlockY() + " z" + this.at.getBlockZ() + " \n");
      this.ping();
      this.later(100, () -> {
         this.say("\n&8» &2# &e&l!!&r &aOnce the Contagion Ritual is complete, &aall players will be converted to &n" + this.pretty + "&r&a.\n");
         this.ping();
      });
      World w = this.at.getWorld();
      Location top = this.at.clone().add((double)0.0F, (double)15.0F, (double)0.0F);
      Fx.line(this.at.clone().add((double)0.0F, (double)1.0F, (double)0.0F), top, (double)0.25F, (pt) -> Fx.spawnParticle((World)w, Particle.EXPLOSION, pt, 1));
      Fx.spawnParticle((World)w, Particle.EXPLOSION_EMITTER, top, 1);

      for(int i = 0; i < 10; ++i) {
         this.later(i, () -> {
            Fx.spawnParticle((World)w, Particle.SOUL, top, 100, (double)0.0F, (double)0.0F, (double)0.0F, (double)1.0F);
            Fx.spawnParticle((World)w, Particle.SOUL_FIRE_FLAME, top, 100, (double)0.0F, (double)0.0F, (double)0.0F, (double)1.0F);
         });
      }

      this.everyone(Sound.ENTITY_WITHER_DEATH, 15.0F, 0.5F);
      this.everyone(Sound.ENTITY_WITHER_DEATH, 15.0F, 0.7F);
      this.everyone(Sound.ENTITY_WITHER_SPAWN, 15.0F, 0.8F);
      this.everyone(Sound.ENTITY_GENERIC_EXPLODE, 15.0F, 0.5F);
      this.showBar();
      if (this.meModel) {
         ModelEngineHook.play(Bukkit.getEntity(this.huskId), "start_loop");
      }

      this.startLoop();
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
            if (!this.meChecked) {
               this.meChecked = true;
               if (ModelEngineHook.available() && !ModelEngineHook.hasModel(husk)) {
                  ModelEngineHook.apply(husk, "altarsmp_contagion_signal", "start_loop");
               }

               this.meModel = ModelEngineHook.hasModel(husk);
            }

            if (!this.meModel) {
               this.ensureDisplay();
            }

            if (this.tick % 2 == 0 && husk instanceof LivingEntity) {
               LivingEntity le = (LivingEntity)husk;
               double pct = le.getHealth() / (double)1024.0F * (double)100.0F;
               le.customName(this.nameFor(pct));
               le.setFireTicks(0);
               this.updateHealthBar(pct, le.getLocation());
            }

            if (this.tick % 4 == 0) {
               ++this.elapsed;
               if (this.elapsed % 10 == 0) {
                  this.save();
               }

               this.bar.progress(Math.min(1.0F, (float)this.elapsed / 600.0F));
               this.announceProgress();
               if (this.elapsed >= 600) {
                  this.complete();
               }

            }
         } else {
            if (this.at.getWorld().isChunkLoaded(this.at.getBlockX() >> 4, this.at.getBlockZ() >> 4)) {
               this.fail();
            }

         }
      }
   }

   private void announceProgress() {
      String var10000;
      switch (this.elapsed) {
         case 150 -> var10000 = "\n&8» &2# &aTHE CONTAGION RITUAL IS 25% COMPLETE.\n";
         case 300 -> var10000 = "\n&8» &2# &aTHE CONTAGION RITUAL IS 50% COMPLETE.\n";
         case 450 -> var10000 = "\n&8» &2# &aTHE CONTAGION RITUAL IS 75% COMPLETE.\n";
         case 540 -> var10000 = "\n&8» &2# &aTHE CONTAGION RITUAL IS 90% COMPLETE.\n";
         case 570 -> var10000 = "\n&8» &2# &aTHE CONTAGION RITUAL IS 95% COMPLETE. &c&nT-MINUS 30 SECONDS&c.\n";
         case 585 -> var10000 = "\n&8» &2# &c&nT-MINUS 15 SECONDS&c.\n";
         default -> var10000 = null;
      }

      String m = var10000;
      if (m == null && this.elapsed >= 590 && this.elapsed <= 599) {
         int left = 600 - this.elapsed;
         m = "&8» &2# &c&nT-MINUS " + left + (left == 1 ? " SECOND" : " SECONDS") + "&c.";
      }

      if (m != null) {
         this.say(m);
         this.everyone(Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.0F, 0.5F);
      }
   }

   private void complete() {
      String cmd = "altarroles setrole @a " + this.target;
      if (this.plugin.roles() != null && this.plugin.roles().isOn()) {
         Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
      } else {
         this.plugin.getLogger().warning("Contagion Ritual finished but infection is OFF, nobody was converted.");
      }

      this.say("\n&8» &2# &cRITUAL COMPLETE.\n");
      this.everyone(Sound.ENTITY_WITHER_DEATH, 100.0F, 0.5F);
      Fx.spawnParticle((World)this.at.getWorld(), Particle.EXPLOSION_EMITTER, this.at, 1);
      this.cleanup(true);
   }

   private void fail() {
      this.say("\n&8» &2# &cTHE CONTAGION SIGNAL HAS BEEN DESTROYED. &aTHE RITUAL HAS FAILED.\n");
      this.cleanup(false);
   }

   public void cleanup(boolean removeEntity) {
      this.active = false;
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

      Entity tb = this.barId == null ? null : Bukkit.getEntity(this.barId);
      if (tb != null) {
         tb.remove();
      }

      this.huskId = null;
      this.displayId = null;
      this.barId = null;
      File f = this.file();
      if (f.exists()) {
         f.delete();
      }

   }

   public boolean cancel() {
      if (!this.active) {
         return false;
      } else {
         this.cleanup(true);
         return true;
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (this.active && this.huskId != null && e.getEntity().getUniqueId().equals(this.huskId)) {
         if (e.getCause() == DamageCause.SUFFOCATION) {
            e.setCancelled(true);
         } else {
            LivingEntity le = (LivingEntity)e.getEntity();
            World w = le.getWorld();
            w.playSound(le.getLocation(), Sound.ENTITY_IRON_GOLEM_HURT, SoundCategory.HOSTILE, 2.0F, 1.4F);
            w.playSound(le.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, SoundCategory.HOSTILE, 2.0F, 1.4F);
            double after = (le.getHealth() - e.getFinalDamage()) / (double)1024.0F * (double)100.0F;

            for(int threshold : new int[]{75, 50, 25}) {
               if (this.lastPct > (double)threshold && after <= (double)threshold) {
                  this.integrityWarning(le, threshold);
               }
            }

            this.lastPct = after;
         }
      }
   }

   private void integrityWarning(LivingEntity le, int pct) {
      String msg = "\n&8» &2# &cWARNING!! &aContagion Signal is at &n" + pct + "% integrity!" + (pct == 25 ? " \n\n&4&lPROTECT AT ALL COSTS OR THE RITUAL WILL FAIL." : "") + "\n";
      float pitch = pct == 75 ? 1.0F : (pct == 50 ? 0.9F : 0.8F);
      Location l = le.getLocation();

      for(Player p : Bukkit.getOnlinePlayers()) {
         if (p.getWorld().equals(l.getWorld()) && !(p.getLocation().distanceSquared(l) > (double)22500.0F)) {
            p.sendMessage(Text.parse(msg));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, SoundCategory.MASTER, 5.0F, 0.5F);
            p.playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.MASTER, 5.0F, pitch);
         }
      }

      l.getWorld().playSound(l, Sound.BLOCK_CONDUIT_DEACTIVATE, SoundCategory.HOSTILE, 3.0F, 1.0F);

      for(Player p : l.getWorld().getPlayers()) {
         if (!(p.getLocation().distanceSquared(l) > (double)25.0F)) {
            Vector away = p.getLocation().toVector().subtract(l.toVector()).setY(0);
            if (away.lengthSquared() < 1.0E-4) {
               away = new Vector(1, 0, 0);
            }

            p.setVelocity(away.normalize().multiply(1.6).setY(0.8));
         }
      }

   }

   @EventHandler
   public void onDeath(EntityDeathEvent e) {
      if (this.active && this.huskId != null && e.getEntity().getUniqueId().equals(this.huskId)) {
         Location l = e.getEntity().getLocation();
         World w = l.getWorld();
         w.playSound(l, Sound.ENTITY_WITHER_DEATH, SoundCategory.HOSTILE, 5.0F, 1.0F);
         w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 5.0F, 0.5F);
         Fx.spawnParticle((World)w, Particle.EXPLOSION_EMITTER, l, 1);
         e.getDrops().clear();
         e.setDroppedExp(0);
         e.getDrops().add(this.buildItem());
         this.fail();
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      if (this.bar != null) {
         e.getPlayer().showBossBar(this.bar);
      }

   }

   private Component nameFor(double pct) {
      int green = (int)Math.max((double)0.0F, Math.min((double)50.0F, Math.ceil(pct / (double)2.0F)));
      String var10000 = "|".repeat(green);
      return Text.parse("&a" + var10000 + (green < 50 ? "&c" + "|".repeat(50 - green) : ""));
   }

   private void startAmbient() {
      BukkitTask t = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         if (this.active && this.at != null) {
            if (Math.random() < (double)0.25F) {
               this.at.getWorld().playSound(this.at, Sound.BLOCK_CONDUIT_AMBIENT_SHORT, SoundCategory.HOSTILE, 1.5F, 0.9F + (float)Math.random() * 0.2F);
            }

         }
      }, 5L, 5L);
      this.introTasks.add(t);
   }

   private void spawnHealthBar() {
      Location l = this.at.clone().add((double)0.0F, 1.35, (double)0.0F);
      TextDisplay td = (TextDisplay)this.at.getWorld().spawn(l, TextDisplay.class, (e) -> {
         e.text(this.nameFor((double)100.0F));
         e.setBillboard(Billboard.CENTER);
         e.setSeeThrough(false);
         e.setShadowed(false);
         e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
         e.setPersistent(false);
         e.getPersistentDataContainer().set(this.entityKey, PersistentDataType.BYTE, (byte)1);
      });
      this.barId = td.getUniqueId();
   }

   private void updateHealthBar(double pct, Location signal) {
      Entity e = this.barId == null ? null : Bukkit.getEntity(this.barId);
      if (e instanceof TextDisplay td) {
         if (td.isValid()) {
            td.text(this.nameFor(pct));
            if (td.getLocation().distanceSquared(signal.clone().add((double)0.0F, 1.35, (double)0.0F)) > 0.01) {
               td.teleport(signal.clone().add((double)0.0F, 1.35, (double)0.0F));
            }

            return;
         }
      }

      if (this.at != null && this.at.getWorld().isChunkLoaded(this.at.getBlockX() >> 4, this.at.getBlockZ() >> 4)) {
         this.spawnHealthBar();
      }

   }

   private void spawnDisplay() {
      ItemStack model = this.buildItem();
      ItemDisplay d = (ItemDisplay)this.at.getWorld().spawn(this.at.clone().add((double)0.0F, (double)0.5F, (double)0.0F), ItemDisplay.class, (e) -> {
         e.setItemStack(model);
         e.setBillboard(Billboard.FIXED);
         e.setItemDisplayTransform(ItemDisplayTransform.NONE);
         e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.0F, 1.0F, 1.0F), new Quaternionf()));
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

   private void showBar() {
      Component title = Text.parse("&2&l&k||||&r " + this.pretty + "&r&a&l CONTAGION RITUAL &2&l&k||||&r");
      if (this.bar == null) {
         this.bar = BossBar.bossBar(title, Math.min(1.0F, (float)this.elapsed / 600.0F), net.kyori.adventure.bossbar.BossBar.Color.GREEN, Overlay.NOTCHED_20);
      } else {
         this.bar.name(title);
      }

      for(Player p : Bukkit.getOnlinePlayers()) {
         p.showBossBar(this.bar);
      }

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

   private void say(String legacy) {
      Component c = Text.parse(legacy);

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
      return new File(this.plugin.getDataFolder(), "contagion.yml");
   }

   public void save() {
      if (this.active && this.at != null) {
         YamlConfiguration y = new YamlConfiguration();
         y.set("world", this.at.getWorld().getName());
         y.set("x", this.at.getX());
         y.set("y", this.at.getY());
         y.set("z", this.at.getZ());
         y.set("husk", this.huskId == null ? null : this.huskId.toString());
         y.set("target", this.target);
         y.set("pretty", this.pretty);
         y.set("elapsed", this.elapsed);
         y.set("intro-done", this.introDone);

         try {
            y.save(this.file());
         } catch (IOException ex) {
            this.plugin.getLogger().warning("Could not save contagion.yml: " + ex.getMessage());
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
            this.target = y.getString("target", "TRUE_HUMAN");
            this.pretty = y.getString("pretty", "&f&lHUMAN");
            this.elapsed = y.getInt("elapsed", 0);
            this.active = true;
            this.introDone = true;
            this.startAmbient();
            this.showBar();
            this.startLoop();
            this.plugin.getLogger().info("Resumed the Contagion Ritual at " + this.elapsed + "/600s.");
         } else {
            f.delete();
         }
      }
   }

   public void shutdown() {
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

      Entity tb = this.barId == null ? null : Bukkit.getEntity(this.barId);
      if (tb != null) {
         tb.remove();
      }

   }
}
