package net.altarsmp.legendaries.abilities;

import java.util.Locale;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Bolt;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.bossbar.BossBar.Color;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

public final class FrostScytheAbilities {
   private static final String PROJ_MODEL = "altarsmp:projectile/s1_a1/frost_scythe";
   private final AltarSMP plugin;

   public FrostScytheAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public Mode mode(Weapon w) {
      try {
         return FrostScytheAbilities.Mode.valueOf(w.str("trigger", "CONSUME").toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException var3) {
         return FrostScytheAbilities.Mode.CONSUME;
      }
   }

   public void onUse(Player p, Weapon w) {
      Mode m = this.mode(w);
      if (m != FrostScytheAbilities.Mode.SWAP_HAND) {
         if (p.isSneaking()) {
            this.ice(p, w);
         } else if (m == FrostScytheAbilities.Mode.RIGHT_CLICK) {
            this.throwScythe(p, w);
         }

      }
   }

   public void onConsume(Player p, Weapon w) {
      if (this.mode(w) == FrostScytheAbilities.Mode.CONSUME && !p.isSneaking()) {
         this.throwScythe(p, w);
      }

   }

   public void onSwap(Player p, Weapon w) {
      if (this.mode(w) == FrostScytheAbilities.Mode.SWAP_HAND) {
         if (p.isSneaking()) {
            this.ice(p, w);
         } else {
            this.throwScythe(p, w);
         }

      }
   }

   public boolean swapMode(Weapon w) {
      return this.mode(w) == FrostScytheAbilities.Mode.SWAP_HAND;
   }

   public void onMelee(Player p, LivingEntity target) {
      Fx.sound(p.getLocation(), "item.trident.throw", 1.0F, 0.5F);
      Fx.sound(p.getLocation(), "entity.player.attack.sweep", 1.0F, 0.8F);
      Fx.slash(p, (double)2.0F, (double)45.0F, -Fx.RNG.nextDouble() * (double)180.0F, 2, (at) -> {
         Fx.spawnParticle((World)at.getWorld(), Particle.ITEM, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.05, new ItemStack(Material.BLUE_ICE));
         Fx.spawnParticle((World)at.getWorld(), Particle.ITEM, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.05, new ItemStack(Material.ICE));
      });
   }

   private void throwScythe(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "frost_throw")) {
         this.plugin.cooldowns().start(p, "frost_throw", "&b&lScythe Throw", Color.BLUE, w.ticks("throw-cooldown-seconds", (double)30.0F));
         Fx.sound(p.getLocation(), "item.trident.throw", 2.0F, 0.0F);
         Fx.slash(p, (double)2.0F, (double)90.0F, (double)-45.0F, 2, (at) -> {
            Fx.spawnParticle((World)at.getWorld(), Particle.ENCHANTED_HIT, at, 3);
            Fx.spawnParticle((World)at.getWorld(), Particle.SNOWFLAKE, at, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.005);
         });
         Location start = p.getLocation().add((double)0.0F, p.getEyeHeight() * 0.62, (double)0.0F);
         Vector dir = p.getEyeLocation().getDirection().normalize();
         float scale = (float)w.d("throw-scale", (double)1.5F);
         float spin = (float)w.d("throw-spin", 0.4);
         ItemDisplay vis = Fx.itemDisplay(start, Fx.modelItem(Material.NETHERITE_SWORD, "altarsmp:projectile/s1_a1/frost_scythe"), scale, ItemDisplayTransform.NONE, Billboard.FIXED);
         vis.setViewRange(3.0F);
         boolean hide = w.b("throw-hide-held", false);
         if (hide) {
            this.hideHeld(p, true);
         }

         double damage = w.d("throw-damage", (double)25.0F);
         int freeze = w.ticks("throw-freeze-seconds", (double)5.0F);
         (new Bolt(p, start, dir.clone().multiply(w.d("throw-speed", (double)1.5F)))).gravity(w.d("throw-gravity", 0.002)).life(100).maxRange((double)200.0F).radius((double)1.0F).tickEvery(2).visual(vis).onMove((b) -> Fx.spin(vis, (new Quaternionf()).rotationY((float)b.age() * spin), scale)).onTick((b) -> {
            Fx.spawnParticle((World)b.loc.getWorld(), Particle.SNOWFLAKE, b.loc, 1, (double)1.0F, 0.1, (double)1.0F, (double)0.0F);
            Fx.sound(b.loc, "entity.witch.throw", 3.0F, 0.5F);
         }).onHit((b, t) -> {
            t.damage(damage, p);
            this.holdFreeze(t, freeze, 100);
         }).onEnd((b) -> {
            if (hide) {
               this.hideHeld(p, false);
            }

            Fx.itemBurst(b.loc, Material.BLUE_ICE, 300, (double)0.0F, (double)0.0F, (double)0.5F);
            Fx.sound(b.loc, "item.trident.throw", 2.0F, 0.0F);
            Fx.sound(b.loc, "block.glass.break", 2.0F, 0.8F);
            Fx.sound(b.loc, "block.glass.break", 2.0F, 0.6F);
            Fx.sound(b.loc, "entity.player.hurt_freeze", 2.0F, 0.8F);
         }).launch(this.plugin);
         p.swingMainHand();
         p.setCooldown(w.material, 20);
      }
   }

   private void hideHeld(Player p, boolean hide) {
      if (p.isOnline()) {
         ItemStack shown = hide ? new ItemStack(Material.AIR) : p.getInventory().getItemInMainHand();

         for(Player viewer : p.getWorld().getPlayers()) {
            viewer.sendEquipmentChange(p, EquipmentSlot.HAND, shown);
         }

      }
   }

   private void holdFreeze(final LivingEntity t, final int ticks, final int amount) {
      (new BukkitRunnable() {
         int n;

         public void run() {
            if (t.isValid() && this.n++ < ticks) {
               t.setFreezeTicks(amount);
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   private void ice(Player p, Weapon w) {
      if (this.plugin.cooldowns().ready(p, "frost_ice")) {
         this.plugin.cooldowns().start(p, "frost_ice", "&b&lCommand of Ice", Color.WHITE, w.ticks("ice-cooldown-seconds", (double)45.0F));
         p.setCooldown(w.material, 20);
         Fx.sound(p.getLocation(), "block.trial_spawner.about_to_spawn_item", 4.0F, 1.0F);

         for(int i = 0; i < 3; ++i) {
            float pitch = 0.6F + 0.1F * (float)i;
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               Fx.sound(p.getLocation(), "entity.ender_eye.death", 4.0F, pitch);
               Fx.sound(p.getLocation(), "block.trial_spawner.detect_player", 4.0F, pitch);
            }, 5L * (long)i);
         }

         double[] offsets = new double[]{(double)0.0F, (double)2.0F, (double)-2.0F};
         int[] delays = new int[]{5, 10, 0};

         for(int i = 0; i < 3; ++i) {
            double off = offsets[i];
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.iceShard(p, w, off), (long)delays[i]);
         }

      }
   }

   private void iceShard(final Player p, final Weapon w, final double sideOffset) {
      if (p.isOnline() && !p.isDead()) {
         final BlockDisplay shard = Fx.blockDisplay(p.getEyeLocation(), Material.BLUE_ICE, 0.7F);
         (new BukkitRunnable() {
            int age;

            public void run() {
               if (p.isOnline() && !p.isDead() && shard.isValid()) {
                  double yaw = Math.toRadians((double)p.getLocation().getYaw());
                  Vector right = new Vector(-Math.cos(yaw), (double)0.0F, -Math.sin(yaw));
                  double rise = (double)1.0F + (double)Math.min(this.age, 15) / (double)15.0F * (double)1.0F;
                  Location pos = p.getLocation().add((double)0.0F, p.getEyeHeight() + rise, (double)0.0F).add(right.multiply(sideOffset));
                  pos.setYaw((float)this.age * 12.0F);
                  shard.teleport(pos);
                  World world = pos.getWorld();
                  Fx.spawnParticle((World)world, Particle.SNOWFLAKE, pos, 1, 0.1, 0.1, 0.1, (double)0.0F);
                  Fx.spawnParticle((World)world, Particle.ENCHANTED_HIT, pos, 1, (double)0.0F, (double)0.0F, (double)0.0F, 0.2);
                  if (Fx.RNG.nextBoolean()) {
                     Fx.spawnParticle((World)world, Particle.TRIAL_SPAWNER_DETECTION_OMINOUS, pos, 1, 0.3, 0.3, 0.3, (double)0.0F);
                  }

                  if (++this.age >= 30) {
                     this.cancel();
                     FrostScytheAbilities.this.launchShard(p, w, shard);
                  }

               } else {
                  Fx.remove(shard);
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 1L);
      }
   }

   private void launchShard(Player p, Weapon w, BlockDisplay shard) {
      Location from = shard.getLocation();
      Fx.sound(from, "entity.evoker.cast_spell", 1.0F, 2.0F);
      Fx.spawnParticle((World)from.getWorld(), Particle.ENCHANTED_HIT, from, 100, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.5F);
      Location target = Fx.target(p, (double)200.0F);
      Vector dir = target.toVector().subtract(from.toVector());
      if (dir.lengthSquared() < 1.0E-4) {
         dir = p.getEyeLocation().getDirection();
      }

      dir.normalize();
      int slow = w.ticks("ice-slow-seconds", (double)2.0F);
      int slowLevel = w.i("ice-slow-amplifier", 2);
      double damage = w.d("ice-damage", (double)20.0F);
      (new Bolt(p, from, dir.multiply(w.d("ice-throw-speed", (double)2.0F)))).life(100).maxRange((double)200.0F).radius((double)1.0F).tickEvery(3).visual(shard).onTick((b) -> {
         Fx.spawnParticle((World)b.loc.getWorld(), Particle.SNOWFLAKE, b.loc, 1, 0.1, 0.1, 0.1, (double)0.0F);
         Fx.sound(b.loc, "block.snow.step", 1.0F, 2.0F);
      }).onHit((b, t) -> {
         Fx.pierce(t, damage, p);
         t.setFreezeTicks(100);
         t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slow, slowLevel));
      }).onEnd((b) -> {
         Fx.itemBurst(b.loc, Material.BLUE_ICE, 300, (double)0.0F, (double)0.0F, (double)0.5F);
         Fx.sound(b.loc, "block.glass.break", 2.0F, 0.8F);
         Fx.sound(b.loc, "block.glass.break", 2.0F, 0.6F);
         Fx.sound(b.loc, "entity.player.hurt_freeze", 2.0F, 0.8F);
      }).launch(this.plugin);
   }

   public static enum Mode {
      CONSUME,
      RIGHT_CLICK,
      SWAP_HAND;

      // $FF: synthetic method
      private static Mode[] $values() {
         return new Mode[]{CONSUME, RIGHT_CLICK, SWAP_HAND};
      }
   }
}
