import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.security.KeyPair;
import java.util.*;
import java.net.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orquestrador de Setor (Broker).
 * Gerencia a exclusão mútua distribuída (Ricart-Agrawala), o Ledger local,
 * e a coordenação de drones para atendimento de missões.
 */
public class Broker {
    private final int id, porta;
    private final List<String> vizinhos;
    private final List<String> enderecosDrones;
    private int relogioLamport = 0;

    // Estados do protocolo de exclusão mútua
    public enum Estado { RELEASED, WANTED, HELD }
    private volatile Estado estadoAtual = Estado.RELEASED;

    private final PriorityQueue<Missao> filaGlobal = new PriorityQueue<>();
    private final Set<String> acksConfirmados = Collections.synchronizedSet(new HashSet<>());
    private final List<Mensagem> filaDeEsperaConsenso = new ArrayList<>();

    private final Blockchain blockchain;
    private KeyPair chaves;
    private String minhaPublica;

    private int quantidadeVotos = 0;
    private int votosEsperados = 0;
    private int timestampPedido = 0;
    private int prioridadePedido = 0;

    private final Map<Integer, Boolean> frotaDrones = new ConcurrentHashMap<>();

    public Broker(int id, int porta, List<String> vizinhos, List<String> drones) throws Exception {
        this.id = id; this.porta = porta;
        this.vizinhos = vizinhos;
        this.enderecosDrones = drones;

        // Inicialização de identidade criptográfica e ledger persistente
        this.chaves = CriptoUtils.gerarChaves();
        this.minhaPublica = CriptoUtils.publicKeyToString(chaves.getPublic());
        this.blockchain = new Blockchain(this.id);

        for (int i = 1; i <= 8; i++) frotaDrones.put(i, true);
    }

