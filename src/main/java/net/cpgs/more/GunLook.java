package net.cpgs.more;

import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;

/** How a gun looks without its owner: the skin, its color, and which toggles and sliders are on. */
public final class GunLook {
   private static final Pattern SLIDER_TEXT = Pattern.compile("([0-9a-f]{2}){0,16}");
   public static final GunLook NONE = new GunLook("", 0, 0, "");
   private static final int SLIDERS = 32;
   public final String skin;
   public final int tint;
   /** One bit for every toggle. */
   public final int toggles;
   /** Two hexadecimal digits for every slider. */
   public final String sliders;

   public GunLook(String skin, int tint, int toggles, String sliders) {
      this.skin = SkinLock.isValid(skin) ? skin : "";
      this.tint = tint;
      this.toggles = toggles;
      this.sliders = sliders == null || !SLIDER_TEXT.matcher(sliders).matches() ? "" : sliders;
   }

   public static GunLook load(CompoundNBT tag) {
      return new GunLook(tag.getString("Skin"), tag.getInt("Tint"), tag.getInt("Toggles"), tag.getString("Sliders"));
   }

   public CompoundNBT save() {
      CompoundNBT tag = new CompoundNBT();
      tag.putString("Skin", this.skin);
      tag.putInt("Tint", this.tint);
      tag.putInt("Toggles", this.toggles);
      tag.putString("Sliders", this.sliders);
      return tag;
   }

   static GunLook read(PacketBuffer buffer) {
      return new GunLook(buffer.readUtf(SkinLock.MAX_LENGTH), buffer.readInt(), buffer.readInt(), buffer.readUtf(SLIDERS));
   }

   void write(PacketBuffer buffer) {
      buffer.writeUtf(this.skin, SkinLock.MAX_LENGTH);
      buffer.writeInt(this.tint);
      buffer.writeInt(this.toggles);
      buffer.writeUtf(this.sliders, SLIDERS);
   }

   public boolean isSame(GunLook other) {
      return this.skin.equals(other.skin) && this.tint == other.tint && this.toggles == other.toggles && this.sliders.equals(other.sliders);
   }
}
