package com.clovestudios.clovebubble;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

// O mod só funciona em servidor com licença assinada pela Clove's Studios.
// A licença é "Nome do servidor:assinatura", gerada com a chave privada que fica só com a Clove's (chat-bubble/licenca.js).
// Aqui só existe a chave pública: ela confere a assinatura, mas não cria licença nova.
public final class Licenca {
    private static final String PUBLICA = "MCowBQYDK2VwAyEAqKWSL8+o6LI7FLSKFpx2GAC5RQDF1kTAt9lij/pz/Ms=";

    private Licenca() {
    }

    public static boolean valida(String linha) {
        if (linha == null) return false;
        int i = linha.lastIndexOf(':');
        if (i <= 0) return false;
        try {
            PublicKey chave = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(PUBLICA)));
            Signature s = Signature.getInstance("Ed25519");
            s.initVerify(chave);
            s.update(("clovebubble|" + linha.substring(0, i)).getBytes(StandardCharsets.UTF_8));
            return s.verify(Base64.getDecoder().decode(linha.substring(i + 1)));
        } catch (Exception e) {
            return false;
        }
    }

    public static String nome(String linha) {
        int i = linha == null ? -1 : linha.lastIndexOf(':');
        return i > 0 ? linha.substring(0, i) : "";
    }
}
