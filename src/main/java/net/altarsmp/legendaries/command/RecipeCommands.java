package net.altarsmp.legendaries.command;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.recipes.CustomRecipe;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class RecipeCommands implements TabExecutor {
   private static final Pattern NAME = Pattern.compile("[a-z0-9_\\-]{1,32}");
   private final AltarSMP plugin;

   public RecipeCommands(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (command.getName().equalsIgnoreCase("altarrecipes")) {
         this.recipes(sender);
      } else {
         this.admin(sender, label, args);
      }

      return true;
   }

   private void recipes(CommandSender sender) {
      if (sender instanceof Player p) {
         if (!p.hasPermission("altarsmp.recipes")) {
            p.sendMessage(AltarSMP.error("You don't have permission to do that."));
         } else {
            this.plugin.recipeMenu().open(p);
         }
      } else {
         sender.sendMessage("Players only.");
      }
   }

   private void admin(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.recipes.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else if (args.length == 0) {
         sender.sendMessage(AltarSMP.info("/" + label + " create <name>  |  /" + label + " delete <name>"));
      } else {
         switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> this.create(sender, label, args);
            case "delete" -> this.delete(sender, label, args);
            default -> sender.sendMessage(AltarSMP.error("Unknown option. Use create or delete."));
         }

      }
   }

   private void create(CommandSender sender, String label, String[] args) {
      if (sender instanceof Player p) {
         if (args.length < 2) {
            p.sendMessage(AltarSMP.info("/" + label + " create <name>   (hold the item the recipe should craft)"));
         } else {
            String name = args[1].toLowerCase(Locale.ROOT);
            if (!NAME.matcher(name).matches()) {
               p.sendMessage(AltarSMP.error("Names can use a-z, 0-9, _ and - (max 32 characters)."));
            } else if (this.plugin.customRecipes().get(name) == null && this.plugin.weapons().get(name) == null && this.plugin.recipes().entries(name) == null) {
               ItemStack hand = p.getInventory().getItemInMainHand();
               if (hand.getType().isAir()) {
                  p.sendMessage(AltarSMP.error("Hold the item this recipe should craft in your main hand."));
               } else {
                  this.plugin.recipeCreator().open(p, name, hand);
               }
            } else {
               p.sendMessage(AltarSMP.error("A recipe named '" + name + "' already exists."));
            }
         }
      } else {
         sender.sendMessage("Players only.");
      }
   }

   private void delete(CommandSender sender, String label, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(AltarSMP.info("/" + label + " delete <name>"));
      } else {
         String name = args[1].toLowerCase(Locale.ROOT);
         CustomRecipe r = this.plugin.customRecipes().get(name);
         if (r == null) {
            sender.sendMessage(AltarSMP.error("No recipe named '" + name + "'. (Built-in altar recipes are edited in recipes.yml.)"));
         } else {
            this.plugin.customRecipes().remove(name);
            int unlinked = this.plugin.manager().unlinkCustom(name);
            sender.sendMessage(AltarSMP.info("Recipe '" + name + "' deleted." + (unlinked > 0 ? " " + unlinked + " pedestal(s) were using it; they keep their last recipe, remove them with /altarsmp pedestal remove." : "")));
         }
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (command.getName().equalsIgnoreCase("altarrecipe") && sender.hasPermission("altarsmp.recipes.admin")) {
         if (args.length == 1) {
            return filter(List.of("create", "delete"), args[0]);
         } else {
            return args.length == 2 && args[0].equalsIgnoreCase("delete") ? filter(this.plugin.customRecipes().names(), args[1]) : List.of();
         }
      } else {
         return List.of();
      }
   }

   private static List<String> filter(List<String> opts, String prefix) {
      return opts.stream().filter((o) -> o.startsWith(prefix.toLowerCase(Locale.ROOT))).toList();
   }
}
