import java.io.*;
import java.net.*;
import java.util.*;

/**
 * Tratador de requisições de rede para o Broker.
 * Implementa a lógica de decisão do protocolo Ricart-Agrawala e
 * o processamento de transações de blockchain.
 */
public class GerenciadorMsg implements Runnable {
    private Socket socket;
    private Broker broker;

    public GerenciadorMsg(Socket s, Broker b) { this.socket = s; this.broker = b; }

    @Override
    public void run() {
        try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            Mensagem msg = (Mensagem) in.readObject();

            // Sincronização de relógio lógico para garantir ordenação causal
            broker.atualizarRelogio(msg.getTimestamp());

            switch (msg.getTipo()) {
                case Mensagem.SENSOR_ALERTA:
                    try {
                        String dados = msg.getConteudo();
                        String assinatura = (String) msg.getObjetoExtra();
                        String[] partes = dados.split("#");

                        if (partes.length >= 2) {
                            String friendlyName = partes[0];
                            double saldoAtual = broker.getBlockchain().getSaldo(friendlyName);
                            ObjectOutputStream outStatus = new ObjectOutputStream(socket.getOutputStream());

                            // Verifica se há fundos antes de aceitar a solicitação
                            if (saldoAtual < 1.0) {
                                Mensagem erro = new Mensagem(Mensagem.REJECTED_BALANCE, 0, broker.getId(),
                                        "Saldo insuficiente (" + saldoAtual + " tokens)", 0, 0);
                                outStatus.writeObject(erro);
                                outStatus.flush();
                                return;
                            }

                            // Validação da assinatura RSA enviada pelo usuário
                            String chavePublica = partes[1];
                            if (CriptoUtils.verificar(dados, assinatura, chavePublica)) {
                                broker.registrarAlertaSensorP3(msg.getPrioridade(), friendlyName);

                                Mensagem ok = new Mensagem(Mensagem.ACK, 0, broker.getId(), "Solicitação aceita! Aguardando drone...", 0, 0);
                                outStatus.writeObject(ok);
                                outStatus.flush();
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("[ERRO] Falha ao processar alerta: " + e.getMessage());
                    }
                    break;
                case Mensagem.DRONE_BUSY:
                    broker.atualizarStatusDrone(msg.getIdDrone(), false, msg.getIdRemetente(), msg.getPrioridade(), msg.getConteudo());
                    break;
                case Mensagem.DRONE_RELEASED:
                    broker.atualizarStatusDrone(msg.getIdDrone(), true, 0, 0, "-");
                    break;
                case Mensagem.DRONE_FAILED:
                    broker.tratarFalhaDrone(msg.getIdDrone(), msg.getPrioridade());
                    break;
                case Mensagem.REPLY:
                    broker.incrementarVotos();
                    break;
                case Mensagem.REQUEST:
                    enviarACK(msg);
                    decidirResposta(msg);
                    break;
                case Mensagem.QUEUE_ADD:
                    enviarACK(msg);
                    broker.adicionarMissaoFila(msg.getConteudo(), msg.getPrioridade(), msg.getTimestamp());
                    break;
                case Mensagem.QUEUE_REMOVE:
                    enviarACK(msg);
                    broker.removerMissaoFila(msg.getConteudo());
                    break;
                case Mensagem.ACK:
                    broker.registrarACK(msg.getConteudo());
                    break;

                case Mensagem.NEW_BLOCK:
                    Transacao tRecebida = (Transacao) msg.getObjetoExtra();
                    if (tRecebida != null) {
                        // Tenta anexar o bloco recebido da rede ao ledger local
                        boolean sucesso = broker.getBlockchain().validarEAdicionarBloco(tRecebida);
                        if (sucesso) {
                            System.out.println("\u001B[34m[LEDGER] Bloco validado e encadeado: " + tRecebida.tipo + "\u001B[0m");
                        } else {
                            System.err.println("\u001B[31m[ALERTA] Bloco REJEITADO por inconsistência ou falta de saldo!\u001B[0m");
                        }
                    }
                    break;

                case Mensagem.GET_BLOCKCHAIN:
                    // Responde a pedidos de sincronização enviando o histórico completo
                    broker.enviarMensagemUnica(msg.getIdRemetente(), Mensagem.SYNC_BLOCKCHAIN, "FULL_HISTORY", 0);
                    break;

                case Mensagem.SYNC_BLOCKCHAIN:
                    List<Bloco> chainRecebida = (List<Bloco>) msg.getObjetoExtra();
                    if (chainRecebida != null) {
                        broker.sincronizarBlockchain(chainRecebida);
                    }
                    break;

                case Mensagem.SYNC_QUEUE_REQUEST:
                    broker.enviarMensagemEstado(msg.getIdRemetente(), broker.getFilaGlobal());
                    break;
                case Mensagem.SYNC_QUEUE_RESPONSE:
                    List<Missao> filaRecebida = (List<Missao>) msg.getObjetoExtra();
                    if (filaRecebida != null) {
                        for(Missao m : filaRecebida) {
                            broker.adicionarMissaoFila(m.idUnico, m.prioridadeBase, m.timestampLamport);
                        }
                    }
                    break;

                case Mensagem.GET_BALANCE:
                    try {
                        double saldoValidador = broker.getBlockchain().getSaldo(msg.getConteudo());
                        ObjectOutputStream outSync = new ObjectOutputStream(socket.getOutputStream());
                        Mensagem respostaSaldo = new Mensagem(20, 0, broker.getId(), String.valueOf(saldoValidador), 0, 0);
                        outSync.writeObject(respostaSaldo);
                        outSync.flush();
                    } catch (Exception e) {
                        System.err.println("[ERRO] Falha ao responder consulta de saldo: " + e.getMessage());
                    }
                    break;
            }
        } catch (Exception e) { }
    }

    /**
     * Aplica as regras de prioridade e timestamp de Lamport para decidir se concede
     * o voto de acesso à seção crítica imediatamente ou se coloca o pedido em espera.
     */
    private void decidirResposta(Mensagem msg) {
        boolean responderAgora = false;
        synchronized (broker) {
            if (broker.getEstadoAtual() == Broker.Estado.RELEASED) {
                responderAgora = true;
            } else if (broker.getEstadoAtual() == Broker.Estado.WANTED) {
                // Critérios de desempate: Maior Prioridade > Menor Timestamp > Menor ID
                if (msg.getPrioridade() > broker.getPrioridadePedido()) {
                    responderAgora = true;
                } else if (msg.getPrioridade() < broker.getPrioridadePedido()) {
                    responderAgora = false;
                } else {
                    if (msg.getTimestamp() < broker.getTimestampPedido()) responderAgora = true;
                    else if (msg.getTimestamp() > broker.getTimestampPedido()) responderAgora = false;
                    else responderAgora = (msg.getIdRemetente() < broker.getId());
                }

                if (!responderAgora) broker.adicionarNaFilaConsenso(msg);
            } else {
                broker.adicionarNaFilaConsenso(msg);
            }
        }
        if (responderAgora) broker.enviarMensagemUnica(msg.getIdRemetente(), Mensagem.REPLY, "OK", 0);
    }

    private void enviarACK(Mensagem m) {
        broker.enviarMensagemUnica(m.getIdRemetente(), Mensagem.ACK, m.getMsgId(), 0);
    }
}