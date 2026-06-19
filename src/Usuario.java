import java.io.*;
import java.net.*;
import java.util.Scanner;
import java.security.KeyPair;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Interface interativa para as Companhias de Navegação.
 * Permite realizar solicitações assinadas digitalmente, consultar saldo
 * e monitorar a aceitação de missões.
 */
public class Usuario {
    private static final String AMARELO = "\u001B[33m";
    private static final String VERDE   = "\u001B[32m";
    private static final String VERMELHO = "\u001B[31m";
    private static final String CIANO   = "\u001B[36m";
    private static final String RESET   = "\u001B[0m";

    private static volatile double saldoLocal = 0.0;

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        limparTela();
        System.out.println(AMARELO + "╔═════════════════════════════════════════════════════════════╗");
        System.out.println("║                CADASTRO DE COMPANHIA MARÍTIMA               ║");
        System.out.println("╠═════════════════════════════════════════════════════════════╣");
        System.out.println("║ Selecione seu perfil de acesso:                             ║");
        System.out.println("║ 1. Companhia Alfa   (Broker 5001)                           ║");
        System.out.println("║ 2. Companhia Beta   (Broker 5002)                           ║");
        System.out.println("║ 3. Companhia Gamma  (Broker 5003)                           ║");
        System.out.println("║ 4. Companhia Delta  (Broker 5004)                           ║");
        System.out.println("╚═════════════════════════════════════════════════════════════╝" + RESET);
        System.out.print("Opção (1-4): ");

        int escolha = scanner.nextInt();
        if (escolha < 1 || escolha > 4) {
            System.out.println(VERMELHO + "Perfil inválido. Encerrando." + RESET);
            return;
        }

        int idUsuario = escolha;
        int portaBroker = 5000 + escolha;
        String friendlyName = "COMP_" + idUsuario;

        System.out.println(CIANO + "\n[SISTEMA] Gerando chaves RSA e consultando Ledger..." + RESET);
        KeyPair chaves = CriptoUtils.gerarChaves();
        String minhaPublica = CriptoUtils.publicKeyToString(chaves.getPublic());

        // Consulta inicial de saldo para sincronizar com o estado atual da rede
        saldoLocal = consultarSaldoRemoto(portaBroker, friendlyName);

