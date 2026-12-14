package com.lunarhavenx.client.tweak;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Troca a marca do cliente ("vanilla") por "lunarhavenx" em {@code ClientBrandRetriever.getClientModName()}.
 * Essa classe não é ofuscada no Minecraft 1.8.9, então não precisamos de mapeamentos. Aparece na tela F3
 * e nos relatórios de crash. Se a classe ou o método não forem encontrados, o bytecode original é mantido.
 */
public final class BrandTransformer implements IClassTransformer {
    static final String TARGET = "net.minecraft.client.ClientBrandRetriever";
    static final String BRAND = "lunarhavenx";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !TARGET.equals(transformedName == null ? name : transformedName)) {
            return bytes;
        }
        try {
            return patch(bytes);
        } catch (RuntimeException e) {
            System.out.println("[" + LHXTweaker.NAME + "] AVISO: não foi possível aplicar a marca: " + e);
            return bytes;
        }
    }

    /** Visível ao pacote para teste. */
    static byte[] patch(byte[] bytes) {
        ClassNode type = new ClassNode();
        new ClassReader(bytes).accept(type, 0);
        for (Object entry : type.methods) { // ASM 5: lista sem tipo
            MethodNode method = (MethodNode) entry;
            if ("getClientModName".equals(method.name) && "()Ljava/lang/String;".equals(method.desc)) {
                InsnList body = new InsnList();
                body.add(new LdcInsnNode(BRAND));
                body.add(new InsnNode(Opcodes.ARETURN));
                method.instructions = body;
                method.tryCatchBlocks.clear();
                method.localVariables = null;
                method.maxStack = 1;
                ClassWriter writer = new ClassWriter(0);
                type.accept(writer);
                System.out.println("[" + LHXTweaker.NAME + "] marca do cliente aplicada: " + BRAND);
                return writer.toByteArray();
            }
        }
        System.out.println("[" + LHXTweaker.NAME + "] AVISO: getClientModName não encontrado; marca não aplicada.");
        return bytes;
    }
}
