package com.example.compasscd;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XaeroIntegration {
   private static final Logger LOGGER = LoggerFactory.getLogger("compass-cooldown");
   private static Boolean available = null;

   public static boolean isAvailable() {
      if (available == null) {
         available = FabricLoader.getInstance().isModLoaded("xaerobetterpvp") || FabricLoader.getInstance().isModLoaded("xaerominimap");
         if (available) {
            LOGGER.info("[compass-cooldown] Xaero's detected!");
         }
      }

      return available;
   }

   private static Object getWorldManager(Object session) throws Exception {
      try {
         Method gwm = session.getClass().getMethod("getWaypointsManager");
         Object wpMgr = gwm.invoke(session);
         if (wpMgr != null) {
            Method gwm2 = wpMgr.getClass().getMethod("getWorldManager");
            Object wm = gwm2.invoke(wpMgr);
            if (wm != null) {
               return wm;
            }
         }
      } catch (NoSuchMethodException var14) {
      }

      try {
         Method gwm = session.getClass().getMethod("getWorldManager");
         return gwm.invoke(session);
      } catch (NoSuchMethodException var16) {
         for (Class<?> clazz = session.getClass(); clazz != null; clazz = clazz.getSuperclass()) {
            try {
               Method m = clazz.getDeclaredMethod("getWorldManager");
               m.setAccessible(true);
               Object wm = m.invoke(session);
               if (wm != null) {
                  return wm;
               }
            } catch (NoSuchMethodException var13) {
            }

            try {
               Field f = clazz.getDeclaredField("worldManager");
               f.setAccessible(true);
               Object wm = f.get(session);
               if (wm != null) {
                  return wm;
               }
            } catch (NoSuchFieldException var12) {
            }
         }

         try {
            Class<?> builtInClass = Class.forName("xaero.hud.minimap.BuiltInHudModules");
            Field minimapField = builtInClass.getField("MINIMAP");
            Object minimap = minimapField.get(null);
            Method getCurrentSession = minimap.getClass().getMethod("getCurrentSession");
            Object minimapSession = getCurrentSession.invoke(minimap);
            if (minimapSession != null) {
               for (Class<?> msClass = minimapSession.getClass(); msClass != null; msClass = msClass.getSuperclass()) {
                  try {
                     Method m = msClass.getDeclaredMethod("getWorldManager");
                     m.setAccessible(true);
                     Object wm = m.invoke(minimapSession);
                     if (wm != null) {
                        return wm;
                     }
                  } catch (NoSuchMethodException var11) {
                  }

                  try {
                     Field f = msClass.getDeclaredField("worldManager");
                     f.setAccessible(true);
                     Object wm = f.get(minimapSession);
                     if (wm != null) {
                        return wm;
                     }
                  } catch (NoSuchFieldException var10) {
                  }
               }
            }
         } catch (Exception var15) {
         }

         return null;
      }
   }

   private static Object getWaypointSet() throws Exception {
      Minecraft client = Minecraft.getInstance();
      if (client.player != null && client.level != null) {
         Class<?> hudSessionClass = Class.forName("xaero.hud.HudSession");
         Method getCurrentSession = hudSessionClass.getMethod("getCurrentSession");
         Object session = getCurrentSession.invoke(null);
         if (session == null) {
            LOGGER.warn("[compass-cooldown] session is null");
            return null;
         } else {
            LOGGER.info("[compass-cooldown] session class: {}", session.getClass().getName());
            Object worldManager = getWorldManager(session);
            if (worldManager == null) {
               LOGGER.warn("[compass-cooldown] worldManager is null for {}", session.getClass().getName());
               return null;
            } else {
               LOGGER.info("[compass-cooldown] worldManager class: {}", worldManager.getClass().getName());
               Object autoWorld = null;

               try {
                  Method getAutoWorld = worldManager.getClass().getMethod("getAutoWorld");
                  autoWorld = getAutoWorld.invoke(worldManager);
               } catch (NoSuchMethodException var11) {
                  for (Method m : worldManager.getClass().getMethods()) {
                     if (m.getName().contains("Auto") && m.getName().contains("orld") && m.getParameterCount() == 0) {
                        autoWorld = m.invoke(worldManager);
                        if (autoWorld != null) {
                           break;
                        }
                     }
                  }
               }

               if (autoWorld == null) {
                  LOGGER.warn("[compass-cooldown] autoWorld is null");
                  return null;
               } else {
                  Method getCurrentWaypointSet = autoWorld.getClass().getMethod("getCurrentWaypointSet");
                  Object currentSet = getCurrentWaypointSet.invoke(autoWorld);
                  if (currentSet == null) {
                     LOGGER.warn("[compass-cooldown] currentSet is null");
                     return null;
                  } else {
                     LOGGER.info("[compass-cooldown] Got waypoint set: {}", currentSet.getClass().getName());
                     return currentSet;
                  }
               }
            }
         }
      } else {
         return null;
      }
   }

   public static void addWaypoint(int x, int y, int z, String name) {
      if (isAvailable()) {
         try {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null) {
               return;
            }

            if (y == 0) {
               y = (int)client.player.getY();
            }

            Object currentSet = getWaypointSet();
            if (currentSet == null) {
               return;
            }

            String initials = name.length() >= 2 ? name.substring(0, 2) : name;
            Class<?> colorClass = Class.forName("xaero.hud.minimap.waypoint.WaypointColor");
            Object color = colorClass.getMethod("fromIndex", int.class).invoke(null, 11);
            Class<?> purposeClass = Class.forName("xaero.hud.minimap.waypoint.WaypointPurpose");
            Object purpose = purposeClass.getField("NORMAL").get(null);
            Class<?> waypointClass = Class.forName("xaero.common.minimap.waypoints.Waypoint");
            Constructor<?> ctor = waypointClass.getConstructor(
               int.class, int.class, int.class, String.class, String.class, colorClass, purposeClass, boolean.class, boolean.class
            );
            Object waypoint = ctor.newInstance(x, y, z, name, initials, color, purpose, false, true);
            Method addMethod = currentSet.getClass().getMethod("add", waypointClass);
            addMethod.invoke(currentSet, waypoint);
            LOGGER.info("[compass-cooldown] Waypoint '{}' added at ({}, {}, {})", new Object[]{name, x, y, z});
         } catch (Exception var15) {
            LOGGER.error("[compass-cooldown] Failed to add waypoint", var15);
         }
      }
   }

   public static void removeWaypointsByName(String name) {
      if (isAvailable()) {
         try {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null) {
               return;
            }

            Object currentSet = getWaypointSet();
            if (currentSet == null) {
               return;
            }

            Class<?> waypointClass = Class.forName("xaero.common.minimap.waypoints.Waypoint");
            Method getNameMethod = waypointClass.getMethod("getName");
            Method size = currentSet.getClass().getMethod("size");
            Method get = currentSet.getClass().getMethod("get", int.class);
            int sz = (Integer)size.invoke(currentSet);

            for (int i = sz - 1; i >= 0; i--) {
               Object wp = get.invoke(currentSet, i);
               String wpName = (String)getNameMethod.invoke(wp);
               if (name.equals(wpName)) {
                  for (Method m : currentSet.getClass().getMethods()) {
                     if (m.getName().equals("remove") && m.getParameterCount() == 1) {
                        m.invoke(currentSet, wp);
                        LOGGER.info("[compass-cooldown] Removed old waypoint '{}'", name);
                        break;
                     }
                  }
               }
            }
         } catch (Exception var15) {
            LOGGER.error("[compass-cooldown] Failed to remove waypoints", var15);
         }
      }
   }
}
