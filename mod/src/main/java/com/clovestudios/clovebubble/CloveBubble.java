package com.clovestudios.clovebubble;

import com.clovestudios.clovebubble.cliente.Bolhas;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

// Clove Chat Bubble. Só funciona em servidor com licença assinada pela Clove's Studios (veja Licenca).
@Mod(CloveBubble.MODID)
public final class CloveBubble {
    public static final String MODID = "clovebubble";
    // Estilos que vêm no mod (assets/clovebubble/estilos). A staff cria outros com /bolha estilos.
    public static final List<String> ESTILOS = List.of("classico", "magico", "gameboy", "clo", "narrador", "sistema", "aviso",
            "ar", "terra", "fogo", "escuridao", "fantasma", "robo", "sussurro", "grito", "pixel", "arcoiris");
    private static final String TAG_ESTILO = "clovebubble_estilo";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.ConfigValue<String> LICENCA = B.comment("Licença deste servidor, fornecida pela Clove's Studios. Sem ela o mod fica desligado.").define("licenca", "");
    static final ModConfigSpec SPEC = B.build();

    private static String licencaChecada;
    private static boolean licencaOk;

    public CloveBubble(IEventBus mod, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
        mod.addListener(CloveBubble::rede);
        NeoForge.EVENT_BUS.addListener(CloveBubble::comandos);
        NeoForge.EVENT_BUS.addListener(CloveBubble::entrou);
        if (FMLEnvironment.dist == Dist.CLIENT) Bolhas.iniciar(mod, container);
    }

