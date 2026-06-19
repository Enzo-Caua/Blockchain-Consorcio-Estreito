import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Interface de Visualização em tempo real da Frota de Drones.
 * Consolida broadcasts recebidos da rede para exibir o status ocupacional,
 * missões atuais e setores de atuação de cada drone.
 */
public class Monitor {
    /**
     * Representação interna do estado de um drone para a interface visual.
     */
    private static class DroneInfo {
        int id;
        String status = "LIVRE";
        String cor = "\u001B[32m";
        String setor = "-";
        int prioridade = 0;
        String missaoId = "-";
    }

    private final Map<Integer, DroneInfo> frota = new ConcurrentHashMap<>();
    private final String AMARELO = "\u001B[33m";
    private final String VERMELHO = "\u001B[31m";
    private final String VERDE = "\u001B[32m";
    private final String CIANO = "\u001B[36m";
    private final String RESET = "\u001B[0m";

    public Monitor(int porta) {
        // Inicializa a representação da frota com os 8 drones configurados no sistema
        for (int i = 1; i <= 8; i++) {
            DroneInfo d = new DroneInfo();
            d.id = i;
            frota.put(i, d);
        }
        iniciarServidor(porta);
    }

    private void iniciarServidor(int porta) {
        try (ServerSocket server = new ServerSocket(porta)) {
            renderizar();
            while (true) {
                Socket s = server.accept();
                new Thread(() -> {
                    try (ObjectInputStream in = new ObjectInputStream(s.getInputStream())) {
                        Mensagem msg = (Mensagem) in.readObject();
                        atualizarDados(msg);
                        renderizar();
                    } catch (Exception e) { }
                }).start();
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    /**
     * Atualiza o estado visual do drone baseado na semântica da mensagem recebida.
     */
    private void atualizarDados(Mensagem msg) {
        DroneInfo d = frota.get(msg.getIdDrone());
        if (d != null) {
            if (msg.getTipo() == Mensagem.DRONE_BUSY) {
                d.status = "OCUPADO";
                d.cor = VERMELHO;
                d.setor = "B" + msg.getIdRemetente();
                d.prioridade = msg.getPrioridade();
                d.missaoId = msg.getConteudo();
            } else if (msg.getTipo() == Mensagem.DRONE_RELEASED) {
                d.status = "LIVRE";
                d.cor = VERDE;
                d.setor = "-";
                d.prioridade = 0;
                d.missaoId = "-";
            }
        }
    }

    /**
     * Renderiza o painel ASCII utilizando sequências de escape ANSI para formatação.
     * Limpa a tela e redesenha a tabela de status a cada atualização.
     */
    private synchronized void renderizar() {
        System.out.print("\033[H\033[2J\033[3J");
        System.out.flush();

        System.out.println(AMARELO + "╔═════════════════════════════════════════════════════════════╗");
        System.out.println("║                MONITORAMENTO GLOBAL DA FROTA                ║");
        System.out.println("╠═══╤═════════╤══════════════════════╤══════════╤═════════════╣");
        System.out.println("║ ID│ STATUS  │      ID MISSÃO       │  SETOR   │ PRIORIDADE  ║");
        System.out.println("╟───┼─────────┼──────────────────────┼──────────┼─────────────╢");

        for (int i = 1; i <= 8; i++) {
            DroneInfo d = frota.get(i);

            String corPrio;
            if (d.status.equals("LIVRE")) {
                corPrio = RESET;
            } else {
                corPrio = d.prioridade >= 4 ? VERMELHO : (d.prioridade >= 2 ? CIANO : VERDE);
            }

            String colID   = String.format(" %-2d", d.id);
            String colST   = String.format(" %-8s", d.status);
            String colMiss = String.format(" %-20s ", d.missaoId);
            String colSet  = String.format(" %-8s ", d.setor);
            String colPrioStr = String.format(" Prio: %-6d", d.prioridade);

            System.out.print(AMARELO + "║" + RESET + colID +
                    AMARELO + "│" + d.cor + colST + RESET +
                    AMARELO + "│" + RESET + colMiss +
                    AMARELO + "│" + RESET + colSet +
                    AMARELO + "│" + corPrio + colPrioStr + RESET +
                    AMARELO + "║\n");
        }

        System.out.println(AMARELO + "╠═══╧═════════╧══════════════════════╧══════════╧═════════════╣");
        String hora = new java.text.SimpleDateFormat("HH:mm:ss").format(new Date());
        System.out.println("║  Última atualização: " + hora + "                               ║");
        System.out.println("╚═════════════════════════════════════════════════════════════╝" + RESET);
    }

    public static void main(String[] args) { new Monitor(6000); }
}