package net.cpgs.relay;

import java.awt.Color;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.cpgs.anim.GunSliders;
import net.cpgs.anim.GunToggles;
import net.cpgs.anim.OscillatingTintState;
import net.cpgs.config.PortalColorOverrideSettings;
import net.cpgs.official.OfficialSkinCatalog;
import net.cpgs.portal.PortalSkinCatalog;
import net.cpgs.portal.PortalSkinDefinition;
import net.cpgs.portal.PortalSkinSettings;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.Colour;

public final class RelaySkinSync {
   private static final long RECONNECT_DELAY_MS = 10000L;
   private static final long REMOTE_EXPIRY_MS = 600000L;
   private static final long REMOTE_SHOT_EXPIRY_MS = 15000L;
   private static final double REMOTE_SHOT_MATCH_DISTANCE_SQUARED = 4.0;
   private static final long HELD_GUN_CACHE_MS = 500L;
   private static final Map<UUID, RelaySkinSync.RemoteSkin> REMOTE_SKINS = new ConcurrentHashMap<>();
   private static final Map<UUID, RelaySkinSync.RemotePortalColors> REMOTE_PORTAL_COLORS = new ConcurrentHashMap<>();
   private static final Map<UUID, RelaySkinSync.RemotePortalSkins> REMOTE_PORTAL_SKINS = new ConcurrentHashMap<>();
   private static final Map<UUID, RelaySkinSync.RemotePortalShot> REMOTE_PORTAL_SHOTS = new ConcurrentHashMap<>();
   private static final Map<String, RelayWebSocket> SOCKETS = new ConcurrentHashMap<>();
   private static final Map<String, RelaySkinSync.RenderOnlySkin> RENDER_ONLY_SKINS = createRenderOnlySkins();
   private static final Set<UUID> LOCAL_GUN_UUIDS = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final Set<String> CONNECTING_ROOMS = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final ThreadLocal<UUID> RENDERED_GUN_UUID = new ThreadLocal<>();
   private static volatile Set<String> connectedRooms;
   private static volatile long lastConnectAttempt;
   private static volatile String localSkin;
   private static volatile String lockedSkin;
   private static volatile int lockedTint;
   private static volatile int localTint;
   private static volatile UUID cachedHeldGunUuid;
   private static volatile long cachedHeldGunUuidAt;

   /** The toggles of the own gun, null if it has none. */
   private static volatile Integer localToggles;
   private static volatile String localTogglesSkin;
   private static volatile String localSliders;
   private static volatile String localSlidersSkin;
   private static long slidersSent;

   private RelaySkinSync() {
   }

   /** Called every tick. Only changes are sent, and not all of them while a slider is being moved. */
   public static void setLocalSliders(String skin, String values) {
      long now = System.currentTimeMillis();
      if ((!Objects.equals(skin, localSlidersSkin) || !Objects.equals(values, localSliders)) && now - slidersSent > 400L) {
         slidersSent = now;
         localSlidersSkin = skin;
         localSliders = values;
         if (values != null) {
            ensureConnected();
            sendLocalSelection();
         }
      }
   }

   /** Called every tick with the look locked to the gun in the hand, or null. Others see that one instead of the selected skin. */
   public static void setLocalLock(String skin, int tint) {
      if (!Objects.equals(skin, lockedSkin) || tint != lockedTint) {
         lockedSkin = skin;
         lockedTint = tint;
         ensureConnected();
         sendLocalSelection();
      }
   }

   /** Called every tick. Only changes are sent. */
   public static void setLocalToggles(String skin, Integer mask) {
      if (!Objects.equals(skin, localTogglesSkin) || !Objects.equals(mask, localToggles)) {
         localTogglesSkin = skin;
         localToggles = mask;
         if (mask != null) {
            ensureConnected();
            sendLocalSelection();
         }
      }
   }

   public static void onClientLogin() {
      GunToggles.forgetEveryone();
      GunSliders.forgetEveryone();
      REMOTE_SKINS.clear();
      REMOTE_PORTAL_COLORS.clear();
      REMOTE_PORTAL_SKINS.clear();
      REMOTE_PORTAL_SHOTS.clear();
      LOCAL_GUN_UUIDS.clear();
      readCurrentSelection();
      ensureConnected();
      sendLocalPortalColors();
      sendLocalSelection();
   }

   public static void onLocalSkinSelected(String var0, int var1) {
      if (var0 != null && !var0.trim().isEmpty()) {
         localSkin = var0;
         localTint = var1;
         readCurrentSelection();
         ensureConnected();
         sendLocalPortalColors();
         sendLocalSelection();
      }
   }

   public static void onLocalPortalColorsChanged() {
      ensureConnected();
      sendLocalPortalColors();
      sendLocalSelection();
   }

   public static void onLocalPortalGunUsed() {
      rememberLocalGun(currentHeldGunUuid());
      ensureConnected();
      sendLocalPortalColors();
      sendLocalSelection();
   }

   public static void onLocalPortalShot(PortalEnd var0, Object var1) {
      rememberLocalGun(currentHeldGunUuid());
      ensureConnected();
      sendLocalPortalShot(var0, var1);
      sendLocalPortalColors();
      sendLocalSelection();
   }

   public static void beginPortalGunItemRender(ItemStack var0) {
      RENDERED_GUN_UUID.set(gunUuid(var0));
   }

   public static void endPortalGunItemRender() {
      RENDERED_GUN_UUID.remove();
   }

   public static boolean hasRenderedPortalGunOverlay() {
      UUID var0 = RENDERED_GUN_UUID.get();
      return hasPortalGunOverlay(var0);
   }

   public static Integer getRenderedPortalGunLeftRgb(CompoundNBT var0) {
      PortalEnd var1 = "Left".equals(nbtString(var0, "Locked", "None")) ? PortalEnd.SECONDARY : PortalEnd.PRIMARY;
      return getRenderedPortalGunRgb(var1);
   }

   public static Integer getRenderedPortalGunRightRgb(CompoundNBT var0) {
      PortalEnd var1 = "Right".equals(nbtString(var0, "Locked", "None")) ? PortalEnd.PRIMARY : PortalEnd.SECONDARY;
      return getRenderedPortalGunRgb(var1);
   }

   private static Integer getRenderedPortalGunRgb(PortalEnd var0) {
      UUID var1 = RENDERED_GUN_UUID.get();
      Integer var2 = getPortalRgb(var1, var0, !isRelayActive());
      return var2 == null && var1 == null && !isRelayActive() ? localPortalRgb(var0) : var2;
   }

