package com.lunarhavenx.launcher.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Gerencia runtimes Temurin compatíveis com cada geração do Minecraft. */
public final class JavaRuntime {
    private JavaRuntime() { }
    private static final Pattern VERSION = Pattern.compile("version \\"([^\\"]+)\\"");

    public static int parseMajor(String output) {
        Matcher m = VERSION.matcher(output == null ? "" : output);
        if (!m.find()) return -1;
        try {
            String[] p = m.group(1).split("[._\\-+]");
            return p[0].equals("1") && p.length > 1 ? Integer.parseInt(p[1]) : Integer.parseInt(p[0]);
        } catch (NumberFormatException e) { return -1; }
    }

    static int majorOf(Path java) {
        try {
            Process pr = new ProcessBuilder(java.toString(), "-version").redirectErrorStream(true).start();
            StringBuilder b = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(pr.getInputStream()))) {
                String line; while ((line = r.readLine()) != null) b.append(line).append('\n');
            }
            if (!pr.waitFor(10, TimeUnit.SECONDS)) pr.destroyForcibly();
            return parseMajor(b.toString());
        } catch (Exception e) { return -1; }
    }

    private static String exe() { return Platform.osName().equals("windows") ? "java.exe" : "java"; }

    private static Path findBundled(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return null;
        try (Stream<Path> s = Files.walk(dir, 5)) {
            return s.filter(p -> p.getFileName().toString().equals(exe()) &&
                    p.getParent() != null && p.getParent().getFileName().toString().equals("bin")).findFirst().orElse(null);
        }
    }

    public static Path find8(Path root, String configured, Progress p) throws IOException {
        return find(root, configured, 8, p);
    }

    public static Path find(Path root, String configured, int requiredMajor, Progress p) throws IOException {
        List<Path> candidates = new ArrayList<>();
        if (configured != null && !configured.trim().isEmpty()) candidates.add(Paths.get(configured.trim()));
        Path bundled = findBundled(root.resolve("runtime").resolve("java" + requiredMajor));
        if (bundled != null) candidates.add(bundled);
        String jh = System.getenv("JAVA_HOME");
        if (jh != null) candidates.add(Paths.get(jh, "bin", exe()));
        String path = System.getenv("PATH");
        if (path != null) for (String dir : path.split(java.util.regex.Pattern.quote(System.getProperty("path.separator"))))
            candidates.add(Paths.get(dir, exe()));
        for (Path c : candidates) if (Files.isRegularFile(c) && majorOf(c) == requiredMajor) return c;
        p.update("Baixando Java " + requiredMajor + " (Eclipse Temurin)…", -1);
        return downloadTemurin(root, requiredMajor, p);
    }

    static Path downloadTemurin(Path root, int major, Progress p) throws IOException {
        String os = Platform.osName().equals("osx") ? "mac" : Platform.osName();
        String arch = Platform.isArm() ? "aarch64" : "x64";
        String url = "https://api.adoptium.net/v3/binary/latest/" + major + "/ga/" + os + "/" + arch + "/jre/hotspot/normal/eclipse";
        Path dir = root.resolve("runtime").resolve("java" + major);
        Files.createDirectories(dir);
        boolean zip = Platform.osName().equals("windows");
        Path archive = dir.resolve("temurin-" + major + (zip ? ".zip" : ".tar.gz"));
        final long[] got = {0};
        Http.download(url, archive, n -> { got[0] += n; p.update("Baixando Java " + major + "… " + (got[0] / 1048576) + " MB", -1); });
        p.update("Extraindo Java " + major + "…", -1);
        if (zip) unzip(archive, dir);
        else {
            Process pr = new ProcessBuilder("tar", "-xzf", archive.toString(), "-C", dir.toString()).inheritIO().start();
            try { if (pr.waitFor() != 0) throw new IOException("tar falhou ao extrair o Java " + major); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException(e); }
        }
        Files.deleteIfExists(archive);
        Path java = findBundled(dir);
        if (java == null) throw new IOException("Java " + major + " baixado, mas o executável não foi encontrado.");
        java.toFile().setExecutable(true);
        if (majorOf(java) != major) throw new IOException("O runtime baixado não corresponde ao Java " + major + ".");
        return java;
    }

    static void unzip(Path zip, Path dest) throws IOException {
        try (ZipInputStream z = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                Path out = dest.resolve(e.getName()).normalize();
                if (!out.startsWith(dest.normalize())) throw new IOException("Entrada de zip suspeita: " + e.getName());
                if (e.isDirectory()) { Files.createDirectories(out); continue; }
                Files.createDirectories(out.getParent());
                try (OutputStream o = Files.newOutputStream(out)) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = z.read(buf)) > 0) o.write(buf, 0, n);
                }
            }
        }
    }
}