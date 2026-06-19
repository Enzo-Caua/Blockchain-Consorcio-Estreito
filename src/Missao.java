import java.io.Serializable;

/**
 * Representa uma tarefa de escolta ou reconhecimento a ser processada.
 * Implementa lógica de 'Aging' para evitar que tarefas de baixa prioridade fiquem
 * indefinidamente no final da fila.
 */
public class Missao implements Comparable<Missao>, Serializable {
    private static final long serialVersionUID = 1L;

    public String idUnico;
    public int prioridadeBase;
    public long instanteCriacao;
    public int timestampLamport;

    public Missao(String idUnico, int prioridade, int timestampLamport) {
        this.idUnico = idUnico;
        this.prioridadeBase = prioridade;
        this.timestampLamport = timestampLamport;
        this.instanteCriacao = System.currentTimeMillis();
    }

    /**
     * Calcula a prioridade dinâmica somando bônus baseados no tempo de espera.
     */
    public int getPrioridadeEfetiva() {
        long esperaSegundos = (System.currentTimeMillis() - instanteCriacao) / 1000;
        int bonusAging = (int) (esperaSegundos / 15);
        return prioridadeBase + bonusAging;
    }

    /**
     * Define a ordem de processamento:
     * 1. Prioridade mais alta.
     * 2. Timestamp de Lamport menor (ordem cronológica causal).
     * 3. ID alfabético para desempate final.
     */
    @Override
    public int compareTo(Missao outra) {
        int p1 = this.getPrioridadeEfetiva();
        int p2 = outra.getPrioridadeEfetiva();

        if (p1 != p2) return Integer.compare(p2, p1);
        if (this.timestampLamport != outra.timestampLamport)
            return Integer.compare(this.timestampLamport, outra.timestampLamport);
        return this.idUnico.compareTo(outra.idUnico);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Missao)) return false;
        return idUnico.equals(((Missao) o).idUnico);
    }

    @Override
    public int hashCode() { return idUnico.hashCode(); }
}