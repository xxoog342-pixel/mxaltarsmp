package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class AncientBladeAbilities implements Listener {
   public static final String ID = "ancient_blade";
   private static final String CD_PRESENCE = "ancient_presence";
   private static final String CD_WINDOW = "ancient_presence_window";
   private static final String CD_CATACLYSM = "ancient_cataclysm";
   private final AltarSMP plugin;
   private final NamespacedKey playerKillsKey;
   private final NamespacedKey speedKey;
   private final Map<UUID, BukkitTask> presenceWarmups = new HashMap();
   private final Map<UUID, Mark> marks = new HashMap();
   private final Map<UUID, Long> noAbsorptionUntil = new HashMap();
   private final Map<UUID, Long> lastSuppressMessage = new HashMap();
   private final Map<UUID, Long> echoSneakStarts = new HashMap();
   private final Map<UUID, Long> echoCooldowns = new HashMap();
   private final Map<UUID, Long> noFallUntil = new HashMap();
   private final Map<UUID, List<BukkitTask>> cataclysmTasks = new HashMap();
   private final Map<UUID, Integer> swishCounter = new HashMap();
   private final Set<UUID> deepConnection = new HashSet();
   private final Set<List<ChangedBlock>> pendingSculk = new HashSet();
   private BukkitTask passive;
   private static final double[] SWISH_ROLL = new double[]{(double)-28.0F, (double)18.0F, (double)-12.0F, (double)30.0F, (double)6.0F, (double)-22.0F};
   private final Map<UUID, List<BlockDisplay>> catalystDisplays = new HashMap();

   public AncientBladeAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.playerKillsKey = new NamespacedKey(plugin, "ancient_blade_player_kills");
      this.speedKey = new NamespacedKey(plugin, "ancient_blade_deep_connection");
   }

   public void start() {
      this.passive = Bukkit.getScheduler().runTaskTimer(this.plugin, this::passiveTick, 10L, 10L);
   }

   public void shutdown() {
      if (this.passive != null) {
         this.passive.cancel();
      }

      for(UUID id : new ArrayList(this.cataclysmTasks.keySet())) {
         this.clearCataclysm(id);
      }

      for(List<ChangedBlock> l : new ArrayList(this.pendingSculk)) {
         this.restoreSculk(l);
      }

      this.pendingSculk.clear();

      for(UUID id : new ArrayList(this.marks.keySet())) {
         this.clearMark(id);
      }

      for(BukkitTask t : this.presenceWarmups.values()) {
         t.cancel();
      }

      this.presenceWarmups.clear();

      for(UUID id : new ArrayList(this.deepConnection)) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.setDeepConnection(p, false);
         }
      }

      this.deepConnection.clear();
   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      BukkitTask w = (BukkitTask)this.presenceWarmups.remove(id);
      if (w != null) {
         w.cancel();
      }

      this.plugin.cooldowns().cancel(p, "ancient_presence_window", false);
      this.clearCataclysm(id);
      this.clearMark(id);
      this.noAbsorptionUntil.remove(id);
      this.echoSneakStarts.remove(id);
      this.swishCounter.remove(id);
      this.noFallUntil.remove(id);
      this.setDeepConnection(p, false);
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("ancient_blade");
   }

   private double d(String k, double def) {
      Weapon w = this.weapon();
      return w == null ? def : w.d(k, def);
   }

   private int i(String k, int def) {
      Weapon w = this.weapon();
      return w == null ? def : w.i(k, def);
   }

   private boolean b(String k, boolean def) {
      Weapon w = this.weapon();
      return w == null ? def : w.b(k, def);
   }

   private boolean holding(Player p) {
      Weapon h = this.plugin.weapons().held(p);
      return h != null && h.id.equals("ancient_blade");
   }

   public int kills(Player p) {
      return (Integer)p.getPersistentDataContainer().getOrDefault(this.playerKillsKey, PersistentDataType.INTEGER, 0);
   }

   public void setKills(Player p, int k) {
      p.getPersistentDataContainer().set(this.playerKillsKey, PersistentDataType.INTEGER, Math.max(0, k));
      this.refreshLore(p);
   }

   private Map<String, String> placeholders(Player p) {
      return Map.of("%kills%", String.valueOf(this.kills(p)));
   }

   public void refreshLore(Player p) {
      ItemStack hand = p.getInventory().getItemInMainHand();
      Weapon h = this.plugin.weapons().fromItem(hand);
      if (h != null && h.id.equals("ancient_blade")) {
         List<Component> expected = h.loreComponents(this.placeholders(p), List.of());
         List<Component> current = hand.getItemMeta() == null ? null : hand.getItemMeta().lore();
         if (!expected.equals(current)) {
            h.refresh(hand, this.placeholders(p), List.of());
            p.getInventory().setItemInMainHand(hand);
         }
      }
   }

   public void onKill(Player killer, LivingEntity victim) {
      if (victim instanceof Player) {
         int k = this.kills(killer) + 1;
         killer.getPersistentDataContainer().set(this.playerKillsKey, PersistentDataType.INTEGER, k);
         this.refreshLore(killer);
      }
   }

   private boolean unlocked(Player p, String ability, int defKills, String label) {
      int need = this.i(ability + "-required-kills", defKills);
      if (this.kills(p) >= need) {
         return true;
      } else {
         p.sendActionBar(Text.parse("&cYou don't have enough kills"));
         return false;
      }
   }

   private boolean unlockedQuiet(Player p, String ability, int defKills) {
      return this.kills(p) >= this.i(ability + "-required-kills", defKills);
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         if (p.isSneaking()) {
            if (this.cataclysmTasks.containsKey(p.getUniqueId())) {
               if (!this.plugin.cooldowns().ready(p, "ancient_cataclysm")) {
                  return;
               }

               this.clearCataclysm(p.getUniqueId());
            }

            this.castCataclysm(p);
         } else {
            this.castPresence(p);
         }

      }
   }

   public void onMelee(Player p, LivingEntity victim) {
      this.swish(p);
      this.tryConsumePresence(p, victim);
   }

   private void passiveTick() {
      for(Player p : Bukkit.getOnlinePlayers()) {
         this.enforceNoAbsorption(p);
         if (!this.holding(p)) {
            this.setDeepConnection(p, false);
            this.echoSneakStarts.remove(p.getUniqueId());
         } else {
            this.refreshLore(p);
            int k = this.kills(p);
            this.setDeepConnection(p, this.b("deep-connection-enabled", true) && k >= this.i("deep-connection-required-kills", 0) && this.onSculk(p));
            if (this.deepConnection.contains(p.getUniqueId()) && this.b("deep-connection-particles", true)) {
               Fx.spawnParticle((World)p.getWorld(), Particle.BLOCK, p.getLocation().add((double)0.0F, 0.08, (double)0.0F), 16, 0.32, 0.05, 0.32, 0.01, Material.SCULK.createBlockData());
            }

            if (this.b("shift-enabled", true) && k >= this.i("shift-required-kills", 2)) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, this.i("shift-speed-amplifier", 0), true, false, true));
            }

            if (this.b("tightened-grip-enabled", true) && k >= this.i("tightened-grip-required-kills", 4)) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 40, this.i("tightened-grip-strength-amplifier", 1), true, false, true));
            }

            this.echolocation(p, k);
         }
      }

   }

   private boolean onSculk(Player p) {
      Location l = p.getLocation();
      return isSculk(l.clone().subtract((double)0.0F, 0.08, (double)0.0F).getBlock().getType()) || isSculk(l.getBlock().getType());
   }

   private static boolean isSculk(Material m) {
      return m.name().contains("SCULK");
   }

   private void setDeepConnection(Player p, boolean on) {
      AttributeInstance attr = p.getAttribute(Attribute.MOVEMENT_SPEED);
      if (attr != null) {
         UUID id = p.getUniqueId();
         boolean has = attr.getModifier(this.speedKey) != null;
         if (on) {
            if (!has) {
               attr.addTransientModifier(new AttributeModifier(this.speedKey, this.d("deep-connection-speed-bonus", (double)0.25F), Operation.ADD_SCALAR));
            }

            this.deepConnection.add(id);
         } else {
            if (has) {
               attr.removeModifier(this.speedKey);
            }

            this.deepConnection.remove(id);
         }

      }
   }

   private void echolocation(Player p, int kills) {
      UUID id = p.getUniqueId();
      if (this.b("echolocation-enabled", true) && kills >= this.i("echolocation-required-kills", 1) && p.isSneaking() && !this.plugin.regions().blocked(p, "ancient_blade")) {
         long now = System.currentTimeMillis();
         long need = (long)Math.max(1, this.i("echolocation-required-crouch-seconds", 3)) * 1000L;
         long started = (Long)this.echoSneakStarts.computeIfAbsent(id, (k) -> now);
         if (now - started >= need) {
            if (now >= (Long)this.echoCooldowns.getOrDefault(id, 0L)) {
               double radius = this.d("echolocation-radius", (double)24.0F);
               boolean heard = false;

               for(Player other : p.getWorld().getPlayers()) {
                  if (!other.equals(p) && other.getGameMode() != GameMode.SPECTATOR && !(other.getLocation().distanceSquared(p.getLocation()) > radius * radius)) {
                     heard = true;
                     p.playSound(other.getLocation(), Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.85F, 1.15F);
                  }
               }

               if (heard) {
                  this.echoCooldowns.put(id, now + (long)Math.max(1, this.i("echolocation-cooldown-seconds", 3)) * 1000L);
                  this.echoSneakStarts.put(id, now);
                  this.echoSwirl(p);
               }
            }
         }
      } else {
         this.echoSneakStarts.remove(id);
      }
   }

   private void echoSwirl(final Player p) {
      final Particle.DustOptions pale = new Particle.DustOptions(Color.fromRGB(35, 105, 160), 0.55F);
      final Particle.DustOptions mid = new Particle.DustOptions(Color.fromRGB(20, 100, 155), 0.72F);
      final Particle.DustOptions deep = new Particle.DustOptions(Color.fromRGB(10, 55, 120), 0.62F);
      final int maxTicks = Math.max(12, this.i("echolocation-swirl-ticks", 40));
      (new BukkitRunnable() {
         int tick;

         public void run() {
            if (!p.isOnline()) {
               this.cancel();
            } else {
               World w = p.getWorld();
               Location c = p.getLocation().add((double)0.0F, 0.78, (double)0.0F);
               double t = (double)this.tick / (double)maxTicks;
               double eased = (double)1.0F - Math.pow((double)1.0F - t, (double)2.0F);
               double maxR = AncientBladeAbilities.this.d("echolocation-swirl-max-radius", 4.8);
               double radius = Math.max(0.05, maxR * eased);
               int strands = Math.max(2, AncientBladeAbilities.this.i("echolocation-swirl-strands", 4));
               int points = Math.max(7, AncientBladeAbilities.this.i("echolocation-swirl-points", 18));
               double spin = AncientBladeAbilities.this.d("echolocation-spin-speed", 0.12);
               double curl = AncientBladeAbilities.this.d("echolocation-blade-curl", 1.7);
               double hole = AncientBladeAbilities.this.d("echolocation-inner-hole", 0.34);
               double width = AncientBladeAbilities.this.d("echolocation-blade-width", 0.3);
               double base = (double)this.tick * spin;

               for(int s = 0; s < strands; ++s) {
                  double sa = (double)s * Math.PI * (double)2.0F / (double)strands + base;

                  for(int k = 0; k < points; ++k) {
                     double f = (double)k / (double)(points - 1);
                     double r = hole + (radius - hole) * f;
                     double a = sa + Math.pow(f, 1.35) * curl;
                     Vector out = new Vector(Math.cos(a), (double)0.0F, Math.sin(a));
                     Vector side = new Vector(-Math.sin(a), (double)0.0F, Math.cos(a));
                     int layers = (double)k > (double)points * 0.45 ? 2 : 1;

                     for(int ly = 0; ly < layers; ++ly) {
                        double off = width * (0.35 + f * 0.65) * (ly == 0 ? (double)1.0F : -0.6);
                        double bob = Math.sin(f * Math.PI + (double)this.tick * 0.18) * 0.045;
                        Location l = c.clone().add(out.clone().multiply(r)).add(side.clone().multiply(off)).add((double)0.0F, bob, (double)0.0F);
                        Particle.DustOptions o = f > 0.78 ? deep : (k % 2 == 0 ? pale : mid);
                        Fx.spawnParticle((World)w, Particle.DUST, l, 1, 0.002, 0.002, 0.002, (double)0.0F, o);
                     }
                  }
               }

               if (++this.tick >= maxTicks) {
                  this.cancel();
               }

            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void castPresence(Player p) {
      if (this.b("presence-enabled", true)) {
         if (this.unlocked(p, "presence", 3, "Presence")) {
            UUID id = p.getUniqueId();
            if (this.plugin.cooldowns().ready(p, "ancient_presence") && !this.plugin.cooldowns().active(p, "ancient_presence_window") && !this.presenceWarmups.containsKey(id)) {
               int warm = Math.max(1, this.i("presence-warmup-ticks", 40));
               int slow = Math.max(0, this.i("presence-slowness-amplifier", 0));
               p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, warm, slow, true, false, true));
               p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, warm, 0, true, false, true));
               World w = p.getWorld();
               w.playSound(p.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, 0.85F, 0.65F);
               this.presenceFeet(p);
               this.presencePulse(p, 0L);
               this.presencePulse(p, (long)Math.max(1, this.i("presence-second-pulse-delay-ticks", 6)));
               BukkitTask t = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                  this.presenceWarmups.remove(id);
                  if (p.isOnline() && !p.isDead() && this.holding(p)) {
                     this.startPresenceWindow(p);
                  }
               }, (long)warm);
               this.presenceWarmups.put(id, t);
            }
         }
      }
   }

   private void startPresenceWindow(Player p) {
      int window = Math.max(1, this.i("presence-hit-window-ticks", 100));
      p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.55F, 1.65F);
      this.plugin.cooldowns().start(p, "ancient_presence_window", (Component)Text.parse("&a&l\ud83d\udde1 Presence"), net.kyori.adventure.bossbar.BossBar.Color.GREEN, window, () -> this.startPresenceCooldown(p));
   }

   private void startPresenceCooldown(Player p) {
      if (p.isOnline()) {
         this.plugin.cooldowns().start(p, "ancient_presence", "&e&lPresence", net.kyori.adventure.bossbar.BossBar.Color.YELLOW, Math.max(1, this.i("presence-cooldown-seconds", 45)) * 20);
      }
   }

   private void tryConsumePresence(Player p, LivingEntity victim) {
      if (this.plugin.cooldowns().active(p, "ancient_presence_window") && !victim.equals(p)) {
         this.plugin.cooldowns().cancel(p, "ancient_presence_window", false);
         Location from = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
         Location to = victim.getLocation().add((double)0.0F, Math.max(0.6, victim.getHeight() * (double)0.5F), (double)0.0F);
         this.presenceHit(to);
         this.mark(victim);
         this.startPresenceCooldown(p);
      }
   }

   private void mark(final LivingEntity victim) {
      int ticks = Math.max(1, this.i("presence-darkness-ticks", 200));
      victim.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, ticks, 0, true, false, true));
      boolean had = victim.getAbsorptionAmount() > (double)0.0F || victim.hasPotionEffect(PotionEffectType.ABSORPTION);
      victim.removePotionEffect(PotionEffectType.ABSORPTION);
      victim.setAbsorptionAmount((double)0.0F);
      long secs = (long)Math.max(1, this.i("presence-no-absorption-seconds", 10));
      final UUID id = victim.getUniqueId();
      this.noAbsorptionUntil.put(id, System.currentTimeMillis() + secs * 1000L);
      if (had && victim instanceof Player vp) {
         this.suppressedMessage(vp);
      }

      this.clearMark(id);
      final Mark m = new Mark();
      m.until = System.currentTimeMillis() + (long)ticks * 50L;
      if (victim instanceof Player vp) {
         m.bar = BossBar.bossBar(Text.parse("&c&l‼ MARKED ‼"), 1.0F, net.kyori.adventure.bossbar.BossBar.Color.RED, Overlay.PROGRESS);
         vp.showBossBar(m.bar);
      }

      final long start = System.currentTimeMillis();
      m.expire = (new BukkitRunnable() {
         public void run() {
            long now = System.currentTimeMillis();
            if (now < m.until && victim.isValid() && !victim.isDead()) {
               if (m.bar != null) {
                  m.bar.progress(Math.max(0.0F, Math.min(1.0F, (float)(m.until - now) / (float)Math.max(1L, m.until - start))));
               }

            } else {
               AncientBladeAbilities.this.clearMark(id);
            }
         }
      }).runTaskTimer(this.plugin, 2L, 2L);
      this.marks.put(id, m);
      this.markAura(victim, ticks);
   }

   private void clearMark(UUID id) {
      Mark m = (Mark)this.marks.remove(id);
      if (m != null) {
         if (m.expire != null) {
            m.expire.cancel();
         }

         if (m.ring != null) {
            m.ring.cancel();
         }

         if (m.bar != null) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
               p.hideBossBar(m.bar);
            }
         }

      }
   }

   private void markAura(LivingEntity victim, int totalTicks) {
      final UUID id = victim.getUniqueId();
      int interval = Math.max(2, this.i("presence-mark-ring-interval-ticks", 8));
      final int points = Math.max(18, this.i("presence-mark-ring-points", 28));
      final double radius = Math.max(0.2, this.d("presence-mark-ring-radius", 0.55));
      final int loops = Math.max(1, totalTicks / interval);
      Mark m = (Mark)this.marks.get(id);
      BukkitTask t = (new BukkitRunnable() {
         int ran;

         public void run() {
            Entity e = Bukkit.getEntity(id);
            if (e instanceof LivingEntity le) {
               if (le.isValid() && !le.isDead()) {
                  World w = le.getWorld();
                  Location c = le.getLocation().add((double)0.0F, Math.max(0.62, le.getHeight() * 0.52), (double)0.0F);
                  double rot = (double)this.ran * 0.22;

                  for(int k = 0; k < points; ++k) {
                     double a = (Math.PI * 2D) * (double)k / (double)points + rot;
                     Location l = c.clone().add(Math.cos(a) * radius, Math.sin(a * (double)2.0F) * 0.035, Math.sin(a) * radius);
                     AncientBladeAbilities.this.blockParticle(w, l, 2, 0.035, 0.035, 0.035, 0.035, Material.SCULK.createBlockData());
                  }

                  if (++this.ran >= loops) {
                     this.cancel();
                  }

                  return;
               }
            }

            this.cancel();
         }
      }).runTaskTimer(this.plugin, 0L, (long)interval);
      if (m != null) {
         m.ring = t;
      }

   }

   private void enforceNoAbsorption(Player p) {
      Long until = (Long)this.noAbsorptionUntil.get(p.getUniqueId());
      if (until != null) {
         if (System.currentTimeMillis() > until) {
            this.noAbsorptionUntil.remove(p.getUniqueId());
         } else {
            boolean had = p.getAbsorptionAmount() > (double)0.0F || p.hasPotionEffect(PotionEffectType.ABSORPTION);
            p.removePotionEffect(PotionEffectType.ABSORPTION);
            p.setAbsorptionAmount((double)0.0F);
            if (had) {
               this.suppressedMessage(p);
            }

         }
      }
   }

   private boolean noAbsorption(Player p) {
      Long until = (Long)this.noAbsorptionUntil.get(p.getUniqueId());
      return until != null && System.currentTimeMillis() <= until;
   }

   private void suppressedMessage(Player p) {
      long now = System.currentTimeMillis();
      if (now - (Long)this.lastSuppressMessage.getOrDefault(p.getUniqueId(), 0L) >= 2000L) {
         this.lastSuppressMessage.put(p.getUniqueId(), now);
         p.sendMessage(Text.parse("&cYour &fAbsorption &4was suppressed &cby &c&lMARKED&r&c."));
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onPotionEffect(EntityPotionEffectEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         PotionEffect now = e.getNewEffect();
         if (now != null && now.getType() == PotionEffectType.ABSORPTION) {
            if (this.noAbsorption(p)) {
               e.setCancelled(true);
               this.suppressedMessage(p);
            }
         }
      }
   }

   private void presenceFeet(Player p) {
      World w = p.getWorld();
      Location l = p.getLocation().clone();
      l.setY(Math.floor(l.getY()) + 0.06);
      BlockData sculk = Material.SCULK.createBlockData();
      this.blockParticle(w, l, Math.max(18, this.i("presence-activation-sculk-particles", 42)), 0.42, 0.035, 0.42, 0.055, sculk);
      int pts = Math.max(18, this.i("presence-activation-sculk-ring-points", 32));
      double rad = Math.max(0.15, this.d("presence-activation-sculk-ring-radius", 0.85));

      for(int k = 0; k < pts; ++k) {
         double a = (Math.PI * 2D) * (double)k / (double)pts;
         this.blockParticle(w, l.clone().add(Math.cos(a) * rad, 0.02, Math.sin(a) * rad), 2, 0.035, 0.018, 0.035, 0.035, sculk);
      }

   }

   private void presencePulse(Player p, long delay) {
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline()) {
            Location c = p.getLocation().add((double)0.0F, 0.95, (double)0.0F);
            World w = p.getWorld();
            int pts = Math.max(24, this.i("presence-pulse-points", 72));
            double speed = Math.max(0.05, this.d("presence-pulse-speed", 0.38));

            for(int k = 0; k < pts; ++k) {
               double a = (Math.PI * 2D) * (double)k / (double)pts;
               Fx.spawnParticle((World)w, Particle.SOUL, c, 0, Math.cos(a) * speed, 0.015, Math.sin(a) * speed, (double)1.0F);
            }

         }
      }, Math.max(0L, delay));
   }

   private void presenceHit(Location at) {
      World w = at.getWorld();
      if (w != null) {
         Location c = at.clone();
         this.flash(w, c);
         Fx.spawnParticle((World)w, Particle.SONIC_BOOM, c, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         int souls = Math.max(72, this.i("presence-hit-soul-particles", 72));
         double speed = Math.max(0.05, this.d("presence-hit-soul-speed", 0.12));

         for(int k = 0; k < souls; ++k) {
            double a = (Math.PI * 2D) * (double)k / (double)souls;
            double y = -0.24 + (double)(k % 13) * 0.055;
            double sp = speed * (0.78 + (double)(k % 5) * 0.13);
            Fx.spawnParticle((World)w, Particle.SOUL, c, 0, Math.cos(a) * sp, y, Math.sin(a) * sp, 0.68);
         }

         int cloud = Math.max(34, this.i("presence-hit-soul-cloud-particles", 70));
         Fx.spawnParticle(w, Particle.SOUL, c, cloud, 0.62, 0.52, 0.62, 0.045);
         Fx.spawnParticle(w, Particle.SCULK_SOUL, c, Math.max(6, cloud / 7), 0.36, 0.28, 0.36, 0.025);
         w.playSound(c, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9F, 1.15F);
         w.playSound(c, Sound.PARTICLE_SOUL_ESCAPE, 1.05F, 0.78F);
      }
   }

   private void swish(Player p) {
      if (this.b("slash-particles", true)) {
         World w = p.getWorld();
         Location eye = p.getLocation().add((double)0.0F, (double)1.25F, (double)0.0F);
         Vector fwd = eye.getDirection().setY(0);
         if (fwd.lengthSquared() < 0.001) {
            fwd = new Vector(0, 0, 1);
         }

         fwd.normalize();
         Vector right = (new Vector(-fwd.getZ(), (double)0.0F, fwd.getX())).normalize();
         Vector up = new Vector(0, 1, 0);
         int n = (Integer)this.swishCounter.merge(p.getUniqueId(), 1, Integer::sum);
         double roll = Math.toRadians(SWISH_ROLL[n % 6]);
         Vector axis = right.clone().multiply(Math.cos(roll)).add(up.clone().multiply(Math.sin(roll))).normalize();
         Vector lift = up.clone().multiply(Math.cos(roll)).subtract(right.clone().multiply(Math.sin(roll))).normalize();
         Location center = eye.clone().add(fwd.clone().multiply(1.05));
         Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(0, 210, 235), 0.72F);
         int pts = 28;
         w.playSound(eye, Sound.BLOCK_CHAIN_BREAK, 0.75F, 0.85F);

         for(int k = 0; k < pts; ++k) {
            double f = (double)k / (double)(pts - 1);
            double along = -1.8 + f * 3.6;
            double arch = Math.sin(f * Math.PI) * 0.12 - 0.03;
            double bulge = Math.sin(f * Math.PI) * 0.62;
            Location l = center.clone().add(axis.clone().multiply(along)).add(lift.clone().multiply(arch)).add(fwd.clone().multiply(bulge));
            Fx.spawnParticle((World)w, Particle.DUST, l, 1, 0.008, 0.008, 0.008, (double)0.0F, dust);
            if (k % 2 == 0 || k > pts - 8) {
               Fx.spawnParticle((World)w, Particle.ELECTRIC_SPARK, l, 2, 0.035, 0.035, 0.035, 0.035);
            }
         }

      }
   }

   private void castCataclysm(final Player p) {
      if (this.b("cataclysm-enabled", true)) {
         if (this.unlocked(p, "cataclysm", 5, "Unyielding Darkness")) {
            final UUID id = p.getUniqueId();
            if (this.plugin.cooldowns().ready(p, "ancient_cataclysm")) {
               this.clearCataclysm(id);
               this.plugin.cooldowns().start(p, "ancient_cataclysm", "&e&lUnyielding Darkness", net.kyori.adventure.bossbar.BossBar.Color.YELLOW, Math.max(1, this.i("cataclysm-cooldown-seconds", 60)) * 20);
               p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SCULK_SPREAD, 1.1F, 0.85F);
               this.noFall(p);
               p.setVelocity(p.getVelocity().setY(this.d("cataclysm-launch-up-velocity", 1.4)));
               this.launchCircle(p);
               final int lift = Math.max(1, this.i("cataclysm-lift-ticks", 10));
               final int slowFall = Math.max(1, this.i("cataclysm-slow-falling-ticks", 12));
               BukkitTask t = (new BukkitRunnable() {
                  int ticks;

                  public void run() {
                     if (p.isOnline() && !p.isDead()) {
                        AncientBladeAbilities.this.liftTrail(p);
                        if (this.ticks >= lift) {
                           p.setVelocity(new Vector(0, 0, 0));
                           p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, slowFall, 0, true, false, false));
                        }

                        ++this.ticks;
                        if (this.ticks >= lift) {
                           p.removePotionEffect(PotionEffectType.SLOW_FALLING);

                           try {
                              AncientBladeAbilities.this.launchCatalyst(p);
                           } catch (RuntimeException ex) {
                              AncientBladeAbilities.this.plugin.getLogger().warning("Ancient Blade: could not launch the Sculk Catalyst: " + ex.getMessage());
                              AncientBladeAbilities.this.plugin.cooldowns().cancel(p, "ancient_cataclysm", false);
                              AncientBladeAbilities.this.clearCataclysm(id);
                           }

                           this.cancel();
                        }

                     } else {
                        AncientBladeAbilities.this.clearCataclysm(id);
                        this.cancel();
                     }
                  }
               }).runTaskTimer(this.plugin, 0L, 1L);
               this.track(id, t);
            }
         }
      }
   }

   private void track(UUID id, BukkitTask t) {
      List<BukkitTask> l = (List)this.cataclysmTasks.computeIfAbsent(id, (k) -> new ArrayList());
      l.removeIf(BukkitTask::isCancelled);
      l.add(t);
   }

   private void clearCataclysm(UUID id) {
      List<BukkitTask> l = (List)this.cataclysmTasks.remove(id);
      if (l != null) {
         for(BukkitTask t : l) {
            t.cancel();
         }
      }

      List<BlockDisplay> ds = (List)this.catalystDisplays.remove(id);
      if (ds != null) {
         for(BlockDisplay d : ds) {
            Fx.remove(d);
         }
      }

   }

   private void dropCatalyst(UUID id, BlockDisplay d) {
      Fx.remove(d);
      List<BlockDisplay> ds = (List)this.catalystDisplays.get(id);
      if (ds != null) {
         ds.remove(d);
         if (ds.isEmpty()) {
            this.catalystDisplays.remove(id);
         }
      }

   }

   private void noFall(Player p) {
      long ticks = (long)Math.max(1, this.i("cataclysm-fall-damage-immunity-ticks", 180));
      this.noFallUntil.put(p.getUniqueId(), System.currentTimeMillis() + ticks * 50L);
      p.setFallDistance(0.0F);
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onFall(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         if (e.getCause() == DamageCause.FALL) {
            Long until = (Long)this.noFallUntil.get(p.getUniqueId());
            if (until != null && System.currentTimeMillis() <= until) {
               e.setCancelled(true);
            }

            return;
         }
      }

   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.cleanup(e.getPlayer());
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent e) {
      this.cleanup(e.getEntity());
   }

   private void liftTrail(Player p) {
      Location l = p.getLocation().clone();
      l.setY(Math.floor(l.getY()));
      this.blockParticle(p.getWorld(), l.add((double)0.0F, 0.05, (double)0.0F), 18, 0.55, 0.02, 0.55, 0.01, Material.SCULK.createBlockData());
   }

   private void launchCircle(final Player p) {
      final World w = p.getWorld();
      final Location center = p.getLocation().clone();
      center.setY(Math.floor(center.getY()) + 0.08);
      final double maxR = this.d("cataclysm-launch-circle-radius", 4.6);
      BukkitTask t = (new BukkitRunnable() {
         int frame;

         public void run() {
            if (!p.isOnline()) {
               this.cancel();
            } else {
               double r = Math.max(0.08, maxR * (double)this.frame / (double)9.0F);
               int pts = Math.max(24, (int)(r * (double)20.0F));

               for(int k = 0; k < pts; ++k) {
                  double a = (Math.PI * 2D) * (double)k / (double)pts;
                  Fx.spawnParticle((World)w, Particle.BLOCK, center.clone().add(Math.cos(a) * r, (double)0.0F, Math.sin(a) * r), 2, 0.04, 0.02, 0.04, 0.03, Material.SCULK.createBlockData());
               }

               if (++this.frame >= 10) {
                  this.cancel();
               }

            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
      this.track(p.getUniqueId(), t);
   }

   private void launchCatalyst(Player p) {
      final World w = p.getWorld();
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection();
      if (dir.lengthSquared() < 0.001) {
         dir = new Vector(0, 0, 1);
      }

      dir.normalize();
      final Vector direction = dir.clone();
      double spawnDist = 1.35;
      RayTraceResult blocked = w.rayTraceBlocks(eye, direction, spawnDist, FluidCollisionMode.NEVER, true);
      if (blocked != null && blocked.getHitPosition() != null) {
         spawnDist = Math.max(0.2, blocked.getHitPosition().distance(eye.toVector()) - 0.3);
      }

      final Location spawn = eye.clone().add(direction.clone().multiply(spawnDist));
      face(spawn, direction);
      this.cyanFlash(w, spawn);
      w.playSound(spawn, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8F, 0.7F);
      p.swingMainHand();
      this.knockShooterBack(p, direction);
      this.noFall(p);
      final BlockDisplay display = null;

      try {
         display = (BlockDisplay)w.spawn(spawn, BlockDisplay.class, (bd) -> {
            bd.setBlock(Material.SCULK_CATALYST.createBlockData());
            bd.setTransformation(this.catalystTransform(0));
            bd.setPersistent(false);
            bd.setInterpolationDelay(0);
            bd.setInterpolationDuration(1);
            bd.setTeleportDuration(0);
         });
         Fx.track(display);
         ((List)this.catalystDisplays.computeIfAbsent(p.getUniqueId(), (k) -> new ArrayList())).add(display);
      } catch (RuntimeException ex) {
         this.plugin.getLogger().warning("Ancient Blade: could not spawn the catalyst display (flying as particles only): " + String.valueOf(ex));
      }

      final double speed = this.d("cataclysm-throw-speed", 1.15);
      final double gravity = this.d("cataclysm-projectile-gravity", 0.012);
      final int maxTicks = Math.max(20, this.i("cataclysm-projectile-max-ticks", 240));
      final UUID owner = p.getUniqueId();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.dropCatalyst(owner, display), (long)maxTicks + 60L);
      BukkitTask t = (new BukkitRunnable() {
         final Location current = spawn.clone();
         final Vector velocity = direction.clone().multiply(speed);
         int ticks;

         public void run() {
            try {
               this.step();
            } catch (RuntimeException ex) {
               AncientBladeAbilities.this.plugin.getLogger().warning("Ancient Blade: Unyielding Darkness projectile failed: " + String.valueOf(ex));
               AncientBladeAbilities.this.dropCatalyst(owner, display);
               AncientBladeAbilities.this.clearCataclysm(owner);
               this.cancel();
            }

         }

         private void step() {
            Player pl = Bukkit.getPlayer(owner);
            if (pl != null && pl.isOnline()) {
               Location before = this.current.clone();
               this.velocity.setY(this.velocity.getY() - gravity);
               Location next = this.current.clone().add(this.velocity);
               Location hit = AncientBladeAbilities.this.traceImpact(this.current, next, pl, this.ticks < 3);
               this.current.add(this.velocity);
               if (hit == null && !w.isChunkLoaded(this.current.getBlockX() >> 4, this.current.getBlockZ() >> 4)) {
                  hit = before;
               } else if (hit == null && (this.ticks > maxTicks || this.current.getY() <= (double)(w.getMinHeight() + 2))) {
                  hit = AncientBladeAbilities.this.nearestSolidFloor(this.current);
               }

               Location pos = hit != null ? hit : this.current.clone();
               AncientBladeAbilities.face(pos, this.velocity);
               if (display != null && display.isValid()) {
                  display.teleport(pos);
                  display.setTransformation(AncientBladeAbilities.this.catalystTransform(this.ticks));
                  display.setInterpolationDelay(0);
                  display.setInterpolationDuration(1);
               }

               AncientBladeAbilities.this.catalystTrail(w, before, pos);
               if (hit != null) {
                  AncientBladeAbilities.this.dropCatalyst(owner, display);
                  AncientBladeAbilities.this.detonate(pos.clone(), pl);
                  this.cancel();
               } else {
                  ++this.ticks;
               }
            } else {
               AncientBladeAbilities.this.dropCatalyst(owner, display);
               AncientBladeAbilities.this.clearCataclysm(owner);
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
      this.track(owner, t);
   }

   private void knockShooterBack(Player p, Vector dir) {
      Vector h = dir.clone().setY(0);
      if (h.lengthSquared() < 0.001) {
         h = p.getLocation().getDirection().setY(0);
      }

      if (h.lengthSquared() < 0.001) {
         h = new Vector(0, 0, 1);
      }

      h.normalize().multiply(-this.d("cataclysm-throw-knockback-horizontal", 0.62));
      h.setY(this.d("cataclysm-throw-knockback-vertical", 0.18));
      p.setVelocity(h);
      p.setFallDistance(0.0F);
   }

   private static void face(Location l, Vector v) {
      double h = Math.sqrt(v.getX() * v.getX() + v.getZ() * v.getZ());
      l.setYaw((float)Math.toDegrees(Math.atan2(-v.getX(), v.getZ())));
      l.setPitch((float)Math.toDegrees(-Math.atan2(v.getY(), h)));
   }

   private Transformation catalystTransform(int tick) {
      float spin = (float)Math.toRadians((double)tick * this.d("cataclysm-projectile-spin-degrees", (double)22.0F));
      float scale = (float)this.d("cataclysm-projectile-display-scale", 1.35);
      Quaternionf rot = (new Quaternionf()).rotateX(spin);
      Vector3f off = new Vector3f(scale * 0.5F, scale * 0.5F, scale * 0.5F);
      rot.transform(off);
      off.negate();
      return new Transformation(off, rot, new Vector3f(scale, scale, scale), new Quaternionf());
   }

   private Location traceImpact(Location from, Location to, Player owner, boolean blocksOnly) {
      World w = from.getWorld();
      if (w == null) {
         return null;
      } else {
         Vector delta = to.toVector().subtract(from.toVector());
         double len = delta.length();
         if (len <= 0.05) {
            return null;
         } else {
            Vector dir = delta.normalize();
            RayTraceResult blocks = w.rayTraceBlocks(from, dir, len, FluidCollisionMode.NEVER, true);
            RayTraceResult ents = blocksOnly ? null : w.rayTraceEntities(from, dir, len, 0.85, (en) -> en instanceof LivingEntity && Fx.valid(owner, en));
            Location bl = blocks != null && blocks.getHitPosition() != null ? blocks.getHitPosition().toLocation(w).add((double)0.0F, 0.08, (double)0.0F) : null;
            Location el = ents != null && ents.getHitPosition() != null ? ents.getHitPosition().toLocation(w).add((double)0.0F, 0.08, (double)0.0F) : null;
            if (bl == null) {
               return el;
            } else if (el == null) {
               return bl;
            } else {
               return el.distanceSquared(from) < bl.distanceSquared(from) ? el : bl;
            }
         }
      }
   }

   private Location nearestSolidFloor(Location l) {
      World w = l.getWorld();
      if (w == null) {
         return l;
      } else {
         int x = l.getBlockX();
         int z = l.getBlockZ();

         for(int y = Math.min(l.getBlockY(), w.getMaxHeight() - 1); y >= w.getMinHeight(); --y) {
            if (w.getBlockAt(x, y, z).getType().isSolid()) {
               return new Location(w, l.getX(), (double)y + 1.05, l.getZ());
            }
         }

         return l;
      }
   }

   private void catalystTrail(World w, Location a, Location b) {
      Vector delta = b.toVector().subtract(a.toVector());
      double len = delta.length();
      if (!(len <= 0.02)) {
         double step = Math.max(0.04, this.d("cataclysm-trail-step", 0.22));
         Vector s = delta.normalize().multiply(step);
         Location l = a.clone();
         BlockData sculk = Material.SCULK.createBlockData();
         int c1 = Math.max(1, this.i("cataclysm-trail-sculk-count", 5));
         int c2 = Math.max(1, this.i("cataclysm-trail-extra-sculk-count", 3));
         int souls = Math.max(0, this.i("cataclysm-trail-soul-count", 6));

         for(double walked = (double)0.0F; walked < len; walked += step) {
            this.blockParticle(w, l, c1, 0.18, 0.18, 0.18, 0.06, sculk);
            this.blockParticle(w, l, c2, 0.12, 0.12, 0.12, 0.04, sculk);
            Location up = l.clone().add((double)0.0F, 0.08, (double)0.0F);
            Fx.spawnParticle(w, Particle.SOUL, up, souls, 0.09, 0.09, 0.09, 0.025);
            Fx.spawnParticle((World)w, Particle.SOUL, up, 0, s.getX() * 0.55, 0.02, s.getZ() * 0.55, 0.18);
            l.add(s);
         }

      }
   }

   private void detonate(Location at, Player owner) {
      World w = at.getWorld();
      if (w == null) {
         this.clearCataclysm(owner.getUniqueId());
      } else {
         this.cyanFlash(w, at);
         Location ground = at.clone();

         for(int y = at.getBlockY(); y >= w.getMinHeight(); --y) {
            if (w.getBlockAt(at.getBlockX(), y, at.getBlockZ()).getType().isSolid()) {
               ground = new Location(w, at.getX(), (double)y + (double)1.0F, at.getZ());
               break;
            }
         }

         this.blockParticle(w, ground, this.i("cataclysm-impact-catalyst-particles", 80), 0.65, 0.45, 0.65, 0.22, Material.SCULK_CATALYST.createBlockData());
         this.blockParticle(w, ground, this.i("cataclysm-impact-sculk-particles", 55), 0.55, 0.35, 0.55, 0.18, Material.SCULK.createBlockData());
         w.playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.25F, 0.8F);

         try {
            this.spreadSculk(at, this.i("cataclysm-sculk-radius", 5));
            this.impactDamage(at, owner);
         } catch (RuntimeException ex) {
            this.plugin.getLogger().warning("Ancient Blade: Unyielding Darkness impact failed: " + String.valueOf(ex));
         }

         this.splits(at, owner);
      }
   }

   private void impactDamage(Location at, Player owner) {
      double dmg = this.d("cataclysm-damage", (double)40.0F);
      double r = this.d("cataclysm-damage-radius", (double)6.0F);

      for(Entity e : at.getWorld().getNearbyEntities(at, r, r, r)) {
         if (e instanceof LivingEntity le) {
            if (Fx.valid(owner, le) && !(le.getLocation().distanceSquared(at) > r * r)) {
               le.setNoDamageTicks(0);
               Fx.pierce(le, dmg, owner);
               le.setNoDamageTicks(0);
            }
         }
      }

   }

   private void spreadSculk(Location at, int radius) {
      World w = at.getWorld();
      if (w != null) {
         int floorY = at.getBlockY();

         for(int y = at.getBlockY(); y >= w.getMinHeight(); --y) {
            if (w.getBlockAt(at.getBlockX(), y, at.getBlockZ()).getType().isSolid()) {
               floorY = y;
               break;
            }
         }

         List<ChangedBlock> changed = new ArrayList();
         int r2 = radius * radius;

         for(int dx = -radius; dx <= radius; ++dx) {
            for(int dz = -radius; dz <= radius; ++dz) {
               if (dx * dx + dz * dz <= r2) {
                  for(int y = floorY + 1; y >= floorY - 4; --y) {
                     Block b = w.getBlockAt(at.getBlockX() + dx, y, at.getBlockZ() + dz);
                     if (b.getType().isSolid() && canBecomeSculk(b)) {
                        changed.add(new ChangedBlock(b, b.getBlockData()));
                        b.setType(Material.SCULK, false);
                        this.blockParticle(w, b.getLocation().add((double)0.5F, 1.05, (double)0.5F), 10, 0.34, 0.08, 0.34, 0.04, Material.SCULK.createBlockData());
                        break;
                     }
                  }
               }
            }
         }

         long restore = (long)this.d("cataclysm-sculk-restore-ticks", (double)100.0F);
         if (!changed.isEmpty()) {
            this.pendingSculk.add(changed);
            if (restore > 0L) {
               Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                  if (this.pendingSculk.remove(changed)) {
                     this.restoreSculk(changed);
                  }

               }, restore);
            }
         }
      }
   }

   private static boolean canBecomeSculk(Block b) {
      Material m = b.getType();
      if (m != Material.BEDROCK && m != Material.BARRIER && m != Material.COMMAND_BLOCK && m != Material.CHAIN_COMMAND_BLOCK && m != Material.REPEATING_COMMAND_BLOCK && m != Material.STRUCTURE_BLOCK && m != Material.JIGSAW && m != Material.END_PORTAL_FRAME && m != Material.SPAWNER) {
         return !(b.getState() instanceof TileState);
      } else {
         return false;
      }
   }

   private void restoreSculk(List<ChangedBlock> list) {
      for(ChangedBlock c : list) {
         if (c.block().getType() == Material.SCULK) {
            c.block().setBlockData(c.previous(), false);
         }
      }

   }

   private void splits(final Location impact, final Player owner) {
      UUID id = owner.getUniqueId();
      int count = Math.max(1, this.i("cataclysm-split-count", 10));
      final int steps = Math.max(1, this.i("cataclysm-split-steps", 18));
      final double radius = this.d("cataclysm-split-radius", (double)8.0F);
      List<Vector> dirs = new ArrayList();

      for(int k = 0; k < count; ++k) {
         double a = (Math.PI * 2D) * (double)k / (double)count;
         final Vector dir = (new Vector(Math.cos(a), 0.08, Math.sin(a))).normalize();
         dirs.add(dir.clone());
         final World w = impact.getWorld();
         BukkitTask t = (new BukkitRunnable() {
            Location previous = AncientBladeAbilities.this.snapToGround(impact.clone(), w);
            int step;

            public void run() {
               if (w == null) {
                  this.cancel();
               } else {
                  double f = (double)this.step / (double)steps;
                  Location target = AncientBladeAbilities.this.snapToGround(impact.clone().add(dir.clone().multiply(f * radius)), w);
                  AncientBladeAbilities.this.splitSegment(w, this.previous, target);
                  this.previous = target;
                  if (++this.step > steps) {
                     AncientBladeAbilities.this.splitBurst(w, target, owner);
                     this.cancel();
                  }

               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
         this.track(id, t);
      }

      long clusterAt = (long)(steps + Math.max(0, this.i("cataclysm-split-cluster-delay-ticks", 6)));
      this.track(id, Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         World w = impact.getWorld();
         if (w != null) {
            for(Vector dir : dirs) {
               this.afterburst(w, this.snapToGround(impact.clone().add(dir.clone().multiply(radius)), w), dir, owner);
            }

         }
      }, clusterAt));
   }

   private Location snapToGround(Location l, World w) {
      int x = l.getBlockX();
      int z = l.getBlockZ();

      for(int y = Math.min(l.getBlockY() + 4, w.getMaxHeight() - 1); y >= w.getMinHeight(); --y) {
         if (w.getBlockAt(x, y, z).getType().isSolid()) {
            return new Location(w, l.getX(), (double)y + (double)1.0F, l.getZ());
         }
      }

      return l.clone().add((double)0.0F, 0.08, (double)0.0F);
   }

   private void splitSegment(World w, Location a, Location b) {
      Vector delta = b.toVector().subtract(a.toVector());
      double len = delta.length();
      if (!(len <= 0.01)) {
         double step = Math.max(0.04, this.d("cataclysm-split-trail-step", 0.16));
         Vector dir = delta.clone().normalize();
         Vector s = dir.clone().multiply(step);
         Vector side = new Vector(-dir.getZ(), (double)0.0F, dir.getX());
         if (side.lengthSquared() < 0.001) {
            side = new Vector(1, 0, 0);
         }

         side.normalize();
         double freq = this.d("cataclysm-split-trail-twist-frequency", 7.2);
         double amp = this.d("cataclysm-split-trail-twist-amplitude", 0.42);
         BlockData sculk = Material.SCULK.createBlockData();
         Location l = a.clone();
         double phase = (double)0.0F;

         for(double walked = (double)0.0F; walked < len; walked += step) {
            for(int k = 0; k < 2; ++k) {
               double a2 = phase * freq + (double)k * Math.PI;
               double off = Math.sin(a2) * amp;
               double lift = Math.max(0.02, Math.cos(a2) * 0.12 + 0.08);
               this.blockParticle(w, l.clone().add(side.clone().multiply(off)).add((double)0.0F, lift, (double)0.0F), 4, 0.055, 0.09, 0.055, 0.055, sculk);
            }

            l.add(s);
            phase += step;
         }

      }
   }

   private void afterburst(World w, Location at, Vector dir, Player owner) {
      Vector side = new Vector(-dir.getZ(), (double)0.0F, dir.getX());
      if (side.lengthSquared() < 0.001) {
         side = new Vector(1, 0, 0);
      }

      side.normalize();
      this.splitBurst(w, at, owner);
      this.splitBurst(w, at.clone().add(dir.clone().multiply(0.55)), owner);
      this.splitBurst(w, at.clone().add(side.clone().multiply(0.48)), owner);
      this.splitBurst(w, at.clone().add(side.clone().multiply(-0.48)), owner);
   }

   private void splitBurst(World w, Location at, Player owner) {
      this.cyanFlash(w, at);
      Location c = at.clone().add((double)0.0F, 0.28, (double)0.0F);
      int sonic = Math.max(1, this.i("cataclysm-split-burst-sonic-count", 5));

      for(int k = 0; k < sonic; ++k) {
         Fx.spawnParticle((World)w, Particle.SONIC_BOOM, c.clone().add((double)0.0F, (double)k * 0.18, (double)0.0F), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
      }

      this.blockParticle(w, c, this.i("cataclysm-split-burst-sculk-particles", 36), 0.32, 0.18, 0.32, 0.09, Material.SCULK.createBlockData());
      int scatter = Math.max(0, this.i("cataclysm-split-scatter-particles", 16));
      double sr = this.d("cataclysm-split-scatter-radius", (double)1.0F);

      for(int k = 0; k < scatter; ++k) {
         double a = Math.random() * Math.PI * (double)2.0F;
         double r = Math.random() * sr;
         Location l = c.clone().add(Math.cos(a) * r, (double)0.0F, Math.sin(a) * r);
         this.blockParticle(w, l, 2, 0.04, (double)0.0F, 0.04, 0.03, Material.SCULK.createBlockData());
         Fx.spawnParticle((World)w, Particle.SOUL, l.clone().add((double)0.0F, 0.05, (double)0.0F), 1, 0.04, (double)0.0F, 0.04, 0.01);
      }

      double dmg = this.d("cataclysm-split-damage", (double)3.0F);
      double r = this.d("cataclysm-split-damage-radius", 1.6);

      for(Entity e : w.getNearbyEntities(c, r, r, r)) {
         if (e instanceof LivingEntity le) {
            if (Fx.valid(owner, le) && !(le.getLocation().distanceSquared(c) > r * r)) {
               le.setNoDamageTicks(0);
               Fx.pierce(le, dmg, owner);
               le.setNoDamageTicks(0);
            }
         }
      }

      w.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 0.42F, 1.72F);
      w.playSound(c, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.34F, 1.55F);
   }

   private void cyanFlash(World w, Location at) {
      Location l = at.clone().add((double)0.0F, 0.55, (double)0.0F);
      this.flash(w, l);
      this.flash(w, l.clone().add((double)0.0F, 0.45, (double)0.0F));
   }

   private void flash(World w, Location l) {
      try {
         Fx.spawnParticle((World)w, Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, Color.fromRGB(0, 255, 255));
      } catch (RuntimeException var4) {
         Fx.spawnParticle((World)w, Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
      }

   }

   private void blockParticle(World w, Location l, int count, double dx, double dy, double dz, double speed, BlockData data) {
      Fx.spawnParticle((World)w, Particle.BLOCK, l, count, dx, dy, dz, speed, data);
   }

   private static record ChangedBlock(Block block, BlockData previous) {
   }

   private static final class Mark {
      long until;
      BossBar bar;
      BukkitTask ring;
      BukkitTask expire;
   }
}
