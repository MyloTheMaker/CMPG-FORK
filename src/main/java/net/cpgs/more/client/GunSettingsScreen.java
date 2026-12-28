package net.cpgs.more.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.function.BiFunction;
import net.cpgs.more.GunStandTile;
import net.cpgs.more.MoreNetwork;
import net.cpgs.more.PlacedGunEntity;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** What the wrench opens. The controls stay at the sides, so that the gun can be watched while it changes. */
public class GunSettingsScreen extends Screen {
   private static final String KEY = "screen.customizableportalgunskins.";
   private static final int WIDTH = 140;
   private final GunStandTile stand;
   private final PlacedGunEntity gun;
   private final CompoundNBT settings;
   private boolean changed;
   private int row;
   /** Shows how the claws hold the gun, instead of the rest. */
   private boolean gripPage;
   /** From the last stand somebody copied. */
   private static CompoundNBT copied;
   private static final String[] GRIP = {"GripForward", "GripSide", "GripUp", "GunTurn", "GunTilt", "GunRoll", "Claws"};

   public GunSettingsScreen(GunStandTile stand) {
      super(new TranslationTextComponent(KEY + "stand"));
      this.stand = stand;
      this.gun = null;
      this.settings = stand.getSettings();
   }

   public GunSettingsScreen(PlacedGunEntity gun) {
      super(new TranslationTextComponent(KEY + "placed_gun"));
      this.stand = null;
      this.gun = gun;
      this.settings = gun.getSettings();
   }

   @Override
   protected void init() {
      this.row = 0;
      int left = 8;
      int right = this.width - WIDTH - 8;
      if (this.stand != null) {
         this.addButton(new Button(this.width / 2 - 50, this.height - 50, 100, 20, new TranslationTextComponent(KEY + (this.gripPage ? "to_stand" : "to_grip")), button -> {
            this.gripPage = !this.gripPage;
            this.again();
         }));
      }

      this.addButton(new Button(this.width / 2 - 50, this.height - 28, 100, 20, new TranslationTextComponent("gui.done"), button -> this.onClose()));
      if (this.gripPage) {
         this.initGrip(left, right);
         return;
      }

      this.slider(left, "Yaw", "direction", -180.0, 180.0, 1.0, "°");
      this.slider(left, "Pitch", "tilt", -90.0, 90.0, 1.0, "°");
      if (this.stand != null) {
         this.slider(left, "Height", "height", 0.0, 1.0, 0.01, "");
         this.slider(left, "PowerHeight", "power_height", 0.0, 1.0, 0.01, "");
         this.slider(left, "Size", "size", 0.25, 4.0, 0.05, "x");
         this.slider(left, "Turn", "turn", -180.0, 180.0, 5.0, "°");
         this.seconds(left);
         this.row = 0;
         this.choice(right, "Mode", "mode", GunStandTile.MODES);
         this.choice(right, "Side", "side", 3);
         this.flag(right, "ClosesPortals", "closes");
         this.flag(right, "SignalWithGun", "signal");
         this.flag(right, "Copies", "copies");
         this.flag(right, "WalkUp", "walk_up");
         this.flag(right, "Locked", "locked");
         this.addButton(new Button(right, this.nextRow(), WIDTH, 20, new TranslationTextComponent(KEY + "fire"), button -> this.send(true)));
      } else {
         this.slider(left, "Roll", "roll", -180.0, 180.0, 1.0, "°");
         this.slider(left, "Size", "size", 0.25, 4.0, 0.05, "x");
         this.row = 0;

         for (String axis : new String[]{"X", "Y", "Z"}) {
            double now = this.settings.getDouble(axis);
            this.slider(right, axis, "move_" + axis.toLowerCase(java.util.Locale.ROOT), now - 1.0, now + 1.0, 0.0, "");
         }

         this.flag(right, "Locked", "locked");
      }
   }

   private void initGrip(int left, int right) {
      this.slider(left, "GripForward", "grip_forward", -8.0, 8.0, 0.25, "");
      this.slider(left, "GripSide", "grip_side", -4.0, 4.0, 0.25, "");
      this.slider(left, "GripUp", "grip_up", -2.0, 8.0, 0.25, "");
      this.slider(left, "GunTurn", "gun_turn", -180.0, 180.0, 1.0, "°");
      this.slider(left, "GunTilt", "gun_tilt", -90.0, 90.0, 1.0, "°");
      this.slider(left, "GunRoll", "gun_roll", -180.0, 180.0, 1.0, "°");
      this.slider(left, "Claws", "claws", -3.0, 4.0, 0.25, "");
      this.row = 0;
      this.addButton(new Button(right, this.nextRow(), WIDTH, 20, new TranslationTextComponent(KEY + "reset_grip"), button -> {
         for (String key : GRIP) {
            this.settings.putFloat(key, 0.0F);
         }

         this.changed = true;
         this.again();
      }));
      Button paste = new Button(right, 26 + 22 * 2, WIDTH, 20, new TranslationTextComponent(KEY + "paste"), button -> {
         CompoundNBT all = copied.copy();
         // Stands keep facing the way they were put down.
         all.remove("Yaw");
         this.settings.merge(all);
         this.changed = true;
         this.again();
      });
      paste.active = copied != null;
      this.addButton(new Button(right, this.nextRow(), WIDTH, 20, new TranslationTextComponent(KEY + "copy"), button -> {
         copied = this.settings.copy();
         paste.active = true;
      }));
      this.addButton(paste);
   }

