package com.oracle.dalvik;

/**
 * JNI entry-point contract used by the pinned Amethyst Android engine.
 *
 * The matching native implementation is provided by libpojavexec.so.
 * This declaration alone does not provide a JVM implementation.
 */
public final class VMLauncher {
    private VMLauncher() {
    }

    public static native int launchJVM(String[] args);
}
