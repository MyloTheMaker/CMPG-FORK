package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.cpgs.featured.FeaturedSkinCatalog;
import net.cpgs.model.CustomModelManager;
import net.cpgs.override.CustomGunFolder;
import net.cpgs.ui.SelectorSelectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.client.animation.PortalGunAnimatedTexture;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import net.portalmod.common.sorted.portalgun.skins.SkinEntryWidget;
import net.portalmod.common.sorted.portalgun.skins.SkinPreviewWidget;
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
public abstract class SkinSelectorScreenMixin extends Screen {
   @Shadow(
      remap = false
   )
   private List<SkinEntryWidget> skinEntryList;
   @Shadow(
      remap = false
   )
   private SkinEntryWidget selectedSkin;
   @Shadow(
      remap = false
   )
   private Rectangle listRegion;
   @Shadow(
      remap = false
   )
   private SkinPreviewWidget skinPreviewWidget;
   @Shadow(
      remap = false
   )
   private float scrollOffset;
   @Unique
   private TextFieldWidget cpgs$searchField;
   @Unique
   private String cpgs$query = "";
   @Unique
   private Button cpgs$allTabButton;
   @Unique
   private Button cpgs$featuredTabButton;
   @Unique
   private Button cpgs$modelsTabButton;
   @Unique
   private Button cpgs$favoritesTabButton;
   @Unique
   private Button cpgs$favoriteButton;
   @Unique
   private Button cpgs$defaultButton;
   @Unique
   private Button cpgs$templateButton;
   @Unique
   private final Set<String> cpgs$favorites = new HashSet<>();
   @Unique
   private boolean cpgs$favoritesOnly;
   @Unique
   private boolean cpgs$featuredOnly;
   @Unique
   private boolean cpgs$modelsOnly;
   @Unique
   private boolean cpgs$favoritesLoaded;
   @Unique
   private long cpgs$featuredVersion;

   @Invoker(
      value = "initSkinList",
      remap = false
   )
   protected abstract void cpgs$initSkinList();

   @Shadow(
      remap = false
   )
   public abstract void selectEntry(SkinEntryWidget var1, boolean var2);

   protected SkinSelectorScreenMixin() {
      super(new StringTextComponent(""));
   }

   @Inject(
      method = {"init"},
      at = {@At("RETURN")}
   )
   private void cpgs$addSearchField(CallbackInfo var1) {
      int var2 = (this.field_230708_k_ - 328) / 2;
      int var3 = (this.field_230709_l_ - 172) / 2;
      this.cpgs$searchField = new TextFieldWidget(Minecraft.func_71410_x().field_71466_p, var2 + 8, var3 + 160, 189, 10, new StringTextComponent("Search"));
      this.cpgs$searchField.func_146203_f(80);
      this.cpgs$searchField.func_146180_a(this.cpgs$query);
      this.cpgs$updateSuggestion();
      this.cpgs$searchField.func_212954_a(var1x -> {
         this.cpgs$query = var1x == null ? "" : var1x;
         this.cpgs$updateSuggestion();
         this.scrollOffset = 0.0F;
         this.cpgs$initSkinList();
      });
      this.func_230480_a_(this.cpgs$searchField);
      this.cpgs$loadFavorites();
      FeaturedSkinCatalog.ensureLoaded();
      this.cpgs$featuredVersion = FeaturedSkinCatalog.version();
      byte var4 = 40;
      byte var5 = 4;
      byte var6 = 64;
      byte var7 = 52;
      byte var8 = 68;
      int var9 = var3 - 15;
      this.cpgs$allTabButton = new Button(var2, var9, var4, 16, new StringTextComponent("All"), var1x -> this.cpgs$selectTab(false, false, false));
      this.cpgs$featuredTabButton = new Button(
         var2 + var4 + var5, var9, var6, 16, new StringTextComponent("Featured"), var1x -> this.cpgs$selectTab(true, false, false)
      );
      this.cpgs$modelsTabButton = new Button(
         var2 + var4 + var5 + var6 + var5, var9, var7, 16, new StringTextComponent("Models"), var1x -> this.cpgs$selectTab(false, true, false)
      );
      this.cpgs$favoritesTabButton = new Button(
         var2 + var4 + var5 + var6 + var5 + var7 + var5, var9, var8, 16, new StringTextComponent("Favorites"), var1x -> this.cpgs$selectTab(false, false, true)
      );
      this.cpgs$favoriteButton = new Button(var2 + 218, var3 + 113, 20, 20, new StringTextComponent("♡"), var1x -> this.cpgs$toggleFavorite());
      this.cpgs$defaultButton = new Button(var2, var3 + 173, 99, 20, new StringTextComponent("Default"), var1x -> this.cpgs$selectDefaultSkin());
      this.cpgs$templateButton = new Button(var2 + 240, var9, 88, 16, new StringTextComponent("Gun Template"), var1x -> this.cpgs$downloadTemplate());
      this.func_230480_a_(this.cpgs$templateButton);
      this.func_230480_a_(this.cpgs$allTabButton);
      this.func_230480_a_(this.cpgs$featuredTabButton);
      this.func_230480_a_(this.cpgs$modelsTabButton);
      this.func_230480_a_(this.cpgs$favoritesTabButton);
      this.func_230480_a_(this.cpgs$favoriteButton);
      this.func_230480_a_(this.cpgs$defaultButton);
      this.cpgs$updateButtons();
   }

