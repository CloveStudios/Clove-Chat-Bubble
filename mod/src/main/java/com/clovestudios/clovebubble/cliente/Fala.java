package com.clovestudios.clovebubble.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

// Uma fala animada letra por letra. Porte do fishText (Lua_Fish, MIT): mesmo tempo por letra, pausas na
// pontuação, quebra de linha por quantidade de letras, entrada/saída com easing e linha que cresce centralizada.
// Coordenadas: origem no meio da base do texto, y cresce para baixo (igual GUI e nametag).
public final class Fala {
    private static final class Letra {
        String s;
        int cor, linha, revela, indice;
        Integer contorno;
        boolean tremer, espaco;
        float largura;
        FormattedCharSequence seq;
    }

    public final Estilo estilo;
    private final Font font;
    private final List<Letra> letras = new ArrayList<>();
    private final int linhas, fim;
    private int t, letrasFaladas;
    private final Runnable som;

    public Fala(String texto, Estilo e, Font font, Runnable som) {
        this.estilo = e;
        this.font = font;
        this.som = som;
        montar(texto);
        int ultima = 0, linha = 0, naLinha = 0, tempo = 0;
        for (Letra l : letras) {
            l.revela = tempo;
            l.linha = linha;
            tempo += 1 + (l.espaco ? 0 : e.pausas.getOrDefault(l.s.charAt(0), 0));
            ultima = l.revela;
            naLinha++;
            // Mesma regra do fishText: quebra se passar do máximo, ou num espaço depois do mínimo.
            if (naLinha > e.quebraMax || (l.espaco && naLinha > e.quebraMin)) {
                linha++;
                naLinha = 0;
            }
        }
        this.linhas = letras.isEmpty() ? 0 : letras.get(letras.size() - 1).linha + 1;
        this.fim = ultima + e.tempo + Math.round(letras.size() * e.tempoPorLetra);
    }

