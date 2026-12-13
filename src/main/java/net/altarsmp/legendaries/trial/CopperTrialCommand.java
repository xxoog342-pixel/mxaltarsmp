package net.altarsmp.legendaries.trial;

import java.util.List;
import java.util.Locale;
import net.altarsmp.legendaries.AltarSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class CopperTrialCommand implements TabExecutor {
   private final AltarSMP plugin;

   public CopperTrialCommand(AltarSMP plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("altarsmp.coppertrial")) {
         sender.sendMessage(AltarSMP.error("You don't have permission to do that."));
         return true;
      } else if (args.length < 2) {
         sender.sendMessage(AltarSMP.info("/" + label + " <" + String.join("|", CopperTrials.TRIALS) + "> <start|end>"));
         return true;
      } else {
         String trial = args[0].toLowerCase(Locale.ROOT);
         String action = args[1].toLowerCase(Locale.ROOT);
         CopperTrials trials = this.plugin.copperTrials();
         if (!CopperTrials.TRIALS.contains(trial)) {
            sender.sendMessage(AltarSMP.error("Unknown copper trial '" + args[0] + "'. Available: " + String.join(", ", CopperTrials.TRIALS)));
            return true;
         } else if (trial.equals("chestplate")) {
            ChestplateTrial chestplate = this.plugin.chestplate();
            switch (action) {
               case "start":
                  if (sender instanceof Player) {
                     Player p = (Player)sender;
                     if (chestplate.startEvent(p.getLocation())) {
                        sender.sendMessage(AltarSMP.info("Copper Chestplate event started."));
                     } else {
                        sender.sendMessage(AltarSMP.error("The Copper Chestplate event is already running. Use /" + label + " chestplate end first."));
                     }
                  } else {
                     sender.sendMessage(AltarSMP.error("Run this as a player: the platform is built at the top of the world at your x and z."));
                  }
                  break;
               case "end":
                  if (!chestplate.endEvent()) {
                     sender.sendMessage(AltarSMP.error("The Copper Chestplate event isn't running."));
                  } else {
                     sender.sendMessage(AltarSMP.info("Copper Chestplate event ended and the platform was removed."));
                  }
                  break;
               default:
                  sender.sendMessage(AltarSMP.error("Use start or end."));
            }

            return true;
         } else if (trial.equals("leggings")) {
            LeggingsTrial leggings = this.plugin.leggings();
            switch (action) {
               case "start":
                  if (sender instanceof Player) {
                     Player p = (Player)sender;
                     if (leggings.startEvent(p.getLocation())) {
                        sender.sendMessage(AltarSMP.info("Copper Leggings event started."));
                     } else {
                        sender.sendMessage(AltarSMP.error("The Copper Leggings event is already running. Use /" + label + " leggings end first."));
                     }
                  } else {
                     sender.sendMessage(AltarSMP.error("Run this as a player: the Copper Infused Heavy Core spawns where you stand."));
                  }
                  break;
               case "end":
                  if (!leggings.endEvent()) {
                     sender.sendMessage(AltarSMP.error("The Copper Leggings event isn't running."));
                  } else {
                     sender.sendMessage(AltarSMP.info("Copper Leggings event ended and the winner was announced."));
                  }
                  break;
               case "cancel":
                  if (!leggings.cancelEvent()) {
                     sender.sendMessage(AltarSMP.error("The Copper Leggings event isn't running."));
                  } else {
                     sender.sendMessage(AltarSMP.info("Copper Leggings event cancelled (no winner)."));
                  }
                  break;
               default:
                  sender.sendMessage(AltarSMP.error("Use start, end or cancel."));
            }

            return true;
         } else if (trial.equals("boots")) {
            BingoTrial bingo = this.plugin.bingo();
            switch (action) {
               case "start":
                  if (bingo.startEvent()) {
                     sender.sendMessage(AltarSMP.info("Copper Boots bingo started."));
                  } else {
                     sender.sendMessage(AltarSMP.error("The Copper Boots bingo is already running. Use /" + label + " boots end first."));
                  }
                  break;
               case "end":
                  if (!bingo.endEvent()) {
                     sender.sendMessage(AltarSMP.error("The Copper Boots bingo isn't running."));
                  } else {
                     sender.sendMessage(AltarSMP.info("Copper Boots bingo ended and the winner was announced."));
                  }
                  break;
               case "cancel":
                  if (!bingo.cancelEvent()) {
                     sender.sendMessage(AltarSMP.error("The Copper Boots bingo isn't running."));
                  } else {
                     sender.sendMessage(AltarSMP.info("Copper Boots bingo cancelled (no winner)."));
                  }
                  break;
               default:
                  sender.sendMessage(AltarSMP.error("Use start, end or cancel."));
            }

            return true;
         } else {
            switch (action) {
               case "start":
                  if (trials.startHelmet()) {
                     sender.sendMessage(AltarSMP.info("Copper Helmet trial started."));
                  } else {
                     sender.sendMessage(AltarSMP.error("The Copper Helmet trial is already running. Use /" + label + " helmet end first."));
                  }
                  break;
               case "end":
                  if (trials.endHelmet()) {
                     int var10001 = trials.helmetFound();
                     sender.sendMessage(AltarSMP.info("Copper Helmet trial ended (" + var10001 + "/" + trials.maxFragments() + " fragments were found)."));
                  } else {
                     sender.sendMessage(AltarSMP.error("The Copper Helmet trial isn't running."));
                  }
                  break;
               default:
                  sender.sendMessage(AltarSMP.error("Use start or end."));
            }

            return true;
         }
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission("altarsmp.coppertrial")) {
         return List.of();
      } else {
         String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
         List var10000;
         switch (args.length) {
            case 1 -> var10000 = CopperTrials.TRIALS;
            case 2 -> var10000 = !args[0].equalsIgnoreCase("boots") && !args[0].equalsIgnoreCase("leggings") ? List.of("start", "end") : List.of("start", "end", "cancel");
            default -> var10000 = List.of();
         }

         List<String> options = var10000;
         return options.stream().filter((o) -> o.startsWith(prefix)).toList();
      }
   }
}
