# SistemaFinal — Simulador de Sistema Operacional em Java

Simulador de um sistema operacional completo implementado em Java em um único arquivo ([`SistemaFinal.java`](./SistemaFinal.java)), modelando hardware virtual, gerenciamento de memória com paginação, gerenciamento de processos, interrupções, chamadas de sistema e dispositivos de E/S concorrentes.

## Arquitetura e Componentes Principais

- **Hardware (`HW`, `Memory`, `Word`, `CPU`)**:
  - Memória principal endereçável por palavras (`Word`) com suporte a opcodes aritméticos, de controle de fluxo, acesso à memória, `SYSCALL` e `STOP`.
  - `CPU` executando em thread própria (`Runnable`) com suporte a interrupções (`Interrupts`) e cronômetro.
- **Gerenciamento de Memória (`GerenteMemoria`, `EntradaPagina`, `OcupacaoFrame`, `Disco`)**:
  - Paginação com tabela de páginas por processo, controle de ocupação de frames e tratamento de *page fault* (`intPageFault`) com disco virtual (`Disco`).
- **Gerenciamento de Processos (`GerenteProcessos`, `PCB`, `EstadoProcesso`)**:
  - Controle de blocos de processo (`PCB`) e estados (`PRONTO`, `RODANDO`, `BLOQUEADO`, `FINALIZADO`).
- **Entrada e Saída (`DispositivoConsole`, `DispositivoIOVM`, `PedidoIO`, `PedidoDisco`)**:
  - Dispositivos de E/S assíncronos executados em threads separadas, comunicando-se via interrupções (`intIO_Console`, `intIO_VM`).
- **Sistema Operacional (`SO`, `InterruptHandling`, `SysCallHandling`, `Utilities`)**:
  - Núcleo responsável pelo tratamento de interrupções, chamadas de sistema e utilitários de carga/execução de programas (`Program`, `Programs`).

## Como Executar

### Pré-requisitos
- Java JDK (8 ou superior) instalado e configurado no `PATH`.

### Compilação e Execução

```bash
javac SistemaFinal.java
java SistemaFinal
```