    private void montar(String texto) {
        int corAtual = estilo.cor;
        int indice = 0;
        // Destaques valem por palavra: acha o começo e o fim de cada uma antes.
        String minus = texto.toLowerCase();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if ((c == '&' || c == '§') && i + 1 < texto.length()) {
                ChatFormatting f = ChatFormatting.getByCode(Character.toLowerCase(texto.charAt(i + 1)));
                if (f != null) {
                    corAtual = f == ChatFormatting.RESET || f.getColor() == null ? estilo.cor : 0xFF000000 | f.getColor();
                    i++;
                    continue;
                }
            }
            int cp = texto.codePointAt(i);
            String s = new String(Character.toChars(cp));
            if (Character.charCount(cp) == 2) i++;
            Letra l = new Letra();
            l.s = s;
            l.espaco = s.equals(" ");
            l.cor = corAtual;
            l.contorno = estilo.contorno;
            l.indice = indice++;
            Estilo.Destaque d = destaque(minus, i);
            if (d != null) {
                if (d.cor() != null) l.cor = d.cor();
                if (d.contorno() != null) l.contorno = d.contorno();
                l.tremer = d.tremer();
            }
            l.seq = Component.literal(s).withStyle(st -> st.withBold(estilo.negrito).withItalic(estilo.italico)).getVisualOrderText();
            l.largura = l.espaco ? estilo.larguraEspaco : font.width(l.seq) + estilo.espaco;
            letras.add(l);
        }
    }

    private Estilo.Destaque destaque(String minus, int i) {
        if (estilo.destaques.isEmpty() || !Character.isLetterOrDigit(minus.charAt(i))) return null;
        int a = i, b = i;
        while (a > 0 && Character.isLetterOrDigit(minus.charAt(a - 1))) a--;
        while (b < minus.length() && Character.isLetterOrDigit(minus.charAt(b))) b++;
        String palavra = minus.substring(a, b);
        for (Estilo.Destaque d : estilo.destaques) if (d.palavras().contains(palavra)) return d;
        return null;
    }

    // Com segurar ligado a fala fica parada, já escrita, até alguém soltar (usado na contagem do aviso).
    public boolean segurar;

    public void tick() {
        if (segurar && t >= fim - estilo.saida - 1) return;
        t++;
        for (Letra l : letras) {
            if (l.revela == t && !l.espaco && ++letrasFaladas % estilo.somACada == 1 % estilo.somACada) som.run();
        }
    }

    public boolean acabou() {
        return t > fim;
    }

    // ---- easing do fishText ----
    private static float expIn(float x) {
        return x <= 0 ? 0 : (float) Math.pow(2, 10 * (x - 1));
    }

    private static float sineInOut(float x) {
        return (float) (0.5 * (1 - Math.cos(Math.PI * x)));
    }

    private float largLinha(int linha, int ate) {
        float w = 0;
        for (Letra l : letras) if (l.linha == linha && l.revela <= ate) w += l.largura;
        return w;
    }

    private int linhasVisiveis(int ate) {
        int n = 0;
        for (Letra l : letras) if (l.revela <= ate) n = l.linha + 1;
        return n;
    }

    public float largura(float p) {
        int ate = (int) (t + p);
        float w = 0;
        for (int i = 0; i < linhas; i++) w = Math.max(w, largLinha(i, ate));
        return w;
    }

    public float altura(float p) {
        return linhasVisiveis((int) (t + p)) * estilo.linha;
    }

    // Quanto da saída já aconteceu (0 a 1). Serve para o fundo do balão sumir junto.
    public float saida(float p) {
        float T = t + p;
        return Mth.clamp((T - (fim - estilo.saida)) / estilo.saida, 0, 1);
    }

    public void desenhar(PoseStack pose, MultiBufferSource buf, float p, int luz) {
        float T = t + p;
        int agora = (int) T, antes = agora - 1;
        float k = sineInOut(T - agora);
        float op = saida(p);
        int nAgora = linhasVisiveis(agora), nAntes = Math.max(1, linhasVisiveis(antes));
        float[] offAgora = new float[linhas], offAntes = new float[linhas];
        for (Letra l : letras) {
            if (l.revela > agora) break;
            float wAgora = largLinha(l.linha, agora), wAntes = largLinha(l.linha, antes);
            float xAgora = -wAgora / 2 + offAgora[l.linha];
            float xAntes = l.revela <= antes ? -wAntes / 2 + offAntes[l.linha] : xAgora;
            offAgora[l.linha] += l.largura;
            if (l.revela <= antes) offAntes[l.linha] += l.largura;
            if (l.espaco || op >= 1) continue;

            float yAgora = -(nAgora - l.linha) * estilo.linha;
            float yAntes = l.revela <= antes ? -(nAntes - l.linha) * estilo.linha : yAgora;
            float x = Mth.lerp(k, xAntes, xAgora), y = Mth.lerp(k, yAntes, yAgora);

            float ip = 1 - Mth.clamp((T - l.revela) / estilo.entrada, 0, 1);
            float sobe = -expIn(ip) * 5 - op * 4;
            switch (estilo.animacao) {
                case "onda" -> sobe += Mth.sin(T / 5f + l.indice / 2f) * 0.5f;
                case "pular" -> sobe += Math.abs(Mth.sin(T / 3f + l.indice / 2f)) * 1.5f;
                case "flutuar" -> sobe += Mth.sin(T / 12f + l.indice / 6f) * 1.2f;
                default -> {
                }
            }
            if (l.tremer || estilo.animacao.equals("tremer")) {
                long h = (long) agora * 31 + l.indice * 17L;
                x += ((h * 2654435761L >>> 7) % 100 / 100f - 0.5f) * 1.5f;
                y += ((h * 40503L >>> 5) % 100 / 100f - 0.5f) * 1.5f;
            }
            int cor = estilo.gradiente != null ? gradiente(l.indice * 0.15f + T * 0.04f) : l.cor;

            pose.pushPose();
            pose.translate(x, y - sobe + estilo.linha - 1, 0);
            pose.scale(1, 1 - op, 1);
            pose.translate(0, -(estilo.linha - 1), 0);
            Matrix4f m = pose.last().pose();
            if (l.contorno != null) font.drawInBatch8xOutline(l.seq, 0, 0, cor, l.contorno, m, buf, luz);
            else font.drawInBatch(l.seq, 0, 0, cor, estilo.sombra, m, buf, Font.DisplayMode.NORMAL, 0, luz);
            pose.popPose();
        }
    }

    // Gradiente misturando em espaço linear, como o lerpLinearRgb do fishText.
    private int gradiente(float g) {
        int[] c = estilo.gradiente;
        int i = Math.floorMod((int) Math.floor(g), c.length), j = (i + 1) % c.length;
        float k = g - (float) Math.floor(g);
        int r = 0;
        for (int sh = 16; sh >= 0; sh -= 8) {
            double a = lin((c[i] >> sh) & 255), b = lin((c[j] >> sh) & 255);
            r |= srgb(a + (b - a) * k) << sh;
        }
        return 0xFF000000 | r;
    }

    private static double lin(int v) {
        double c = v / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int srgb(double c) {
        c = c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055;
        return Mth.clamp((int) Math.round(c * 255), 0, 255);
    }
}