    private static void rede(RegisterPayloadHandlersEvent e) {
        // optional: dá para entrar em servidor sem o mod, e servidor com o mod aceita cliente sem ele.
        e.registrar("1").optional().playToClient(BolhaPayload.TYPE, BolhaPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> Bolhas.receber(p)));
    }

    static boolean licenciado() {
        String l;
        try {
            l = LICENCA.get();
        } catch (IllegalStateException e) {
            return false;
        }
        if (!l.equals(licencaChecada)) {
            licencaChecada = l;
            licencaOk = Licenca.valida(l);
        }
        return licencaOk;
    }

    private static void enviar(ServerPlayer p, BolhaPayload b) {
        // Jogador sem o mod não tem o canal: mandar mesmo assim derruba ele do servidor.
        if (licenciado() && p.connection.hasChannel(BolhaPayload.TYPE)) PacketDistributor.sendToPlayer(p, b);
    }

    private static void enviarTodos(BolhaPayload b) {
        var srv = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (srv != null) for (ServerPlayer p : srv.getPlayerList().getPlayers()) enviar(p, b);
    }

    // ---------------------------------------------------------------- quem entra

    private static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer novo) || !licenciado()) return;
        enviar(novo, new BolhaPayload(BolhaPayload.LICENCA, -1, "", "", LICENCA.get()));
        for (var en : estilosCriados().entrySet()) enviar(novo, new BolhaPayload(BolhaPayload.DEF, -1, en.getKey(), "", en.getValue()));
        for (ServerPlayer o : novo.server.getPlayerList().getPlayers()) if (!estiloDe(o).isEmpty()) enviar(novo, avisoEstilo(o));
        if (!estiloDe(novo).isEmpty()) enviarTodos(avisoEstilo(novo));
    }

    // ---------------------------------------------------------------- estilo de cada jogador

    private static String estiloDe(Player p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(TAG_ESTILO);
    }

    private static BolhaPayload avisoEstilo(Player p) {
        return new BolhaPayload(BolhaPayload.ESTILO, -1, estiloDe(p), p.getUUID().toString(), "");
    }

    private static void definirEstilo(ServerPlayer p, String estilo) {
        CompoundTag dados = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        dados.putString(TAG_ESTILO, estilo);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, dados);
        enviarTodos(avisoEstilo(p));
    }

    // ---------------------------------------------------------------- estilos criados no jogo

    private static Path pastaEstilos() {
        return FMLPaths.CONFIGDIR.get().resolve(MODID).resolve("estilos");
    }

    private static Map<String, String> estilosCriados() {
        Map<String, String> m = new TreeMap<>();
        try (Stream<Path> s = Files.list(pastaEstilos())) {
            for (Path f : s.filter(x -> x.toString().endsWith(".json")).toList())
                m.put(f.getFileName().toString().replace(".json", ""), Files.readString(f));
        } catch (Exception ignored) {
        }
        return m;
    }

    private static JsonObject lerEstilo(String nome) {
        try {
            Path f = pastaEstilos().resolve(nome + ".json");
            if (Files.exists(f)) return JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            try (InputStream in = CloveBubble.class.getResourceAsStream("/assets/clovebubble/estilos/" + nome + ".json")) {
                if (in != null) return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void salvarEstilo(String nome, JsonObject j) throws Exception {
        Files.createDirectories(pastaEstilos());
        String json = GSON.toJson(j);
        Files.writeString(pastaEstilos().resolve(nome + ".json"), json);
        enviarTodos(new BolhaPayload(BolhaPayload.DEF, -1, nome, "", json));
    }

    private static List<String> todosEstilos() {
        List<String> l = new ArrayList<>(ESTILOS);
        for (String s : estilosCriados().keySet()) if (!l.contains(s)) l.add(s);
        return l;
    }

    // Campos que dá para mudar com /bolha estilos editar, e o tipo de cada um.
    private static final Map<String, String> CAMPOS = Map.ofEntries(
            Map.entry("cor", "cor"), Map.entry("contorno", "cor"), Map.entry("fundo", "cor"), Map.entry("gradiente", "cores"),
            Map.entry("sombra", "sim"), Map.entry("negrito", "sim"), Map.entry("italico", "sim"), Map.entry("rabinho", "sim"),
            Map.entry("escala", "num"), Map.entry("espaco", "num"), Map.entry("larguraEspaco", "num"), Map.entry("linha", "num"),
            Map.entry("quebraMin", "num"), Map.entry("quebraMax", "num"), Map.entry("entrada", "num"), Map.entry("saida", "num"),
            Map.entry("tempo", "num"), Map.entry("tempoPorLetra", "num"), Map.entry("tom", "num"), Map.entry("variacao", "num"),
            Map.entry("volume", "num"), Map.entry("somACada", "num"), Map.entry("animacao", "texto"));

    private static void editar(JsonObject j, String campo, String valor) {
        String tipo = CAMPOS.get(campo);
        if (tipo == null) throw new IllegalArgumentException("Campo desconhecido. Use: " + String.join(", ", new TreeMap<>(CAMPOS).keySet()));
        if (valor.equalsIgnoreCase("nenhum") || valor.equalsIgnoreCase("null")) {
            j.add(campo, com.google.gson.JsonNull.INSTANCE);
            return;
        }
        switch (tipo) {
            case "cor" -> j.addProperty(campo, cor(valor));
            case "cores" -> {
                JsonArray a = new JsonArray();
                for (String c : valor.split("[ ,]+")) if (!c.isBlank()) a.add(cor(c));
                j.add(campo, a);
            }
            case "sim" -> j.addProperty(campo, valor.matches("(?i)sim|true|1|ligado"));
            case "num" -> j.add(campo, new JsonPrimitive(Float.parseFloat(valor.replace(',', '.'))));
            default -> j.addProperty(campo, valor);
        }
    }

    private static String cor(String v) {
        String h = v.startsWith("#") ? v.substring(1) : v;
        if (!h.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) throw new IllegalArgumentException("Cor inválida: use #RRGGBB ou #AARRGGBB (AA = transparência).");
        return "#" + h.toUpperCase();
    }

    // ---------------------------------------------------------------- mostrar

    public static void naCabeca(Entity alvo, String estilo, String texto) {
        BolhaPayload p = new BolhaPayload(BolhaPayload.CABECA, alvo.getId(), estilo, "", texto);
        for (ServerPlayer o : ((ServerLevel) alvo.level()).players()) if (o.distanceToSqr(alvo) <= 64 * 64) enviar(o, p);
    }

    public static void naTela(Collection<ServerPlayer> alvos, String estilo, String quem, String texto) {
        for (ServerPlayer o : alvos) enviar(o, new BolhaPayload(BolhaPayload.TELA, -1, estilo, quem, texto));
    }

    public static void naHotbar(Collection<ServerPlayer> alvos, String estilo, String texto) {
        for (ServerPlayer o : alvos) enviar(o, new BolhaPayload(BolhaPayload.HOTBAR, -1, estilo, "", texto));
    }

    public static void aviso(Collection<ServerPlayer> alvos, String titulo, String texto, int segundos) {
        for (ServerPlayer o : alvos) enviar(o, new BolhaPayload(BolhaPayload.AVISO, segundos, "aviso", titulo, texto));
    }

    // ---------------------------------------------------------------- /bolha (só admin e só com licença)

    private static final SuggestionProvider<CommandSourceStack> SUGERE_ESTILO = (c, b) -> SharedSuggestionProvider.suggest(todosEstilos(), b);
    private static final SuggestionProvider<CommandSourceStack> SUGERE_CAMPO = (c, b) -> SharedSuggestionProvider.suggest(new TreeMap<>(CAMPOS).keySet(), b);
    private static final SuggestionProvider<CommandSourceStack> SUGERE_SOM = (c, b) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.SOUND_EVENT.keySet(), b);

    private static void comandos(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        LiteralArgumentBuilder<CommandSourceStack> raiz = Commands.literal("bolha").requires(s -> s.hasPermission(2) && licenciado());

        raiz.then(Commands.literal("cabeca").then(Commands.argument("entidade", EntityArgument.entities()).then(estilo()
                .then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                    for (Entity en : EntityArgument.getEntities(c, "entidade")) naCabeca(en, est(c), txt(c));
                    return ok(c, "Balão mostrado.");
                })))));
        raiz.then(Commands.literal("tela").then(Commands.argument("jogadores", EntityArgument.players()).then(estilo()
                .then(Commands.argument("quem", StringArgumentType.string())
                        .then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                            naTela(EntityArgument.getPlayers(c, "jogadores"), est(c), StringArgumentType.getString(c, "quem"), txt(c));
                            return ok(c, "Diálogo mostrado na tela.");
                        }))))));
        raiz.then(Commands.literal("hotbar").then(Commands.argument("jogadores", EntityArgument.players()).then(estilo()
                .then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                    naHotbar(EntityArgument.getPlayers(c, "jogadores"), est(c), txt(c));
                    return ok(c, "Fala mostrada em cima da hotbar.");
                })))));
        raiz.then(Commands.literal("aviso").then(Commands.argument("jogadores", EntityArgument.players())
                .then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                    aviso(EntityArgument.getPlayers(c, "jogadores"), "AVISO DA ADMINISTRAÇÃO", txt(c), 0);
                    return ok(c, "Aviso mostrado.");
                }))));
        raiz.then(Commands.literal("reinicio").then(Commands.argument("segundos", IntegerArgumentType.integer(5, 3600))
                .executes(c -> reinicio(c, ""))
                .then(Commands.argument("motivo", StringArgumentType.greedyString()).executes(c -> reinicio(c, StringArgumentType.getString(c, "motivo"))))));
        raiz.then(Commands.literal("estilo").then(Commands.argument("jogadores", EntityArgument.players()).then(estilo().executes(c -> {
            for (ServerPlayer p : EntityArgument.getPlayers(c, "jogadores")) definirEstilo(p, est(c));
            return ok(c, "Agora o balão do chat dele(s) usa o estilo " + est(c) + ".");
        }))));

        // Estilos criados no jogo. Ficam em config/clovebubble/estilos e vão para todo mundo na hora.
        raiz.then(Commands.literal("estilos")
                .then(Commands.literal("lista").executes(c -> ok(c, "Estilos: " + String.join(", ", todosEstilos()))))
                .then(Commands.literal("criar").then(Commands.argument("nome", StringArgumentType.word())
                        .executes(c -> criar(c, "classico"))
                        .then(Commands.argument("base", StringArgumentType.word()).suggests(SUGERE_ESTILO).executes(c -> criar(c, StringArgumentType.getString(c, "base"))))))
                .then(Commands.literal("editar").then(Commands.argument("nome", StringArgumentType.word()).suggests(SUGERE_ESTILO)
                        .then(Commands.argument("campo", StringArgumentType.word()).suggests(SUGERE_CAMPO)
                                .then(Commands.argument("valor", StringArgumentType.greedyString()).executes(c -> {
                                    String nome = StringArgumentType.getString(c, "nome");
                                    JsonObject j = lerEstilo(nome);
                                    if (j == null) return erro(c, "Esse estilo não existe.");
                                    try {
                                        editar(j, StringArgumentType.getString(c, "campo"), StringArgumentType.getString(c, "valor"));
                                        salvarEstilo(nome, j);
                                    } catch (Exception ex) {
                                        return erro(c, ex.getMessage());
                                    }
                                    return ok(c, "Estilo " + nome + " atualizado. Teste com /bolha cabeca @s " + nome + " oi!");
                                })))))
                .then(Commands.literal("som").then(Commands.argument("nome", StringArgumentType.word()).suggests(SUGERE_ESTILO)
                        .then(Commands.literal("nenhum").executes(c -> som(c, null, -1, -1)))
                        .then(Commands.argument("som", ResourceLocationArgument.id()).suggests(SUGERE_SOM)
                                .executes(c -> som(c, ResourceLocationArgument.getId(c, "som").toString(), -1, -1))
                                .then(Commands.argument("tom", FloatArgumentType.floatArg(0.5f, 2f))
                                        .executes(c -> som(c, ResourceLocationArgument.getId(c, "som").toString(), FloatArgumentType.getFloat(c, "tom"), -1))
                                        .then(Commands.argument("volume", FloatArgumentType.floatArg(0, 1))
                                                .executes(c -> som(c, ResourceLocationArgument.getId(c, "som").toString(), FloatArgumentType.getFloat(c, "tom"), FloatArgumentType.getFloat(c, "volume"))))))))
                .then(Commands.literal("ver").then(Commands.argument("nome", StringArgumentType.word()).suggests(SUGERE_ESTILO).executes(c -> {
                    JsonObject j = lerEstilo(StringArgumentType.getString(c, "nome"));
                    return j == null ? erro(c, "Esse estilo não existe.") : ok(c, GSON.toJson(j));
                })))
                .then(Commands.literal("apagar").then(Commands.argument("nome", StringArgumentType.word()).suggests(SUGERE_ESTILO).executes(c -> {
                    String nome = StringArgumentType.getString(c, "nome");
                    try {
                        if (!Files.deleteIfExists(pastaEstilos().resolve(nome + ".json"))) return erro(c, "Só dá para apagar estilo criado no jogo.");
                    } catch (Exception ex) {
                        return erro(c, ex.getMessage());
                    }
                    enviarTodos(new BolhaPayload(BolhaPayload.DEF, -1, nome, "", ""));
                    return ok(c, "Estilo " + nome + " apagado.");
                }))));
        d.register(raiz);
    }

    private static int reinicio(CommandContext<CommandSourceStack> c, String motivo) {
        int s = IntegerArgumentType.getInteger(c, "segundos");
        aviso(c.getSource().getServer().getPlayerList().getPlayers(), "O SERVIDOR VAI REINICIAR",
                motivo.isBlank() ? "Termine o que está fazendo e procure um lugar seguro." : motivo, s);
        return ok(c, "Aviso de reinício com contagem de " + s + "s enviado para todos.");
    }

    private static int criar(CommandContext<CommandSourceStack> c, String base) {
        String nome = StringArgumentType.getString(c, "nome").toLowerCase();
        if (!nome.matches("[a-z0-9_]{2,24}")) return erro(c, "Nome só com letras minúsculas, números e _ (2 a 24).");
        JsonObject j = lerEstilo(base);
        if (j == null) return erro(c, "O estilo base " + base + " não existe.");
        j.addProperty("_sobre", "Criado no jogo a partir de " + base + ".");
        try {
            salvarEstilo(nome, j);
        } catch (Exception ex) {
            return erro(c, ex.getMessage());
        }
        return ok(c, "Estilo " + nome + " criado a partir de " + base + ". Mude com /bolha estilos editar " + nome + " <campo> <valor>.");
    }

    private static int som(CommandContext<CommandSourceStack> c, String som, float tom, float volume) {
        String nome = StringArgumentType.getString(c, "nome");
        JsonObject j = lerEstilo(nome);
        if (j == null) return erro(c, "Esse estilo não existe.");
        if (som == null) j.add("som", com.google.gson.JsonNull.INSTANCE);
        else j.addProperty("som", som);
        if (tom > 0) j.addProperty("tom", tom);
        if (volume >= 0) j.addProperty("volume", volume);
        try {
            salvarEstilo(nome, j);
        } catch (Exception ex) {
            return erro(c, ex.getMessage());
        }
        return ok(c, som == null ? "Estilo " + nome + " agora é mudo." : "Estilo " + nome + " agora fala com " + som + ".");
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> estilo() {
        return Commands.argument("estilo", StringArgumentType.word()).suggests(SUGERE_ESTILO);
    }

    private static String est(CommandContext<CommandSourceStack> c) {
        return StringArgumentType.getString(c, "estilo");
    }

    private static String txt(CommandContext<CommandSourceStack> c) {
        return StringArgumentType.getString(c, "texto");
    }

    private static int ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), true);
        return 1;
    }

    private static int erro(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }
}
