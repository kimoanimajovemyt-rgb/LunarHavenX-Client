package com.lunarhavenx.tools;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Ferramenta de BUILD (não vai no cliente): traduz nomes do Minecraft 1.8.9 entre o ofuscado (notch, "ave")
 * e os nomes legíveis do MCP (stable_22, "Minecraft"), usando o joined.srg + methods.csv/fields.csv.
 * <pre>
 *   deobf  &lt;minecraft.jar&gt; &lt;mcp-srg.zip&gt; &lt;mcp-stable.zip&gt; &lt;saida-deobf.jar&gt;
 *   reobf  &lt;pasta-classes&gt; &lt;deobf.jar&gt; &lt;mcp-srg.zip&gt; &lt;mcp-stable.zip&gt; &lt;pasta-saida&gt;
 *   hooks  &lt;hooks.spec&gt; &lt;mcp-srg.zip&gt; &lt;mcp-stable.zip&gt; &lt;saida-lhx-hooks.txt&gt;
 * </pre>
 */
public final class McTool {
    private McTool() { }

    // ------------------------------------------------------------------ mapeamentos
    static final class Maps {
        final Map<String, String> clsN2M = new HashMap<String, String>();
        final Map<String, String> clsM2N = new HashMap<String, String>();
        /** "donoN.nomeN descN" -> nome MCP */
        final Map<String, String> methN = new HashMap<String, String>();
        /** "donoN.nomeN" -> nome MCP */
        final Map<String, String> fieldN = new HashMap<String, String>();
        /** "donoM.nomeM descM" -> nome notch */
        final Map<String, String> methM = new HashMap<String, String>();
        /** "donoM.nomeM" -> nome notch */
        final Map<String, String> fieldM = new HashMap<String, String>();
        /** "donoM.nomeM descM" -> exceções declaradas (joined.exc do MCP; o jogo original não as guarda) */
        final Map<String, String[]> excM = new HashMap<String, String[]>();
        int conflicts;

        static Maps load(File srgZip, File mcpZip) throws IOException {
            Map<String, String> methodNames = readCsv(mcpZip, "methods.csv");
            Map<String, String> fieldNames = readCsv(mcpZip, "fields.csv");
            List<String> srg = readZipLines(srgZip, "joined.srg");
            Maps m = new Maps();
            for (String line : srg) {
                if (line.startsWith("CL: ")) {
                    String[] p = line.split(" ");
                    if (p.length >= 3) { m.clsN2M.put(p[1], p[2]); m.clsM2N.put(p[2], p[1]); }
                }
            }
            for (String line : srg) {
                String[] p = line.split(" ");
                if (line.startsWith("FD: ") && p.length >= 3) {
                    String on = owner(p[1]), nn = name(p[1]);
                    String om = owner(p[2]), sn = name(p[2]);
                    String mcp = fieldNames.containsKey(sn) ? fieldNames.get(sn) : sn;
                    m.fieldN.put(on + "." + nn, mcp);
                    if (m.fieldM.put(om + "." + mcp, nn) != null) m.conflicts++;
                } else if (line.startsWith("MD: ") && p.length >= 5) {
                    String on = owner(p[1]), nn = name(p[1]);
                    String om = owner(p[3]), sn = name(p[3]);
                    String mcp = methodNames.containsKey(sn) ? methodNames.get(sn) : sn;
                    m.methN.put(on + "." + nn + p[2], mcp);
                    if (m.methM.put(om + "." + mcp + p[4], nn) != null) m.conflicts++;
                }
            }
            try {
                for (String line : readZipLines(srgZip, "joined.exc")) {
                    int eq = line.indexOf('=');
                    int par = line.indexOf('(');
                    if (eq < 0 || par < 0 || par > eq || line.startsWith("#")) continue;
                    String left = line.substring(0, par);
                    int dot = left.lastIndexOf('.');
                    if (dot < 0) continue;
                    String right = line.substring(eq + 1);
                    int bar = right.indexOf('|');
                    String excs = bar < 0 ? right : right.substring(0, bar);
                    if (excs.isEmpty()) continue;
                    String sn = left.substring(dot + 1);
                    String mcp = methodNames.containsKey(sn) ? methodNames.get(sn) : sn;
                    m.excM.put(left.substring(0, dot) + "." + mcp + line.substring(par, eq), excs.split(","));
                }
            } catch (IOException noExc) {
                System.out.println("[mctool] aviso: joined.exc ausente, 'throws' não serão restaurados");
            }
            System.out.println("[mctool] mapeamentos: " + m.clsN2M.size() + " classes, " + m.methN.size() + " métodos, "
                    + m.fieldN.size() + " campos, " + m.excM.size() + " métodos com exceções (nomes MCP: " + methodNames.size() + " métodos, " + fieldNames.size() + " campos, conflitos: " + m.conflicts + ")");
            if (m.clsN2M.isEmpty() || m.methN.isEmpty()) throw new IOException("joined.srg vazio ou em formato inesperado");
            return m;
        }

