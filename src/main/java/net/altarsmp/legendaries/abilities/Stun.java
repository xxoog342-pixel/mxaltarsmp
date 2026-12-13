package net.altarsmp.legendaries.abilities;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

public final class Stun implements Listener {
   private static final int BONES = 3;
   private static final double[] PHASE = new double[]{(double)0.0F, (double)2.0F, (double)4.0F};
   private static final float BONE_SCALE = 0.35F;
   private static final double ORBIT_RADIUS = (double)1.0F;
   private static final double ORBIT_HEIGHT = (double)1.0F;
   private static final double ORBIT_STEP = 0.10471975511965977;
   private final Set<UUID> selfTeleport = ConcurrentHashMap.newKeySet();
   private final AltarSMP plugin;
   private final NamespacedKey modKey;
   private final Set<UUID> stunned = ConcurrentHashMap.newKeySet();
   private final Map<UUID, BukkitRunnable> tasks = new ConcurrentHashMap();
   private final Map<UUID, float[]> lockedView = new ConcurrentHashMap();
   private final Map<UUID, FlightState> flight = new ConcurrentHashMap();

   public Stun(AltarSMP plugin) {
      this.plugin = plugin;
      this.modKey = new NamespacedKey(plugin, "stun");
   }

   public boolean isStunned(UUID id) {
      return this.stunned.contains(id);
   }

   public static boolean isGap(ItemStack it) {
      if (it == null) {
         return false;
      } else {
         Material m = it.getType();
         return m == Material.GOLDEN_APPLE || m == Material.ENCHANTED_GOLDEN_APPLE;
      }
   }

   public boolean isHoldingGap(Player p) {
      return isGap(p.getInventory().getItemInMainHand()) || isGap(p.getInventory().getItemInOffHand());
   }

   public boolean isStunned(Entity e) {
      return this.stunned.contains(e.getUniqueId());
   }

   public void apply(LivingEntity t, int ticks) {
      this.apply(t, ticks, true);
   }

