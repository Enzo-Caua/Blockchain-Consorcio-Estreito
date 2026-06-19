import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Utilitários de Criptografia Assimétrica.
 * Provê métodos para geração de chaves, assinatura digital e verificação utilizando o algoritmo RSA.
 */
public class CriptoUtils {
    /**
     * Gera um par de chaves RSA de 2048 bits.
     */
    public static KeyPair gerarChaves() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        return gen.generateKeyPair();
    }

    /**
     * Assina uma string de dados usando a chave privada e o algoritmo SHA256withRSA.
     */
    public static String assinar(String dados, PrivateKey privada) throws Exception {
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privada);
        sig.update(dados.getBytes());
        return Base64.getEncoder().encodeToString(sig.sign());
    }

    /**
     * Verifica a validade de uma assinatura digital utilizando a chave pública em formato Base64.
     */
    public static boolean verificar(String dados, String assinatura, String chavePublicaBase64) {
        try {
            byte[] chaveBytes = Base64.getDecoder().decode(chavePublicaBase64);
            X509EncodedKeySpec spec = new X509EncodedKeySpec(chaveBytes);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            PublicKey publica = kf.generatePublic(spec);

            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(publica);
            sig.update(dados.getBytes());
            return sig.verify(Base64.getDecoder().decode(assinatura));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Converte uma chave pública para sua representação textual em Base64.
     */
    public static String publicKeyToString(PublicKey publica) {
        return Base64.getEncoder().encodeToString(publica.getEncoded());
    }
}