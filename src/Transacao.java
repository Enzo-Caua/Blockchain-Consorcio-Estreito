import java.io.Serializable;

/**
 * Define a estrutura de uma operação registrada no Ledger.
 * Suporta transações financeiras, registros de laudos militares e blocos iniciais do sistema.
 */
public class Transacao implements Serializable {
    public enum Tipo { PAGAMENTO, LAUDO, GENESE }

    public Tipo tipo;
    public String remetente;   // Identificador público do autor (ex: Chave RSA)
    public String destino;     // Identificador do destinatário (ex: Consórcio ou Público)
    public double valor;       // Quantidade de tokens envolvida
    public String detalhes;    // Informações textuais adicionais (ex: Conteúdo do laudo)
    public String assinatura;  // Prova criptográfica de autenticidade

    public Transacao(Tipo t, String rem, String dest, double v, String det, String ass) {
        this.tipo = t; this.remetente = rem; this.destino = dest;
        this.valor = v; this.detalhes = det; this.assinatura = ass;
    }

    @Override
    public String toString() {
        return tipo + "|" + remetente + "|" + destino + "|" + valor + "|" + detalhes;
    }
}