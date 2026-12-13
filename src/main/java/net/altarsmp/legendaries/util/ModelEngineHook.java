package net.altarsmp.legendaries.util;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.util.Arrays;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

public final class ModelEngineHook {
   public static final String BLUEPRINT_CONTAGION = "altarsmp_contagion_signal";
   public static final String BLUEPRINT_BEAM = "altarsmp_beam";
   public static final String BLUEPRINT_PALE_ROOTS = "altarsmp_pale_roots";

   private ModelEngineHook() {
   }

   public static boolean available() {
      Plugin p = Bukkit.getPluginManager().getPlugin("ModelEngine");
      return p != null && p.isEnabled();
   }

   public static void installBundledBlueprints(Plugin owner) {
      installBlueprint(owner, "altarsmp_contagion_signal");
      installBlueprint(owner, "altarsmp_beam");
      installBlueprint(owner, "altarsmp_pale_roots");
   }

   public static boolean hasBlueprint(String id) {
      if (!available()) {
         return false;
      } else {
         try {
            return staticCall("getBlueprint", id) != null;
         } catch (Throwable var2) {
            return false;
         }
      }
   }

   public static void installBlueprint(Plugin owner, String id) {
      installBlueprint(owner, id, false);
   }

   public static void installBlueprint(Plugin owner, String id, boolean refresh) {
      Plugin me = Bukkit.getPluginManager().getPlugin("ModelEngine");
      if (me != null) {
         File target = new File(me.getDataFolder(), "blueprints/" + id + ".bbmodel");
         boolean existed = target.exists();
         if (!existed || refresh) {
            try {
               InputStream in = owner.getResource(id + ".bbmodel");

               label79: {
                  label90: {
                     try {
                        if (in == null) {
                           break label90;
                        }

                        byte[] bundled = in.readAllBytes();
                        if (existed && Arrays.equals(bundled, Files.readAllBytes(target.toPath()))) {
                           break label79;
                        }

                        target.getParentFile().mkdirs();
                        Files.write(target.toPath(), bundled, new OpenOption[0]);
                        owner.getLogger().info((existed ? "Updated" : "Installed") + " ModelEngine blueprint " + id + ". Run /meg reload (or restart) once, and add ModelEngine's generated resource pack to your players' packs.");
                     } catch (Throwable var10) {
                        if (in != null) {
                           try {
                              in.close();
                           } catch (Throwable var9) {
                              var10.addSuppressed(var9);
                           }
                        }

                        throw var10;
                     }

                     if (in != null) {
                        in.close();
                     }

                     return;
                  }

                  if (in != null) {
                     in.close();
                  }

                  return;
               }

               if (in != null) {
                  in.close();
               }

            } catch (Exception e) {
               owner.getLogger().warning("Could not install blueprint " + id + ": " + e.getMessage());
            }
         }
      }
   }

   private static Class<?> api() throws ClassNotFoundException {
      return Class.forName("com.ticxo.modelengine.api.ModelEngineAPI");
   }

   private static Object call(Object target, String name, Object... args) throws Exception {
      for(Method m : target.getClass().getMethods()) {
         if (m.getName().equals(name) && m.getParameterCount() == args.length) {
            try {
               return m.invoke(target, args);
            } catch (IllegalArgumentException var8) {
            }
         }
      }

      String var10002 = target.getClass().getName();
      throw new NoSuchMethodException(var10002 + "#" + name);
   }

   private static Object staticCall(String name, Object... args) throws Exception {
      for(Method m : api().getMethods()) {
         if (m.getName().equals(name) && m.getParameterCount() == args.length) {
            try {
               return m.invoke((Object)null, args);
            } catch (IllegalArgumentException var7) {
            }
         }
      }

      throw new NoSuchMethodException("ModelEngineAPI#" + name);
   }

