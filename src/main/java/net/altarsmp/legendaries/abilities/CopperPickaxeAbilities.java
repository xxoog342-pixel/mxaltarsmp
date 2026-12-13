package net.altarsmp.legendaries.abilities;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;

public final class CopperPickaxeAbilities implements Listener {
   public static final String ID = "copper_pickaxe";
   private static final int DEPTH = 2;
   private final AltarSMP plugin;
   private final Set<UUID> enabled = new HashSet();
   private boolean breaking;

   public CopperPickaxeAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void shutdown() {
      this.enabled.clear();
   }

   public boolean isEnabled(Player p) {
      return this.enabled.contains(p.getUniqueId());
   }

   public void onSwap(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      boolean on = !this.enabled.remove(id);
      if (on) {
         this.enabled.add(id);
      }

      p.sendActionBar(bar(on));
      Fx.sound(p, "block.respawn_anchor.charge", 1.0F, 1.9F);
   }

   private static Component bar(boolean on) {
      return Text.parse("&63x3 Mining: " + (on ? "&aEnabled" : "&cDisabled"));
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.enabled.remove(e.getPlayer().getUniqueId());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      if (!this.breaking) {
         Player p = e.getPlayer();
         if (this.enabled.contains(p.getUniqueId())) {
            ItemStack tool = p.getInventory().getItemInMainHand();
            Weapon w = this.plugin.weapons().fromItem(tool);
            if (w != null && w.id.equals("copper_pickaxe")) {
               Block center = e.getBlock();
               BlockFace face = faceMined(p, center);
               int r = Math.max(1, w.i("size", 1));
               boolean creative = p.getGameMode() == GameMode.CREATIVE;
               boolean pickOnly = w.b("pickaxe-blocks-only", false);
               this.breaking = true;

               try {
                  for(int d = 0; d < 2; ++d) {
                     Block layer = center.getRelative(face.getOppositeFace(), d);

                     for(int a = -r; a <= r; ++a) {
                        for(int b = -r; b <= r; ++b) {
                           if (d != 0 || a != 0 || b != 0) {
                              Block var10000;
                              switch (face) {
                                 case UP:
                                 case DOWN:
                                    var10000 = layer.getRelative(a, 0, b);
                                    break;
                                 case NORTH:
                                 case SOUTH:
                                    var10000 = layer.getRelative(a, b, 0);
                                    break;
                                 default:
                                    var10000 = layer.getRelative(0, a, b);
                              }

                              Block t = var10000;
                              if (breakable(t, tool, pickOnly)) {
                                 BlockBreakEvent ev = new BlockBreakEvent(t, p);
                                 this.plugin.getServer().getPluginManager().callEvent(ev);
                                 if (!ev.isCancelled()) {
                                    if (creative) {
                                       t.setType(Material.AIR);
                                    } else {
                                       t.breakNaturally(tool, true);
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               } finally {
                  this.breaking = false;
               }

            }
         }
      }
   }

   private static boolean breakable(Block b, ItemStack tool, boolean pickOnly) {
      Material m = b.getType();
      if (!m.isAir() && !b.isLiquid() && !(m.getHardness() < 0.0F)) {
         if (b.getState() instanceof Container) {
            return false;
         } else {
            return !pickOnly || b.isPreferredTool(tool);
         }
      } else {
         return false;
      }
   }

   private static BlockFace faceMined(Player p, Block block) {
      RayTraceResult r = p.rayTraceBlocks((double)8.0F);
      if (r != null && r.getHitBlock() != null && r.getHitBlock().equals(block) && r.getHitBlockFace() != null) {
         return r.getHitBlockFace();
      } else {
         float pitch = p.getLocation().getPitch();
         if (pitch > 55.0F) {
            return BlockFace.UP;
         } else {
            return pitch < -55.0F ? BlockFace.DOWN : p.getFacing().getOppositeFace();
         }
      }
   }
}
