package com.lunarhavenx.launcher.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Portable .lhxpack exporter/importer shared by the PC launcher and Android runtime.
 * This class has no desktop or Android dependencies; Android can pass a SAF InputStream.
 */
public final class PortableInstancePackage {
    private static final String MANIFEST = "manifest.json";
    private static final int MAX_ENTRIES = 20_000;
    private static final long MAX_FILE_BYTES = 2L * 1024 * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 8L * 1024 * 1024 * 1024;
    private static final int BUFFER_SIZE = 64 * 1024;

    private PortableInstancePackage() {}

    public static final class InstanceInfo {
        public final String id, name, minecraftVersion, loader, loaderVersion, source;
        public InstanceInfo(String id, String name, String minecraftVersion,
                            String loader, String loaderVersion, String source) {
            this.id = required(id, "id");
            this.name = required(name, "name");
            this.minecraftVersion = required(minecraftVersion, "minecraftVersion");
            this.loader = loader;
            this.loaderVersion = loaderVersion;
            this.source = source == null ? "lunarhavenx-pc" : source;
            if (!this.id.matches("[A-Za-z0-9._-]{1,80}")) throw new IllegalArgumentException("ID de instalação inválido");
            if (this.name.length() > 80) throw new IllegalArgumentException("Nome da instalação muito longo");
            if (!Arrays.asList("vanilla","fabric","forge","neoforge", "other").contains(this.loader == null ? "other" : this.loader))
                throw new IllegalArgumentException("Loader não suportado no manifesto");
            if (!Arrays.asList("lunarhavenx-pc","vanilla","fabric","forge","neoforge",
                    "lunar-client-export","badlion-export","cmpack-export","other").contains(this.source))
                throw new IllegalArgumentException("Origem inválida");
        }
    }

    public static final class ImportResult {
        public final InstanceInfo instance;
        public final Path directory;
        public final int files;
        public final long bytes;
        ImportResult(InstanceInfo i, Path d, int f, long b) {
            instance = i; directory = d; files = f; bytes = b;
        }
    }

