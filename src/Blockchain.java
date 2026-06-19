import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Gerencia a estrutura de dados do Ledger utilizando conceitos de Blockchain.
 * Garante a persistência local, validação de encadeamento por hash e controle de saldo.
 */
public class Blockchain implements Serializable {
    private List<Bloco> chain;
    private String arquivoLedger;

    public Blockchain(int brokerId) {
        this.arquivoLedger = "ledger_broker_" + brokerId + ".txt";
        this.chain = new ArrayList<>();

        // Tenta restaurar o estado anterior do disco; se falhar, inicializa o bloco gênese
        if (!carregarDoDisco()) {
            System.out.println("[LEDGER] Criando novo Ledger (Gênese).");
            Transacao genese = new Transacao(Transacao.Tipo.GENESE, "SISTEMA", "SENSOR_ID_ALL", 1000.0, "Carga Inicial", "SIG_OK");
            chain.add(new Bloco(0, genese, "0"));
            salvarEmDisco();
        } else {
            System.out.println("[LEDGER] Ledger carregado de " + arquivoLedger + ": " + chain.size() + " blocos.");
        }
    }

    /**
     * Valida as regras de negócio e de criptografia antes de adicionar uma nova transação.
     * Verifica saldo em caso de pagamentos e a integridade do hash do bloco anterior.
     */
    public synchronized boolean validarEAdicionarBloco(Transacao t) {
        if (t.tipo == Transacao.Tipo.PAGAMENTO) {
            double saldoDisponivel = getSaldo(t.remetente);
            if (saldoDisponivel < t.valor) {
                System.err.println("[BLOCKCHAIN] OPERAÇÃO NEGADA: Saldo insuficiente de " + t.remetente + " (Saldo: " + saldoDisponivel + ")");
                return false;
            }
        }

        Bloco ultimo = chain.get(chain.size() - 1);
        Bloco novoBloco = new Bloco(chain.size(), t, ultimo.hash);

        // Validação da integridade da corrente e do hash do novo bloco
        if (!novoBloco.hashAnterior.equals(ultimo.hash)) return false;
        if (!novoBloco.hash.equals(novoBloco.calcularHash())) return false;

        this.chain.add(novoBloco);
        salvarEmDisco();
        return true;
    }

    /**
     * Persiste a lista de blocos no armazenamento local utilizando serialização de objetos.
     */
    public synchronized void salvarEmDisco() {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(arquivoLedger))) {
            out.writeObject(chain);
        } catch (IOException e) {
            System.err.println("Erro ao salvar arquivo .txt: " + e.getMessage());
        }
    }

    /**
     * Carrega o histórico de transações do disco para a memória.
     */
    @SuppressWarnings("unchecked")
    private boolean carregarDoDisco() {
        File file = new File(arquivoLedger);
        if (!file.exists()) return false;

        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(arquivoLedger))) {
            this.chain = (List<Bloco>) in.readObject();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Calcula o saldo acumulado de uma identidade percorrendo todo o histórico de transações.
     * Considera créditos e débitos para transações do tipo PAGAMENTO.
     */
    public double getSaldo(String identidade) {
        double saldo = 10.0; // Saldo inicial padrão para novas contas
        if (identidade == null) return 0.0;

        synchronized (this) {
            for (Bloco b : chain) {
                Transacao t = b.transacao;
                if (t == null) continue;

                String rem = t.remetente.trim();
                String dest = t.destino.trim();
                String idBusca = identidade.trim();

                if (t.tipo == Transacao.Tipo.PAGAMENTO) {
                    if (rem.equalsIgnoreCase(idBusca)) saldo -= t.valor;
                    if (dest.equalsIgnoreCase(idBusca)) saldo += t.valor;
                }
            }
        }
        return saldo;
    }

    public List<Bloco> getChain() { return chain; }

    /**
     * Verifica se toda a corrente de blocos permanece íntegra, revalidando todos os hashes.
     */
    public boolean isChainValid() {
        for (int i = 1; i < chain.size(); i++) {
            Bloco atual = chain.get(i);
            Bloco anterior = chain.get(i - 1);
            if (!atual.hash.equals(atual.calcularHash())) return false;
            if (!atual.hashAnterior.equals(anterior.hash)) return false;
        }
        return true;
    }
}