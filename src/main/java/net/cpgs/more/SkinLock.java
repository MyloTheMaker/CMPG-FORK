package net.cpgs.more;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.portalmod.common.sorted.portalgun.PortalGun;

/** A skin that belongs to one gun, no matter who holds it. It is part of the item, so the game sends it to everybody. */
public final class SkinLock {
   public static final int MAX_LENGTH = 128;
   private static final String KEY = "CpgsLockedSkin";

   private SkinLock() {
   }

   /** The look that is locked to this gun, or null. */
   public static GunLook getLook(ItemStack gun) {
      if (!gun.hasTag() || !gun.getTag().contains(KEY, 10)) {
         return null;
      }

      GunLook look = GunLook.load(gun.getTag().getCompound(KEY));
      return look.skin.isEmpty() ? null : look;
   }

   /** The skin that is locked to this gun, or null. */
   public static String get(ItemStack gun) {
      GunLook look = getLook(gun);
      return look == null ? null : look.skin;
   }

   public static void set(ItemStack gun, GunLook look) {
      if (gun.getItem() instanceof PortalGun && !look.skin.isEmpty()) {
         gun.getOrCreateTag().put(KEY, look.save());
      }
   }

   public static void clear(ItemStack gun) {
      if (gun.hasTag()) {
         gun.getTag().remove(KEY);
      }
   }

   /** Skin names become part of texture names, and the game crashes on characters that are not allowed there. */
   public static boolean isValid(String skin) {
      return skin != null && !skin.isEmpty() && skin.length() <= MAX_LENGTH && ResourceLocation.isValidResourceLocation("portalmod:" + skin);
   }
}
