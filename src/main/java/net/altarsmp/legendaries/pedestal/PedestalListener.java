package net.altarsmp.legendaries.pedestal;

import java.util.List;
import net.altarsmp.legendaries.AltarSMP;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class PedestalListener implements Listener {
   private final AltarSMP plugin;

   public PedestalListener(AltarSMP plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteract(PlayerInteractEvent e) {
      if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
         Pedestal p = this.plugin.manager().at(e.getClickedBlock());
         if (p != null) {
            e.setCancelled(true);
            if (e.getHand() == EquipmentSlot.HAND) {
               this.plugin.manager().tryCraft(e.getPlayer(), p);
            }

         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onBreak(BlockBreakEvent e) {
      Pedestal p = this.plugin.manager().at(e.getBlock());
      if (p != null) {
         if (e.getPlayer().getGameMode() == GameMode.CREATIVE && this.holdingWeapon(e.getPlayer())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(AltarSMP.error("Put your weapon away (or swap items) to break an altar in creative."));
         } else {
            boolean allowed = e.getPlayer().isOp() || e.getPlayer().hasPermission("altarsmp.pedestal.admin") || e.getPlayer().hasPermission("altarsmp.admin");
            if (!allowed) {
               e.setCancelled(true);
               e.getPlayer().sendMessage(AltarSMP.error("You need altarsmp.pedestal.admin to break altars."));
            } else {
               e.setCancelled(false);
               e.setDropItems(false);
               this.plugin.manager().remove(p);
               e.getPlayer().sendMessage(AltarSMP.info("Altar removed."));
            }
         }
      }
   }

   private boolean holdingWeapon(Player pl) {
      ItemStack it = pl.getInventory().getItemInMainHand();
      if (it.getType().isAir()) {
         return false;
      } else if (this.plugin.weapons().fromItem(it) != null) {
         return true;
      } else {
         String n = it.getType().name();
         return n.endsWith("_SWORD") || n.endsWith("_SPEAR") || n.equals("TRIDENT") || n.equals("MACE");
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onExplode(EntityExplodeEvent e) {
      e.blockList().removeIf((b) -> this.plugin.manager().at(b) != null);
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onExplode(BlockExplodeEvent e) {
      e.blockList().removeIf((b) -> this.plugin.manager().at(b) != null);
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onPiston(BlockPistonExtendEvent e) {
      if (this.touchesPedestal(e.getBlocks())) {
         e.setCancelled(true);
      }

   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onPiston(BlockPistonRetractEvent e) {
      if (this.touchesPedestal(e.getBlocks())) {
         e.setCancelled(true);
      }

   }

   private boolean touchesPedestal(List<Block> blocks) {
      for(Block b : blocks) {
         if (this.plugin.manager().at(b) != null) {
            return true;
         }
      }

      return false;
   }

   @EventHandler
   public void onChunkLoad(ChunkLoadEvent e) {
      this.plugin.manager().onChunkLoad(e.getChunk());
   }

   @EventHandler
   public void onChunkUnload(ChunkUnloadEvent e) {
      this.plugin.manager().onChunkUnload(e.getChunk());
   }
}
