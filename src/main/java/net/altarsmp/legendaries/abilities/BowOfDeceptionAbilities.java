package net.altarsmp.legendaries.abilities;

import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class BowOfDeceptionAbilities implements Listener {
   public static final String ID = "bow_of_deception";
   private final AltarSMP plugin;

   public BowOfDeceptionAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   private boolean isBow(ItemStack it) {
      Weapon w = this.plugin.weapons().fromItem(it);
      return w != null && w.id.equals("bow_of_deception");
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (e.getCause() == DamageCause.ENTITY_ATTACK) {
         if (!Fx.internal()) {
            Entity var4 = e.getDamager();
            if (var4 instanceof Player) {
               Player attacker = (Player)var4;
               var4 = e.getEntity();
               if (var4 instanceof Player) {
                  Player victim = (Player)var4;
                  if (attacker.equals(victim)) {
                     return;
                  }

                  if (!this.isBow(attacker.getInventory().getItemInMainHand())) {
                     return;
                  }

                  if (victim.getGameMode() == GameMode.SPECTATOR) {
                     return;
                  }

                  Weapon w = this.plugin.weapons().get("bow_of_deception");
                  if (w == null) {
                     return;
                  }

                  if (attacker.isSneaking()) {
                     if (w.b("drop-armor", true)) {
                        this.dropArmor(victim, w.i("pickup-delay-ticks", 40));
                     }
                  } else if (w.b("drop-held-item", true)) {
                     this.dropHeld(victim);
                  }

                  return;
               }
            }

         }
      }
   }

   private void dropHeld(Player victim) {
      ItemStack held = victim.getInventory().getItemInMainHand();
      if (held != null && !held.getType().isAir()) {
         victim.dropItem(true);
      }
   }

   private void dropArmor(Player victim, int pickupDelay) {
      PlayerInventory inv = victim.getInventory();
      ItemStack[] armor = inv.getArmorContents();
      boolean any = false;

      for(int i = 0; i < armor.length; ++i) {
         ItemStack piece = armor[i];
         if (piece != null && !piece.getType().isAir()) {
            armor[i] = null;
            any = true;
            Item drop = victim.getWorld().dropItemNaturally(victim.getLocation().add((double)0.0F, (double)0.5F, (double)0.0F), piece);
            drop.setPickupDelay(Math.max(0, pickupDelay));
         }
      }

      if (any) {
         inv.setArmorContents(armor);
         victim.updateInventory();
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteract(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (this.isBow(e.getItem())) {
            Action a = e.getAction();
            if (a == Action.LEFT_CLICK_BLOCK) {
               e.setCancelled(true);
            } else if (a == Action.RIGHT_CLICK_BLOCK) {
               e.setUseInteractedBlock(Result.DENY);
            }

         }
      }
   }
}
