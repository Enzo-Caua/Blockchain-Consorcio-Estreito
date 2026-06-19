import java.io.Serializable;
import java.security.MessageDigest;
import java.util.Date;

/**
 * Representa uma unidade fundamental da Blockchain.
 * Contém a transação realizada e o elo criptográfico (hash) com o bloco anterior.
 */
public class Bloco implements Serializable {
    private static final long serialVersionUID = 1L;

    public int indice;
    public long timestamp;
    public Transacao transacao;
    public String hashAnterior;
    public String hash;

    public Bloco(int index, Transacao transacao, String hashAnterior) {
        this.indice = index;
        this.timestamp = new java.util.Date().getTime();
        this.transacao = transacao;
        this.hashAnterior = hashAnterior;
        this.hash = calcularHash();
    }

    /**
     * Gera o identificador único (hash) do bloco baseado em seu conteúdo.
     * Utiliza o algoritmo SHA-256 para garantir que qualquer alteração nos dados
     * resulte em um hash completamente diferente.
     */
    public String calcularHash() {
        String input = indice + timestamp + (transacao != null ? transacao.toString() : "") + hashAnterior;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes("UTF-8"));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}