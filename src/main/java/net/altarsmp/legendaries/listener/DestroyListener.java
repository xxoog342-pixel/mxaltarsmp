package net.altarsmp.legendaries.listener;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.Sound.Emitter;
import net.kyori.adventure.sound.Sound.Source;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;

public final class DestroyListener implements Listener {
   private final AltarSMP plugin;

   public DestroyListener(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void start() {
      Bukkit.getScheduler().runTaskTimer(this.plugin, this::scanLowItems, 20L, 20L);
   }

   private double belowY() {
      return (double)-100.0F;
   }

   private Weapon legendary(ItemStack stack) {
      return this.plugin.weapons().fromItem(stack);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onItemDamage(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Item item) {
         Weapon w = this.legendary(item.getItemStack());
         if (w != null) {
            EntityDamageEvent.DamageCause cause = e.getCause();
            boolean var10000;
            switch (cause) {
               case CONTACT:
               case VOID:
                  var10000 = true;
                  break;
               case BLOCK_EXPLOSION:
               case ENTITY_EXPLOSION:
                  var10000 = this.plugin.getConfig().getBoolean("destroy.explosions-destroy-legendaries", false) && isTnt(e);
                  break;
               default:
                  var10000 = false;
            }

            boolean destroyed = var10000;
            if (destroyed) {
               e.setCancelled(true);
               this.destroy(item, w);
            } else if (this.plugin.getConfig().getBoolean("destroy.protect-from-other-damage", true)) {
               e.setCancelled(true);
               if (item.getFireTicks() > 0) {
                  item.setFireTicks(0);
               }
            }

         }
      }
   }

   private static boolean isTnt(EntityDamageEvent e) {
      if (!(e instanceof EntityDamageByEntityEvent byEntity)) {
         return false;
      } else {
         Entity d = byEntity.getDamager();
         return d instanceof TNTPrimed || d instanceof ExplosiveMinecart;
      }
   }

   private void scanLowItems() {
      double limit = this.belowY();

      for(World world : Bukkit.getWorlds()) {
         for(Item item : world.getEntitiesByClass(Item.class)) {
            if (!(item.getLocation().getY() > limit)) {
               Weapon w = this.legendary(item.getItemStack());
               if (w != null) {
                  this.destroy(item, w);
               }
            }
         }
      }

   }

   private void destroy(Item item, Weapon w) {
      if (item.isValid()) {
         Location at = item.getLocation();
         item.remove();
         this.announce(w, at);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onVoidDeath(PlayerDeathEvent e) {
      Player p = e.getEntity();
      EntityDamageEvent last = p.getLastDamageCause();
      if (last != null && last.getCause() == DamageCause.VOID) {
         if (!e.getKeepInventory()) {
            Location at = p.getLocation();
            List<Weapon> lost = new ArrayList();
            Iterator<ItemStack> it = e.getDrops().iterator();

            while(it.hasNext()) {
               Weapon w = this.legendary((ItemStack)it.next());
               if (w != null) {
                  it.remove();
                  lost.add(w);
               }
            }

            for(Weapon w : lost) {
               this.announce(w, at);
            }

         }
      }
   }

   private static boolean silent(Weapon w) {
      return w.id.equals("amethyst_pickaxe") || w.id.equals("amethyst_axe");
   }

   private void announce(Weapon w, Location at) {
      if (!silent(w)) {
         Component msg = w.displayComponent().append(Text.parse(" &4&lhas been destroyed!"));
         Bukkit.broadcast(msg);
         World world = at.getWorld();
         if (world != null) {
            Fx.spawnParticle((World)world, Particle.LARGE_SMOKE, at, 20, 0.3, 0.3, 0.3, 0.02);
         }

         if (this.plugin.getConfig().getBoolean("destroy.sound-global", true)) {
            Sound s = Sound.sound(Key.key("minecraft:entity.wither.death"), Source.HOSTILE, 1.0F, 1.0F);

            for(Player online : Bukkit.getOnlinePlayers()) {
               online.playSound(s, Emitter.self());
            }
         } else if (world != null) {
            world.playSound(at, org.bukkit.Sound.ENTITY_WITHER_DEATH, 4.0F, 1.0F);
         }

      }
   }
}
