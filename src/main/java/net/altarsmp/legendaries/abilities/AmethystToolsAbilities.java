package net.altarsmp.legendaries.abilities;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.scheduler.BukkitRunnable;

public final class AmethystToolsAbilities implements Listener {
   public static final String PICKAXE = "amethyst_pickaxe";
   public static final String AXE = "amethyst_axe";
   private final AltarSMP plugin;
   private boolean breaking;
   private Map<Material, ItemStack> smeltTable;
   private final Set<UUID> mining = new HashSet();

   public AmethystToolsAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public void shutdown() {
      this.mining.clear();
   }

   public void registerRecipes() {
      this.register("amethyst_pickaxe", new String[]{"NDN", "ISI", " S "}, 'I', Material.NETHERITE_INGOT);
      this.register("amethyst_axe", new String[]{"NND", "NS ", " S "}, ' ', (Material)null);
   }

   private void register(String id, String[] shape, char extraKey, Material extra) {
      NamespacedKey key = new NamespacedKey(this.plugin, id);
      Bukkit.removeRecipe(key);
      Weapon w = this.plugin.weapons().get(id);
      if (w != null && w.b("crafting-recipe", true)) {
         try {
            ShapedRecipe r = new ShapedRecipe(key, w.create());
            r.shape(shape);
            r.setIngredient('N', Material.NETHERITE_BLOCK);
            r.setIngredient('D', Material.DIAMOND_BLOCK);
            r.setIngredient('S', Material.STICK);
            if (extra != null) {
               r.setIngredient(extraKey, extra);
            }

            Bukkit.addRecipe(r);
         } catch (Exception ex) {
            this.plugin.getLogger().warning("Could not register the " + id + " crafting recipe: " + ex.getMessage());
         }

      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      if (!this.breaking) {
         Player p = e.getPlayer();
         GameMode gm = p.getGameMode();
         if (gm != GameMode.CREATIVE && gm != GameMode.SPECTATOR) {
            ItemStack tool = p.getInventory().getItemInMainHand();
            Weapon w = this.plugin.weapons().fromItem(tool);
            if (w != null) {
               final boolean pick = w.id.equals("amethyst_pickaxe");
               if (pick || w.id.equals("amethyst_axe")) {
                  Block block = e.getBlock();
                  if (!(block.getState(false) instanceof TileState)) {
                     final boolean smelt = pick && w.b("auto-smelt", true);
                     Collection<ItemStack> drops = block.getDrops(tool, p);
                     e.setDropItems(false);
                     this.give(p, drops, smelt);
                     effect(block, true);
                     Material type = block.getType();
                     if (pick) {
                        if (!isOre(type)) {
                           return;
                        }
                     } else if (!isLog(type)) {
                        return;
                     }

                     final String group = pick ? oreGroup(type) : logGroup(type);
                     int max = Math.max(1, w.i("max-blocks", pick ? 64 : 128));
                     int range = Math.max(1, w.i("max-range", 32));
                     final List<Block> vein = this.collect(block, group, pick, max - 1, range);
                     if (!vein.isEmpty()) {
                        final UUID id = p.getUniqueId();
                        if (this.mining.add(id)) {
                           final int perTick = Math.max(1, w.i("blocks-per-tick", 4));
                           final String toolId = w.id;
                           (new BukkitRunnable() {
                              int i = 0;

                              public void run() {
                                 Player pl = Bukkit.getPlayer(id);
                                 if (pl != null && pl.isOnline()) {
                                    ItemStack held = pl.getInventory().getItemInMainHand();
                                    Weapon hw = AmethystToolsAbilities.this.plugin.weapons().fromItem(held);
                                    if (hw != null && hw.id.equals(toolId)) {
                                       for(int n = 0; n < perTick && this.i < vein.size(); ++this.i) {
                                          Block b = (Block)vein.get(this.i);
                                          if (b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) {
                                             label61: {
                                                Material m = b.getType();
                                                if (pick) {
                                                   if (!AmethystToolsAbilities.isOre(m) || !AmethystToolsAbilities.oreGroup(m).equals(group)) {
                                                      break label61;
                                                   }
                                                } else if (!AmethystToolsAbilities.isLog(m) || !AmethystToolsAbilities.logGroup(m).equals(group)) {
                                                   break label61;
                                                }

                                                AmethystToolsAbilities.this.breakExtra(pl, b, held, smelt, this.i % 4 == 0);
                                             }
                                          }

                                          ++n;
                                       }

                                       if (this.i >= vein.size()) {
                                          this.stop();
                                       }

                                    } else {
                                       this.stop();
                                    }
                                 } else {
                                    this.stop();
                                 }
                              }

                              private void stop() {
                                 AmethystToolsAbilities.this.mining.remove(id);
                                 this.cancel();
                              }
                           }).runTaskTimer(this.plugin, 1L, 1L);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void breakExtra(Player p, Block b, ItemStack tool, boolean smelt, boolean sound) {
      if (!(b.getState(false) instanceof TileState)) {
         BlockBreakEvent ev = new BlockBreakEvent(b, p);
         this.breaking = true;

         try {
            Bukkit.getPluginManager().callEvent(ev);
         } finally {
            this.breaking = false;
         }

         if (!ev.isCancelled()) {
            Material type = b.getType();
            Collection<ItemStack> drops = (Collection<ItemStack>)(ev.isDropItems() ? b.getDrops(tool, p) : List.of());
            effect(b, sound);
            b.setType(Material.AIR);
            this.give(p, drops, smelt);
            if (!tool.containsEnchantment(Enchantment.SILK_TOUCH)) {
               int xp = ev.getExpToDrop() > 0 ? ev.getExpToDrop() : oreXp(type);
               if (xp > 0) {
                  p.giveExp(xp);
               }
            }

         }
      }
   }

   private List<Block> collect(Block origin, String group, boolean pick, int limit, int range) {
      List<Block> out = new ArrayList();
      if (limit <= 0) {
         return out;
      } else {
         World world = origin.getWorld();
         Set<Long> seen = new HashSet();
         ArrayDeque<Block> queue = new ArrayDeque();
         queue.add(origin);
         seen.add(pack(origin));

         while(!queue.isEmpty() && out.size() < limit) {
            Block cur = (Block)queue.removeFirst();

            for(int dx = -1; dx <= 1; ++dx) {
               for(int dy = -1; dy <= 1; ++dy) {
                  for(int dz = -1; dz <= 1; ++dz) {
                     if (dx != 0 || dy != 0 || dz != 0) {
                        int x = cur.getX() + dx;
                        int y = cur.getY() + dy;
                        int z = cur.getZ() + dz;
                        if (Math.abs(x - origin.getX()) <= range && Math.abs(y - origin.getY()) <= range && Math.abs(z - origin.getZ()) <= range && y >= world.getMinHeight() && y < world.getMaxHeight() && world.isChunkLoaded(x >> 4, z >> 4)) {
                           Block n = world.getBlockAt(x, y, z);
                           if (seen.add(pack(n))) {
                              Material m = n.getType();
                              if (pick) {
                                 if (!isOre(m) || !oreGroup(m).equals(group)) {
                                    continue;
                                 }
                              } else if (!isLog(m) || !logGroup(m).equals(group)) {
                                 continue;
                              }

                              out.add(n);
                              queue.add(n);
                              if (out.size() >= limit) {
                                 break;
                              }
                           }
                        }
                     }
                  }

                  if (out.size() >= limit) {
                     break;
                  }
               }

               if (out.size() >= limit) {
                  break;
               }
            }
         }

         int ox = origin.getX();
         int oy = origin.getY();
         int oz = origin.getZ();
         out.sort(Comparator.comparingInt((b) -> {
            int dx = b.getX() - ox;
            int dy = b.getY() - oy;
            int dz = b.getZ() - oz;
            return dx * dx + dy * dy + dz * dz;
         }));
         return out;
      }
   }

   private static long pack(Block b) {
      return (long)(b.getX() & 67108863) << 38 | (long)(b.getZ() & 67108863) << 12 | (long)(b.getY() & 4095);
   }

   private static boolean isOre(Material m) {
      String n = m.name();
      return n.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
   }

   private static String oreGroup(Material m) {
      return m.name().replaceFirst("^DEEPSLATE_", "");
   }

   private static boolean isLog(Material m) {
      String n = m.name();
      return n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") || n.endsWith("_HYPHAE");
   }

   private static String logGroup(Material m) {
      return m.name().replaceFirst("^STRIPPED_", "").replaceAll("_(LOG|WOOD|STEM|HYPHAE)$", "");
   }

   private static int oreXp(Material m) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      int var10000;
      switch (m) {
         case COAL_ORE:
         case DEEPSLATE_COAL_ORE:
            var10000 = r.nextInt(0, 3);
            break;
         case DIAMOND_ORE:
         case DEEPSLATE_DIAMOND_ORE:
         case EMERALD_ORE:
         case DEEPSLATE_EMERALD_ORE:
            var10000 = r.nextInt(3, 8);
            break;
         case LAPIS_ORE:
         case DEEPSLATE_LAPIS_ORE:
         case NETHER_QUARTZ_ORE:
            var10000 = r.nextInt(2, 6);
            break;
         case REDSTONE_ORE:
         case DEEPSLATE_REDSTONE_ORE:
            var10000 = r.nextInt(1, 6);
            break;
         case NETHER_GOLD_ORE:
            var10000 = r.nextInt(0, 2);
            break;
         default:
            var10000 = 0;
      }

      return var10000;
   }

   private void give(Player p, Collection<ItemStack> drops, boolean smelt) {
      for(ItemStack d : drops) {
         if (d != null && !d.getType().isAir()) {
            ItemStack out = smelt ? this.smelted(d) : d;
            Map<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack[]{out});

            for(ItemStack rest : left.values()) {
               p.getWorld().dropItemNaturally(p.getLocation(), rest);
            }
         }
      }

   }

   private ItemStack smelted(ItemStack in) {
      if (in.hasItemMeta()) {
         return in;
      } else {
         ItemStack r = (ItemStack)this.smeltTable().get(in.getType());
         if (r == null) {
            return in;
         } else {
            ItemStack out = r.clone();
            out.setAmount(Math.max(1, r.getAmount()) * in.getAmount());
            return out;
         }
      }
   }

   private Map<Material, ItemStack> smeltTable() {
      if (this.smeltTable != null) {
         return this.smeltTable;
      } else {
         Map<Material, ItemStack> m = new EnumMap(Material.class);
         Iterator<Recipe> it = Bukkit.recipeIterator();

         while(it.hasNext()) {
            Recipe r = (Recipe)it.next();
            if (r instanceof FurnaceRecipe) {
               FurnaceRecipe fr = (FurnaceRecipe)r;
               if (r instanceof Keyed) {
                  RecipeChoice var6 = fr.getInputChoice();
                  if (var6 instanceof RecipeChoice.MaterialChoice) {
                     RecipeChoice.MaterialChoice mc = (RecipeChoice.MaterialChoice)var6;

                     for(Material in : mc.getChoices()) {
                        m.putIfAbsent(in, fr.getResult());
                     }
                  }
               }
            }
         }

         this.smeltTable = m;
         return m;
      }
   }

   private static void effect(Block b, boolean sound) {
      Location at = b.getLocation().add((double)0.5F, (double)0.5F, (double)0.5F);
      World w = b.getWorld();
      Fx.spawnParticle((World)w, Particle.BLOCK, at, 6, (double)0.25F, (double)0.25F, (double)0.25F, (double)0.0F, Material.AMETHYST_BLOCK.createBlockData());
      if (sound) {
         w.playSound(at, "minecraft:block.amethyst_block.break", SoundCategory.BLOCKS, 1.0F, 1.0F);
      }

   }
}
