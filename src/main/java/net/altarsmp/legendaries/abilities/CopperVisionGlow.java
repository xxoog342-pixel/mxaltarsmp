package net.altarsmp.legendaries.abilities;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class CopperVisionGlow extends PacketListenerAbstract implements VisionGlow {
   private static final int FLAGS_INDEX = 0;
   private static final int GLOW_BIT = 64;
   private final Map<UUID, Map<UUID, Integer>> shown = new ConcurrentHashMap();

   public CopperVisionGlow() {
      super(PacketListenerPriority.HIGH);
   }

   public void show(Player viewer, Player target) {
      Map<UUID, Integer> m = (Map)this.shown.computeIfAbsent(viewer.getUniqueId(), (k) -> new ConcurrentHashMap());
      Integer old = (Integer)m.put(target.getUniqueId(), target.getEntityId());
      if (old == null || old != target.getEntityId()) {
         this.send(viewer, target);
      }

   }

   public void hide(Player viewer, Player target) {
      Map<UUID, Integer> m = (Map)this.shown.get(viewer.getUniqueId());
      if (m != null && m.remove(target.getUniqueId()) != null) {
         this.send(viewer, target);
      }
   }

   public void clear(Player viewer) {
      Map<UUID, Integer> m = (Map)this.shown.remove(viewer.getUniqueId());
      if (m != null && viewer.isOnline()) {
         for(UUID u : new ArrayList(m.keySet())) {
            Player t = Bukkit.getPlayer(u);
            if (t != null) {
               this.send(viewer, t);
            }
         }

      }
   }

   private void send(Player viewer, Player target) {
      try {
         int flags = 0;
         if (target.getFireTicks() > 0) {
            flags |= 1;
         }

         if (target.isSneaking()) {
            flags |= 2;
         }

         if (target.isSprinting()) {
            flags |= 8;
         }

         if (target.isSwimming()) {
            flags |= 16;
         }

         if (target.isInvisible()) {
            flags |= 32;
         }

         if (target.isGlowing()) {
            flags |= 64;
         }

         if (target.isGliding()) {
            flags |= 128;
         }

         List<EntityData<?>> data = new ArrayList();
         data.add(new EntityData(0, EntityDataTypes.BYTE, (byte)flags));
         PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, new WrapperPlayServerEntityMetadata(target.getEntityId(), data));
      } catch (Throwable var5) {
      }

   }

   public void onPacketSend(PacketSendEvent event) {
      if (event.getPacketType() == Server.ENTITY_METADATA && event.getUser() != null) {
         UUID viewer = event.getUser().getUUID();
         Map<UUID, Integer> m = viewer == null ? null : (Map)this.shown.get(viewer);
         if (m != null && !m.isEmpty()) {
            WrapperPlayServerEntityMetadata wrapper = new WrapperPlayServerEntityMetadata(event);
            if (m.containsValue(wrapper.getEntityId())) {
               List<EntityData<?>> list = new ArrayList(wrapper.getEntityMetadata());
               boolean changed = false;

               for(int i = 0; i < list.size(); ++i) {
                  EntityData<?> d = (EntityData)list.get(i);
                  if (d.getIndex() == 0) {
                     Object var10 = d.getValue();
                     if (var10 instanceof Byte) {
                        Byte b = (Byte)var10;
                        list.set(i, new EntityData(0, EntityDataTypes.BYTE, (byte)(b | 64)));
                        changed = true;
                     }
                  }
               }

               if (changed) {
                  wrapper.setEntityMetadata(list);
                  event.markForReEncode(true);
               }
            }
         }
      }
   }
}
