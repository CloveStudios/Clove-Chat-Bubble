package com.clovestudios.clovebubble.cliente;

import com.clovestudios.clovebubble.BolhaPayload;
import com.clovestudios.clovebubble.CloveBubble;
import com.clovestudios.clovebubble.Licenca;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

// Tudo que é do cliente: recebe/detecta as falas, anima e desenha nos três lugares.
public final class Bolhas {
    // Modos do chat, como o speech.lua da comunidade: balão + chat, só balão, só chat.
    public enum Modo { BALAO_E_CHAT, SO_BALAO, SO_CHAT }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.EnumValue<Modo> MODO = B.comment("Como o chat dos outros aparece: BALAO_E_CHAT, SO_BALAO ou SO_CHAT.").defineEnum("modo", Modo.BALAO_E_CHAT);
    static final ModConfigSpec.IntValue RAIO = B.comment("Até quantos blocos você vê o balão de alguém.").defineInRange("raio", 24, 4, 128);
    static final ModConfigSpec.ConfigValue<String> PADRAO = B.comment("Estilo do balão de quem não tem um definido pelo servidor.").define("estiloPadrao", "classico");
    static final ModConfigSpec.IntValue PILHA = B.comment("Quantos balões empilham em cima da mesma pessoa.").defineInRange("baloesPorPessoa", 3, 1, 6);
    static final ModConfigSpec SPEC = B.build();

    private static final float PAD = 4, RABO = 4, VAO = 2;
    // Fundo um pouco atrás das letras; colado nelas (0.01) o contorno de algumas fontes brigava e sumia.
    private static final float Z_FUNDO = -0.12f;

    // Balão em cima de uma entidade. subida = quanto os balões mais novos empurram este para cima (suavizado).
    private static final class NaCabeca {
        final Fala fala;
        float subida, subidaAntes;

        NaCabeca(Fala f) {
            fala = f;
        }
    }

    private static final Map<Integer, List<NaCabeca>> CABECAS = new HashMap<>();
    private static final ArrayDeque<Object[]> FILA_TELA = new ArrayDeque<>();
    private static Fala tela, hotbar;
    private static String quemFala = "";
    private static final Map<UUID, String> ESTILOS = new HashMap<>();
    // Só liga em servidor com licença válida da Clove's. Fora disso o mod não faz nada.
    private static boolean ativo;
    private static Fala aviso;
    private static String avisoTitulo = "";
    private static int avisoFim, avisoTotal, avisoTick;

    private Bolhas() {
    }

