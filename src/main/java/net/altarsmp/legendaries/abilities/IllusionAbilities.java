package net.altarsmp.legendaries.abilities;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.Weapon;
import net.altarsmp.legendaries.util.Bolt;
import net.altarsmp.legendaries.util.Fx;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class IllusionAbilities {
   private static final String ID = "illusion_wand";
   private final AltarSMP plugin;
   private final Map<UUID, State> active = new HashMap();
   private static final Set<String> ABILITY_MOBS = Set.of("WITHER", "GHAST", "RAVAGER", "WARDEN", "SPIDER", "CAVE_SPIDER", "ENDERMAN", "ELDER_GUARDIAN", "VILLAGER", "BLAZE");
   private static final Set<String> FLY_MOBS = Set.of("WITHER", "PARROT", "ALLAY", "VEX", "BAT", "BEE", "BLAZE");
   private static final Set<String> SMALL_MOBS = Set.of("PARROT", "ALLAY", "VEX", "BAT", "BEE", "SILVERFISH", "ENDERMITE", "CHICKEN", "FOX", "WOLF", "COD", "SALMON", "PIG");
   private final Set<UUID> webBlocks = new HashSet();

   public IllusionAbilities(AltarSMP plugin) {
      this.plugin = plugin;
   }

   private Weapon weapon() {
      return this.plugin.weapons().get("illusion_wand");
   }

   private boolean libs() {
      return Bukkit.getPluginManager().isPluginEnabled("LibsDisguises");
   }

   public boolean isDisguised(Player p) {
      return this.active.containsKey(p.getUniqueId());
   }

   public String chatName(Player p) {
      State s = (State)this.active.get(p.getUniqueId());
      return s != null && s.player ? s.fancy : null;
   }

   public void shutdown() {
      for(UUID id : new ArrayList(this.active.keySet())) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) {
            this.undisguise(p, false);
         }
      }

   }

   public void onKill(Player killer, LivingEntity victim) {
      Weapon w = this.weapon();
      ItemStack wand = killer.getInventory().getItemInMainHand();
      if (w != null) {
         boolean isPlayer = victim instanceof Player;
         String type;
         String fancy;
         if (isPlayer) {
            type = "PLAYER";
            fancy = ((Player)victim).getName();
         } else {
            type = victim.getType().name();
            if (w.settings.getStringList("blacklist").contains(type)) {
               killer.sendMessage(Text.parse("&4&l!! &r&c&oThe Wand of Illusion is incompatible with this mob, and the Mob wasn't captured."));
               Fx.dust(killer.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 16711680, 1.0F, 20, (double)0.5F);
               Fx.sound(killer, "block.conduit.deactivate", 1.0F, 0.5F);
               return;
            }

            fancy = Text.plain(victim.name());
         }

         PersistentDataContainer[] holder = new PersistentDataContainer[1];
         wand.editMeta((m) -> {
            holder[0] = m.getPersistentDataContainer();
            holder[0].set(this.plugin.capTypeKey(), PersistentDataType.STRING, type);
            holder[0].set(this.plugin.capNameKey(), PersistentDataType.STRING, fancy);
            holder[0].set(this.plugin.capPlayerKey(), PersistentDataType.BYTE, (byte)(isPlayer ? 1 : 0));
         });
         w.refresh(wand, Map.of("%kills%", "0"), storedLore(fancy));
         killer.getInventory().setItemInMainHand(wand);
         Fx.sound(killer, "block.respawn_anchor.set_spawn", 1.0F, 1.0F);
         Fx.sound(killer, "entity.illusioner.prepare_mirror", 1.0F, 1.0F);
         if (isPlayer) {
            killer.sendMessage(Text.parse("&4> You captured the player &c&n" + fancy + "&r&4."));
            killer.sendMessage(Text.parse("&2&l!! &r&a&oYou are now able to mimic the player's chat messages. &8(Excluding commands)"));
         } else {
            killer.sendMessage(Text.parse("&4> You captured a &c&n" + fancy + "&r&4."));
            if (ABILITY_MOBS.contains(type)) {
               killer.sendMessage(Text.parse("&2&l!! &r&a&oThe mob you captured has special abilities!"));
            }

            if (FLY_MOBS.contains(type)) {
               killer.sendMessage(Text.parse("&2&l!! &r&a&oThe mob you captured can fly!"));
            }

            if (SMALL_MOBS.contains(type)) {
               killer.sendMessage(Text.parse("&2&l!! &r&a&oThe mob you captured is small and can enter small areas!"));
            }
         }

      }
   }

   private static List<String> storedLore(String fancy) {
      return List.of("", "&5Stored: &d" + fancy);
   }

   public void onConsume(Player p, Weapon w) {
      UUID id = p.getUniqueId();
      if (this.active.containsKey(id)) {
         p.sendActionBar(Text.parse("&cYou are already disguised."));
      } else {
         ItemStack wand = p.getInventory().getItemInMainHand();
         PersistentDataContainer pdc = wand.getItemMeta().getPersistentDataContainer();
         String type = (String)pdc.get(this.plugin.capTypeKey(), PersistentDataType.STRING);
         if (type == null) {
            p.sendActionBar(Text.parse("&cNothing stored. Kill a mob or player with the wand first."));
         } else if (!this.libs()) {
            p.sendMessage(AltarSMP.error("Disguises need the LibsDisguises plugin installed."));
         } else {
            String fancy = (String)pdc.getOrDefault(this.plugin.capNameKey(), PersistentDataType.STRING, type);
            boolean player = (Byte)pdc.getOrDefault(this.plugin.capPlayerKey(), PersistentDataType.BYTE, (byte)0) == 1;
            State s = new State();
            s.type = type;
            s.fancy = fancy;
            s.player = player;
            AttributeInstance hp = p.getAttribute(Attribute.MAX_HEALTH);
            AttributeInstance sc = p.getAttribute(Attribute.SCALE);
            s.origHealth = hp == null ? (double)20.0F : hp.getBaseValue();
            s.origScale = sc == null ? (double)1.0F : sc.getBaseValue();
            s.origAllowFlight = p.getAllowFlight();
            s.origFlySpeed = p.getFlySpeed();
            this.active.put(id, s);
            String opts = " setHearSelfDisguise true setSelfDisguiseVisible false";
            String cmd = player ? "disguiseplayer " + p.getName() + " player " + fancy + opts : "disguiseplayer " + p.getName() + " " + type.toLowerCase(Locale.ROOT) + opts;
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            ConfigurationSection mobs = w.settings.getConfigurationSection("mobs");
            ConfigurationSection ms = null;
            if (mobs != null) {
               ms = player ? mobs.getConfigurationSection("DEFAULT") : mobs.getConfigurationSection(type);
               if (ms == null) {
                  ms = mobs.getConfigurationSection("DEFAULT");
               }
            }

            double health = ms == null ? (double)20.0F : ms.getDouble("health", (double)20.0F);
            double scale = ms == null ? (double)1.0F : ms.getDouble("scale", (double)1.0F);
            double fly = ms == null ? (double)0.0F : ms.getDouble("fly-speed", (double)0.0F);
            if (hp != null) {
               hp.setBaseValue(health);
            }

            if (sc != null) {
               sc.setBaseValue(scale);
            }

            if (p.getHealth() > health) {
               p.setHealth(health);
            }

            if (fly > (double)0.0F) {
               p.setAllowFlight(true);
               p.setFlySpeed((float)Math.min((double)1.0F, fly));
            }

            Fx.sound(p.getLocation(), "entity.illusioner.mirror_move", 1.0F, 1.0F);
            Fx.sphere(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), (double)1.5F, 150, Particle.SQUID_INK, (Object)null);
            p.showTitle(Title.title(Text.parse("&aDisguised as:"), Text.parse("&6" + fancy), Times.times(Duration.ofMillis(250L), Duration.ofMillis(1500L), Duration.ofMillis(500L))));
            this.plugin.cooldowns().start(p, "illusion_disguise", (Component)Text.parse("&5&l! &d&lDisguised &5&l!"), Color.PURPLE, w.ticks("disguise-seconds", (double)180.0F), () -> this.undisguise(p, true));
         }
      }
   }

   public void onSwing(Player p) {
      if (this.isDisguised(p)) {
         this.undisguise(p, true);
      }

   }

   public void undisguise(Player p, boolean feedback) {
      State s = (State)this.active.remove(p.getUniqueId());
      if (s != null) {
         this.plugin.cooldowns().cancel(p, "illusion_disguise", false);
         this.plugin.cooldowns().cancel(p, "illusion_ability", false);
         if (this.libs()) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "undisguiseplayer " + p.getName());
         }

         AttributeInstance hp = p.getAttribute(Attribute.MAX_HEALTH);
         AttributeInstance sc = p.getAttribute(Attribute.SCALE);
         if (hp != null) {
            hp.setBaseValue(s.origHealth);
         }

         if (sc != null) {
            sc.setBaseValue(s.origScale);
         }

         if (p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
            p.setFlying(false);
            p.setAllowFlight(s.origAllowFlight);
         }

         p.setFlySpeed(s.origFlySpeed);
         if (feedback) {
            Fx.sound(p.getLocation(), "entity.illusioner.mirror_move", 1.0F, 0.5F);
            Fx.sphere(p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), (double)1.5F, 150, Particle.SQUID_INK, (Object)null);
            p.showTitle(Title.title(Text.parse(" "), Text.parse("&aYou are now &cVISIBLE&a."), Times.times(Duration.ZERO, Duration.ofMillis(1500L), Duration.ofMillis(500L))));
            Weapon w = this.weapon();
            if (w != null) {
               p.setCooldown(w.material, 200);
            }
         }

      }
   }

   public void useAbility(Player p, Weapon w) {
      State s = (State)this.active.get(p.getUniqueId());
      if (s != null && !s.player) {
         ConfigurationSection mobs = w.settings.getConfigurationSection("mobs");
         ConfigurationSection ms = mobs == null ? null : mobs.getConfigurationSection(s.type);
         double cdSeconds = ms == null ? (double)0.0F : ms.getDouble("ability-cooldown", (double)0.0F);
         if (cdSeconds <= (double)0.0F) {
            if (this.plugin.cooldowns().ready(p, "illusion_noability")) {
               p.sendMessage(Text.parse("&cThis mob has no ability to cast."));
               this.plugin.cooldowns().start(p, "illusion_noability", (String)null, Color.YELLOW, 40);
            }

         } else if (!this.plugin.cooldowns().ready(p, "illusion_ability")) {
            Fx.sound(p, "entity.experience_orb.pickup", 0.6F, 0.5F);
         } else {
            boolean var10000;
            switch (s.type) {
               case "ENDERMAN":
                  var10000 = this.enderman(p);
                  break;
               case "VILLAGER":
                  var10000 = this.villager(p);
                  break;
               case "GHAST":
                  var10000 = this.ghast(p);
                  break;
               case "BLAZE":
                  var10000 = this.blaze(p);
                  break;
               case "WITHER":
                  var10000 = this.wither(p, w);
                  break;
               case "SPIDER":
               case "CAVE_SPIDER":
                  var10000 = this.spider(p, w);
                  break;
               case "WARDEN":
                  var10000 = this.warden(p, w);
                  break;
               case "ELDER_GUARDIAN":
                  var10000 = this.elder(p);
                  break;
               case "RAVAGER":
                  var10000 = this.ravager(p);
                  break;
               default:
                  var10000 = false;
            }

            boolean cast = var10000;
            if (cast) {
               this.plugin.cooldowns().start(p, "illusion_ability", "&d&l" + pretty(s.type), Color.PURPLE, (int)Math.round(cdSeconds * (double)20.0F));
            } else if (this.plugin.cooldowns().ready(p, "illusion_noability")) {
               p.sendMessage(Text.parse("&cThis mob has no ability to cast."));
               this.plugin.cooldowns().start(p, "illusion_noability", (String)null, Color.YELLOW, 40);
            }

         }
      }
   }

   private static String pretty(String type) {
      StringBuilder sb = new StringBuilder();

      for(String part : type.toLowerCase(Locale.ROOT).split("_")) {
         if (!part.isEmpty()) {
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
         }
      }

      return sb.toString().trim();
   }

   private boolean enderman(Player p) {
      Location eye = p.getEyeLocation();
      Location from = p.getLocation();
      RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), (double)25.0F, FluidCollisionMode.NEVER, true);
      Location dest;
      if (r != null && r.getHitBlock() != null) {
         BlockFace face = r.getHitBlockFace();
         dest = r.getHitPosition().toLocation(p.getWorld());
         if (face != null) {
            dest.add(face.getDirection().multiply(0.6));
         }

         if (face == BlockFace.DOWN) {
            dest.add((double)0.0F, -1.8, (double)0.0F);
         }
      } else {
         dest = eye.clone().add(eye.getDirection().multiply(25)).add((double)0.0F, -p.getEyeHeight(), (double)0.0F);
      }

      dest.setYaw(from.getYaw());
      dest.setPitch(from.getPitch());
      Fx.spawnParticle((World)from.getWorld(), Particle.PORTAL, from.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 60, 0.4, 0.8, 0.4, (double)0.5F);
      Fx.sound(from, "entity.enderman.teleport", 1.0F, 1.0F);
      p.teleport(dest);
      Fx.spawnParticle((World)dest.getWorld(), Particle.PORTAL, dest.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 60, 0.4, 0.8, 0.4, (double)0.5F);
      Fx.sound(dest, "entity.enderman.teleport", 1.0F, 1.0F);
      return true;
   }

   private boolean villager(Player p) {
      p.addPotionEffect(new PotionEffect(PotionEffectType.HERO_OF_THE_VILLAGE, 600, 0));
      p.sendMessage(Text.parse("&a&oYou gained Hero Of The Village for 30 seconds."));
      Fx.sound(p.getLocation(), "entity.player.levelup", 1.0F, 1.0F);
      Fx.spawnParticle((World)p.getWorld(), Particle.HAPPY_VILLAGER, p.getLocation().add((double)0.0F, (double)1.0F, (double)0.0F), 25, (double)0.5F, 0.8, (double)0.5F, (double)0.0F);
      return true;
   }

   private boolean ghast(Player p) {
      Fx.sound(p.getLocation(), "entity.ghast.warn", 3.0F, 1.2F);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline() && this.isDisguised(p)) {
            Fx.sound(p.getLocation(), "entity.ghast.shoot", 3.0F, 1.2F);
            p.launchProjectile(LargeFireball.class, p.getEyeLocation().getDirection());
         }
      }, 10L);
      return true;
   }

   private boolean blaze(Player p) {
      for(int i = 0; i < 3; ++i) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline() && this.isDisguised(p)) {
               Fx.sound(p.getLocation(), "entity.blaze.shoot", 1.5F, 1.0F);
               p.launchProjectile(SmallFireball.class, p.getEyeLocation().getDirection());
            }
         }, (long)i * 7L);
      }

      return true;
   }

   private boolean wither(Player p, Weapon w) {
      double dmg = w.d("wither-skull-damage", (double)20.0F);

      for(int i = 0; i < 3; ++i) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline() && this.isDisguised(p)) {
               Location eye = p.getEyeLocation();
               Vector dir = eye.getDirection().add(new Vector(Fx.RNG.nextGaussian() * 0.03, Fx.RNG.nextGaussian() * 0.03, Fx.RNG.nextGaussian() * 0.03)).normalize();
               Fx.sound(eye, "entity.wither.shoot", 2.0F, 1.0F);
               Location start = eye.clone().add(dir.clone().multiply((double)1.0F));
               ItemDisplay vis = Fx.itemDisplay(start, new ItemStack(Material.WITHER_SKELETON_SKULL), 0.8F);
               (new Bolt(p, start, dir.multiply((double)1.0F))).life(60).radius((double)0.5F).visual(vis).onTick((b) -> Fx.spawnParticle((World)b.loc.getWorld(), Particle.SMOKE, b.loc, 3, 0.1, 0.1, 0.1, 0.01)).onHit((b, t) -> {
                  t.damage(dmg, p);
                  t.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 1));
               }).onEnd((b) -> {
                  Fx.spawnParticle((World)b.loc.getWorld(), Particle.EXPLOSION, b.loc, 1);
                  Fx.sound(b.loc, "entity.generic.explode", 1.0F, 1.0F);
                  b.loc.getWorld().spawn(b.loc, AreaEffectCloud.class, (c) -> {
                     c.setRadius(1.5F);
                     c.setDuration(300);
                     c.setSource(p);
                     c.setParticle(Particle.SMOKE);
                     c.addCustomEffect(new PotionEffect(PotionEffectType.WITHER, 40, 1), true);
                  });
               }).launch(this.plugin);
            }
         }, (long)i * 4L);
      }

      return true;
   }

   private boolean spider(Player p, Weapon w) {
      int secs = (int)w.d("cobweb-seconds", (double)8.0F);
      double gravity = w.d("web-gravity", 0.04);
      double dmg = w.d("web-damage", (double)5.0F);
      Fx.sound(p.getLocation(), "entity.spider.death", 1.0F, 1.0F);

      for(int i = 0; i < 10; ++i) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline() && !p.isDead()) {
               Location look = p.getEyeLocation();
               look.setYaw(look.getYaw() + (float)((Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * (double)20.0F));
               look.setPitch(Math.max(-90.0F, Math.min(90.0F, look.getPitch() + (float)((Fx.RNG.nextDouble() * (double)2.0F - (double)1.0F) * (double)5.0F))));
               Vector dir = look.getDirection().normalize();
               double speed = ((double)10.0F + Fx.RNG.nextDouble() * (double)10.0F) / (double)20.0F;
               Location start = p.getLocation().add((double)0.0F, p.getEyeHeight() * 0.62, (double)0.0F);
               ItemDisplay vis = Fx.itemDisplay(start, new ItemStack(Material.COBWEB), 0.6F, ItemDisplayTransform.FIXED, Billboard.CENTER);
               (new Bolt(p, start, dir.multiply(speed))).gravity(gravity).life(15).maxRange((double)40.0F).radius((double)1.0F).visual(vis).onHit((b, t) -> Fx.pierce(t, dmg, p)).onEnd((b) -> {
                  Fx.spawnParticle((World)b.loc.getWorld(), Particle.EXPLOSION, b.loc, 1);
                  FallingBlock fb = b.loc.getWorld().spawnFallingBlock(b.loc, Material.COBWEB.createBlockData());
                  fb.setDropItem(false);
                  fb.setHurtEntities(false);
                  fb.setPersistent(false);
                  this.webBlocks.add(fb.getUniqueId());
               }).launch(this.plugin);
            }
         }, (long)i);
      }

      return true;
   }

   public void onWebLand(EntityChangeBlockEvent e) {
      if (this.webBlocks.remove(e.getEntity().getUniqueId())) {
         int secs = 0;
         Weapon w = this.plugin.weapons().get("illusion_wand");
         if (w != null) {
            secs = (int)w.d("cobweb-seconds", (double)8.0F);
         }

         if (secs > 0 && !e.isCancelled()) {
            Block block = e.getBlock();
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               if (block.getType() == Material.COBWEB) {
                  block.setType(Material.AIR);
               }

            }, (long)secs * 20L);
         }
      }
   }

   private boolean warden(Player p, Weapon w) {
      p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2, false, false, false));
      Fx.sound(p.getLocation(), "entity.warden.sonic_charge", 2.0F, 1.0F);
      double dmg = w.d("warden-boom-damage", (double)30.0F);
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline() && this.isDisguised(p)) {
            Location eye = p.getEyeLocation();
            Vector dir = eye.getDirection();
            Fx.sound(eye, "entity.warden.sonic_boom", 2.0F, 1.0F);

            for(double d = (double)1.0F; d <= (double)20.0F; ++d) {
               Fx.spawnParticle((World)p.getWorld(), Particle.SONIC_BOOM, eye.clone().add(dir.clone().multiply(d)), 1, (double)0.0F, (double)0.0F, (double)0.0F, (double)0.0F);
            }

            RayTraceResult r = p.getWorld().rayTraceEntities(eye, dir, (double)20.0F, (double)0.5F, (e) -> Fx.valid(p, e));
            if (r != null) {
               Entity var8 = r.getHitEntity();
               if (var8 instanceof LivingEntity) {
                  LivingEntity t = (LivingEntity)var8;
                  Fx.pierce(t, dmg, p);
                  t.setVelocity(dir.clone().multiply((double)1.5F).setY((double)0.5F));
               }
            }

         }
      }, 30L);
      return true;
   }

   private static Particle mobAppearance() {
      try {
         return Particle.valueOf("MOB_APPEARANCE");
      } catch (IllegalArgumentException var1) {
         return Particle.valueOf("ELDER_GUARDIAN");
      }
   }

   private boolean elder(Player p) {
      Fx.sound(p.getLocation(), "entity.elder_guardian.curse", 2.0F, 1.0F);
      Location eye = p.getEyeLocation();
      RayTraceResult r = p.getWorld().rayTraceEntities(eye, eye.getDirection(), (double)30.0F, 0.6, (e) -> Fx.valid(p, e));
      if (r != null) {
         Entity var5 = r.getHitEntity();
         if (var5 instanceof LivingEntity) {
            LivingEntity t = (LivingEntity)var5;
            t.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 200, 3));
            if (t instanceof Player) {
               Player tp = (Player)t;
               Fx.spawnParticle((Player)tp, mobAppearance(), tp.getLocation(), 1);
               Fx.sound(tp, "entity.elder_guardian.curse", 1.5F, 1.0F);
            }
         }
      }

      return true;
   }

   private boolean ravager(Player p) {
      Location c = p.getLocation();

      for(int i = 0; i < 3; ++i) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Fx.sound(c, "entity.ravager.roar", 2.0F, 1.5F), (long)i);
      }

      Fx.spawnParticle((World)c.getWorld(), Particle.CLOUD, c.clone().add((double)0.0F, (double)1.0F, (double)0.0F), 60, (double)2.0F, (double)0.5F, (double)2.0F, 0.1);

      for(Entity e : p.getWorld().getNearbyEntities(c, (double)5.0F, (double)5.0F, (double)5.0F)) {
         if (Fx.valid(p, e)) {
            Vector away = e.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (away.lengthSquared() < 1.0E-4) {
               away = new Vector(1, 0, 0);
            }

            e.setVelocity(away.normalize().multiply(1.2).setY(0.6));
         }
      }

      return true;
   }

   private static final class State {
      String type;
      String fancy;
      boolean player;
      double origHealth;
      double origScale;
      boolean origAllowFlight;
      float origFlySpeed;
   }
}