    /** Writes a ZIP-compatible .lhxpack. The source must be an exported game instance folder. */
    public static void exportPackage(Path instanceDirectory, InstanceInfo info, OutputStream destination)
            throws IOException {
        if (!Files.isDirectory(instanceDirectory)) throw new IOException("Pasta da instalação não encontrada");
        List<Path> files = new ArrayList<>();
        Files.walkFileTree(instanceDirectory, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isSymbolicLink() || !attrs.isRegularFile()) return FileVisitResult.CONTINUE;
                String relative = normalizeRelative(instanceDirectory.relativize(file).toString().replace(java.io.File.separatorChar, '/'));
                if (isSensitive(relative)) return FileVisitResult.CONTINUE;
                if (attrs.size() > MAX_FILE_BYTES) throw new IOException("Arquivo excede o limite: " + relative);
                files.add(file);
                if (files.size() > MAX_ENTRIES) throw new IOException("Instalação contém arquivos demais");
                return FileVisitResult.CONTINUE;
            }
        });
        files.sort(Comparator.comparing(p -> instanceDirectory.relativize(p).toString()));
        if (files.isEmpty()) throw new IOException("A instalação não contém arquivos exportáveis");

        List<Object> payload = new ArrayList<>();
        long total = 0;
        for (Path file : files) {
            long size = Files.size(file);
            total = Math.addExact(total, size);
            if (total > MAX_TOTAL_BYTES) throw new IOException("Pacote excede o limite total");
            String rel = normalizeRelative(instanceDirectory.relativize(file).toString().replace(java.io.File.separatorChar, '/'));
            Map<String,Object> item = new LinkedHashMap<>();
            item.put("path", rel);
            item.put("size", size);
            item.put("sha256", sha256(file));
            item.put("role", role(rel));
            payload.add(item);
        }

        Map<String,Object> launcher = new LinkedHashMap<>();
        launcher.put("name", "LunarHavenX");
        launcher.put("version", "1.0.0");
        Map<String,Object> instance = new LinkedHashMap<>();
        instance.put("id", info.id);
        instance.put("name", info.name);
        instance.put("minecraftVersion", info.minecraftVersion);
        instance.put("loader", info.loader);
        instance.put("loaderVersion", info.loaderVersion);
        instance.put("source", info.source);
        Map<String,Object> manifest = new LinkedHashMap<>();
        manifest.put("format", "lhxpack");
        manifest.put("formatVersion", 1);
        manifest.put("launcher", launcher);
        manifest.put("instance", instance);
        manifest.put("payload", payload);
        Map<String,Object> requirements = new LinkedHashMap<>();
        requirements.put("javaMajor", 17);
        requirements.put("requiredAbis", new ArrayList<Object>());
        manifest.put("requirements", requirements);
        manifest.put("createdAt", java.time.Instant.now().toString());

        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(destination))) {
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(Json.write(manifest).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
            byte[] buffer = new byte[BUFFER_SIZE];
            for (Path file : files) {
                String rel = normalizeRelative(instanceDirectory.relativize(file).toString().replace(java.io.File.separatorChar, '/'));
                zip.putNextEntry(new ZipEntry("payload/" + rel));
                try (InputStream in = new BufferedInputStream(Files.newInputStream(file))) {
                    int n;
                    while ((n = in.read(buffer)) >= 0) if (n > 0) zip.write(buffer, 0, n);
                }
                zip.closeEntry();
            }
            zip.finish();
        }
    }

    /**
     * Imports a .lhxpack into destinationRoot/<instance-id>. Extraction is staged and committed
     * with a directory move; existing installs are never overwritten.
     */
    public static ImportResult importPackage(InputStream source, Path destinationRoot) throws IOException {
        Files.createDirectories(destinationRoot);
        Path root = destinationRoot.toAbsolutePath().normalize();
        Path stage = root.resolve(".lhx-import-" + UUID.randomUUID()).normalize();
        Files.createDirectory(stage);
        boolean committed = false;
        try {
            Map<String, Map<String,Object>> expected = new LinkedHashMap<>();
            InstanceInfo[] info = new InstanceInfo[1];
            Set<String> seen = new HashSet<>();
            int count = 0;
            long total = 0;
            boolean manifestRead = false;
            byte[] buffer = new byte[BUFFER_SIZE];

            try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(source))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    count++;
                    if (count > MAX_ENTRIES + 1) throw new IOException("Pacote contém entradas demais");
                    String name = normalizeArchiveName(entry.getName());
                    if (!seen.add(name)) throw new IOException("Entrada duplicada no pacote: " + name);
                    if (entry.isDirectory()) { zip.closeEntry(); continue; }

                    if (MANIFEST.equals(name)) {
                        if (manifestRead) throw new IOException("Manifesto duplicado");
                        byte[] bytes = readBounded(zip, 1024 * 1024);
                        Object parsed;
                        try { parsed = Json.parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)); }
                        catch (RuntimeException e) { throw new IOException("Manifesto JSON inválido", e); }
                        info[0] = parseInfo(parsed);
                        List<Object> payload = Json.list(Json.path(parsed, "payload"));
                        if (payload == null || payload.isEmpty() || payload.size() > MAX_ENTRIES)
                            throw new IOException("Lista de arquivos do manifesto inválida");
                        for (Object item : payload) {
                            Map<String,Object> m = Json.obj(item);
                            if (m == null) throw new IOException("Item de payload inválido");
                            String rel = normalizeRelative(string(m, "path"));
                            if (expected.put(rel, m) != null) throw new IOException("Caminho duplicado no manifesto");
                        }
                        manifestRead = true;
                    } else {
                        if (!manifestRead) throw new IOException("O manifesto deve ser a primeira entrada do pacote");
                        if (!name.startsWith("payload/")) throw new IOException("Entrada fora de payload/: " + name);
                        String rel = normalizeRelative(name.substring("payload/".length()));
                        Map<String,Object> meta = expected.get(rel);
                        if (meta == null) throw new IOException("Arquivo não declarado no manifesto: " + rel);
                        Path target = stage.resolve(rel).normalize();
                        if (!target.startsWith(stage)) throw new IOException("Caminho de extração inválido");
                        Files.createDirectories(target.getParent());
                        long declared = number(meta, "size");
                        if (declared < 0 || declared > MAX_FILE_BYTES) throw new IOException("Tamanho declarado inválido");
                        MessageDigest digest = digest();
                        long written = 0;
                        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(target))) {
                            int n;
                            while ((n = zip.read(buffer)) != -1) {
                                written += n;
                                total += n;
                                if (written > declared || written > MAX_FILE_BYTES || total > MAX_TOTAL_BYTES)
                                    throw new IOException("Limite de tamanho excedido: " + rel);
                                digest.update(buffer, 0, n);
                                out.write(buffer, 0, n);
                            }
                        }
                        if (written != declared) throw new IOException("Tamanho não confere: " + rel);
                        String actual = hex(digest.digest());
                        if (!actual.equalsIgnoreCase(string(meta, "sha256")))
                            throw new IOException("SHA-256 não confere: " + rel);
                        expected.remove(rel);
                    }
                    zip.closeEntry();
                }
            }
            if (!manifestRead || info[0] == null) throw new IOException("Manifesto ausente");
            if (!expected.isEmpty()) throw new IOException("Arquivos ausentes: " + expected.keySet().iterator().next());
            Path finalDir = root.resolve(info[0].id).normalize();
            if (!finalDir.startsWith(root) || Files.exists(finalDir)) throw new IOException("Já existe uma instalação com esse ID");
            try { Files.move(stage, finalDir, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(stage, finalDir); }
            committed = true;
            return new ImportResult(info[0], finalDir, count - 1, total);
        } catch (ArithmeticException e) {
            throw new IOException("Tamanho total inválido", e);
        } finally {
            if (!committed) deleteTree(stage);
        }
    }

    private static InstanceInfo parseInfo(Object root) throws IOException {
        if (!"lhxpack".equals(Json.str(root, "format")) || Json.num(root, -1, "formatVersion") != 1)
            throw new IOException("Formato .lhxpack não suportado");
        if (!"LunarHavenX".equals(Json.str(root, "launcher", "name")))
            throw new IOException("Pacote não foi criado pelo formato LunarHavenX");
        try {
            return new InstanceInfo(Json.str(root,"instance","id"), Json.str(root,"instance","name"),
                    Json.str(root,"instance","minecraftVersion"), Json.str(root,"instance","loader"),
                    Json.str(root,"instance","loaderVersion"), Json.str(root,"instance","source"));
        } catch (RuntimeException e) { throw new IOException("Metadados da instalação inválidos", e); }
    }

    private static byte[] readBounded(InputStream in, int max) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[4096]; int n;
        while ((n = in.read(b)) != -1) {
            if (out.size() + n > max) throw new IOException("Manifesto muito grande");
            out.write(b, 0, n);
        }
        return out.toByteArray();
    }

    private static String normalizeArchiveName(String value) throws IOException {
        if (value == null || value.isEmpty() || value.indexOf('\0') >= 0 || value.indexOf('\\') >= 0
                || value.startsWith("/") || value.matches("^[A-Za-z]:.*"))
            throw new IOException("Caminho inseguro no ZIP");
        String normalized = value.endsWith("/") ? value.substring(0, value.length()-1) : value;
        for (String part : normalized.split("/")) if (part.isEmpty() || ".".equals(part) || "..".equals(part))
            throw new IOException("Caminho inseguro no ZIP: " + value);
        return normalized;
    }

    private static String normalizeRelative(String value) throws IOException {
        String n = normalizeArchiveName(value);
        if (n.startsWith("payload/")) throw new IOException("Caminho reservado");
        return n;
    }

    private static boolean isSensitive(String path) {
        String p = path.toLowerCase(java.util.Locale.ROOT);
        String base = p.substring(p.lastIndexOf('/') + 1);
        return base.equals("accounts.json") || base.equals("launcher_accounts.json")
                || base.equals("launcher_profiles.json") || base.equals("tokens.json")
                || base.equals("cookies") || base.equals(".env") || base.endsWith(".jks")
                || base.endsWith(".keystore") || p.contains("/auth/") || p.contains("/sessions/");
    }

    private static String role(String path) {
        String p = path.toLowerCase(java.util.Locale.ROOT);
        if (p.endsWith(".jar")) return "mod";
        if (p.contains("resourcepacks/")) return "resource-pack";
        if (p.contains("shaderpacks/")) return "shader-pack";
        if (p.endsWith("options.txt") || p.endsWith("optionsof.txt")) return "options";
        if (p.endsWith(".json") || p.endsWith(".toml") || p.endsWith(".cfg")) return "instance-config";
        return "other";
    }

    private static String sha256(Path p) throws IOException {
        MessageDigest md = digest();
        try (InputStream in = Files.newInputStream(p)) {
            byte[] b = new byte[BUFFER_SIZE]; int n;
            while ((n = in.read(b)) != -1) md.update(b, 0, n);
        }
        return hex(md.digest());
    }

    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static String hex(byte[] bytes) {
        StringBuilder b = new StringBuilder(bytes.length * 2);
        for (byte v : bytes) b.append(String.format("%02x", v & 0xff));
        return b.toString();
    }

    private static String required(String value, String field) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException(field + " obrigatório");
        return value.trim();
    }

    private static String string(Map<String,Object> map, String key) throws IOException {
        Object value = map.get(key);
        if (!(value instanceof String) || ((String)value).isEmpty()) throw new IOException("Campo inválido: " + key);
        return (String)value;
    }

    private static long number(Map<String,Object> map, String key) throws IOException {
        Object value = map.get(key);
        if (!(value instanceof Number)) throw new IOException("Campo numérico inválido: " + key);
        return ((Number)value).longValue();
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file); return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                if (exc != null) throw exc;
                Files.deleteIfExists(dir); return FileVisitResult.CONTINUE;
            }
        });
    }
}