    public static void iniciar(IEventBus mod, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ativo = false;
            CABECAS.clear();
            ESTILOS.clear();
            FILA_TELA.clear();
            tela = hotbar = aviso = null;
            Estilo.esquecerServidor();
        });
        mod.addListener(Bolhas::camadas);
        mod.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) rm -> Estilo.limparCache()));
        NeoForge.EVENT_BUS.addListener(Bolhas::tick);
        NeoForge.EVENT_BUS.addListener(Bolhas::mundo);
        NeoForge.EVENT_BUS.addListener(Bolhas::chatJogador);
        NeoForge.EVENT_BUS.addListener(Bolhas::chatSistema);
        NeoForge.EVENT_BUS.addListener(Bolhas::comandos);
    }

    // ---------------------------------------------------------------- receber

    public static void receber(BolhaPayload p) {
        if (p.lugar() == BolhaPayload.LICENCA) {
            ativo = Licenca.valida(p.texto());
            return;
        }
        if (!ativo) return;
        switch (p.lugar()) {
            case BolhaPayload.DEF -> Estilo.doServidor(p.estilo(), p.texto());
            case BolhaPayload.AVISO -> {
                aviso = nova("aviso", p.texto(), null);
                aviso.segurar = p.entidade() > 0;
                avisoTitulo = p.quem();
                avisoTotal = p.entidade() * 20;
                avisoTick = 0;
                avisoFim = avisoTotal;
                alarme();
            }
            case BolhaPayload.ESTILO -> {
                UUID id = UUID.fromString(p.quem());
                if (p.estilo().isEmpty()) ESTILOS.remove(id);
                else ESTILOS.put(id, p.estilo());
            }
            case BolhaPayload.CABECA -> {
                Entity e = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(p.entidade());
                if (e != null) naCabeca(e, p.estilo(), p.texto());
            }
            case BolhaPayload.TELA -> naTela(p.estilo(), p.quem(), p.texto());
            case BolhaPayload.HOTBAR -> hotbar = nova(p.estilo(), p.texto(), null);
            default -> {
            }
        }
    }

    public static void naCabeca(Entity e, String estilo, String texto) {
        List<NaCabeca> lista = CABECAS.computeIfAbsent(e.getId(), k -> new ArrayList<>());
        lista.add(0, new NaCabeca(nova(estilo, texto, e)));
        while (lista.size() > PILHA.get()) lista.remove(lista.size() - 1);
    }

    public static void naTela(String estilo, String quem, String texto) {
        FILA_TELA.add(new Object[] {estilo, quem, texto});
        if (tela == null) proximaTela();
    }

    private static void proximaTela() {
        Object[] p = FILA_TELA.poll();
        tela = p == null ? null : nova((String) p[0], (String) p[2], null);
        quemFala = p == null ? "" : (String) p[1];
    }

    private static Fala nova(String estilo, String texto, Entity fonte) {
        Estilo e = Estilo.de(estilo);
        return new Fala(texto, e, Minecraft.getInstance().font, () -> tocar(e, fonte));
    }

    private static void tocar(Estilo e, Entity fonte) {
        if (e.som == null) return;
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation rl = ResourceLocation.tryParse(e.som);
        if (rl == null || mc.level == null) return;
        SoundEvent som = BuiltInRegistries.SOUND_EVENT.getOptional(rl).orElseGet(() -> SoundEvent.createVariableRangeEvent(rl));
        float tom = e.tom + (mc.level.random.nextFloat() * 2 - 1) * e.variacao;
        if (fonte == null) mc.getSoundManager().play(SimpleSoundInstance.forUI(som, tom, e.volume));
        else mc.level.playLocalSound(fonte.getX(), fonte.getEyeY(), fonte.getZ(), som, SoundSource.PLAYERS, e.volume, tom, false);
    }

    // Som de chegada do aviso: sino e pling, para chamar atenção mesmo com o jogo no fundo.
    private static void alarme() {
        var sm = Minecraft.getInstance().getSoundManager();
        sm.play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BELL_BLOCK, 1.2f, 0.6f));
        sm.play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f, 0.8f));
    }

    private static void bip(boolean urgente) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), urgente ? 2f : 1.4f, 0.6f));
    }

    // ---------------------------------------------------------------- chat -> balão

    private static boolean perto(Entity e) {
        Player eu = Minecraft.getInstance().player;
        return eu != null && e.distanceTo(eu) <= RAIO.get();
    }

    private static String estiloDe(UUID id) {
        return ESTILOS.getOrDefault(id, PADRAO.get());
    }

    private static void chatJogador(ClientChatReceivedEvent.Player e) {
        if (!ativo || MODO.get() == Modo.SO_CHAT || Minecraft.getInstance().level == null) return;
        Player quem = Minecraft.getInstance().level.getPlayerByUUID(e.getSender());
        if (quem == null || !perto(quem)) return;
        naCabeca(quem, estiloDe(quem.getUUID()), e.getPlayerChatMessage().signedContent());
        if (MODO.get() == Modo.SO_BALAO) e.setCanceled(true);
    }

    // Servidor com chat próprio (como o Aetherbound) manda a fala como mensagem de sistema: "[canal] Nome » texto".
    // Acha quem falou pelo nome que aparece antes do separador.
    private static void chatSistema(ClientChatReceivedEvent.System e) {
        if (!ativo || MODO.get() == Modo.SO_CHAT || e.isOverlay() || Minecraft.getInstance().level == null) return;
        String msg = e.getMessage().getString();
        int sep = -1, tam = 0;
        for (String s : new String[] {" » ", ": ", "> "}) {
            int i = msg.indexOf(s);
            if (i > 0 && (sep < 0 || i < sep)) { sep = i; tam = s.length(); }
        }
        if (sep < 0) return;
        String antes = msg.substring(0, sep), texto = msg.substring(sep + tam).trim();
        if (texto.isEmpty()) return;
        Player achado = null;
        int melhor = 0;
        for (Player p : Minecraft.getInstance().level.players()) {
            for (String nome : nomes(p)) {
                if (nome.length() > melhor && antes.endsWith(nome) || nome.length() > melhor && antes.contains(nome)) {
                    achado = p;
                    melhor = nome.length();
                }
            }
        }
        if (achado == null || !perto(achado)) return;
        naCabeca(achado, estiloDe(achado.getUUID()), texto);
        if (MODO.get() == Modo.SO_BALAO) e.setCanceled(true);
    }

    private static List<String> nomes(Player p) {
        List<String> n = new ArrayList<>();
        n.add(p.getGameProfile().getName());
        n.add(p.getDisplayName().getString());
        var con = Minecraft.getInstance().getConnection();
        PlayerInfo info = con == null ? null : con.getPlayerInfo(p.getUUID());
        if (info != null && info.getTabListDisplayName() != null) n.add(info.getTabListDisplayName().getString());
        n.removeIf(s -> s.length() < 2);
        return n;
    }

    // ---------------------------------------------------------------- tick

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            CABECAS.clear();
            return;
        }
        if (mc.isPaused()) return;
        Iterator<Map.Entry<Integer, List<NaCabeca>>> it = CABECAS.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            Entity ent = mc.level.getEntity(en.getKey());
            List<NaCabeca> lista = en.getValue();
            if (ent == null || !ent.isAlive()) { it.remove(); continue; }
            lista.removeIf(b -> { b.fala.tick(); return b.fala.acabou(); });
            float acima = 0;
            for (NaCabeca b : lista) {
                b.subidaAntes = b.subida;
                b.subida = Mth.lerp(0.5f, b.subida, acima);
                acima += altura(b.fala, 1) + VAO;
            }
            if (lista.isEmpty()) it.remove();
        }
        if (tela != null) {
            tela.tick();
            if (tela.acabou()) proximaTela();
        }
        if (hotbar != null) {
            hotbar.tick();
            if (hotbar.acabou()) hotbar = null;
        }
        if (aviso != null) {
            avisoTick++;
            if (avisoTotal > 0) {
                int resta = avisoFim - avisoTick;
                if (resta == 200 || resta == 100 || (resta <= 100 && resta > 0 && resta % 20 == 0)) bip(resta <= 100);
                if (resta <= 0) aviso.segurar = false;
            }
            aviso.tick();
            if (aviso.acabou()) aviso = null;
        }
    }

    private static float altura(Fala f, float p) {
        return f.altura(p) + PAD * 2 + (f.estilo.rabinho && f.estilo.fundo != null ? RABO : 0);
    }

    // ---------------------------------------------------------------- desenho

    // Retângulo "arredondado" de pixel + rabinho, igual ao bubble.lua da comunidade.
    private static void fundo(PoseStack pose, MultiBufferSource buf, RenderType tipo, Fala f, float p, int luz, boolean rabo) {
        Estilo e = f.estilo;
        if (e.fundo == null) return;
        float w = f.largura(p) / 2 + PAD, h = f.altura(p) + PAD;
        if (f.largura(p) <= 0) return;
        int a = (int) (((e.fundo >>> 24) & 255) * (1 - f.saida(p)));
        int cor = (a << 24) | (e.fundo & 0xFFFFFF);
        VertexConsumer vc = buf.getBuffer(tipo);
        float z = rabo ? Z_FUNDO : 0; // rabo = balão no mundo; na interface 2D o fundo fica no mesmo plano e o texto vem depois
        Matrix4f m = pose.last().pose();
        ret(vc, m, -w + 1, -h, w - 1, PAD, cor, luz, z);
        ret(vc, m, -w, -h + 1, -w + 1, PAD - 1, cor, luz, z);
        ret(vc, m, w - 1, -h + 1, w, PAD - 1, cor, luz, z);
        if (rabo && e.rabinho) for (int k = 0; k < RABO; k++) ret(vc, m, -(RABO - k), PAD + k, RABO - k, PAD + k + 1, cor, luz, z);
    }

    private static void ret(VertexConsumer vc, Matrix4f m, float x1, float y1, float x2, float y2, int cor, int luz, float z) {
        vc.addVertex(m, x1, y1, z).setColor(cor).setLight(luz);
        vc.addVertex(m, x1, y2, z).setColor(cor).setLight(luz);
        vc.addVertex(m, x2, y2, z).setColor(cor).setLight(luz);
        vc.addVertex(m, x2, y1, z).setColor(cor).setLight(luz);
    }

    private static void mundo(RenderLevelStageEvent e) {
        if (!ativo || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || CABECAS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float p = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        int luz = LightTexture.FULL_BRIGHT;
        for (var en : CABECAS.entrySet()) {
            Entity ent = mc.level.getEntity(en.getKey());
            if (ent == null) continue;
            // Em primeira pessoa você não vê o próprio balão (ele ficaria na sua cara).
            if (ent == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            Vec3 pos = ent.getPosition(p).add(0, ent.getBbHeight() + (ent instanceof Player ? 0.8 : 0.5), 0).subtract(cam);
            // Do mais velho para o mais novo: desenhando o novo primeiro, o fundo dele escondia os de cima.
            for (NaCabeca b : en.getValue().reversed()) {
                float esc = 0.025f * b.fala.estilo.escala;
                pose.pushPose();
                pose.translate(pos.x, pos.y, pos.z);
                pose.mulPose(e.getCamera().rotation());
                pose.scale(esc, -esc, esc);
                pose.translate(0, -Mth.lerp(p, b.subidaAntes, b.subida) - PAD - RABO, 0);
                fundo(pose, buf, RenderType.textBackground(), b.fala, p, luz, true);
                b.fala.desenhar(pose, buf, p, luz);
                pose.popPose();
            }
        }
        buf.endBatch();
    }

    private static void camadas(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(CloveBubble.MODID, "hotbar"), (g, dt) -> {
            if (!ativo || hotbar == null || Minecraft.getInstance().options.hideGui) return;
            float p = dt.getGameTimeDeltaPartialTick(false);
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(g.guiWidth() / 2f, g.guiHeight() - 62, 0);
            float esc = hotbar.estilo.escala;
            pose.scale(esc, esc, 1);
            fundo(pose, g.bufferSource(), RenderType.gui(), hotbar, p, LightTexture.FULL_BRIGHT, false);
            hotbar.desenhar(pose, g.bufferSource(), p, LightTexture.FULL_BRIGHT);
            pose.popPose();
            g.flush();
        });
        e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(CloveBubble.MODID, "aviso"), (g, dt) -> {
            if (!ativo || aviso == null) return;
            desenharAviso(g, dt.getGameTimeDeltaPartialTick(false));
        });
        e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(CloveBubble.MODID, "tela"), (g, dt) -> {
            if (!ativo || tela == null || Minecraft.getInstance().options.hideGui) return;
            float p = dt.getGameTimeDeltaPartialTick(false);
            Estilo es = tela.estilo;
            float esc = es.escala * 1.25f;
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(g.guiWidth() / 2f, g.guiHeight() - 78, 0);
            pose.scale(esc, esc, 1);
            // Caixa de diálogo de largura fixa, para o texto não ficar pulando de tamanho.
            float w = Math.max(tela.largura(1), 140) / 2 + PAD * 2, h = tela.altura(1) + PAD * 2;
            int a = (int) (((es.fundo == null ? 0xC0000000 : es.fundo) >>> 24) * (1 - tela.saida(p)));
            int cor = (a << 24) | ((es.fundo == null ? 0xC0000000 : es.fundo) & 0xFFFFFF);
            g.fill((int) -w, (int) -h, (int) w, (int) PAD, cor);
            if (!quemFala.isEmpty()) {
                var mc = Minecraft.getInstance();
                Component nome = Component.literal(quemFala).withStyle(s -> s.withBold(true));
                int nw = mc.font.width(nome);
                g.fill((int) -w, (int) -h - 12, (int) -w + nw + 8, (int) -h, cor);
                g.drawString(mc.font, nome, (int) -w + 4, (int) -h - 10, es.gradiente != null ? es.gradiente[0] : es.cor, true);
            }
            tela.desenhar(pose, g.bufferSource(), p, LightTexture.FULL_BRIGHT);
            pose.popPose();
            g.flush();
        });
    }

    // Aviso da administração: faixa no topo da tela, borda vermelha piscando, título amarelo e barra de contagem.
    private static void desenharAviso(net.minecraft.client.gui.GuiGraphics g, float p) {
        Minecraft mc = Minecraft.getInstance();
        int a = (int) (230 * (1 - aviso.saida(p)));
        if (a < 8) return;
        float w = Math.max(aviso.largura(1) * 1.4f, 220) / 2 + 12;
        float h = aviso.altura(1) * 1.4f + 34 + (avisoTotal > 0 ? 12 : 0);
        int cx = g.guiWidth() / 2, y0 = 14;
        boolean pisca = (avisoTick / 10) % 2 == 0 && (avisoTotal == 0 ? avisoTick < 60 : avisoFim - avisoTick <= 100);
        g.fill(cx - (int) w - 2, y0 - 2, cx + (int) w + 2, y0 + (int) h + 2, (a << 24) | (pisca ? 0xE0303A : 0x8A1020));
        g.fill(cx - (int) w, y0, cx + (int) w, y0 + (int) h, (a << 24) | 0x140608);
        g.fill(cx - (int) w, y0, cx + (int) w, y0 + 3, (a << 24) | 0xE0303A);
        Component titulo = Component.literal("⚠ " + avisoTitulo + " ⚠").withStyle(st -> st.withBold(true));
        g.drawString(mc.font, titulo, cx - mc.font.width(titulo) / 2, y0 + 8, (a << 24) | 0xFFD24A, true);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, y0 + 22 + aviso.altura(p) * 1.4f, 0);
        pose.scale(1.4f, 1.4f, 1);
        aviso.desenhar(pose, g.bufferSource(), p, LightTexture.FULL_BRIGHT);
        pose.popPose();
        if (avisoTotal > 0) {
            float resta = Math.max(0, avisoFim - avisoTick - p);
            int seg = (int) Math.ceil(resta / 20);
            int bx = cx - (int) w + 10, bw = (int) (2 * w) - 20, by = y0 + (int) h - 9;
            g.fill(bx, by, bx + bw, by + 4, (a << 24) | 0x3A1418);
            g.fill(bx, by, bx + (int) (bw * resta / avisoTotal), by + 4, (a << 24) | (seg <= 5 ? 0xFF4040 : 0xFFD24A));
            String tempo = seg > 0 ? String.format("%d:%02d", seg / 60, seg % 60) : "agora!";
            g.drawString(mc.font, tempo, bx + bw - mc.font.width(tempo), by - 10, (a << 24) | 0xFFFFFF, true);
        }
        g.flush();
    }

    // ---------------------------------------------------------------- /balao (do cliente, para cada um)

    private static void comandos(RegisterClientCommandsEvent e) {
        var sugereModo = (com.mojang.brigadier.suggestion.SuggestionProvider<net.minecraft.commands.CommandSourceStack>) (c, b) ->
                SharedSuggestionProvider.suggest(List.of("balao_e_chat", "so_balao", "so_chat"), b);
        var sugereEstilo = (com.mojang.brigadier.suggestion.SuggestionProvider<net.minecraft.commands.CommandSourceStack>) (c, b) ->
                SharedSuggestionProvider.suggest(CloveBubble.ESTILOS, b);
        var sugereLugar = (com.mojang.brigadier.suggestion.SuggestionProvider<net.minecraft.commands.CommandSourceStack>) (c, b) ->
                SharedSuggestionProvider.suggest(List.of("cabeca", "tela", "hotbar"), b);
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("balao").requires(s -> ativo)
                .then(net.minecraft.commands.Commands.literal("modo").then(net.minecraft.commands.Commands.argument("modo", StringArgumentType.word()).suggests(sugereModo).executes(c -> {
                    String m = StringArgumentType.getString(c, "modo").toUpperCase();
                    try {
                        MODO.set(Modo.valueOf(m));
                    } catch (IllegalArgumentException ex) {
                        c.getSource().sendFailure(Component.literal("Use balao_e_chat, so_balao ou so_chat."));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal("Chat agora em modo " + m.toLowerCase() + "."), false);
                    return 1;
                })))
                .then(net.minecraft.commands.Commands.literal("testar").then(net.minecraft.commands.Commands.argument("lugar", StringArgumentType.word()).suggests(sugereLugar)
                        .then(net.minecraft.commands.Commands.argument("estilo", StringArgumentType.word()).suggests(sugereEstilo)
                                .then(net.minecraft.commands.Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                                    String lugar = StringArgumentType.getString(c, "lugar"), est = StringArgumentType.getString(c, "estilo"), txt = StringArgumentType.getString(c, "texto");
                                    Minecraft mc = Minecraft.getInstance();
                                    switch (lugar) {
                                        case "tela" -> naTela(est, mc.player.getName().getString(), txt);
                                        case "hotbar" -> hotbar = nova(est, txt, null);
                                        default -> naCabeca(mc.player, est, txt);
                                    }
                                    return 1;
                                }))))));
    }
}
