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

    /** Gera a classe falsa a/T com run(), open(Object) e o campo f, para testar os ganchos. */
    private static byte[] fakeTarget() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC, "a/T", null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC, "f", "Ljava/lang/Object;", null, null).visitEnd();
        MethodVisitor c = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        c.visitCode();
        c.visitVarInsn(Opcodes.ALOAD, 0);
        c.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        c.visitVarInsn(Opcodes.ALOAD, 0);
        c.visitLdcInsn("FIELD");
        c.visitFieldInsn(Opcodes.PUTFIELD, "a/T", "f", "Ljava/lang/Object;");
        c.visitInsn(Opcodes.RETURN);
        c.visitMaxs(0, 0);
        c.visitEnd();
        MethodVisitor r = cw.visitMethod(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        r.visitCode();
        r.visitLdcInsn("body");
        r.visitMethodInsn(Opcodes.INVOKESTATIC, "com/lunarhavenx/client/hooks/Hooks", "mark", "(Ljava/lang/String;)V", false);
        r.visitInsn(Opcodes.RETURN);
        r.visitMaxs(0, 0);
        r.visitEnd();
        MethodVisitor o = cw.visitMethod(Opcodes.ACC_PUBLIC, "open", "(Ljava/lang/Object;)V", null, null);
        o.visitCode();
        o.visitVarInsn(Opcodes.ALOAD, 1);
        o.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/String", "valueOf", "(Ljava/lang/Object;)Ljava/lang/String;", false);
        o.visitMethodInsn(Opcodes.INVOKESTATIC, "com/lunarhavenx/client/hooks/Hooks", "mark", "(Ljava/lang/String;)V", false);
        o.visitInsn(Opcodes.RETURN);
        o.visitMaxs(0, 0);
        o.visitEnd();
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

        // --- HookTransformer ---
        List<String> spec = Arrays.asList(
            "# comentário",
            "a/T|run|()V|START|start|()V",
            "a/T|run|()V|END|end|()V",
            "a/T|run|()V|START_FIELD|field|(Ljava/lang/Object;)V|f|Ljava/lang/Object;",
            "a/T|open|(Ljava/lang/Object;)V|ARG1|arg|(Ljava/lang/Object;)Ljava/lang/Object;",
            "a/T|naoExiste|()V|START|start|()V",
            "lixo");
        HookTransformer ht = new HookTransformer(spec);
        byte[] target = fakeTarget();
        byte[] hooked = ht.transform("a.T", "a.T", target);
        check(hooked != target, "HookTransformer reescreve a classe alvo");
        check(ht.transform("x.Y", "x.Y", other) == other, "HookTransformer ignora outras classes");
        Class<?> tc = new Loader().define("a.T", hooked);
        Object inst = tc.getConstructor().newInstance();
        com.lunarhavenx.client.hooks.Hooks.LOG.clear();
        tc.getMethod("run").invoke(inst);
        check(Arrays.asList("field:FIELD", "start", "body", "end").equals(com.lunarhavenx.client.hooks.Hooks.LOG),
              "ganchos START_FIELD, START, END na ordem certa: " + com.lunarhavenx.client.hooks.Hooks.LOG);
        com.lunarhavenx.client.hooks.Hooks.LOG.clear();
        tc.getMethod("open", Object.class).invoke(inst, "original");
        check(Arrays.asList("arg:original", "trocado").equals(com.lunarhavenx.client.hooks.Hooks.LOG),
              "gancho ARG1 troca o argumento: " + com.lunarhavenx.client.hooks.Hooks.LOG);
        check(new HookTransformer(Arrays.asList("a/T|run|()V|START|start|()V")).transform("a.T", "a.T", null) == null,
              "HookTransformer aceita bytes nulos");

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