        static String owner(String full) { return full.substring(0, full.lastIndexOf('/')); }
        static String name(String full) { return full.substring(full.lastIndexOf('/') + 1); }
    }

    static List<String> readZipLines(File zip, String entryName) throws IOException {
        try (ZipFile z = new ZipFile(zip)) {
            ZipEntry e = z.getEntry(entryName);
            if (e == null) {
                // procura em subpastas
                Enumeration<? extends ZipEntry> en = z.entries();
                while (en.hasMoreElements()) {
                    ZipEntry c = en.nextElement();
                    if (c.getName().endsWith("/" + entryName)) { e = c; break; }
                }
            }
            if (e == null) throw new IOException(entryName + " não encontrado em " + zip);
            List<String> out = new ArrayList<String>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(z.getInputStream(e), StandardCharsets.UTF_8))) {
                String l;
                while ((l = r.readLine()) != null) out.add(l);
            }
            return out;
        }
    }

    /** methods.csv / fields.csv: "searge,name,side,desc" (cabeçalho na 1ª linha). */
    static Map<String, String> readCsv(File zip, String entry) throws IOException {
        Map<String, String> out = new HashMap<String, String>();
        List<String> lines = readZipLines(zip, entry);
        for (int i = 1; i < lines.size(); i++) {
            String l = lines.get(i);
            int a = l.indexOf(',');
            if (a <= 0) continue;
            int b = l.indexOf(',', a + 1);
            out.put(l.substring(0, a), b < 0 ? l.substring(a + 1) : l.substring(a + 1, b));
        }
        return out;
    }

    // ------------------------------------------------------------------ hierarquia
    static final class Hier {
        final Map<String, String[]> info = new HashMap<String, String[]>();

        void add(byte[] classBytes) {
            ClassReader r = new ClassReader(classBytes);
            List<String> l = new ArrayList<String>();
            if (r.getSuperName() != null) l.add(r.getSuperName());
            Collections.addAll(l, r.getInterfaces());
            info.put(r.getClassName(), l.toArray(new String[0]));
        }

        void addJar(File jar) throws IOException {
            try (JarFile jf = new JarFile(jar)) {
                Enumeration<JarEntry> en = jf.entries();
                while (en.hasMoreElements()) {
                    JarEntry e = en.nextElement();
                    if (!e.getName().endsWith(".class")) continue;
                    try (InputStream in = jf.getInputStream(e)) { add(readAll(in)); }
                }
            }
        }

        void addDir(Path dir) throws IOException {
            for (Path p : classFiles(dir)) add(Files.readAllBytes(p));
        }

        String find(String owner, String rest, Map<String, String> table) {
            String v = table.get(owner + "." + rest);
            if (v != null) return v;
            String[] parents = info.get(owner);
            if (parents == null) return null;
            for (String p : parents) {
                v = find(p, rest, table);
                if (v != null) return v;
            }
            return null;
        }
    }

    static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toByteArray();
    }

    static List<Path> classFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(p -> p.toString().endsWith(".class")).collect(Collectors.toList());
        }
    }

    // ------------------------------------------------------------------ remappers
    static final class Deobf extends Remapper {
        final Maps m; final Hier h;
        Deobf(Maps m, Hier h) { this.m = m; this.h = h; }
        @Override public String map(String n) { String r = m.clsN2M.get(n); return r != null ? r : n; }
        @Override public String mapMethodName(String owner, String name, String desc) {
            if (name.charAt(0) == '<' || owner.charAt(0) == '[') return name;
            String r = h.find(owner, name + desc, m.methN);
            return r != null ? r : name;
        }
        @Override public String mapFieldName(String owner, String name, String desc) {
            if (owner.charAt(0) == '[') return name;
            String r = h.find(owner, name, m.fieldN);
            return r != null ? r : name;
        }
    }

    static final class Reobf extends Remapper {
        final Maps m; final Hier h;
        Reobf(Maps m, Hier h) { this.m = m; this.h = h; }
        @Override public String map(String n) { String r = m.clsM2N.get(n); return r != null ? r : n; }
        @Override public String mapMethodName(String owner, String name, String desc) {
            if (name.charAt(0) == '<' || owner.charAt(0) == '[') return name;
            String r = h.find(owner, name + desc, m.methM);
            return r != null ? r : name;
        }
        @Override public String mapFieldName(String owner, String name, String desc) {
            if (owner.charAt(0) == '[') return name;
            String r = h.find(owner, name, m.fieldM);
            return r != null ? r : name;
        }
    }

    /** Restaura as cláusulas "throws" (o jogo ofuscado não as guarda, mas o javac exige que casem ao sobrescrever). */
    static final class ExcAdder extends org.objectweb.asm.ClassVisitor {
        final Map<String, String[]> table;
        String cls;
        ExcAdder(org.objectweb.asm.ClassVisitor cv, Map<String, String[]> table) {
            super(org.objectweb.asm.Opcodes.ASM9, cv);
            this.table = table;
        }
        @Override public void visit(int v, int acc, String name, String sig, String sup, String[] ifs) {
            cls = name;
            super.visit(v, acc, name, sig, sup, ifs);
        }
        @Override public org.objectweb.asm.MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] exc) {
            String[] add = table == null ? null : table.get(cls + "." + name + desc);
            if (add != null) {
                java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<String>();
                if (exc != null) Collections.addAll(all, exc);
                Collections.addAll(all, add);
                exc = all.toArray(new String[0]);
            }
            return super.visitMethod(acc, name, desc, sig, exc);
        }
    }

    static byte[] remap(byte[] in, Remapper r) { return remap(in, r, null); }

    static byte[] remap(byte[] in, Remapper r, Map<String, String[]> exceptions) {
        ClassReader cr = new ClassReader(in);
        ClassWriter cw = new ClassWriter(0);
        cr.accept(new ClassRemapper(exceptions == null ? cw : new ExcAdder(cw, exceptions), r), 0);
        return cw.toByteArray();
    }

    // ------------------------------------------------------------------ comandos
    static void deobf(File mcJar, File srgZip, File mcpZip, File outJar) throws IOException {
        Maps m = Maps.load(srgZip, mcpZip);
        Hier h = new Hier();
        h.addJar(mcJar);
        Deobf r = new Deobf(m, h);
        int n = 0;
        try (JarFile jf = new JarFile(mcJar); JarOutputStream out = new JarOutputStream(Files.newOutputStream(outJar.toPath()))) {
            Enumeration<JarEntry> en = jf.entries();
            while (en.hasMoreElements()) {
                JarEntry e = en.nextElement();
                if (!e.getName().endsWith(".class")) continue;
                byte[] in;
                try (InputStream is = jf.getInputStream(e)) { in = readAll(is); }
                byte[] mapped = remap(in, r, m.excM);
                String internal = e.getName().substring(0, e.getName().length() - 6);
                String outName = r.map(internal);
                out.putNextEntry(new ZipEntry(outName + ".class"));
                out.write(mapped);
                out.closeEntry();
                n++;
            }
        }
        System.out.println("[mctool] deobf: " + n + " classes -> " + outJar);
    }

    static void reobf(Path classesDir, File deobfJar, File srgZip, File mcpZip, Path outDir) throws IOException {
        Maps m = Maps.load(srgZip, mcpZip);
        Hier h = new Hier();
        h.addJar(deobfJar);
        h.addDir(classesDir);
        Reobf r = new Reobf(m, h);
        int n = 0;
        for (Path p : classFiles(classesDir)) {
            byte[] mapped = remap(Files.readAllBytes(p), r);
            String internal = new ClassReader(Files.readAllBytes(p)).getClassName();
            Path dest = outDir.resolve(r.map(internal) + ".class");
            Files.createDirectories(dest.getParent());
            Files.write(dest, mapped);
            n++;
        }
        System.out.println("[mctool] reobf: " + n + " classes -> " + outDir);
    }

    private static final Pattern CLS = Pattern.compile("L([^;]+);");

    static String mapDesc(String desc, Maps m) {
        Matcher mt = CLS.matcher(desc);
        StringBuffer sb = new StringBuffer();
        while (mt.find()) {
            String n = m.clsM2N.get(mt.group(1));
            mt.appendReplacement(sb, Matcher.quoteReplacement("L" + (n != null ? n : mt.group(1)) + ";"));
        }
        mt.appendTail(sb);
        return sb.toString();
    }

    /** Linha do spec: QUANDO|donoMCP|nomeMCP+descMCP|gancho|descGancho[|campoMCP|tipoCampoMCP] */
    static void hooks(File spec, File srgZip, File mcpZip, File out) throws IOException {
        Maps m = Maps.load(srgZip, mcpZip);
        List<String> res = new ArrayList<String>();
        boolean bad = false;
        for (String line : Files.readAllLines(spec.toPath(), StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            String[] p = t.split("\\|");
            if (p.length < 5) { System.out.println("[mctool] ERRO: linha inválida: " + t); bad = true; continue; }
            String when = p[0], ownerM = p[1], hook = p[3], hookDesc = p[4];
            int par = p[2].indexOf('(');
            String nameM = p[2].substring(0, par), descM = p[2].substring(par);
            String ownerN = m.clsM2N.get(ownerM);
            String nameN = m.methM.get(ownerM + "." + nameM + descM);
            if (ownerN == null || nameN == null) {
                bad = true;
                System.out.println("[mctool] ERRO: método não encontrado nos mapeamentos: " + ownerM + "." + nameM + descM);
                for (String k : m.methM.keySet()) {
                    if (k.startsWith(ownerM + ".") && k.contains(nameM.substring(0, Math.min(5, nameM.length()))))
                        System.out.println("[mctool]   parecido: " + k);
                }
                continue;
            }
            StringBuilder sb = new StringBuilder();
            sb.append(ownerN).append('|').append(nameN).append('|').append(mapDesc(descM, m)).append('|')
              .append(when).append('|').append(hook).append('|').append(mapDesc(hookDesc, m));
            if (p.length >= 7) {
                String fieldN = m.fieldM.get(ownerM + "." + p[5]);
                if (fieldN == null) {
                    bad = true;
                    System.out.println("[mctool] ERRO: campo não encontrado: " + ownerM + "." + p[5]);
                    for (String k : m.fieldM.keySet()) if (k.startsWith(ownerM + ".")) System.out.println("[mctool]   campo existente: " + k);
                    continue;
                }
                sb.append('|').append(fieldN).append('|').append(mapDesc(p[6], m));
            }
            res.add(sb.toString());
        }
        if (bad) throw new IOException("há ganchos sem correspondência nos mapeamentos (veja os ERRO acima)");
        Files.write(out.toPath(), res, StandardCharsets.UTF_8);
        System.out.println("[mctool] hooks: " + res.size() + " ganchos -> " + out);
    }

    public static void main(String[] a) throws Exception {
        try {
            if (a.length == 5 && a[0].equals("deobf")) deobf(new File(a[1]), new File(a[2]), new File(a[3]), new File(a[4]));
            else if (a.length == 6 && a[0].equals("reobf")) reobf(new File(a[1]).toPath(), new File(a[2]), new File(a[3]), new File(a[4]), new File(a[5]).toPath());
            else if (a.length == 5 && a[0].equals("hooks")) hooks(new File(a[1]), new File(a[2]), new File(a[3]), new File(a[4]));
            else {
                System.err.println("uso: deobf|reobf|hooks (veja o cabeçalho da classe)");
                System.exit(2);
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
