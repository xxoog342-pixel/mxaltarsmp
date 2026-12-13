package net.altarsmp.legendaries.roles.listeners;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.altarsmp.legendaries.roles.AltarRolesModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class RoleNameChatListener implements Listener {
   private final AltarRolesModule plugin;

   public RoleNameChatListener(AltarRolesModule plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onModernChat(AsyncChatEvent event) {
      if (this.plugin.getTeamManager() != null) {
         Player player = event.getPlayer();
         NamedTextColor color = this.plugin.getTeamManager().getNameColor(player);
         if (color != null) {
            ChatRenderer previous = event.renderer();
            String name = player.getName();
            event.renderer((source, displayName, message, viewer) -> {
               Component rendered = previous.render(source, displayName, message, viewer);
               return rendered.replaceText((TextReplacementConfig)TextReplacementConfig.builder().matchLiteral(name).once().replacement((match, builder) -> builder.color(color)).build());
            });
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onChat(AsyncPlayerChatEvent event) {
      if (this.plugin.getTeamManager() != null) {
         Player player = event.getPlayer();
         NamedTextColor color = this.plugin.getTeamManager().getNameColor(player);
         if (color != null) {
            ChatColor cc;
            try {
               cc = ChatColor.valueOf(color.toString().toUpperCase());
            } catch (IllegalArgumentException var13) {
               return;
            }

            String code = cc.toString();
            String format = event.getFormat();
            String name = player.getName();
            int idx = format.indexOf(name);
            if (idx >= 0) {
               if (idx < 2 || !format.startsWith(code, idx - 2)) {
                  String activeColor = "";
                  StringBuilder activeFormats = new StringBuilder();

                  for(int i = 0; i < idx - 1; ++i) {
                     if (format.charAt(i) == 167) {
                        char c = Character.toLowerCase(format.charAt(i + 1));
                        if (c == 'x' && i + 13 < idx) {
                           activeColor = format.substring(i, i + 14);
                           activeFormats.setLength(0);
                           i += 13;
                        } else if (c == 'r') {
                           activeColor = "";
                           activeFormats.setLength(0);
                           ++i;
                        } else if ("0123456789abcdef".indexOf(c) >= 0) {
                           activeColor = "§" + c;
                           activeFormats.setLength(0);
                           ++i;
                        } else if ("klmno".indexOf(c) >= 0) {
                           activeFormats.append('§').append(c);
                           ++i;
                        }
                     }
                  }

                  String replacement = code + name + "§r" + activeColor + String.valueOf(activeFormats);
                  String var10001 = format.substring(0, idx);
                  event.setFormat(var10001 + replacement + format.substring(idx + name.length()));
               }
            }
         }
      }
   }
}
