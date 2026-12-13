package net.altarsmp.legendaries.session;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.altarsmp.legendaries.AltarSMP;
import net.altarsmp.legendaries.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

public final class CraftingSession implements Listener {
   private static final Set<Long> ANNOUNCE = Set.of(3600L, 1800L, 900L, 600L, 300L, 120L, 60L, 30L, 10L, 5L, 4L, 3L, 2L, 1L);
   private final AltarSMP plugin;
   private final File file;
   private long opensAt;
   private boolean running;
   private BukkitTask task;
   private long lastAnnounced = -1L;
   private static final Pattern PART = Pattern.compile("(\\d+)\\s*([hms]?)");
   private long countdownTotal = 1L;

   public CraftingSession(AltarSMP plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "sessions.yml");
   }

   public static long parse(String s) {
      if (s == null) {
         return -1L;
      } else {
         String in = s.trim().toLowerCase(Locale.ROOT);
         if (!in.equals("now") && !in.equals("0")) {
            Matcher m = PART.matcher(in);
            long total = 0L;
            int end = 0;

            boolean any;
            for(any = false; m.find(); any = true) {
               if (m.start() != end) {
                  return -1L;
               }

               end = m.end();
               long n = Long.parseLong(m.group(1));
               long var10001;
               switch (m.group(2)) {
                  case "h" -> var10001 = n * 3600L;
                  case "s" -> var10001 = n;
                  default -> var10001 = n * 60L;
               }

               total += var10001;
            }

            return any && end == in.length() ? total : -1L;
         } else {
            return 0L;
         }
      }
   }

   public static String format(long seconds) {
      seconds = Math.max(0L, seconds);
      long h = seconds / 3600L;
      long m = seconds % 3600L / 60L;
      long s = seconds % 60L;
      return h > 0L ? String.format(Locale.US, "%d:%02d:%02d", h, m, s) : String.format(Locale.US, "%d:%02d", m, s);
   }

   private static String words(long seconds) {
      if (seconds >= 3600L && seconds % 3600L == 0L) {
         return seconds / 3600L + (seconds == 3600L ? " hour" : " hours");
      } else if (seconds >= 60L && seconds % 60L == 0L) {
         return seconds / 60L + (seconds == 60L ? " minute" : " minutes");
      } else {
         return seconds >= 60L ? format(seconds) : seconds + (seconds == 1L ? " second" : " seconds");
      }
   }

   public void schedule(long startsInSeconds) {
      long now = System.currentTimeMillis();
      this.opensAt = now + startsInSeconds * 1000L;
      this.running = false;
      this.lastAnnounced = -1L;
      this.plugin.manager().setOpen(false);
      this.save();
      if (startsInSeconds > 0L) {
         this.say(craftableIn(startsInSeconds));
         this.everyone(Sound.BLOCK_NOTE_BLOCK_PLING, 1.2F);
         this.lastAnnounced = startsInSeconds;
      }

      this.start();
   }

   public boolean cancel() {
      boolean had = this.opensAt != 0L;
      this.opensAt = 0L;
      this.running = false;
      this.stop();
      this.save();
      this.plugin.manager().setOpen(false);
      return had;
   }

   public String status() {
      long now = System.currentTimeMillis();
      if (this.opensAt == 0L) {
         return "&7No crafting session. Altars are " + (this.plugin.manager().isOpen() ? "&aopen" : "&cclosed") + "&7.";
      } else if (now < this.opensAt) {
         long var10000 = this.opensAt - now;
         return "&eCrafting opens in &f" + format(var10000 / 1000L) + "&e.";
      } else {
         return "&aCrafting is open.";
      }
   }

   private void start() {
      if (this.task == null) {
         this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 0L, 20L);
      }

      this.tick();
   }

   private void stop() {
      if (this.task != null) {
         this.task.cancel();
      }

      this.task = null;
   }

   private static String craftableIn(long seconds) {
      return "&f&lLegendaries will become craftable in &e&l" + words(seconds) + "&f&l.";
   }

   private void tick() {
      if (this.opensAt == 0L) {
         this.stop();
      } else {
         long now = System.currentTimeMillis();
         if (now < this.opensAt) {
            long left = (this.opensAt - now + 999L) / 1000L;
            if (ANNOUNCE.contains(left) && left != this.lastAnnounced) {
               this.lastAnnounced = left;
               if (left > 5L) {
                  this.say(craftableIn(left));
                  this.everyone(Sound.BLOCK_NOTE_BLOCK_BIT, 0.8F);
               }
            }

         } else {
            this.opensAt = 0L;
            this.running = false;
            this.lastAnnounced = -1L;
            this.plugin.manager().setOpen(true);
            this.save();
            this.stop();
            this.say("&f&lLegendaries are now craftable!");
            this.everyone(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F);
         }
      }
   }

   private void say(String legacy) {
      Component c = Text.parse(legacy);

      for(Player p : Bukkit.getOnlinePlayers()) {
         p.sendMessage(c);
      }

      Bukkit.getConsoleSender().sendMessage(Text.parse(legacy.trim()));
   }

   private void everyone(Sound s, float pitch) {
      for(Player p : Bukkit.getOnlinePlayers()) {
         p.playSound(p.getLocation(), s, SoundCategory.MASTER, 1.0F, pitch);
      }

   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      y.set("crafting.opens-at", this.opensAt);
      y.set("crafting.countdown", this.countdownTotal);

      try {
         y.save(this.file);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("Could not save sessions.yml: " + ex.getMessage());
      }

   }

   public void load() {
      if (this.file.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);
         this.opensAt = y.getLong("crafting.opens-at", 0L);
         this.countdownTotal = y.getLong("crafting.countdown", 1L);
         if (this.opensAt != 0L) {
            this.running = false;
            this.start();
            this.plugin.getLogger().info("Resumed crafting session: " + Text.plain(this.status()));
         }
      }
   }

   public void shutdown() {
      this.save();
      this.stop();
   }

   void setCountdown(long seconds) {
      this.countdownTotal = Math.max(1L, seconds);
   }

   public void scheduleFromCommand(long startsIn) {
      this.setCountdown(startsIn);
      this.schedule(startsIn);
   }
}
