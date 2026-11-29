package com.clovestudios.clovebubble.cliente;

import com.clovestudios.clovebubble.CloveBubble;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

// Um estilo de balão, lido de assets/clovebubble/estilos/<nome>.json. Os nomes seguem os do fishText traduzidos.
public final class Estilo {
    public record Destaque(List<String> palavras, Integer cor, Integer contorno, boolean tremer) {
    }

    public int cor = 0xFFD5E7EB;
    public Integer contorno;
    public boolean sombra = true, negrito, italico;
    public float escala = 1f;
    public float espaco = 0, larguraEspaco = 4, linha = 10;
    public int quebraMin = 28, quebraMax = 40;
    public final Map<Character, Integer> pausas = new HashMap<>(Map.of(',', 2, '.', 4, '!', 4, '?', 4));
    public int entrada = 5, saida = 10, tempo = 40;
    public float tempoPorLetra = 1;
    public String animacao = "onda";
    public int[] gradiente;
    public Integer fundo = 0x80000000;
    public boolean rabinho = true;
    public String som;
    public float tom = 1, variacao = 0.1f, volume = 0.2f;
    public int somACada = 2;
    public final List<Destaque> destaques = new ArrayList<>();

    private static final Map<String, Estilo> CACHE = new HashMap<>();
    // Estilos criados no jogo pela staff (/bolha estilos ...). O servidor manda; valem mais que os do mod.
    private static final Map<String, String> DO_SERVIDOR = new HashMap<>();
    private static final Estilo PADRAO = new Estilo();

    public static void limparCache() {
        CACHE.clear();
    }

    public static void doServidor(String nome, String json) {
        if (json.isEmpty()) DO_SERVIDOR.remove(nome);
        else DO_SERVIDOR.put(nome, json);
        CACHE.remove(nome);
    }

    public static void esquecerServidor() {
        DO_SERVIDOR.clear();
        CACHE.clear();
    }

    public static Estilo de(String nome) {
        if (nome == null || nome.isBlank()) nome = "classico";
        return CACHE.computeIfAbsent(nome, Estilo::carregar);
    }

    private static Estilo carregar(String nome) {
        String doServidor = DO_SERVIDOR.get(nome);
        if (doServidor != null) {
            try {
                return ler(JsonParser.parseString(doServidor).getAsJsonObject());
            } catch (Exception e) {
                return de("classico");
            }
        }
        ResourceLocation rl = nome.contains(":") ? ResourceLocation.parse(nome.replace(":", ":estilos/") + ".json")
                : ResourceLocation.fromNamespaceAndPath(CloveBubble.MODID, "estilos/" + nome + ".json");
        try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(rl)) {
            return ler(JsonParser.parseReader(r).getAsJsonObject());
        } catch (Exception e) {
            return nome.equals("classico") ? PADRAO : de("classico");
        }
    }

    static int cor(String hex) {
        String h = hex.replace("#", "");
        long v = Long.parseLong(h, 16);
        return (int) (h.length() <= 6 ? 0xFF000000L | v : v);
    }

    private static Estilo ler(JsonObject j) {
        Estilo e = new Estilo();
        if (j.has("cor")) e.cor = cor(j.get("cor").getAsString());
        if (j.has("contorno") && !j.get("contorno").isJsonNull()) e.contorno = cor(j.get("contorno").getAsString());
        if (j.has("sombra")) e.sombra = j.get("sombra").getAsBoolean();
        if (j.has("negrito")) e.negrito = j.get("negrito").getAsBoolean();
        if (j.has("italico")) e.italico = j.get("italico").getAsBoolean();
        if (j.has("escala")) e.escala = j.get("escala").getAsFloat();
        if (j.has("espaco")) e.espaco = j.get("espaco").getAsFloat();
        if (j.has("larguraEspaco")) e.larguraEspaco = j.get("larguraEspaco").getAsFloat();
        if (j.has("linha")) e.linha = j.get("linha").getAsFloat();
        if (j.has("quebraMin")) e.quebraMin = j.get("quebraMin").getAsInt();
        if (j.has("quebraMax")) e.quebraMax = j.get("quebraMax").getAsInt();
        if (j.has("pausas")) {
            e.pausas.clear();
            for (var p : j.getAsJsonObject("pausas").entrySet()) e.pausas.put(p.getKey().charAt(0), p.getValue().getAsInt());
        }
        if (j.has("entrada")) e.entrada = j.get("entrada").getAsInt();
        if (j.has("saida")) e.saida = j.get("saida").getAsInt();
        if (j.has("tempo")) e.tempo = j.get("tempo").getAsInt();
        if (j.has("tempoPorLetra")) e.tempoPorLetra = j.get("tempoPorLetra").getAsFloat();
        if (j.has("animacao")) e.animacao = j.get("animacao").getAsString();
        if (j.has("gradiente")) {
            JsonArray a = j.getAsJsonArray("gradiente");
            e.gradiente = new int[a.size()];
            for (int i = 0; i < a.size(); i++) e.gradiente[i] = cor(a.get(i).getAsString());
        }
        if (j.has("fundo")) e.fundo = j.get("fundo").isJsonNull() ? null : cor(j.get("fundo").getAsString());
        if (j.has("rabinho")) e.rabinho = j.get("rabinho").getAsBoolean();
        if (j.has("som")) e.som = j.get("som").isJsonNull() ? null : j.get("som").getAsString();
        if (j.has("tom")) e.tom = j.get("tom").getAsFloat();
        if (j.has("variacao")) e.variacao = j.get("variacao").getAsFloat();
        if (j.has("volume")) e.volume = j.get("volume").getAsFloat();
        if (j.has("somACada")) e.somACada = Math.max(1, j.get("somACada").getAsInt());
        if (j.has("destaques")) {
            for (JsonElement el : j.getAsJsonArray("destaques")) {
                JsonObject d = el.getAsJsonObject();
                List<String> palavras = new ArrayList<>();
                d.getAsJsonArray("palavras").forEach(p -> palavras.add(p.getAsString().toLowerCase()));
                e.destaques.add(new Destaque(palavras,
                        d.has("cor") ? cor(d.get("cor").getAsString()) : null,
                        d.has("contorno") ? cor(d.get("contorno").getAsString()) : null,
                        d.has("tremer") && d.get("tremer").getAsBoolean()));
            }
        }
        return e;
    }
}
