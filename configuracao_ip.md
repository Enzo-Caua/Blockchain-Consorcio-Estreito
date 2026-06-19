# 🌐 Guia de Configuração para Ambiente Distribuído

Para implantar o sistema em uma rede com múltiplas máquinas, você deve substituir as referências ao endereço local (`127.0.0.1`) pelos IPs específicos de cada nó.

---

## 📍 Pontos de Alteração de IP

Abaixo estão os locais exatos no código fonte (baseado na versão local) que devem ser editados:

### 1. Orquestração de Rede (`Makefile.txt`)
Define como os componentes se localizam no momento da inicialização.
*   **Linha 24:** Variável `BROKERS_LIST`. Substitua `127.0.0.1` pelo IP da Máquina de Brokers.
*   **Linha 25:** Variável `DRONES_LIST`. Substitua `127.0.0.1` pelo IP da Máquina de Drones.
*   **Linhas 46 a 49:** Nas regras `run-brokers`, altere o argumento de vizinhos (ex: `127.0.0.1:5002`) para o IP real da Máquina de Brokers.

### 2. Máquina de Brokers (`Broker.java`)
*   **Linha 81:** No método `iniciar()`, altere o IP do Socket de Heartbeat para o IP da Máquina de Monitores.
*   **Linha 207:** No método `enviarParaTodosTransacao()`, altere o IP `127.0.0.1:6002` para o IP da Máquina de Monitores.
*   **Linhas 268 e 269:** No método `atualizarStatusDrone()`, altere as strings de conexão `127.0.0.1:6000` e `127.0.0.1:6002` para o IP da Máquina de Monitores.

### 3. Máquina de Drones (`Drone.java`)
*   **Linha 23:** No batimento cardíaco periódico, altere `127.0.0.1:7000` para o IP da Máquina de Monitores.

### 4. Interface do Usuário (`Usuario.java`)
*   **Linha 53:** No batimento cardíaco, altere `127.0.0.1:7000` para o IP da Máquina de Monitores.
*   **Linha 113:** Ao criar o Socket para enviar o alerta, altere `127.0.0.1` para o IP da Máquina de Brokers.
*   **Linha 169:** No método `consultarSaldoRemoto()`, altere `127.0.0.1` para o IP da Máquina de Brokers.

### 5. Sensores de Campo (`Sensor.java`)
*   **Linha 14:** Altere o valor padrão de `brokerHost` de `127.0.0.1` para o IP da Máquina de Brokers.
*   **Linha 19:** No batimento cardíaco, altere `127.0.0.1:7000` para o IP da Máquina de Monitores.

### 6. Testes de Carga (`TesteEstresse.java`)
*   **Linha 12:** Altere a variável `brokerHost` de `127.0.0.1` para o IP da Máquina de Brokers.

---

## 🛠️ Comandos do Makefile

O Makefile automatiza a compilação e a execução de cada componente. Use os comandos abaixo conforme a função da máquina na rede:

### Compilação e Limpeza
| Comando | Descrição |
| :--- | :--- |
| `make all` | Compila todos os arquivos `.java` e os coloca na pasta `bin/`. |
| `make clean` | Remove a pasta `bin/` e apaga os arquivos de Ledger (`.txt`) e logs. |

### Execução de Infraestrutura
| Comando | Descrição |
| :--- | :--- |
| `make run` | Lança toda a infraestrutura base (Monitor, Dashboard, Fila, Auditor, Brokers e Drones). |
| `make run-brokers` | Inicia as 4 instâncias de Brokers de Setor (Blockchain Nodes). |
| `make run-drones` | Inicia a frota de 8 drones atuadores. |
| `make run-usuarios` | Inicia uma instância interativa da Companhia Marítima (Usuário). |

### Execução de Monitoramento (Máquina de Monitores)
| Comando | Descrição |
| :--- | :--- |
| `make run-monitor` | Abre o monitor visual de status dos drones. |
| `make run-dashboard` | Abre o painel de saúde (Heartbeats) de todos os componentes. |
| `make run-monitor-fila` | Abre o monitor da fila global de missões com aging. |
| `make run-auditor` | Abre o Validador de consistência e integridade da Blockchain. |

### Testes
| Comando | Descrição |
| :--- | :--- |
| `make run-test` | Executa o teste de estresse (envio massivo de alertas simultâneos). |

---

**Nota:** Ao rodar em ambiente distribuído, certifique-se de que as portas `5001-5004`, `6000-6002`, `7000` e `7001-7008` estão liberadas no Firewall das máquinas envolvidas.
