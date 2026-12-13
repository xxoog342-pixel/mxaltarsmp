package net.altarsmp.legendaries.roles;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public class LangManager {
   private final AltarRolesModule plugin;
   private final MiniMessage mm = MiniMessage.miniMessage();
   private final Map<String, String> messages = new HashMap();
   private static final Map<String, String> DEFAULTS = new HashMap();

   public LangManager(AltarRolesModule plugin) {
      this.plugin = plugin;
      this.load();
   }

   public void load() {
      this.messages.clear();
      this.plugin.saveResource("lang.yml", false);
      FileConfiguration cfg = YamlConfiguration.loadConfiguration(new File(this.plugin.getDataFolder(), "lang.yml"));

      for(String key : DEFAULTS.keySet()) {
         String v = cfg.getString(key);
         this.messages.put(key, v != null ? v : (String)DEFAULTS.get(key));
      }

   }

   public Component get(String key) {
      String raw = (String)this.messages.getOrDefault(key, (String)DEFAULTS.getOrDefault(key, "<red>Missing lang key: " + key));
      return this.mm.deserialize(raw);
   }

   public Component get(String key, String placeholder, String value) {
      String raw = (String)this.messages.getOrDefault(key, (String)DEFAULTS.getOrDefault(key, "<red>Missing lang key: " + key));
      raw = raw.replace("{" + placeholder + "}", value);
      return this.mm.deserialize(raw);
   }

   private boolean isBlank(String key) {
      String v = (String)this.messages.getOrDefault(key, (String)DEFAULTS.getOrDefault(key, ""));
      return v == null || v.isBlank();
   }

   public void send(Player player, String key) {
      if (!this.isBlank(key)) {
         player.sendMessage(this.get(key));
      }

   }

   public void send(Player player, String key, String placeholder, String value) {
      if (!this.isBlank(key)) {
         player.sendMessage(this.get(key, placeholder, value));
      }

   }

   public void broadcast(String key) {
      if (!this.isBlank(key)) {
         Bukkit.broadcast(this.get(key));
      }

   }

   public void broadcast(String key, String placeholder, String value) {
      if (!this.isBlank(key)) {
         Bukkit.broadcast(this.get(key, placeholder, value));
      }

   }

   static {
      DEFAULTS.put("vampire.set", "<red>You feel the thirst for blood... You are now a vampire.");
      DEFAULTS.put("vampire.night_buff", "<red>You feel empowered by the night. You are now faster and stronger.");
      DEFAULTS.put("vampire.head_consume", "<red>You consumed a player head. Yum!");
      DEFAULTS.put("pale.set", "<gray>You feel stiff... The pale rot has infected you.");
      DEFAULTS.put("pale.rain_debuff", "<gray>You feel weakened by the rain...");
      DEFAULTS.put("pale.rotten_flesh", "<gold>The rotten flesh has fueled your body.");
      DEFAULTS.put("pale.rotten_aura", "<gray>You feel a rotten aura surround you...");
      DEFAULTS.put("conversion.to_vampire", "<red>You have been converted into a Vampire by {player}!");
      DEFAULTS.put("conversion.to_pale", "<red>You have been converted into a Pale Rot by {player}!");
      DEFAULTS.put("conversion.mutation", "<gray>A strange sensation overtakes you...");
      DEFAULTS.put("event.blood_moon_rise", "<dark_red>The blood moon is rising...");
      DEFAULTS.put("event.blood_moon_fade", "<dark_red>The blood moon fades...");
      DEFAULTS.put("event.eternal_night_start", "<dark_purple>Eternal night has begun... the sun will not rise again");
      DEFAULTS.put("event.eternal_night_end", "<gold>The eternal night has ended... dawn breaks once more");
      DEFAULTS.put("event.pale_rot_revealed", "<yellow>The Pale Rot team has been revealed!");
      DEFAULTS.put("event.vampire_revealed", "<red>The Vampire team has been revealed!");
      DEFAULTS.put("reveal.team_revealed", "<white>{team} has been revealed!");
      DEFAULTS.put("reveal.team_unrevealed", "<gray>{team} has been unrevealed.");
   }
}
