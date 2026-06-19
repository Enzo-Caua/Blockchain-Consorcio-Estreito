# Configurações de Compilação e Detecção de Sistema Operacional
ifeq ($(OS),Windows_NT)
	JAVAC = "$(USERPROFILE)\.jdks\openjdk-26.0.1\bin\javac.exe"
	JAVA  = "$(USERPROFILE)\.jdks\openjdk-26.0.1\bin\java.exe"
    BIN = bin
    MKDIR = if not exist $(BIN) mkdir $(BIN)
    RM = if exist $(BIN) rmdir /s /q $(BIN)
    OPEN_TERM = cmd /c start "" cmd /k
    CMD_END =
    SLEEP = timeout /t 3 > nul
else
    JAVA_BIN = /home/tec502/.jdks/openjdk-26.0.1/bin
    JAVAC    = $(JAVA_BIN)/javac
    JAVA     = $(JAVA_BIN)/java
    BIN = bin
    MKDIR = mkdir -p $(BIN)
    RM = rm -rf $(BIN)
    OPEN_TERM = gnome-terminal -- bash -c
    CMD_END = ; exec bash
    SLEEP = sleep 3
endif

# Definições de Rede para Brokers e Drones
BROKERS_LIST = 127.0.0.1:5001,127.0.0.1:5002,127.0.0.1:5003,127.0.0.1:5004
DRONES_LIST = 127.0.0.1:7001,127.0.0.1:7002,127.0.0.1:7003,127.0.0.1:7004,127.0.0.1:7005,127.0.0.1:7006,127.0.0.1:7007,127.0.0.1:7008

SOURCES = $(wildcard *.java)
CLASSES = $(SOURCES:%.java=$(BIN)/%.class)

all: $(CLASSES)

$(BIN)/%.class: %.java
	$(MKDIR)
	$(JAVAC) -d $(BIN) $<

# --- INTERFACES DE VISUALIZAÇÃO E AUDITORIA ---

# Inicia o monitor de estado da frota
run-monitor: all
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Monitor $(CMD_END)"

# Inicia o dashboard de monitoramento de vida dos componentes
run-dashboard: all
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Dashboard $(CMD_END)"

# Inicia o monitor da fila de missões pendentes
run-monitor-fila: all
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) MonitorFila $(CMD_END)"

# Inicia o validador de integridade da blockchain e drones
run-auditor: all
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Validador $(CMD_END)"

# --- INFRAESTRUTURA DE REDE ---

# Lança os 4 brokers orquestradores
run-brokers: all
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Broker 1 5001 127.0.0.1:5002,127.0.0.1:5003,127.0.0.1:5004 $(DRONES_LIST) $(CMD_END)"
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Broker 2 5002 127.0.0.1:5001,127.0.0.1:5003,127.0.0.1:5004 $(DRONES_LIST) $(CMD_END)"
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Broker 3 5003 127.0.0.1:5001,127.0.0.1:5002,127.0.0.1:5004 $(DRONES_LIST) $(CMD_END)"
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Broker 4 5004 127.0.0.1:5001,127.0.0.1:5002,127.0.0.1:5003 $(DRONES_LIST) $(CMD_END)"

# Lança a frota de drones atuadores
run-drones: all
	$(foreach i, 1 2 3 4 5 6 7 8, $(OPEN_TERM) "$(JAVA) -cp $(BIN) Drone $(i) 700$(i) $(BROKERS_LIST) $(CMD_END)" &)

# --- SIMULAÇÃO DE USUÁRIOS ---

run-usuarios: all
	$(OPEN_TERM) "$(JAVA) -cp $(BIN) Usuario $(CMD_END)"

# --- COMANDO PRINCIPAL ---

# Executa toda a infraestrutura base do sistema
run: all
	@echo "Lançando Interfaces de Visualização e Auditoria de Blockchain..."
	@make run-monitor
	@make run-dashboard
	@make run-monitor-fila
	@make run-auditor
	@echo "Lançando Rede de Brokers (Blockchain Nodes)..."
	@make run-brokers
	@echo "Aguardando inicialização da rede..."
	@$(SLEEP)
	@echo "Lançando Frota de Drones..."
	@make run-drones
	@echo "Infraestrutura pronta. Para simular companhias, execute: make run-usuarios"

clean:
	$(RM)