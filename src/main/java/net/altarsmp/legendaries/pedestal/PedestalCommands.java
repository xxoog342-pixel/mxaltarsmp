package net.altarsmp.legendaries.pedestal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.recipes.CustomRecipe;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class PedestalCommands {
   private final AltarSMP plugin;
   private static final Set<String> HIDDEN_FROM_CREATE = Set.of("amethyst_pickaxe", "amethyst_axe", "bow_of_deception", "pale_cannon_crazy");

   public PedestalCommands(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public boolean run(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.pedestal.admin")) {
         sender.sendMessage(Component.text("You don't have permission to do that.", NamedTextColor.RED));
         return true;
      } else if (args.length == 0) {
         sender.sendMessage(AltarSMP.info("/" + label + " <create [weapon]|edit|remove|reset|list|open|close>"));
         return true;
      } else {
         PedestalManager mgr = this.plugin.manager();
         switch (args[0].toLowerCase()) {
            case "create":
               if (!(sender instanceof Player)) {
                  sender.sendMessage("Players only.");
                  return true;
               }

               Player player = (Player)sender;
               Weapon p = null;
               CustomRecipe option = null;
               String value = null;
               ItemStack deg = null;
               List var32 = null;
               ItemStack var33 = player.getInventory().getItemInMainHand();
               if (args.length > 1) {
                  p = this.plugin.weapons().get(args[1].toLowerCase());
                  if (p == null) {
                     String key = args[1].toLowerCase();
                     ItemStack made = this.plugin.recipes().entries(key) != null ? this.plugin.recipes().ingredient(key, 1) : null;
                     if (made != null) {
                        var32 = this.plugin.recipes().build(key);
                        if (var32 == null) {
                           player.sendMessage(AltarSMP.error("The recipe '" + key + "' in recipes.yml has an unknown ingredient."));
                           return true;
                        }

                        value = key;
                        deg = made;
                     } else {
                        option = this.plugin.customRecipes().get(args[1]);
                        if (option == null) {
                           List<String> options = new ArrayList(this.plugin.weapons().ids());

                           for(String id : this.plugin.recipes().recipeIds()) {
                              if (!options.contains(id)) {
                                 options.add(id);
                              }
                           }

                           options.addAll(this.plugin.customRecipes().altarNames());
                           player.sendMessage(AltarSMP.error("Unknown weapon or recipe '" + args[1] + "'. Options: " + String.join(", ", options)));
                           return true;
                        }

                        if (option.crafting()) {
                           player.sendMessage(AltarSMP.error("'" + option.name + "' is a crafting table recipe, it can't be used on an altar."));
                           return true;
                        }

                        var32 = option.copyIngredients();
                     }
                  } else {
                     var32 = this.plugin.recipes().build(p.id);
                     if (var32 == null) {
                        player.sendMessage(AltarSMP.error("No recipe for " + p.id + " in recipes.yml."));
                        return true;
                     }
                  }
               } else if (var33.getType().isAir()) {
                  player.sendMessage(AltarSMP.error("Use /" + label + " create <weapon>, or hold the item this altar should craft."));
                  return true;
               }

               Block target = player.getTargetBlockExact(6);
               Location loc = target != null ? target.getRelative(BlockFace.UP).getLocation() : player.getLocation().getBlock().getLocation();
               if (!loc.getBlock().isEmpty() && !loc.getBlock().isReplaceable()) {
                  player.sendMessage(AltarSMP.error("There's no free space for a pedestal there."));
                  return true;
               }

               if (mgr.at(loc) != null) {
                  player.sendMessage(AltarSMP.error("There is already an altar there."));
                  return true;
               }

               if (p != null) {
                  mgr.createForWeapon(p.id, p.create(Map.of("%kills%", "0"), List.of()), var32, loc);
                  player.sendMessage(AltarSMP.info("Altar created for " + p.id + "."));
               } else if (value != null) {
                  mgr.createForWeapon(value, deg, var32, loc);
                  player.sendMessage(AltarSMP.info("Altar created for " + value + "."));
               } else if (option != null) {
                  mgr.createForCustom(option.name, option.result.clone(), var32, loc);
                  player.sendMessage(AltarSMP.info("Altar created for recipe " + option.name + "."));
               } else {
                  this.plugin.gui().open(player, var33, loc);
               }
               break;
            case "remove":
               Player player = this.playerOnly(sender);
               if (player == null) {
                  return true;
               }

               Pedestal p = mgr.lookingAt(player);
               if (p == null) {
                  player.sendMessage(AltarSMP.error("Look at an altar first."));
                  return true;
               }

               mgr.remove(p);
               player.sendMessage(AltarSMP.info("Altar removed."));
               break;
            case "reset":
               Player player = this.playerOnly(sender);
               if (player == null) {
                  return true;
               }

               Pedestal p = mgr.lookingAt(player);
               if (p == null) {
                  player.sendMessage(AltarSMP.error("Look at an altar first."));
                  return true;
               }

               mgr.reset(p);
               player.sendMessage(AltarSMP.info("Altar reset."));
               break;
            case "edit":
               Player player = this.playerOnly(sender);
               if (player == null) {
                  return true;
               }

               Pedestal p = mgr.lookingAt(player);
               if (p == null) {
                  player.sendMessage(AltarSMP.error("Look at an altar first."));
                  return true;
               }

               String option = args.length > 1 ? args[1].toLowerCase() : "";
               if (option.isEmpty()) {
                  player.sendMessage(AltarSMP.info("Current: size " + p.itemScale + ", height " + p.itemHeight + ", textheight " + p.textHeight + ", rotation x " + p.rotX + " y " + p.rotY + " z " + p.rotZ + ", spin " + p.spinSpeed));
                  player.sendMessage(AltarSMP.info("/" + label + " edit <size|height|textheight|spin> <number>"));
                  player.sendMessage(AltarSMP.info("/" + label + " edit rotation <x|y|z> <degrees>   (or: rotation reset)"));
                  return true;
               }

               if (option.equals("rotation")) {
                  if (args.length == 3 && args[2].equalsIgnoreCase("reset")) {
                     p.rotX = 0.0F;
                     p.rotY = 0.0F;
                     p.rotZ = 0.0F;
                     p.angle = 0.0F;
                     mgr.applyEdit(p);
                     player.sendMessage(AltarSMP.info("Rotation reset."));
                     return true;
                  }

                  if (args.length < 4) {
                     player.sendMessage(AltarSMP.info("Usage: /" + label + " edit rotation <x|y|z> <degrees>"));
                     return true;
                  }

                  Double v = parse(args[3]);
                  if (v == null) {
                     player.sendMessage(AltarSMP.error("'" + args[3] + "' is not a number."));
                     return true;
                  }

                  float deg = (float)((v % (double)360.0F + (double)360.0F) % (double)360.0F);
                  switch (args[2].toLowerCase()) {
                     case "x":
                        p.rotX = deg;
                        break;
                     case "y":
                        p.rotY = deg;
                        p.angle = 0.0F;
                        break;
                     case "z":
                        p.rotZ = deg;
                        break;
                     default:
                        player.sendMessage(AltarSMP.error("Axis must be x, y or z."));
                        return true;
                  }

                  mgr.applyEdit(p);
                  String var10001 = args[2].toLowerCase();
                  player.sendMessage(AltarSMP.info("Rotation " + var10001 + " set to " + deg + "."));
                  return true;
               }

               if (args.length < 3) {
                  player.sendMessage(AltarSMP.info("Usage: /" + label + " edit " + option + " <number>"));
                  return true;
               }

               Double value = parse(args[2]);
               if (value == null) {
                  player.sendMessage(AltarSMP.error("'" + args[2] + "' is not a number."));
                  return true;
               }

               switch (option) {
                  case "size":
                     if (value < 0.1 || value > (double)10.0F) {
                        player.sendMessage(AltarSMP.error("Size must be between 0.1 and 10."));
                        return true;
                     }

                     p.itemScale = value.floatValue();
                     break;
                  case "height":
                     if (value < (double)0.0F || value > (double)10.0F) {
                        player.sendMessage(AltarSMP.error("Height must be between 0 and 10."));
                        return true;
                     }

                     p.itemHeight = value;
                     break;
                  case "textheight":
                     if (value < (double)0.0F || value > (double)15.0F) {
                        player.sendMessage(AltarSMP.error("Text height must be between 0 and 15."));
                        return true;
                     }

                     p.textHeight = value;
                     break;
                  case "spin":
                     if (value < (double)-720.0F || value > (double)720.0F) {
                        player.sendMessage(AltarSMP.error("Spin must be between -720 and 720 (degrees per second, 0 = stop)."));
                        return true;
                     }

                     p.spinSpeed = value.floatValue();
                     break;
                  default:
                     player.sendMessage(AltarSMP.error("Choose size, height, textheight, rotation or spin."));
                     return true;
               }

               mgr.applyEdit(p);
               player.sendMessage(AltarSMP.info("Updated " + option + " to " + value + "."));
               break;
            case "open":
               mgr.setOpen(true);
               break;
            case "close":
               mgr.setOpen(false);
               break;
            case "list":
               sender.sendMessage(AltarSMP.info(mgr.all().size() + " altar(s):"));

               for(Pedestal p : mgr.all()) {
                  sender.sendMessage(((TextComponent)Component.text(" - ", NamedTextColor.GRAY).append(ItemUtil.name(p.result))).append(Component.text(" @ " + p.worldName + " " + p.x + " " + p.y + " " + p.z + (p.used ? " (used)" : ""), NamedTextColor.GRAY)));
               }
               break;
            default:
               sender.sendMessage(AltarSMP.error("Unknown subcommand."));
         }

         return true;
      }
   }

   private static Double parse(String s) {
      try {
         return Double.parseDouble(s);
      } catch (NumberFormatException var2) {
         return null;
      }
   }

   private Player playerOnly(CommandSender sender) {
      if (sender instanceof Player p) {
         return p;
      } else {
         sender.sendMessage("Players only.");
         return null;
      }
   }

   public List<String> tab(CommandSender sender, String[] args) {
      if (!sender.hasPermission("altarsmp.pedestal.admin")) {
         return List.of();
      } else if (args.length == 1) {
         return filter(List.of("create", "edit", "remove", "reset", "list", "open", "close"), args[0]);
      } else if (args.length == 2 && args[0].equalsIgnoreCase("create")) {
         List<String> options = new ArrayList(this.plugin.weapons().ids());

         for(String id : this.plugin.recipes().recipeIds()) {
            if (!options.contains(id)) {
               options.add(id);
            }
         }

         options.addAll(this.plugin.customRecipes().altarNames());
         options.removeAll(HIDDEN_FROM_CREATE);
         return filter(options, args[1]);
      } else if (args.length == 2 && args[0].equalsIgnoreCase("edit")) {
         return filter(List.of("size", "height", "textheight", "rotation", "spin"), args[1]);
      } else {
         return args.length == 3 && args[0].equalsIgnoreCase("edit") && args[1].equalsIgnoreCase("rotation") ? filter(List.of("x", "y", "z", "reset"), args[2]) : List.of();
      }
   }

   private static List<String> filter(Collection<String> opts, String prefix) {
      return opts.stream().filter((o) -> o.startsWith(prefix.toLowerCase())).toList();
   }
}