   public static Integer getPortalGunItemLayerRgb(ItemStack var0, int var1) {
      if (var1 != 0) {
         return null;
      } else {
         CompoundNBT var2 = itemTag(var0);
         if (var2 != null && nbtContains(var2, "color")) {
            byte var3 = nbtByte(var2, "color", (byte)0);
            if (var3 == 1) {
               return getPortalGunItemRgb(var0, PortalEnd.PRIMARY);
            } else {
               return var3 == 2 ? getPortalGunItemRgb(var0, PortalEnd.SECONDARY) : null;
            }
         } else {
            return null;
         }
      }
   }

   private static Integer getPortalGunItemRgb(ItemStack var0, PortalEnd var1) {
      return getPortalRgb(gunUuid(var0), var1, !isRelayActive());
   }

   public static Color getPortalColor(PortalEntity var0) {
      Integer var1 = getPortalRgb(var0);
      return var1 == null ? null : new Color(var1);
   }

   public static Color getRemoteFailParticleColor(String var0, Vec3 var1) {
      Integer var2 = getRemoteShotRgb(var1);
      if (var2 != null) {
         return new Color(var2);
      } else {
         Integer var3 = inferRemoteFailParticleRgb(var0, var1);
         return var3 == null ? null : new Color(var3);
      }
   }

   public static Integer getLocalPortalRgb(PortalEnd var0) {
      return localPortalRgb(var0);
   }

   public static int getPortalRgb(PortalEntity var0, int var1) {
      Integer var2 = getPortalRgb(var0);
      return var2 == null ? var1 : var2;
   }

   public static boolean hasPortalOverlay(PortalEntity var0) {
      return getPortalRgb(var0) != null;
   }

   public static PortalSkinDefinition getPortalSkinDefinition(PortalEntity var0) {
      if (var0 == null) {
         return null;
      } else {
         PortalEnd var1 = var0.getEnd();
         if (var1 != PortalEnd.PRIMARY && var1 != PortalEnd.SECONDARY) {
            return null;
         } else {
            UUID var2 = null;

            try {
               var2 = var0.getGunUUID();
            } catch (Throwable var4) {
            }

            return getPortalSkinDefinition(var2, var1, !isRelayActive());
         }
      }
   }

   public static String getSkinForPlayer(UUID var0) {
      if (var0 != null && !var0.equals(ownUuid())) {
         ensureConnected();
         purgeExpired();
         RelaySkinSync.RemoteSkin var1 = REMOTE_SKINS.get(var0);
         if (var1 == null) {
            return null;
         } else {
            return !canRenderSkin(var1.skinId, true) ? null : var1.skinId;
         }
      } else {
         return null;
      }
   }

   public static Integer getTintForPlayer(UUID var0, String var1) {
      if (var0 != null && !var0.equals(ownUuid())) {
         ensureConnected();
         purgeExpired();
         RelaySkinSync.RemoteSkin var2 = REMOTE_SKINS.get(var0);
         if (var2 == null || !var2.skinId.equals(var1)) {
            return null;
         } else {
            return !canRenderSkin(var1, true) ? 0 : !isSkinTintable(var1) ? 0 : var2.tint;
         }
      } else {
         return null;
      }
   }

   public static Colour getAnimatedTintForRenderingOwner(UUID var0, String var1, Colour var2) {
      if (var1 != null && var2 != null) {
         UUID var3 = ownUuid();
         if (var0 != null && !var0.equals(var3)) {
            ensureConnected();
            purgeExpired();
            RelaySkinSync.RemoteSkin var4 = REMOTE_SKINS.get(var0);
            if (var4 != null && var4.skinId.equals(var1)) {
               return !var4.hasAnimatedTint() ? var2 : animatedTint(var4.tintStart, var4.tintEnd, var4.tintCycleMs, var2);
            } else {
               return var2;
            }
         } else {
            return OscillatingTintState.animatedTint(var1, var2);
         }
      } else {
         return var2;
      }
   }

   public static Boolean getRenderOnlyTintable(String var0) {
      if (!isRenderOnlySkin(var0)) {
         return null;
      } else if (!canRenderSkin(var0, true)) {
         return null;
      } else {
         RelaySkinSync.RenderOnlySkin var1 = RENDER_ONLY_SKINS.get(var0);
         return var1 != null && var1.tintable;
      }
   }

   private static Integer getPortalRgb(PortalEntity var0) {
      if (var0 == null) {
         return null;
      } else {
         PortalEnd var1 = var0.getEnd();
         if (var1 != PortalEnd.PRIMARY && var1 != PortalEnd.SECONDARY) {
            return null;
         } else {
            UUID var2 = null;

            try {
               var2 = var0.getGunUUID();
            } catch (Throwable var4) {
            }

            return getPortalRgb(var2, var1, !isRelayActive());
         }
      }
   }

   private static Integer getPortalRgb(UUID var0, PortalEnd var1, boolean var2) {
      if (var1 != PortalEnd.PRIMARY && var1 != PortalEnd.SECONDARY) {
         return null;
      } else {
         if (var0 != null) {
            UUID var3 = currentHeldGunUuid();
            if (var0.equals(var3)) {
               rememberLocalGun(var0);
            }

            if (LOCAL_GUN_UUIDS.contains(var0)) {
               return localPortalRgb(var1);
            }

            RelaySkinSync.RemotePortalColors var4 = REMOTE_PORTAL_COLORS.get(var0);
            if (var4 != null) {
               if (var4.isExpired()) {
                  REMOTE_PORTAL_COLORS.remove(var0);
                  REMOTE_PORTAL_SKINS.remove(var0);
                  return null;
               }

               Integer var5 = remotePortalSkinRgb(var0, var1);
               return var5 == null ? var4.rgb(var1) : var5;
            }
         }

         return var2 ? localPortalRgb(var1) : null;
      }
   }

   private static boolean hasPortalGunOverlay(UUID var0) {
      if (var0 != null) {
         UUID var1 = currentHeldGunUuid();
         if (var0.equals(var1)) {
            rememberLocalGun(var0);
         }

         if (LOCAL_GUN_UUIDS.contains(var0)) {
            return PortalColorOverrideSettings.isEnabled();
         }

         RelaySkinSync.RemotePortalColors var2 = REMOTE_PORTAL_COLORS.get(var0);
         if (var2 != null) {
            if (var2.isExpired()) {
               REMOTE_PORTAL_COLORS.remove(var0);
               REMOTE_PORTAL_SKINS.remove(var0);
               return false;
            }

            return true;
         }
      }

      return !isRelayActive() && PortalColorOverrideSettings.isEnabled();
   }

