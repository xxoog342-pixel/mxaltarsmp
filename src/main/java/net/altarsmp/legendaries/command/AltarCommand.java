package net.altarsmp.legendaries.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.gui.WeaponConfigDialogs;
import net.altarsmp.legendaries.pedestal.PedestalCommands;
import net.altarsmp.legendaries.session.CraftingSession;
import net.altarsmp.legendaries.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class AltarCommand implements TabExecutor {
   private final AltarSMP plugin;
   private final PedestalCommands pedestals;
   private static final List<String> KILL_WEAPONS = List.of("bloodlust", "knightfall", "ancient_blade");

   public AltarCommand(AltarSMP plugin) {
      this.plugin = plugin;
      this.pedestals = new PedestalCommands(plugin);
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0) {
         sender.sendMessage(AltarSMP.info("/" + label + " <menu|reload|session|config|give|cooldown|setkills|pedestal|ingredient|infection|contagion|windfab>"));
         return true;
      } else {
         switch (args[0].toLowerCase(Locale.ROOT)) {
            case "menu":
               if (!(sender instanceof Player)) {
                  sender.sendMessage("Players only.");
                  return true;
               }

               Player p = (Player)sender;
               if (!p.hasPermission("altarsmp.menu")) {
                  p.sendMessage(AltarSMP.error("You don't have permission to do that."));
                  return true;
               }

               this.plugin.menu().open(p);
               break;
            case "reload":
               if (!sender.hasPermission("altarsmp.reload")) {
                  sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
                  return true;
               }

               this.plugin.reloadAll();
               sender.sendMessage(AltarSMP.info("Reloaded config, weapons, recipes and pedestals."));
               break;
            case "give":
               this.give(sender, label, args);
               break;
            case "cooldown":
            case "cooldowns":
               this.cooldown(sender, label, args);
               break;
            case "setkills":
               this.setKills(sender, label, args);
               break;
            case "pedestal":
               this.pedestals.run(sender, label + " pedestal", (String[])Arrays.copyOfRange(args, 1, args.length));
               break;
            case "ingredient":
               this.ingredient(sender, label, args);
               break;
            case "infection":
               this.infection(sender, label, args);
               break;
            case "contagion":
               this.contagion(sender, label, args);
               break;
            case "windfab":
            case "fabricator":
               this.windfab(sender, label, args);
               break;
            case "config":
            case "cfg":
               this.config(sender, label, args);
               break;
            case "session":
            case "sessions":
               this.session(sender, label, args);
               break;
            default:
               sender.sendMessage(AltarSMP.error("Unknown subcommand."));
         }

         return true;
      }
   }

   private void give(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else if (args.length < 2) {
         sender.sendMessage(AltarSMP.info("/" + label + " give <weapon> [player]"));
      } else if (args[1].equalsIgnoreCase("contagion_signal")) {
         Player var12;
         if (args.length > 2) {
            var12 = Bukkit.getPlayerExact(args[2]);
         } else if (sender instanceof Player) {
            Player p = (Player)sender;
            var12 = p;
         } else {
            var12 = null;
         }

         Player t = var12;
         if (t == null) {
            sender.sendMessage(AltarSMP.error("Player not found."));
         } else {
            t.getInventory().addItem(new ItemStack[]{this.plugin.contagion().buildItem()}).values().forEach((rest) -> t.getWorld().dropItemNaturally(t.getLocation(), rest));
            sender.sendMessage(AltarSMP.info("Gave contagion_signal to " + t.getName() + "."));
         }
      } else if (args[1].equalsIgnoreCase("windweaver_fabricator")) {
         Player var11;
         if (args.length > 2) {
            var11 = Bukkit.getPlayerExact(args[2]);
         } else if (sender instanceof Player) {
            Player p = (Player)sender;
            var11 = p;
         } else {
            var11 = null;
         }

         Player t = var11;
         if (t == null) {
            sender.sendMessage(AltarSMP.error("Player not found."));
         } else {
            t.getInventory().addItem(new ItemStack[]{this.plugin.windfab().buildItem()}).values().forEach((rest) -> t.getWorld().dropItemNaturally(t.getLocation(), rest));
            sender.sendMessage(AltarSMP.info("Gave windweaver_fabricator to " + t.getName() + "."));
         }
      } else {
         Weapon w = this.plugin.weapons().get(args[1].toLowerCase(Locale.ROOT));
         if (w == null) {
            sender.sendMessage(AltarSMP.error("Unknown weapon. Options: " + String.join(", ", this.plugin.weapons().ids()) + ", contagion_signal, windweaver_fabricator"));
         } else {
            Player var10000;
            if (args.length > 2) {
               var10000 = Bukkit.getPlayerExact(args[2]);
            } else if (sender instanceof Player) {
               Player p = (Player)sender;
               var10000 = p;
            } else {
               var10000 = null;
            }

            Player target = var10000;
            if (target == null) {
               sender.sendMessage(AltarSMP.error("Player not found."));
            } else {
               target.getInventory().addItem(new ItemStack[]{this.plugin.buildFor(target, w)}).values().forEach((rest) -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
               String var10001 = w.id;
               sender.sendMessage(AltarSMP.info("Gave " + var10001 + " to " + target.getName() + "."));
            }
         }
      }
   }

   private void cooldown(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else {
         Player var10000;
         if (args.length > 1) {
            var10000 = Bukkit.getPlayerExact(args[1]);
         } else if (sender instanceof Player) {
            Player p = (Player)sender;
            var10000 = p;
         } else {
            var10000 = null;
         }

         Player target = var10000;
         if (target == null) {
            sender.sendMessage(AltarSMP.error(args.length > 1 ? "Player not found." : "/" + label + " cooldown <player>"));
         } else {
            this.plugin.crazySlots().resetTransformed(target);
            this.plugin.cooldowns().resetAbilities(target);

            for(Weapon w : this.plugin.weapons().all()) {
               target.setCooldown(w.material, 0);
            }

            sender.sendMessage(AltarSMP.info("Reset all weapon cooldowns for " + target.getName() + "."));
         }
      }
   }

   private void contagion(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else {
         String mode = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "status";
         if (mode.equals("cancel")) {
            sender.sendMessage(this.plugin.contagion().cancel() ? AltarSMP.info("Contagion Ritual cancelled. Nobody was converted.") : AltarSMP.error("No Contagion Ritual is running."));
         } else {
            String var10001 = this.plugin.contagion().isActive() ? "RUNNING" : "idle";
            sender.sendMessage(AltarSMP.info("Contagion Ritual: " + var10001 + ". /" + label + " contagion <status|cancel>"));
         }

      }
   }

   private void windfab(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else {
         String mode = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "status";
         if (mode.equals("cancel")) {
            sender.sendMessage(this.plugin.windfab().cancel() ? AltarSMP.info("Windweaver Fabricator cancelled. Nobody received the sword.") : AltarSMP.error("No Windweaver Fabricator is running."));
         } else {
            String var10001 = this.plugin.windfab().isActive() ? "RUNNING" : "idle";
            sender.sendMessage(AltarSMP.info("Windweaver Fabricator: " + var10001 + ". /" + label + " windfab <status|cancel>"));
         }

      }
   }

   private void config(CommandSender sender, String label, String[] args) {
      WeaponConfigDialogs d = this.plugin.configDialogs();
      if (!WeaponConfigDialogs.canEdit(sender)) {
         sender.sendMessage(AltarSMP.error("You don't have permission to edit configs."));
      } else if (args.length < 2) {
         if (sender instanceof Player) {
            Player p = (Player)sender;
            d.open(p, d.rootTarget());
         } else {
            sender.sendMessage(AltarSMP.info("/" + label + " config <weapon|fabricator|plugin:<section>> [path] [value]"));
         }

      } else {
         WeaponConfigDialogs.Target t = d.resolve(args[1]);
         if (t == null) {
            sender.sendMessage(AltarSMP.error("Unknown config '" + args[1] + "'. Use a weapon id, 'fabricator' or plugin:<section>."));
         } else if (args.length != 2) {
            String path = args[2];
            if (args.length == 3) {
               Object v = d.get(t, path);
               sender.sendMessage(v == null ? Text.parse("&8» &c" + path + " is not set for " + t.id() + ".") : Text.parse("&8» &6" + t.id() + " &8› &f" + path + " &7= &e" + String.valueOf(v)));
            } else {
               String value = String.join(" ", (CharSequence[])Arrays.copyOfRange(args, 3, args.length));
               sender.sendMessage(d.set(t, path, value, sender.getName()));
            }
         } else if (sender instanceof Player) {
            Player p = (Player)sender;
            d.open(p, t);
         } else {
            String var10001 = t.id();
            sender.sendMessage(Text.parse("&8» &6" + var10001 + " &8(" + t.fileName() + ")"));

            for(String path : d.paths(t)) {
               sender.sendMessage(Text.parse("&8  • &7" + path + " &8= &f" + String.valueOf(d.get(t, path))));
            }

         }
      }
   }

   private List<String> configTargets() {
      List<String> l = new ArrayList(this.plugin.weapons().ids());
      return l;
   }

   private void session(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else {
         CraftingSession cs = this.plugin.craftingSession();
         switch (args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "") {
            case "crafting":
            case "craft":
               if (args.length < 3) {
                  sender.sendMessage(Text.parse("&8» &6/" + label + " session crafting <starts-in>"));
                  sender.sendMessage(Text.parse("&8  • &7e.g. &f30m &7= opens in 30 minutes"));
                  sender.sendMessage(Text.parse("&8  • &7e.g. &fnow &7= opens right away"));
                  sender.sendMessage(Text.parse("&8  • &7Altars stay open until you close them: &f/" + label + " session cancel &7or &f/" + label + " pedestal close"));
                  return;
               }

               long in = CraftingSession.parse(args[2]);
               if (in < 0L) {
                  sender.sendMessage(AltarSMP.error("Bad time. Use things like 30m, 1h, 1h30m, 90s or now."));
                  return;
               }

               cs.scheduleFromCommand(in);
               break;
            case "cancel":
            case "end":
            case "stop":
               boolean wasScheduled = cs.cancel();
               sender.sendMessage(Text.parse(wasScheduled ? "&8» &7Scheduled session cancelled. Altars are &cclosed&7." : "&8» &7Altars are &cclosed&7."));
               break;
            case "status":
            case "":
               String var10001 = cs.status();
               sender.sendMessage(Text.parse("&8» " + var10001 + (sub.isEmpty() ? "\n&8» &7/" + label + " session <crafting|status|cancel>" : "")));
               break;
            default:
               sender.sendMessage(Text.parse("&8» &7/" + label + " session <crafting|status|cancel>"));
         }

      }
   }

   private void infection(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.infection")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else if (this.plugin.roles() == null) {
         sender.sendMessage(AltarSMP.error("Infection is still starting up, try again in a moment."));
      } else {
         switch (args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "status") {
            case "on":
               String err = this.plugin.roles().set(true);
               sender.sendMessage(err == null ? AltarSMP.info("Infection is now ON (vampire / human / pale roles active).") : AltarSMP.error(err));
               break;
            case "off":
               String err = this.plugin.roles().set(false);
               sender.sendMessage(err == null ? AltarSMP.info("Infection is now OFF (roles paused; assigned roles are kept).") : AltarSMP.error(err));
               break;
            case "status":
               String var10001 = this.plugin.roles().isOn() ? "ON" : "OFF";
               sender.sendMessage(AltarSMP.info("Infection is " + var10001 + ". Use /" + label + " infection <on|off>."));
               break;
            default:
               sender.sendMessage(AltarSMP.info("/" + label + " infection <on|off|status>"));
         }

      }
   }

   private void setKills(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else {
         if (args.length >= 2 && args[1].matches("-?\\d+")) {
            String[] shifted = new String[args.length + 1];
            shifted[0] = args[0];
            shifted[1] = "bloodlust";
            System.arraycopy(args, 1, shifted, 2, args.length - 1);
            args = shifted;
         }

         if (args.length < 3) {
            sender.sendMessage(AltarSMP.info("/" + label + " setkills <bloodlust|knightfall|ancient_blade> <amount> [player]"));
         } else {
            String weapon = args[1].toLowerCase(Locale.ROOT);
            if (!KILL_WEAPONS.contains(weapon)) {
               sender.sendMessage(AltarSMP.error("Unknown weapon. Choose: bloodlust, knightfall, ancient_blade."));
            } else {
               int amount;
               try {
                  amount = Integer.parseInt(args[2]);
               } catch (NumberFormatException var9) {
                  sender.sendMessage(AltarSMP.error("Amount must be a number."));
                  return;
               }

               amount = Math.max(0, amount);
               Player var10000;
               if (args.length > 3) {
                  var10000 = Bukkit.getPlayerExact(args[3]);
               } else if (sender instanceof Player) {
                  Player p = (Player)sender;
                  var10000 = p;
               } else {
                  var10000 = null;
               }

               Player target = var10000;
               if (target == null) {
                  sender.sendMessage(AltarSMP.error("Player not found."));
               } else {
                  switch (weapon) {
                     case "bloodlust":
                        this.plugin.bloodlust().setKills(target, amount);
                        String var12 = target.getName();
                        sender.sendMessage(AltarSMP.info("Set " + var12 + "'s Bloodlust kills to " + amount + "."));
                        break;
                     case "knightfall":
                        if (!this.plugin.knightfall().setKills(target, amount)) {
                           sender.sendMessage(AltarSMP.error(target.getName() + " must be holding Knightfall in the main hand."));
                           return;
                        }

                        String var10001 = target.getName();
                        sender.sendMessage(AltarSMP.info("Set " + var10001 + "'s Knightfall kills to " + amount + "."));
                        break;
                     default:
                        this.plugin.ancientBlade().setKills(target, amount);
                        String var13 = target.getName();
                        sender.sendMessage(AltarSMP.info("Set " + var13 + "'s Ancient Blade kills to " + amount + "."));
                  }

               }
            }
         }
      }
   }

   private void ingredient(CommandSender sender, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.admin")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
      } else {
         String sub = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
         byte var6 = -1;
         switch (sub.hashCode()) {
            case 113762:
               if (sub.equals("set")) {
                  var6 = 1;
               }
               break;
            case 3173137:
               if (sub.equals("give")) {
                  var6 = 2;
               }
               break;
            case 3322014:
               if (sub.equals("list")) {
                  var6 = 0;
               }
         }

         label95: {
            switch (args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "") {
               case "list":
                  sender.sendMessage(AltarSMP.info("Custom ingredients:"));

                  for(String k : this.plugin.recipes().customKeys()) {
                     sender.sendMessage(AltarSMP.info(" - " + k + (this.plugin.recipes().hasOverride(k) ? " (your item)" : " (placeholder)")));
                  }
                  break;
               case "set":
                  if (!(sender instanceof Player)) {
                     break label95;
                  }

                  Player p = (Player)sender;
                  if (args.length < 3) {
                     break label95;
                  }

                  ItemStack hand = p.getInventory().getItemInMainHand();
                  if (hand.getType().isAir()) {
                     p.sendMessage(AltarSMP.error("Hold the item in your main hand."));
                     return;
                  }

                  this.plugin.recipes().setOverride(args[2], hand);
                  this.plugin.manager().reloadRecipes();
                  p.sendMessage(AltarSMP.info("Saved your held item as ingredient '" + args[2].toLowerCase(Locale.ROOT) + "'."));
                  break;
               case "give":
                  if (args.length < 3) {
                     sender.sendMessage(AltarSMP.info("/" + label + " ingredient give <key> [amount] [player]"));
                     return;
                  }

                  int amount = 1;
                  if (args.length > 3) {
                     try {
                        amount = Math.max(1, Math.min(2304, Integer.parseInt(args[3])));
                     } catch (NumberFormatException var12) {
                        sender.sendMessage(AltarSMP.error("Amount must be a number."));
                        return;
                     }
                  }

                  Player var10000;
                  if (args.length > 4) {
                     var10000 = Bukkit.getPlayerExact(args[4]);
                  } else if (sender instanceof Player) {
                     Player p = (Player)sender;
                     var10000 = p;
                  } else {
                     var10000 = null;
                  }

                  Player target = var10000;
                  ItemStack item = this.plugin.recipes().ingredient(args[2], 1);
                  if (target == null || item == null) {
                     sender.sendMessage(AltarSMP.error("Unknown ingredient or player."));
                     return;
                  }

                  int left = amount;

                  while(left > 0) {
                     ItemStack stack = item.clone();
                     stack.setAmount(Math.min(left, stack.getMaxStackSize()));
                     left -= stack.getAmount();
                     target.getInventory().addItem(new ItemStack[]{stack}).values().forEach((rest) -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
                  }

                  sender.sendMessage(AltarSMP.info("Gave " + amount + "x " + args[2] + " to " + target.getName() + "."));
                  break;
               default:
                  sender.sendMessage(AltarSMP.info("/" + label + " ingredient <list|set|give>"));
            }

            return;
         }

         sender.sendMessage(AltarSMP.info("/" + label + " ingredient set <key>   (hold the real item)"));
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> out = new ArrayList();
      if (args.length == 1) {
         if (sender.hasPermission("altarsmp.menu")) {
            out.add("menu");
         }

         if (sender.hasPermission("altarsmp.reload")) {
            out.add("reload");
         }

         if (sender.hasPermission("altarsmp.admin")) {
            out.addAll(List.of("give", "cooldown", "setkills", "ingredient", "contagion", "windfab", "session"));
         }

         if (WeaponConfigDialogs.canEdit(sender)) {
            out.add("config");
         }

         if (sender.hasPermission("altarsmp.pedestal.admin")) {
            out.add("pedestal");
         }

         if (sender.hasPermission("altarsmp.infection")) {
            out.add("infection");
         }

         return filter(out, args[0]);
      } else {
         String sub = args[0].toLowerCase(Locale.ROOT);
         if (sub.equals("pedestal")) {
            return this.pedestals.tab(sender, (String[])Arrays.copyOfRange(args, 1, args.length));
         } else if (sub.equals("infection")) {
            return args.length == 2 && sender.hasPermission("altarsmp.infection") ? filter(List.of("on", "off", "status"), args[1]) : List.of();
         } else if ((sub.equals("config") || sub.equals("cfg")) && WeaponConfigDialogs.canEdit(sender)) {
            if (args.length == 2) {
               return filter(this.configTargets(), args[1]);
            } else if (args.length == 3) {
               WeaponConfigDialogs.Target t = this.plugin.configDialogs().resolve(args[1]);
               return t == null ? List.of() : filter(this.plugin.configDialogs().paths(t), args[2]);
            } else if (args.length == 4) {
               WeaponConfigDialogs.Target t = this.plugin.configDialogs().resolve(args[1]);
               Object cur = t == null ? null : this.plugin.configDialogs().get(t, args[2]);
               if (cur instanceof Boolean) {
                  return filter(List.of("true", "false"), args[3]);
               } else {
                  return cur == null ? List.of() : filter(List.of(String.valueOf(cur)), args[3]);
               }
            } else {
               return List.of();
            }
         } else if (!sender.hasPermission("altarsmp.admin")) {
            return List.of();
         } else if (!sub.equals("session") && !sub.equals("sessions")) {
            if (sub.equals("give")) {
               if (args.length == 2) {
                  return filter(withContagion(this.plugin.weapons().ids()), args[1]);
               }

               if (args.length == 3) {
                  return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[2]);
               }
            }

            if (sub.equals("contagion") && args.length == 2) {
               return filter(List.of("status", "cancel"), args[1]);
            } else if ((sub.equals("windfab") || sub.equals("fabricator")) && args.length == 2) {
               return filter(List.of("status", "cancel"), args[1]);
            } else if (sub.equals("cooldown") && args.length == 2) {
               return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
            } else {
               if (sub.equals("setkills")) {
                  if (args.length == 2) {
                     return filter(KILL_WEAPONS, args[1]);
                  }

                  if (args.length == 3) {
                     return filter(List.of("0", "2", "4", "6", "8", "10"), args[2]);
                  }

                  if (args.length == 4) {
                     return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[3]);
                  }
               }

               if (sub.equals("ingredient")) {
                  if (args.length == 2) {
                     return filter(List.of("list", "set", "give"), args[1]);
                  }

                  if (args.length == 3 && !args[1].equalsIgnoreCase("list")) {
                     return filter(new ArrayList(this.plugin.recipes().customKeys()), args[2]);
                  }

                  if (args.length == 5 && args[1].equalsIgnoreCase("give")) {
                     return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[4]);
                  }
               }

               return List.of();
            }
         } else if (args.length == 2) {
            return filter(List.of("crafting", "status", "cancel"), args[1]);
         } else if (args.length == 3 && args[1].equalsIgnoreCase("crafting")) {
            return filter(List.of("now", "5m", "10m", "15m", "30m", "1h"), args[2]);
         } else {
            return args.length == 4 && args[1].equalsIgnoreCase("crafting") ? filter(List.of("15m", "30m", "45m", "1h"), args[3]) : List.of();
         }
      }
   }

   private static List<String> withContagion(Collection<String> ids) {
      List<String> l = new ArrayList(ids);
      l.add("contagion_signal");
      l.add("windweaver_fabricator");
      return l;
   }

   private static List<String> filter(List<String> opts, String prefix) {
      return opts.stream().filter((o) -> o.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))).toList();
   }
}
