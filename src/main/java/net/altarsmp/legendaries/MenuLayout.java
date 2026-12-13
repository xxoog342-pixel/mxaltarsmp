package net.altarsmp.legendaries;

import java.util.Map;

public final class MenuLayout {
   private static final Placement DEFAULT = new Placement(1, 1, -1);
   private static final Map<String, Placement> PLACEMENTS = Map.ofEntries(Map.entry("vulcan", new Placement(1, 1, 11)), Map.entry("frost_scythe", new Placement(1, 1, 12)), Map.entry("frost_scythe_throw", new Placement(1, 1, 21)), Map.entry("illusion_wand", new Placement(1, 1, 13)), Map.entry("bone_blade", new Placement(1, 1, 14)), Map.entry("bone_blade_rmb", new Placement(1, 1, 23)), Map.entry("bloodlust", new Placement(1, 1, 15)), Map.entry("shadow_blade", new Placement(1, 3, 13)), Map.entry("windweaver", new Placement(1, 3, 14)), Map.entry("copper_helmet", new Placement(1, 3, 20)), Map.entry("copper_chestplate", new Placement(1, 3, 21)), Map.entry("copper_leggings", new Placement(1, 3, 23)), Map.entry("copper_boots", new Placement(1, 3, 24)), Map.entry("copper_pickaxe", new Placement(1, 3, 22)), Map.entry("nightpiercer", new Placement(1, 2, 13)), Map.entry("crazy_slots", new Placement(1, 2, 14)), Map.entry("pale_cannon_crazy", new Placement(1, 2, 11)), Map.entry("pale_cannon", new Placement(1, 2, 20)), Map.entry("hyperion", new Placement(1, 2, 12)), Map.entry("paladins_battle_axe", new Placement(1, 4, 13)), Map.entry("eclipse_sword", new Placement(1, 5, 13)), Map.entry("striker", new Placement(1, 5, 14)), Map.entry("pure_blade", new Placement(1, 4, 12)), Map.entry("earth_gauntlet", new Placement(1, 4, 15)), Map.entry("withered_bone_blade", new Placement(1, 4, 11)), Map.entry("cutlass", new Placement(1, 4, 14)), Map.entry("echo", new Placement(1, 5, 12)), Map.entry("nuke_remote", new Placement(1, 5, 15)), Map.entry("knightfall", new Placement(1, 5, 11)), Map.entry("tidebreaker", new Placement(2, 1, 13)), Map.entry("wither_symbiote", new Placement(2, 1, 11)), Map.entry("dragonrend", new Placement(2, 1, 12)), Map.entry("omen", new Placement(2, 1, 14)), Map.entry("ancient_blade", new Placement(2, 1, 15)), Map.entry("amethyst_pickaxe", new Placement(2, 1, 20)), Map.entry("amethyst_axe", new Placement(2, 1, 21)), Map.entry("bow_of_deception", new Placement(2, 1, 22)));

   private MenuLayout() {
   }

   public static Placement of(String weaponId) {
      return (Placement)PLACEMENTS.getOrDefault(weaponId, DEFAULT);
   }

   public static record Placement(int season, int arc, int slot) {
   }
}
