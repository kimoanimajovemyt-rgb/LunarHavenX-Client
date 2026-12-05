package com.lunarhavenx.legacy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Protocolo binário local versionado entre o runtime moderno e o bridge Java 8.
 * O transporte (pipe/socket local) será fornecido pelo launcher; não abre portas de rede.
 */
public final class LegacyBridgeCodec {
    public static final int MAGIC = 0x4C485831; // LHX1
    public static final short PROTOCOL_VERSION = 1;
    private static final int MAX_PACKET_BYTES = 256;

    private LegacyBridgeCodec() { }

    public static byte[] encode(LegacyPvpSnapshot snapshot) throws IOException {
        if (snapshot == null) throw new IllegalArgumentException("Snapshot obrigatório");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(96);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(MAGIC);
        out.writeShort(PROTOCOL_VERSION);
        out.writeInt(snapshot.getFps());
        out.writeInt(snapshot.getPingMs());
        out.writeInt(snapshot.getLeftCps());
        out.writeInt(snapshot.getRightCps());
        out.writeInt(snapshot.getPressedKeys());
        out.writeDouble(snapshot.getX());
        out.writeDouble(snapshot.getY());
        out.writeDouble(snapshot.getZ());
        out.writeFloat(snapshot.getHealth());
        out.writeInt(snapshot.getArmor());
        out.writeInt(snapshot.getActiveEffects());
        out.writeLong(snapshot.getSessionMillis());
        out.flush();
        byte[] packet = bytes.toByteArray();
        if (packet.length > MAX_PACKET_BYTES) throw new IOException("Pacote LHX excede o limite");
        return packet;
    }

    public static LegacyPvpSnapshot decode(byte[] packet) throws IOException {
        if (packet == null || packet.length < 6 || packet.length > MAX_PACKET_BYTES)
            throw new IOException("Tamanho de pacote LHX inválido");
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(packet));
        if (in.readInt() != MAGIC) throw new IOException("Assinatura LHX inválida");
        if (in.readShort() != PROTOCOL_VERSION) throw new IOException("Versão de protocolo incompatível");
        try {
            LegacyPvpSnapshot snapshot = new LegacyPvpSnapshot(
                    in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt(),
                    in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(),
                    in.readInt(), in.readInt(), in.readLong());
            if (in.available() != 0) throw new IOException("Dados extras no pacote LHX");
            return snapshot;
        } catch (IllegalArgumentException error) {
            throw new IOException("Snapshot LHX inválido", error);
        }
    }
}
