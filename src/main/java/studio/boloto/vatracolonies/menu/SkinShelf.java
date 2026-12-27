package studio.boloto.vatracolonies.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * The skins the player has used, as pictures in the game folder's {@code skins} folder, newest first. Ours are called
 * {@code <what is in it>-slim.png} or {@code -classic.png}; other pictures the player puts there show up too.
 */
final class SkinShelf {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int SHOWN = 60;
    /** By what is in the picture. They stay loaded until the game closes; each is 16 KB. */
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

    /**
     * @param id  from what is in the picture, so the same one is always the same skin
     * @param png the picture written anew by us, without anything else the file had in it
     */
    record Skin(String id, byte[] png, boolean slim, ResourceLocation texture) {
        Skin withArms(boolean slim) {
            return new Skin(id, png, slim, texture);
        }
    }

    /** The message says what is wrong with the picture and is shown to the player. */
    static final class Refused extends Exception {
        final Component why;

        Refused(String key, Object... with) {
            super(key, null, false, false);
            why = Component.translatable("vatracolonies.skin." + key, with);
        }
    }

    private SkinShelf() {}

    static Skin read(Path file) throws Refused {
        byte[] bytes;
        try {
            if (!Files.isRegularFile(file)) throw new Refused("not_png");
            if (Files.size(file) > SkinPicture.FILE_LIMIT) throw new Refused("too_big");
            try (InputStream in = Files.newInputStream(file)) {
                bytes = in.readNBytes(SkinPicture.FILE_LIMIT);
            }
        } catch (IOException | SecurityException e) {
            throw new Refused("unreadable");
        }
        int[] size = SkinPicture.size(bytes);
        if (size == null) throw new Refused("not_png");
        if (!SkinPicture.goodSize(size)) throw new Refused("wrong_size", String.valueOf(size[0]), String.valueOf(size[1]));
        int[] pixels;
        byte[] png;
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes))) {
            if (image.getWidth() != size[0] || image.getHeight() != size[1]) throw new Refused("unreadable");
            pixels = SkinPicture.full(image.getPixelsRGBA());
            try (NativeImage clean = image(pixels)) {
                png = clean.asByteArray();
            }
        } catch (IOException | RuntimeException e) {
            throw new Refused("unreadable");
        }
        if (png.length > SkinPicture.UPLOAD_LIMIT) throw new Refused("too_big");
        String id = id(pixels);
        return new Skin(id, png, size[1] == SkinPicture.SIZE && SkinPicture.looksSlim(pixels), TEXTURES.computeIfAbsent(id, i -> {
            ResourceLocation at = new ResourceLocation(VatraColonies.MOD_ID, "skin/" + i);
            Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(image(SkinPicture.shown(pixels))));
            return at;
        }));
    }

    private static NativeImage image(int[] pixels) {
        NativeImage image = new NativeImage(SkinPicture.SIZE, SkinPicture.SIZE, false);
        for (int i = 0; i < pixels.length; i++) image.setPixelRGBA(i % SkinPicture.SIZE, i / SkinPicture.SIZE, pixels[i]);
        return image;
    }

    private static String id(int[] pixels) {
        ByteBuffer b = ByteBuffer.allocate(pixels.length * 4);
        b.asIntBuffer().put(pixels);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b.array()), 0, 10);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java has it
        }
    }

    private static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("skins");
    }

    static List<Skin> saved() {
        List<Path> files = new ArrayList<>();
        Map<Path, FileTime> times = new HashMap<>();
        if (Files.isDirectory(folder())) {
            try (Stream<Path> all = Files.list(folder())) {
                for (Path file : (Iterable<Path>) all::iterator) {
                    if (!file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) continue;
                    times.put(file, Files.getLastModifiedTime(file));
                    files.add(file);
                }
            } catch (IOException | RuntimeException e) {
                LOG.warn("Couldn't look through the skins folder", e);
            }
        }
        files.sort(Comparator.comparing(times::get, Comparator.reverseOrder()));
        Map<String, Skin> skins = new LinkedHashMap<>();
        for (Path file : files) {
            if (skins.size() == SHOWN) break;
            try {
                Skin skin = read(file);
                String name = file.getFileName().toString();
                if (name.equals(name(skin.id, true))) skin = skin.withArms(true);
                else if (name.equals(name(skin.id, false))) skin = skin.withArms(false);
                skins.putIfAbsent(skin.id, skin);
            } catch (Refused e) {
                LOG.debug("Not a skin: {}", file.getFileName());
            }
        }
        return new ArrayList<>(skins.values());
    }

    /** Puts the skin first in the list, with the arms it has now. */
    static void save(Skin skin) {
        try {
            Files.createDirectories(folder());
            Path part = folder().resolve(skin.id + ".part");
            Files.write(part, skin.png);
            Files.move(part, folder().resolve(name(skin.id, skin.slim)), StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(folder().resolve(name(skin.id, !skin.slim)));
        } catch (IOException | RuntimeException e) {
            LOG.warn("Couldn't save the skin in the skins folder", e);
        }
    }

    private static String name(String id, boolean slim) {
        return id + (slim ? "-slim.png" : "-classic.png");
    }
}
