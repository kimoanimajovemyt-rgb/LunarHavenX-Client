package com.lunarhavenx.legacy;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Injeta apenas uma chamada de bootstrap no main estável do cliente 1.8.9.
 * O hook de renderização/HUD será adicionado depois de validar os nomes de
 * classes e métodos do bytecode distribuído, sem presumir nomes MCP em produção.
 */
public final class LegacyBootstrapTransformer implements IClassTransformer {
    private static final String MAIN_CLASS = "net.minecraft.client.main.Main";
    private static final String BOOTSTRAP = "com/lunarhavenx/legacy/LegacyClientBootstrap";

    private static volatile boolean transformed;

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) return null;
        if (!MAIN_CLASS.equals(name) && !MAIN_CLASS.equals(transformedName)) return basicClass;

        try {
            ClassReader reader = new ClassReader(basicClass);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);

            for (MethodNode method : node.methods) {
                if ("main".equals(method.name) && "([Ljava/lang/String;)V".equals(method.desc)) {
                    InsnList hook = new InsnList();
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOOTSTRAP,
                            "onGameStart", "()V", false));
                    method.instructions.insert(hook);

                    ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
                    node.accept(writer);
                    transformed = true;
                    System.out.println("[LunarHavenX] Bootstrap 1.8.9 conectado ao ponto de entrada.");
                    return writer.toByteArray();
                }
            }
            System.err.println("[LunarHavenX] Ponto de entrada main(String[]) não encontrado; transformação ignorada.");
        } catch (Throwable error) {
            System.err.println("[LunarHavenX] Falha ao transformar o ponto de entrada 1.8.9: " + error);
        }
        return basicClass;
    }

    public static boolean wasTransformed() {
        return transformed;
    }
}
