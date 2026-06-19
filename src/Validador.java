import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.text.SimpleDateFormat;

/**
 * Atua como um Auditor de Consistência Global.
 * Monitora eventos de drones e valida transações da Blockchain para garantir
 * que o sistema opere dentro das regras de integridade e persistência documental.
 */
public class Validador {
    // Monitoramento de ocupação de drones e missões
    private final Map<Integer, String> droneOcupadoPor = new ConcurrentHashMap<>();
    private final Map<String, Integer> missaoAtendidaPor = new ConcurrentHashMap<>();

    // Auditoria de Blockchain
    private final Blockchain blockchain = new Blockchain(0);
    private int totalTransacoes = 0;
    private boolean sistemaIntegro = true;

    private int violacoesDetectadas = 0;
    private long timestampUltimoErro = 0;
    private final int DURACAO_ALERTA_MS = 2000;

    private PrintWriter logWriter;

    // Definição de cores ANSI para a interface de terminal
    private final String AMARELO = "\u001B[33m";
    private final String VERMELHO = "\u001B[31m";
    private final String VERDE = "\u001B[32m";
    private final String CIANO = "\u001B[36m";
    private final String RESET = "\u001B[0m";

    public Validador(int porta) {
        inicializarLog();
        escreverLog("--- INICIANDO NOVA SESSÃO DE AUDITORIA DE GUERRA ---");

        // Thread de interface: responsável por renderizar o painel visual periodicamente
        new Thread(() -> {
            while (true) {
                renderizarPainelCompleto();
                try { Thread.sleep(800); } catch (Exception e) {}
            }
        }).start();

        iniciarServidor(porta);
    }

    /**
     * Prepara o arquivo de log para registro persistente dos eventos de auditoria.
     */
    private void inicializarLog() {
        try {
            FileWriter fw = new FileWriter("log_consistencia.txt", false);
            this.logWriter = new PrintWriter(new BufferedWriter(fw));
        } catch (IOException e) { e.printStackTrace(); }
    }

    /**
     * Registra uma mensagem no arquivo de log com carimbo de tempo (timestamp).
     */
    private synchronized void escreverLog(String mensagem) {
        String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
        if (logWriter != null) {
            logWriter.println("[" + ts + "] " + mensagem);
            logWriter.flush();
        }
    }

