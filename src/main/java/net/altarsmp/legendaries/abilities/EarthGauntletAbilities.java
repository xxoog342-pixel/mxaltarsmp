package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EarthGauntletAbilities {
   private static final String METEOR_COOLDOWN = "earth_meteor";
   private static final String METEOR_ACTIVE = "earth_meteor_active";
   private static final String MUD_COOLDOWN = "earth_mudslide";
   private static final String PULL = "earth_pull";
   private static final String MUDDED = "earth_muddied";
   private static final BlockData MUD;
   private static final BlockData PACKED_MUD;
   private static final BlockData MUD_BRICKS;
   private final AltarSMP plugin;
   private final Map<UUID, BukkitTask> auras = new HashMap();
   private final Map<UUID, UUID> pullable = new HashMap();
   private final Map<UUID, BukkitTask> muddyAuras = new HashMap();
   private final Map<UUID, Trail> heldTrails = new HashMap();
   private final Set<Trail> liveTrails = new HashSet();
   private final Set<BukkitRunnable> runningSlides = new HashSet();

   public EarthGauntletAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void onSwap(Player p, Weapon w) {
      if (!this.plugin.stun().isStunned((Entity)p)) {
         if (p.isSneaking()) {
            if (this.pullable.containsKey(p.getUniqueId())) {
               this.pull(p, w);
            } else {
               this.mudslide(p, w);
            }
         } else {
            this.meteorStrike(p, w);
         }

      }
   }

   public void onMelee(Player p, LivingEntity victim, Weapon w) {
      p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0F, 0.6F);
      if (this.plugin.cooldowns().active(p, "earth_meteor_active")) {
         this.meteorHit(p, victim, w);
      }

   }

   public boolean charged(Player p) {
      return this.plugin.cooldowns().active(p, "earth_meteor_active");
   }

   private void meteorStrike(final Player p, Weapon w) {
      if (!this.charged(p) && this.plugin.cooldowns().ready(p, "earth_meteor")) {
         final UUID id = p.getUniqueId();
         World world = p.getWorld();
         Location chest = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
         world.playSound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, SoundCategory.PLAYERS, 1.0F, 1.0F);
         Fx.spawnParticle((World)world, Particle.WITCH, chest, 40, (double)0.5F, 0.6, (double)0.5F, 0.06);
         Fx.spawnParticle((World)world, Particle.BLOCK, chest, 40, (double)0.5F, 0.6, (double)0.5F, 0.1, MUD_BRICKS);
         int window = Math.max(1, w.ticks("meteor-strike-window-seconds", (double)30.0F));
         this.plugin.cooldowns().start(p, "earth_meteor_active", (Component)Text.parse("&a&lMeteor Strike"), Color.GREEN, window, () -> this.plugin.cooldowns().start(p, "earth_meteor", "&e&lMeteor Strike", Color.YELLOW, w.ticks("meteor-strike-cooldown-seconds", (double)35.0F)));
         BukkitTask old = (BukkitTask)this.auras.remove(id);
         if (old != null) {
            old.cancel();
         }

         this.auras.put(id, (new BukkitRunnable() {
            public void run() {
               if (p.isOnline() && !p.isDead() && EarthGauntletAbilities.this.charged(p)) {
                  Location c = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
                  World pw = p.getWorld();
                  Fx.spawnParticle((World)pw, Particle.WITCH, c, 3, 0.35, (double)0.5F, 0.35, 0.01);
                  Fx.spawnParticle((World)pw, Particle.BLOCK, c, 6, 0.4, 0.6, 0.4, 0.05, EarthGauntletAbilities.MUD_BRICKS);
               } else {
                  EarthGauntletAbilities.this.auras.remove(id);
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L));
      }
   }

   private void meteorHit(Player p, LivingEntity victim, Weapon w) {
      this.plugin.cooldowns().cancel(p, "earth_meteor_active", false);
      BukkitTask aura = (BukkitTask)this.auras.remove(p.getUniqueId());
      if (aura != null) {
         aura.cancel();
      }

      this.plugin.cooldowns().start(p, "earth_meteor", "&e&lMeteor Strike", Color.YELLOW, w.ticks("meteor-strike-cooldown-seconds", (double)35.0F));
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (victim.isValid() && !victim.isDead()) {
            World world = victim.getWorld();
            Location at = victim.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
            world.playSound(victim.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.0F, 1.0F);
            world.playSound(victim.getLocation(), Sound.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.PLAYERS, 1.0F, 1.0F);
            Fx.spawnParticle((World)world, Particle.EXPLOSION_EMITTER, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            Fx.spawnParticle((World)world, Particle.GUST_EMITTER_LARGE, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            Fx.spawnParticle((World)world, Particle.BLOCK, at, 40, 0.6, 0.8, 0.6, 0.2, PACKED_MUD);
            Fx.spawnParticle((World)world, Particle.FLAME, at, 30, (double)0.5F, 0.6, (double)0.5F, 0.05);
            final Location burnAt = victim.getLocation();
            final int burnTicks = Math.max(0, w.i("meteor-flame-ticks", 30));
            if (burnTicks > 0) {
               (new BukkitRunnable() {
                  int age;

                  public void run() {
                     if (this.age++ >= burnTicks) {
                        this.cancel();
                     } else {
                        for(int i = 0; i < 2; ++i) {
                           Location f = burnAt.clone().add((Fx.RNG.nextDouble() - (double)0.5F) * 1.4, Fx.RNG.nextDouble() * 0.6, (Fx.RNG.nextDouble() - (double)0.5F) * 1.4);
                           Fx.spawnParticle((World)burnAt.getWorld(), Particle.FLAME, f, 1, 0.02, 0.1, 0.02, 0.01);
                        }

                     }
                  }
               }).runTaskTimer(this.plugin, 0L, 1L);
            }

            victim.setNoDamageTicks(0);
            Fx.pierce(victim, w.d("meteor-strike-damage", (double)4.0F), p);
            victim.playHurtAnimation(0.0F);
            Vector dir = victim.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (dir.lengthSquared() < 1.0E-4) {
               dir = p.getLocation().getDirection().setY(0);
            }

            if (dir.lengthSquared() < 1.0E-4) {
               dir = new Vector(0, 0, 1);
            }

            double kb = w.d("meteor-strike-knockback", (double)3.5F);
            victim.setVelocity(dir.normalize().multiply(kb).setY(0.35));
            int stun = w.i("meteor-strike-stun-ticks", 15);
            if (stun > 0) {
               Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                  if (victim.isValid() && !victim.isDead()) {
                     this.plugin.stun().apply(victim, stun, false);
                     victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, SoundCategory.PLAYERS, 1.0F, 0.8F);
                  }

               }, 10L);
            }

         }
      });
   }

   private void mudslide(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "earth_mudslide")) {
         this.plugin.cooldowns().start(p, "earth_mudslide", "&e&lMudslide", Color.YELLOW, w.ticks("mudslide-cooldown-seconds", (double)40.0F));
         p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_INHALE, SoundCategory.PLAYERS, 1.0F, 1.0F);
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline() && !p.isDead()) {
               this.launchMud(p, w);
            }

         }, (long)Math.max(0, w.i("mudslide-delay-ticks", 13)));
      }
   }

   private void launchMud(final Player p, final Weapon w) {
      p.swingMainHand();
      Vector dir = p.getEyeLocation().getDirection().normalize();
      final Location start = p.getEyeLocation();
      final float size = (float)Math.max((double)0.5F, w.d("mudslide-display-size", (double)1.5F));
      final BlockDisplay display = Fx.blockDisplay(start, Material.MUD, size);
      final Vector flat = dir.clone().setY(0);
      if (flat.lengthSquared() < 1.0E-4) {
         flat.copy(new Vector(0, 0, 1));
      }

      flat.normalize();
      final Vector right = flat.clone().crossProduct(new Vector(0, 1, 0)).normalize();
      final double maxDist = w.d("mudslide-range", (double)50.0F);
      final double speed = Math.max(0.2, w.d("mudslide-speed", 0.9));
      final boolean mudTrail = w.bRaw("block-damage", true);
      final boolean trampleBlocks = w.b("block-damage", true);
      double curveStart = w.d("mudslide-curve-start", 0.35);
      final double curveAt = curveStart + Fx.RNG.nextDouble() * 0.15;
      final double curveBase = w.d("mudslide-curve-rate", 0.012);
      final int rollParticles = Math.max(0, w.i("mudslide-roll-particles", 14));
      final Trail trail = new Trail();
      this.liveTrails.add(trail);
      BukkitRunnable slide = new BukkitRunnable() {
         double travelled;
         float angle;
         final Location cur = start.clone();
         boolean curving;
         int curveSign;
         double curveRate;

         public void run() {
            if (p.isOnline() && display.isValid()) {
               this.angle += 0.35F;
               double stepSize = (double)0.25F;
               int steps = (int)Math.ceil(speed / (double)0.25F);
               double step = speed / (double)steps;
               World world = this.cur.getWorld();

               for(int s = 0; s < steps; ++s) {
                  double nx = this.cur.getX() + flat.getX() * step;
                  double nz = this.cur.getZ() + flat.getZ() * step;
                  int bx = (int)Math.floor(nx);
                  int bz = (int)Math.floor(nz);
                  int top = (int)Math.floor(this.cur.getY() + (double)3.0F);
                  int bottom = Math.max(world.getMinHeight(), (int)Math.floor(this.cur.getY() - (double)4.0F));
                  int groundY = Integer.MIN_VALUE;

                  for(int y = top; y >= bottom; --y) {
                     if (world.getBlockAt(bx, y, bz).getType().isSolid()) {
                        groundY = y;
                        break;
                     }
                  }

                  boolean climbing = false;
                  if (groundY != Integer.MIN_VALUE) {
                     double targetY = (double)groundY + (double)1.25F + (double)size * (double)0.5F;
                     if (targetY > this.cur.getY() + 0.2) {
                        climbing = true;
                        double climb = step * 0.45;
                        this.cur.add((double)0.0F, climb, (double)0.0F);
                        this.travelled += climb;
                        Block w1 = world.getBlockAt(bx, (int)Math.floor(this.cur.getY()), bz);
                        Block w2 = world.getBlockAt(bx, (int)Math.floor(this.cur.getY() - (double)1.0F), bz);
                        if (mudTrail) {
                           EarthGauntletAbilities.this.infect(w1, trail);
                           EarthGauntletAbilities.this.infect(w2, trail);
                           EarthGauntletAbilities.this.infect(w1.getRelative(EarthGauntletAbilities.rightFace(right)), trail);
                           EarthGauntletAbilities.this.infect(w2.getRelative(EarthGauntletAbilities.rightFace(right)), trail);
                        }
                     } else {
                        this.cur.setX(nx);
                        this.cur.setZ(nz);
                        this.cur.setY(targetY);
                        this.travelled += step;
                        if (mudTrail) {
                           Block centre = world.getBlockAt(bx, groundY, bz);
                           EarthGauntletAbilities.this.infect(centre, trail);
                           EarthGauntletAbilities.this.infect(centre.getRelative(EarthGauntletAbilities.rightFace(right)), trail);
                        }
                     }
                  } else {
                     this.cur.setX(nx);
                     this.cur.setZ(nz);
                     this.cur.subtract((double)0.0F, step, (double)0.0F);
                     this.travelled += step;
                  }

                  if (trampleBlocks) {
                     EarthGauntletAbilities.this.trample(this.cur, right);
                  }

                  if (this.travelled / maxDist >= curveAt && !climbing) {
                     if (!this.curving) {
                        this.curving = true;
                        this.curveSign = Fx.RNG.nextBoolean() ? 1 : -1;
                        this.curveRate = curveBase + Fx.RNG.nextDouble() * curveBase * 0.8;
                     }

                     flat.rotateAroundY((double)this.curveSign * this.curveRate);
                     right.copy(flat.clone().crossProduct(new Vector(0, 1, 0)).normalize());
                  }

                  if (this.travelled >= maxDist) {
                     EarthGauntletAbilities.this.impact(this.cur);
                     this.finish(true);
                     return;
                  }

                  LivingEntity hit = EarthGauntletAbilities.this.findHit(p, this.cur);
                  if (hit != null) {
                     EarthGauntletAbilities.this.hitEntity(p, hit, trail, w);
                     EarthGauntletAbilities.this.impact(hit.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F));
                     this.finish(false);
                     return;
                  }
               }

               EarthGauntletAbilities.updateDisplay(display, this.cur, flat, this.angle, size);
               if (rollParticles > 0) {
                  World pw = this.cur.getWorld();
                  Location mid = this.cur.clone().add((double)0.0F, -0.3, (double)0.0F);
                  Fx.spawnParticle((World)pw, Particle.BLOCK, mid, rollParticles, 0.9, 0.6, 0.9, 0.15, EarthGauntletAbilities.MUD);
                  Fx.spawnParticle((World)pw, Particle.BLOCK, mid.clone().add((double)0.0F, -0.6, (double)0.0F), Math.max(1, rollParticles / 3), (double)1.0F, 0.2, (double)1.0F, 0.1, EarthGauntletAbilities.PACKED_MUD);
               }

            } else {
               this.finish(false);
            }
         }

         private void finish(boolean clearTrail) {
            Fx.remove(display);
            EarthGauntletAbilities.this.runningSlides.remove(this);
            this.cancel();
            if (clearTrail || !EarthGauntletAbilities.this.heldTrails.containsValue(trail)) {
               EarthGauntletAbilities.this.restore(trail);
            }

         }
      };
      this.runningSlides.add(slide);
      slide.runTaskTimer(this.plugin, 0L, 1L);
   }

   private LivingEntity findHit(Player owner, Location at) {
      for(Entity e : at.getWorld().getNearbyEntities(at, (double)2.5F, (double)2.5F, (double)2.5F)) {
         if (Fx.valid(owner, e)) {
            LivingEntity le = (LivingEntity)e;
            if (le.getBoundingBox().expand(0.9).contains(at.getX(), at.getY(), at.getZ())) {
               return le;
            }
         }
      }

      return null;
   }

   private void hitEntity(Player p, LivingEntity victim, Trail trail, Weapon w) {
      World world = victim.getWorld();
      Fx.pierce(victim, w.d("mudslide-damage", (double)4.0F), p);
      victim.playHurtAnimation(0.0F);
      world.playSound(victim.getLocation(), Sound.BLOCK_SPONGE_ABSORB, SoundCategory.PLAYERS, 1.0F, 0.5F);
      p.playSound(p.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, SoundCategory.PLAYERS, 1.0F, 0.7F);
      int debuff = Math.max(1, w.i("mudslide-debuff-seconds", 4)) * 20;
      int slow = Math.max(0, w.i("mudslide-slowness-level", 3));
      if (slow > 0) {
         victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, debuff, slow - 1, false, false, true));
      }

      Fx.spawnParticle((World)world, Particle.BLOCK, victim.getLocation().add((double)0.0F, (double)0.5F, (double)0.0F), 170, 0.6, 0.8, 0.6, 0.4, MUD);
      if (victim instanceof Player vp) {
         this.plugin.cooldowns().start(vp, "earth_muddied", (Component)Text.parse("&4&l‼ &c&lMuddied &4&l‼"), Color.RED, debuff, (Runnable)null);
      }

      this.muddyAura(victim, debuff, w);
      UUID id = p.getUniqueId();
      this.pullable.put(id, victim.getUniqueId());
      this.heldTrails.put(id, trail);
      this.plugin.cooldowns().start(p, "earth_pull", (Component)Text.parse("&2&l‼ &a&lPull Target &2&l‼"), Color.GREEN, debuff, () -> {
         this.pullable.remove(id);
         Trail t = (Trail)this.heldTrails.remove(id);
         if (t != null) {
            this.restore(t);
         }

      });
   }

   private void muddyAura(final LivingEntity victim, final int ticks, Weapon w) {
      final UUID vid = victim.getUniqueId();
      BukkitTask old = (BukkitTask)this.muddyAuras.remove(vid);
      if (old != null) {
         old.cancel();
      }

      final int count = Math.max(1, w.i("muddied-particle-count", 6));
      this.muddyAuras.put(vid, (new BukkitRunnable() {
         int age;

         public void run() {
            boolean var10000;
            label26: {
               if (victim instanceof Player) {
                  Player vp = (Player)victim;
                  if (!EarthGauntletAbilities.this.plugin.cooldowns().active(vp, "earth_muddied")) {
                     var10000 = true;
                     break label26;
                  }
               }

               var10000 = false;
            }

            boolean barGone = var10000;
            if (victim.isValid() && !victim.isDead() && this.age++ < ticks && !barGone) {
               double h = Math.max((double)0.5F, victim.getHeight());
               Location c = victim.getLocation().add((double)0.0F, h * (double)0.5F, (double)0.0F);
               Fx.spawnParticle((World)victim.getWorld(), Particle.BLOCK, c, count, 0.35, h * 0.4, 0.35, 0.05, EarthGauntletAbilities.MUD);
               if (this.age % 10 == 0) {
                  victim.getWorld().playSound(c, Sound.BLOCK_MUD_BREAK, SoundCategory.PLAYERS, 0.5F, 0.8F);
               }

            } else {
               EarthGauntletAbilities.this.muddyAuras.remove(vid);
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L));
   }

   private void pull(final Player p, Weapon w) {
      UUID victimId = (UUID)this.pullable.get(p.getUniqueId());
      if (victimId != null) {
         BukkitTask aura = (BukkitTask)this.muddyAuras.remove(victimId);
         if (aura != null) {
            aura.cancel();
         }
      }

      this.plugin.cooldowns().cancel(p, "earth_pull", true);
      this.pullable.remove(p.getUniqueId());
      Trail t = (Trail)this.heldTrails.remove(p.getUniqueId());
      if (t != null) {
         this.restore(t);
      }

      if (victimId != null) {
         Entity ent = Bukkit.getEntity(victimId);
         if (ent instanceof LivingEntity) {
            final LivingEntity victim = (LivingEntity)ent;
            if (!victim.isDead() && victim.isValid()) {
               if (victim.getWorld() != p.getWorld()) {
                  return;
               }

               if (victim instanceof Player) {
                  Player vp = (Player)victim;
                  this.plugin.cooldowns().cancel(vp, "earth_muddied", false);
               }

               victim.removePotionEffect(PotionEffectType.SLOWNESS);
               final double pullSpeed = w.d("mudslide-pull-speed", (double)1.5F);
               (new BukkitRunnable() {
                  int ticks;

                  public void run() {
                     if (p.isOnline() && victim.isValid() && !victim.isDead() && victim.getWorld() == p.getWorld()) {
                        Location v = victim.getLocation();
                        Location target = p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F);
                        if (v.getBlock().getRelative(BlockFace.UP).getType().isSolid()) {
                           victim.setVelocity(new Vector(0, -1, 0));
                        }

                        Vector diff = target.toVector().subtract(v.toVector().add(new Vector(0, 1, 0)));
                        double len = diff.length();
                        if (len > (double)0.5F) {
                           Vector step = diff.clone().normalize();

                           for(double d = (double)0.0F; d < len; d += 0.4) {
                              Location pt = v.clone().add((double)0.0F, (double)1.0F, (double)0.0F).add(step.clone().multiply(d));
                              Fx.spawnParticle((World)pt.getWorld(), Particle.BLOCK_CRUMBLE, pt, 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F, EarthGauntletAbilities.MUD);
                           }
                        }

                        double hx = v.getX() - target.getX();
                        double hz = v.getZ() - target.getZ();
                        if (!(hx * hx + hz * hz < (double)1.0F) && !(v.distanceSquared(target) < (double)2.0F) && this.ticks <= 60) {
                           if (this.ticks % 2 == 0) {
                              victim.getWorld().playSound(v, Sound.BLOCK_PACKED_MUD_BREAK, SoundCategory.PLAYERS, 1.0F, 0.5F);
                           }

                           Vector pullVec = target.toVector().subtract(v.toVector());
                           if (pullVec.length() > pullSpeed) {
                              pullVec.normalize().multiply(pullSpeed);
                           }

                           if (v.getBlock().getRelative(BlockFace.DOWN).getType().isSolid() && pullVec.getY() < 0.3) {
                              pullVec.setY(0.3);
                           }

                           victim.setVelocity(pullVec);
                           ++this.ticks;
                        } else {
                           victim.setVelocity(new Vector((double)0.0F, -0.1, (double)0.0F));
                           victim.setFallDistance(0.0F);
                           this.cancel();
                        }
                     } else {
                        this.cancel();
                     }
                  }
               }).runTaskTimer(this.plugin, 0L, 1L);
               return;
            }
         }

      }
   }

   private static BlockFace rightFace(Vector right) {
      if (Math.abs(right.getX()) > Math.abs(right.getZ())) {
         return right.getX() > (double)0.0F ? BlockFace.EAST : BlockFace.WEST;
      } else {
         return right.getZ() > (double)0.0F ? BlockFace.SOUTH : BlockFace.NORTH;
      }
   }

   private void infect(Block b, Trail trail) {
      Material m = b.getType();
      if (m.isSolid() && m != Material.MUD && m != Material.BEDROCK && !(m.getHardness() < 0.0F)) {
         if (!(b.getState(false) instanceof TileState)) {
            trail.blocks.add(b.getState());
            b.setType(Material.MUD, false);
            World w = b.getWorld();
            Location c = b.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F);
            w.playSound(c, Sound.BLOCK_MUD_PLACE, SoundCategory.BLOCKS, 1.3F, 0.5F);
            Fx.spawnParticle((World)w, Particle.BLOCK, c, 16, 0.4, 0.4, 0.4, 0.3, MUD);
         }
      }
   }

   private void trample(Location loc, Vector right) {
      Block base = loc.getBlock();
      Block[] around = new Block[]{base, base.getRelative(BlockFace.UP), base.getRelative(BlockFace.DOWN), base.getRelative(rightFace(right)), base.getRelative(rightFace(right).getOppositeFace())};

      for(Block b : around) {
         if (trampleable(b.getType())) {
            b.breakNaturally();
         }
      }

   }

   private static boolean trampleable(Material m) {
      if (!m.isAir() && !m.isSolid()) {
         if (m == Material.COBWEB) {
            return true;
         } else {
            String n = m.name();

            for(String keep : new String[]{"FLOWER", "FERN", "BUSH", "BERRY", "VINE", "MUSHROOM", "FUNGUS", "ROOTS", "SPROUTS", "LILY", "DRIPLEAF", "LICHEN", "SAPLING", "BAMBOO", "CACTUS", "SUGAR_CANE", "KELP", "SEAGRASS", "WHEAT", "CARROT", "POTATO", "BEETROOT", "WATER", "LAVA", "FIRE", "LIGHT", "SIGN", "BANNER", "TORCH", "LANTERN", "CAMPFIRE", "TRAPDOOR", "DOOR", "BUTTON", "PRESSURE_PLATE", "RAIL", "REDSTONE", "EYEBLOSSOM", "PETALS", "TULIP", "ROSE"}) {
               if (n.contains(keep)) {
                  return false;
               }
            }

            return n.contains("GRASS") && m != Material.GRASS_BLOCK;
         }
      } else {
         return false;
      }
   }

   private void impact(Location at) {
      World w = at.getWorld();
      w.playSound(at, Sound.BLOCK_MUD_BREAK, SoundCategory.PLAYERS, 1.65F, 0.5F);
      w.playSound(at, Sound.BLOCK_MUD_BREAK, SoundCategory.PLAYERS, 1.5F, 0.5F);
      w.playSound(at, Sound.BLOCK_PACKED_MUD_BREAK, SoundCategory.PLAYERS, 1.2F, 0.5F);
      Location base = at.clone().add((double)0.0F, -0.2, (double)0.0F);
      Fx.spawnParticle((World)w, Particle.BLOCK, base, 140, 0.9, (double)0.5F, 0.9, 0.35, MUD);
      Fx.spawnParticle((World)w, Particle.BLOCK, base, 40, (double)0.5F, 0.2, (double)0.5F, 0.15, PACKED_MUD);
   }

   private static void updateDisplay(BlockDisplay d, Location at, Vector flat, float angle, float size) {
      Location loc = at.clone();
      loc.setDirection(flat);
      loc.setPitch(0.0F);
      d.setInterpolationDelay(0);
      d.setInterpolationDuration(1);
      Quaternionf q = (new Quaternionf()).rotationAxis(angle, 1.0F, 0.0F, 0.0F);
      Vector3f off = new Vector3f(-size / 2.0F, -size / 2.0F + 0.15F, -size / 2.0F);
      q.transform(off);
      d.setTransformation(new Transformation(off, q, new Vector3f(size, size, size), new Quaternionf()));
      d.teleport(loc);
   }

   private void restore(final Trail trail) {
      if (!trail.restoring) {
         trail.restoring = true;
         final int per = Math.max(1, this.plugin.weapons().get("earth_gauntlet") == null ? 2 : this.plugin.weapons().get("earth_gauntlet").i("mud-restore-per-step", 2));
         (new BukkitRunnable() {
            public void run() {
               if (trail.blocks.isEmpty()) {
                  EarthGauntletAbilities.this.liveTrails.remove(trail);
                  this.cancel();
               } else {
                  for(int i = 0; i < per && !trail.blocks.isEmpty(); ++i) {
                     BlockState st = (BlockState)trail.blocks.poll();
                     if (st.getBlock().getType() == Material.MUD) {
                        EarthGauntletAbilities.liftStanding(st.getBlock());
                        st.update(true, false);
                        Location c = st.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F);
                        c.getWorld().playSound(c, Sound.BLOCK_MUD_BREAK, SoundCategory.BLOCKS, 1.0F, 0.5F);
                        Fx.spawnParticle((World)c.getWorld(), Particle.BLOCK, c, 20, 0.3, 0.3, 0.3, 0.2, EarthGauntletAbilities.MUD);
                     }
                  }

               }
            }
         }).runTaskTimer(this.plugin, 0L, 2L);
      }
   }

   private static void liftStanding(Block block) {
      double top = (double)block.getY() + (double)1.0F;
      BoundingBox zone = new BoundingBox((double)block.getX(), (double)block.getY(), (double)block.getZ(), (double)block.getX() + (double)1.0F, top + 0.01, (double)block.getZ() + (double)1.0F);

      for(Entity en : block.getWorld().getNearbyEntities(zone)) {
         double feet = en.getBoundingBox().getMinY();
         if (feet >= top - 0.2 && feet < top) {
            Location l = en.getLocation();
            l.setY(top + 0.01);
            en.teleport(l);
            Vector v = en.getVelocity();
            if (v.getY() < (double)0.0F) {
               v.setY(0);
            }

            en.setVelocity(v);
         }
      }

   }

   public void cleanup(Player p) {
      UUID id = p.getUniqueId();
      BukkitTask aura = (BukkitTask)this.auras.remove(id);
      if (aura != null) {
         aura.cancel();
      }

      this.plugin.cooldowns().cancel(p, "earth_meteor_active", false);
      this.plugin.cooldowns().cancel(p, "earth_pull", true);
      this.plugin.cooldowns().cancel(p, "earth_muddied", false);
      BukkitTask muddy = (BukkitTask)this.muddyAuras.remove(id);
      if (muddy != null) {
         muddy.cancel();
      }

      this.pullable.remove(id);
      Trail t = (Trail)this.heldTrails.remove(id);
      if (t != null) {
         this.restore(t);
      }

   }

   public void shutdown() {
      for(BukkitTask t : this.auras.values()) {
         t.cancel();
      }

      this.auras.clear();

      for(BukkitTask t : this.muddyAuras.values()) {
         t.cancel();
      }

      this.muddyAuras.clear();

      for(BukkitRunnable r : new ArrayList(this.runningSlides)) {
         try {
            r.cancel();
         } catch (IllegalStateException var6) {
         }
      }

      this.runningSlides.clear();

      for(Trail t : new ArrayList(this.liveTrails)) {
         List<BlockState> all = new ArrayList(t.blocks);
         t.blocks.clear();

         for(BlockState st : all) {
            if (st.getBlock().getType() == Material.MUD) {
               st.update(true, false);
            }
         }
      }

      this.liveTrails.clear();
      this.pullable.clear();
      this.heldTrails.clear();
   }

   static {
      MUD = Material.MUD.createBlockData();
      PACKED_MUD = Material.PACKED_MUD.createBlockData();
      MUD_BRICKS = Material.MUD_BRICKS.createBlockData();
   }

   private static final class Trail {
      final LinkedList<BlockState> blocks = new LinkedList();
      boolean restoring;
   }
}
