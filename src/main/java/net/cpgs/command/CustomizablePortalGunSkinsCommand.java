package net.cpgs.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.command.ISuggestionProvider;
import net.minecraft.command.arguments.EntityArgument;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.network.PacketDistributor;
import net.portalmod.common.sorted.portalgun.skins.SSetPlayerSkinPacket;
import net.portalmod.common.sorted.portalgun.skins.ServerSkinManager;
import net.portalmod.core.init.PacketInit;

@EventBusSubscriber(
   modid = "customizableportalgunskins",
   bus = Bus.FORGE
)
public final class CustomizablePortalGunSkinsCommand {
   private static final Set<String> EXCLUSIVE_SKINS = new HashSet<>(
      Arrays.asList(
         "tintable", "birthday", "booster", "supporter", "translator", "contributor", "playtester", "brick", "potatos", "redacted", "gelocity", "developer"
      )
   );

   private CustomizablePortalGunSkinsCommand() {
   }

   @SubscribeEvent
   public static void onRegisterCommands(RegisterCommandsEvent var0) {
      register(var0.getDispatcher());
   }

   public static void register(CommandDispatcher<CommandSource> var0) {
      var0.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.func_197057_a("customizableportalgunskins").requires(var0x -> var0x.func_197034_c(2)))
            .then(
               Commands.func_197056_a("targets", EntityArgument.func_197094_d())
                  .then(
                     Commands.func_197056_a("skin_id", StringArgumentType.word())
                        .suggests(CustomizablePortalGunSkinsCommand::suggestSkins)
                        .executes(var0x -> setSkin(var0x, EntityArgument.func_197090_e(var0x, "targets"), StringArgumentType.getString(var0x, "skin_id")))
                  )
            )
      );
   }

   private static int setSkin(CommandContext<CommandSource> var0, Collection<ServerPlayerEntity> var1, String var2) throws CommandSyntaxException {
      String var3 = var2 == null ? "" : var2.trim();
      if (var3.isEmpty()) {
         throw error("Missing portal gun skin id.");
      } else if (isExclusive(var3)) {
         throw error("PortalMod exclusive gun skins cannot be set with this command.");
      } else {
         ServerSkinManager var4 = ServerSkinManager.getInstance();

         for (ServerPlayerEntity var6 : var1) {
            var4.setSkinAndTintForPlayer(var6.func_110124_au(), var3, 0);
            PacketInit.INSTANCE.send(PacketDistributor.ALL.noArg(), new SSetPlayerSkinPacket(var6.func_110124_au(), var3, 0));
         }

         ((CommandSource)var0.getSource())
            .func_197030_a(new StringTextComponent("Set portal gun skin '" + var3 + "' for " + var1.size() + " player(s)."), true);
         return var1.size();
      }
   }

   private static CompletableFuture<Suggestions> suggestSkins(CommandContext<CommandSource> var0, SuggestionsBuilder var1) {
      ServerSkinManager var2 = ServerSkinManager.getInstance();
      ensureSkinCatalogLoaded(var2);
      Stream var3 = var2.getSkinCatalog().keySet().stream().filter(var0x -> var0x != null && !isExclusive(var0x));
      return ISuggestionProvider.func_197013_a(var3, var1);
   }

   private static boolean isExclusive(String var0) {
      return EXCLUSIVE_SKINS.contains(var0.toLowerCase(Locale.ROOT));
   }

   private static CommandSyntaxException error(String var0) {
      return new SimpleCommandExceptionType(new StringTextComponent(var0)).create();
   }

   private static void ensureSkinCatalogLoaded(ServerSkinManager var0) {
      if (var0.getSkinCatalog().size() <= 1) {
         try {
            Method var1 = var0.getClass().getSuperclass().getDeclaredMethod("loadSkinCatalog");
            var1.setAccessible(true);
            var1.invoke(var0);
         } catch (Throwable var2) {
         }
      }
   }
}