   private static synchronized void ensureConnected() {
      if (!RelaySettings.isEnabled()) {
         disconnect();
      } else {
         Set<String> var0 = RelayRoom.currentRooms();
         if (var0 != null && !var0.isEmpty()) {
            if (connectedRooms == null || !connectedRooms.equals(var0)) {
               REMOTE_SKINS.clear();
               REMOTE_PORTAL_COLORS.clear();
               REMOTE_PORTAL_SKINS.clear();
               REMOTE_PORTAL_SHOTS.clear();
               closeRoomsNotIn(var0);
               connectedRooms = var0;
            }

            long var1 = System.currentTimeMillis();
            if (var1 - lastConnectAttempt >= 10000L) {
               lastConnectAttempt = var1;

               for (String var4 : var0) {
                  if (!SOCKETS.containsKey(var4) && !CONNECTING_ROOMS.contains(var4)) {
                     connectRoom(var4);
                  }
               }
            }
         } else {
            disconnect();
         }
      }
   }

   private static synchronized void disconnect() {
      connectedRooms = null;
      REMOTE_PORTAL_COLORS.clear();
      REMOTE_PORTAL_SKINS.clear();
      REMOTE_PORTAL_SHOTS.clear();
      CONNECTING_ROOMS.clear();

      for (RelayWebSocket var1 : SOCKETS.values()) {
         if (var1 != null) {
            var1.close();
         }
      }

      SOCKETS.clear();
   }

   private static void closeRoomsNotIn(Set<String> var0) {
      for (String var2 : new ArrayList<>(SOCKETS.keySet())) {
         if (!var0.contains(var2)) {
            RelayWebSocket var3 = SOCKETS.remove(var2);
            if (var3 != null) {
               var3.close();
            }
         }
      }

      for (String var5 : new ArrayList<>(CONNECTING_ROOMS)) {
         if (!var0.contains(var5)) {
            CONNECTING_ROOMS.remove(var5);
         }
      }
   }

   private static void connectRoom(final String var0) {
      try {
         CONNECTING_ROOMS.add(var0);
         URI var1 = RelayRoom.endpointForRoom(var0);
         final RelayWebSocket[] var2 = new RelayWebSocket[1];
         final RelayWebSocket var3 = new RelayWebSocket(var1, new RelayWebSocket.Listener() {
            @Override
            public void onOpen(RelayWebSocket var1) {
               RelaySkinSync.CONNECTING_ROOMS.remove(var0);
               Set var2x = RelaySkinSync.connectedRooms;
               if (var2x != null && var2x.contains(var0)) {
                  RelaySkinSync.SOCKETS.put(var0, var1);
                  RelaySkinSync.sendLocalPortalColors(var1);
                  RelaySkinSync.sendLocalSelection(var1);
               } else {
                  var1.close();
               }
            }

            @Override
            public void onMessage(String var1) {
               RelaySkinSync.handleMessage(var1);
            }

            @Override
            public void onClosed() {
               RelaySkinSync.CONNECTING_ROOMS.remove(var0);
               RelayWebSocket var1 = RelaySkinSync.SOCKETS.get(var0);
               if (var1 == var2[0]) {
                  RelaySkinSync.SOCKETS.remove(var0);
               }
            }
         });
         var2[0] = var3;
         Thread var4 = new Thread(new Runnable() {
            @Override
            public void run() {
               var3.run();
            }
         }, "CPGS Skin Relay " + var0);
         var4.setDaemon(true);
         var4.start();
      } catch (Throwable var51) {
         CONNECTING_ROOMS.remove(var0);
      }
   }

   private static void sendLocalSelection() {
      readCurrentSelection();

      for (RelayWebSocket var1 : SOCKETS.values()) {
         sendLocalSelection(var1);
      }
   }

   private static void sendLocalSelection(RelayWebSocket var0) {
      UUID var1 = ownUuid();
      String var2 = localSkin;
      if (var0 != null && var1 != null && var2 != null && !var2.trim().isEmpty()) {
         try {
            Integer toggles = localToggles;
            if (toggles != null && var2.equals(localTogglesSkin)) {
               var0.sendText(RelayJson.togglesMessage(var1, var2, toggles));
            }

            String sliders = localSliders;
            if (sliders != null && var2.equals(localSlidersSkin)) {
               var0.sendText(RelayJson.slidersMessage(var1, var2, sliders));
            }

            var0.sendText(RelayJson.skinMessage(var1, var2, localTint, localTint, localTintEnd(var2, localTint), localTintCycleMs()));
         } catch (Throwable var4) {
            var0.close();
         }
      }
   }

   private static void sendLocalPortalColors() {
      for (RelayWebSocket var1 : SOCKETS.values()) {
         sendLocalPortalColors(var1);
      }
   }

   private static void sendLocalPortalColors(RelayWebSocket var0) {
      UUID var1 = ownUuid();
      rememberLocalGun(currentHeldGunUuid());
      if (var0 != null && var1 != null && !LOCAL_GUN_UUIDS.isEmpty()) {
         boolean var2 = PortalColorOverrideSettings.isEnabled();
         int var3 = PortalColorOverrideSettings.getPrimaryRgb();
         int var4 = PortalColorOverrideSettings.getSecondaryRgb();

         for (UUID var6 : new ArrayList<>(LOCAL_GUN_UUIDS)) {
            try {
               var0.sendText(RelayJson.portalColorsMessage(var1, var6, var2, var3, var4));
               var0.sendText(RelayJson.portalSkinMessage(var1, var6, "p", PortalSkinSettings.getSkinId(PortalEnd.PRIMARY)));
               var0.sendText(RelayJson.portalSkinMessage(var1, var6, "s", PortalSkinSettings.getSkinId(PortalEnd.SECONDARY)));
            } catch (Throwable var8) {
               var0.close();
               return;
            }
         }
      }
   }

