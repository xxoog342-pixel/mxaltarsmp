package net.altarsmp.legendaries.pedestal;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

public final class Pedestal {
   public final UUID id;
   public final String worldName;
   public final int x;
   public final int y;
   public final int z;
   public ItemStack result;
   public List<ItemStack> ingredients;
   public List<Boolean> consume;
   public String customRecipe;
   public String weaponId;
   public boolean used;
   public float itemScale;
   public double itemHeight;
   public double textHeight;
   public float rotX;
   public float rotY;
   public float rotZ;
   public float spinSpeed;
   final List<UUID> parts = new ArrayList();
   UUID itemDisplay;
   UUID textDisplay;
   float angle;
   float roll;

   public Pedestal(UUID id, String worldName, int x, int y, int z, ItemStack result, List<ItemStack> ingredients, boolean used, float itemScale, double itemHeight, double textHeight, float rotX, float rotY, float rotZ, float spinSpeed) {
      this.id = id;
      this.worldName = worldName;
      this.x = x;
      this.y = y;
      this.z = z;
      this.result = result;
      this.ingredients = ingredients;
      this.used = used;
      this.itemScale = itemScale;
      this.itemHeight = itemHeight;
      this.textHeight = textHeight;
      this.rotX = rotX;
      this.rotY = rotY;
      this.rotZ = rotZ;
      this.spinSpeed = spinSpeed;
   }

   public World world() {
      return Bukkit.getWorld(this.worldName);
   }

   public boolean inChunk(String world, int chunkX, int chunkZ) {
      return this.worldName.equals(world) && this.x >> 4 == chunkX && this.z >> 4 == chunkZ;
   }
}
