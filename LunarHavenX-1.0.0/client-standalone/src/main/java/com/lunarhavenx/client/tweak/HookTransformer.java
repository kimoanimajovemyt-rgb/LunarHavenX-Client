package com.lunarhavenx.client.tweak;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Injeta chamadas a {@code com.lunarhavenx.client.hooks.Hooks} em métodos do Minecraft (sem Forge).
 * A lista de ganchos vem de {@code /lhx-hooks.txt}, gerada no build já com os nomes OFUSCADOS do 1.8.9:
 * <pre>donoNotch|nomeNotch|descNotch|QUANDO|metodoDoGancho|descDoGancho[|campoNotch|descCampo]</pre>
 * QUANDO: START (no início), END (antes de cada RETURN), ARG1 (substitui o 1º argumento pelo retorno do gancho),
 * START_FIELD (no início, passando o campo this.campo ao gancho).
 * Se um método alvo não existir, imprime um aviso e segue (o jogo continua sem aquele gancho).
 */
public final class HookTransformer implements IClassTransformer {
    static final String HOOKS_CLASS = "com/lunarhavenx/client/hooks/Hooks";

    static final class Hook {
        String owner, name, desc, when, hook, hookDesc, field, fieldDesc;
    }

    private final Map<String, List<Hook>> byClass = new HashMap<String, List<Hook>>();

    public HookTransformer() {
        List<String> lines = new ArrayList<String>();
        InputStream in = HookTransformer.class.getResourceAsStream("/lhx-hooks.txt");
        if (in == null) {
            System.out.println("[" + LHXTweaker.NAME + "] AVISO: lhx-hooks.txt não encontrado; nenhum gancho será instalado");
        } else {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String l;
                while ((l = r.readLine()) != null) lines.add(l);
            } catch (IOException e) {
                System.out.println("[" + LHXTweaker.NAME + "] AVISO: erro lendo lhx-hooks.txt: " + e);
            }
        }
        load(lines);
    }

    /** Para testes. */
    HookTransformer(List<String> lines) {
        load(lines);
    }

    private void load(List<String> lines) {
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            String[] p = t.split("\\|");
            if (p.length < 6) {
                System.out.println("[" + LHXTweaker.NAME + "] AVISO: linha de gancho inválida: " + t);
                continue;
            }
            Hook h = new Hook();
            h.owner = p[0]; h.name = p[1]; h.desc = p[2]; h.when = p[3]; h.hook = p[4]; h.hookDesc = p[5];
            if (p.length >= 8) { h.field = p[6]; h.fieldDesc = p[7]; }
            List<Hook> l = byClass.get(h.owner);
            if (l == null) { l = new ArrayList<Hook>(); byClass.put(h.owner, l); }
            l.add(h);
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || name == null) return bytes;
        List<Hook> hooks = byClass.get(name.replace('.', '/'));
        if (hooks == null) return bytes;
        try {
            return patch(bytes, hooks);
        } catch (RuntimeException e) {
            System.out.println("[" + LHXTweaker.NAME + "] AVISO: falha ao instalar ganchos em " + name + ": " + e);
            return bytes;
        }
    }

    private byte[] patch(byte[] bytes, List<Hook> hooks) {
        ClassNode type = new ClassNode();
        new ClassReader(bytes).accept(type, 0);
        boolean changed = false;
        for (Hook h : hooks) {
            MethodNode target = null;
            for (Object entry : type.methods) {
                MethodNode m = (MethodNode) entry;
                if (m.name.equals(h.name) && m.desc.equals(h.desc)) { target = m; break; }
            }
            if (target == null) {
                System.out.println("[" + LHXTweaker.NAME + "] AVISO: método do gancho não encontrado: " + h.owner + "." + h.name + h.desc + " (" + h.hook + ")");
                continue;
            }
            if (inject(type, target, h)) {
                changed = true;
                System.out.println("[" + LHXTweaker.NAME + "] gancho instalado: " + h.hook + " (" + h.when + ")");
            }
        }
        if (!changed) return bytes;
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(w);
        return w.toByteArray();
    }

    private boolean inject(ClassNode type, MethodNode m, Hook h) {
        boolean isStatic = (m.access & Opcodes.ACC_STATIC) != 0;
        if ("START".equals(h.when)) {
            InsnList code = new InsnList();
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS_CLASS, h.hook, h.hookDesc, false));
            m.instructions.insert(code);
            return true;
        }
        if ("START_FIELD".equals(h.when)) {
            if (isStatic || h.field == null) return false;
            InsnList code = new InsnList();
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new FieldInsnNode(Opcodes.GETFIELD, h.owner, h.field, h.fieldDesc));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS_CLASS, h.hook, h.hookDesc, false));
            m.instructions.insert(code);
            return true;
        }
        if ("ARG1".equals(h.when)) {
            if (isStatic) return false;
            Type[] args = Type.getArgumentTypes(m.desc);
            if (args.length < 1 || args[0].getSort() != Type.OBJECT) return false;
            InsnList code = new InsnList();
            code.add(new VarInsnNode(Opcodes.ALOAD, 1));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS_CLASS, h.hook, h.hookDesc, false));
            code.add(new VarInsnNode(Opcodes.ASTORE, 1));
            m.instructions.insert(code);
            return true;
        }
        if ("END".equals(h.when)) {
            boolean any = false;
            AbstractInsnNode[] all = m.instructions.toArray();
            for (AbstractInsnNode n : all) {
                if (n.getOpcode() == Opcodes.RETURN) {
                    m.instructions.insertBefore(n, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS_CLASS, h.hook, h.hookDesc, false));
                    any = true;
                }
            }
            return any;
        }
        System.out.println("[" + LHXTweaker.NAME + "] AVISO: tipo de gancho desconhecido: " + h.when);
        return false;
    }
}