   /** Builds the controls again, with the values they have now. */
   private void again() {
      this.init(this.minecraft, this.width, this.height);
   }

   private int nextRow() {
      return 26 + 22 * this.row++;
   }

   private static IFormattableTextComponent label(String name, String value) {
      return new TranslationTextComponent(KEY + name).append(": ").append(value);
   }

   private void slider(int x, String key, String name, double min, double max, double step, String unit) {
      boolean exact = key.length() == 1;
      double now = exact ? this.settings.getDouble(key) : (double)this.settings.getFloat(key);
      this.addButton(new ValueSlider(x, this.nextRow(), (now - min) / (max - min), (part, set) -> {
         double value = min + part * (max - min);
         if (step > 0.0) {
            value = (double)Math.round(value / step) * step;
         }

         if (set && exact) {
            this.settings.putDouble(key, value);
         } else if (set) {
            this.settings.putFloat(key, (float)value);
         }

         // Moving is shown as the way from where the gun was.
         double shown = exact ? value - (min + max) / 2.0 : value;
         return label(name, step >= 1.0 ? Math.round(shown) + unit : String.format(java.util.Locale.ROOT, "%.2f", shown) + unit);
      }));
   }

   private void seconds(int x) {
      this.addButton(new ValueSlider(x, this.nextRow(), (double)(this.settings.getInt("Interval") - 10) / 190.0, (part, set) -> {
         int ticks = 10 + (int)Math.round(part * 38.0) * 5;
         if (set) {
            this.settings.putInt("Interval", ticks);
         }

         return label("interval", String.format(java.util.Locale.ROOT, "%.2f s", (double)ticks / 20.0));
      }));
   }

   private void choice(int x, String key, String name, int count) {
      this.addButton(new Button(x, this.nextRow(), WIDTH, 20, this.choiceLabel(name, this.settings.getInt(key)), button -> {
         this.settings.putInt(key, (this.settings.getInt(key) + (hasShiftDown() ? count - 1 : 1)) % count);
         button.setMessage(this.choiceLabel(name, this.settings.getInt(key)));
         this.changed = true;
      }));
   }

   private void flag(int x, String key, String name) {
      this.addButton(new Button(x, this.nextRow(), WIDTH, 20, this.choiceLabel(name, this.settings.getBoolean(key) ? 1 : 0), button -> {
         this.settings.putBoolean(key, !this.settings.getBoolean(key));
         button.setMessage(this.choiceLabel(name, this.settings.getBoolean(key) ? 1 : 0));
         this.changed = true;
      }));
   }

   private ITextComponent choiceLabel(String name, int value) {
      return new TranslationTextComponent(KEY + name + "." + value);
   }

   private void send(boolean fire) {
      if (this.stand != null) {
         BlockPos pos = this.stand.getBlockPos();
         MoreNetwork.CHANNEL.sendToServer(new MoreNetwork.EditStand(pos, this.settings.copy(), fire));
      } else {
         MoreNetwork.CHANNEL.sendToServer(new MoreNetwork.EditPlacedGun(this.gun.getId(), this.settings.copy()));
      }

      this.changed = false;
   }

   @Override
   public void tick() {
      if (this.stand != null ? this.stand.isRemoved() : this.gun.removed) {
         this.minecraft.setScreen(null);
      } else if (this.changed) {
         this.send(false);
      }
   }

   @Override
   public void onClose() {
      if (this.changed) {
         this.send(false);
      }

      super.onClose();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
      drawCenteredString(matrices, this.font, this.title, this.width / 2, 12, 0xFFFFFF);
      super.render(matrices, mouseX, mouseY, partialTicks);
   }

   private final class ValueSlider extends AbstractSlider {
      /** Turns 0 to 1 into the text to show, and saves the value if asked to. */
      private final BiFunction<Double, Boolean, ITextComponent> use;

      ValueSlider(int x, int y, double value, BiFunction<Double, Boolean, ITextComponent> use) {
         super(x, y, GunSettingsScreen.WIDTH, 20, StringTextComponent.EMPTY, Math.max(0.0, Math.min(1.0, value)));
         this.use = use;
         this.updateMessage();
      }

      @Override
      protected void updateMessage() {
         this.setMessage(this.use.apply(this.value, false));
      }

      @Override
      protected void applyValue() {
         this.use.apply(this.value, true);
         GunSettingsScreen.this.changed = true;
      }
   }
}
