package net.cpgs.sound;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.cpgs.anim.GunEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.LocatableSound;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.resources.IPackNameDecorator;
import net.minecraft.resources.IResourcePack;
import net.minecraft.resources.ResourcePackInfo;
import net.minecraft.resources.ResourcePackType;
import net.minecraft.resources.data.IMetadataSectionSerializer;
import net.minecraft.resources.data.PackMetadataSection;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.StringTextComponent;

/**
 * Sounds that are packed inside a gun. Minecraft only plays sounds from resource packs, so this adds a small one that
 * lives in memory. Guns can bring new sounds at any time, without reloading the resources.
 */
public final class GunSounds {
   private static final String NAMESPACE = "cpgs_gun_sounds";
   private static final Map<String, byte[]> FILES = new ConcurrentHashMap<>();

   private GunSounds() {
   }

   /** Has to run while the mods are being constructed, before Minecraft opens its resource packs. */
   public static void register() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null) {
         minecraft.getResourcePackRepository().addPackFinder((packs, factory) -> {
            ResourcePackInfo info = ResourcePackInfo.create(
               NAMESPACE, true, Pack::new, factory, ResourcePackInfo.Priority.BOTTOM, IPackNameDecorator.BUILT_IN
            );
            if (info != null) {
               packs.accept(info);
            }
         });
      }
   }

   /** Remembers an .ogg file and returns the key to play it with, or null if it is not one. */
   public static String add(byte[] ogg) {
      if (ogg.length < 64 || ogg[0] != 'O' || ogg[1] != 'g' || ogg[2] != 'g' || ogg[3] != 'S') {
         return null;
      }

      // The name depends on the content, because Minecraft keeps sounds it has already loaded.
      String key = Integer.toHexString(java.util.Arrays.hashCode(ogg)) + "_" + ogg.length;
      FILES.put("sounds/" + key + ".ogg", ogg);
      return key;
   }

   /**
    * @param key from {@link #add}, or null to play the effect's name as one of the game's own sounds
    * @param volume what the player has set for this gun, from 0 to 1
    */
   public static void play(String key, GunEffect effect, Vector3d position, float volume) {
      if (volume <= 0.0F) {
         return;
      }

      ISound sound;
      if (key != null) {
         sound = new PackedSound(key, effect, position, volume);
      } else {
         ResourceLocation location = ResourceLocation.tryParse(effect.name.toLowerCase(Locale.ROOT));
         if (location == null || Minecraft.getInstance().getSoundManager().getSoundEvent(location) == null) {
            return;
         }

         sound = new SimpleSound(
            location, SoundCategory.PLAYERS, effect.volume * volume, effect.pitch, false, 0, ISound.AttenuationType.LINEAR, position.x, position.y, position.z, false
         );
      }

      Minecraft.getInstance().getSoundManager().play(sound);
   }

   public static ResourceLocation file(String key) {
      return new ResourceLocation(NAMESPACE, "sounds/" + key + ".ogg");
   }

   private static final class PackedSound extends LocatableSound {
      private final Sound file;

      PackedSound(String key, GunEffect effect, Vector3d position, float volume) {
         super(new ResourceLocation(NAMESPACE, key), SoundCategory.PLAYERS);
         this.file = new Sound(NAMESPACE + ":" + key, 1.0F, 1.0F, 1, Sound.Type.FILE, false, false, 16);
         this.volume = effect.volume * volume;
         this.pitch = effect.pitch;
         this.x = position.x;
         this.y = position.y;
         this.z = position.z;
      }

      @Override
      public SoundEventAccessor resolve(SoundHandler handler) {
         this.sound = this.file;
         SoundEventAccessor accessor = new SoundEventAccessor(this.location, null);
         accessor.addSound(this.file);
         return accessor;
      }
   }

   private static final class Pack implements IResourcePack {
      @Override
      public InputStream getRootResource(String name) throws IOException {
         throw new FileNotFoundException(name);
      }

      @Override
      public InputStream getResource(ResourcePackType type, ResourceLocation location) throws IOException {
         byte[] file = FILES.get(location.getPath());
         if (file == null) {
            throw new FileNotFoundException(location.toString());
         }

         return new ByteArrayInputStream(file);
      }

      @Override
      public Collection<ResourceLocation> getResources(ResourcePackType type, String namespace, String path, int depth, Predicate<String> filter) {
         return Collections.emptyList();
      }

      @Override
      public boolean hasResource(ResourcePackType type, ResourceLocation location) {
         return type == ResourcePackType.CLIENT_RESOURCES && NAMESPACE.equals(location.getNamespace()) && FILES.containsKey(location.getPath());
      }

      @Override
      public Set<String> getNamespaces(ResourcePackType type) {
         return type == ResourcePackType.CLIENT_RESOURCES ? Collections.singleton(NAMESPACE) : Collections.emptySet();
      }

      @Override
      @SuppressWarnings("unchecked")
      public <T> T getMetadataSection(IMetadataSectionSerializer<T> serializer) {
         return serializer == PackMetadataSection.SERIALIZER ? (T)new PackMetadataSection(new StringTextComponent("Portal gun sounds"), 6) : null;
      }

      @Override
      public String getName() {
         return "Portal gun sounds";
      }

      @Override
      public void close() {
      }
   }
}
