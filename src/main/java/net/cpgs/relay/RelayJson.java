package net.cpgs.relay;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class RelayJson {
   private static final Pattern OBJECT_PATTERN = Pattern.compile("\\{[^{}]*\\}");
   private static final String PORTAL_COLOR_PREFIX = "__cpgs_portal_v1_";
   private static final String PORTAL_SHOT_PREFIX = "__cpgs_pshot_v1_";
   private static final String TOGGLES_PREFIX = "__cpgs_ptogg_v1_";
   private static final String SLIDERS_PREFIX = "__cpgs_pslid_v1_";
   private static final String PORTAL_SKIN_PREFIX = "__cpgs_pskin_v1_";

   private RelayJson() {
   }

   static String skinMessage(UUID var0, String var1, int var2) {
      return skinMessage(var0, var1, var2, var2, var2, 0);
   }

   static String skinMessage(UUID var0, String var1, int var2, int var3, int var4, int var5) {
      StringBuilder var6 = new StringBuilder(220);
      var6.append('{');
      appendString(var6, "type", "skin").append(',');
      appendString(var6, "uuid", var0.toString()).append(',');
      appendString(var6, "skinId", var1).append(',');
      appendString(var6, "tint", tintHex(var2)).append(',');
      appendString(var6, "tintStart", tintHex(var3)).append(',');
      appendString(var6, "tintEnd", tintHex(var4)).append(',');
      appendNumber(var6, "tintCycleMs", Math.max(0, var5));
      var6.append('}');
      return var6.toString();
   }

   static String portalColorsMessage(UUID var0, UUID var1, boolean var2, int var3, int var4) {
      String var5 = "__cpgs_portal_v1_"
         + compactUuid(var0)
         + "_"
         + compactUuid(var1)
         + "_"
         + (var2 ? "1" : "0")
         + "_"
         + compactHex(var3)
         + "_"
         + compactHex(var4);
      UUID var6 = UUID.nameUUIDFromBytes(("cpgs:portal-colors:" + var0 + ":" + var1).getBytes(StandardCharsets.UTF_8));
      return skinMessage(var6, var5, var3);
   }

   static String portalShotMessage(UUID var0, UUID var1, String var2, double var3, double var5, double var7) {
      String var9 = "__cpgs_pshot_v1_"
         + compactUuid(var0)
         + "_"
         + compactUuid(var1)
         + "_"
         + var2
         + "_"
         + encodeCoord(var3)
         + "_"
         + encodeCoord(var5)
         + "_"
         + encodeCoord(var7);
      UUID var10 = UUID.nameUUIDFromBytes(("cpgs:portal-shot:" + var0 + ":" + var1).getBytes(StandardCharsets.UTF_8));
      return skinMessage(var10, var9, 0);
   }

   static String portalSkinMessage(UUID var0, UUID var1, String var2, String var3) {
      String var4 = "__cpgs_pskin_v1_" + compactUuid(var0) + "_" + compactUuid(var1) + "_" + var2 + "_" + (var3 == null ? "" : var3.trim());
      UUID var5 = UUID.nameUUIDFromBytes(("cpgs:portal-skin:" + var0 + ":" + var1 + ":" + var2).getBytes(StandardCharsets.UTF_8));
      return skinMessage(var5, var4, 0);
   }

   static RelayJson.PortalColorsPayload portalColorsPayload(String var0) {
      if (var0 != null && var0.startsWith("__cpgs_portal_v1_")) {
         String[] var1 = var0.substring("__cpgs_portal_v1_".length()).split("_");
         if (var1.length != 5) {
            return null;
         } else {
            UUID var2 = expandUuid(var1[0]);
            UUID var3 = expandUuid(var1[1]);
            if (var2 != null && var3 != null && var1[2].length() == 1) {
               Integer var4 = compactRgb(var1[3]);
               Integer var5 = compactRgb(var1[4]);
               return var4 != null && var5 != null ? new RelayJson.PortalColorsPayload(var2, var3, "1".equals(var1[2]), var4, var5) : null;
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   static RelayJson.PortalShotPayload portalShotPayload(String var0) {
      if (var0 != null && var0.startsWith("__cpgs_pshot_v1_")) {
         String[] var1 = var0.substring("__cpgs_pshot_v1_".length()).split("_");
         if (var1.length != 6) {
            return null;
         } else {
            UUID var2 = expandUuid(var1[0]);
            UUID var3 = expandUuid(var1[1]);
            Double var4 = decodeCoord(var1[3]);
            Double var5 = decodeCoord(var1[4]);
            Double var6 = decodeCoord(var1[5]);
            if (var2 != null && var3 != null && var4 != null && var5 != null && var6 != null) {
               return !"p".equals(var1[2]) && !"s".equals(var1[2]) ? null : new RelayJson.PortalShotPayload(var2, var3, var1[2], var4, var5, var6);
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   /** Sent like the portal skins, so versions of the mod that do not know it ignore it. */
   static String togglesMessage(UUID owner, String skin, int mask) {
      UUID key = UUID.nameUUIDFromBytes(("cpgs:gun-toggles:" + owner).getBytes(StandardCharsets.UTF_8));
      return skinMessage(key, TOGGLES_PREFIX + compactUuid(owner) + "_" + Integer.toHexString(mask) + "_" + skin, 0);
   }

   static String slidersMessage(UUID owner, String skin, String values) {
      UUID key = UUID.nameUUIDFromBytes(("cpgs:gun-sliders:" + owner).getBytes(StandardCharsets.UTF_8));
      return skinMessage(key, SLIDERS_PREFIX + compactUuid(owner) + "_" + values + "_" + skin, 0);
   }

   /** The owner, the values and the skin, or null if this is something else. */
   static Object[] slidersPayload(String text) {
      String[] parts = text == null || !text.startsWith(SLIDERS_PREFIX) ? new String[0] : text.substring(SLIDERS_PREFIX.length()).split("_", 3);
      UUID owner = parts.length == 3 ? expandUuid(parts[0]) : null;
      return owner == null ? null : new Object[]{owner, parts[1], parts[2]};
   }

   static RelayJson.TogglesPayload togglesPayload(String text) {
      String[] parts = text == null || !text.startsWith(TOGGLES_PREFIX) ? new String[0] : text.substring(TOGGLES_PREFIX.length()).split("_", 3);
      UUID owner = parts.length == 3 ? expandUuid(parts[0]) : null;
      if (owner == null) {
         return null;
      }

      try {
         return new RelayJson.TogglesPayload(owner, Integer.parseUnsignedInt(parts[1], 16), parts[2]);
      } catch (NumberFormatException exception) {
         return null;
      }
   }

   static RelayJson.PortalSkinPayload portalSkinPayload(String var0) {
      if (var0 != null && var0.startsWith("__cpgs_pskin_v1_")) {
         String[] var1 = var0.substring("__cpgs_pskin_v1_".length()).split("_", 4);
         if (var1.length != 4) {
            return null;
         } else {
            UUID var2 = expandUuid(var1[0]);
            UUID var3 = expandUuid(var1[1]);
            if (var2 != null && var3 != null) {
               return !"p".equals(var1[2]) && !"s".equals(var1[2])
                  ? null
                  : new RelayJson.PortalSkinPayload(var2, var3, var1[2], var1[3] == null ? "" : var1[3].trim());
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   static String type(String var0) {
      return stringValue(var0, "type");
   }

   static UUID uuid(String var0) {
      String var1 = stringValue(var0, "uuid");
      if (var1 == null) {
         return null;
      } else {
         try {
            return UUID.fromString(var1);
         } catch (IllegalArgumentException var3) {
            return null;
         }
      }
   }

   static String skinId(String var0) {
      return stringValue(var0, "skinId");
   }

   static Integer tint(String var0) {
      return tintValue(var0, "tint");
   }

   static Integer tintStart(String var0) {
      Integer var1 = tintValue(var0, "tintStart");
      return var1 == null ? tint(var0) : var1;
   }

   static Integer tintEnd(String var0) {
      Integer var1 = tintValue(var0, "tintEnd");
      return var1 == null ? tint(var0) : var1;
   }

   static Integer tintCycleMs(String var0) {
      return intValue(var0, "tintCycleMs");
   }

   private static Integer tintValue(String var0, String var1) {
      String var2 = stringValue(var0, var1);
      if (var2 != null && var2.length() >= 2 && var2.charAt(0) == '#') {
         try {
            return Integer.parseInt(var2.substring(1), 16);
         } catch (NumberFormatException var4) {
            return null;
         }
      } else {
         return null;
      }
   }

   static List<String> objects(String var0) {
      ArrayList var1 = new ArrayList();
      Matcher var2 = OBJECT_PATTERN.matcher(var0);

      while (var2.find()) {
         var1.add(var2.group());
      }

      return var1;
   }

   private static StringBuilder appendString(StringBuilder var0, String var1, String var2) {
      var0.append('"').append(var1).append('"').append(':');
      var0.append('"').append(escape(var2)).append('"');
      return var0;
   }

   private static StringBuilder appendNumber(StringBuilder var0, String var1, int var2) {
      var0.append('"').append(var1).append('"').append(':');
      var0.append(var2);
      return var0;
   }

   private static String stringValue(String var0, String var1) {
      String var2 = "\"" + var1 + "\"";
      int var3 = var0.indexOf(var2);
      if (var3 < 0) {
         return null;
      } else {
         int var4 = var0.indexOf(58, var3 + var2.length());
         if (var4 < 0) {
            return null;
         } else {
            int var5 = var0.indexOf(34, var4 + 1);
            if (var5 < 0) {
               return null;
            } else {
               StringBuilder var6 = new StringBuilder();
               boolean var7 = false;

               for (int var8 = var5 + 1; var8 < var0.length(); var8++) {
                  char var9 = var0.charAt(var8);
                  if (var7) {
                     var6.append(var9);
                     var7 = false;
                  } else if (var9 == '\\') {
                     var7 = true;
                  } else {
                     if (var9 == '"') {
                        return var6.toString();
                     }

                     var6.append(var9);
                  }
               }

               return null;
            }
         }
      }
   }

   private static Integer intValue(String var0, String var1) {
      String var2 = "\"" + var1 + "\"";
      int var3 = var0.indexOf(var2);
      if (var3 < 0) {
         return null;
      } else {
         int var4 = var0.indexOf(58, var3 + var2.length());
         if (var4 < 0) {
            return null;
         } else {
            int var5 = var4 + 1;

            while (var5 < var0.length() && Character.isWhitespace(var0.charAt(var5))) {
               var5++;
            }

            int var6 = var5;
            if (var5 < var0.length() && var0.charAt(var5) == '-') {
               var5++;
            }

            while (var5 < var0.length() && Character.isDigit(var0.charAt(var5))) {
               var5++;
            }

            if (var5 != var6 && (var5 != var6 + 1 || var0.charAt(var6) != '-')) {
               try {
                  return Integer.parseInt(var0.substring(var6, var5));
               } catch (NumberFormatException var8) {
                  return null;
               }
            } else {
               return null;
            }
         }
      }
   }

   private static String escape(String var0) {
      StringBuilder var1 = new StringBuilder(var0.length() + 8);

      for (int var2 = 0; var2 < var0.length(); var2++) {
         char var3 = var0.charAt(var2);
         if (var3 == '"' || var3 == '\\') {
            var1.append('\\');
         }

         var1.append(var3);
      }

      return var1.toString();
   }

   private static String tintHex(int var0) {
      String var1 = Integer.toHexString(var0 & 16777215);

      while (var1.length() < 6) {
         var1 = "0" + var1;
      }

      return "#" + var1;
   }

   private static String compactHex(int var0) {
      return tintHex(var0).substring(1);
   }

   private static String compactUuid(UUID var0) {
      return var0.toString().replace("-", "");
   }

   private static UUID expandUuid(String var0) {
      if (var0 != null && var0.length() == 32) {
         String var1 = var0.substring(0, 8)
            + "-"
            + var0.substring(8, 12)
            + "-"
            + var0.substring(12, 16)
            + "-"
            + var0.substring(16, 20)
            + "-"
            + var0.substring(20);

         try {
            return UUID.fromString(var1);
         } catch (IllegalArgumentException var3) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static Integer compactRgb(String var0) {
      if (var0 != null && var0.length() == 6) {
         try {
            return Integer.parseInt(var0, 16) & 16777215;
         } catch (NumberFormatException var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static String encodeCoord(double var0) {
      int var2 = (int)Math.round(var0 * 8.0);
      return Integer.toString(var2, 36);
   }

   private static Double decodeCoord(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         try {
            return (double)Integer.parseInt(var0, 36) / 8.0;
         } catch (NumberFormatException var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   static final class PortalColorsPayload {
      final UUID ownerUuid;
      final UUID gunUuid;
      final boolean enabled;
      final int primaryRgb;
      final int secondaryRgb;

      PortalColorsPayload(UUID var1, UUID var2, boolean var3, int var4, int var5) {
         this.ownerUuid = var1;
         this.gunUuid = var2;
         this.enabled = var3;
         this.primaryRgb = var4;
         this.secondaryRgb = var5;
      }
   }

   static final class PortalShotPayload {
      final UUID ownerUuid;
      final UUID gunUuid;
      final String end;
      final double x;
      final double y;
      final double z;

      PortalShotPayload(UUID var1, UUID var2, String var3, double var4, double var6, double var8) {
         this.ownerUuid = var1;
         this.gunUuid = var2;
         this.end = var3;
         this.x = var4;
         this.y = var6;
         this.z = var8;
      }
   }

   static final class TogglesPayload {
      final UUID ownerUuid;
      final int mask;
      final String skinId;

      TogglesPayload(UUID ownerUuid, int mask, String skinId) {
         this.ownerUuid = ownerUuid;
         this.mask = mask;
         this.skinId = skinId;
      }
   }

   static final class PortalSkinPayload {
      final UUID ownerUuid;
      final UUID gunUuid;
      final String end;
      final String portalSkinId;

      PortalSkinPayload(UUID var1, UUID var2, String var3, String var4) {
         this.ownerUuid = var1;
         this.gunUuid = var2;
         this.end = var3;
         this.portalSkinId = var4;
      }
   }
}
