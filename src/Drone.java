import java.io.*;
import java.net.*;
import java.util.*;

/**
 * Atuador físico simulado.
 * Recebe ordens de serviço dos brokers e simula a execução de missões,
 * notificando a rede sobre falhas ou conclusão de tarefas.
 */
public class Drone {
    private final int id;
    private final int porta;
    private final List<String> enderecosBrokers;
    private boolean ocupado = false;
    private final Random random = new Random();

    public Drone(int id, int porta, List<String> brokers) {
        this.id = id;
        this.porta = porta;
        this.enderecosBrokers = brokers;
    }

    public void iniciar() {
        // Notifica periodicamente o dashboard que o drone está online
        new Thread(() -> {
            while (true) {
                try (Socket s = new Socket("127.0.0.1", 7000);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {
                    out.writeObject(new Mensagem(Mensagem.HEARTBEAT, 0, this.id, "Drone " + this.id, this.porta, 0));
                    out.flush();
                } catch (Exception e) { }
                try { Thread.sleep(2000); } catch (InterruptedException e) { }
            }
        }).start();

        try (ServerSocket server = new ServerSocket(porta)) {
            System.out.println(String.format("\u001B[35m[DRONE %d] Inicializado na porta %d. Aguardando comandos...\u001B[0m", id, porta));

            while (true) {
                Socket socket = server.accept();
                new Thread(() -> processarComando(socket)).start();
            }
        } catch (IOException e) {
            System.err.println("[ERRO] Falha crítica no servidor do Drone: " + e.getMessage());
        }
    }

    private void processarComando(Socket socket) {
        try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            Mensagem msg = (Mensagem) in.readObject();
            if (msg.getTipo() == Mensagem.DRONE_CMD) {
                if (ocupado) return;
                executarMissao(msg.getPrioridade(), msg.getIdRemetente(), msg.getConteudo());
            }
        } catch (Exception e) { }
    }

    /**
     * Simula o tempo de execução da missão e a possibilidade de falhas catastróficas.
     */
    private void executarMissao(int urgencia, int idBroker, String idMissao) {
        this.ocupado = true;
        notificarBrokers(Mensagem.DRONE_BUSY, urgencia, idBroker, idMissao);

        try {
            Thread.sleep(2000 + random.nextInt(1000));

            // Simulação de falha aleatória para teste de resiliência
            if (random.nextDouble() < 0.01) {
                notificarBrokers(Mensagem.DRONE_FAILED, urgencia, idBroker, idMissao);
            } else {
                notificarBrokers(Mensagem.DRONE_RELEASED, 0, 0, "-");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            this.ocupado = false;
        }
    }

    /**
     * Informa o novo estado do drone para todos os brokers da rede.
     */
    private void notificarBrokers(int tipo, int urgencia, int idBrokerOrigem, String conteudo) {
        Mensagem status = new Mensagem(tipo, 0, idBrokerOrigem, conteudo, urgencia, this.id);

        for (String endereco : enderecosBrokers) {
            try {
                String[] partes = endereco.split(":");
                Socket s = new Socket();
                s.connect(new InetSocketAddress(partes[0], Integer.parseInt(partes[1])), 200);
                ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
                out.writeObject(status);
                out.flush(); out.close(); s.close();
            } catch (Exception e) { }
        }
    }

    public static void main(String[] args) {
        if (args.length < 3) return;
        int id = Integer.parseInt(args[0]);
        int porta = Integer.parseInt(args[1]);
        List<String> brokers = Arrays.asList(args[2].split(","));
        new Drone(id, porta, brokers).iniciar();
    }
}