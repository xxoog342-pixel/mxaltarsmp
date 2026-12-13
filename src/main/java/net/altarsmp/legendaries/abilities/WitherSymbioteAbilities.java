package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.altarsmp.legendaries.util.TickRate;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class WitherSymbioteAbilities {
   public static final String ID = "wither_symbiote";
   private static final String INF_KEY = "symbiote_infection";
   private static final String RAM_KEY = "symbiote_rampage";
   private final AltarSMP plugin;
   private final Map<UUID, Armed> armed = new HashMap();
   private final Map<UUID, Infection> byOwner = new HashMap();
   private final Map<UUID, Infection> byVictim = new HashMap();
   private final Map<UUID, Rampage> rampages = new HashMap();
   private final Map<UUID, BukkitRunnable> overlays = new HashMap();
   private final Map<UUID, Integer> slashCount = new HashMap();
   private final NamespacedKey speedKey;
   private final NamespacedKey healthKey;

   public WitherSymbioteAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.speedKey = new NamespacedKey(plugin, "wither_symbiote_rampage_speed");
      this.healthKey = new NamespacedKey(plugin, "wither_symbiote_rampage_health");
   }

   private Weapon cfg() {
      return this.plugin.weapons().get("wither_symbiote");
   }

   private double d(String k, double def) {
      Weapon w = this.cfg();
      return w == null ? def : w.d(k, def);
   }

   private int i(String k, int def) {
      Weapon w = this.cfg();
      return w == null ? def : w.i(k, def);
   }

   public void shutdown() {
      for(UUID id : new ArrayList(this.armed.keySet())) {
         this.clearArmed(id);
      }

      for(Infection inf : new ArrayList(this.byOwner.values())) {
         this.endInfection(inf);
      }

      for(UUID id : new ArrayList(this.rampages.keySet())) {
         this.clearRampage(id, false);
      }

      for(UUID id : new ArrayList(this.overlays.keySet())) {
         this.stopOverlay(id);
      }

   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      this.clearArmed(id);
      Infection own = (Infection)this.byOwner.get(id);
      if (own != null) {
         this.endInfection(own);
      }

      Infection onMe = (Infection)this.byVictim.get(id);
      if (onMe != null) {
         this.endInfection(onMe);
      }

      this.clearRampage(id, false);
      this.stopOverlay(id);
      this.slashCount.remove(id);
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         Infection inf = (Infection)this.byOwner.get(p.getUniqueId());
         if (inf != null) {
            if (inf.ready) {
               this.detonate(inf);
            } else {
               p.sendMessage("§e§lStill infecting...");
            }

         } else {
            if (p.isSneaking()) {
               this.castRampage(p);
            } else {
               this.castInfection(p);
            }

         }
      }
   }

   public void onMelee(Player p, LivingEntity victim, EntityDamageByEntityEvent e) {
      if (!(e.getFinalDamage() <= (double)0.0F)) {
         float charge = p.getAttackCooldown();
         if (charge >= (float)this.d("infection-required-attack-cooldown", (double)0.5F) && this.armed.containsKey(p.getUniqueId()) && Fx.valid(p, victim) && !this.byVictim.containsKey(victim.getUniqueId())) {
            this.startInfecting(p, victim);
         }

         if (!(charge < (float)this.d("required-attack-cooldown", 0.9))) {
            this.spawnSlash(p);
            Rampage r = (Rampage)this.rampages.get(p.getUniqueId());
            if (r != null) {
               this.rampageHit(p, r);
            }

         }
      }
   }

   public void onDamaged(Player p, EntityDamageEvent e) {
      Rampage r = (Rampage)this.rampages.get(p.getUniqueId());
      if (r != null && !(e.getFinalDamage() <= (double)0.0F)) {
         r.remaining = Math.max(0, r.remaining - Math.max(1, this.i("rampage-hurt-loss-ticks", 20)));
         this.sendRampageBar(p, r);
      }
   }

   private void castInfection(Player p) {
      final UUID id = p.getUniqueId();
      if (!this.armed.containsKey(id) && this.plugin.cooldowns().ready(p, "symbiote_infection")) {
         p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, true, false, true));
         World w = p.getWorld();
         w.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.65F, 0.65F);
         final int ticks = Math.max(1, this.i("infection-armed-ticks", 100));
         final Armed a = new Armed();
         a.bar = BossBar.bossBar(Text.parse("&a&lWither Infection"), 1.0F, Color.GREEN, Overlay.PROGRESS);
         p.showBossBar(a.bar);
         this.armed.put(id, a);
         Location top = p.getLocation().add((double)0.0F, (double)2.0F, (double)0.0F);
         this.inkPulse(top);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (this.armed.containsKey(id)) {
               this.inkPulse(top);
            }

         }, 6L);
         a.task = new BukkitRunnable() {
            int age = 0;

            public void run() {
               Player pl = Bukkit.getPlayer(id);
               if (pl != null && pl.isOnline() && !pl.isDead() && WitherSymbioteAbilities.this.armed.get(id) == a) {
                  ++this.age;
                  a.bar.progress(Math.max(0.0F, 1.0F - (float)this.age / (float)ticks));
                  if (this.age >= ticks) {
                     WitherSymbioteAbilities.this.clearArmed(id);
                     this.cancel();
                  }

               } else {
                  WitherSymbioteAbilities.this.clearArmed(id);
                  this.cancel();
               }
            }
         };
         a.task.runTaskTimer(this.plugin, 1L, 1L);
      }
   }

   private void clearArmed(UUID id) {
      Armed a = (Armed)this.armed.remove(id);
      if (a != null) {
         if (a.task != null) {
            a.task.cancel();
         }

         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.hideBossBar(a.bar);
         }

      }
   }

   private void startInfecting(Player owner, LivingEntity victim) {
      this.clearArmed(owner.getUniqueId());
      final Infection inf = new Infection();
      inf.owner = owner.getUniqueId();
      inf.victim = victim;
      inf.infectTicks = Math.max(1, this.i("infecting-ticks", 80));
      inf.windowTicks = Math.max(1, this.i("detonation-window-ticks", 200));
      inf.ownerBar = BossBar.bossBar(Text.parse("&e&lInfecting.."), 0.0F, Color.YELLOW, Overlay.PROGRESS);
      owner.showBossBar(inf.ownerBar);
      inf.victimBar = BossBar.bossBar(Text.parse("&4&l‼ &c&lINFECTED &4&l‼"), 1.0F, Color.RED, Overlay.PROGRESS);
      this.byOwner.put(inf.owner, inf);
      this.byVictim.put(victim.getUniqueId(), inf);
      this.showVictimBar(inf);
      this.playHitSound(victim.getLocation());
      this.applyEffects(inf, victim, true);
      inf.task = new BukkitRunnable() {
         public void run() {
            WitherSymbioteAbilities.this.tickInfection(inf, this);
         }
      };
      inf.task.runTaskTimer(this.plugin, 1L, 1L);
   }

   private int remainingTicks(Infection inf) {
      return Math.max(1, inf.infectTicks + inf.windowTicks - inf.age);
   }

   private void applyEffects(Infection inf, LivingEntity target, boolean damage) {
      int ticks = this.remainingTicks(inf) + 20;
      target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, ticks, 0, false, true, true));
      target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, ticks, 0, false, true, true));
      if (damage) {
         Player owner = Bukkit.getPlayer(inf.owner);
         target.setNoDamageTicks(0);
         Fx.pierce(target, this.d("infection-initial-damage", 28.6), owner);
         target.setNoDamageTicks(0);
      }

   }

   private void removeEffects(LivingEntity target) {
      target.removePotionEffect(PotionEffectType.GLOWING);
      target.removePotionEffect(PotionEffectType.WEAKNESS);
   }

   private void showVictimBar(Infection inf) {
      if (inf.barViewer != null) {
         inf.barViewer.hideBossBar(inf.victimBar);
      }

      inf.barViewer = null;
      this.clearInfOverlay(inf);
      inf.lastTime = "";
      LivingEntity var3 = inf.victim;
      if (var3 instanceof Player vp) {
         vp.showBossBar(inf.victimBar);
         inf.barViewer = vp;
         inf.overlayViewer = vp;
         inf.border = Bukkit.createWorldBorder();
         inf.border.setSize((double)2000.0F);
         inf.border.setWarningTime(15);
         inf.border.setDamageAmount((double)0.0F);
         inf.border.setDamageBuffer((double)1000.0F);
      }

   }

   private void clearInfOverlay(Infection inf) {
      Player pv = inf.overlayViewer;
      inf.overlayViewer = null;
      inf.border = null;
      if (pv != null && pv.isOnline() && !this.overlays.containsKey(pv.getUniqueId())) {
         pv.setWorldBorder((WorldBorder)null);
      }

   }

   private void updateVictimHud(Infection inf, LivingEntity v) {
      if (v instanceof Player vp) {
         int left = Math.max(0, inf.infectTicks + inf.windowTicks - inf.age);
         String t = String.format(Locale.ROOT, "%.1fs", (double)left / (double)20.0F);
         if (!t.equals(inf.lastTime)) {
            inf.lastTime = t;
            inf.victimBar.name(Text.parse("&4&l‼ &c&lINFECTED &4&l| &c&l" + t + " &4&l‼"));
            vp.sendActionBar(Component.text(t, NamedTextColor.RED));
         }

         if (inf.border != null && !this.overlays.containsKey(vp.getUniqueId())) {
            int ph = inf.age % 24;
            double beat = Math.max((double)0.0F, (double)1.0F - (double)Math.abs(ph) / (double)4.0F) + 0.7 * Math.max((double)0.0F, (double)1.0F - (double)Math.abs(ph - 7) / (double)4.0F);
            double intensity = this.d("infection-overlay-base", 0.05) + this.d("infection-overlay-beat", 0.18) * Math.min((double)1.0F, beat);
            inf.border.setCenter(vp.getLocation());
            inf.border.setWarningDistance((int)((double)1000.0F / ((double)1.0F - Math.min(0.95, intensity))));
            vp.setWorldBorder(inf.border);
         }

      }
   }

   private void tickInfection(Infection inf, BukkitRunnable self) {
      Player owner = Bukkit.getPlayer(inf.owner);
      LivingEntity v = inf.victim;
      if (owner != null && owner.isOnline() && !owner.isDead() && v != null && v.isValid() && !v.isDead()) {
         label60: {
            if (v instanceof Player) {
               Player vp = (Player)v;
               if (!vp.isOnline()) {
                  break label60;
               }
            }

            ++inf.age;
            this.updateVictimHud(inf, v);
            if (inf.age % 8 == 0) {
               this.sparkles(v);
            }

            if (!inf.detonating && inf.age % 4 == 0 && System.currentTimeMillis() >= inf.lockUntil) {
               this.tryPass(inf, owner);
            }

            if (inf.age <= inf.infectTicks) {
               inf.ownerBar.name(Text.parse("&e&lInfecting.."));
               inf.ownerBar.color(Color.YELLOW);
               inf.ownerBar.progress(Math.min(1.0F, (float)inf.age / (float)inf.infectTicks));
               if (inf.age == inf.infectTicks) {
                  inf.ready = true;
               }
            } else {
               inf.ready = true;
               inf.ownerBar.name(Text.parse("&a&lWither Detonation"));
               inf.ownerBar.color(Color.GREEN);
               inf.ownerBar.progress(Math.max(0.0F, 1.0F - (float)(inf.age - inf.infectTicks) / (float)inf.windowTicks));
            }

            inf.victimBar.progress(Math.max(0.0F, Math.min(1.0F, 1.0F - (float)inf.age / (float)(inf.infectTicks + inf.windowTicks))));
            if (inf.age >= inf.infectTicks + inf.windowTicks) {
               this.detonate(inf);
            }

            return;
         }
      }

      this.endInfection(inf);
   }

   private void tryPass(Infection inf, Player owner) {
      LivingEntity from = inf.victim;
      double r = this.d("infection-pass-radius", (double)2.5F);
      Player best = null;
      double bestD = Double.MAX_VALUE;

      for(Entity en : from.getNearbyEntities(r, r, r)) {
         if (en instanceof Player t) {
            if (!t.equals(owner) && !t.equals(from) && Fx.valid(from, t) && !this.byVictim.containsKey(t.getUniqueId())) {
               double dist = t.getLocation().distanceSquared(from.getLocation());
               if (dist < bestD) {
                  bestD = dist;
                  best = t;
               }
            }
         }
      }

      if (best != null) {
         this.removeEffects(from);
         this.byVictim.remove(from.getUniqueId());
         inf.victim = best;
         this.byVictim.put(best.getUniqueId(), inf);
         inf.lockUntil = System.currentTimeMillis() + (long)Math.max(0, this.i("infection-pass-lock-ticks", 40)) * 50L;
         this.showVictimBar(inf);
         this.playHitSound(best.getLocation());
         this.applyEffects(inf, best, true);
         this.sparkles(best);
      }
   }

   private void detonate(Infection inf) {
      if (!inf.detonating) {
         inf.detonating = true;
         int delay = Math.max(0, this.i("infection-detonation-delay-ticks", 10));
         if (delay <= 0) {
            this.explode(inf);
         } else {
            LivingEntity var4 = inf.victim;
            if (var4 instanceof Player) {
               Player vp = (Player)var4;
               if (vp.isOnline()) {
                  inf.slowed = vp;
                  TickRate.set(this.plugin, vp, (float)this.d("infection-detonation-tick-rate", (double)5.0F));
                  vp.getWorld().playSound(vp.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1.0F, 0.5F);
               }
            }

            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               if (this.byOwner.get(inf.owner) == inf) {
                  this.explode(inf);
               }

            }, (long)delay);
         }
      }
   }

   private void explode(Infection inf) {
      if (inf.slowed != null) {
         TickRate.set(this.plugin, inf.slowed, 20.0F);
         inf.slowed = null;
      }

      LivingEntity v = inf.victim;
      Player owner = Bukkit.getPlayer(inf.owner);
      if (v != null && v.isValid() && !v.isDead()) {
         Location at = v.getLocation().add((double)0.0F, Math.max(0.8, v.getHeight()) * 0.55, (double)0.0F);
         this.inkEscape(at, v);
         World w = v.getWorld();
         w.playSound(v.getLocation(), Sound.ENTITY_WITHER_HURT, 1.25F, 0.65F);
         w.playSound(v.getLocation(), Sound.ENTITY_SQUID_SQUIRT, 1.35F, 0.55F);
         v.removePotionEffect(PotionEffectType.GLOWING);
         v.setNoDamageTicks(0);
         Fx.pierce(v, this.d("infection-detonation-damage", (double)12.0F), owner);
         v.setNoDamageTicks(0);
         v.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, Math.max(1, this.i("infection-weakness-ticks", 100)), 0, false, true, true));
      }

      this.endInfection(inf);
      if (v instanceof Player vp) {
         if (vp.isOnline() && !vp.isDead()) {
            this.flashOverlay(vp, this.d("infection-detonation-overlay-peak", 0.9), Math.max(1, this.i("infection-detonation-overlay-ticks", 40)));
         }
      }

      if (owner != null && owner.isOnline()) {
         this.startInfectionCooldown(owner);
      }

   }

   private void endInfection(Infection inf) {
      if (inf.task != null) {
         inf.task.cancel();
      }

      if (inf.slowed != null) {
         TickRate.set(this.plugin, inf.slowed, 20.0F);
         inf.slowed = null;
      }

      this.clearInfOverlay(inf);
      this.byOwner.remove(inf.owner, inf);
      if (inf.victim != null) {
         this.byVictim.remove(inf.victim.getUniqueId(), inf);
         if (inf.victim.isValid()) {
            this.removeEffects(inf.victim);
         }
      }

      Player owner = Bukkit.getPlayer(inf.owner);
      if (owner != null) {
         owner.hideBossBar(inf.ownerBar);
      }

      if (inf.barViewer != null) {
         inf.barViewer.hideBossBar(inf.victimBar);
         inf.barViewer.sendActionBar(Component.empty());
      }

      inf.barViewer = null;
   }

   private void startInfectionCooldown(Player p) {
      Weapon w = this.cfg();
      int ticks = w == null ? 800 : w.ticks("symbiote-infection-cooldown-seconds", (double)40.0F);
      this.plugin.cooldowns().start(p, "symbiote_infection", "&lWither Infection", Color.YELLOW, ticks);
   }

   private void castRampage(Player p) {
      final UUID id = p.getUniqueId();
      if (!this.rampages.containsKey(id) && this.plugin.cooldowns().ready(p, "symbiote_rampage")) {
         this.clearArmed(id);
         final Rampage r = new Rampage();
         r.max = Math.max(20, Math.min(240, this.i("rampage-max-ticks", 240)));
         r.remaining = Math.max(1, Math.min(r.max, this.i("rampage-start-ticks", r.max / 2)));
         r.bar = BossBar.bossBar(Text.parse("&c&lSymbiote Rampage"), 1.0F, Color.RED, Overlay.PROGRESS);
         p.showBossBar(r.bar);
         this.rampages.put(id, r);
         p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 40, 0, true, false, true));
         double hp = Math.max((double)0.0F, this.d("rampage-health-increase", (double)3.0F)) * (double)2.0F;
         AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
         if (mh != null && hp > (double)0.0F) {
            mh.removeModifier(this.healthKey);
            mh.addTransientModifier(new AttributeModifier(this.healthKey, hp, Operation.ADD_NUMBER));
         }

         this.heal(p, Math.max((double)0.0F, this.d("rampage-activation-heal", (double)3.0F)) * (double)2.0F);
         AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
         if (ms != null) {
            ms.removeModifier(this.speedKey);
            ms.addTransientModifier(new AttributeModifier(this.speedKey, this.d("rampage-speed-bonus", (double)0.5F), Operation.ADD_SCALAR));
         }

         this.activationBurst(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F));
         World w = p.getWorld();
         w.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.55F, 1.65F);
         w.playSound(p.getLocation(), Sound.ENTITY_SQUID_SQUIRT, 1.2F, 0.55F);
         this.flashOverlay(p, (double)0.5F, 16);
         this.breakWebs(p);
         this.sendRampageBar(p, r);
         r.task = new BukkitRunnable() {
            public void run() {
               Player pl = Bukkit.getPlayer(id);
               if (pl != null && pl.isOnline() && !pl.isDead() && WitherSymbioteAbilities.this.rampages.get(id) == r) {
                  if (r.remaining <= 0) {
                     this.cancel();
                     WitherSymbioteAbilities.this.clearRampage(id, true);
                     WitherSymbioteAbilities.this.startRampageCooldown(pl);
                  } else {
                     if (r.tick % 2 == 0) {
                        WitherSymbioteAbilities.this.sendRampageBar(pl, r);
                        WitherSymbioteAbilities.this.breakWebs(pl);
                     }

                     if (r.tick % 20 == 0) {
                        WitherSymbioteAbilities.this.drainSaturation(pl);
                     }

                     --r.remaining;
                     ++r.tick;
                  }
               } else {
                  WitherSymbioteAbilities.this.clearRampage(id, false);
                  this.cancel();
               }
            }
         };
         r.task.runTaskTimer(this.plugin, 1L, 1L);
      }
   }

   private void rampageHit(Player p, Rampage r) {
      long lock = (long)Math.max(0, this.i("rampage-hit-bonus-lockout-ticks", 10)) * 50L;
      long now = System.currentTimeMillis();
      if (now - r.lastBonus >= lock) {
         r.lastBonus = now;
         int bars = Math.max(0, this.i("rampage-hit-bonus-bars", 3));
         r.remaining = Math.min(r.max, r.remaining + (int)Math.round((double)r.max / (double)40.0F * (double)bars));
         this.heal(p, Math.max((double)0.0F, this.d("rampage-lifesteal", (double)0.5F)) * (double)2.0F);
         this.sendRampageBar(p, r);
      }
   }

   private void clearRampage(UUID id, boolean exit) {
      Rampage r = (Rampage)this.rampages.remove(id);
      if (r != null) {
         if (r.task != null) {
            r.task.cancel();
         }

         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.hideBossBar(r.bar);
            AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
            if (mh != null) {
               mh.removeModifier(this.healthKey);
               p.setHealth(Math.max((double)1.0F, Math.min(p.getHealth(), mh.getValue())));
            }

            AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
            if (ms != null) {
               ms.removeModifier(this.speedKey);
            }

            p.sendActionBar(Component.empty());
            if (exit && !p.isDead()) {
               this.exitEffects(p);
            }

         }
      }
   }

   private void exitEffects(Player p) {
      World w = p.getWorld();
      w.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1.15F, 0.55F);
      w.playSound(p.getLocation(), Sound.ENTITY_WITHER_HURT, 1.0F, 0.75F);
      this.flashOverlay(p, 0.95, 40);
      int ticks = Math.max(1, this.i("rampage-exit-effect-ticks", 120));
      p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, ticks, 1, true, false, true));
      p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, ticks, 1, true, false, true));
      double total = Math.max((double)0.0F, this.d("rampage-exit-health-loss", (double)3.0F)) * (double)2.0F;
      int hits = Math.max(1, this.i("rampage-exit-damage-ticks", 6));
      double each = total / (double)hits;

      for(int n = 0; n < hits && total > (double)0.0F && !p.isDead() && !(p.getHealth() <= each); ++n) {
         p.setNoDamageTicks(0);
         Fx.hit(p, each, (Entity)null, DamageType.MAGIC);
      }

      p.setNoDamageTicks(0);
   }

   private void startRampageCooldown(Player p) {
      Weapon w = this.cfg();
      int ticks = w == null ? 2400 : w.ticks("symbiote-rampage-cooldown-seconds", (double)120.0F);
      this.plugin.cooldowns().start(p, "symbiote_rampage", "&lSymbiote Rampage", Color.YELLOW, ticks);
   }

   private void heal(Player p, double hp) {
      if (!(hp <= (double)0.0F) && !p.isDead()) {
         AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
         double max = mh == null ? (double)20.0F : mh.getValue();
         p.setHealth(Math.min(max, p.getHealth() + hp));
      }
   }

   private void drainSaturation(Player p) {
      double drain = Math.max((double)0.0F, this.d("rampage-saturation-drain-per-second", (double)0.75F));
      if (!(drain <= (double)0.0F)) {
         p.setSaturation(Math.max(0.0F, p.getSaturation() - (float)drain));
         p.setExhaustion(Math.min(4.0F, p.getExhaustion() + (float)(drain * 0.35)));
      }
   }

   private void breakWebs(Player p) {
      double rad = this.d("rampage-web-break-radius", (double)2.25F);
      int ri = (int)Math.ceil(rad);
      Location c = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
      World w = p.getWorld();

      for(int x = -ri; x <= ri; ++x) {
         for(int y = -ri; y <= ri; ++y) {
            for(int z = -ri; z <= ri; ++z) {
               if (!((double)(x * x + y * y + z * z) > rad * rad)) {
                  Block b = w.getBlockAt(c.getBlockX() + x, c.getBlockY() + y, c.getBlockZ() + z);
                  if (b.getType() == Material.COBWEB) {
                     b.setType(Material.AIR);
                     Fx.spawnParticle((World)w, Particle.BLOCK, b.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F), 6, (double)0.25F, (double)0.25F, (double)0.25F, Material.COBWEB.createBlockData());
                  }
               }
            }
         }
      }

   }

   private void sendRampageBar(Player p, Rampage r) {
      double ratio = r.max <= 0 ? (double)0.0F : Math.max((double)0.0F, Math.min((double)1.0F, (double)r.remaining / (double)r.max));
      p.sendActionBar(meter(ratio));
   }

   private static Component meter(double ratio) {
      int half = 20;
      int total = 40;
      int filled = Math.max(0, Math.min(total, (int)Math.round(ratio * (double)total)));
      int left = Math.min(filled, half);
      int right = Math.max(0, filled - half);
      TextColor c = (TextColor)(ratio > 0.6 ? NamedTextColor.GREEN : (ratio > 0.4 ? NamedTextColor.YELLOW : (ratio > 0.2 ? TextColor.color(255, 127, 0) : NamedTextColor.RED)));
      return ((TextComponent)((TextComponent)((TextComponent)Component.text("|".repeat(left), c, new TextDecoration[]{TextDecoration.BOLD}).append(Component.text("|".repeat(half - left), NamedTextColor.DARK_GRAY, new TextDecoration[]{TextDecoration.BOLD}))).append(Component.text("|", NamedTextColor.GRAY, new TextDecoration[]{TextDecoration.BOLD}))).append(Component.text("|".repeat(right), c, new TextDecoration[]{TextDecoration.BOLD}))).append(Component.text("|".repeat(half - right), NamedTextColor.DARK_GRAY, new TextDecoration[]{TextDecoration.BOLD}));
   }

   private void flashOverlay(Player p, final double peak, final int ticks) {
      final UUID id = p.getUniqueId();
      this.stopOverlay(id);
      final WorldBorder border = Bukkit.createWorldBorder();
      border.setCenter(p.getLocation());
      border.setSize((double)2000.0F);
      border.setWarningTime(15);
      border.setDamageAmount((double)0.0F);
      border.setDamageBuffer((double)1000.0F);
      border.setWarningDistance((int)((double)1000.0F / ((double)1.0F - peak)));
      p.setWorldBorder(border);
      BukkitRunnable t = new BukkitRunnable() {
         int age = 0;

         public void run() {
            Player pl = Bukkit.getPlayer(id);
            ++this.age;
            if (pl != null && pl.isOnline() && this.age < ticks) {
               double intensity = peak * ((double)1.0F - (double)this.age / (double)ticks);
               border.setWarningDistance((int)((double)1000.0F / ((double)1.0F - intensity)));
               pl.setWorldBorder(border);
            } else {
               if (pl != null) {
                  pl.setWorldBorder((WorldBorder)null);
               }

               WitherSymbioteAbilities.this.overlays.remove(id, this);
               this.cancel();
            }
         }
      };
      this.overlays.put(id, t);
      t.runTaskTimer(this.plugin, 1L, 1L);
   }

   private void stopOverlay(UUID id) {
      BukkitRunnable t = (BukkitRunnable)this.overlays.remove(id);
      if (t != null) {
         t.cancel();
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            p.setWorldBorder((WorldBorder)null);
         }

      }
   }

   private void playHitSound(Location l) {
      if (l.getWorld() != null) {
         l.getWorld().playSound(l, Sound.ITEM_TRIDENT_THROW, 2.0F, 2.0F);
      }

   }

   private void spawnSlash(Player p) {
      Location eye = p.getLocation().add((double)0.0F, (double)1.25F, (double)0.0F);
      World world = eye.getWorld();
      this.playHitSound(eye);
      Vector fwd = eye.getDirection().setY(0);
      if (fwd.lengthSquared() < 0.001) {
         fwd = new Vector(0, 0, 1);
      }

      fwd.normalize();
      Vector right = (new Vector(-fwd.getZ(), (double)0.0F, fwd.getX())).normalize();
      Vector up = new Vector(0, 1, 0);
      int n = (Integer)this.slashCount.merge(p.getUniqueId(), 1, Integer::sum);
      double var10000;
      switch (n % 6) {
         case 0 -> var10000 = (double)-28.0F;
         case 1 -> var10000 = (double)18.0F;
         case 2 -> var10000 = (double)-12.0F;
         case 3 -> var10000 = (double)30.0F;
         case 4 -> var10000 = (double)6.0F;
         default -> var10000 = (double)-22.0F;
      }

      double deg = var10000;
      double a = Math.toRadians(deg);
      Vector arc = right.clone().multiply(Math.cos(a)).add(up.clone().multiply(Math.sin(a))).normalize();
      Vector perp = up.clone().multiply(Math.cos(a)).subtract(right.clone().multiply(Math.sin(a))).normalize();
      Location center = eye.clone().add(fwd.clone().multiply(1.05));
      Particle.DustOptions dust = new Particle.DustOptions(org.bukkit.Color.fromRGB(4, 4, 6), 1.25F);
      int pts = 34;

      for(int k = 0; k < pts; ++k) {
         double t = (double)k / (double)(pts - 1);
         double along = -1.8 + t * 3.6;
         double bow = Math.sin(t * Math.PI) * 0.12 - 0.03;
         double fw = Math.sin(t * Math.PI) * 0.62;
         Location l = center.clone().add(arc.clone().multiply(along)).add(perp.clone().multiply(bow)).add(fwd.clone().multiply(fw));
         Fx.spawnParticle((World)world, Particle.DUST, l, 1, 0.012, 0.012, 0.012, dust);
         if (k % 2 == 0 || k > pts - 8) {
            Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, l, 1, 0.018, 0.018, 0.018, 0.012);
         }
      }

   }

   private void inkPulse(final Location base) {
      final World w = base.getWorld();
      if (w != null) {
         final double radius = this.d("infection-circle-radius", (double)5.0F);
         final int points = Math.max(12, this.i("infection-overhead-pulse-points", 28));
         final double speed = this.d("infection-overhead-pulse-speed", 0.14);
         (new BukkitRunnable() {
            int frame = 1;

            public void run() {
               double r = (double)this.frame / (double)5.0F * radius * (double)0.5F;

               for(int k = 0; k < points; ++k) {
                  double ang = (Math.PI * 2D) * (double)k / (double)points;
                  Vector dir = new Vector(Math.cos(ang), (double)0.0F, Math.sin(ang));
                  Location l = base.clone().add(dir.clone().multiply(r));
                  Fx.spawnParticle((World)w, Particle.SQUID_INK, l, 0, dir.getX() * 0.035, 0.02, dir.getZ() * 0.035, speed * (double)6.0F);
                  if (k % 4 == 0) {
                     Fx.spawnParticle((World)w, Particle.SQUID_INK, l.clone().add((double)0.0F, 0.02, (double)0.0F), 0, (double)0.0F, 0.02, (double)0.0F, 0.8);
                  }
               }

               if (++this.frame > 5) {
                  this.cancel();
               }

            }
         }).runTaskTimer(this.plugin, 0L, 2L);
      }
   }

   private void activationBurst(Location l) {
      World w = l.getWorld();
      if (w != null) {
         int count = Math.max(12, this.i("rampage-activation-ink-burst", 72));

         for(int k = 0; k < count; ++k) {
            double ang = (Math.PI * 2D) * (double)k / (double)count;
            Vector v = new Vector(Math.cos(ang) * 0.42, -0.12 + (double)(k % 9) * 0.04, Math.sin(ang) * 0.42);
            Fx.spawnParticle((World)w, Particle.SQUID_INK, l, 0, v.getX(), v.getY(), v.getZ(), 0.8);
         }

         Location above = l.clone().add((double)0.0F, 0.95, (double)0.0F);
         int pts = Math.max(24, this.i("infection-overhead-pulse-points", 56));
         double sp = this.d("infection-overhead-pulse-speed", 0.32);

         for(int k = 0; k < pts; ++k) {
            double ang = (Math.PI * 2D) * (double)k / (double)pts;
            Fx.spawnParticle((World)w, Particle.SQUID_INK, above, 0, Math.cos(ang) * sp, 0.01, Math.sin(ang) * sp, (double)1.0F);
         }

      }
   }

   private void sparkles(LivingEntity v) {
      double h = Math.max(0.8, v.getHeight());
      double wd = Math.max(0.3, v.getWidth());
      Location l = v.getLocation().add((double)0.0F, h * 0.55, (double)0.0F);
      Fx.spawnParticle(v.getWorld(), Particle.SQUID_INK, l, Math.max(1, this.i("infection-marked-ink-particles", 6)), wd * 0.4, h * 0.3, wd * 0.4, 0.006);
   }

   private void inkEscape(Location at, LivingEntity v) {
      final World w = at.getWorld();
      if (w != null) {
         final int streams = 36;
         double rx = Math.max(0.55, v.getWidth() * 1.05);
         double ry = Math.max(0.65, v.getHeight() * 0.45);
         final Vector[] dirs = new Vector[streams];
         final Location[] origins = new Location[streams];

         for(int k = 0; k < streams; ++k) {
            origins[k] = at.clone().add((Math.random() * (double)2.0F - (double)1.0F) * rx * (double)0.5F, (Math.random() * (double)2.0F - (double)1.0F) * ry * (double)0.5F, (Math.random() * (double)2.0F - (double)1.0F) * rx * (double)0.5F);
            Vector d = new Vector(Math.random() * (double)2.0F - (double)1.0F, Math.random() * 1.4 - 0.7, Math.random() * (double)2.0F - (double)1.0F);
            if (d.lengthSquared() < 0.001) {
               d = new Vector(1, 0, 0);
            }

            dirs[k] = d.normalize();
         }

         (new BukkitRunnable() {
            int frame = 0;

            public void run() {
               double t = Math.min((double)1.0F, (double)(this.frame + 1) / (double)18.0F) * (double)3.0F;

               for(int k = 0; k < streams; ++k) {
                  Location l = origins[k].clone().add(dirs[k].clone().multiply(t));
                  Fx.spawnParticle((World)w, Particle.SQUID_INK, l, 0, 0.003, 0.003, 0.003, (double)0.0F);
                  if (this.frame == 0) {
                     Fx.spawnParticle((World)w, Particle.SQUID_INK, origins[k].clone().subtract(dirs[k].clone().multiply(0.24)), 0, 0.002, 0.002, 0.002, (double)0.0F);
                  }
               }

               if (++this.frame >= 18) {
                  this.cancel();
               }

            }
         }).runTaskTimer(this.plugin, 0L, 2L);
      }
   }

   private static final class Armed {
      BossBar bar;
      BukkitRunnable task;
   }

   private static final class Infection {
      UUID owner;
      LivingEntity victim;
      int age;
      int infectTicks;
      int windowTicks;
      boolean ready;
      BossBar ownerBar;
      BossBar victimBar;
      Player barViewer;
      BukkitRunnable task;
      long lockUntil;
      boolean detonating;
      Player slowed;
      Player overlayViewer;
      WorldBorder border;
      String lastTime = "";
   }

   private static final class Rampage {
      int remaining;
      int max;
      int tick;
      long lastBonus;
      BossBar bar;
      BukkitRunnable task;
   }
}
