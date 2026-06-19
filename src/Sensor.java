import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Random;

/**
 * Entidade Geradora de Alertas (Sensor).
 * Responsável por detectar ocorrências simuladas e reportá-las ao Broker do setor,
 * garantindo a persistência do envio até a confirmação do recebimento.
 */
public class Sensor {
    public static void main(String[] args) throws Exception {
        int brokerPort = Integer.parseInt(args[0]);
        int idSensor = Integer.parseInt(args[1]);
        String brokerHost = (args.length > 2) ? args[2] : "127.0.0.1";

        // Thread secundária para envio periódico de batimento cardíaco ao Dashboard
        new Thread(() -> {
            while (true) {
                try (Socket s = new Socket("127.0.0.1", 7000);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {
                    out.writeObject(new Mensagem(Mensagem.HEARTBEAT, 0, idSensor, "Sensor " + idSensor, brokerPort, 0));
                    out.flush();
                } catch (Exception e) { }
                try { Thread.sleep(2000); } catch (InterruptedException e) { }
            }
        }).start();

        Random r = new Random();
        System.out.println(String.format("[SENSOR %d] Iniciado. Conectando em %s:%d", idSensor, brokerHost, brokerPort));

        while (true) {
            // Gera intervalos aleatórios entre detecções de ocorrências
            Thread.sleep(10000 + r.nextInt(1000));
            int urgencia = 1 + r.nextInt(5);
            boolean enviado = false;

            /**
             * Mecanismo de Tolerância a Falhas:
             * Tenta realizar o envio do alerta repetidamente até que a conexão seja
             * estabelecida com sucesso, tratando indisponibilidades temporárias do Broker.
             */
            while (!enviado) {
                try (Socket s = new Socket(brokerHost, brokerPort);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {

                    out.writeObject(new Mensagem(Mensagem.SENSOR_ALERTA, 0, idSensor, "ALERTA", urgencia, 0));
                    out.flush();
                    System.out.println("[SENSOR " + idSensor + "] Alerta enviado.");
                    enviado = true;
                } catch (Exception e) {
                    System.err.println("[ERRO] Broker offline. Tentando novamente em 5s...");
                    Thread.sleep(5000);
                }
            }
        }
    }
}