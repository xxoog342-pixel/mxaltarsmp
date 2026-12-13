package net.altarsmp.legendaries.command;

import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.plugin.java.JavaPlugin;

public final class AltarAlias implements TabExecutor {
   private static final String[] SUBS = new String[]{"menu", "reload", "give", "cooldown", "setkills", "pedestal", "ingredient", "infection", "contagion", "windfab", "config", "session"};
   private final TabExecutor delegate;
   private final String sub;

   private AltarAlias(TabExecutor var1, String var2) {
      this.delegate = var1;
      this.sub = var2;
   }

   private String[] withSub(String[] var1) {
      String[] var2 = new String[var1.length + 1];
      var2[0] = this.sub;
      System.arraycopy(var1, 0, var2, 1, var1.length);
      return var2;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      return this.delegate.onCommand(var1, var2, var3, this.withSub(var4));
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      List var5 = this.delegate.onTabComplete(var1, var2, var3, this.withSub(var4));
      return var5 == null ? Collections.emptyList() : var5;
   }

   public static void register(TabExecutor var0, JavaPlugin var1) {
      for(String var5 : SUBS) {
         PluginCommand var6 = var1.getCommand("altar" + var5);
         if (var6 != null) {
            AltarAlias var7 = new AltarAlias(var0, var5);
            var6.setExecutor(var7);
            var6.setTabCompleter(var7);
         }
      }

   }
}
