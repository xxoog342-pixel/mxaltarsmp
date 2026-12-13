package net.altarsmp.legendaries.util;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class TickRate {
   private static boolean failed;
   private static Constructor<?> ctor;
   private static Method getHandle;
   private static Method send;
   private static Field connectionField;

   private TickRate() {
   }

   public static void set(Plugin plugin, Player p, float rate) {
      if (!failed && p != null && p.isOnline()) {
         try {
            if (ctor == null) {
               Class<?> pc = Class.forName("net.minecraft.network.protocol.game.ClientboundTickingStatePacket");
               ctor = pc.getConstructor(Float.TYPE, Boolean.TYPE);
            }

            if (getHandle == null) {
               getHandle = p.getClass().getMethod("getHandle");
            }

            Object handle = getHandle.invoke(p);
            if (connectionField == null) {
               connectionField = handle.getClass().getField("connection");
            }

            Object conn = connectionField.get(handle);
            Object packet = ctor.newInstance(rate, false);
            if (send == null) {
               for(Method m : conn.getClass().getMethods()) {
                  if (m.getName().equals("send") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(packet)) {
                     send = m;
                     break;
                  }
               }
            }

            send.invoke(conn, packet);
         } catch (Throwable t) {
            failed = true;
            plugin.getLogger().warning("Could not change a player's client tick rate (" + String.valueOf(t) + "). Slow-motion effects are disabled.");
         }

      }
   }
}