    public void iniciar() {
        // Servidor para recebimento de comunicações de vizinhos, drones e usuários
        new Thread(() -> {
            try (ServerSocket server = new ServerSocket(porta)) {
                System.out.println("\u001B[32m[SISTEMA] Broker " + id + " online. Identidade: " + minhaPublica.substring(0,10) + "...\u001B[0m");
                while (true) new Thread(new GerenciadorMsg(server.accept(), this)).start();
            } catch (Exception e) { e.printStackTrace(); }
        }).start();

        // Procedimento de sincronização inicial para capturar estado atual da rede
        new Thread(() -> {
            try {
                Thread.sleep(2000);
                System.out.println("[SISTEMA] Solicitando estado atual da rede...");
                enviarParaTodos("SYNC_REQ", 0, 0, Mensagem.GET_BLOCKCHAIN);
                enviarParaTodos("QUEUE_REQ", 0, 0, Mensagem.SYNC_QUEUE_REQUEST);
            } catch (Exception e) {}
        }).start();

        new Thread(this::threadSincroniaPeriodica).start();

        // Envio de batimentos cardíacos ao dashboard
        new Thread(() -> {
            while (true) {
                try (Socket s = new Socket("127.0.0.1", 7000);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {
                    out.writeObject(new Mensagem(Mensagem.HEARTBEAT, 0, this.id, "Broker " + this.id, this.porta, 0));
                    out.flush();
                    Thread.sleep(2000);
                } catch (Exception e) { }
            }
        }).start();

        new Thread(this::processarFilaMissoes).start();
    }

    /**
     * Garante a integridade da rede solicitando sincronização periodicamente.
     */
    private void threadSincroniaPeriodica() {
        while (true) {
            try {
                Thread.sleep(30000);
                if (estadoAtual == Estado.RELEASED) {
                    System.out.println("\u001B[36m[MANUTENÇÃO] Verificando integridade com vizinhos...\u001B[0m");
                    enviarParaTodos("PERIODIC_CHECK", 0, 0, Mensagem.GET_BLOCKCHAIN);
                }
            } catch (Exception e) {}
        }
    }

    /**
     * Monitora a fila de missões e tenta executá-las se houver recursos (drones) disponíveis.
     */
    private void processarFilaMissoes() {
        while (true) {
            try {
                Missao proxima = null;
                synchronized (this) { proxima = filaGlobal.peek(); }

                if (proxima != null && estadoAtual == Estado.RELEASED && buscarDroneLivre() != -1) {
                    realizarCicloDeMissao(proxima);
                }
                Thread.sleep(200);
            } catch (Exception e) {}
        }
    }

    /**
     * Executa o ciclo de vida completo de uma missão: validação, consenso distribuído,
     * pagamento na blockchain, comando ao drone e geração de laudo.
     */
    public void realizarCicloDeMissao(Missao missao) {
        try {
            int lastIdx = missao.idUnico.lastIndexOf("_");
            String idEmpresa = (lastIdx != -1) ? missao.idUnico.substring(0, lastIdx) : missao.idUnico;

            // Validação de saldo antes de iniciar a disputa por recursos
            double saldoAtual = blockchain.getSaldo(idEmpresa);
            if (saldoAtual < 1.0) {
                System.out.println("\u001B[31m[BLOQUEIO] " + idEmpresa + " sem saldo suficiente (" + saldoAtual + "). Cancelando.\u001B[0m");
                removerMissaoFila(missao.idUnico);
                enviarParaTodos(missao.idUnico, 0, 0, Mensagem.QUEUE_REMOVE);
                return;
            }

            // Início do Algoritmo Ricart-Agrawala
            synchronized (this) {
                this.estadoAtual = Estado.WANTED;
                this.timestampPedido = getTempoEIncrementar();
                this.prioridadePedido = missao.getPrioridadeEfetiva();
                this.quantidadeVotos = 0;
                this.votosEsperados = vizinhos.size();
            }

            System.out.println("[CONSENSO] Solicitando permissão para " + idEmpresa + " (Prio: " + prioridadePedido + ")");
            enviarParaTodos("REQ_SC", prioridadePedido, 0, Mensagem.REQUEST);

            long timeout = System.currentTimeMillis() + 5000;
            while (this.estadoAtual != Estado.HELD && System.currentTimeMillis() < timeout) {
                Thread.sleep(50);
            }

            if (this.estadoAtual != Estado.HELD) {
                System.err.println("[TIMEOUT] Falha ao obter consenso para missão: " + missao.idUnico);
                liberarConsenso();
                return;
            }

            // Seção Crítica: Apenas um nó na rede executa este bloco por vez
            synchronized (this) {
                int droneID = buscarDroneLivre();

                if (droneID != -1 && filaGlobal.contains(missao)) {

                    Transacao pagto = new Transacao(
                            Transacao.Tipo.PAGAMENTO,
                            idEmpresa,
                            "CONSORCIO",
                            1.0,
                            "Escolta: " + missao.idUnico,
                            "ASSINADO"
                    );

                    // Grava o pagamento e despacha o drone
                    if (blockchain.validarEAdicionarBloco(pagto)) {
                        enviarParaTodosTransacao(pagto, Mensagem.NEW_BLOCK);
                        System.out.println("\u001B[32m[PAGAMENTO] 1.0 token debitado de " + idEmpresa + ". Saldo restante: " + blockchain.getSaldo(idEmpresa) + "\u001B[0m");

                        if (comandarDrone(droneID, missao)) {
                            atualizarStatusDrone(droneID, false, this.id, missao.prioridadeBase, missao.idUnico);
                            removerMissaoFila(missao.idUnico);
                            enviarParaTodos(missao.idUnico, 0, 0, Mensagem.QUEUE_REMOVE);

                            // Registro documental da missão no ledger
                            String textoLaudo = "LAUDO: Drone " + droneID + " iniciou missao de " + idEmpresa;
                            String ass = CriptoUtils.assinar(textoLaudo, this.chaves.getPrivate());
                            Transacao laudo = new Transacao(Transacao.Tipo.LAUDO, "BROKER_" + this.id, "PUBLICO", 0.0, textoLaudo, ass);

                            if (blockchain.validarEAdicionarBloco(laudo)) {
                                enviarParaTodosTransacao(laudo, Mensagem.NEW_BLOCK);
                            }
                        }
                    } else {
                        System.out.println("\u001B[31m[ERRO] Saldo insuficiente no momento da gravação para " + idEmpresa + "\u001B[0m");
                        removerMissaoFila(missao.idUnico);
                        enviarParaTodos(missao.idUnico, 0, 0, Mensagem.QUEUE_REMOVE);
                    }
                }
            }

            liberarConsenso();

        } catch (Exception e) {
            System.err.println("[ERRO] Falha crítica no ciclo de missão: " + e.getMessage());
            liberarConsenso();
        }
    }

    /**
     * Aplica a regra da corrente mais longa para resolver forks na rede.
     */
    public synchronized void sincronizarBlockchain(List<Bloco> novaChain) {
        if (novaChain == null || novaChain.isEmpty()) return;

        if (novaChain.size() > blockchain.getChain().size()) {
            blockchain.getChain().clear();
            blockchain.getChain().addAll(novaChain);
            blockchain.salvarEmDisco();
            System.out.println("\u001B[35m[LEDGER] Corrente atualizada via rede. Altura: " + blockchain.getChain().size() + "\u001B[0m");
        }
    }

    /**
     * Envia as respostas adiadas para vizinhos que solicitaram acesso à seção crítica.
     */
    private void liberarConsenso() {
        this.estadoAtual = Estado.RELEASED;
        synchronized(filaDeEsperaConsenso) {
            for (Mensagem m : filaDeEsperaConsenso) {
                enviarMensagemUnica(m.getIdRemetente(), Mensagem.REPLY, "OK", 0);
            }
            filaDeEsperaConsenso.clear();
        }
    }

    /**
     * Broadcast de uma transação blockchain para todos os nós e auditores.
     */
    private void enviarParaTodosTransacao(Transacao t, int tipo) {
        int tempo = getTempoEIncrementar();
        for (String v : vizinhos) {
            new Thread(() -> {
                Mensagem m = new Mensagem(tipo, tempo, this.id, "TX", 0, 0);
                m.setObjetoExtra(t);
                enviarMensagemRede(v, m);
            }).start();
        }
        enviarMensagemRede("127.0.0.1:6002", new Mensagem(tipo, tempo, this.id, "TX", 0, 0) {{ setObjetoExtra(t); }});
    }

    private void enviarMensagemRede(String dest, Mensagem m) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(dest.split(":")[0], Integer.parseInt(dest.split(":")[1])), 500);
            ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
            out.writeObject(m); out.flush();
        } catch (Exception e) { }
    }

    public void enviarParaTodos(String txt, int urg, int idD, int tipo) {
        int tempo = getTempoEIncrementar();
        for (String v : new ArrayList<>(vizinhos)) {
            new Thread(() -> {
                Mensagem m = new Mensagem(tipo, tempo, this.id, txt, urg, idD);
                if (!enviarComRetry(v, m, 2) && tipo == Mensagem.REQUEST) {
                    synchronized (this) { this.votosEsperados--; verificarVotos(); }
                }
            }).start();
        }
    }

    /**
     * Tenta enviar uma mensagem com persistência em caso de falhas temporárias.
     */
    private boolean enviarComRetry(String dest, Mensagem m, int tent) {
        for (int i = 0; i < tent; i++) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(dest.split(":")[0], Integer.parseInt(dest.split(":")[1])), 400);
                ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
                out.writeObject(m); out.flush();
                if (tipoRequerACK(m.getTipo())) return aguardarACK(m.getMsgId());
                return true;
            } catch (Exception e) { }
        }
        return false;
    }

    private boolean tipoRequerACK(int tipo) {
        return tipo == Mensagem.QUEUE_ADD || tipo == Mensagem.QUEUE_REMOVE || tipo == Mensagem.REQUEST;
    }

    private boolean aguardarACK(String id) {
        long lim = System.currentTimeMillis() + 1500;
        while (System.currentTimeMillis() < lim) {
            if (acksConfirmados.remove(id)) return true;
            try { Thread.sleep(50); } catch(Exception e){}
        }
        return false;
    }

    public void enviarMensagemUnica(int idDest, int tipo, String txt, int idDrone) {
        String portaAlvo = ":" + (5000 + idDest);
        vizinhos.stream().filter(v -> v.contains(portaAlvo)).findFirst().ifPresent(v -> {
            Mensagem m = new Mensagem(tipo, getTempoEIncrementar(), this.id, txt, 0, idDrone);
            if (tipo == Mensagem.SYNC_BLOCKCHAIN) m.setObjetoExtra(new ArrayList<>(blockchain.getChain()));
            enviarMensagemRede(v, m);
        });
    }

    /**
     * Envia o comando de ativação para a porta de rede específica do drone.
     */
    private boolean comandarDrone(int droneID, Missao m) {
        try {
            String addr = enderecosDrones.get(droneID - 1);
            Socket s = new Socket();
            s.connect(new InetSocketAddress(addr.split(":")[0], Integer.parseInt(addr.split(":")[1])), 1000);
            ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
            out.writeObject(new Mensagem(Mensagem.DRONE_CMD, getTempoEIncrementar(), this.id, m.idUnico, m.prioridadeBase, droneID));
            out.flush(); s.close();
            return true;
        } catch (Exception e) { return false; }
    }

    public synchronized void registrarACK(String id) { acksConfirmados.add(id); }
    public synchronized void incrementarVotos() { this.quantidadeVotos++; verificarVotos(); }
    private synchronized void verificarVotos() { if (this.quantidadeVotos >= votosEsperados && estadoAtual == Estado.WANTED) this.estadoAtual = Estado.HELD; }
    public synchronized int getTempoEIncrementar() { return ++relogioLamport; }
    public synchronized void atualizarRelogio(int t) { this.relogioLamport = Math.max(this.relogioLamport, t) + 1; }
    public synchronized void adicionarMissaoFila(String id, int p, int t) { if (!filaGlobal.contains(new Missao(id, p, t))) filaGlobal.add(new Missao(id, p, t)); }
    public synchronized void removerMissaoFila(String id) { filaGlobal.removeIf(m -> m.idUnico.equals(id)); }
    public synchronized int buscarDroneLivre() { return frotaDrones.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).findFirst().orElse(-1); }
    public void adicionarNaFilaConsenso(Mensagem m) { synchronized(filaDeEsperaConsenso) { filaDeEsperaConsenso.add(m); } }
    public Blockchain getBlockchain() { return blockchain; }
    public Estado getEstadoAtual() { return estadoAtual; }
    public int getPrioridadePedido() { return prioridadePedido; }
    public int getTimestampPedido() { return timestampPedido; }
    public int getId() { return id; }
    public List<Missao> getFilaGlobal() { return new ArrayList<>(filaGlobal); }

    /**
     * Atualiza o estado do drone localmente e notifica os painéis de monitoramento.
     */
    public synchronized void atualizarStatusDrone(int idD, boolean l, int idB, int u, String idM) {
        frotaDrones.put(idD, l);
        Mensagem m = new Mensagem(l ? Mensagem.DRONE_RELEASED : Mensagem.DRONE_BUSY, getTempoEIncrementar(), idB, idM, u, idD);
        enviarMensagemRede("127.0.0.1:6000", m);
        if (idB == this.id || l) enviarMensagemRede("127.0.0.1:6002", m);
    }

    public void registrarAlertaSensorP3(int urgencia, String prefixo) {
        String idM = prefixo + "_" + System.nanoTime();
        int tempo = getTempoEIncrementar();
        adicionarMissaoFila(idM, urgencia, tempo);
        enviarParaTodos(idM, urgencia, 0, Mensagem.QUEUE_ADD);
    }

    public void tratarFalhaDrone(int d, int u) {
        registrarAlertaSensorP3(u, "RETRY");
        atualizarStatusDrone(d, true, 0, 0, "-");
    }

    public void enviarMensagemEstado(int idDest, List<Missao> fila) {
        enviarMensagemUnica(idDest, Mensagem.SYNC_QUEUE_RESPONSE, "STATE", 0);
    }

    public static void main(String[] args) throws Exception {
        new Broker(Integer.parseInt(args[0]), Integer.parseInt(args[1]),
                Arrays.asList(args[2].split(",")), Arrays.asList(args[3].split(","))).iniciar();
    }
}