   public void apply(final LivingEntity t, final int ticks, final boolean visuals) {
      final UUID id = t.getUniqueId();
      if (this.stunned.add(id)) {
         boolean var10000;
         label39: {
            if (t instanceof Mob) {
               Mob m = (Mob)t;
               if (!m.hasAI()) {
                  var10000 = false;
                  break label39;
               }
            }

            var10000 = true;
         }

         final boolean hadAi = var10000;
         if (t instanceof Mob) {
            Mob m = (Mob)t;
            m.setAI(false);
         }

         this.lock(t, true);
         t.setVelocity(new Vector((double)0.0F, Math.min((double)0.0F, t.getVelocity().getY()), (double)0.0F));
         if (t instanceof Player) {
            Player p = (Player)t;
            p.setSprinting(false);
            p.setGliding(false);
            Location at = p.getLocation();
            this.lockedView.put(id, new float[]{at.getYaw(), at.getPitch()});
            this.flight.put(id, new FlightState(p.getAllowFlight(), p.isFlying(), p.getFlySpeed()));
            p.setFlying(false);
            p.setAllowFlight(false);
            p.setFlySpeed(0.0F);
            if (p.isInsideVehicle()) {
               p.leaveVehicle();
            }
         }

         final Location anchor = t.getLocation().clone();
         final BlockDisplay[] orbit = new BlockDisplay[visuals ? 3 : 0];

         for(int i = 0; i < orbit.length; ++i) {
            orbit[i] = Fx.blockDisplay(orbitPos(anchor, PHASE[i], 0, (double)1.0F), Material.BONE_BLOCK, 0.35F);
         }

         BukkitRunnable task = new BukkitRunnable() {
            int age;
            double radius = (double)1.0F;

            public void run() {
               boolean var10000;
               label172: {
                  if (t instanceof Player) {
                     Player p = (Player)t;
                     if (!p.isOnline()) {
                        var10000 = false;
                        break label172;
                     }
                  }

                  var10000 = true;
               }

               boolean online = var10000;
               if (t.isValid() && online && this.age < ticks) {
                  if (t instanceof Mob) {
                     Mob m = (Mob)t;
                     if (m.hasAI()) {
                        m.setAI(false);
                     }
                  }

                  t.setVelocity(new Vector((double)0.0F, Math.min((double)0.0F, t.getVelocity().getY()), (double)0.0F));
                  if (t instanceof Player) {
                     Player p = (Player)t;
                     if (p.getAllowFlight()) {
                        p.setAllowFlight(false);
                     }

                     if (p.isFlying()) {
                        p.setFlying(false);
                     }

                     if (p.getFlySpeed() != 0.0F) {
                        p.setFlySpeed(0.0F);
                     }

                     if (visuals && this.age <= 8 && this.age % 2 == 0) {
                        Stun.showTitle(p, this.age % 4 == 0 ? NamedTextColor.YELLOW : NamedTextColor.WHITE, ticks - this.age);
                     }

                     Stun.this.holdView(p);
                  }

                  if (visuals) {
                     Stun.this.selfTeleport.add(id);

                     try {
                        t.teleport(anchor);
                     } finally {
                        Stun.this.selfTeleport.remove(id);
                     }

                     if (this.age >= 20) {
                        this.radius *= 0.9;
                     }

                     for(int i = 0; i < orbit.length; ++i) {
                        Location pos = Stun.orbitPos(anchor, Stun.PHASE[i], this.age, this.radius);
                        orbit[i].teleport(pos);
                        Fx.spin(orbit[i], (new Quaternionf()).rotationX((float)this.age * 0.2F), 0.35F);
                        Fx.dust(pos, 13414543, 0.75F, 2, (double)0.0F);
                     }
                  }

                  if (t instanceof Player) {
                     Player p = (Player)t;
                     p.setSprinting(false);
                     if (p.isGliding()) {
                        p.setGliding(false);
                     }
                  }

                  ++this.age;
               } else {
                  Stun.this.release(t, orbit, hadAi);
               }
            }
         };
         this.tasks.put(id, task);
         task.runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private static void showTitle(Player p, NamedTextColor color, int ticksLeft) {
      p.showTitle(Title.title(Component.space(), Component.text("Stunned!", color), Times.times(Duration.ZERO, Duration.ofMillis(1000L), Duration.ofMillis(500L))));
   }

   private void holdView(Player p) {
      float[] v = (float[])this.lockedView.get(p.getUniqueId());
      if (v != null) {
         Location l = p.getLocation();
         if (Math.abs(angleDiff(l.getYaw(), v[0])) > 0.01F || Math.abs(l.getPitch() - v[1]) > 0.01F) {
            p.setRotation(v[0], v[1]);
         }

      }
   }

   private static float angleDiff(float a, float b) {
      float d = (a - b) % 360.0F;
      if (d > 180.0F) {
         d -= 360.0F;
      }

      if (d < -180.0F) {
         d += 360.0F;
      }

      return d;
   }

   private static Location orbitPos(Location center, double phase, int age, double radius) {
      double a = phase + (double)age * 0.10471975511965977;
      return center.clone().add(Math.cos(a) * radius, (double)1.0F, Math.sin(a) * radius);
   }

   private void release(LivingEntity t, BlockDisplay[] orbit, boolean hadAi) {
      UUID id = t.getUniqueId();
      BukkitRunnable task = (BukkitRunnable)this.tasks.remove(id);
      if (task != null) {
         task.cancel();
      }

      this.stunned.remove(id);
      this.lockedView.remove(id);
      this.selfTeleport.remove(id);

      for(BlockDisplay b : orbit) {
         if (b.isValid()) {
            Fx.dust(b.getLocation(), 13414543, 2.0F, 5, 0.2, 0.2);
         }

         Fx.remove(b);
      }

      this.lock(t, false);
      if (t instanceof Player p) {
         this.restoreFlight(p);
         if (p.isOnline()) {
            p.clearTitle();
         }
      }

      if (t.isValid() && t instanceof Mob m) {
         if (hadAi) {
            m.setAI(true);
         }
      }

   }

   public void shutdown() {
      for(BukkitRunnable r : this.tasks.values()) {
         r.cancel();
      }

      this.tasks.clear();

      for(UUID id : this.stunned) {
         Entity e = Bukkit.getEntity(id);
         if (e instanceof LivingEntity le) {
            this.lock(le, false);
            if (le instanceof Mob m) {
               m.setAI(true);
            }

            if (le instanceof Player p) {
               this.restoreFlight(p);
               p.clearTitle();
            }
         }
      }

      this.stunned.clear();
      this.lockedView.clear();
   }

   private void restoreFlight(Player p) {
      FlightState f = (FlightState)this.flight.remove(p.getUniqueId());
      if (f != null) {
         GameMode gm = p.getGameMode();
         boolean allow = f.allow() || gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR;
         p.setFlySpeed(f.speed());
         p.setAllowFlight(allow);
         if (allow && f.flying()) {
            p.setFlying(true);
         }

      }
   }

   private void lock(LivingEntity t, boolean on) {
      for(Attribute a : new Attribute[]{Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH}) {
         AttributeInstance inst = t.getAttribute(a);
         if (inst != null) {
            inst.removeModifier(this.modKey);
            if (on) {
               inst.addTransientModifier(new AttributeModifier(this.modKey, (double)-1.0F, Operation.ADD_SCALAR));
            }
         }
      }

   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onMove(PlayerMoveEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      if (this.stunned.contains(id)) {
         Location from = e.getFrom();
         Location to = e.getTo();
         if (to != null) {
            float[] v = (float[])this.lockedView.get(id);
            float yaw = v != null ? v[0] : from.getYaw();
            float pitch = v != null ? v[1] : from.getPitch();
            boolean rising = to.getY() > from.getY() + 1.0E-4;
            boolean moved = from.getX() != to.getX() || from.getZ() != to.getZ() || rising;
            boolean turned = to.getYaw() != yaw || to.getPitch() != pitch;
            if (moved || turned) {
               Location fixed = to.clone();
               fixed.setX(from.getX());
               fixed.setZ(from.getZ());
               if (rising) {
                  fixed.setY(from.getY());
               }

               fixed.setYaw(yaw);
               fixed.setPitch(pitch);
               e.setTo(fixed);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onTeleport(PlayerTeleportEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      if (this.stunned.contains(id) && !this.selfTeleport.contains(id)) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onVehicleEnter(VehicleEnterEvent e) {
      if (this.stunned.contains(e.getEntered().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onVelocity(PlayerVelocityEvent e) {
      if (this.stunned.contains(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onToggleFlight(PlayerToggleFlightEvent e) {
      if (this.stunned.contains(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
         e.getPlayer().setFlying(false);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onQuit(PlayerQuitEvent e) {
      this.restoreFlight(e.getPlayer());
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      if (!this.stunned.contains(e.getPlayer().getUniqueId())) {
         this.lock(e.getPlayer(), false);
      }

   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      if (!this.stunned.contains(e.getPlayer().getUniqueId())) {
         this.lock(e.getPlayer(), false);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onBreak(BlockBreakEvent e) {
      if (this.stunned.contains(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onDrop(PlayerDropItemEvent e) {
      if (this.stunned.contains(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onSwapHands(PlayerSwapHandItemsEvent e) {
      if (this.stunned.contains(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onGlide(EntityToggleGlideEvent e) {
      if (e.isGliding() && this.stunned.contains(e.getEntity().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onSprint(PlayerToggleSprintEvent e) {
      if (e.isSprinting() && this.stunned.contains(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
      }

   }

   private static record FlightState(boolean allow, boolean flying, float speed) {
   }
}
