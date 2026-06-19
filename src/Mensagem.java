import java.io.Serializable;

/**
 * Objeto de transferência de dados (DTO) para comunicação entre todos os nós.
 * Centraliza os tipos de eventos do protocolo e transporta o estado necessário
 * para sincronização e execução de algoritmos de consenso distribuído.
 */
public class Mensagem implements Serializable {
    private static final long serialVersionUID = 1L;

    // Definições de tipos de mensagens utilizadas na rede
    public static final int REQUEST = 1;
    public static final int REPLY = 2;
    public static final int DRONE_BUSY = 3;
    public static final int DRONE_RELEASED = 4;
    public static final int SYNC_STATE = 5;
    public static final int SENSOR_ALERTA = 6;
    public static final int DRONE_CMD = 7;
    public static final int DRONE_STATUS = 8;
    public static final int DRONE_FAILED = 9;
    public static final int HEARTBEAT = 10;
    public static final int QUEUE_ADD = 11;
    public static final int QUEUE_REMOVE = 12;
    public static final int ACK = 13;
    public static final int SYNC_QUEUE_REQUEST = 14;
    public static final int SYNC_QUEUE_RESPONSE = 15;
    public static final int NEW_BLOCK = 16;
    public static final int GET_BLOCKCHAIN = 17;
    public static final int SYNC_BLOCKCHAIN = 18;
    public static final int GET_BALANCE = 19;
    public static final int BALANCE_RESPONSE = 20;
    public static final int REJECTED_BALANCE = 21;

    private int tipo;
    private int timestamp;
    private int idRemetente;
    private String conteudo;
    private int prioridade;
    private int idDrone;
    private String msgId;

    /**
     * Campo genérico para transporte de estruturas de dados complexas,
     * como Listas de Blocos ou Listas de Missões durante sincronizações.
     */
    private Object objetoExtra;

    public Mensagem(int tipo, int timestamp, int idRemetente, String conteudo, int prioridade, int idDrone) {
        this.tipo = tipo;
        this.timestamp = timestamp;
        this.idRemetente = idRemetente;
        this.conteudo = conteudo;
        this.prioridade = prioridade;
        this.idDrone = idDrone;

        // Gera um identificador único para rastreamento de mensagens e confirmação por ACK
        this.msgId = idRemetente + "_" + System.nanoTime();
    }

    public int getTipo() { return tipo; }
    public int getTimestamp() { return timestamp; }
    public int getIdRemetente() { return idRemetente; }
    public int getPrioridade() { return prioridade; }
    public int getIdDrone() { return idDrone; }
    public String getConteudo() { return conteudo; }
    public String getMsgId() { return msgId; }
    public Object getObjetoExtra() { return objetoExtra; }
    public void setObjetoExtra(Object objetoExtra) { this.objetoExtra = objetoExtra; }
}