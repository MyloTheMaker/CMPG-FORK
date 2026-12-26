package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.cpgs.ui.SkinCycleController;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import net.portalmod.common.sorted.portalgun.skins.SkinEntryWidget;
import net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({SkinSelectorScreen.class})
public abstract class SkinSelectorRandomCycleMixin extends Screen {
   @Shadow(
      remap = false
   )
   private List<SkinEntryWidget> skinEntryList;
   @Shadow(
      remap = false
   )
   private float scrollOffset;
   @Unique
   private Button cpgsrandom$randomButton;
   @Unique
   private Button cpgsrandom$cycleButton;
   @Unique
   private String cpgsrandom$lastSyncedSkinId;

   @Shadow(
      remap = false
   )
   public abstract void selectEntry(SkinEntryWidget var1, boolean var2);

   @Invoker(
      value = "initSkinList",
      remap = false
   )
   protected abstract void cpgsrandom$invokeInitSkinList();

   protected SkinSelectorRandomCycleMixin() {
      super(new StringTextComponent(""));
   }

   @Inject(
      method = {"init"},
      at = {@At("RETURN")},
      remap = true
   )
   private void cpgsrandom$addButtons(CallbackInfo var1) {
      int var2 = (this.field_230708_k_ - 328) / 2;
      int var3 = (this.field_230709_l_ - 172) / 2;
      byte var4 = 8;
      int var5 = (328 - var4) / 2;
      int var6 = Math.max(2, var3 - 37);
      this.cpgsrandom$randomButton = new Button(var2, var6, var5, 16, new StringTextComponent("Random Skin"), var1x -> this.cpgsrandom$selectRandomSkin());
      this.cpgsrandom$cycleButton = new Button(
         var2 + var5 + var4, var6, var5, 16, new StringTextComponent(this.cpgsrandom$cycleLabel()), var1x -> this.cpgsrandom$toggleCycle()
      );
      this.func_230480_a_(this.cpgsrandom$randomButton);
      this.func_230480_a_(this.cpgsrandom$cycleButton);
   }

   @Inject(
      method = {"render"},
      at = {@At("RETURN")},
      remap = true
   )
   private void cpgsrandom$renderButtons(MatrixStack var1, int var2, int var3, float var4, CallbackInfo var5) {
      this.cpgsrandom$syncCyclingSelection();
      this.cpgsrandom$updateCycleButton();
      if (this.cpgsrandom$randomButton != null) {
         this.cpgsrandom$randomButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgsrandom$cycleButton != null) {
         this.cpgsrandom$cycleButton.func_230430_a_(var1, var2, var3, var4);
      }
   }

   @Inject(
      method = {"mouseClicked"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = true
   )
   private void cpgsrandom$mouseClicked(double var1, double var3, int var5, CallbackInfoReturnable<Boolean> var6) {
      if (!this.cpgsrandom$clickButton(this.cpgsrandom$randomButton, var1, var3, var5, var6)) {
         this.cpgsrandom$clickButton(this.cpgsrandom$cycleButton, var1, var3, var5, var6);
      }
   }

   @Unique
   private boolean cpgsrandom$clickButton(Button var1, double var2, double var4, int var6, CallbackInfoReturnable<Boolean> var7) {
      if (var1 != null && var1.func_231044_a_(var2, var4, var6)) {
         var7.setReturnValue(Boolean.TRUE);
         return true;
      } else {
         return false;
      }
   }

   @Unique
   private void cpgsrandom$selectRandomSkin() {
      PortalGunSkin var1 = SkinCycleController.selectRandom();
      if (var1 != null) {
         this.cpgsrandom$syncSelectedSkin(var1.skin_id);
      }
   }

   @Unique
   private void cpgsrandom$toggleCycle() {
      SkinCycleController.toggleCycle();
      this.cpgsrandom$updateCycleButton();
   }

   @Unique
   private void cpgsrandom$syncCyclingSelection() {
      if (SkinCycleController.isCycling()) {
         String var1 = SkinCycleController.getCurrentSkinId();
         if (var1 != null && !var1.equals(this.cpgsrandom$lastSyncedSkinId)) {
            this.cpgsrandom$syncSelectedSkin(var1);
         }
      }
   }

   @Unique
   private List<SkinEntryWidget> cpgsrandom$loadAllSkinEntries() {
      this.cpgsrandom$setBooleanField("cpgs$favoritesOnly", false);
      this.cpgsrandom$setBooleanField("cpgs$modelsOnly", false);
      this.cpgsrandom$invokeNoArgs("cpgs$clearSearch");
      this.scrollOffset = 0.0F;
      this.cpgsrandom$invokeInitSkinList();
      this.cpgsrandom$invokeNoArgs("cpgs$updateButtons");
      if (this.skinEntryList != null && !this.skinEntryList.isEmpty()) {
         ArrayList var1 = new ArrayList();

         for (SkinEntryWidget var3 : this.skinEntryList) {
            if (var3 != null && var3.getSkin() != null && var3.getSkin().skin_id != null) {
               var1.add(var3);
            }
         }

         return var1;
      } else {
         return Collections.emptyList();
      }
   }

   @Unique
   private void cpgsrandom$syncSelectedSkin(String var1) {
      if (var1 != null && !var1.isEmpty()) {
         for (SkinEntryWidget var3 : this.cpgsrandom$loadAllSkinEntries()) {
            if (var3.getSkin() != null && var1.equals(var3.getSkin().skin_id)) {
               this.selectEntry(var3, false);
               this.cpgsrandom$lastSyncedSkinId = var1;
               break;
            }
         }

         this.cpgsrandom$invokeNoArgs("cpgs$updateButtons");
      }
   }

   @Unique
   private String cpgsrandom$cycleLabel() {
      return SkinCycleController.getCycleLabel();
   }

   @Unique
   private void cpgsrandom$updateCycleButton() {
      if (this.cpgsrandom$cycleButton != null) {
         this.cpgsrandom$cycleButton.func_238482_a_(new StringTextComponent(this.cpgsrandom$cycleLabel()));
      }
   }

   @Unique
   private void cpgsrandom$setBooleanField(String var1, boolean var2) {
      try {
         Field var3 = this.getClass().getDeclaredField(var1);
         var3.setAccessible(true);
         var3.setBoolean(this, var2);
      } catch (ReflectiveOperationException var4) {
      }
   }

   @Unique
   private void cpgsrandom$invokeNoArgs(String var1) {
      try {
         Method var2 = this.getClass().getDeclaredMethod(var1);
         var2.setAccessible(true);
         var2.invoke(this);
      } catch (ReflectiveOperationException var3) {
      }
   }
}