   public static boolean hasModel(Entity e) {
      try {
         return available() && staticCall("getModeledEntity", e) != null;
      } catch (Throwable var2) {
         return false;
      }
   }

   public static boolean apply(Entity e, String blueprint, String animation) {
      return apply(e, blueprint, animation, true);
   }

   public static boolean apply(Entity e, String blueprint, String animation, boolean damageTint) {
      if (!available()) {
         return false;
      } else {
         try {
            Object active = staticCall("createActiveModel", blueprint);
            if (active == null) {
               return false;
            } else {
               if (!damageTint) {
                  try {
                     call(active, "setCanHurt", false);
                  } catch (Throwable var8) {
                  }
               }

               Object modeled = staticCall("createModeledEntity", e);
               call(modeled, "addModel", active, true);

               try {
                  call(modeled, "setBaseEntityVisible", false);
               } catch (Throwable var7) {
               }

               play(e, animation);
               return true;
            }
         } catch (Throwable t) {
            Bukkit.getLogger().warning("[AltarSMP] ModelEngine model '" + blueprint + "' failed (" + String.valueOf(t) + "), using fallback.");
            return false;
         }
      }
   }

   public static void play(Entity e, String animation) {
      try {
         Object modeled = staticCall("getModeledEntity", e);
         if (modeled == null) {
            return;
         }

         Object models = call(modeled, "getModels");
         if (!(models instanceof Map)) {
            return;
         }

         Map<?, ?> map = (Map)models;

         for(Object active : map.values()) {
            Object handler = call(active, "getAnimationHandler");
            call(handler, "playAnimation", animation, (double)0.0F, (double)0.0F, (double)1.0F, true);
         }
      } catch (Throwable var8) {
      }

   }

   public static boolean scale(Entity e, double scale) {
      try {
         Object modeled = staticCall("getModeledEntity", e);
         if (modeled == null) {
            return false;
         } else {
            Object models = call(modeled, "getModels");
            if (!(models instanceof Map)) {
               return false;
            } else {
               Map<?, ?> map = (Map)models;
               boolean ok = false;

               for(Object active : map.values()) {
                  try {
                     call(active, "setScale", scale);
                     ok = true;
                  } catch (Throwable var11) {
                  }

                  try {
                     call(active, "setHitboxScale", scale);
                  } catch (Throwable var10) {
                  }
               }

               return ok;
            }
         }
      } catch (Throwable var12) {
         return false;
      }
   }

   private static Object findModel(Object modeled, String blueprint) throws Exception {
      Object models = call(modeled, "getModels");
      if (!(models instanceof Map<?, ?> map)) {
         return null;
      } else {
         Object direct = map.get(blueprint);
         if (direct != null) {
            return direct;
         } else {
            for(Object active : map.values()) {
               try {
                  Object bp = call(active, "getBlueprint");
                  Object name = bp == null ? null : call(bp, "getName");
                  if (blueprint.equals(String.valueOf(name))) {
                     return active;
                  }
               } catch (Throwable var9) {
               }
            }

            return null;
         }
      }
   }

   public static boolean scale(Entity e, String blueprint, double scale, boolean hitbox) {
      try {
         Object modeled = staticCall("getModeledEntity", e);
         if (modeled == null) {
            return false;
         } else {
            Object active = findModel(modeled, blueprint);
            if (active == null) {
               return false;
            } else {
               boolean ok = false;

               try {
                  call(active, "setScale", scale);
                  ok = true;
               } catch (Throwable var10) {
               }

               if (hitbox) {
                  try {
                     call(active, "setHitboxScale", scale);
                  } catch (Throwable var9) {
                  }
               }

               return ok;
            }
         }
      } catch (Throwable var11) {
         return false;
      }
   }

   public static void remove(Entity e) {
      try {
         Object modeled = staticCall("getModeledEntity", e);
         if (modeled != null) {
            call(modeled, "destroy");
         }
      } catch (Throwable var2) {
      }

   }
}
