package com.lunarhavenx.client.tweak;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Testes sem Minecraft: rode com o classpath do launchwrapper e do ASM (scripts/build-standalone.sh). */
public final class StandaloneTests {
    private static int failures;

    private static void check(boolean ok, String what) {
        System.out.println((ok ? "ok    " : "FALHA ") + what);
        if (!ok) failures++;
    }

    private static final class Loader extends ClassLoader {
        Class<?> define(String name, byte[] b) { return defineClass(name, b, 0, b.length); }
    }

    /** Gera uma ClientBrandRetriever falsa: getClientModName() devolve "vanilla". */
    private static byte[] fakeBrandRetriever() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC, "net/minecraft/client/ClientBrandRetriever", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "getClientModName", "()Ljava/lang/String;", null, null);
        mv.visitCode();
        mv.visitLdcInsn("vanilla");
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        BrandTransformer t = new BrandTransformer();

        byte[] original = fakeBrandRetriever();
        byte[] patched = t.transform("net.minecraft.client.ClientBrandRetriever", "net.minecraft.client.ClientBrandRetriever", original);
        check(patched != original, "transformer reescreve ClientBrandRetriever");
        Class<?> c = new Loader().define("net.minecraft.client.ClientBrandRetriever", patched);
        check("lunarhavenx".equals(c.getMethod("getClientModName").invoke(null)), "getClientModName() devolve lunarhavenx");

        byte[] other = new byte[]{1, 2, 3};
        check(t.transform("a.b.C", "a.b.C", other) == other, "outras classes ficam intactas");
        check(t.transform("x", "x", null) == null, "bytes nulos são aceitos");
        check(t.transform("net.minecraft.client.ClientBrandRetriever", null, original) != original, "funciona sem transformedName");

        LHXTweaker tw = new LHXTweaker();
        List<String> in = Arrays.asList("--username", "Steve", "--accessToken", "0");
        tw.acceptOptions(in, new File("/g"), new File("/a"), "LunarHavenX-1.8.9");
        List<String> out = Arrays.asList(tw.getLaunchArguments());
        check(out.containsAll(in), "argumentos do jogo preservados");
        check(out.contains("--version") && out.contains("LunarHavenX-1.8.9"), "--version devolvido ao jogo");
        check(out.contains("--gameDir") && out.contains(new File("/g").getAbsolutePath()), "--gameDir devolvido ao jogo");
        check(out.contains("--assetsDir"), "--assetsDir devolvido ao jogo");
        check("net.minecraft.client.main.Main".equals(tw.getLaunchTarget()), "alvo é o Main do Minecraft");

        LHXTweaker tw2 = new LHXTweaker();
        tw2.acceptOptions(Arrays.asList("--version", "X"), null, null, "Y");
        check(Arrays.asList(tw2.getLaunchArguments()).indexOf("--version") == Arrays.asList(tw2.getLaunchArguments()).lastIndexOf("--version"),
              "--version não é duplicado");

        System.out.println(failures == 0 ? "\nTudo ok" : "\n" + failures + " falha(s)");
        System.exit(failures == 0 ? 0 : 1);
    }
}
