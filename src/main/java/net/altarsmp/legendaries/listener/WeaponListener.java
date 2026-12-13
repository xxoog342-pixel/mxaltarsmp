package net.altarsmp.legendaries.listener;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.RecipeBook;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Fx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class WeaponListener implements Listener {
   private final AltarSMP plugin;
   private final Map<UUID, Long> lastRightClick = new HashMap();

   public WeaponListener(AltarSMP plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onShoot(EntityShootBowEvent e) {
      LivingEntity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         Weapon w = this.plugin.weapons().fromItem(e.getBow());
         if (w != null) {
            if (!this.plugin.regions().blocked(p, w)) {
               switch (w.id) {
                  case "vulcan":
                     e.setCancelled(true);
                     this.plugin.vulcan().onShoot(p, w);
                     p.updateInventory();
                     break;
                  case "pale_cannon":
                  case "pale_cannon_crazy":
                     this.plugin.pale().onShoot(p, w, e);
                     break;
                  case "striker":
                     this.plugin.striker().onShoot(p, w, e);
               }

            }
         }
      }
   }

   @EventHandler
   public void onArrowHit(ProjectileHitEvent e) {
      this.plugin.vulcan().onArrowHit(e);
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteract(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Player p = e.getPlayer();
            if (this.plugin.shadow().isLeaping(p)) {
               Weapon sb = this.plugin.weapons().get("shadow_blade");
               if (sb != null) {
                  this.plugin.shadow().onRightClick(p, sb);
               }

               e.setCancelled(true);
            } else {
               Weapon w = this.plugin.weapons().fromItem(e.getItem());
               if (w != null) {
                  if (!this.plugin.regions().blocked(p, w)) {
                     switch (w.id) {
                        case "frost_scythe":
                        case "frost_scythe_throw":
                           if (!this.plugin.stun().isStunned((Entity)p)) {
                              this.plugin.frost().onUse(p, w);
                           }
                           break;
                        case "illusion_wand":
                           if (this.plugin.illusion().isDisguised(p)) {
                              this.lastRightClick.put(p.getUniqueId(), System.currentTimeMillis());
                              e.setCancelled(true);
                              this.plugin.illusion().useAbility(p, w);
                           } else {
                              Fx.sound(p.getLocation(), "entity.illusioner.prepare_mirror", 1.0F, 1.0F);
                           }
                           break;
                        case "shadow_blade":
                           if (this.plugin.shadow().onRightClick(p, w)) {
                              e.setCancelled(true);
                           }
                           break;
                        case "bone_blade_rmb":
                           if (!this.plugin.stun().isStunned((Entity)p)) {
                              this.plugin.bone().onRightClick(p, w);
                           }
                           break;
                        case "windweaver":
                           if (p.isSneaking()) {
                              e.setCancelled(true);
                              this.plugin.windweaver().onRightClick(p, w);
                           }
                     }

                  }
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onLeftClick(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            Weapon w = this.plugin.weapons().fromItem(e.getItem());
            if (w != null) {
               if (!this.plugin.regions().blocked(e.getPlayer(), w)) {
                  switch (w.id) {
                     case "nightpiercer" -> this.plugin.nightpiercer().onLeftClick(e.getPlayer(), w);
                     case "dragonrend" -> this.plugin.dragonrend().onLeftClick(e.getPlayer(), w);
                     case "hyperion" -> this.plugin.hyperion().onLeftClick(e.getPlayer(), w);
                  }

               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteractEntity(PlayerInteractEntityEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         Player p = e.getPlayer();
         if (this.plugin.shadow().isLeaping(p)) {
            Weapon sb = this.plugin.weapons().get("shadow_blade");
            if (sb != null) {
               this.plugin.shadow().onRightClick(p, sb);
            }

            e.setCancelled(true);
         } else {
            Weapon held = this.plugin.weapons().fromItem(p.getInventory().getItemInMainHand());
            if (held == null || !this.plugin.regions().blocked(p, held)) {
               if (held != null && held.id.equals("shadow_blade")) {
                  if (this.plugin.shadow().onRightClick(p, held)) {
                     e.setCancelled(true);
                  }

               } else if (held != null && held.id.equals("bone_blade_rmb")) {
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.bone().onRightClick(p, held);
                  }

               } else if (held != null && held.id.equals("windweaver")) {
                  if (p.isSneaking()) {
                     e.setCancelled(true);
                     this.plugin.windweaver().onRightClick(p, held);
                  }

               } else if (this.plugin.illusion().isDisguised(p)) {
                  Weapon w = this.plugin.weapons().fromItem(p.getInventory().getItemInMainHand());
                  if (w != null && w.id.equals("illusion_wand")) {
                     this.lastRightClick.put(p.getUniqueId(), System.currentTimeMillis());
                     e.setCancelled(true);
                     this.plugin.illusion().useAbility(p, w);
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onSwapMark(PlayerSwapHandItemsEvent e) {
      this.plugin.cooldowns().markSwitch(e.getPlayer());
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onSwap(PlayerSwapHandItemsEvent e) {
      Weapon w = this.plugin.weapons().fromItem(e.getOffHandItem());
      if (w != null) {
         Player p = e.getPlayer();
         if (!this.plugin.regions().blocked(p, w)) {
            switch (w.id) {
               case "bone_blade":
                  e.setCancelled(true);
                  this.plugin.bone().onSwap(p, w);
                  break;
               case "bloodlust":
                  e.setCancelled(true);
                  this.plugin.bloodlust().onSwap(p, w);
                  break;
               case "shadow_blade":
                  e.setCancelled(true);
                  this.plugin.shadow().onSwap(p, w);
                  break;
               case "nightpiercer":
                  e.setCancelled(true);
                  this.plugin.nightpiercer().onSwap(p, w);
                  break;
               case "hyperion":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.hyperion().onSwap(p, w);
                  }
                  break;
               case "pale_cannon":
               case "pale_cannon_crazy":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.pale().onSwap(p, w);
                  }
                  break;
               case "omen":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.omen().onSwap(p, w);
                  }
                  break;
               case "tidebreaker":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.tidebreaker().onSwap(p, w);
                  }
                  break;
               case "striker":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.striker().onSwap(p, w);
                  }
                  break;
               case "nuke_remote":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.nukeRemote().onSwap(p, w);
                  }
                  break;
               case "paladins_battle_axe":
                  e.setCancelled(true);
                  this.plugin.paladin().onSwap(p, w);
                  break;
               case "pure_blade":
                  e.setCancelled(true);
                  this.plugin.pureBlade().onSwap(p, w);
                  break;
               case "withered_bone_blade":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.witheredBone().onSwap(p, w);
                  }
                  break;
               case "cutlass":
                  e.setCancelled(true);
                  this.plugin.cutlass().onSwap(p, w);
                  break;
               case "earth_gauntlet":
                  e.setCancelled(true);
                  this.plugin.earthGauntlet().onSwap(p, w);
                  break;
               case "echo":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.echo().onSwap(p, w);
                  }
                  break;
               case "dragonrend":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.dragonrend().onSwap(p, w);
                  }
                  break;
               case "copper_pickaxe":
                  e.setCancelled(true);
                  this.plugin.copperPickaxe().onSwap(p, w);
                  break;
               case "eclipse_sword":
                  e.setCancelled(true);
                  this.plugin.eclipse().onSwap(p, w);
                  break;
               case "knightfall":
                  e.setCancelled(true);
                  if (!this.plugin.stun().isStunned((Entity)p)) {
                     this.plugin.knightfall().onSwap(p, w);
                  }
                  break;
               case "ancient_blade":
                  e.setCancelled(true);
                  this.plugin.ancientBlade().onSwap(p, w);
                  break;
               case "windweaver":
                  e.setCancelled(true);
                  this.plugin.windweaver().onSwap(p, w);
                  break;
               case "wither_symbiote":
                  e.setCancelled(true);
                  this.plugin.witherSymbiote().onSwap(p, w);
                  break;
               case "frost_scythe":
               case "frost_scythe_throw":
                  if (this.plugin.frost().swapMode(w)) {
                     e.setCancelled(true);
                     if (!this.plugin.stun().isStunned((Entity)p)) {
                        this.plugin.frost().onSwap(p, w);
                     }
                  }
            }

         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onAnyDamage(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         this.plugin.paladin().onDamaged(p, e);
         this.plugin.witherSymbiote().onDamaged(p, e);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST,
      ignoreCancelled = true
   )
   public void onParry(EntityDamageEvent e) {
      Entity var3 = e.getEntity();
      if (var3 instanceof Player p) {
         this.plugin.cutlass().onDamaged(p, e);
      }

   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onSwingAtDotVictim(PrePlayerAttackEntityEvent e) {
      Entity var3 = e.getAttacked();
      if (var3 instanceof LivingEntity victim) {
         if (!victim.isDead()) {
            if (victim.getNoDamageTicks() <= 0 && victim.getLastDamage() <= (double)0.0F) {
               return;
            }

            EntityDamageEvent last = victim.getLastDamageCause();
            if (last == null) {
               return;
            }

            switch (last.getCause()) {
               case WITHER:
               case POISON:
               case FIRE_TICK:
               case FIRE:
               case MAGIC:
               case CUSTOM:
                  victim.setNoDamageTicks(0);
                  victim.setLastDamage((double)0.0F);
               default:
                  return;
            }
         }
      }

   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onMelee(EntityDamageByEntityEvent e) {
      if (!Fx.internal()) {
         if (!this.plugin.copper().dealing()) {
            if (e.getCause() == DamageCause.ENTITY_ATTACK) {
               Entity var4 = e.getDamager();
               if (var4 instanceof Player) {
                  Player p = (Player)var4;
                  var4 = e.getEntity();
                  if (var4 instanceof LivingEntity) {
                     LivingEntity victim = (LivingEntity)var4;
                     Weapon w = this.plugin.weapons().held(p);
                     if (w == null) {
                        return;
                     }

                     switch (w.id) {
                        case "bloodlust":
                           this.plugin.bloodlust().onAttack(p, victim);
                           break;
                        case "frost_scythe":
                        case "frost_scythe_throw":
                           this.plugin.frost().onMelee(p, victim);
                           break;
                        case "shadow_blade":
                           this.plugin.shadow().onAttack(p, victim, w);
                           break;
                        case "knightfall":
                           this.plugin.knightfall().onHit(p, victim, w);
                           break;
                        case "ancient_blade":
                           this.plugin.ancientBlade().onMelee(p, victim);
                           break;
                        case "nightpiercer":
                           this.plugin.nightpiercer().onMelee(p, victim, w);
                           break;
                        case "cutlass":
                           this.plugin.cutlass().onMelee(p, victim, e);
                           break;
                        case "wither_symbiote":
                           this.plugin.witherSymbiote().onMelee(p, victim, e);
                           break;
                        case "pure_blade":
                           this.plugin.pureBlade().onMelee(p, victim, e);
                           break;
                        case "withered_bone_blade":
                           this.plugin.witheredBone().onAttack(p, victim, w);
                           break;
                        case "earth_gauntlet":
                           this.plugin.earthGauntlet().onMelee(p, victim, w);
                           break;
                        case "dragonrend":
                           this.plugin.dragonrend().onMelee(p, victim, w, e);
                           break;
                        case "paladins_battle_axe":
                           this.plugin.paladin().onMelee(p);
                           break;
                        case "hyperion":
                           this.plugin.hyperion().onMelee(p);
                           this.plugin.hyperion().onLeftClick(p, w);
                     }

                     return;
                  }
               }

            }
         }
      }
   }

   private void convertKill(Player killer, LivingEntity victim, String team) {
      if (victim instanceof Player vp) {
         if (this.plugin.roles() != null) {
            this.plugin.roles().convertOnLegendaryKill(killer, vp, team);
         }
      }

   }

   @EventHandler
   public void onDeath(EntityDeathEvent e) {
      Player killer = e.getEntity().getKiller();
      if (killer != null) {
         Weapon w = this.plugin.weapons().held(killer);
         if (w != null) {
            LivingEntity victim = e.getEntity();
            switch (w.id) {
               case "bloodlust":
                  this.plugin.bloodlust().onKill(killer, victim);
                  break;
               case "illusion_wand":
                  this.plugin.illusion().onKill(killer, victim);
                  break;
               case "knightfall":
                  this.plugin.knightfall().onKill(killer, victim);
                  break;
               case "ancient_blade":
                  this.plugin.ancientBlade().onKill(killer, victim);
                  break;
               case "withered_bone_blade":
                  this.plugin.witheredBone().onKill(killer, victim, w);
                  break;
               case "pale_cannon":
               case "pale_cannon_crazy":
                  this.convertKill(killer, victim, "pale");
                  break;
               case "hyperion":
                  this.convertKill(killer, victim, "human");
                  break;
               case "nightpiercer":
                  this.convertKill(killer, victim, "vampire");
                  break;
               case "bone_blade":
               case "bone_blade_rmb":
                  if (victim instanceof Player) {
                     this.plugin.bone().onKill(killer, victim);
                  }
            }

         }
      }
   }

   @EventHandler
   public void onMobDrops(EntityDeathEvent e) {
      RecipeBook.Drop d = this.plugin.recipes().drop(e.getEntity().getType().name());
      if (d != null && !(Fx.RNG.nextDouble() >= d.chance())) {
         ItemStack it = this.plugin.recipes().ingredient(d.item(), d.amount());
         if (it != null) {
            e.getDrops().add(it);
         }

      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onFallingLand(EntityChangeBlockEvent e) {
      if (e.getEntity() instanceof FallingBlock) {
         this.plugin.illusion().onWebLand(e);
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onConsume(PlayerItemConsumeEvent e) {
      Weapon w = this.plugin.weapons().fromItem(e.getItem());
      if (w != null) {
         if (!this.plugin.regions().blocked(e.getPlayer(), w)) {
            if (!w.id.equals("frost_scythe") && !w.id.equals("frost_scythe_throw")) {
               if (w.id.equals("illusion_wand")) {
                  e.setCancelled(true);
                  this.plugin.illusion().onConsume(e.getPlayer(), w);
               }
            } else {
               e.setCancelled(true);
               if (!this.plugin.stun().isStunned((Entity)e.getPlayer())) {
                  this.plugin.frost().onConsume(e.getPlayer(), w);
               }

            }
         } else {
            if (w.id.equals("frost_scythe") || w.id.equals("frost_scythe_throw") || w.id.equals("illusion_wand")) {
               e.setCancelled(true);
            }

         }
      }
   }

   @EventHandler
   public void onSwing(PlayerAnimationEvent e) {
      Player p = e.getPlayer();
      if (p.isSneaking() && this.plugin.illusion().isDisguised(p)) {
         Long rc = (Long)this.lastRightClick.get(p.getUniqueId());
         if (rc == null || System.currentTimeMillis() - rc >= 300L) {
            Weapon w = this.plugin.weapons().held(p);
            if (w != null && w.id.equals("illusion_wand")) {
               this.plugin.illusion().onSwing(p);
            }

         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onChat(AsyncChatEvent e) {
      String name = this.plugin.illusion().chatName(e.getPlayer());
      if (name != null) {
         e.setCancelled(true);
         Component msg = e.message();
         Bukkit.getScheduler().runTask(this.plugin, () -> Bukkit.broadcast(Component.text("<" + name + "> ").append(msg)));
      }
   }

   @EventHandler
   public void onJump(PlayerJumpEvent e) {
      this.plugin.bloodlust().onJump(e.getPlayer());
   }

   @EventHandler
   public void onHeld(PlayerItemHeldEvent e) {
      Player p = e.getPlayer();
      this.plugin.cooldowns().markSwitch(p);
      this.plugin.cutlass().cancelCuts(p);
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (p.isOnline() && this.plugin.weapons().modernize(p.getInventory().getItem(e.getNewSlot()))) {
            p.getInventory().setItem(e.getNewSlot(), p.getInventory().getItem(e.getNewSlot()));
         }

         this.plugin.bloodlust().refreshLore(p);
      });
   }

   @EventHandler
   public void onDropItem(PlayerDropItemEvent e) {
      if (this.plugin.cutlass().cutting(e.getPlayer())) {
         this.plugin.cutlass().cancelCuts(e.getPlayer());
      }

   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      this.plugin.bloodlust().onJoin(e.getPlayer());
      this.plugin.weapons().modernize(e.getPlayer());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      this.plugin.bloodlust().onQuitOrDeath(p);
      this.plugin.shadow().cleanup(p);
      this.plugin.nightpiercer().cleanup(p);
      this.plugin.hyperion().cleanup(p);
      this.plugin.tidebreaker().cleanup(p);
      this.plugin.omen().cleanup(p);
      this.plugin.striker().cleanup(p);
      this.plugin.paladin().cleanup(p);
      this.plugin.cutlass().cleanup(p);
      this.plugin.pureBlade().cleanup(p);
      this.plugin.witheredBone().cleanup(p);
      this.plugin.earthGauntlet().cleanup(p);
      this.plugin.eclipse().cleanup(p);
      this.plugin.knightfall().cleanup(p);
      this.plugin.windweaver().cleanup(p);
      this.plugin.witherSymbiote().cleanup(p);
      this.plugin.illusion().undisguise(p, false);
      this.plugin.dragonrend().cleanup(p);
      this.plugin.cooldowns().clear(p);
      this.lastRightClick.remove(p.getUniqueId());
   }

   @EventHandler
   public void onPlayerDeath(PlayerDeathEvent e) {
      Player p = e.getEntity();
      this.plugin.bloodlust().onQuitOrDeath(p);
      this.plugin.shadow().cleanup(p);
      this.plugin.nightpiercer().cleanup(p);
      this.plugin.hyperion().cleanup(p);
      this.plugin.paladin().cleanup(p);
      this.plugin.cutlass().cleanup(p);
      this.plugin.pureBlade().cleanup(p);
      this.plugin.earthGauntlet().cleanup(p);
      this.plugin.eclipse().cleanup(p);
      this.plugin.knightfall().cleanup(p);
      this.plugin.windweaver().cleanup(p);
      this.plugin.witherSymbiote().cleanup(p);
      this.plugin.illusion().undisguise(p, false);
      this.plugin.dragonrend().cleanup(p);
   }
}
