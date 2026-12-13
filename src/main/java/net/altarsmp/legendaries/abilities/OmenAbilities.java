package net.altarsmp.legendaries.abilities;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class OmenAbilities implements Listener {
   private static final String VAULT = "omen_vault";
   private static final String CONJ = "omen_conjuring";
   private static final String CONJ_CD = "omen_conjuring_cd";
   private static final int WIND_LOCK_TICKS = 1000000;
   private static final Particle COPPER = Particle.valueOf("COPPER_FIRE_FLAME");
   private static final Particle SOUL;
   private static final Particle WISP;
   private static final Particle OMINOUS_WISP;
   private static final NamespacedKey SPEED_KEY;
   private final AltarSMP plugin;
   private final Map<UUID, Field> fields = new HashMap();
   private final Map<UUID, Tether> tethers = new HashMap();
   private final Map<UUID, Long> shotReadyAt = new HashMap();
   private final Map<UUID, BukkitTask> conjTasks = new HashMap();
   private final Map<UUID, Integer> conjLevel = new HashMap();
   private final Map<UUID, BukkitTask> speedTasks = new HashMap();

   private static Particle part(String name, Particle fallback) {
      try {
         return Particle.valueOf(name);
      } catch (NoSuchFieldError | IllegalArgumentException var3) {
         return fallback;
      }
   }

   public OmenAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
   }

   public boolean isTethered(Player p) {
      return this.tethers.containsKey(p.getUniqueId());
   }

   public void shutdown() {
      for(Field f : new ArrayList(this.fields.values())) {
         this.endField(f, false);
      }

      for(UUID id : new ArrayList(this.tethers.keySet())) {
         Player p = this.plugin.getServer().getPlayer(id);
         if (p != null) {
            this.release(p);
         }
      }

      for(BukkitTask t : this.conjTasks.values()) {
         t.cancel();
      }

      for(BukkitTask t : this.speedTasks.values()) {
         t.cancel();
      }

      this.conjTasks.clear();
      this.speedTasks.clear();
      this.fields.clear();
      this.tethers.clear();
   }

   public void onSwap(Player p, Weapon w) {
      if (p.isSneaking()) {
         this.conjure(p, w);
      } else {
         this.vaultOmen(p, w);
      }

   }

   @EventHandler
   public void onLeftClick(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            Player p = e.getPlayer();
            Weapon w = this.plugin.weapons().held(p);
            if (w != null && w.id.equals("omen") && this.conjuringActive(p)) {
               this.fireProjectile(p, w, (LivingEntity)null);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPreAttack(PrePlayerAttackEntityEvent e) {
      Player p = e.getPlayer();
      Entity var4 = e.getAttacked();
      if (var4 instanceof LivingEntity victim) {
         if (!p.isHandRaised()) {
            Weapon w = this.plugin.weapons().held(p);
            if (w != null && w.id.equals("omen") && this.conjuringActive(p)) {
               e.setCancelled(true);
               if (Fx.valid(p, victim)) {
                  this.fireProjectile(p, w, victim);
               }

            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onMelee(EntityDamageByEntityEvent e) {
      if (!Fx.internal()) {
         if (e.getCause() == DamageCause.ENTITY_ATTACK) {
            Entity var4 = e.getDamager();
            if (var4 instanceof Player) {
               Player p = (Player)var4;
               var4 = e.getEntity();
               if (var4 instanceof LivingEntity) {
                  LivingEntity victim = (LivingEntity)var4;
                  if (p.isHandRaised()) {
                     return;
                  }

                  Weapon w = this.plugin.weapons().held(p);
                  if (w != null && w.id.equals("omen") && this.conjuringActive(p)) {
                     e.setCancelled(true);
                     if (Fx.valid(p, victim)) {
                        this.fireProjectile(p, w, victim);
                     }

                     return;
                  }

                  return;
               }
            }

         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onTeleport(PlayerTeleportEvent e) {
      if (this.tethers.containsKey(e.getPlayer().getUniqueId())) {
         PlayerTeleportEvent.TeleportCause c = e.getCause();
         if (c == TeleportCause.ENDER_PEARL || c == TeleportCause.CHORUS_FRUIT || c == TeleportCause.SPECTATE) {
            e.setCancelled(true);
         }

      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onChorus(PlayerItemConsumeEvent e) {
      if (e.getItem().getType() == Material.CHORUS_FRUIT && this.tethers.containsKey(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onPearl(ProjectileLaunchEvent e) {
      ProjectileSource var3 = e.getEntity().getShooter();
      if (var3 instanceof Player p) {
         if (this.tethers.containsKey(p.getUniqueId())) {
            if (e.getEntity() instanceof EnderPearl) {
               e.setCancelled(true);
            } else if (e.getEntity() instanceof WindCharge) {
               e.setCancelled(true);
            }

            return;
         }
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEscapeItem(PlayerInteractEvent e) {
      if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
         Player p = e.getPlayer();
         if (this.tethers.containsKey(p.getUniqueId()) && e.getItem() != null) {
            Material m = e.getItem().getType();
            if (m == Material.ENDER_PEARL || m == Material.WIND_CHARGE) {
               e.setCancelled(true);
            }
         }
      }
   }

   @EventHandler
   public void onTetheredQuit(PlayerQuitEvent e) {
      this.release(e.getPlayer(), false);
   }

   @EventHandler
   public void onTetheredDeath(PlayerDeathEvent e) {
      this.release(e.getEntity(), false);
   }

   private void vaultOmen(Player p, Weapon w) {
      if (!this.fields.containsKey(p.getUniqueId())) {
         if (this.plugin.cooldowns().ready(p, "omen_vault")) {
            p.swingMainHand();
            double range = w.d("vault.range", (double)24.0F);
            Location eye = p.getEyeLocation();
            Vector dir = eye.getDirection().normalize();
            Field f = new Field();
            f.owner = p.getUniqueId();
            f.center = eye.clone();
            f.radius = w.d("vault.radius", (double)3.0F);
            f.ticksLeft = w.ticks("vault.duration", (double)7.0F);
            f.totalTicks = Math.max(1, f.ticksLeft);
            this.fields.put(f.owner, f);
            Location start = p.getLocation().add((double)0.0F, w.d("vault.beam-start-height", 1.15), (double)0.0F).add(dir.clone().multiply(w.d("vault.beam-start-offset", (double)0.75F)));
            Fx.sound(p.getLocation(), "minecraft:block.vault.activate", 0.9F, 1.25F);
            this.animateBeam(p, w, f, start, dir, range);
         }
      }
   }

   private void animateBeam(final Player p, final Weapon w, final Field f, final Location start, Vector dir0, double range) {
      double speed = w.d("vault.speed", w.d("conjuring.speed", 1.8));
      final double hitbox = w.d("vault.hitbox", w.d("conjuring.hitbox", 1.15));
      final double step = w.d("vault.beam-step", 0.14);
      final int perStep = w.i("vault.beam-particles-per-step", 3);
      final double spread = w.d("vault.beam-spread", 0.16);
      final double gravity = w.d("vault.gravity", w.d("conjuring.gravity", 0.03));
      final Vector vel = dir0.clone().multiply(speed);
      final World world = start.getWorld();
      (new BukkitRunnable() {
         Location pos = start.clone();
         double travelled = (double)0.0F;
         int ticks = 0;

         public void run() {
            if (p.isOnline() && !p.isDead() && OmenAbilities.this.fields.containsKey(f.owner)) {
               Location from = this.pos.clone();
               double sp = vel.length();
               Vector dir = vel.clone().normalize();
               Location to = from.clone().add(vel);
               RayTraceResult blk = world.rayTraceBlocks(from, dir, sp, FluidCollisionMode.NEVER, true);
               Location stop = blk != null ? blk.getHitPosition().toLocation(world) : to;
               LivingEntity hit = null;
               double hitT = Double.MAX_VALUE;
               double segLen = from.distance(stop);

               for(Entity en : world.getNearbyEntities(from.clone().add(stop.clone().subtract(from).multiply((double)0.5F)), segLen / (double)2.0F + hitbox + (double)1.0F, segLen / (double)2.0F + hitbox + (double)1.0F, segLen / (double)2.0F + hitbox + (double)1.0F)) {
                  if (en instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)en;
                     if (Fx.valid(p, le)) {
                        Vector rel = le.getLocation().add((double)0.0F, le.getHeight() * (double)0.5F, (double)0.0F).toVector().subtract(from.toVector());
                        double t = Math.max((double)0.0F, Math.min(segLen, rel.dot(dir)));
                        double off = rel.clone().subtract(dir.clone().multiply(t)).length();
                        if (off <= hitbox + le.getWidth() * (double)0.5F && t < hitT) {
                           hit = le;
                           hitT = t;
                        }
                     }
                  }
               }

               Location end = hit != null ? from.clone().add(dir.clone().multiply(hitT)) : stop;
               double drawLen = from.distance(end);

               for(double d = (double)0.0F; d <= drawLen; d += step) {
                  Location at = from.clone().add(dir.clone().multiply(d));
                  Fx.spawnParticle(world, OmenAbilities.COPPER, at, perStep, spread, spread, spread, (double)0.0F);
               }

               this.travelled += drawLen;
               this.pos = end;
               vel.setY(vel.getY() - gravity);
               ++this.ticks;
               boolean lost = this.ticks > 200 || end.getY() < (double)world.getMinHeight();
               if (hit != null || blk != null || lost) {
                  this.cancel();
                  if (hit == null && blk == null) {
                     OmenAbilities.this.fields.remove(f.owner);
                     OmenAbilities.this.startVaultCooldown(p, w);
                     return;
                  }

                  Location c = hit != null ? hit.getLocation().clone() : end.clone();
                  if (blk != null && hit == null && blk.getHitBlockFace() != null) {
                     c.add(blk.getHitBlockFace().getDirection().multiply(0.05));
                  }

                  f.center = c;
                  OmenAbilities.this.impact(p, w, f);
               }

            } else {
               OmenAbilities.this.fields.remove(f.owner);
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void impact(final Player p, final Weapon w, final Field f) {
      Location c = f.center;
      World world = c.getWorld();
      Fx.sound(c, "minecraft:block.trial_spawner.spawn_mob", 1.6F, 0.9F);
      Fx.sound(c, "minecraft:block.vault.insert_item", 1.0F, 0.8F);
      this.flash(c.clone().add((double)0.0F, 1.2, (double)0.0F), Color.fromRGB(w.i("vault.flash-rgb", 7139980)));
      Fx.spawnParticle(world, COPPER, c.clone().add((double)0.0F, 0.4, (double)0.0F), w.i("vault.impact-flame-count", 90), 0.9, (double)0.5F, 0.9, 0.06);
      Fx.spawnParticle(world, WISP, c.clone().add((double)0.0F, 0.4, (double)0.0F), w.i("vault.impact-wisp-count", 32), (double)1.0F, (double)0.5F, (double)1.0F, 0.05);
      Fx.spawnParticle((World)world, Particle.ELECTRIC_SPARK, c.clone().add((double)0.0F, 0.6, (double)0.0F), 24, 0.8, (double)0.5F, 0.8, 0.15);
      double hitR = w.d("vault.impact-radius", (double)2.25F);
      double dmg = w.d("vault.impact-damage", (double)4.0F);
      if (dmg > (double)0.0F) {
         for(Entity en : world.getNearbyEntities(c, hitR, hitR, hitR)) {
            if (en instanceof LivingEntity) {
               LivingEntity le = (LivingEntity)en;
               if (Fx.valid(p, le)) {
                  le.setNoDamageTicks(0);
                  Fx.pierce(le, dmg, p);
               }
            }
         }
      }

      this.startVaultCooldown(p, w);
      f.landed = true;
      f.task = (new BukkitRunnable() {
         int age = 0;

         public void run() {
            if (OmenAbilities.this.fields.containsKey(f.owner) && OmenAbilities.this.fields.get(f.owner) == f) {
               if (p.isOnline() && !p.isDead() && f.ticksLeft > 0) {
                  OmenAbilities.this.fieldTick(p, w, f, this.age++);
                  --f.ticksLeft;
               } else {
                  this.cancel();
                  OmenAbilities.this.endField(f, true);
               }
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, (long)w.i("vault.star-duration-ticks", 2), 1L);
   }

   private void startVaultCooldown(Player p, Weapon w) {
      this.plugin.cooldowns().start(p, "omen_vault", w.str("vault.cooldown-title", "&e&lOmen Vault"), net.kyori.adventure.bossbar.BossBar.Color.YELLOW, w.ticks("vault.cooldown", (double)35.0F));
   }

   private void triangle(Location c, double starRadius, int perStep, double height) {
      World world = c.getWorld();
      Location base = c.clone().add((double)0.0F, height, (double)0.0F);
      double radius = starRadius * (double)2.0F / Math.sqrt((double)3.0F);
      Vector[] v = new Vector[3];

      for(int k = 0; k < 3; ++k) {
         double a = (-Math.PI / 2D) + (double)k * 2.0943951023931953;
         v[k] = new Vector(Math.cos(a) * radius, (double)0.0F, Math.sin(a) * radius);
      }

      for(int k = 0; k < 3; ++k) {
         Vector a = v[k];
         Vector b = v[(k + 1) % 3];
         double len = a.distance(b);

         for(double d = (double)0.0F; d <= len; d += 0.12) {
            Vector pt = a.clone().add(b.clone().subtract(a).multiply(d / len));
            Fx.spawnParticle(world, COPPER, base.clone().add(pt), perStep, 0.02, 0.02, 0.02, (double)0.0F);
         }
      }

   }

   private void fieldTick(Player owner, Weapon w, Field f, int age) {
      World world = f.center.getWorld();
      double h = w.d("vault.ring-height", 0.35);
      if (age < w.i("vault.star-show-ticks", 20) && age % w.i("vault.star-redraw-ticks", 4) == 0) {
         this.triangle(f.center, w.d("vault.star-radius", (double)3.0F), w.i("vault.star-particles-per-step", 4), h + w.d("vault.star-above-ring", (double)0.5F));
      }

      int ring = w.i("vault.ring-points", 8);
      double spin = w.d("vault.ring-spin", 0.045);

      for(int i = 0; i < ring; ++i) {
         double a = (Math.PI * 2D) / (double)ring * (double)i + (double)age * spin * Math.PI * (double)2.0F;
         Location at = f.center.clone().add(Math.cos(a) * f.radius, h, Math.sin(a) * f.radius);
         Fx.spawnParticle((World)world, WISP, at, 1, 0.025, 0.025, 0.025, (double)0.0F);
      }

      int scatter = w.i("vault.scatter-count", 6);
      double sr = w.d("vault.scatter-radius", (double)9.0F);

      for(int i = 0; i < scatter; ++i) {
         double a = Math.random() * Math.PI * (double)2.0F;
         double d = Math.sqrt(Math.random()) * sr;
         Location at = f.center.clone().add(Math.cos(a) * d, 0.2 + Math.random() * (double)2.0F, Math.sin(a) * d);
         Fx.spawnParticle((World)world, WISP, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
      }

      if (age % 10 == 0) {
         Fx.sound(f.center, "minecraft:block.copper_bulb.turn_on", 0.25F, 1.7F);
      }

      for(Player o : world.getPlayers()) {
         if (Fx.valid(owner, o)) {
            UUID id = o.getUniqueId();
            Tether t = (Tether)this.tethers.get(id);
            if (t == null) {
               if (this.insideField(o, f)) {
                  this.startTether(owner, w, f, o);
               }
            } else if (t.field == f) {
               if (!this.holdInside(w, f, o)) {
                  this.release(o);
               } else {
                  this.updateBar(t, f);
               }
            }
         }
      }

      for(UUID id : new ArrayList(f.tethered)) {
         Player o = this.plugin.getServer().getPlayer(id);
         if (o == null || !o.isOnline() || o.isDead() || o.getWorld() != world) {
            f.tethered.remove(id);
            if (o != null) {
               this.release(o);
            } else {
               this.tethers.remove(id);
            }
         }
      }

   }

   private void updateBar(Tether t, Field f) {
   }

   private boolean insideField(Player o, Field f) {
      Location l = o.getLocation();
      if (l.getWorld() != f.center.getWorld()) {
         return false;
      } else {
         double dx = l.getX() - f.center.getX();
         double dz = l.getZ() - f.center.getZ();
         return dx * dx + dz * dz <= f.radius * f.radius && Math.abs(l.getY() - f.center.getY()) <= f.radius + (double)1.5F;
      }
   }

   private void startTether(Player owner, Weapon w, Field f, Player victim) {
      Tether t = new Tether();
      t.field = f;
      t.title = "&4&l‼ &c&lTETHERED &4&l‼";
      t.bar = BossBar.bossBar(Text.parse(t.title), 1.0F, net.kyori.adventure.bossbar.BossBar.Color.RED, Overlay.PROGRESS);
      victim.showBossBar(t.bar);
      this.tethers.put(victim.getUniqueId(), t);
      victim.setCooldown(Material.WIND_CHARGE, 1000000);
      f.tethered.add(victim.getUniqueId());
      Fx.sound(victim.getLocation(), "minecraft:block.trial_spawner.detect_player", 1.0F, 1.0F);
      Fx.sound(victim.getLocation(), "minecraft:block.vault.activate", 0.8F, 0.8F);
      World world = victim.getWorld();
      Fx.spawnParticle((World)world, WISP, victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 24, 0.4, 0.8, 0.4, 0.05);
      Fx.spawnParticle((World)world, COPPER, victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 30, 0.4, 0.8, 0.4, 0.04);
      double dmg = (double)4.0F;
      if (dmg > (double)0.0F) {
         victim.setNoDamageTicks(0);
         Fx.pierce(victim, dmg, owner);
      }

   }

   private boolean holdInside(Weapon w, Field f, Player o) {
      Location l = o.getLocation();
      if (l.getWorld() != f.center.getWorld()) {
         return false;
      } else {
         double dx = f.center.getX() - l.getX();
         double dz = f.center.getZ() - l.getZ();
         double dist = Math.sqrt(dx * dx + dz * dz);
         if (dist > f.radius * (double)3.0F) {
            return false;
         } else {
            double leashCfg = Math.max((double)0.5F, f.radius);
            double leash = 0.6;
            double dy = l.getY() - f.center.getY();
            double vLeash = leash + (double)1.5F;
            if (Math.abs(dy) > vLeash) {
               Vector vv = o.getVelocity();
               double sign = dy > (double)0.0F ? (double)-1.0F : (double)1.0F;
               if (dy > (double)0.0F && vv.getY() > (double)0.0F || dy < (double)0.0F && vv.getY() < (double)0.0F) {
                  vv.setY(0);
               }

               vv.setY(vv.getY() + sign * Math.min(0.12, 0.04 + (Math.abs(dy) - vLeash) * 0.04));
               o.setVelocity(vv);
            }

            boolean taut = dist > leash;
            this.drawChain(f, o, taut);
            if (taut && !(dist < 1.0E-4)) {
               double nx = dx / dist;
               double nz = dz / dist;
               double over = dist - leash;
               double hard = Math.max(leash, leashCfg) + (double)2.5F;
               if (dist > hard) {
                  Location edge = new Location(l.getWorld(), f.center.getX() - nx * hard, l.getY(), f.center.getZ() - nz * hard, l.getYaw(), l.getPitch());
                  if (edge.getBlock().isPassable() && edge.clone().add((double)0.0F, (double)1.0F, (double)0.0F).getBlock().isPassable()) {
                     Vector keep = o.getVelocity();
                     double out = -(keep.getX() * nx + keep.getZ() * nz);
                     if (out > (double)0.0F) {
                        keep.setX(keep.getX() + nx * out);
                        keep.setZ(keep.getZ() + nz * out);
                     }

                     o.teleport(edge);
                     o.setVelocity(keep);
                     return true;
                  }
               }

               double pull = Math.min(0.22, 0.04 + 0.08 * over);
               pull = Math.min(pull, 0.035 + over * 0.2);
               Vector v = o.getVelocity();
               double along = v.getX() * nx + v.getZ() * nz;
               double sideX = v.getX() - along * nx;
               double sideZ = v.getZ() - along * nz;
               double targetX = nx * pull + sideX * 0.6;
               double targetZ = nz * pull + sideZ * 0.6;
               v.setX(v.getX() + (targetX - v.getX()) * 0.35);
               v.setZ(v.getZ() + (targetZ - v.getZ()) * 0.35);
               if (v.getY() > 0.2) {
                  v.setY(0.2);
               }

               o.setVelocity(v);
               return true;
            } else {
               return true;
            }
         }
      }
   }

   private void drawChain(Field f, Player o, boolean taut) {
      World world = f.center.getWorld();
      Location from = f.center.clone().add((double)0.0F, 0.6, (double)0.0F);
      Location to = o.getLocation().add((double)0.0F, 0.9, (double)0.0F);
      Vector d = to.toVector().subtract(from.toVector());
      double len = d.length();
      if (!(len < 0.3)) {
         int links = Math.max(2, (int)Math.ceil(len / 0.35));

         for(int i = 0; i <= links; ++i) {
            double t = (double)i / (double)links;
            Location at = from.clone().add(d.getX() * t, d.getY() * t, d.getZ() * t);
            Fx.spawnParticle((World)world, COPPER, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
         }

      }
   }

   private void release(Player victim) {
      this.release(victim, true);
   }

   private void release(Player victim, boolean feedback) {
      Tether t = (Tether)this.tethers.remove(victim.getUniqueId());
      if (t != null) {
         if (t.bar != null) {
            victim.hideBossBar(t.bar);
         }

         if (t.field != null) {
            t.field.tethered.remove(victim.getUniqueId());
         }

         victim.setCooldown(Material.WIND_CHARGE, 0);
         if (feedback && victim.isOnline() && !victim.isDead()) {
            Fx.spawnParticle((World)victim.getWorld(), COPPER, victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 18, 0.35, 0.7, 0.35, 0.03);
         }

      }
   }

   private void endField(Field f, boolean ringOut) {
      if (f.task != null) {
         f.task.cancel();
      }

      this.fields.remove(f.owner);

      for(UUID id : new ArrayList(f.tethered)) {
         Player o = this.plugin.getServer().getPlayer(id);
         if (o != null) {
            this.release(o);
         } else {
            this.tethers.remove(id);
         }
      }

      f.tethered.clear();
      if (ringOut && f.landed) {
         Fx.sound(f.center, "minecraft:block.vault.close_shutter", 0.75F, 1.35F);
         World world = f.center.getWorld();
         int pts = 16;

         for(int i = 0; i < pts; ++i) {
            double a = (Math.PI * 2D) / (double)pts * (double)i;
            Location at = f.center.clone().add(Math.cos(a) * f.radius, 0.3, Math.sin(a) * f.radius);
            Fx.spawnParticle((World)world, COPPER, at, 0, -Math.cos(a), (double)0.0F, -Math.sin(a), 0.175);
         }
      }

   }

   private boolean conjuringActive(Player p) {
      return this.plugin.cooldowns().active(p, "omen_conjuring");
   }

   private int spellLevel(Player p, Weapon w) {
      double r = w.d("conjuring.level-radius", (double)16.0F);
      int n = 0;

      for(Player o : p.getWorld().getPlayers()) {
         if (o != p && !o.isDead() && o.getGameMode() != GameMode.SPECTATOR && o.getLocation().distanceSquared(p.getLocation()) <= r * r) {
            ++n;
         }
      }

      if (n >= w.i("conjuring.level-3-players", 5)) {
         return 3;
      } else if (n >= w.i("conjuring.level-2-players", 2)) {
         return 2;
      } else {
         return 1;
      }
   }

   private Component conjTitle(int level) {
      return Text.parse("&b&lOminous Conjuring Lv." + level);
   }

   private void conjure(final Player p, final Weapon w) {
      if (this.plugin.cooldowns().ready(p, "omen_conjuring") && this.plugin.cooldowns().ready(p, "omen_conjuring_cd")) {
         final UUID id = p.getUniqueId();
         int level = this.spellLevel(p, w);
         this.conjLevel.put(id, level);
         this.shotReadyAt.put(id, 0L);
         this.plugin.cooldowns().start(p, "omen_conjuring", (Component)this.conjTitle(level), net.kyori.adventure.bossbar.BossBar.Color.BLUE, w.ticks("conjuring.duration", (double)10.0F), () -> this.endConjuring(p, w));
         BukkitTask old = (BukkitTask)this.conjTasks.remove(id);
         if (old != null) {
            old.cancel();
         }

         this.conjTasks.put(id, (new BukkitRunnable() {
            public void run() {
               if (p.isOnline() && !p.isDead() && OmenAbilities.this.conjuringActive(p)) {
                  int lv = OmenAbilities.this.spellLevel(p, w);
                  if ((Integer)OmenAbilities.this.conjLevel.getOrDefault(id, 1) != lv) {
                     OmenAbilities.this.conjLevel.put(id, lv);
                     OmenAbilities.this.plugin.cooldowns().title(p, "omen_conjuring", OmenAbilities.this.conjTitle(lv));
                  }

                  World world = p.getWorld();
                  int n = w.i("conjuring.starfield-per-tick", 10);
                  double r = w.d("conjuring.starfield-radius", (double)14.0F);

                  for(int i = 0; i < n; ++i) {
                     double a = Math.random() * Math.PI * (double)2.0F;
                     double d = Math.sqrt(Math.random()) * r;
                     Location at = p.getLocation().add(Math.cos(a) * d, (double)2.0F + Math.random() * (double)8.0F, Math.sin(a) * d);
                     Fx.spawnParticle((World)world, OmenAbilities.SOUL, at, 0, (double)0.0F, -0.05, (double)0.0F, (double)1.0F);
                  }

               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 2L));
         Location c = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
         Fx.sound(p.getLocation(), "minecraft:block.trial_spawner.ominous_activate", 1.0F, 0.7F);
         Fx.sound(p.getLocation(), "minecraft:block.trial_spawner.ambient_ominous", 1.0F, 0.7F);
         this.flash(c, Color.fromRGB(w.i("conjuring.flash-rgb", 6023920)));
         Fx.spawnParticle((World)p.getWorld(), SOUL, c, 35, 0.65, 0.65, 0.65, 0.12);
         int pts = 72;
         int rings = 1;
         int spacing = 4;
         double ringSpeed = 0.4;
         World pulseWorld = p.getWorld();
         Location pulseAt = p.getLocation().add((double)0.0F, 0.2, (double)0.0F);

         for(int ring = 0; ring < 1; ++ring) {
            double offset = 0.04363323129985824 * (double)(ring % 2);
            Runnable send = () -> {
               for(int i = 0; i < 72; ++i) {
                  double a = 0.08726646259971647 * (double)i + offset;
                  Fx.spawnParticle((World)pulseWorld, SOUL, pulseAt, 0, Math.cos(a), (double)0.0F, Math.sin(a), 0.4);
               }

            };
            if (ring == 0) {
               send.run();
            } else {
               this.plugin.getServer().getScheduler().runTaskLater(this.plugin, send, (long)ring * 4L);
            }
         }

      }
   }

   private void endConjuring(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      BukkitTask t = (BukkitTask)this.conjTasks.remove(id);
      if (t != null) {
         t.cancel();
      }

      this.conjLevel.remove(id);
      this.shotReadyAt.remove(id);
      if (p.isOnline() && !p.isDead()) {
         Fx.sound(p.getLocation(), "minecraft:block.trial_spawner.close_shutter", 1.0F, 0.8F);
         this.plugin.cooldowns().start(p, "omen_conjuring_cd", w.str("conjuring.cooldown-title", "&e&lOminous Conjruing"), net.kyori.adventure.bossbar.BossBar.Color.YELLOW, w.ticks("conjuring.cooldown", (double)50.0F));
      }

   }

   private void fireProjectile(Player p, Weapon w, LivingEntity target) {
      UUID id = p.getUniqueId();
      long now = System.currentTimeMillis();
      if (now >= (Long)this.shotReadyAt.getOrDefault(id, 0L)) {
         if (!(p.getAttackCooldown() < (float)w.d("conjuring.min-attack-cooldown", (double)1.0F))) {
            if (this.plugin.cooldowns().swapSettled(p)) {
               int chargeTicks = w.i("conjuring.shot-charge-ticks", 12);
               this.shotReadyAt.put(id, now + (long)chargeTicks * 50L);
               ItemStack held = p.getInventory().getItemInMainHand();
               if (held.getType() != Material.AIR) {
                  p.setCooldown(held.getType(), chargeTicks);
               }

               int level = (Integer)this.conjLevel.getOrDefault(id, 1);
               Location origin = p.getEyeLocation().add((double)0.0F, w.d("conjuring.belly-offset", -0.7), (double)0.0F);
               Vector dir;
               if (target != null) {
                  Location aim = target.getLocation().add((double)0.0F, target.getHeight() * 0.55, (double)0.0F);
                  dir = aim.toVector().subtract(origin.toVector());
                  if (dir.lengthSquared() < 1.0E-6) {
                     dir = p.getEyeLocation().getDirection();
                  }

                  dir.normalize();
               } else {
                  dir = p.getEyeLocation().getDirection().normalize();
               }

               double range = w.d("conjuring.base-range", (double)30.0F) + w.d("conjuring.range-per-level", (double)5.0F) * (double)level;
               Fx.sound(p.getLocation(), "minecraft:block.trial_spawner.ominous_activate", 0.9F, 1.3F);
               Fx.sound(p.getLocation(), "minecraft:entity.breeze.shoot", 0.7F, 1.2F);
               this.flyProjectile(p, w, origin.add(dir.clone().multiply(w.d("conjuring.start-offset", 0.6))), dir, range, level);
            }
         }
      }
   }

   private void flyProjectile(final Player p, final Weapon w, final Location start, Vector dir, final double range, final int level) {
      double speed = w.d("conjuring.speed", 1.8);
      final double hitbox = w.d("conjuring.hitbox", 1.15);
      final double step = w.d("conjuring.step", 0.14);
      final int perStep = w.i("conjuring.particles-per-step", 3);
      final double spread = w.d("conjuring.spread", 0.14);
      final double gravity = w.d("conjuring.gravity", 0.03);
      final Vector vel = dir.clone().multiply(speed);
      final World world = start.getWorld();
      (new BukkitRunnable() {
         Location pos = start.clone();
         double travelled = (double)0.0F;

         public void run() {
            if (p.isOnline() && p.getWorld() == world) {
               Location from = this.pos.clone();
               double sp = vel.length();
               Vector dir = vel.clone().normalize();
               Location to = from.clone().add(vel);
               RayTraceResult blk = world.rayTraceBlocks(from, dir, sp, FluidCollisionMode.NEVER, true);
               Location stop = blk != null ? blk.getHitPosition().toLocation(world) : to;
               LivingEntity hit = null;
               double hitT = Double.MAX_VALUE;
               double segLen = from.distance(stop);

               for(Entity en : world.getNearbyEntities(from.clone().add(stop.clone().subtract(from).multiply((double)0.5F)), segLen / (double)2.0F + hitbox + (double)1.0F, segLen / (double)2.0F + hitbox + (double)1.0F, segLen / (double)2.0F + hitbox + (double)1.0F)) {
                  if (en instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)en;
                     if (Fx.valid(p, le)) {
                        Vector rel = le.getLocation().add((double)0.0F, le.getHeight() * (double)0.5F, (double)0.0F).toVector().subtract(from.toVector());
                        double t = Math.max((double)0.0F, Math.min(segLen, rel.dot(dir)));
                        double off = rel.clone().subtract(dir.clone().multiply(t)).length();
                        if (off <= hitbox + le.getWidth() * (double)0.5F && t < hitT) {
                           hit = le;
                           hitT = t;
                        }
                     }
                  }
               }

               Location end = hit != null ? from.clone().add(dir.clone().multiply(hitT)) : stop;
               double drawLen = from.distance(end);

               for(double d = (double)0.0F; d <= drawLen; d += step) {
                  Location at = from.clone().add(dir.clone().multiply(d));
                  Fx.spawnParticle(world, OmenAbilities.SOUL, at, perStep, spread, spread, spread, (double)0.0F);
               }

               this.travelled += drawLen;
               this.pos = end;
               vel.setY(vel.getY() - gravity);
               if (hit == null && blk == null) {
                  if (this.travelled >= range) {
                     this.cancel();
                  }
               } else {
                  this.cancel();
                  OmenAbilities.this.projectileImpact(p, w, end, hit, level);
               }

            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void projectileImpact(Player p, Weapon w, Location at, LivingEntity direct, int level) {
      World world = at.getWorld();
      Fx.sound(at, "minecraft:block.trial_spawner.spawn_mob", 2.0F, 1.0F);
      Color flashColor = Color.fromRGB(w.i("conjuring.flash-rgb", 6023920));
      if (direct != null && Fx.valid(p, direct)) {
         Location body = direct.getLocation().add((double)0.0F, direct.getHeight() * (double)0.5F, (double)0.0F);
         this.flash(body, flashColor);
         Fx.spawnParticle(world, SOUL, body, w.i("conjuring.impact-flame-count", 25) + 15, 0.35, (double)0.5F, 0.35, 0.12);
      } else {
         this.flash(at.clone().add((double)0.0F, (double)0.5F, (double)0.0F), flashColor);
         Fx.spawnParticle(world, SOUL, at, w.i("conjuring.impact-flame-count", 25), 0.45, 0.45, 0.45, 0.1);
      }

      Fx.spawnParticle((World)world, OMINOUS_WISP, at, 16, 0.6, 0.6, 0.6, 0.05);
      Fx.spawnParticle((World)world, Particle.BUBBLE_POP, at, 12, (double)0.5F, (double)0.5F, (double)0.5F, 0.05);
      double radius = w.d("conjuring.aoe-radius", (double)3.5F);
      double aoe = w.d("conjuring.aoe-damage", (double)6.0F);
      double directDmg = w.d("conjuring.direct-damage", (double)6.0F);

      for(Entity en : world.getNearbyEntities(at, radius, radius, radius)) {
         if (en instanceof LivingEntity le) {
            if (Fx.valid(p, le) && le != direct) {
               le.setNoDamageTicks(0);
               Fx.pierce(le, aoe, p);
            }
         }
      }

      if (direct != null && Fx.valid(p, direct)) {
         boolean var10000;
         label38: {
            if (direct instanceof Player) {
               Player dp = (Player)direct;
               if (dp.isBlocking()) {
                  var10000 = true;
                  break label38;
               }
            }

            var10000 = false;
         }

         boolean blocking = var10000;
         direct.setNoDamageTicks(0);
         if (level >= 2) {
            if (blocking) {
               ((Player)direct).setCooldown(Material.SHIELD, w.i("conjuring.shield-break-ticks", 100));
            }

            Fx.trueDamage(direct, directDmg, p, false);
         } else {
            Fx.trueDamage(direct, directDmg, p, true);
         }

         this.directHitEffects(p, w, direct, level);
      }

   }

   private void directHitEffects(Player p, Weapon w, LivingEntity target, int level) {
      this.speedBoost(p, w.d("conjuring.speed-bonus", (double)0.5F), w.ticks("conjuring.speed-duration", (double)1.0F));
      if (level >= 3 && !p.isSneaking()) {
         Vector to = target.getLocation().add((double)0.0F, target.getHeight() * (double)0.5F, (double)0.0F).toVector().subtract(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F).toVector());
         double dist = to.length();
         if (dist > (double)1.5F) {
            double scale = Math.min((double)1.0F, dist / (double)4.0F);
            Vector h = new Vector(to.getX(), (double)0.0F, to.getZ());
            if (h.lengthSquared() > 1.0E-6) {
               h.normalize().multiply(w.d("conjuring.pull-horizontal", 0.7) * scale);
            }

            h.setY(w.d("conjuring.pull-vertical", 0.2) * scale);
            p.setVelocity(h);
         }
      }

   }

   private void speedBoost(final Player p, double bonus, int ticks) {
      AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
      if (inst != null) {
         final UUID id = p.getUniqueId();
         BukkitTask old = (BukkitTask)this.speedTasks.remove(id);
         if (old != null) {
            old.cancel();
         }

         this.removeSpeed(p);
         inst.addTransientModifier(new AttributeModifier(SPEED_KEY, bonus, Operation.ADD_SCALAR));
         this.speedTasks.put(id, (new BukkitRunnable() {
            public void run() {
               OmenAbilities.this.removeSpeed(p);
               OmenAbilities.this.speedTasks.remove(id);
            }
         }).runTaskLater(this.plugin, (long)Math.max(1, ticks)));
      }
   }

   private void removeSpeed(Player p) {
      AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
      if (inst != null) {
         for(AttributeModifier m : new ArrayList(inst.getModifiers())) {
            if (SPEED_KEY.equals(m.getKey())) {
               inst.removeModifier(m);
            }
         }

      }
   }

   private void flash(Location l, Color color) {
      try {
         Fx.spawnParticle((World)l.getWorld(), Particle.FLASH, l, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, color);
      } catch (Throwable var4) {
         Fx.dust(l, color.asRGB(), 4.0F, 10, 0.9);
      }

   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      Field f = (Field)this.fields.get(id);
      if (f != null) {
         this.endField(f, false);
      }

      this.release(p);
      BukkitTask t = (BukkitTask)this.conjTasks.remove(id);
      if (t != null) {
         t.cancel();
      }

      BukkitTask s = (BukkitTask)this.speedTasks.remove(id);
      if (s != null) {
         s.cancel();
      }

      this.removeSpeed(p);
      this.conjLevel.remove(id);
      this.shotReadyAt.remove(id);
      this.plugin.cooldowns().cancel(p, "omen_conjuring", false);
   }

   static {
      SOUL = Particle.SOUL_FIRE_FLAME;
      WISP = part("TRIAL_SPAWNER_DETECTION", Particle.FLAME);
      OMINOUS_WISP = part("TRIAL_SPAWNER_DETECTION_OMINOUS", Particle.SOUL_FIRE_FLAME);
      SPEED_KEY = new NamespacedKey("altarsmp", "omen_conjuring_speed");
   }

   private static final class Field {
      UUID owner;
      Location center;
      double radius;
      int ticksLeft;
      int totalTicks;
      boolean landed;
      BukkitTask task;
      final Set<UUID> tethered = new HashSet();
   }

   private static final class Tether {
      Field field;
      BossBar bar;
      String title;
      long lastYank;
   }
}