        // Thread para envio de pulso de vida (Heartbeat) ao Dashboard de saúde
        Thread tHeartbeat = new Thread(() -> {
            while (true) {
                try (Socket s = new Socket("127.0.0.1", 7000);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {
                    out.writeObject(new Mensagem(Mensagem.HEARTBEAT, 0, idUsuario, "Companhia " + idUsuario, portaBroker, 0));
                    out.flush();
                } catch (Exception e) { }
                try { Thread.sleep(2000); } catch (InterruptedException e) { }
            }
        });
        tHeartbeat.setDaemon(true);
        tHeartbeat.start();

        while (true) {
            limparTela();
            String hora = new SimpleDateFormat("HH:mm:ss").format(new Date());

            System.out.println(AMARELO + "╔═════════════════════════════════════════════════════════════╗");
            String infoSuperior = String.format(" PERFIL: %-10s | STATUS: CONECTADO (Porta %d)", friendlyName, portaBroker);
            System.out.println("║" + RESET + String.format("%-61s", infoSuperior) + AMARELO + "║");
            System.out.println("╠═════════════════════════════════════════════════════════════╣");

            String infoSaldo = String.format(" MEU SALDO ATUAL: %.2f tokens (Consórcio)", saldoLocal);
            System.out.println("║" + VERDE + String.format("%-61s", infoSaldo) + AMARELO + "║");
            System.out.println("╠═════════════════════════════════════════════════════════════╣");

            String chaveExibicao = " ID PÚBLICO: " + minhaPublica.substring(0, 44) + "...";
            System.out.println("║" + RESET + String.format("%-61s", chaveExibicao) + AMARELO + "║");
            System.out.println("╟─────────────────────────────────────────────────────────────╢");
            System.out.println("║" + RESET + String.format("%-61s", "  1. SOLICITAR ESCOLTA DE DRONE (Custo: 1.0 token)") + AMARELO + "║");
            System.out.println("║" + RESET + String.format("%-61s", "  2. ATUALIZAR SALDO (Sincronizar com Ledger)") + AMARELO + "║");
            System.out.println("║" + RESET + String.format("%-61s", "  3. ENCERRAR CONEXÃO") + AMARELO + "║");
            System.out.println("╠═════════════════════════════════════════════════════════════╣");
            String infoRodape = " Ultima atividade: " + hora;
            System.out.println("║" + RESET + String.format("%-61s", infoRodape) + AMARELO + "║");
            System.out.println("╚═════════════════════════════════════════════════════════════╝" + RESET);
            System.out.print("Comando > ");

            int opcao = scanner.nextInt();

            if (opcao == 1) {
                System.out.print(CIANO + "Nível de Urgência (1-5): " + RESET);
                int urgencia = scanner.nextInt();

                // Montagem e assinatura digital dos dados da solicitação
                long ts = System.currentTimeMillis();
                String dadosParaAssinar = friendlyName + "#" + minhaPublica + "#" + urgencia + "#" + ts;
                String assinatura = CriptoUtils.assinar(dadosParaAssinar, chaves.getPrivate());

                try (Socket s = new Socket("127.0.0.1", portaBroker);
                     ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {

                    // Envio da solicitação com os dados e a respectiva assinatura
                    Mensagem msg = new Mensagem(Mensagem.SENSOR_ALERTA, 0, idUsuario, dadosParaAssinar, urgencia, 0);
                    msg.setObjetoExtra(assinatura);
                    out.writeObject(msg);
                    out.flush();

                    ObjectInputStream in = new ObjectInputStream(s.getInputStream());
                    Mensagem resposta = (Mensagem) in.readObject();

                    if (resposta.getTipo() == Mensagem.REJECTED_BALANCE) {
                        System.out.println("\n" + VERMELHO + " [X] REJEITADO: " + resposta.getConteudo() + RESET);
                        Thread.sleep(2000);
                    }
                    else if (resposta.getTipo() == Mensagem.ACK) {
                        System.out.println("\n" + VERDE + " [V] SUCESSO: " + resposta.getConteudo() + RESET);
                        System.out.println(CIANO + " [SISTEMA] Aguardando confirmação do Ledger..." + RESET);

                        // Breve pausa para aguardar o consenso distribuído e registro na blockchain
                        Thread.sleep(2000);

                        // Reconsulta o saldo para confirmar o débito
                        saldoLocal = consultarSaldoRemoto(portaBroker, friendlyName);

                        System.out.println(VERDE + " [OK] Saldo atualizado com sucesso!" + RESET);
                        Thread.sleep(1000);
                    }

                } catch (Exception e) {
                    System.err.println(VERMELHO + "[ERRO] Falha ao contatar Broker." + RESET);
                    Thread.sleep(2000);
                }
            } else if (opcao == 2) {
                System.out.println(CIANO + "Sincronizando com a Blockchain..." + RESET);
                saldoLocal = consultarSaldoRemoto(portaBroker, friendlyName);
                Thread.sleep(800);
            } else if (opcao == 3) {
                System.out.println("Encerrando...");
                System.exit(0);
                break;
            }
        }
    }

    /**
     * Realiza uma chamada de rede para obter o saldo atualizado a partir do Broker.
     */
    private static double consultarSaldoRemoto(int porta, String id) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", porta), 1500);
            s.setSoTimeout(1500);

            ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
            out.writeObject(new Mensagem(Mensagem.GET_BALANCE, 0, 0, id, 0, 0));
            out.flush();

            ObjectInputStream in = new ObjectInputStream(s.getInputStream());
            Mensagem resposta = (Mensagem) in.readObject();

            if (resposta.getTipo() == Mensagem.BALANCE_RESPONSE) {
                return Double.parseDouble(resposta.getConteudo());
            }
        } catch (Exception e) {
            // Em caso de falha de conexão, retorna o último saldo local conhecido
        }
        return saldoLocal > 0 ? saldoLocal : 5.0;
    }

    private static void limparTela() {
        System.out.print("\033[H\033[2J\033[3J");
        System.out.flush();
    }
}