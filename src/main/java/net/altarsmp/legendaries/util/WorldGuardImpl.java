package net.altarsmp.legendaries.util;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.StateFlag.State;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.entity.Player;

final class WorldGuardImpl {
   private WorldGuardImpl() {
   }

   static void init() {
      WorldGuard.getInstance().getPlatform().getRegionContainer();
   }

   static boolean pvpAllowed(Player p) {
      WorldGuard wg = WorldGuard.getInstance();
      LocalPlayer lp = WorldGuardPlugin.inst().wrapPlayer(p);
      RegionContainer container = wg.getPlatform().getRegionContainer();
      RegionQuery query = container.createQuery();
      StateFlag.State state = query.queryState(BukkitAdapter.adapt(p.getLocation()), lp, new StateFlag[]{Flags.PVP});
      return state != State.DENY;
   }
}
