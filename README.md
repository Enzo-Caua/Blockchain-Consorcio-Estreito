# Segurança e Coordenação Marítima com Ledger de Guerra (Blockchain)

Esta infraestrutura consiste na evolução do projeto de coordenação de drones para o Estreito de Ormuz, agora integrando uma camada de **segurança militar e auditabilidade financeira**. O sistema utiliza um **Ledger Distribuído (Blockchain)** para registrar laudos de missões e gerenciar pagamentos de escoltas, garantindo o não-repúdio através de **assinaturas digitais RSA**.

> Este projeto é uma evolução direta do sistema de coordenação descentralizada. A versão anterior focada apenas em concorrência pode ser encontrada em: [Sistema-Drones-Distribuido](https://github.com/Enzo-Caua/Sistema-Drones-Distribuido)

## 📌 Sumário
* [Softwares Utilizados](#-softwares-utilizados)
* [Novas Funcionalidades](#-novas-funcionalidades)
* [Arquitetura do Sistema](#-arquitetura-do-sistema)
* [Algoritmos Implementados](#-algoritmos-implementados)
* [Instalação e Execução](#-instalação-e-execução)
* [Auditoria e Blockchain](#-auditoria-e-blockchain)
* [Autores](#-autores)

---

## 💻 Softwares Utilizados

*   **Java JDK 21/26** – Base para a lógica distribuída e Sockets.
*   **Java Criptography Architecture (JCA)** – Implementação de algoritmos RSA e SHA-256.
*   **GNU Make** – Automação do build e orquestração de processos.
*   **Java Sockets API** – Comunicação TCP entre Brokers, Drones, Sensores e Usuários.

---

## 🛡️ Novas Funcionalidades

*   **Blockchain Distribuída:** Registro imutável de transações e laudos militares encadeados via Hashes SHA-256.
*   **Economia de Tokens:** Gerenciamento de saldo para companhias marítimas. Cada escolta possui um custo computado de **1.0 token**.
*   **Identidade Digital (RSA):** Autenticação de ordens de serviço através de pares de chaves pública/privada de 2048 bits.
*   **Resiliência Anti-Fork:** Mecanismo de sincronização que utiliza a regra da "corrente mais longa" para manter a consistência do Ledger.

---

## 🏗 Arquitetura do Sistema

O sistema é composto por quatro camadas principais:

1.  **Companhias de Navegação (Usuários):** Solicitam escoltas assinadas e monitoram seu saldo em tokens.
2.  **Rede de Brokers (Blockchain Nodes):** Validadores que executam o consenso e mantêm o Ledger.
3.  **Frota de Drones (Atuadores):** Realizam a escolta física e reportam evidências para geração de laudos.
4.  **Sensores de Setor:** Detectam incidentes de forma automática.

---

## 🛠 Algoritmos Implementados

*   **Ricart-Agrawala Modificado:** Garante a exclusão mútua distribuída para a gravação de blocos na Blockchain.
*   **Relógios Lógicos de Lamport:** Ordenação causal de transações para evitar inconsistências temporais.
*   **Fila com Aging (Envelhecimento):** Priorização dinâmica de missões para evitar a preleção infinita.
*   **Validação de Consenso:** Verificação de assinaturas digitais e saldo antes da entrada na seção crítica.

---

## 🚀 Instalação e Execução

O build do projeto é automatizado via **Makefile**.

> [!IMPORTANT]
> O código disponível neste repositório está configurado por padrão para execução em **IP Local (127.0.0.1)**. 
> Caso deseje executar em múltiplas máquinas físicas, siga as instruções de mapeamento no arquivo **[configuracao_ip.md](configuracao_ip.md)**.

### Comandos Principais:

```bash
# Compilar todo o projeto
make all

# Iniciar a infraestrutura base (Brokers, Drones e Monitores)
make run

# Iniciar a interface de uma Companhia de Navegação (Interativo)
make run-usuarios

# Limpar arquivos de compilação e ledgers antigos
make clean
```

---

## 📺 Auditoria e Blockchain

As interfaces em terminal ASCII permitem o monitoramento em tempo real:

*   **Dashboard de Saúde:** Monitora a conectividade de cada nó da rede.
*   **Validador/Auditor:** Exibe o saldo atualizado das carteiras digitais e valida a integridade dos hashes da Blockchain.
*   **Monitor de Fila:** Exibe a urgência das missões e o impacto do *aging* na prioridade.

---

## 👥 Autores

*   **Enzo Cauã da S. Barbosa**

Tutoria: **Prof. Dr. José Amancio Macedo Santos**  
Disciplina: **TEC502 - Sistemas Distribuídos (UEFS)**
