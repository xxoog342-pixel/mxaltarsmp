package net.altarsmp.legendaries.abilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public final class KnightfallAbilities implements Listener {
   public static final String ID = "knightfall";
   private final AltarSMP plugin;
   private final NamespacedKey killsKey;
   private final NamespacedKey levelKey;
   private final Map<UUID, Cloak> cloaks = new HashMap();
   private final KnightfallMoves moves;
   private BukkitTask ticker;

   public KnightfallAbilities(AltarSMP plugin) {
      this.plugin = plugin;
      this.killsKey = new NamespacedKey(plugin, "knightfall_kills");
      this.levelKey = new NamespacedKey(plugin, "knightfall_level");
      this.moves = new KnightfallMoves(plugin);
   }

   public void start() {
      int[] n = new int[]{0};
      this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         int var10002 = n[0]++;
         this.tick(n[0] % 2 == 0);
      }, 10L, 10L);
   }

   public void shutdown() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      this.moves.shutdown();

      for(UUID id : new ArrayList(this.cloaks.keySet())) {
         this.endCloak(id, Bukkit.getPlayer(id), false);
      }

      this.cloaks.clear();
   }

   public void cleanup(Player p) {
      this.endCloak(p.getUniqueId(), p, false);
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("knightfall");
   }

   public int kills(ItemStack it) {
      return it != null && it.hasItemMeta() ? (Integer)it.getItemMeta().getPersistentDataContainer().getOrDefault(this.killsKey, PersistentDataType.INTEGER, 0) : 0;
   }

   public boolean setKills(Player p, int k) {
      ItemStack hand = p.getInventory().getItemInMainHand();
      if (!this.isKnightfall(hand)) {
         return false;
      } else {
         hand.editMeta((m) -> m.getPersistentDataContainer().set(this.killsKey, PersistentDataType.INTEGER, Math.max(0, k)));
         p.getInventory().setItemInMainHand(hand);
         return true;
      }
   }

   public int level(ItemStack it) {
      return it != null && it.hasItemMeta() ? (Integer)it.getItemMeta().getPersistentDataContainer().getOrDefault(this.levelKey, PersistentDataType.INTEGER, 1) : 1;
   }

   private boolean isKnightfall(ItemStack it) {
      Weapon w = this.plugin.weapons().fromItem(it);
      return w != null && w.id.equals("knightfall");
   }

   private int nextUpgradeKills(Weapon w, int level) {
      if (level <= 1) {
         return w.i("upgrade-1-kills", 4);
      } else {
         return level == 2 ? w.i("upgrade-2-kills", 10) : -1;
      }
   }

   private boolean canUpgrade(Weapon w, ItemStack it) {
      int need = this.nextUpgradeKills(w, this.level(it));
      return need >= 0 && this.kills(it) >= need;
   }

   public void onKill(Player killer, LivingEntity victim) {
      if (victim instanceof Player) {
         Weapon w = this.weapon();
         ItemStack hand = killer.getInventory().getItemInMainHand();
         if (w != null && this.isKnightfall(hand)) {
            int k = this.kills(hand) + 1;
            hand.editMeta((m) -> m.getPersistentDataContainer().set(this.killsKey, PersistentDataType.INTEGER, k));
            killer.getInventory().setItemInMainHand(hand);
            killer.sendMessage(Text.parse("&aYour weapon grows stronger..."));
            killer.sendMessage(Text.parse("&cKnightfall is now at &c" + k + " &ckill(s)."));
            Fx.sound(killer, "entity.experience_orb.pickup", 1.0F, 0.8F);
            if (this.canUpgrade(w, hand)) {
               killer.sendActionBar(Text.parse("&aPress &2[Offhand] &ato upgrade weapon."));
            }

         }
      }
   }

   public void onSwap(Player p, Weapon w) {
      ItemStack hand = p.getInventory().getItemInMainHand();
      if (this.isKnightfall(hand)) {
         if (!this.canUpgrade(w, hand)) {
            int lvl = this.level(hand);
            if (p.isSneaking()) {
               if (lvl >= 3) {
                  this.moves.throwHammer(p, w, hand);
               }
            } else if (lvl >= 2) {
               this.moves.hook(p, w);
            }

         } else {
            int next = Math.min(3, this.level(hand) + 1);
            hand.editMeta((m) -> {
               m.getPersistentDataContainer().set(this.levelKey, PersistentDataType.INTEGER, next);
               NamespacedKey model = NamespacedKey.fromString(w.str("level-" + next + "-item-model", "altarsmp:weapons/knightfall/lv" + next));
               if (model != null) {
                  m.setItemModel(model);
               }

            });
            p.getInventory().setItemInMainHand(hand);
            String ability = next == 2 ? w.str("upgrade-1-ability", "Bat Hook") : w.str("upgrade-2-ability", "Hammer Throw");
            p.sendActionBar(Text.parse("&6Weapon successfully upgraded."));
            p.sendMessage(Text.parse("&eYou can now use Knightfall's &6" + ability + "&6."));
            Fx.sound(p.getLocation(), "minecraft:entity.evoker.prepare_attack", 1.0F, 1.0F);
            this.upgradeParticles(p);
         }
      }
   }

   private void upgradeParticles(final Player p) {
      (new BukkitRunnable() {
         int t;

         public void run() {
            if (p.isOnline() && ++this.t <= 10) {
               Location base = p.getLocation();
               World world = base.getWorld();

               for(int i = 0; i < 8; ++i) {
                  Location l = base.clone().add((Fx.RNG.nextDouble() - (double)0.5F) * (double)2.0F, Fx.RNG.nextDouble() * 1.2, (Fx.RNG.nextDouble() - (double)0.5F) * (double)2.0F);
                  Fx.spawnParticle((World)world, Particle.WITCH, l, 0, (double)0.0F, 0.05, (double)0.0F, 0.1);
               }

               Fx.spawnParticle((World)world, Particle.WITCH, base.clone().add((double)0.0F, 0.3, (double)0.0F), 6, 0.7, 0.3, 0.7, 0.02);
            } else {
               this.cancel();
            }
         }
      }).runTaskTimer(this.plugin, 0L, 2L);
   }

   private void tick(boolean prompt) {
      Weapon w = this.weapon();
      if (w != null) {
         int speedAt = w.i("unlock-speed", 6);

         for(Player p : Bukkit.getOnlinePlayers()) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (this.isKnightfall(hand)) {
               if (this.kills(hand) >= speedAt) {
                  p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, 1, false, false, false));
               }

               if (prompt && !this.cloaks.containsKey(p.getUniqueId()) && this.canUpgrade(w, hand)) {
                  p.sendActionBar(Text.parse("&aPress &2[Offhand] &ato upgrade weapon."));
               }
            }
         }

      }
   }

   public void onHit(Player p, LivingEntity victim, Weapon w) {
      if (victim != p && !this.cloaks.containsKey(p.getUniqueId())) {
         if (!(Fx.RNG.nextDouble() >= w.d("cloak-chance", 0.1))) {
            this.startCloak(p, w);
         }
      }
   }

   private void startCloak(final Player p, Weapon w) {
      final UUID id = p.getUniqueId();
      final int duration = Math.max(1, w.ticks("cloak-duration-seconds", (double)3.0F));
      Cloak c = new Cloak();
      this.cloaks.put(id, c);

      for(Player other : Bukkit.getOnlinePlayers()) {
         if (!other.equals(p)) {
            other.hidePlayer(this.plugin, p);
            c.hiddenFrom.add(other.getUniqueId());
         }
      }

      this.shadowBurst(p.getLocation());
      Fx.sound(p.getLocation(), "entity.enderman.teleport", 1.0F, 0.8F);
      Fx.sound(p.getLocation(), "item.chorus_fruit.teleport", 1.0F, 0.6F);
      c.task = (new BukkitRunnable() {
         int age;

         public void run() {
            if (p.isOnline() && !p.isDead() && this.age < duration) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 5, 0, false, false, false));
               if (this.age % 10 == 0) {
                  p.sendActionBar(KnightfallAbilities.invisibleBar());
               }

               ++this.age;
            } else {
               KnightfallAbilities.this.endCloak(id, p.isOnline() ? p : null, p.isOnline() && !p.isDead());
            }
         }
      }).runTaskTimer(this.plugin, 0L, 1L);
   }

   public static Component invisibleBar() {
      return Text.parse("&c&l[ INVISIBLE ]");
   }

   private void shadowBurst(Location l) {
      World world = l.getWorld();
      if (world != null) {
         Fx.spawnParticle((World)world, Particle.SQUID_INK, l.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 40, 0.4, 0.7, 0.4, 0.05);
         Fx.spawnParticle((World)world, Particle.DUST, l.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 40, (double)0.5F, 0.8, (double)0.5F, (double)0.0F, new Particle.DustOptions(Color.fromRGB(657940), 2.2F));
      }
   }

   private void endCloak(UUID id, Player p, boolean effects) {
      Cloak c = (Cloak)this.cloaks.remove(id);
      if (c != null) {
         if (c.task != null) {
            c.task.cancel();
         }

         for(UUID vid : c.hiddenFrom) {
            Player viewer = Bukkit.getPlayer(vid);
            if (viewer != null && p != null) {
               viewer.showPlayer(this.plugin, p);
            }
         }

         if (p != null) {
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
            p.sendActionBar(Component.empty());
            if (effects) {
               this.shadowBurst(p.getLocation());
               Fx.sound(p.getLocation(), "entity.enderman.teleport", 1.0F, 1.2F);
            }

         }
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player joining = e.getPlayer();

      for(Map.Entry<UUID, Cloak> en : this.cloaks.entrySet()) {
         Player cloaked = Bukkit.getPlayer((UUID)en.getKey());
         if (cloaked != null && !cloaked.equals(joining)) {
            joining.hidePlayer(this.plugin, cloaked);
            ((Cloak)en.getValue()).hiddenFrom.add(joining.getUniqueId());
         }
      }

   }

   private boolean strip(Map<Enchantment, Integer> enchants, int kills, Weapon w) {
      boolean removed = false;
      if (kills < w.i("unlock-wind-burst", 2) && enchants.remove(Enchantment.WIND_BURST) != null) {
         removed = true;
      }

      if (kills < w.i("unlock-density-breach", 8)) {
         if (enchants.remove(Enchantment.DENSITY) != null) {
            removed = true;
         }

         if (enchants.remove(Enchantment.BREACH) != null) {
            removed = true;
         }
      }

      return removed;
   }

   @EventHandler
   public void onAnvil(PrepareAnvilEvent e) {
      ItemStack result = e.getResult();
      Weapon w = this.weapon();
      if (result != null && w != null && this.isKnightfall(result)) {
         Map<Enchantment, Integer> ench = new HashMap(result.getEnchantments());
         if (this.strip(ench, this.kills(result), w)) {
            e.setResult((ItemStack)null);
         }

      }
   }

   @EventHandler
   public void onEnchant(EnchantItemEvent e) {
      Weapon w = this.weapon();
      if (w != null && this.isKnightfall(e.getItem())) {
         this.strip(e.getEnchantsToAdd(), this.kills(e.getItem()), w);
      }
   }

   private static final class Cloak {
      BukkitTask task;
      final Set<UUID> hiddenFrom = new HashSet();
   }
}