   @Inject(
      method = {"render"},
      at = {@At("RETURN")}
   )
   private void cpgs$renderSearchField(MatrixStack var1, int var2, int var3, float var4, CallbackInfo var5) {
      long var6 = FeaturedSkinCatalog.version();
      if (this.cpgs$featuredOnly && this.cpgs$featuredVersion != var6) {
         this.cpgs$featuredVersion = var6;
         this.scrollOffset = 0.0F;
         this.cpgs$initSkinList();
      }

      if (this.cpgs$searchField != null) {
         this.cpgs$searchField.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$allTabButton != null) {
         this.cpgs$allTabButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$featuredTabButton != null) {
         this.cpgs$featuredTabButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$modelsTabButton != null) {
         this.cpgs$modelsTabButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$favoritesTabButton != null) {
         this.cpgs$favoritesTabButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$favoriteButton != null) {
         this.cpgs$favoriteButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$defaultButton != null) {
         this.cpgs$defaultButton.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.cpgs$templateButton != null) {
         this.cpgs$templateButton.func_230430_a_(var1, var2, var3, var4);
      }
   }

   @Inject(
      method = {"mouseClicked"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cpgs$mouseClicked(double var1, double var3, int var5, CallbackInfoReturnable<Boolean> var6) {
      if (this.cpgs$searchField != null) {
         if (!this.cpgs$searchField.func_231047_b_(var1, var3)) {
            this.cpgs$searchField.func_146195_b(false);
            if (!this.cpgs$clickButton(this.cpgs$allTabButton, var1, var3, var5, var6)
               && !this.cpgs$clickButton(this.cpgs$featuredTabButton, var1, var3, var5, var6)
               && !this.cpgs$clickButton(this.cpgs$modelsTabButton, var1, var3, var5, var6)
               && !this.cpgs$clickButton(this.cpgs$favoritesTabButton, var1, var3, var5, var6)
               && !this.cpgs$clickButton(this.cpgs$favoriteButton, var1, var3, var5, var6)) {
               if (!this.cpgs$clickButton(this.cpgs$defaultButton, var1, var3, var5, var6)) {
                  this.cpgs$clickButton(this.cpgs$templateButton, var1, var3, var5, var6);
               }
            }
         } else {
            boolean var7 = this.cpgs$searchField.func_231044_a_(var1, var3, var5);
            this.func_231035_a_(this.cpgs$searchField);
            this.cpgs$searchField.func_146195_b(true);
            var6.setReturnValue(var7 || var5 == 0);
         }
      }
   }

   @Inject(
      method = {"keyPressed"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cpgs$keyPressed(int var1, int var2, int var3, CallbackInfoReturnable<Boolean> var4) {
      if (this.cpgs$searchField != null && this.cpgs$searchField.func_212955_f()) {
         if (var1 == 256) {
            this.cpgs$searchField.func_146195_b(false);
            var4.setReturnValue(Boolean.TRUE);
            return;
         }

         var4.setReturnValue(this.cpgs$searchField.func_231046_a_(var1, var2, var3));
      }
   }

   @Inject(
      method = {"charTyped"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cpgs$charTyped(char var1, int var2, CallbackInfoReturnable<Boolean> var3) {
      if (this.cpgs$searchField != null && this.cpgs$searchField.func_212955_f()) {
         var3.setReturnValue(this.cpgs$searchField.func_231042_a_(var1, var2));
      }
   }

   @Inject(
      method = {"initSkinList"},
      at = {@At("RETURN")},
      remap = false
   )
   private void cpgs$filterSkinList(CallbackInfo var1) {
      String var2 = this.cpgs$normalizedQuery();
      if (var2.isEmpty() && !this.cpgs$featuredOnly && !this.cpgs$favoritesOnly && !this.cpgs$modelsOnly) {
         SelectorSelectionHelper.syncCurrentSelection(this);
         this.cpgs$updateButtons();
      } else {
         this.func_231039_at__().removeIf(var0 -> var0 instanceof SkinEntryWidget);
         this.skinEntryList.clear();
         int var3 = 0;

         for (PortalGunSkin var5 : ClientSkinManager.getInstance().getSkinCatalog().values()) {
            if (ClientSkinManager.getInstance().playerHasSkin((UUID)null, var5.skin_id)
               && (!this.cpgs$featuredOnly || FeaturedSkinCatalog.isFeatured(var5.skin_id))
               && (!this.cpgs$favoritesOnly || this.cpgs$favorites.contains(var5.skin_id))
               && (!this.cpgs$modelsOnly || CustomModelManager.hasCustomModel(var5.skin_id))
               && this.cpgs$matches(var5, var2)
               && ClientSkinManager.getInstance().getSkinTexture(var5.skin_id) instanceof PortalGunAnimatedTexture) {
               SkinEntryWidget var6 = new SkinEntryWidget(
                  this.listRegion.x, this.listRegion.y + 30 * var3++, this.listRegion.width, 30, (SkinSelectorScreen)this, this.skinPreviewWidget, var5
               );
               this.skinEntryList.add(var6);
               this.func_230481_d_(var6);
            }
         }

         if (!this.skinEntryList.isEmpty() && !this.skinEntryList.contains(this.selectedSkin)) {
            this.selectEntry(this.skinEntryList.get(0), false);
         }

         SelectorSelectionHelper.syncCurrentSelection(this);
         this.cpgs$updateButtons();
      }
   }

   @Inject(
      method = {"selectEntry"},
      at = {@At("RETURN")},
      remap = false
   )
   private void cpgs$afterSelectEntry(SkinEntryWidget var1, boolean var2, CallbackInfo var3) {
      this.cpgs$updateButtons();
   }

   /** Edited guns in the custom guns folder show up as soon as this screen is opened. */
   @Inject(
      method = {"init"},
      at = {@At("HEAD")}
   )
   private void cpgs$loadCustomGuns(CallbackInfo info) {
      CustomGunFolder.syncInGame();
   }

   @Unique
   private void cpgs$downloadTemplate() {
      if (CustomGunFolder.saveTemplate()) {
         CustomGunFolder.syncInGame();
         this.cpgs$selectTab(false, false, false);
         this.cpgs$searchField.func_146180_a(CustomGunFolder.TEMPLATE_SKIN);
         this.cpgs$templateButton.func_238482_a_(new StringTextComponent("Saved!"));
         CustomGunFolder.open();
      } else {
         this.cpgs$templateButton.func_238482_a_(new StringTextComponent("Save failed"));
      }
   }

   @Unique
   private boolean cpgs$clickButton(Button var1, double var2, double var4, int var6, CallbackInfoReturnable<Boolean> var7) {
      if (var1 != null && var1.func_231044_a_(var2, var4, var6)) {
         var7.setReturnValue(Boolean.TRUE);
         return true;
      } else {
         return false;
      }
   }

   @Unique
   private void cpgs$selectTab(boolean var1, boolean var2, boolean var3) {
      this.cpgs$featuredOnly = var1;
      this.cpgs$modelsOnly = var2;
      this.cpgs$favoritesOnly = var3;
      this.cpgs$clearSearch();
      this.scrollOffset = 0.0F;
      this.cpgs$initSkinList();
      SelectorSelectionHelper.syncCurrentSelection(this);
      this.cpgs$updateButtons();
   }

   @Unique
   private String cpgs$normalizedQuery() {
      return this.cpgs$query == null ? "" : this.cpgs$query.trim().toLowerCase(Locale.ROOT);
   }

   @Unique
   private void cpgs$updateSuggestion() {
      if (this.cpgs$searchField != null) {
         this.cpgs$searchField.func_195612_c(this.cpgs$query != null && !this.cpgs$query.isEmpty() ? "" : "Search");
      }
   }

   @Unique
   private void cpgs$clearSearch() {
      this.cpgs$query = "";
      if (this.cpgs$searchField != null) {
         this.cpgs$searchField.func_146180_a("");
      }

      this.cpgs$updateSuggestion();
   }

   @Unique
   private void cpgs$toggleFavorite() {
      if (this.selectedSkin != null && this.selectedSkin.getSkin() != null) {
         String var1 = this.selectedSkin.getSkin().skin_id;
         if (this.cpgs$favorites.contains(var1)) {
            this.cpgs$favorites.remove(var1);
         } else {
            this.cpgs$favorites.add(var1);
         }

         this.cpgs$saveFavorites();
         if (this.cpgs$favoritesOnly) {
            this.scrollOffset = 0.0F;
            this.cpgs$initSkinList();
         }

         this.cpgs$updateButtons();
      }
   }

   @Unique
   private void cpgs$selectDefaultSkin() {
      ClientSkinManager var1 = ClientSkinManager.getInstance();
      String var2 = var1.getSkinDefinition("Default") != null ? "Default" : "default";
      this.cpgs$featuredOnly = false;
      this.cpgs$favoritesOnly = false;
      this.cpgs$modelsOnly = false;
      this.cpgs$clearSearch();
      this.scrollOffset = 0.0F;
      this.cpgs$initSkinList();
      var1.onSkinSelected(var2, 0);

      for (SkinEntryWidget var4 : this.skinEntryList) {
         if (var4.getSkin() != null && var2.equals(var4.getSkin().skin_id)) {
            this.selectEntry(var4, false);
            break;
         }
      }

      this.cpgs$updateButtons();
   }

   @Unique
   private void cpgs$updateButtons() {
      if (this.cpgs$allTabButton != null) {
         this.cpgs$allTabButton.func_238482_a_(new StringTextComponent("All"));
      }

      if (this.cpgs$featuredTabButton != null) {
         this.cpgs$featuredTabButton.func_238482_a_(new StringTextComponent("Featured"));
      }

      if (this.cpgs$modelsTabButton != null) {
         this.cpgs$modelsTabButton.func_238482_a_(new StringTextComponent("Models"));
      }

      if (this.cpgs$favoritesTabButton != null) {
         this.cpgs$favoritesTabButton.func_238482_a_(new StringTextComponent("Favorites"));
      }

      if (this.cpgs$favoriteButton != null) {
         boolean var1 = this.selectedSkin != null && this.selectedSkin.getSkin() != null;
         this.cpgs$favoriteButton.field_230693_o_ = var1;
         if (var1 && this.cpgs$favorites.contains(this.selectedSkin.getSkin().skin_id)) {
            this.cpgs$favoriteButton.func_238482_a_(new StringTextComponent("♥"));
         } else {
            this.cpgs$favoriteButton.func_238482_a_(new StringTextComponent("♡"));
         }
      }
   }

   @Unique
   private void cpgs$loadFavorites() {
      if (!this.cpgs$favoritesLoaded) {
         this.cpgs$favoritesLoaded = true;
         File var1 = this.cpgs$favoritesFile();
         if (var1.isFile()) {
            try {
               for (String var3 : Files.readAllLines(var1.toPath(), StandardCharsets.UTF_8)) {
                  String var4 = var3.trim();
                  if (!var4.isEmpty()) {
                     this.cpgs$favorites.add(var4);
                  }
               }
            } catch (IOException var5) {
            }
         }
      }
   }

   @Unique
   private void cpgs$saveFavorites() {
      File var1 = this.cpgs$favoritesFile();
      File var2 = var1.getParentFile();
      if (var2 != null) {
         var2.mkdirs();
      }

      try {
         Files.write(var1.toPath(), new ArrayList<>(this.cpgs$favorites), StandardCharsets.UTF_8);
      } catch (IOException var4) {
      }
   }

   @Unique
   private File cpgs$favoritesFile() {
      return new File(new File(Minecraft.func_71410_x().field_71412_D, "portalmod"), "skin_search_favorites.txt");
   }

   @Unique
   private boolean cpgs$matches(PortalGunSkin var1, String var2) {
      return var2.isEmpty() || this.cpgs$contains(var1.skin_id, var2) || this.cpgs$contains(var1.name, var2) || this.cpgs$contains(var1.description, var2);
   }

   @Unique
   private boolean cpgs$contains(String var1, String var2) {
      return var1 != null && var1.toLowerCase(Locale.ROOT).contains(var2);
   }
}