   private static void sendLocalPortalShot(PortalEnd var0, Object var1) {
      if (var0 == PortalEnd.PRIMARY || var0 == PortalEnd.SECONDARY) {
         UUID var2 = ownUuid();
         UUID var3 = currentHeldGunUuid();
         double[] var4 = shotLocation(var1);
         if (var2 != null && var3 != null && var4 != null) {
            rememberLocalGun(var3);
            String var5 = var0 == PortalEnd.PRIMARY ? "p" : "s";

            for (RelayWebSocket var7 : SOCKETS.values()) {
               try {
                  var7.sendText(RelayJson.portalShotMessage(var2, var3, var5, var4[0], var4[1], var4[2]));
               } catch (Throwable var9) {
                  var7.close();
               }
            }
         }
      }
   }

   private static void handleMessage(String var0) {
      String var1 = RelayJson.type(var0);
      if ("snapshot".equals(var1)) {
         for (String var3 : RelayJson.objects(var0)) {
            applyRelayObject(var3);
         }
      } else if ("skin".equals(var1)) {
         applyRelayObject(var0);
      } else if ("leave".equals(var1)) {
         UUID var4 = RelayJson.uuid(var0);
         if (var4 != null) {
            REMOTE_SKINS.remove(var4);
            GunToggles.forget(var4);
            GunSliders.forget(var4);
            removePortalColorsForOwner(var4);
         }
      }
   }

   private static void applyRelayObject(String var0) {
      String var1 = RelayJson.skinId(var0);
      RelayJson.TogglesPayload toggles = RelayJson.togglesPayload(var1);
      if (toggles != null) {
         if (!toggles.ownerUuid.equals(ownUuid())) {
            GunToggles.onRemote(toggles.ownerUuid, toggles.skinId, toggles.mask);
         }

         return;
      }

      Object[] sliders = RelayJson.slidersPayload(var1);
      if (sliders != null) {
         if (!sliders[0].equals(ownUuid())) {
            GunSliders.onRemote((UUID)sliders[0], (String)sliders[2], (String)sliders[1]);
         }

         return;
      }

      RelayJson.PortalShotPayload var2 = RelayJson.portalShotPayload(var1);
      if (var2 != null) {
         applyPortalShot(var2);
      } else {
         RelayJson.PortalSkinPayload var3 = RelayJson.portalSkinPayload(var1);
         if (var3 != null) {
            applyPortalSkin(var3);
         } else {
            RelayJson.PortalColorsPayload var4 = RelayJson.portalColorsPayload(var1);
            if (var4 != null) {
               applyPortalColors(var4);
            } else {
               applySkinObject(var0);
            }
         }
      }
   }

   private static void applySkinObject(String var0) {
      UUID var1 = RelayJson.uuid(var0);
      String var2 = RelayJson.skinId(var0);
      if (var1 != null && var2 != null && !var2.trim().isEmpty() && !var1.equals(ownUuid())) {
         if (!canRenderSkin(var2, false)) {
            REMOTE_SKINS.remove(var1);
         } else {
            Integer var3 = RelayJson.tint(var0);
            Integer var4 = RelayJson.tintStart(var0);
            Integer var5 = RelayJson.tintEnd(var0);
            Integer var6 = RelayJson.tintCycleMs(var0);
            int var7 = var4 == null ? (var3 == null ? 0 : var3) : var4;
            int var8 = var5 == null ? var7 : var5;
            int var9 = var6 == null ? 0 : var6;
            REMOTE_SKINS.put(var1, new RelaySkinSync.RemoteSkin(var2, var3 == null ? var7 : var3, var7, var8, var9));
         }
      }
   }

   private static void applyPortalColors(RelayJson.PortalColorsPayload var0) {
      UUID var1 = ownUuid();
      if (!var0.ownerUuid.equals(var1)) {
         if (!var0.enabled) {
            REMOTE_PORTAL_COLORS.remove(var0.gunUuid);
            REMOTE_PORTAL_SKINS.remove(var0.gunUuid);
         } else {
            REMOTE_PORTAL_COLORS.put(var0.gunUuid, new RelaySkinSync.RemotePortalColors(var0.ownerUuid, var0.primaryRgb, var0.secondaryRgb));
         }
      }
   }

   private static void applyPortalSkin(RelayJson.PortalSkinPayload var0) {
      UUID var1 = ownUuid();
      if (!var0.ownerUuid.equals(var1)) {
         PortalEnd var2 = "p".equals(var0.end) ? PortalEnd.PRIMARY : PortalEnd.SECONDARY;
         RelaySkinSync.RemotePortalSkins var3 = REMOTE_PORTAL_SKINS.get(var0.gunUuid);
         if (var3 == null || var3.isExpired()) {
            var3 = new RelaySkinSync.RemotePortalSkins(var0.ownerUuid);
            REMOTE_PORTAL_SKINS.put(var0.gunUuid, var3);
         }

         var3.set(var2, var0.portalSkinId);
      }
   }

   private static void applyPortalShot(RelayJson.PortalShotPayload var0) {
      UUID var1 = ownUuid();
      if (!var0.ownerUuid.equals(var1)) {
         PortalEnd var2 = "p".equals(var0.end) ? PortalEnd.PRIMARY : PortalEnd.SECONDARY;
         REMOTE_PORTAL_SHOTS.put(var0.gunUuid, new RelaySkinSync.RemotePortalShot(var0.ownerUuid, var0.gunUuid, var2, var0.x, var0.y, var0.z));
      }
   }

   private static void purgeExpired() {
      long var0 = System.currentTimeMillis() - 600000L;
      Iterator var2 = REMOTE_SKINS.entrySet().iterator();

      while (var2.hasNext()) {
         Entry var3 = (Entry)var2.next();
         if (((RelaySkinSync.RemoteSkin)var3.getValue()).updatedAt < var0) {
            var2.remove();
         }
      }

      Iterator var6 = REMOTE_PORTAL_COLORS.entrySet().iterator();

      while (var6.hasNext()) {
         Entry var4 = (Entry)var6.next();
         if (((RelaySkinSync.RemotePortalColors)var4.getValue()).updatedAt < var0) {
            var6.remove();
         }
      }

      Iterator var7 = REMOTE_PORTAL_SKINS.entrySet().iterator();

      while (var7.hasNext()) {
         Entry var5 = (Entry)var7.next();
         if (((RelaySkinSync.RemotePortalSkins)var5.getValue()).updatedAt < var0) {
            var7.remove();
         }
      }

      purgeExpiredRemoteShots();
   }

