package com.lunarhavenx.legacy;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Framing para pipes stdin/stdout de um processo filho iniciado pelo launcher.
 * Não cria listener TCP nem expõe uma porta de rede.
 */
public final class LegacyBridgeChannel {
    private static final int MAX_FRAME_BYTES = 256;

    private final DataInputStream input;
    private final DataOutputStream output;

    public LegacyBridgeChannel(InputStream input, OutputStream output) {
        if (input == null || output == null) throw new IllegalArgumentException("Streams obrigatórios");
        this.input = new DataInputStream(input);
        this.output = new DataOutputStream(output);
    }

    public synchronized void send(LegacyPvpSnapshot snapshot) throws IOException {
        byte[] packet = LegacyBridgeCodec.encode(snapshot);
        if (packet.length == 0 || packet.length > MAX_FRAME_BYTES)
            throw new IOException("Tamanho de frame inválido");
        output.writeInt(packet.length);
        output.write(packet);
        output.flush();
    }

    /**
     * Retorna null somente quando o pipe termina antes do início de um novo frame.
     * Um frame parcialmente recebido sempre é tratado como erro.
     */
    public synchronized LegacyPvpSnapshot receive() throws IOException {
        int first = input.read();
        if (first < 0) return null;
        final int length;
        try {
            int b2 = input.readUnsignedByte();
            int b3 = input.readUnsignedByte();
            int b4 = input.readUnsignedByte();
            length = (first << 24) | (b2 << 16) | (b3 << 8) | b4;
        } catch (EOFException truncatedHeader) {
            throw new IOException("Cabeçalho de frame incompleto", truncatedHeader);
        }
        if (length < 6 || length > MAX_FRAME_BYTES)
            throw new IOException("Comprimento de frame inválido");
        byte[] packet = new byte[length];
        input.readFully(packet);
        return LegacyBridgeCodec.decode(packet);
    }
}
