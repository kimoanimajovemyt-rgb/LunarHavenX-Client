package com.lunarhavenx.client.hooks;

import java.util.ArrayList;
import java.util.List;

/** Versão falsa só para o teste do HookTransformer (a verdadeira fica no cliente, compilada contra o Minecraft). */
public final class Hooks {
    public static final List<String> LOG = new ArrayList<String>();
    private Hooks() { }
    public static void mark(String s) { LOG.add(s); }
    public static void start() { LOG.add("start"); }
    public static void end() { LOG.add("end"); }
    public static Object arg(Object o) { LOG.add("arg:" + o); return "trocado"; }
    public static void field(Object o) { LOG.add("field:" + o); }
}