   private static Integer localPortalRgb(PortalEnd var0) {
      if (!PortalColorOverrideSettings.isEnabledFor(var0)) {
         return null;
      } else {
         int var1 = PortalSkinCatalog.localAnimatedRgb(var0);
         return var1 >= 0 ? var1 : PortalColorOverrideSettings.getRgb(var0, 16777215);
      }
   }

   private static PortalSkinDefinition getPortalSkinDefinition(UUID var0, PortalEnd var1, boolean var2) {
      if (var1 != PortalEnd.PRIMARY && var1 != PortalEnd.SECONDARY) {
         return null;
      } else {
         if (var0 != null) {
            UUID var3 = currentHeldGunUuid();
            if (var0.equals(var3)) {
               rememberLocalGun(var0);
            }

            if (LOCAL_GUN_UUIDS.contains(var0)) {
               return localPortalSkin(var1);
            }

            RelaySkinSync.RemotePortalColors var4 = REMOTE_PORTAL_COLORS.get(var0);
            if (var4 != null) {
               if (var4.isExpired()) {
                  REMOTE_PORTAL_COLORS.remove(var0);
                  REMOTE_PORTAL_SKINS.remove(var0);
                  return null;
               }

               return remotePortalSkin(var0, var1);
            }
         }

         return var2 ? localPortalSkin(var1) : null;
      }
   }

   private static PortalSkinDefinition localPortalSkin(PortalEnd var0) {
      if (!PortalColorOverrideSettings.isEnabledFor(var0)) {
         return null;
      } else {
         String var1 = PortalSkinSettings.getSkinId(var0);
         return var1 != null && !var1.isEmpty() ? PortalSkinCatalog.get(var1) : null;
      }
   }

   private static PortalSkinDefinition remotePortalSkin(UUID var0, PortalEnd var1) {
      RelaySkinSync.RemotePortalSkins var2 = REMOTE_PORTAL_SKINS.get(var0);
      if (var2 == null) {
         return null;
      } else if (var2.isExpired()) {
         REMOTE_PORTAL_SKINS.remove(var0);
         return null;
      } else {
         String var3 = var2.get(var1);
         return var3 != null && !var3.isEmpty() ? PortalSkinCatalog.get(var3) : null;
      }
   }

   private static Integer remotePortalSkinRgb(UUID var0, PortalEnd var1) {
      PortalSkinDefinition var2 = remotePortalSkin(var0, var1);
      return var2 == null ? null : var2.colorAt(System.currentTimeMillis());
   }

   private static Integer getRemoteShotRgb(Vec3 var0) {
      if (var0 == null) {
         return null;
      } else {
         purgeExpiredRemoteShots();
         RelaySkinSync.RemotePortalShot var1 = null;
         double var2 = 4.0;

         for (RelaySkinSync.RemotePortalShot var5 : REMOTE_PORTAL_SHOTS.values()) {
            double var6 = var5.distanceSquared(var0);
            if (var6 <= var2 && (var1 == null || var6 < var2 || var5.updatedAt > var1.updatedAt)) {
               var1 = var5;
               var2 = var6;
            }
         }

         return var1 == null ? null : getPortalRgb(var1.gunUuid, var1.end, false);
      }
   }

   private static Integer inferRemoteFailParticleRgb(String var0, Vec3 var1) {
      if (var1 == null) {
         return null;
      } else {
         RelaySkinSync.Candidate var2 = null;

         for (Object var4 : clientPlayers()) {
            if (!isOwnPlayer(var4)) {
               ItemStack var5 = playerMainHandItem(var4);
               UUID var6 = gunUuid(var5);
               if (var6 != null) {
                  PortalEnd var7 = inferEndFromHue(var5, var0);
                  if (var7 != null) {
                     Integer var8 = getPortalRgb(var6, var7, false);
                     if (var8 != null) {
                        double var9 = distanceSquaredToEye(var4, var1);
                        if (var2 == null || var9 < var2.distanceSquared) {
                           var2 = new RelaySkinSync.Candidate(var8, var9);
                        }
                     }
                  }
               }
            }
         }

         return var2 == null ? null : var2.rgb;
      }
   }

   private static void purgeExpiredRemoteShots() {
      long var0 = System.currentTimeMillis() - 15000L;
      Iterator var2 = REMOTE_PORTAL_SHOTS.entrySet().iterator();

      while (var2.hasNext()) {
         Entry var3 = (Entry)var2.next();
         if (((RelaySkinSync.RemotePortalShot)var3.getValue()).updatedAt < var0) {
            var2.remove();
         }
      }
   }

   private static List<?> clientPlayers() {
      try {
         Object var0 = minecraft();
         Object var1 = getFieldValue(var0, "field_71441_e", "level");
         Object var2 = invokeNoArgs(var1, "players");
         if (var2 instanceof List) {
            return (List<?>)var2;
         }
      } catch (Throwable var3) {
      }

      return Collections.emptyList();
   }

   private static boolean isOwnPlayer(Object var0) {
      try {
         Object var1 = minecraft();
         Object var2 = getFieldValue(var1, "field_71439_g", "player");
         return var0 == var2;
      } catch (Throwable var31) {
         return false;
      }
   }

   private static ItemStack playerMainHandItem(Object var0) {
      try {
         Object var1 = invokeNoArgs(var0, "func_184614_ca", "getMainHandItem");
         return var1 instanceof ItemStack ? (ItemStack)var1 : null;
      } catch (Throwable var21) {
         return null;
      }
   }

   private static double distanceSquaredToEye(Object var0, Vec3 var1) {
      try {
         Object var2 = invokeOneArg(var0, 0.0F, "getEyePosition", "func_174824_e");
         double var3 = readCoordinate(var2, "x", "field_72450_a", "x", "func_82615_a") - var1.x;
         double var5 = readCoordinate(var2, "y", "field_72448_b", "y", "func_82617_b") - var1.y;
         double var7 = readCoordinate(var2, "z", "field_72449_c", "z", "func_82616_c") - var1.z;
         return var3 * var3 + var5 * var5 + var7 * var7;
      } catch (Throwable var91) {
         return Double.MAX_VALUE;
      }
   }

