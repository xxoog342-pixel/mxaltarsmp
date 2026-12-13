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
import net.altarsmp.legendaries.util.ModelEngineHook;
import net.altarsmp.legendaries.util.VineOverlay;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Silverfish;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PaleCannonAbilities implements Listener {
   private static final String ROOTS = "pale_roots";
   private static final Vector[] OFFSETS = new Vector[]{new Vector(-1, 0, 0), new Vector(-0.7, 0.7, (double)0.0F), new Vector(0, 1, 0), new Vector(0.7, 0.7, (double)0.0F), new Vector(1, 0, 0)};
   private static final float[] ROLLS = new float[]{0.0F, -45.0F, 90.0F, 45.0F, 0.0F};
   private final AltarSMP plugin;
   private final Set<Projectile> projectiles = new HashSet();
   private final Set<Roots> roots = new HashSet();
   private final Map<UUID, Arch> carriers = new HashMap();
   private UUID blastImmune;
   private boolean blastSilence;
   private static final int PROJECTILE_TICKS = 40;

   public PaleCannonAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
   }

   public void shutdown() {
      for(Projectile p : new ArrayList(this.projectiles)) {
         p.cleanup();
      }

      for(Roots r : new ArrayList(this.roots)) {
         r.cleanup();
      }

      this.projectiles.clear();
      this.roots.clear();
      this.carriers.clear();
      VineOverlay.cancelAll();
   }

   public void onShoot(Player p, Weapon w, EntityShootBowEvent e) {
      ItemStack bow = e.getBow();
      if (bow != null && !p.hasCooldown(bow)) {
         p.setCooldown(bow, w.ticks("shoot-cooldown-seconds", (double)10.0F));
      }

      Entity var6 = e.getProjectile();
      if (var6 instanceof AbstractArrow a) {
         a.remove();
      }

      Bukkit.getScheduler().runTask(this.plugin, () -> {
         for(ItemStack it : new ItemStack[]{p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand()}) {
            if (this.plugin.weapons().fromItem(it) != null) {
               ItemMeta var7 = it.getItemMeta();
               if (var7 instanceof CrossbowMeta) {
                  CrossbowMeta cm = (CrossbowMeta)var7;
                  if (cm.hasChargedProjectiles()) {
                     cm.setChargedProjectiles(new ArrayList());
                     it.setItemMeta(cm);
                  }
               }
            }
         }

         p.updateInventory();
      });
      Location eye = p.getEyeLocation();
      Vector dir = eye.getDirection().normalize();
      Fx.sound(eye, "entity.generic.explode", 1.0F, 2.0F);
      Fx.sound(eye, "entity.creaking.death", 1.0F, 2.0F);
      double recoil = w.d("shoot-recoil", (double)0.0F);
      if (recoil > (double)0.0F) {
         p.setVelocity(dir.clone().multiply(-recoil).setY((double)0.25F));
      }

      Projectile proj = new Projectile(p, w, eye.clone().add(dir.clone().multiply((double)0.5F)), dir.multiply(w.d("shot-speed", (double)1.5F)));
      this.projectiles.add(proj);
      proj.runTaskTimer(this.plugin, 0L, 1L);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBlast(EntityDamageEvent e) {
      if (!this.blastSilence || e.getCause() != DamageCause.ENTITY_EXPLOSION && e.getCause() != DamageCause.BLOCK_EXPLOSION) {
         if (this.blastImmune != null && e.getEntity().getUniqueId().equals(this.blastImmune)) {
            EntityDamageEvent.DamageCause c = e.getCause();
            if (c == DamageCause.ENTITY_EXPLOSION || c == DamageCause.BLOCK_EXPLOSION) {
               e.setCancelled(true);
            }

         }
      } else {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBackstab(EntityDamageByEntityEvent e) {
      if (!Fx.internal()) {
         if (e.getCause() == DamageCause.ENTITY_ATTACK) {
            Entity var4 = e.getEntity();
            if (var4 instanceof LivingEntity) {
               LivingEntity victim = (LivingEntity)var4;
               var4 = e.getDamager();
               if (var4 instanceof Player) {
                  Player attacker = (Player)var4;
                  if (!victim.hasPotionEffect(PotionEffectType.UNLUCK)) {
                     return;
                  }

                  Vector facing = victim.getEyeLocation().getDirection().setY(0);
                  Vector toAttacker = attacker.getLocation().toVector().subtract(victim.getLocation().toVector()).setY(0);
                  if (!(facing.lengthSquared() < 1.0E-4) && !(toAttacker.lengthSquared() < 1.0E-4)) {
                     if (facing.normalize().dot(toAttacker.normalize()) >= -0.3) {
                        return;
                     }

                     Weapon cfg = this.plugin.weapons().get("pale_cannon");
                     double mult = cfg != null ? cfg.d("backstab-multiplier", (double)1.0F) : (double)1.0F;
                     if (mult == (double)1.0F) {
                        return;
                     }

                     e.setDamage(e.getDamage() * mult);
                     Fx.sound(victim.getLocation(), "entity.creaking.attack", 0.8F, 1.05F);
                     Fx.spawnParticle((World)victim.getWorld(), Particle.INFESTED, victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 20, 0.3, (double)0.5F, 0.3, 0.01);
                     return;
                  }

                  return;
               }
            }

         }
      }
   }

   public void onSwap(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "pale_roots")) {
         this.plugin.cooldowns().start(p, "pale_roots", w.id.equals("pale_cannon") ? "&l&kPale&r&l Roots" : "&lPale Roots", Color.YELLOW, w.ticks("roots-cooldown-seconds", (double)45.0F));
         Roots r = new Roots(p, w);
         this.roots.add(r);
         r.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   @EventHandler
   public void onCarrierDeath(EntityDeathEvent e) {
      Arch a = (Arch)this.carriers.get(e.getEntity().getUniqueId());
      if (a != null) {
         e.getDrops().clear();
         e.setDroppedExp(0);
         a.roots.destroyArch(a);
      }
   }

   private static void disperse(Location loc, BlockData data, double radius, int count) {
      World w = loc.getWorld();
      if (w != null) {
         for(int i = 0; i < count; ++i) {
            Vector v = new Vector(Fx.RNG.nextGaussian(), Math.abs(Fx.RNG.nextGaussian()) * 0.6 + 0.2, Fx.RNG.nextGaussian());
            if (!(v.lengthSquared() < 1.0E-6)) {
               v.normalize();
               Fx.spawnParticle((World)w, Particle.BLOCK, loc, 0, v.getX(), v.getY(), v.getZ(), radius * 0.08, data);
            }
         }

      }
   }

   private final class Projectile extends BukkitRunnable {
      private final Player shooter;
      private final Weapon w;
      private final Location cur;
      private final Vector velocity;
      private final BlockDisplay display;
      private final BlockData resin;
      private final BlockData paleOak;
      private final double gravity;
      private final int life;
      private int ticks;
      private boolean cleaned;

      Projectile(Player shooter, Weapon w, Location start, Vector velocity) {
         this.resin = Material.RESIN_BLOCK.createBlockData();
         this.paleOak = Material.PALE_OAK_LOG.createBlockData();
         this.shooter = shooter;
         this.w = w;
         this.cur = start;
         this.velocity = velocity;
         this.gravity = w.d("shot-gravity", 0.03);
         this.life = w.i("shot-lifetime-ticks", 150);
         float s = (float)w.d("shot-scale", (double)1.0F);
         this.display = (BlockDisplay)Fx.track((BlockDisplay)start.getWorld().spawn(start, BlockDisplay.class, (e) -> {
            e.setBlock(this.resin);
            e.setPersistent(false);
            e.setInterpolationDuration(1);
            e.setTeleportDuration(1);
            e.setInterpolationDelay(0);
            e.setTransformation(new Transformation(new Vector3f(-s / 2.0F, -s / 2.0F, -s / 2.0F), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf()));
         }));
      }

      public void run() {
         if (!this.cleaned) {
            if (this.shooter.isOnline() && !this.shooter.isDead() && !this.display.isDead()) {
               if (++this.ticks > this.life) {
                  this.cleanup();
               } else {
                  this.velocity.setY(this.velocity.getY() - this.gravity);
                  Vector dirN = this.velocity.clone().normalize();
                  double len = this.velocity.length() + 0.1;
                  World world = this.cur.getWorld();
                  RayTraceResult blockHit = world.rayTraceBlocks(this.cur, dirN, len, FluidCollisionMode.NEVER, true);
                  RayTraceResult entHit = world.rayTraceEntities(this.cur, dirN, len, 0.35, (en) -> en != this.shooter && en != this.display && Fx.valid(this.shooter, en));
                  RayTraceResult hit = this.nearest(blockHit, entHit);
                  RootHit rootHit = null;

                  for(Roots r : PaleCannonAbilities.this.roots) {
                     RootHit rh = r.hitTest(this.cur, dirN, len);
                     if (rh != null && (rootHit == null || rh.dist() < rootHit.dist())) {
                        rootHit = rh;
                     }
                  }

                  if (rootHit == null || hit != null && !(rootHit.dist() <= hit.getHitPosition().distance(this.cur.toVector()))) {
                     if (hit != null) {
                        this.impact(hit.getHitPosition().toLocation(world));
                     } else {
                        this.cur.add(this.velocity);
                        this.display.teleport(this.cur);
                        if (this.ticks % 2 == 0) {
                           Location trail = this.cur.clone();
                           Bukkit.getScheduler().runTaskLater(PaleCannonAbilities.this.plugin, () -> Fx.spawnParticle((World)world, Particle.ITEM, trail, 3, 0.2, 0.2, 0.2, 0.1, new ItemStack(Material.RESIN_CLUMP)), 3L);
                        }

                     }
                  } else {
                     rootHit.arch().roots.destroyArch(rootHit.arch());
                     this.impact(rootHit.pos());
                  }
               }
            } else {
               this.cleanup();
            }
         }
      }

      private RayTraceResult nearest(RayTraceResult a, RayTraceResult b) {
         if (a == null) {
            return b;
         } else if (b == null) {
            return a;
         } else {
            Vector o = this.cur.toVector();
            return a.getHitPosition().distanceSquared(o) <= b.getHitPosition().distanceSquared(o) ? a : b;
         }
      }

      private void impact(Location loc) {
         if (!this.cleaned) {
            World world = loc.getWorld();
            if (world == null) {
               this.cleanup();
            } else {
               float power = (float)this.w.d("explosion-power", (double)0.0F);
               if (power > 0.0F) {
                  if (!this.w.b("explosion-self-damage", false)) {
                     PaleCannonAbilities.this.blastImmune = this.shooter.getUniqueId();
                  }

                  PaleCannonAbilities.this.blastSilence = true;

                  try {
                     world.createExplosion(loc, power, false, false, this.shooter);
                  } finally {
                     PaleCannonAbilities.this.blastImmune = null;
                     PaleCannonAbilities.this.blastSilence = false;
                  }
               }

               Fx.sound(loc, "entity.generic.explode", 1.5F, 0.5F);
               double aoe = this.w.d("shoot-aoe-damage", (double)25.0F);
               double aoeRadius = this.w.d("shoot-aoe-radius", (double)4.0F);
               if (aoe > (double)0.0F) {
                  for(Entity en : world.getNearbyEntities(loc, aoeRadius, aoeRadius, aoeRadius)) {
                     if (en instanceof LivingEntity) {
                        LivingEntity le = (LivingEntity)en;
                        if (!(le.getLocation().add((double)0.0F, le.getHeight() / (double)2.0F, (double)0.0F).distance(loc) > aoeRadius)) {
                           if (le.getUniqueId().equals(this.shooter.getUniqueId())) {
                              if (!this.w.b("explosion-self-damage", false)) {
                                 continue;
                              }
                           } else if (!Fx.valid(this.shooter, le)) {
                              continue;
                           }

                           Vector keep = le.getVelocity();
                           le.setNoDamageTicks(0);
                           Fx.pierce(le, aoe, this.shooter);
                           le.setVelocity(keep);
                           Fx.clearIframes(le);
                        }
                     }
                  }
               }

               for(Roots r : new ArrayList(PaleCannonAbilities.this.roots)) {
                  r.destroyNear(loc, aoeRadius);
               }

               Fx.sound(loc, "entity.creaking.death", 1.5F, 1.0F);
               Fx.spawnParticle((World)world, Particle.EXPLOSION_EMITTER, loc, 1);
               Fx.spawnParticle((World)world, Particle.ITEM, loc, 150, 0.1, 0.1, 0.1, (double)0.5F, new ItemStack(Material.RESIN_CLUMP));
               Fx.spawnParticle((World)world, Particle.ITEM, loc, 150, 0.1, 0.1, 0.1, (double)0.5F, new ItemStack(Material.PALE_MOSS_BLOCK));
               this.mistCloud(loc);
               this.cleanup();
            }
         }
      }

      private void mistCloud(Location loc) {
         int dur = this.w.i("cloud-duration-ticks", 600);
         double radius = this.w.d("cloud-radius", (double)3.0F);
         int effDur = this.w.i("effect-duration-ticks", 1000);
         Fx.sound(loc, "entity.splash_potion.break", 1.0F, 0.9F + (float)Fx.RNG.nextDouble() * 0.2F);
         loc.getWorld().spawn(loc.clone().add((double)0.0F, 0.1, (double)0.0F), AreaEffectCloud.class, (c) -> {
            c.setDuration(dur);
            c.setWaitTime(10);
            c.setRadius((float)radius);
            c.setRadiusPerTick((float)(-radius / (double)dur));
            c.setRadiusOnUse(-0.5F);
            c.setBasePotionType(PotionType.AWKWARD);
            c.setColor(org.bukkit.Color.fromRGB(6513507));
            c.addCustomEffect(new PotionEffect(PotionEffectType.UNLUCK, effDur, 0, false, true, true), true);
         });
      }

      void cleanup() {
         if (!this.cleaned) {
            this.cleaned = true;
            Fx.remove(this.display);
            PaleCannonAbilities.this.projectiles.remove(this);
            this.cancel();
         }
      }
   }

   private final class Arch {
      final Roots roots;
      final Location base;
      final Vector forward;
      final int born;
      final List<BlockDisplay> parts = new ArrayList();
      Silverfish carrier;
      boolean gone;

      Arch(Roots roots, Location base, Vector forward, int born) {
         this.roots = roots;
         this.base = base;
         this.forward = forward;
         this.born = born;
      }

      Location center() {
         return this.base.clone().add((double)0.0F, (double)1.0F, (double)0.0F);
      }
   }

   private static record RootHit(Arch arch, double dist, Location pos) {
   }

   private final class Roots extends BukkitRunnable {
      private final Player owner;
      private final double damage;
      private final double speed;
      private final int archLife;
      private final int hitCooldown;
      private final boolean useModel;
      private final List<Arch> archs = new ArrayList();
      private final Map<UUID, Integer> hitCd = new HashMap();
      private final Set<UUID> projectileHit = new HashSet();
      private final Location proj;
      private final BlockData wood;
      private Vector dir;
      private int age;
      private boolean cleaned;

      Roots(Player owner, Weapon w) {
         this.wood = Material.PALE_OAK_WOOD.createBlockData();
         this.dir = new Vector(1, 0, 0);
         this.owner = owner;
         this.damage = w.d("roots-damage", (double)5.0F);
         this.speed = w.d("roots-speed", 0.9);
         this.archLife = Math.max(1, w.i("roots-arch-life-ticks", 100));
         this.hitCooldown = w.i("roots-hit-cooldown-ticks", 10);
         this.useModel = ModelEngineHook.hasBlueprint("altarsmp_pale_roots");
         this.proj = owner.getLocation().clone();
         Vector look = owner.getEyeLocation().getDirection().setY(0);
         if (look.lengthSquared() > 1.0E-4) {
            this.dir = look.normalize();
         }

      }

      public void run() {
         if (!this.cleaned) {
            if (!this.owner.isOnline()) {
               this.cleanup();
            } else {
               this.hitCd.replaceAll((k, v) -> v - 1);
               this.hitCd.entrySet().removeIf((en) -> (Integer)en.getValue() <= 0);
               if (this.age < 40) {
                  Vector look = this.owner.getEyeLocation().getDirection().setY(0);
                  if (look.lengthSquared() > 1.0E-4) {
                     Vector aim = this.owner.getLocation().toVector().add(look.normalize().multiply(100)).subtract(this.proj.toVector()).setY(0);
                     if (aim.lengthSquared() > 1.0E-4) {
                        this.dir = aim.normalize();
                     }
                  }

                  this.proj.add(this.dir.clone().multiply(this.speed));
                  Fx.spawnParticle((World)this.proj.getWorld(), Particle.ITEM, this.proj, 5, (double)0.0F, (double)0.0F, (double)0.0F, 0.2, new ItemStack(Material.PALE_OAK_WOOD));
                  Fx.sound(this.proj, "entity.creaking.step", 1.0F, 1.0F);
                  if (this.age % 2 == 0) {
                     this.spawnArch();
                  }

                  this.projectileHits();
               }

               this.applyContacts();

               for(Arch a : new ArrayList(this.archs)) {
                  if (!a.gone && this.age - a.born >= this.archLife) {
                     this.destroyArch(a);
                  }
               }

               if (++this.age >= 40 + this.archLife + 2) {
                  this.cleanup();
               }

            }
         }
      }

      private Location ground(Location l) {
         Location b = l.clone();
         int min = b.getWorld().getMinHeight();

         for(int i = 0; i < 4 && b.getBlock().getType().isSolid(); ++i) {
            b.add((double)0.0F, (double)1.0F, (double)0.0F);
         }

         for(int i = 0; i < 8 && b.getY() > (double)min && !b.clone().subtract((double)0.0F, (double)1.0F, (double)0.0F).getBlock().getType().isSolid(); ++i) {
            b.subtract((double)0.0F, (double)1.0F, (double)0.0F);
         }

         b.setY(Math.floor(b.getY()));
         return b;
      }

      private void spawnArch() {
         Location base = this.ground(this.proj);
         Arch a = PaleCannonAbilities.this.new Arch(this, base, this.dir.clone(), this.age);
         this.archs.add(a);
         Fx.sound(base, "entity.creaking.attack", 1.0F, 1.0F);
         if (!this.useModel || !this.spawnModel(a)) {
            for(int i = 0; i < 5; ++i) {
               Bukkit.getScheduler().runTaskLater(PaleCannonAbilities.this.plugin, () -> {
                  if (!a.gone && !this.cleaned) {
                     this.spawnPart(a, i);
                  }

               }, (long)i);
            }

         }
      }

      private boolean spawnModel(Arch a) {
         Location at = a.base.clone().setDirection(a.forward);
         Silverfish sf = (Silverfish)Fx.track((Silverfish)at.getWorld().spawn(at, Silverfish.class, (e) -> {
            e.setAI(false);
            e.setSilent(true);
            e.setInvisible(true);
            e.setCollidable(false);
            e.setPersistent(false);
            e.setRemoveWhenFarAway(false);
            AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
            if (max != null) {
               max.setBaseValue((double)20.0F);
            }

            e.setHealth((double)20.0F);
         }));
         if (!ModelEngineHook.apply(sf, "altarsmp_pale_roots", "start", false)) {
            Fx.remove(sf);
            return false;
         } else {
            a.carrier = sf;
            PaleCannonAbilities.this.carriers.put(sf.getUniqueId(), a);
            return true;
         }
      }

      private Location partLoc(Arch a, int i) {
         Vector o = PaleCannonAbilities.OFFSETS[i];
         return a.base.clone().add(a.forward.clone().multiply(o.getX())).add((double)0.0F, o.getY(), (double)0.0F);
      }

      private Transformation transform(float rollDeg, float yawRad) {
         Quaternionf q = (new Quaternionf()).rotateY(-yawRad).rotateX((float)Math.toRadians((double)rollDeg));
         Vector3f t = (new Vector3f(-0.5F, -0.5F, -0.5F)).rotate(q);
         return new Transformation(t, q, new Vector3f(1.0F, 1.0F, 1.0F), new Quaternionf());
      }

      private void spawnPart(Arch a, int i) {
         Location fin = this.partLoc(a, i);
         Location start;
         float startRoll;
         if (i == 0) {
            start = fin.clone().subtract((double)0.0F, (double)1.0F, (double)0.0F);
            startRoll = 0.0F;
         } else {
            start = this.partLoc(a, i - 1);
            startRoll = PaleCannonAbilities.ROLLS[i - 1];
         }

         float yawRad = (float)Math.toRadians((double)a.base.clone().setDirection(a.forward).getYaw());
         fin.setYaw(0.0F);
         fin.setPitch(0.0F);
         start.setYaw(0.0F);
         start.setPitch(0.0F);
         Transformation t0 = this.transform(startRoll, yawRad);
         Transformation t1 = this.transform(PaleCannonAbilities.ROLLS[i], yawRad);
         BlockDisplay d = (BlockDisplay)Fx.track((BlockDisplay)start.getWorld().spawn(start, BlockDisplay.class, (e) -> {
            e.setBlock(this.wood);
            e.setPersistent(false);
            e.setTransformation(t0);
         }));
         a.parts.add(d);
         Bukkit.getScheduler().runTaskLater(PaleCannonAbilities.this.plugin, () -> {
            if (d.isValid()) {
               d.setInterpolationDelay(0);
               d.setInterpolationDuration(4);
               d.setTeleportDuration(4);
               d.setTransformation(t1);
               d.teleport(fin);
            }
         }, 1L);
      }

      private void projectileHits() {
         for(Entity e : this.proj.getWorld().getNearbyEntities(this.proj, (double)1.0F, (double)1.5F, (double)1.0F)) {
            if (e instanceof LivingEntity le) {
               if (!le.equals(this.owner) && !PaleCannonAbilities.this.carriers.containsKey(le.getUniqueId()) && Fx.valid(this.owner, le) && this.projectileHit.add(le.getUniqueId())) {
                  Fx.hit(le, (double)25.0F, this.owner, DamageType.MOB_ATTACK);
                  le.addPotionEffect(new PotionEffect(PotionEffectType.UNLUCK, 6000, 0));
                  le.setVelocity(new Vector((double)0.0F, 0.8, (double)0.0F));
               }
            }
         }

      }

      private boolean immune(LivingEntity le) {
         if (le instanceof Player pl) {
            if (PaleCannonAbilities.this.plugin.roles() != null) {
               String role = PaleCannonAbilities.this.plugin.roles().roleOf(pl);
               return role != null && role.contains("PALE");
            }
         }

         return false;
      }

      private void applyContacts() {
         for(Arch a : this.archs) {
            if (!a.gone) {
               Location c = a.base;

               for(Entity e : c.getWorld().getNearbyEntities(c, (double)1.5F, (double)1.5F, (double)1.5F)) {
                  if (e instanceof LivingEntity) {
                     LivingEntity le = (LivingEntity)e;
                     if (!le.equals(this.owner) && !PaleCannonAbilities.this.carriers.containsKey(le.getUniqueId()) && Fx.valid(this.owner, le) && !this.immune(le) && !this.hitCd.containsKey(le.getUniqueId()) && !(le.getLocation().distanceSquared(c) > (double)2.25F)) {
                        this.hitCd.put(le.getUniqueId(), this.hitCooldown);
                        Fx.sound(le.getLocation(), "enchant.thorns.hit", 1.0F, 1.0F);
                        Fx.hit(le, this.damage, this.owner, DamageType.MOB_ATTACK);
                        le.addPotionEffect(new PotionEffect(PotionEffectType.UNLUCK, 6000, 0));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 1));
                        Vector away = le.getLocation().toVector().subtract(c.toVector()).setY(0);
                        if (away.lengthSquared() < 1.0E-4) {
                           away = a.forward.clone();
                        }

                        le.setVelocity(away.normalize().multiply((double)0.5F).setY(0.2));
                     }
                  }
               }
            }
         }

      }

      void destroyNear(Location at, double radius) {
         for(Arch a : new ArrayList(this.archs)) {
            if (!a.gone && a.center().getWorld() == at.getWorld() && a.center().distanceSquared(at) <= radius * radius) {
               this.destroyArch(a);
            }
         }

      }

      void destroyArch(Arch a) {
         if (!a.gone) {
            a.gone = true;
            Location at = a.center();
            Fx.spawnParticle((World)at.getWorld(), Particle.ITEM, at, 100, (double)0.5F, (double)0.5F, (double)0.5F, 0.3, new ItemStack(Material.PALE_OAK_WOOD));
            Fx.sound(at, "entity.creaking.death", 1.0F, 0.9F + (float)Fx.RNG.nextDouble() * 0.2F);

            for(BlockDisplay d : a.parts) {
               Fx.remove(d);
            }

            a.parts.clear();
            if (a.carrier != null) {
               PaleCannonAbilities.this.carriers.remove(a.carrier.getUniqueId());
               ModelEngineHook.remove(a.carrier);
               Fx.remove(a.carrier);
               a.carrier = null;
            }

         }
      }

      RootHit hitTest(Location from, Vector dir, double len) {
         if (!this.cleaned && from.getWorld() != null) {
            RootHit best = null;
            Vector o = from.toVector();

            for(Arch a : this.archs) {
               if (!a.gone && a.base.getWorld() == from.getWorld()) {
                  Vector c = a.center().toVector();
                  double t = Math.max((double)0.0F, Math.min(len, c.clone().subtract(o).dot(dir)));
                  Vector closest = o.clone().add(dir.clone().multiply(t));
                  if (!(closest.distanceSquared(c) > 1.44) && (best == null || t < best.dist())) {
                     best = new RootHit(a, t, closest.toLocation(from.getWorld()));
                  }
               }
            }

            return best;
         } else {
            return null;
         }
      }

      void cleanup() {
         if (!this.cleaned) {
            this.cleaned = true;
            PaleCannonAbilities.this.roots.remove(this);
            this.cancel();

            for(Arch a : new ArrayList(this.archs)) {
               if (!a.gone) {
                  a.gone = true;

                  for(BlockDisplay d : a.parts) {
                     Fx.remove(d);
                  }

                  a.parts.clear();
                  if (a.carrier != null) {
                     PaleCannonAbilities.this.carriers.remove(a.carrier.getUniqueId());
                     ModelEngineHook.remove(a.carrier);
                     Fx.remove(a.carrier);
                  }
               }
            }

            this.archs.clear();
            this.hitCd.clear();
         }
      }
   }
}
