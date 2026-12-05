package com.lunarhavenx.client.core;

/**
 * Contrato de ciclo de vida compartilhado por integrações específicas do Minecraft.
 * Implementações não devem expor classes internas da versão ao launcher ou ao núcleo.
 */
public interface MinecraftVersionAdapter {
    VersionAdapterDescriptor descriptor();

    /** Chamado uma vez quando o runtime conecta o adaptador à sessão do jogo. */
    void initialize(VersionAdapterContext context);

    /** Chamado pelo ciclo de atualização do cliente, com tempo monotônico em milissegundos. */
    void tick(long monotonicMillis);

    /** Chamado ao encerrar a sessão ou descarregar o adaptador. */
    void shutdown();
}
