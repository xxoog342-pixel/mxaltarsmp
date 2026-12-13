package net.altarsmp.legendaries.abilities;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;

public final class StunPacketGuard extends PacketListenerAbstract {
   private final Stun stun;

   public StunPacketGuard(Stun stun) {
      super(PacketListenerPriority.HIGH);
      this.stun = stun;
   }

   public void onPacketReceive(PacketReceiveEvent event) {
   }
}
