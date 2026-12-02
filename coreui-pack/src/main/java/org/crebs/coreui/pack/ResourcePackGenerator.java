package org.crebs.coreui.pack;

import net.outmoded.packer.ResourcePack;
import org.crebs.coreui.glyph.Glyph;
import org.crebs.coreui.pack.unicode.UnicodeFileRegister;
import org.crebs.coreui.pack.unicode.providers.BitmapUnicodeProvider;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;
import java.util.zip.Deflater;

public final class ResourcePackGenerator {
    private final Path directory;
    private final Path pluginJar;

    public ResourcePackGenerator(Path directory, Path pluginJar) {
        this.directory = directory;
        this.pluginJar = pluginJar;
    }

    public record Result(Path path, Map<String, Glyph> glyphs) {}

    public Result generate() throws IOException {
        return generate(directory.resolve("Pack"));
    }

    public Result generate(Path outputDirectory) throws IOException {
        Path input = directory.resolve("Glyphs");
        Path output = Objects.requireNonNull(outputDirectory).toAbsolutePath().normalize();
        Files.createDirectories(input);
        Files.createDirectories(output);
        Map<?, ?> settings = readSettings();
        ResourcePack pack = new ResourcePack();
        copyBundledAssets(pack);
        Map<String, Glyph> glyphs = loadGlyphs(pack, input, settings);
        return new Result(writePack(pack, output), Map.copyOf(glyphs));
    }

    private Map<?, ?> readSettings() throws IOException {
        Path settings = directory.resolve("glyphs.yml");
        if (Files.notExists(settings)) Files.writeString(settings, "glyphs: {}\n");
        try (Reader reader = Files.newBufferedReader(settings, StandardCharsets.UTF_8)) {
            LoaderOptions options = new LoaderOptions();
            options.setAllowDuplicateKeys(false);
            Object document = new Yaml(new SafeConstructor(options)).load(reader);
            if (document == null) return Map.of();
            if (!(document instanceof Map<?, ?> config)) throw new IllegalArgumentException("Expected a mapping");
            Object entries = config.containsKey("glyphs") ? config.get("glyphs") : Map.of();
            if (!(entries instanceof Map<?, ?> glyphs)) throw new IllegalArgumentException("glyphs must be a mapping");
            return glyphs;
        } catch (RuntimeException exception) {
            throw new IOException("Invalid " + settings + ": " + exception.getMessage(), exception);
        }
    }

    private void copyBundledAssets(ResourcePack pack) throws IOException {
        try (JarFile jar = new JarFile(pluginJar.toFile())) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().startsWith("resource-pack/")) continue;
                try (InputStream stream = jar.getInputStream(entry)) {
                    pack.writeInputStream(entry.getName().substring("resource-pack/".length()), stream);
                }
            }
        }
    }

    private Map<String, Glyph> loadGlyphs(ResourcePack pack, Path input, Map<?, ?> settings) throws IOException {
        Map<String, Glyph> glyphs = new TreeMap<>();
        try (var files = Files.walk(input)) {
            for (Path file : files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                String relative = input.relativize(file).toString().replace('\\', '/');
                if (!relative.endsWith(".png")) continue;
                String id = relative.substring(0, relative.length() - 4);
                Glyph glyph = readGlyph(file, id, settings.get(id));
                writeGlyph(pack, glyph, file, relative);
                glyphs.put(id, glyph);
            }
        }
        return glyphs;
    }

    private Glyph readGlyph(Path file, String id, Object settings) throws IOException {
        if (!id.matches("[a-z0-9_/-]+")) throw new IOException("Glyph names must use lowercase letters, numbers, _, - or /: " + id + ".png");
        BufferedImage image;
        try {
            image = ImageIO.read(file.toFile());
        } catch (IOException exception) {
            throw new IOException("Cannot decode glyph PNG '" + file + "'", exception);
        }
        if (image == null) throw new IOException("Invalid PNG for glyph '" + id + "': " + file);
        if (settings != null && !(settings instanceof Map<?, ?>)) {
            throw new IOException("Settings for glyph '" + id + "' in glyphs.yml must be a mapping");
        }
        Map<?, ?> values = settings == null ? Map.of() : (Map<?, ?>) settings;
        int height = setting(id, values, "height", image.getHeight());
        int ascent = setting(id, values, "ascent", height);
        if (height < 1 || height > 256 || ascent < -256 || ascent > height) {
            throw new IOException("Glyph '" + id + "' has height=" + height + " and ascent=" + ascent
                    + "; height must be 1..256 and ascent must be -256..height");
        }
        int width = (int) Math.round((double) image.getWidth() * height / image.getHeight());
        return new Glyph(id, width, height, ascent, advance(image, height));
    }

    private static int advance(BufferedImage image, int height) {
        for (int x = image.getWidth() - 1; x >= 0; x--) {
            for (int y = 0; y < image.getHeight(); y++) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    return (int) ((x + 1) * ((float) height / image.getHeight()) + 0.5F) + 1;
                }
            }
        }
        return 1;
    }

    private void writeGlyph(ResourcePack pack, Glyph glyph, Path image, String relative) throws IOException {
        String texture = "coreui:custom/" + relative;
        UnicodeFileRegister font = new UnicodeFileRegister("coreui:custom/" + glyph.id() + ".json");
        for (int offset = 0; offset < 9; offset++) {
            font.addUnicodeProvider(new BitmapUnicodeProvider((char) ('\uE000' + offset), texture,
                    glyph.ascent() - offset, glyph.height()));
        }
        pack.write("assets/coreui/textures/custom/" + relative, image);
        pack.writeJson(font);
    }

    private Path writePack(ResourcePack pack, Path output) throws IOException {
        Path temporary = Files.createTempFile(output, "coreui-", ".zip");
        try {
            try {
                pack.generate(temporary.toString(), Deflater.DEFAULT_COMPRESSION, false).join();
            } catch (java.util.concurrent.CompletionException exception) {
                throw new IOException("Failed to generate CoreUi.zip in " + output, exception.getCause());
            }
            Path target = output.resolve("CoreUi.zip");
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static int setting(String id, Map<?, ?> values, String key, int fallback) throws IOException {
        Object value = values.get(key);
        if (value == null) return fallback;
        if (!(value instanceof Number number) || number.doubleValue() != number.intValue()) {
            throw new IOException("Glyph '" + id + "' setting '" + key + "' must be an integer, got " + value);
        }
        return number.intValue();
    }
}