   private static PortalEnd inferEndFromHue(ItemStack var0, String var1) {
      if (var0 != null && var1 != null) {
         CompoundNBT var2 = itemTag(var0);
         if (var2 == null) {
            return null;
         } else {
            String var3 = nbtContains(var2, "LeftColor") ? nbtString(var2, "LeftColor", "blue") : "blue";
            String var4 = nbtContains(var2, "RightColor") ? nbtString(var2, "RightColor", "orange") : "orange";
            if (var1.equals(var3) && !isLocked(var2, "Left")) {
               return PortalEnd.PRIMARY;
            } else {
               return var1.equals(var4) && !isLocked(var2, "Right") ? PortalEnd.SECONDARY : null;
            }
         }
      } else {
         return null;
      }
   }

   private static boolean isLocked(CompoundNBT var0, String var1) {
      return nbtContains(var0, "Locked") && var1.equals(nbtString(var0, "Locked", "None"));
   }

   private static boolean isRelayActive() {
      Set var0 = connectedRooms;
      return var0 != null && !var0.isEmpty();
   }

   private static void rememberLocalGun(UUID var0) {
      if (var0 != null) {
         LOCAL_GUN_UUIDS.add(var0);
      }
   }

   private static UUID currentHeldGunUuid() {
      long var0 = System.currentTimeMillis();
      if (var0 - cachedHeldGunUuidAt < 500L) {
         return cachedHeldGunUuid;
      } else {
         UUID var2 = readCurrentHeldGunUuid();
         cachedHeldGunUuid = var2;
         cachedHeldGunUuidAt = var0;
         rememberLocalGun(var2);
         return var2;
      }
   }

   private static UUID readCurrentHeldGunUuid() {
      try {
         Object var0 = minecraft();
         if (var0 == null) {
            return null;
         } else {
            Object var1 = getFieldValue(var0, "field_71439_g", "player");
            if (var1 == null) {
               return null;
            } else {
               Object var2 = invokeNoArgs(var1, "func_184614_ca", "getMainHandItem");
               return var2 instanceof ItemStack ? gunUuid((ItemStack)var2) : null;
            }
         }
      } catch (Throwable var31) {
         return null;
      }
   }

   private static UUID gunUuid(ItemStack var0) {
      try {
         if (var0 == null) {
            return null;
         } else {
            Optional var1 = PortalGun.getUUID(var0);
            return var1.isPresent() ? (UUID)var1.get() : null;
         }
      } catch (Throwable var21) {
         return null;
      }
   }

   private static CompoundNBT itemTag(ItemStack var0) {
      try {
         if (var0 == null) {
            return null;
         } else {
            Object var1 = invokeNoArgs(var0, "func_77978_p", "getTag");
            return var1 instanceof CompoundNBT ? (CompoundNBT)var1 : null;
         }
      } catch (Throwable var21) {
         return null;
      }
   }

   private static boolean nbtContains(CompoundNBT var0, String var1) {
      try {
         Object var2 = invokeOneArg(var0, var1, "func_74764_b", "contains");
         return var2 instanceof Boolean && (Boolean)var2;
      } catch (Throwable var31) {
         return false;
      }
   }

   private static String nbtString(CompoundNBT var0, String var1, String var2) {
      try {
         Object var3 = invokeOneArg(var0, var1, "func_74779_i", "getString");
         return var3 instanceof String ? (String)var3 : var2;
      } catch (Throwable var41) {
         return var2;
      }
   }

   private static byte nbtByte(CompoundNBT var0, String var1, byte var2) {
      try {
         Object var3 = invokeOneArg(var0, var1, "func_74771_c", "getByte");
         return var3 instanceof Number ? ((Number)var3).byteValue() : var2;
      } catch (Throwable var41) {
         return var2;
      }
   }

   private static double[] shotLocation(Object var0) {
      try {
         if (var0 == null) {
            return null;
         } else {
            Object var1 = invokeNoArgs(var0, "getLocation", "func_216347_e");
            return var1 == null
               ? null
               : new double[]{
                  readCoordinate(var1, "x", "field_72450_a", "x", "func_82615_a"),
                  readCoordinate(var1, "y", "field_72448_b", "y", "func_82617_b"),
                  readCoordinate(var1, "z", "field_72449_c", "z", "func_82616_c")
               };
         }
      } catch (Throwable var21) {
         return null;
      }
   }

   private static Object minecraft() throws Exception {
      Class var0 = Class.forName("net.minecraft.client.Minecraft");
      return invokeNoArgs(var0, "func_71410_x", "getInstance");
   }

   private static Object invokeNoArgs(Object var0, String... var1) throws Exception {
      Class var2 = var0 instanceof Class ? (Class)var0 : var0.getClass();
      Object var3 = var0 instanceof Class ? null : var0;
      NoSuchMethodException var4 = null;

      for (String var8 : var1) {
         try {
            Method var9 = var2.getMethod(var8);
            var9.setAccessible(true);
            return var9.invoke(var3);
         } catch (NoSuchMethodException var121) {
            try {
               Method var10 = var2.getDeclaredMethod(var8);
               var10.setAccessible(true);
               return var10.invoke(var3);
            } catch (NoSuchMethodException var111) {
               var4 = var111;
            }
         }
      }

      throw var4 == null ? new NoSuchMethodException() : var4;
   }

   private static Object invokeOneArg(Object var0, Object var1, String... var2) throws Exception {
      Class var3 = var0.getClass();
      NoSuchMethodException var4 = null;

      for (String var8 : var2) {
         for (Method var12 : var3.getMethods()) {
            if (var12.getName().equals(var8) && var12.getParameterTypes().length == 1) {
               var12.setAccessible(true);
               return var12.invoke(var0, var1);
            }
         }

         for (Class var14 = var3; var14 != null; var14 = var14.getSuperclass()) {
            for (Method var13 : var14.getDeclaredMethods()) {
               if (var13.getName().equals(var8) && var13.getParameterTypes().length == 1) {
                  var13.setAccessible(true);
                  return var13.invoke(var0, var1);
               }
            }
         }

         var4 = new NoSuchMethodException(var8);
      }

      throw var4 == null ? new NoSuchMethodException() : var4;
   }

   private static Object getFieldValue(Object var0, String... var1) throws Exception {
      Class var2 = var0.getClass();
      NoSuchFieldException var3 = null;

      for (String var7 : var1) {
         try {
            Field var8 = var2.getField(var7);
            var8.setAccessible(true);
            return var8.get(var0);
         } catch (NoSuchFieldException var111) {
            try {
               Field var9 = var2.getDeclaredField(var7);
               var9.setAccessible(true);
               return var9.get(var0);
            } catch (NoSuchFieldException var101) {
               var3 = var101;
            }
         }
      }

      throw var3 == null ? new NoSuchFieldException() : var3;
   }

