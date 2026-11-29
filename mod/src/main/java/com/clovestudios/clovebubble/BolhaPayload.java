package com.clovestudios.clovebubble;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// Servidor -> cliente. Um pacote só, o campo lugar diz o que é:
// CABECA   balão em cima da entidade `entidade`
// TELA     diálogo na tela, `quem` é o nome de quem fala
// HOTBAR   linha em cima da hotbar
// ESTILO   o jogador `quem` (uuid) agora fala com o `estilo`
// LICENCA  `texto` é a licença do servidor; o cliente só liga o mod se a assinatura for válida
// DEF      definição de um estilo criado no jogo: `estilo` = nome, `texto` = json (vazio apaga)
// AVISO    aviso da administração: `quem` = título, `entidade` = segundos de contagem (0 = sem contagem)
public record BolhaPayload(int lugar, int entidade, String estilo, String quem, String texto) implements CustomPacketPayload {
    public static final int CABECA = 0, TELA = 1, HOTBAR = 2, ESTILO = 3, LICENCA = 4, DEF = 5, AVISO = 6;
    public static final Type<BolhaPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CloveBubble.MODID, "bolha"));
    public static final StreamCodec<ByteBuf, BolhaPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BolhaPayload::lugar,
            ByteBufCodecs.VAR_INT, BolhaPayload::entidade,
            ByteBufCodecs.STRING_UTF8, BolhaPayload::estilo,
            ByteBufCodecs.STRING_UTF8, BolhaPayload::quem,
            ByteBufCodecs.STRING_UTF8, BolhaPayload::texto,
            BolhaPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
