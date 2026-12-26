package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.cpgs.model.CustomModelManager;
import net.cpgs.ui.FirstPersonScaleSlider;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import net.portalmod.common.sorted.portalgun.skins.SkinEntryWidget;
import net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({SkinSelectorScreen.class})
public abstract class FirstPersonScaleSkinSelectorMixin extends Screen {
   @Shadow(
      remap = false
   )
   private SkinEntryWidget selectedSkin;
   @Unique
   private FirstPersonScaleSlider[] cpgs$firstPersonTransformSliders;
   @Unique
   private FirstPersonScaleSlider cpgs$draggingFirstPersonTransformSlider;

   protected FirstPersonScaleSkinSelectorMixin() {
      super(new StringTextComponent(""));
   }

   @Inject(
      method = {"init"},
      at = {@At("RETURN")}
   )
   private void cpgs$scaleAddFirstPersonScaleSlider(CallbackInfo var1) {
      int var2 = (this.field_230708_k_ - 328) / 2;
      int var3 = (this.field_230709_l_ - 172) / 2;
      String var4 = this.cpgs$scaleSelectedSkinId();
      this.cpgs$firstPersonTransformSliders = new FirstPersonScaleSlider[]{
         new FirstPersonScaleSlider(var2 + 214, var3 + 157, 97, 18, var4, 0),
         new FirstPersonScaleSlider(var2 + 214, var3 + 177, 97, 18, var4, 1),
         new FirstPersonScaleSlider(var2 + 214, var3 + 197, 97, 18, var4, 2),
         new FirstPersonScaleSlider(var2 + 214, var3 + 217, 97, 18, var4, 3),
         new FirstPersonScaleSlider(var2 + 320, var3 + 40, 97, 18, var4, 13),
         new FirstPersonScaleSlider(var2 + 320, var3 + 60, 97, 18, var4, 10),
         new FirstPersonScaleSlider(var2 + 320, var3 + 100, 97, 18, var4, 11),
         new FirstPersonScaleSlider(var2 + 320, var3 + 120, 97, 18, var4, 4),
         new FirstPersonScaleSlider(var2 + 320, var3 + 140, 97, 18, var4, 5),
         new FirstPersonScaleSlider(var2 + 320, var3 + 160, 97, 18, var4, 6),
         new FirstPersonScaleSlider(var2 + 320, var3 + 200, 97, 18, var4, 12),
         new FirstPersonScaleSlider(var2 + 320, var3 + 220, 97, 18, var4, 7),
         new FirstPersonScaleSlider(var2 + 320, var3 + 240, 97, 18, var4, 8),
         new FirstPersonScaleSlider(var2 + 320, var3 + 260, 97, 18, var4, 9)
      };

      for (FirstPersonScaleSlider var8 : this.cpgs$firstPersonTransformSliders) {
         this.func_230480_a_(var8);
      }

      this.cpgs$scaleUpdateFirstPersonScaleSlider();
   }

   @Inject(
      method = {"render"},
      at = {@At("RETURN")}
   )
   private void cpgs$scaleRenderFirstPersonScaleSlider(MatrixStack var1, int var2, int var3, float var4, CallbackInfo var5) {
      this.cpgs$scaleUpdateFirstPersonScaleSlider();
      if (this.cpgs$firstPersonTransformSliders != null) {
         for (FirstPersonScaleSlider var9 : this.cpgs$firstPersonTransformSliders) {
            var9.func_230430_a_(var1, var2, var3, var4);
         }
      }
   }

   @Inject(
      method = {"selectEntry"},
      at = {@At("RETURN")},
      remap = false
   )
   private void cpgs$scaleAfterSelectEntry(SkinEntryWidget var1, boolean var2, CallbackInfo var3) {
      this.cpgs$scaleUpdateFirstPersonScaleSlider();
   }

   @Inject(
      method = {"mouseClicked"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cpgs$scaleMouseClicked(double var1, double var3, int var5, CallbackInfoReturnable<Boolean> var6) {
      if (this.cpgs$firstPersonTransformSliders != null) {
         for (FirstPersonScaleSlider var10 : this.cpgs$firstPersonTransformSliders) {
            if (this.cpgs$scaleSliderAvailable(var10) && var10.func_231044_a_(var1, var3, var5)) {
               this.cpgs$draggingFirstPersonTransformSlider = var10;
               this.func_231035_a_(var10);
               var6.setReturnValue(Boolean.TRUE);
               return;
            }
         }
      }
   }

   public boolean func_231045_a_(double var1, double var3, int var5, double var6, double var8) {
      FirstPersonScaleSlider var10 = this.cpgs$draggingFirstPersonTransformSlider;
      return var10 != null && this.cpgs$scaleSliderAvailable(var10)
         ? var10.func_231045_a_(var1, var3, var5, var6, var8)
         : super.func_231045_a_(var1, var3, var5, var6, var8);
   }

   @Inject(
      method = {"mouseReleased"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cpgs$scaleMouseReleased(double var1, double var3, int var5, CallbackInfoReturnable<Boolean> var6) {
      FirstPersonScaleSlider var7 = this.cpgs$draggingFirstPersonTransformSlider;
      if (var7 != null) {
         this.cpgs$draggingFirstPersonTransformSlider = null;
         if (this.cpgs$scaleSliderAvailable(var7)) {
            var7.func_231048_c_(var1, var3, var5);
         }

         var6.setReturnValue(Boolean.TRUE);
      }
   }

   @Unique
   private void cpgs$scaleUpdateFirstPersonScaleSlider() {
      if (this.cpgs$firstPersonTransformSliders != null) {
         String var1 = this.cpgs$scaleSelectedSkinId();
         boolean var2 = CustomModelManager.hasCustomModel(var1);

         for (FirstPersonScaleSlider var6 : this.cpgs$firstPersonTransformSliders) {
            var6.setSkin(var1);
            var6.setShown(var2);
         }
      }
   }

   @Unique
   private boolean cpgs$scaleSliderAvailable(FirstPersonScaleSlider var1) {
      return var1 != null && var1.field_230694_p_ && var1.field_230693_o_;
   }

   @Unique
   private String cpgs$scaleSelectedSkinId() {
      if (this.selectedSkin == null) {
         return "";
      } else {
         PortalGunSkin var1 = this.selectedSkin.getSkin();
         return var1 == null ? "" : var1.skin_id;
      }
   }
}
