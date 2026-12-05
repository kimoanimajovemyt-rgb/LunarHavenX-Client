package com.lunarhavenx.legacy;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.FrameNode;

/**
 * Hooks versionados para o bytecode vanilla 1.8.9:
 * - Main.main(String[]) inicializa o runtime;
 * - GuiIngame.renderGameOverlay(float) desenha o HUD ao final do overlay;
 * - Minecraft.clickMouse/rightClickMouse contam cliques reais, sem automatizá-los.
 *
 * Alvos e descritores seguem os nomes obfuscados de 1.8.9. Se a forma esperada
 * não existir, a classe original é preservada e o diagnóstico é explícito.
 */
public final class LegacyBootstrapTransformer implements IClassTransformer {
    private static final String MAIN_CLASS = "net.minecraft.client.main.Main";
    private static final String GUI_CLASS = "net.minecraft.client.gui.GuiIngame";
    private static final String MINECRAFT_CLASS = "net.minecraft.client.Minecraft";
    private static final String BOOTSTRAP = "com/lunarhavenx/legacy/LegacyClientBootstrap";
    private static final String HUD = "com/lunarhavenx/legacy/LegacyHudRenderer";

    private static volatile boolean mainTransformed;
    private static volatile boolean hudTransformed;
    private static volatile boolean inputTransformed;

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) return null;
        try {
            if (matches(name, transformedName, MAIN_CLASS)) return transformMain(basicClass);
            if (matches(name, transformedName, GUI_CLASS) || "avo".equals(name)) return transformHud(basicClass);
            if (matches(name, transformedName, MINECRAFT_CLASS) || "ave".equals(name)) return transformInput(basicClass);
        } catch (Throwable error) {
            System.err.println("[LunarHavenX] Transformação 1.8.9 falhou para " + name + ": " + error);
        }
        return basicClass;
    }

    private static boolean matches(String name, String transformedName, String deobfuscated) {
        return deobfuscated.equals(name) || deobfuscated.equals(transformedName);
    }

    private byte[] transformMain(byte[] basicClass) {
        ClassReader reader = new ClassReader(basicClass);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        for (MethodNode method : node.methods) {
            if ("main".equals(method.name) && "([Ljava/lang/String;)V".equals(method.desc)) {
                InsnList hook = new InsnList();
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOOTSTRAP,
                        "onGameStart", "()V", false));
                method.instructions.insert(hook);
                mainTransformed = true;
                return write(reader, node);
            }
        }
        System.err.println("[LunarHavenX] Main.main(String[]) não encontrado.");
        return basicClass;
    }

    private byte[] transformHud(byte[] basicClass) {
        ClassReader reader = new ClassReader(basicClass);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        for (MethodNode method : node.methods) {
            // GuiIngame.renderGameOverlay(float) -> avo.a(F)V em 1.8.9.
            if ("a".equals(method.name) && "(F)V".equals(method.desc)) {
                boolean injected = false;
                for (AbstractInsnNode instruction = method.instructions.getFirst();
                     instruction != null; instruction = instruction.getNext()) {
                    if (instruction.getOpcode() == Opcodes.RETURN) {
                        InsnList hook = new InsnList();
                        hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        hook.add(new VarInsnNode(Opcodes.FLOAD, 1));
                        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HUD,
                                "render", "(Ljava/lang/Object;F)V", false));
                        method.instructions.insertBefore(instruction, hook);
                        injected = true;
                    }
                }
                if (injected) {
                    hudTransformed = true;
                    return write(reader, node);
                }
            }
        }
        System.err.println("[LunarHavenX] GuiIngame.renderGameOverlay(float) não encontrado.");
        return basicClass;
    }

    private byte[] transformInput(byte[] basicClass) {
        ClassReader reader = new ClassReader(basicClass);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        boolean left = false;
        boolean right = false;
        for (MethodNode method : node.methods) {
            if ("aw".equals(method.name) && "()V".equals(method.desc)) {
                injectClick(method, true);
                left = true;
            } else if ("ax".equals(method.name) && "()V".equals(method.desc)) {
                injectClick(method, false);
                right = true;
            }
        }
        if (left && right) {
            inputTransformed = true;
            return write(reader, node);
        }
        System.err.println("[LunarHavenX] clickMouse/rightClickMouse não encontrados; CPS ficará indisponível.");
        return basicClass;
    }

    private static void injectClick(MethodNode method, boolean left) {
        InsnList hook = new InsnList();
        LabelNode allowVanillaClick = new LabelNode();
        // Durante a edição, o clique é consumido pelo editor e não chega ao mundo.
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HUD,
                "isEditorOpen", "()Z", false));
        hook.add(new JumpInsnNode(Opcodes.IFEQ, allowVanillaClick));
        hook.add(new InsnNode(Opcodes.RETURN));
        hook.add(allowVanillaClick);
        // O alvo usa o mesmo estado de locals da entrada do método (this).
        hook.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        hook.add(new InsnNode(left ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOOTSTRAP,
                "onMouseClick", "(Z)V", false));
        method.instructions.insert(hook);
    }

    private static byte[] write(ClassReader reader, ClassNode node) {
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static boolean wasMainTransformed() { return mainTransformed; }
    public static boolean wasHudTransformed() { return hudTransformed; }
    public static boolean wasInputTransformed() { return inputTransformed; }
}
