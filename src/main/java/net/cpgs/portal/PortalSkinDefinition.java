package net.cpgs.portal;

import java.awt.Color;
import java.util.Locale;

public final class PortalSkinDefinition {
   public final String id;
   public final String name;
   public final int startRgb;
   public final int endRgb;
   public final int cycleMs;
   public final String mode;
   public final double waveAngleDegrees;
   public final double waveWidthPixels;
   private final int[] colors;

   PortalSkinDefinition(String var1, String var2, int var3, int var4, int var5) {
      this(var1, var2, var3, var4, var5, "");
   }

   PortalSkinDefinition(String var1, String var2, int var3, int var4, int var5, String var6) {
      this(var1, var2, new int[]{var3, var4}, var5, var6);
   }

   PortalSkinDefinition(String var1, String var2, int[] var3, int var4) {
      this(var1, var2, var3, var4, "");
   }

   PortalSkinDefinition(String var1, String var2, int[] var3, int var4, String var5) {
      this(var1, var2, var3, var4, var5, 0.0, 8.0);
   }

   PortalSkinDefinition(String var1, String var2, int[] var3, int var4, String var5, double var6, double var8) {
      this.id = var1;
      this.name = var2 != null && !var2.trim().isEmpty() ? var2 : var1;
      this.colors = cleanColors(var3);
      this.startRgb = this.colors[0];
      this.endRgb = this.colors.length > 1 ? this.colors[1] : this.colors[0];
      this.cycleMs = Math.max(250, var4);
      String var10 = var5 == null ? "" : var5.trim().toLowerCase(Locale.ROOT);
      this.mode = var10.isEmpty() ? "pulse" : var10;
      this.waveAngleDegrees = cleanAngle(var6);
      this.waveWidthPixels = cleanWidth(var8);
   }

   public boolean isRainbow() {
      return "rainbow".equals(this.mode);
   }

   public boolean isGradientSpin() {
      return "gradient_spin".equals(this.mode);
   }

   public boolean isWave() {
      return "wave".equals(this.mode);
   }

   public int[] colors() {
      int[] var1 = new int[this.colors.length];
      System.arraycopy(this.colors, 0, var1, 0, this.colors.length);
      return var1;
   }

   public int colorAt(long var1) {
      if (this.isRainbow()) {
         float var10 = (float)((double)(var1 % (long)this.cycleMs) / (double)this.cycleMs);
         return Color.HSBtoRGB(var10, 1.0F, 1.0F) & 16777215;
      } else if (this.colors.length == 1) {
         return this.colors[0];
      } else {
         double var3 = (double)(var1 % (long)this.cycleMs) / (double)this.cycleMs;
         if (this.colors.length > 2) {
            double var11 = var3 * (double)this.colors.length;
            int var7 = (int)Math.floor(var11);
            double var8 = var11 - (double)var7;
            return lerp(this.colors[var7 % this.colors.length], this.colors[(var7 + 1) % this.colors.length], var8);
         } else {
            double var5 = (Math.sin(var3 * Math.PI * 2.0 - (Math.PI / 2)) + 1.0) / 2.0;
            return lerp(this.colors[0], this.colors[1], var5);
         }
      }
   }

   private static int[] cleanColors(int[] var0) {
      if (var0 != null && var0.length != 0) {
         int[] var1 = new int[var0.length];

         for (int var2 = 0; var2 < var0.length; var2++) {
            var1[var2] = var0[var2] & 16777215;
         }

         return var1;
      } else {
         return new int[]{16777215};
      }
   }

   private static double cleanAngle(double var0) {
      if (!Double.isNaN(var0) && !Double.isInfinite(var0)) {
         double var2 = var0 % 360.0;
         return var2 < 0.0 ? var2 + 360.0 : var2;
      } else {
         return 0.0;
      }
   }

   private static double cleanWidth(double var0) {
      return !Double.isNaN(var0) && !Double.isInfinite(var0) && !(var0 <= 0.0) ? Math.max(1.0, var0) : 8.0;
   }

   private static int lerp(int var0, int var1, double var2) {
      int var4 = var0 >> 16 & 0xFF;
      int var5 = var0 >> 8 & 0xFF;
      int var6 = var0 & 0xFF;
      int var7 = var1 >> 16 & 0xFF;
      int var8 = var1 >> 8 & 0xFF;
      int var9 = var1 & 0xFF;
      int var10 = (int)Math.round((double)var4 + (double)(var7 - var4) * var2);
      int var11 = (int)Math.round((double)var5 + (double)(var8 - var5) * var2);
      int var12 = (int)Math.round((double)var6 + (double)(var9 - var6) * var2);
      return var10 << 16 | var11 << 8 | var12;
   }
}