   private static double readCoordinate(Object var0, String var1, String var2, String var3, String var4) {
      try {
         Field var5 = findField(var0.getClass(), var1, var2);
         if (var5 != null) {
            var5.setAccessible(true);
            return var5.getDouble(var0);
         } else {
            Object var6 = invokeNoArgs(var0, var3, var4);
            return var6 instanceof Number ? ((Number)var6).doubleValue() : 0.0;
         }
      } catch (Throwable var71) {
         return 0.0;
      }
   }

   private static Field findField(Class<?> var0, String var1, String var2) {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         try {
            return var3.getDeclaredField(var1);
         } catch (NoSuchFieldException var7) {
            try {
               return var3.getDeclaredField(var2);
            } catch (NoSuchFieldException var6) {
            }
         }
      }

      return null;
   }

   private static void removePortalColorsForOwner(UUID var0) {
      Iterator var1 = REMOTE_PORTAL_COLORS.entrySet().iterator();

      while (var1.hasNext()) {
         Entry var2 = (Entry)var1.next();
         if (((RelaySkinSync.RemotePortalColors)var2.getValue()).ownerUuid.equals(var0)) {
            var1.remove();
         }
      }

      Iterator var5 = REMOTE_PORTAL_SHOTS.entrySet().iterator();

      while (var5.hasNext()) {
         Entry var3 = (Entry)var5.next();
         if (((RelaySkinSync.RemotePortalShot)var3.getValue()).ownerUuid.equals(var0)) {
            var5.remove();
         }
      }

      Iterator var6 = REMOTE_PORTAL_SKINS.entrySet().iterator();

      while (var6.hasNext()) {
         Entry var4 = (Entry)var6.next();
         if (((RelaySkinSync.RemotePortalSkins)var4.getValue()).ownerUuid.equals(var0)) {
            var6.remove();
         }
      }
   }

   private static UUID ownUuid() {
      try {
         Class var0 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
         Object var1 = var0.getDeclaredMethod("getInstance").invoke(null);
         Method var2 = var0.getDeclaredMethod("getOwnUUID");
         Object var3 = var2.invoke(var1);
         if (var3 instanceof Optional) {
            Optional var4 = (Optional)var3;
            if (var4.isPresent() && var4.get() instanceof UUID) {
               return (UUID)var4.get();
            }
         }
      } catch (Throwable var5) {
      }

      return null;
   }

   private static void readCurrentSelection() {
      String locked = lockedSkin;
      if (locked != null) {
         localSkin = locked;
         localTint = lockedTint;
         return;
      }

      try {
         Class var0 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
         Object var1 = var0.getDeclaredMethod("getInstance").invoke(null);
         Method var2 = var0.getMethod("getSelectedSkinForPlayer", UUID.class);
         Object var3 = var2.invoke(var1, null);
         if (var3 instanceof String) {
            localSkin = (String)var3;
            Method var4 = var0.getMethod("getTintForPlayerOnSkin", UUID.class, String.class);
            Object var5 = var4.invoke(var1, null, localSkin);
            if (var5 instanceof Integer) {
               localTint = (Integer)var5;
            }
         }
      } catch (Throwable var6) {
      }
   }

   private static int localTintEnd(String var0, int var1) {
      try {
         return OscillatingTintState.getEndRgb(var0, var1);
      } catch (Throwable var3) {
         return var1;
      }
   }

   private static int localTintCycleMs() {
      try {
         return Math.max(100, Math.round(OscillatingTintState.getCycleSeconds() * 1000.0F));
      } catch (Throwable var1) {
         return 0;
      }
   }

   private static Colour animatedTint(int var0, int var1, int var2, Colour var3) {
      if (var3 != null && var2 > 0 && (var0 & 16777215) != (var1 & 16777215)) {
         double var4 = (double)(System.currentTimeMillis() % (long)var2) / (double)var2;
         float var6 = (float)((Math.sin(var4 * Math.PI * 2.0) + 1.0) * 0.5);
         return lerpTint(var0, var1, var6);
      } else {
         return var3;
      }
   }

   private static Colour lerpTint(int var0, int var1, float var2) {
      int var3 = var0 >> 16 & 0xFF;
      int var4 = var0 >> 8 & 0xFF;
      int var5 = var0 & 0xFF;
      int var6 = var1 >> 16 & 0xFF;
      int var7 = var1 >> 8 & 0xFF;
      int var8 = var1 & 0xFF;
      int var9 = Math.round((float)var3 + (float)(var6 - var3) * var2);
      int var10 = Math.round((float)var4 + (float)(var7 - var4) * var2);
      int var11 = Math.round((float)var5 + (float)(var8 - var5) * var2);
      return new Colour(var9, var10, var11, 255);
   }

   private static boolean isSkinTintable(String var0) {
      try {
         Class var1 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
         Object var2 = var1.getDeclaredMethod("getInstance").invoke(null);
         Method var3 = var1.getMethod("isSkinTintable", String.class);
         Object var4 = var3.invoke(var2, var0);
         return var4 instanceof Boolean && (Boolean)var4;
      } catch (Throwable var51) {
         return false;
      }
   }

   private static boolean hasLocalSkin(String var0) {
      if (var0 != null && !var0.trim().isEmpty()) {
         try {
            Class var1 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
            Object var2 = var1.getDeclaredMethod("getInstance").invoke(null);
            Method var3 = var1.getMethod("getSkinDefinition", String.class);
            return var3.invoke(var2, var0) != null;
         } catch (Throwable var41) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean canRenderSkin(String var0, boolean var1) {
      if (hasLocalSkin(var0)) {
         return true;
      } else {
         RelaySkinSync.RenderOnlySkin var2 = RENDER_ONLY_SKINS.get(var0);
         if (var2 == null) {
            return false;
         } else {
            String var3 = findRenderOnlyFilename(var2);
            return var3 == null ? var1 ^ true : !var1 || registerRenderOnlyTexture(var2, var3);
         }
      }
   }

   private static boolean isRenderOnlySkin(String var0) {
      return var0 != null && !hasLocalSkin(var0) && RENDER_ONLY_SKINS.containsKey(var0);
   }

   private static String findRenderOnlyFilename(RelaySkinSync.RenderOnlySkin var0) {
      try {
         File var1 = getSkinsFolder();
         OfficialSkinCatalog.requestTexture(var0.skinId, var1);
         if (var1 == null) {
            return null;
         }

         File var2 = new File(var1, "textures");
         String var3 = var0.getAnimatedFilename();
         if (var3 != null && new File(var2, var3 + ".png").isFile()) {
            return var3;
         }

         if (new File(var2, var0.skinId + ".png").isFile()) {
            return var0.skinId;
         }
      } catch (Throwable var4) {
      }

      return null;
   }

   private static File getSkinsFolder() throws Exception {
      Class var0 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
      Object var1 = var0.getDeclaredMethod("getInstance").invoke(null);
      Object var2 = var0.getMethod("getSkinsFolder").invoke(var1);
      return var2 instanceof File ? (File)var2 : null;
   }

   private static boolean registerRenderOnlyTexture(RelaySkinSync.RenderOnlySkin var0, String var1) {
      try {
         Class var2 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
         Class var3 = Class.forName("net.portalmod.common.sorted.portalgun.skins.PortalGunSkin");
         Object var4 = var2.getDeclaredMethod("getInstance").invoke(null);
         Object var5 = var3.getDeclaredConstructor().newInstance();
         setField(var3, var5, "skin_id", var0.skinId);
         setField(var3, var5, "name", var0.name);
         setField(var3, var5, "description", var0.description);
         setField(var3, var5, "framerate", var1.equals(var0.getAnimatedFilename()) ? var0.framerate : 0);
         setField(var3, var5, "tintable", var0.tintable);
         Method var6 = var2.getDeclaredMethod("uploadSkin", var3, boolean.class);
         var6.setAccessible(true);
         var6.invoke(var4, var5, Boolean.FALSE);
         return true;
      } catch (Throwable var71) {
         return false;
      }
   }

   private static void setField(Class<?> var0, Object var1, String var2, Object var3) throws Exception {
      Field var4 = var0.getField(var2);
      var4.set(var1, var3);
   }

   private static Map<String, RelaySkinSync.RenderOnlySkin> createRenderOnlySkins() {
      return (Map)OfficialSkinCatalog.renderOnlySkins(RelaySkinSync.RenderOnlySkin.class);
   }

   private static void addRenderOnlySkin(Map<String, RelaySkinSync.RenderOnlySkin> var0, String var1, String var2, String var3, int var4, boolean var5) {
      var0.put(var1, new RelaySkinSync.RenderOnlySkin(var1, var2, var3, var4, var5));
   }

   private static final class Candidate {
      final int rgb;
      final double distanceSquared;

      Candidate(int var1, double var2) {
         this.rgb = var1;
         this.distanceSquared = var2;
      }
   }

   private static final class RemotePortalColors {
      final UUID ownerUuid;
      final int primaryRgb;
      final int secondaryRgb;
      final long updatedAt;

      RemotePortalColors(UUID var1, int var2, int var3) {
         this.ownerUuid = var1;
         this.primaryRgb = var2;
         this.secondaryRgb = var3;
         this.updatedAt = System.currentTimeMillis();
      }

      Integer rgb(PortalEnd var1) {
         if (var1 == PortalEnd.PRIMARY) {
            return this.primaryRgb;
         } else {
            return var1 == PortalEnd.SECONDARY ? this.secondaryRgb : null;
         }
      }

      boolean isExpired() {
         return System.currentTimeMillis() - this.updatedAt > 600000L;
      }
   }

   private static final class RemotePortalShot {
      final UUID ownerUuid;
      final UUID gunUuid;
      final PortalEnd end;
      final double x;
      final double y;
      final double z;
      final long updatedAt;

      RemotePortalShot(UUID var1, UUID var2, PortalEnd var3, double var4, double var6, double var8) {
         this.ownerUuid = var1;
         this.gunUuid = var2;
         this.end = var3;
         this.x = var4;
         this.y = var6;
         this.z = var8;
         this.updatedAt = System.currentTimeMillis();
      }

      double distanceSquared(Vec3 var1) {
         double var2 = this.x - var1.x;
         double var4 = this.y - var1.y;
         double var6 = this.z - var1.z;
         return var2 * var2 + var4 * var4 + var6 * var6;
      }
   }

   private static final class RemotePortalSkins {
      final UUID ownerUuid;
      String primarySkinId = "";
      String secondarySkinId = "";
      long updatedAt;

      RemotePortalSkins(UUID var1) {
         this.ownerUuid = var1;
         this.updatedAt = System.currentTimeMillis();
      }

      void set(PortalEnd var1, String var2) {
         if (var1 == PortalEnd.PRIMARY) {
            this.primarySkinId = clean(var2);
         } else if (var1 == PortalEnd.SECONDARY) {
            this.secondarySkinId = clean(var2);
         }

         this.updatedAt = System.currentTimeMillis();
      }

      String get(PortalEnd var1) {
         if (var1 == PortalEnd.PRIMARY) {
            return this.primarySkinId;
         } else {
            return var1 == PortalEnd.SECONDARY ? this.secondarySkinId : "";
         }
      }

      boolean isExpired() {
         return System.currentTimeMillis() - this.updatedAt > 600000L;
      }

      private static String clean(String var0) {
         return var0 == null ? "" : var0.trim();
      }
   }

   private static final class RemoteSkin {
      final String skinId;
      final int tint;
      final int tintStart;
      final int tintEnd;
      final int tintCycleMs;
      final long updatedAt;

      RemoteSkin(String var1, int var2, int var3, int var4, int var5) {
         this.skinId = var1;
         this.tint = var2;
         this.tintStart = var3 & 16777215;
         this.tintEnd = var4 & 16777215;
         this.tintCycleMs = Math.max(0, var5);
         this.updatedAt = System.currentTimeMillis();
      }

      boolean hasAnimatedTint() {
         return this.tintCycleMs > 0 && this.tintStart != this.tintEnd;
      }
   }

   private static final class RenderOnlySkin {
      final String skinId;
      final String name;
      final String description;
      final int framerate;
      final boolean tintable;

      RenderOnlySkin(String var1, String var2, String var3, int var4, boolean var5) {
         this.skinId = var1;
         this.name = var2;
         this.description = var3;
         this.framerate = var4;
         this.tintable = var5;
      }

      String getAnimatedFilename() {
         return this.framerate > 0 ? this.skinId + "_anim" : null;
      }
   }
}