    /**
     * Inicia o servidor de recepção de eventos de outros componentes do sistema.
     */
    private void iniciarServidor(int porta) {
        try (ServerSocket server = new ServerSocket(porta)) {
            while (true) {
                Socket s = server.accept();
                new Thread(() -> {
                    try (ObjectInputStream in = new ObjectInputStream(s.getInputStream())) {
                        Mensagem msg = (Mensagem) in.readObject();
                        processarEvento(msg);
                    } catch (Exception e) { }
                }).start();
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    /**
     * Processa cada mensagem recebida, atualizando o estado do monitoramento ou
     * validando blocos da blockchain.
     */
    private synchronized void processarEvento(Mensagem msg) {
        int tipo = msg.getTipo();

        if (tipo == Mensagem.DRONE_BUSY) {
            droneOcupadoPor.put(msg.getIdDrone(), msg.getConteudo());
            escreverLog(String.format("[DRONE] %d ocupado por missão %s", msg.getIdDrone(), msg.getConteudo()));
        }
        else if (tipo == Mensagem.DRONE_RELEASED || tipo == Mensagem.DRONE_FAILED) {
            droneOcupadoPor.remove(msg.getIdDrone());
            escreverLog(String.format("[DRONE] %d liberado.", msg.getIdDrone()));
        }
        else if (tipo == Mensagem.NEW_BLOCK) {
            Transacao t = (Transacao) msg.getObjetoExtra();
            if (t != null) {
                // O Validador verifica o hash do bloco de forma independente
                boolean integro = blockchain.validarEAdicionarBloco(t);

                if (integro) {
                    totalTransacoes++;
                    if (t.tipo == Transacao.Tipo.LAUDO) {
                        escreverLog(">>> EVIDÊNCIA CONFIRMADA (HASH OK): " + t.detalhes);
                    }
                } else {
                    escreverLog("!!! TENTATIVA DE ADULTERAÇÃO DETECTADA NO LEDGER !!!");
                    sistemaIntegro = false;
                }
            }
        }
    }

    private void registrarViolacao(String erro) {
        violacoesDetectadas++;
        timestampUltimoErro = System.currentTimeMillis();
        escreverLog("!!! VIOLAÇÃO DE CONCORRÊNCIA: " + erro);
    }

    /**
     * Renderiza o painel de auditoria no terminal utilizando caracteres ASCII e cores.
     */
    private synchronized void renderizarPainelCompleto() {
        System.out.print("\033[H\033[2J\033[3J");
        System.out.flush();

        String hora = new SimpleDateFormat("HH:mm:ss").format(new Date());

        System.out.println(AMARELO + "╔═════════════════════════════════════════════════════════════╗");
        String titulo = "               AUDITORIA DE GUERRA E BLOCKCHAIN";
        System.out.println("║" + RESET + String.format("%-61s", titulo) + AMARELO + "║");
        System.out.println("╠═════════════════════════════════════════════════════════════╣");

        // Listagem de saldos baseada no Ledger auditado
        String labelCarteira = " CARTEIRAS ATIVAS (Tokens):";
        System.out.println("║ " + CIANO + String.format("%-60s", labelCarteira) + AMARELO + "║");

        Set<String> usuarios = new HashSet<>();
        for(Bloco b : blockchain.getChain()) {
            Transacao t = b.transacao;
            if(t != null) {
                if(t.remetente.startsWith("COMP")) usuarios.add(t.remetente);
                if(t.destino.startsWith("COMP")) usuarios.add(t.destino);
            }
        }

        if(usuarios.isEmpty()) {
            String msgVazia = "   (Aguardando primeira transação...)";
            System.out.println("║" + RESET + String.format("%-61s", msgVazia) + AMARELO + "║");
        } else {
            for(String u : usuarios) {
                String linhaSaldo = String.format("   ID: %-15s | Saldo: %8.1f tokens", u, blockchain.getSaldo(u));
                System.out.println("║" + RESET + String.format("%-61s", linhaSaldo) + AMARELO + "║");
            }
        }

        // Tabela de monitoramento de status dos drones
        System.out.println("╟──────────────────────┬──────────────────────────────────────╢");
        System.out.println("║       DRONE ID       │             MISSÃO ATUAL             ║");
        System.out.println("╟──────────────────────┼──────────────────────────────────────╢");

        if (droneOcupadoPor.isEmpty()) {
            System.out.println(AMARELO + "║" + RESET + "          -           " + AMARELO + "│" + RESET + "        Nenhum drone em missão        " + AMARELO + "║");
        } else {
            List<Integer> idsDrones = new ArrayList<>(droneOcupadoPor.keySet());
            Collections.sort(idsDrones);
            for (Integer id : idsDrones) {
                String mId = droneOcupadoPor.get(id);
                String mIdExibicao = (mId.length() > 34) ? mId.substring(0, 31) + "..." : mId;

                System.out.print(AMARELO + "║" + RESET + String.format("       Drone %-9d", id));
                System.out.print(AMARELO + "│" + RESET + String.format("  %-36s", mIdExibicao));
                System.out.println(AMARELO + "║");
            }
        }

        System.out.println("╠══════════════════════╧══════════════════════════════════════╣");
        String rodape = "  Log: log_consistencia.txt | Auditoria: " + hora;
        System.out.println("║" + RESET + String.format("%-61s", rodape) + AMARELO + "║");
        System.out.println("╚═════════════════════════════════════════════════════════════╝" + RESET);
    }

    public static void main(String[] args) { new Validador(6002); }
}