import java.io.ObjectOutputStream;
import java.net.Socket;

/**
 * Ferramenta de Teste de Carga e Concorrência de Rede.
 * Simula múltiplas ocorrências simultâneas em múltiplos brokers para avaliar
 * a robustez do algoritmo de consenso e a integridade da fila distribuída.
 */
public class TesteEstresse {
    public static void main(String[] args) throws InterruptedException {
        int numAlertas = 100; // Quantidade de solicitações enviadas em rajada
        String brokerHost = "127.0.0.1";
        int[] portasBrokers = {5001, 5002, 5003, 5004};

        for (int i = 0; i < numAlertas; i++) {
            int porta = portasBrokers[i % 4]; // Distribui as requisições entre os brokers disponíveis
            int finalI = i;

            /**
             * Cada alerta é despachado em sua própria Thread para garantir que as
             * requisições cheguem aos brokers de forma verdadeiramente paralela,
             * testando condições de corrida no sistema distribuído.
             */
            new Thread(() -> {
                try (Socket s = new Socket(brokerHost, porta);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {

                    out.writeObject(new Mensagem(Mensagem.SENSOR_ALERTA, 0, 999, "STRESS_"+finalI, (int)(Math.random()*5)+1, 0));
                    out.flush();
                } catch (Exception e) {
                    System.err.println("Erro no teste de carga: " + e.getMessage());
                }
            }).start();

            // Pequeno controle de fluxo para evitar exaustão local de portas efêmeras do SO
            if (i % 10 == 0) Thread.sleep(50);
        }
    }
}