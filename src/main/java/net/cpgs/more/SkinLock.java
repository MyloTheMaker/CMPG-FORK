package net.cpgs.more;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ResourceLocation;
import net.portalmod.common.sorted.portalgun.PortalGun;

/** A skin that belongs to one gun, no matter who holds it. It is part of the item, so the game sends it to everybody. */
public final class SkinLock {
   public static final int MAX_LENGTH = 128;
   private static final String KEY = "CpgsLockedSkin";

   private SkinLock() {
   }

   /** The skin that is locked to this gun, or null. */
   public static String get(ItemStack gun) {
      CompoundNBT lock = lock(gun);
      return lock == null || !isValid(lock.getString("Skin")) ? null : lock.getString("Skin");
   }

   public static int getTint(ItemStack gun) {
      CompoundNBT lock = lock(gun);
      return lock == null ? 0 : lock.getInt("Tint");
   }

   public static void set(ItemStack gun, String skin, int tint) {
      if (gun.getItem() instanceof PortalGun && isValid(skin)) {
         CompoundNBT lock = new CompoundNBT();
         lock.putString("Skin", skin);
         lock.putInt("Tint", tint);
         gun.getOrCreateTag().put(KEY, lock);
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

   private static CompoundNBT lock(ItemStack gun) {
      return gun.hasTag() && gun.getTag().contains(KEY, 10) ? gun.getTag().getCompound(KEY) : null;
   }
}
