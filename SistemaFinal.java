import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class SistemaFinal {

	public class Memory {
		public Word[] pos;

		public Memory(int size) {
			pos = new Word[size];
			for (int i = 0; i < pos.length; i++) {
				pos[i] = new Word(Opcode.___, -1, -1, -1);
			}
		}
	}

	public class Word {
		public Opcode opc;
		public int ra;
		public int rb;
		public int p;

		public Word(Opcode _opc, int _ra, int _rb, int _p) {
			opc = _opc;
			ra = _ra;
			rb = _rb;
			p = _p;
		}

		public Word(Word other) {
			this.opc = other.opc;
			this.ra = other.ra;
			this.rb = other.rb;
			this.p = other.p;
		}

		@Override
		public String toString() {
			return "[" + opc + ", " + ra + ", " + rb + ", " + p + "]";
		}
	}

	public enum Opcode {
		DATA, ___,
		JMP, JMPI, JMPIG, JMPIL, JMPIE,
		JMPIM, JMPIGM, JMPILM, JMPIEM,
		JMPIGK, JMPILK, JMPIEK, JMPIGT,
		ADDI, SUBI, ADD, SUB, MULT,
		LDI, LDD, STD, LDX, STX, MOVE,
		SYSCALL, STOP
	}

	public enum Interrupts {
		noInterrupt, intEnderecoInvalido, intInstrucaoInvalida, intOverflow,
		intCronometro, intIO_Console, intIO_VM, intPageFault
	}

	public enum EstadoProcesso {
		PRONTO, RODANDO, BLOQUEADO, FINALIZADO
	}

	public enum TipoIO {
		IN, OUT
	}

	public static class PedidoIO {
		public final int idPedido;
		public final int pid;
		public final TipoIO tipo;
		public final int addrFisico;
		public final int addrLogico;
		public final int valor;

		public PedidoIO(int idPedido, int pid, TipoIO tipo, int addrFisico, int addrLogico, int valor) {
			this.idPedido = idPedido;
			this.pid = pid;
			this.tipo = tipo;
			this.addrFisico = addrFisico;
			this.addrLogico = addrLogico;
			this.valor = valor;
		}

		@Override
		public String toString() {
			return "PedidoIO #" + idPedido + " [PID=" + pid + ", Tipo=" + tipo + ", EndFis=" + addrFisico + "]";
		}
	}

	public class Disco {
		public Word[][] blocos;
		public boolean[] blocosLivres;
		public int nroBlocos;
		public int tamPg;

		public Disco(int nroBlocos, int tamPg) {
			this.nroBlocos = nroBlocos;
			this.tamPg = tamPg;
			this.blocos = new Word[nroBlocos][tamPg];
			this.blocosLivres = new boolean[nroBlocos];
			Arrays.fill(blocosLivres, true);
			for (int i = 0; i < nroBlocos; i++) {
				for (int j = 0; j < tamPg; j++) {
					blocos[i][j] = new Word(Opcode.___, -1, -1, -1);
				}
			}
		}

		public synchronized int alocaBloco() {
			for (int i = 0; i < nroBlocos; i++) {
				if (blocosLivres[i]) {
					blocosLivres[i] = false;
					return i;
				}
			}
			return -1;
		}

		public synchronized void liberaBloco(int b) {
			if (b >= 0 && b < nroBlocos) {
				blocosLivres[b] = true;
			}
		}

		public synchronized void gravaBloco(int bloco, Word[] dadosMemoria, int offsetIni) {
			if (bloco < 0 || bloco >= nroBlocos)
				return;
			for (int i = 0; i < tamPg; i++) {
				Word orig = dadosMemoria[offsetIni + i];
				blocos[bloco][i] = new Word(orig.opc, orig.ra, orig.rb, orig.p);
			}
		}

		public synchronized void leBloco(int bloco, Word[] dadosMemoria, int offsetIni) {
			if (bloco < 0 || bloco >= nroBlocos)
				return;
			for (int i = 0; i < tamPg; i++) {
				Word b = blocos[bloco][i];
				dadosMemoria[offsetIni + i].opc = b.opc;
				dadosMemoria[offsetIni + i].ra = b.ra;
				dadosMemoria[offsetIni + i].rb = b.rb;
				dadosMemoria[offsetIni + i].p = b.p;
			}
		}
	}

	public enum TipoOpDisco {
		CARGA_PAGINA,
		SALVA_PAGINA
	}

	public static class PedidoDisco {
		public final int idPedido;
		public final int pid;
		public final String nomePrograma;
		public final int nroPagina;
		public int frame;
		public final TipoOpDisco tipo;
		public final int demandantePid;
		public final int demandantePag;

		public PedidoDisco(int idPedido, int pid, String nomePrograma, int nroPagina, int frame, TipoOpDisco tipo,
				int demandantePid, int demandantePag) {
			this.idPedido = idPedido;
			this.pid = pid;
			this.nomePrograma = nomePrograma;
			this.nroPagina = nroPagina;
			this.frame = frame;
			this.tipo = tipo;
			this.demandantePid = demandantePid;
			this.demandantePag = demandantePag;
		}

		@Override
		public String toString() {
			return "PedidoDisco #" + idPedido + " [" + tipo + " PID=" + pid + " Pg=" + nroPagina + " Frame=" + frame + "]";
		}
	}

	public static class EntradaPagina {
		public final int nroPagina;
		public volatile boolean presente;
		public volatile int frame;
		public volatile boolean modificada;
		public volatile boolean emDisco;
		public volatile int blocoDisco;
		public volatile boolean nuncaCarregada;

		public EntradaPagina(int nroPagina) {
			this.nroPagina = nroPagina;
			this.presente = false;
			this.frame = -1;
			this.modificada = false;
			this.emDisco = false;
			this.blocoDisco = -1;
			this.nuncaCarregada = true;
		}

		@Override
		public String toString() {
			if (presente) {
				return "Pg" + nroPagina + "->F" + frame + (modificada ? "*" : "");
			} else if (emDisco) {
				return "Pg" + nroPagina + "->Disco[" + blocoDisco + "]";
			} else if (!nuncaCarregada && frame >= 0) {
				return "Pg" + nroPagina + "->Carregando(F" + frame + ")";
			} else {
				return "Pg" + nroPagina + "->NãoCarregada";
			}
		}
	}

	public class PCB {
		public int id;
		public String nomePrograma;
		public int pc;
		public int[] reg;
		public EntradaPagina[] tabelaPaginas;
		public volatile EstadoProcesso estado;
		public int instrucoesExecutadas;
		public volatile String motivoBloqueio;
		public int pageFaults = 0;

		public PCB(int id, String nomePrograma, int nroPaginas) {
			this.id = id;
			this.nomePrograma = nomePrograma;
			this.pc = 0;
			this.reg = new int[10];
			this.tabelaPaginas = new EntradaPagina[nroPaginas];
			for (int i = 0; i < nroPaginas; i++) {
				this.tabelaPaginas[i] = new EntradaPagina(i);
			}
			this.estado = EstadoProcesso.PRONTO;
			this.instrucoesExecutadas = 0;
			this.motivoBloqueio = "";
		}

		public List<Integer> getFramesAlocados() {
			List<Integer> list = new ArrayList<>();
			for (EntradaPagina ep : tabelaPaginas) {
				if (ep.presente && ep.frame >= 0) {
					list.add(ep.frame);
				}
			}
			return list;
		}

		public String resumoTabelaPaginas() {
			return Arrays.toString(tabelaPaginas);
		}
	}

	public static class OcupacaoFrame {
		public final int frame;
		public final int pid;
		public final int nroPagina;

		public OcupacaoFrame(int frame, int pid, int nroPagina) {
			this.frame = frame;
			this.pid = pid;
			this.nroPagina = nroPagina;
		}
	}

	public class GerenteMemoria {
		public int tamMem;
		public int tamPg;
		public int nroFrames;
		public boolean[] framesLivres;
		public boolean[] framesReservadosIO;

		public final List<OcupacaoFrame> fifoQuadros = new LinkedList<>();

		public GerenteMemoria(int tamMem, int tamPg) {
			this.tamMem = tamMem;
			this.tamPg = tamPg;
			this.nroFrames = tamMem / tamPg;
			this.framesLivres = new boolean[nroFrames];
			this.framesReservadosIO = new boolean[nroFrames];
			Arrays.fill(framesLivres, true);
			Arrays.fill(framesReservadosIO, false);
		}

		public synchronized int alocaQuadroLivre(int pid, int nroPagina) {
			for (int i = 0; i < nroFrames; i++) {
				if (framesLivres[i]) {
					final int frameEscolhido = i;
					framesLivres[i] = false;
					framesReservadosIO[i] = true;
					fifoQuadros.removeIf(of -> of.frame == frameEscolhido);
					fifoQuadros.add(new OcupacaoFrame(i, pid, nroPagina));
					return i;
				}
			}
			return -1;
		}

		public synchronized void registraAlocacao(int frame, int pid, int nroPagina) {
			framesLivres[frame] = false;
			framesReservadosIO[frame] = false;
			fifoQuadros.removeIf(of -> of.frame == frame);
			fifoQuadros.add(new OcupacaoFrame(frame, pid, nroPagina));
		}

		public synchronized void marcaFrameEmIO(int frame, boolean emIO) {
			if (frame >= 0 && frame < nroFrames) {
				framesReservadosIO[frame] = emIO;
			}
		}

		public synchronized OcupacaoFrame escolheVitima(int pidDemandante) {
			if (fifoQuadros.isEmpty())
				return null;
			for (int i = 0; i < fifoQuadros.size(); i++) {
				OcupacaoFrame of = fifoQuadros.get(i);
				if (framesReservadosIO[of.frame])
					continue;
				if (of.pid == pidDemandante) {
					PCB pcb = so.gp.getProcesso(of.pid);
					if (pcb != null) {
						int pagPC = pcb.pc / tamPg;
						if (of.nroPagina == pagPC) {
							continue;
						}
					}
				}
				framesReservadosIO[of.frame] = true;
				return fifoQuadros.remove(i);
			}
			for (int i = 0; i < fifoQuadros.size(); i++) {
				OcupacaoFrame of = fifoQuadros.get(i);
				if (!framesReservadosIO[of.frame]) {
					framesReservadosIO[of.frame] = true;
					return fifoQuadros.remove(i);
				}
			}
			return fifoQuadros.remove(0);
		}

		public synchronized OcupacaoFrame escolheVitima() {
			return escolheVitima(-1);
		}

		public synchronized void liberaQuadro(int frame) {
			if (frame >= 0 && frame < nroFrames) {
				framesLivres[frame] = true;
				framesReservadosIO[frame] = false;
				fifoQuadros.removeIf(of -> of.frame == frame);
			}
		}

		public synchronized void desalocaProcesso(PCB pcb) {
			if (pcb == null || pcb.tabelaPaginas == null)
				return;
			for (EntradaPagina ep : pcb.tabelaPaginas) {
				if (ep.presente && ep.frame >= 0) {
					liberaQuadro(ep.frame);
					ep.presente = false;
					ep.frame = -1;
				}
				if (ep.emDisco && ep.blocoDisco >= 0) {
					so.disco.liberaBloco(ep.blocoDisco);
					ep.emDisco = false;
					ep.blocoDisco = -1;
				}
			}
		}
	}

	public class GerenteProcessos {
		private SO so;
		private int nextId = 1;
		private final List<PCB> processos = Collections.synchronizedList(new ArrayList<>());
		public final Queue<PCB> filaProntos = new ConcurrentLinkedQueue<>();
		public final Map<Integer, PCB> filaBloqueadosConsole = new ConcurrentHashMap<>();
		public final Map<Integer, PCB> filaBloqueadosVM = new ConcurrentHashMap<>();
		public volatile PCB rodando = null;
		public volatile int delta = 5;
		public volatile boolean keepMemOnFinish = false;

		public GerenteProcessos(SO so) {
			this.so = so;
		}

		public synchronized PCB criaProcesso(Program p) {
			if (p == null)
				return null;
			int nroPaginas = (p.image.length + so.gm.tamPg - 1) / so.gm.tamPg;
			PCB pcb = new PCB(nextId++, p.name, nroPaginas);

			int frame0 = so.gm.alocaQuadroLivre(pcb.id, 0);
			if (frame0 == -1) {
				OcupacaoFrame vitima = so.gm.escolheVitima();
				if (vitima != null) {
					PCB pcbVitima = getProcesso(vitima.pid);
					System.out.println("[VM - VITIMAÇÃO NA CRIAÇÃO] Memória cheia. Vitimando quadro " + vitima.frame + " (PID="
							+ vitima.pid + ", Pg=" + vitima.nroPagina + ")");
					frame0 = vitima.frame;
					if (pcbVitima != null) {
						EntradaPagina epVit = pcbVitima.tabelaPaginas[vitima.nroPagina];
						epVit.presente = false;
						epVit.frame = -1;
						if (epVit.blocoDisco == -1) {
							epVit.blocoDisco = so.disco.alocaBloco();
						}
						epVit.emDisco = true;
						so.disco.gravaBloco(epVit.blocoDisco, so.hw.mem.pos, vitima.frame * so.gm.tamPg);
					}
				} else {
					System.out.println("[GP ERRO] Não foi possível alocar quadro para criação do processo.");
					return null;
				}
			}

			so.utils.carregaPagina(p.image, 0, frame0);
			pcb.tabelaPaginas[0].presente = true;
			pcb.tabelaPaginas[0].frame = frame0;
			pcb.tabelaPaginas[0].nuncaCarregada = false;
			so.gm.registraAlocacao(frame0, pcb.id, 0);

			processos.add(pcb);
			filaProntos.add(pcb);
			System.out.println("[GP] Processo criado: PID=" + pcb.id + " ('" + pcb.nomePrograma + "', " + nroPaginas
					+ " págs) -> Somente Página 0 carregada no Frame " + frame0 + ".");
			System.out.println("     Tabela de Páginas Inicial (PID=" + pcb.id + "): " + pcb.resumoTabelaPaginas());
			so.semaEscalonador.release();
			return pcb;
		}

		public synchronized boolean desalocaProcesso(int id) {
			PCB pcb = getProcesso(id);
			if (pcb == null)
				return false;

			so.gm.desalocaProcesso(pcb);
			filaProntos.remove(pcb);
			filaBloqueadosConsole.remove(id);
			filaBloqueadosVM.remove(id);

			if (rodando == pcb) {
				rodando = null;
				so.hw.cpu.interrompeExecucaoAtual();
			}
			pcb.estado = EstadoProcesso.FINALIZADO;
			System.out.println("[GP] Processo PID=" + id + " removido e memória/swap liberados.");
			return true;
		}

		public synchronized void finalizaProcessoCorrente() {
			if (rodando != null) {
				PCB pcb = rodando;
				pcb.estado = EstadoProcesso.FINALIZADO;
				if (!keepMemOnFinish) {
					for (EntradaPagina ep : pcb.tabelaPaginas) {
						if (ep.presente && ep.frame >= 0) {
							if (ep.blocoDisco == -1) {
								ep.blocoDisco = so.disco.alocaBloco();
							}
							if (ep.blocoDisco != -1) {
								so.disco.gravaBloco(ep.blocoDisco, so.hw.mem.pos, ep.frame * so.gm.tamPg);
								ep.emDisco = true;
							}
							so.gm.liberaQuadro(ep.frame);
							ep.presente = false;
							ep.frame = -1;
						}
					}
					System.out.println("[GP] Processo PID=" + pcb.id + " ('" + pcb.nomePrograma + "') FINALIZADO (PageFaults="
							+ pcb.pageFaults + "). Quadros RAM liberados (use 'dump " + pcb.id + "' para ver resultado final).");
				} else {
					System.out.println("[GP] Processo PID=" + pcb.id + " ('" + pcb.nomePrograma + "') FINALIZADO (PageFaults="
							+ pcb.pageFaults + "). Quadros mantidos na RAM.");
				}
				rodando = null;
			}
		}

		public synchronized void bloqueiaProcessoConsole(PCB pcb, String motivo) {
			if (pcb != null) {
				pcb.estado = EstadoProcesso.BLOQUEADO;
				pcb.motivoBloqueio = motivo;
				filaBloqueadosConsole.put(pcb.id, pcb);
				System.out.println("[GP] Processo PID=" + pcb.id + " -> Estado BLOQUEADO (" + motivo
						+ "). CPU liberada para outros processos!");
				if (rodando == pcb) {
					rodando = null;
				}
			}
		}

		public synchronized void bloqueiaProcessoVM(PCB pcb, String motivo) {
			if (pcb != null) {
				pcb.estado = EstadoProcesso.BLOQUEADO;
				pcb.motivoBloqueio = motivo;
				filaBloqueadosVM.put(pcb.id, pcb);
				System.out.println("[GP] Processo PID=" + pcb.id + " -> Estado BLOQUEADO (" + motivo
						+ "). CPU liberada para outros processos!");
				if (rodando == pcb) {
					rodando = null;
				}
			}
		}

		public synchronized void desbloqueiaProcessoConsole(int pid) {
			PCB pcb = filaBloqueadosConsole.remove(pid);
			if (pcb != null) {
				pcb.estado = EstadoProcesso.PRONTO;
				pcb.motivoBloqueio = "";
				filaProntos.add(pcb);
				System.out.println(
						"[GP] Processo PID=" + pcb.id + " DESBLOQUEADO (fim de E/S Console) -> Estado PRONTO (PC=" + pcb.pc + ").");
				so.semaEscalonador.release();
			}
		}

		public synchronized void desbloqueiaProcessoVM(int pid) {
			PCB pcb = filaBloqueadosVM.remove(pid);
			if (pcb != null) {
				pcb.estado = EstadoProcesso.PRONTO;
				pcb.motivoBloqueio = "";
				filaProntos.add(pcb);
				System.out.println("[GP] Processo PID=" + pcb.id
						+ " DESBLOQUEADO (fim de Page Fault) -> Estado PRONTO (retomará em PC=" + pcb.pc + ").");
				so.semaEscalonador.release();
			}
		}

		public synchronized void interrompeProcessoCorrenteByQuantum() {
			if (rodando != null) {
				PCB pcb = rodando;
				pcb.estado = EstadoProcesso.PRONTO;
				filaProntos.add(pcb);
				System.out
						.println("[ESCALONADOR] Quantum expirou para PID=" + pcb.id + " (PC=" + pcb.pc + "). Estado -> PRONTO.");
				rodando = null;
			}
		}

		public synchronized PCB despachaProximo() {
			PCB prox = filaProntos.poll();
			if (prox != null) {
				rodando = prox;
				prox.estado = EstadoProcesso.RODANDO;
			}
			return prox;
		}

		public PCB getProcesso(int id) {
			synchronized (processos) {
				for (PCB p : processos) {
					if (p.id == id)
						return p;
				}
			}
			return null;
		}

		public List<PCB> getProcessos() {
			synchronized (processos) {
				return new ArrayList<>(processos);
			}
		}

		public boolean temProcessosAtivos() {
			return rodando != null || !filaProntos.isEmpty() || !filaBloqueadosConsole.isEmpty()
					|| !filaBloqueadosVM.isEmpty();
		}
	}

	public class CPU implements Runnable {
		private final int maxInt = 32767;
		private final int minInt = -32767;
		public int pc;
		public Word ir;
		public int[] reg;
		public volatile Interrupts irpt;
		private Word[] m;
		private InterruptHandling ih;
		private SysCallHandling sysCall;
		private volatile boolean debug;
		private Utilities u;
		public volatile PCB pcbCorrente;

		public final Semaphore semaCPU = new Semaphore(0);
		private final AtomicBoolean running = new AtomicBoolean(true);
		private volatile boolean cpuStop = false;
		public volatile int delayInstrucaoMs = 20;

		public final Queue<Integer> filaRetornoIO = new ConcurrentLinkedQueue<>();
		public final Queue<PedidoDisco> filaRetornoVM = new ConcurrentLinkedQueue<>();

		public volatile int paginaPageFaultPendente = -1;

		public CPU(Memory _mem, boolean _debug) {
			m = _mem.pos;
			reg = new int[10];
			debug = _debug;
			irpt = Interrupts.noInterrupt;
		}

		public void setAddressOfHandlers(InterruptHandling _ih, SysCallHandling _sysCall) {
			ih = _ih;
			sysCall = _sysCall;
		}

		public void setUtilities(Utilities _u) {
			u = _u;
		}

		public void setDebug(boolean d) {
			debug = d;
		}

		public boolean getDebug() {
			return debug;
		}

		public void interrompeExecucaoAtual() {
			cpuStop = true;
		}

		public void setContext(PCB pcb) {
			pcbCorrente = pcb;
			pc = pcb.pc;
			System.arraycopy(pcb.reg, 0, reg, 0, 10);
			irpt = Interrupts.noInterrupt;
			cpuStop = false;
			paginaPageFaultPendente = -1;
		}

		public void saveContext() {
			if (pcbCorrente != null) {
				pcbCorrente.pc = pc;
				System.arraycopy(reg, 0, pcbCorrente.reg, 0, 10);
			}
		}

		public int translate(int eLogico, boolean isWrite) {
			if (pcbCorrente == null || pcbCorrente.tabelaPaginas == null) {
				irpt = Interrupts.intEnderecoInvalido;
				return -1;
			}
			int tamPg = ih.so.gm.tamPg;
			int pag = eLogico / tamPg;
			int offset = eLogico % tamPg;

			if (eLogico < 0 || pag >= pcbCorrente.tabelaPaginas.length) {
				irpt = Interrupts.intEnderecoInvalido;
				return -1;
			}

			EntradaPagina ep = pcbCorrente.tabelaPaginas[pag];
			if (!ep.presente) {
				paginaPageFaultPendente = pag;
				irpt = Interrupts.intPageFault;
				return -1;
			}

			if (isWrite) {
				ep.modificada = true;
			}

			int frame = ep.frame;
			int eFisico = frame * tamPg + offset;
			if (eFisico < 0 || eFisico >= m.length) {
				irpt = Interrupts.intEnderecoInvalido;
				return -1;
			}
			return eFisico;
		}

		private boolean testOverflow(int v) {
			if ((v < minInt) || (v > maxInt)) {
				irpt = Interrupts.intOverflow;
				return false;
			}
			return true;
		}

		public void notificaInterrupcaoConsole(int pid) {
			filaRetornoIO.add(pid);
		}

		public void notificaInterrupcaoVM(PedidoDisco pedido) {
			filaRetornoVM.add(pedido);
		}

		private void verificaInterrupcoes(SO so) {
			Integer pidConsole;
			while ((pidConsole = filaRetornoIO.poll()) != null) {
				ih.handle(Interrupts.intIO_Console, pidConsole);
				so.gp.desbloqueiaProcessoConsole(pidConsole);
			}

			PedidoDisco pedDisco;
			while ((pedDisco = filaRetornoVM.poll()) != null) {
				ih.handle(Interrupts.intIO_VM, pedDisco.pid);
				so.trataRetornoDisco(pedDisco);
			}
		}

		@Override
		public void run() {
			while (running.get()) {
				try {
					semaCPU.acquire();
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				}

				if (!running.get())
					break;
				if (pcbCorrente == null)
					continue;

				SO so = ih.so;
				cpuStop = false;
				int count = 0;

				while (!cpuStop && count < so.gp.delta) {
					verificaInterrupcoes(so);

					int pcFisico = translate(pc, false);
					if (pcFisico == -1) {
						if (irpt == Interrupts.intPageFault) {
							ih.handle(Interrupts.intPageFault, paginaPageFaultPendente);
							saveContext();
							cpuStop = true;
							so.trataPageFault(pcbCorrente, paginaPageFaultPendente);
							so.semaEscalonador.release();
							break;
						} else {
							ih.handle(irpt);
							cpuStop = true;
							saveContext();
							so.gp.finalizaProcessoCorrente();
							so.semaEscalonador.release();
							break;
						}
					}

					ir = m[pcFisico];
					if (debug) {
						System.out.println(
								"  [CPU TRACE] PID=" + pcbCorrente.id + " PC=" + pc + " (Físico=" + pcFisico + ") Exec: " + ir);
					}

					if (delayInstrucaoMs > 0) {
						try {
							Thread.sleep(delayInstrucaoMs);
						} catch (InterruptedException ignored) {
						}
					}

					switch (ir.opc) {
						case LDI:
							reg[ir.ra] = ir.p;
							pc++;
							break;
						case LDD: {
							int addrFisico = translate(ir.p, false);
							if (addrFisico != -1) {
								reg[ir.ra] = m[addrFisico].p;
								pc++;
							}
							break;
						}
						case LDX: {
							int addrFisico = translate(reg[ir.rb], false);
							if (addrFisico != -1) {
								reg[ir.ra] = m[addrFisico].p;
								pc++;
							}
							break;
						}
						case STD: {
							int addrFisico = translate(ir.p, true);
							if (addrFisico != -1) {
								m[addrFisico].opc = Opcode.DATA;
								m[addrFisico].p = reg[ir.ra];
								pc++;
							}
							break;
						}
						case STX: {
							int addrFisico = translate(reg[ir.ra], true);
							if (addrFisico != -1) {
								m[addrFisico].opc = Opcode.DATA;
								m[addrFisico].p = reg[ir.rb];
								pc++;
							}
							break;
						}
						case MOVE:
							reg[ir.ra] = reg[ir.rb];
							pc++;
							break;
						case ADD:
							reg[ir.ra] = reg[ir.ra] + reg[ir.rb];
							testOverflow(reg[ir.ra]);
							pc++;
							break;
						case ADDI:
							reg[ir.ra] = reg[ir.ra] + ir.p;
							testOverflow(reg[ir.ra]);
							pc++;
							break;
						case SUB:
							reg[ir.ra] = reg[ir.ra] - reg[ir.rb];
							testOverflow(reg[ir.ra]);
							pc++;
							break;
						case SUBI:
							reg[ir.ra] = reg[ir.ra] - ir.p;
							testOverflow(reg[ir.ra]);
							pc++;
							break;
						case MULT:
							reg[ir.ra] = reg[ir.ra] * reg[ir.rb];
							testOverflow(reg[ir.ra]);
							pc++;
							break;
						case JMP:
							pc = ir.p;
							break;
						case JMPI:
							pc = reg[ir.ra];
							break;
						case JMPIM: {
							int addrFisico = translate(ir.p, false);
							if (addrFisico != -1) {
								pc = m[addrFisico].p;
							}
							break;
						}
						case JMPIG:
							if (reg[ir.rb] > 0)
								pc = reg[ir.ra];
							else
								pc++;
							break;
						case JMPIGK:
							if (reg[ir.rb] > 0)
								pc = ir.p;
							else
								pc++;
							break;
						case JMPILK:
							if (reg[ir.rb] < 0)
								pc = ir.p;
							else
								pc++;
							break;
						case JMPIEK:
							if (reg[ir.rb] == 0)
								pc = ir.p;
							else
								pc++;
							break;
						case JMPIL:
							if (reg[ir.rb] < 0)
								pc = reg[ir.ra];
							else
								pc++;
							break;
						case JMPIE:
							if (reg[ir.rb] == 0)
								pc = reg[ir.ra];
							else
								pc++;
							break;
						case JMPIGM: {
							int addrFisico = translate(ir.p, false);
							if (addrFisico != -1) {
								if (reg[ir.rb] > 0)
									pc = m[addrFisico].p;
								else
									pc++;
							}
							break;
						}
						case JMPILM: {
							int addrFisico = translate(ir.p, false);
							if (addrFisico != -1) {
								if (reg[ir.rb] < 0)
									pc = m[addrFisico].p;
								else
									pc++;
							}
							break;
						}
						case JMPIEM: {
							int addrFisico = translate(ir.p, false);
							if (addrFisico != -1) {
								if (reg[ir.rb] == 0)
									pc = m[addrFisico].p;
								else
									pc++;
							}
							break;
						}
						case JMPIGT:
							if (reg[ir.ra] > reg[ir.rb])
								pc = ir.p;
							else
								pc++;
							break;
						case DATA:
							irpt = Interrupts.intInstrucaoInvalida;
							break;
						case SYSCALL:
							pc++;
							saveContext();
							cpuStop = true;
							sysCall.handle();
							break;
						case STOP:
							sysCall.stop();
							cpuStop = true;
							saveContext();
							so.gp.finalizaProcessoCorrente();
							so.semaEscalonador.release();
							break;
						default:
							irpt = Interrupts.intInstrucaoInvalida;
							break;
					}

					if (cpuStop)
						break;

					if (irpt == Interrupts.intPageFault) {
						ih.handle(Interrupts.intPageFault, paginaPageFaultPendente);
						saveContext();
						cpuStop = true;
						so.trataPageFault(pcbCorrente, paginaPageFaultPendente);
						so.semaEscalonador.release();
						break;
					}

					count++;
					if (pcbCorrente != null) {
						pcbCorrente.instrucoesExecutadas++;
					}

					if (irpt != Interrupts.noInterrupt) {
						ih.handle(irpt);
						cpuStop = true;
						saveContext();
						so.gp.finalizaProcessoCorrente();
						so.semaEscalonador.release();
						break;
					}
				}

				if (!cpuStop && count >= so.gp.delta) {
					saveContext();
					irpt = Interrupts.intCronometro;
					ih.handle(irpt);
					so.gp.interrompeProcessoCorrenteByQuantum();
					so.semaEscalonador.release();
				}

				verificaInterrupcoes(so);
			}
		}

		public void shutdown() {
			running.set(false);
			semaCPU.release();
		}
	}

	public class HW {
		public Memory mem;
		public CPU cpu;

		public HW(int tamMem) {
			mem = new Memory(tamMem);
			cpu = new CPU(mem, false);
		}
	}

	public class DispositivoConsole implements Runnable {
		private final SO so;
		private int nextPedidoId = 1;
		public final BlockingQueue<PedidoIO> filaPedidosConsole = new LinkedBlockingQueue<>();
		public final ConcurrentHashMap<Integer, BlockingQueue<Integer>> buffersEntrada = new ConcurrentHashMap<>();
		public final Set<Integer> avisoInputImpresso = ConcurrentHashMap.newKeySet();
		private final AtomicBoolean running = new AtomicBoolean(true);

		public DispositivoConsole(SO so) {
			this.so = so;
		}

		public synchronized PedidoIO criaPedido(int pid, TipoIO tipo, int addrFisico, int addrLogico, int valor) {
			PedidoIO p = new PedidoIO(nextPedidoId++, pid, tipo, addrFisico, addrLogico, valor);
			buffersEntrada.putIfAbsent(pid, new LinkedBlockingQueue<>());
			filaPedidosConsole.add(p);
			return p;
		}

		public void enviaEntradaUsuario(int pid, int valor) {
			BlockingQueue<Integer> b = buffersEntrada.get(pid);
			if (b != null) {
				b.add(valor);
			} else {
				BlockingQueue<Integer> novo = new LinkedBlockingQueue<>();
				novo.add(valor);
				buffersEntrada.put(pid, novo);
			}
			filaPedidosConsole.add(new PedidoIO(0, -1, TipoIO.OUT, 0, 0, 0));
		}

		public Integer getPrimeiroPidEsperandoInput() {
			for (PCB pcb : so.gp.filaBloqueadosConsole.values()) {
				if (pcb.motivoBloqueio != null && pcb.motivoBloqueio.contains("IN")) {
					return pcb.id;
				}
			}
			return null;
		}

		@Override
		public void run() {
			while (running.get()) {
				try {
					PedidoIO pedido = filaPedidosConsole.take();
					if (!running.get())
						break;
					if (pedido.pid == -1)
						continue;

					int frameAlvo = pedido.addrFisico / so.gm.tamPg;

					if (pedido.tipo == TipoIO.OUT) {
						int valor = so.hw.mem.pos[pedido.addrFisico].p;
						System.out.println("\n[CONSOLE - OUT] PID=" + pedido.pid + " -> Saída DMA: " + valor);
						System.out.print("SO> ");
						Thread.sleep(120);
						so.gm.marcaFrameEmIO(frameAlvo, false);
						so.notificaRetornoConsole(pedido.pid);

					} else if (pedido.tipo == TipoIO.IN) {
						if (avisoInputImpresso.add(pedido.pid)) {
							System.out.println("\n[CONSOLE - IN] PID=" + pedido.pid + " aguardando entrada! (Digite: in " + pedido.pid
									+ " <valor> ou in <valor>)");
							System.out.print("SO> ");
						}

						BlockingQueue<Integer> b = buffersEntrada.get(pedido.pid);
						if (b == null) {
							b = new LinkedBlockingQueue<>();
							buffersEntrada.put(pedido.pid, b);
						}

						Integer valorLido = b.poll(50, TimeUnit.MILLISECONDS);
						if (valorLido == null) {
							filaPedidosConsole.add(pedido);
							continue;
						}

						avisoInputImpresso.remove(pedido.pid);
						so.hw.mem.pos[pedido.addrFisico].opc = Opcode.DATA;
						so.hw.mem.pos[pedido.addrFisico].p = valorLido;
						System.out.println("\n[CONSOLE - IN] DMA gravou valor " + valorLido + " na memória física ["
								+ pedido.addrFisico + "] (EndLog=" + pedido.addrLogico + ") do PID=" + pedido.pid);
						System.out.print("SO> ");
						Thread.sleep(80);
						so.gm.marcaFrameEmIO(frameAlvo, false);
						so.notificaRetornoConsole(pedido.pid);
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				} catch (Exception e) {
					System.err.println("[ERRO NO CONSOLE] " + e.getMessage());
				}
			}
		}

		public void shutdown() {
			running.set(false);
			filaPedidosConsole.add(new PedidoIO(-1, -1, TipoIO.OUT, 0, 0, 0));
		}
	}

	public class DispositivoIOVM implements Runnable {
		private final SO so;
		private int nextPedidoId = 1;
		public final BlockingQueue<PedidoDisco> filaPedidosVM = new LinkedBlockingQueue<>();
		private final AtomicBoolean running = new AtomicBoolean(true);

		public DispositivoIOVM(SO so) {
			this.so = so;
		}

		public synchronized PedidoDisco encomendaCargaPagina(int pid, String nomePrograma, int nroPagina, int frame) {
			PedidoDisco p = new PedidoDisco(nextPedidoId++, pid, nomePrograma, nroPagina, frame, TipoOpDisco.CARGA_PAGINA, -1,
					-1);
			filaPedidosVM.add(p);
			return p;
		}

		public synchronized PedidoDisco encomendaSalvamentoPagina(int vitimaPid, String nomeProgVitima, int vitimaPagina,
				int vitimaFrame, int demandantePid, int demandantePagina) {
			PedidoDisco p = new PedidoDisco(nextPedidoId++, vitimaPid, nomeProgVitima, vitimaPagina, vitimaFrame,
					TipoOpDisco.SALVA_PAGINA, demandantePid, demandantePagina);
			filaPedidosVM.add(p);
			return p;
		}

		@Override
		public void run() {
			while (running.get()) {
				try {
					PedidoDisco pedido = filaPedidosVM.take();
					if (!running.get())
						break;

					if (pedido.tipo == TipoOpDisco.SALVA_PAGINA) {
						System.out.println("\n[DISCO - IO-VM] Salvando página vitimada no swap: PID=" + pedido.pid + ", Pg="
								+ pedido.nroPagina + " do Frame " + pedido.frame + ".");
						PCB pcbVitima = so.gp.getProcesso(pedido.pid);
						if (pcbVitima != null) {
							EntradaPagina ep = pcbVitima.tabelaPaginas[pedido.nroPagina];
							if (ep.blocoDisco == -1) {
								ep.blocoDisco = so.disco.alocaBloco();
							}
							so.disco.gravaBloco(ep.blocoDisco, so.hw.mem.pos, pedido.frame * so.gm.tamPg);
							ep.emDisco = true;
							ep.presente = false;
							ep.frame = -1;
							ep.modificada = false;
						}
						Thread.sleep(100);

						so.notificaRetornoVM(pedido);

					} else if (pedido.tipo == TipoOpDisco.CARGA_PAGINA) {
						PCB pcb = so.gp.getProcesso(pedido.pid);
						if (pcb != null) {
							EntradaPagina ep = pcb.tabelaPaginas[pedido.nroPagina];
							if (ep.emDisco && ep.blocoDisco >= 0) {
								System.out.println("\n[DISCO - IO-VM] Trazendo do SWAP (Bloco " + ep.blocoDisco + "): PID=" + pedido.pid
										+ ", Pg=" + pedido.nroPagina + " -> Frame " + pedido.frame + ".");
								so.disco.leBloco(ep.blocoDisco, so.hw.mem.pos, pedido.frame * so.gm.tamPg);
							} else {
								System.out.println("\n[DISCO - IO-VM] Carregando da Imagem do Programa: PID=" + pedido.pid + " ('"
										+ pcb.nomePrograma + "'), Pg=" + pedido.nroPagina + " -> Frame " + pedido.frame + ".");
								Program prog = so.progs.retrieveProgramObj(pcb.nomePrograma);
								if (prog != null) {
									so.utils.carregaPagina(prog.image, pedido.nroPagina, pedido.frame);
								}
							}
						}
						Thread.sleep(120);

						so.notificaRetornoVM(pedido);
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				} catch (Exception e) {
					System.err.println("[ERRO NO IO-VM] " + e.getMessage());
				}
			}
		}

		public void shutdown() {
			running.set(false);
			filaPedidosVM.add(new PedidoDisco(-1, -1, "", 0, 0, TipoOpDisco.CARGA_PAGINA, -1, -1));
		}
	}

	public class InterruptHandling {
		public SO so;

		public InterruptHandling(SO _so) {
			so = _so;
		}

		public void handle(Interrupts irpt) {
			handle(irpt, -1);
		}

		public void handle(Interrupts irpt, int extraInfo) {
			switch (irpt) {
				case intCronometro:
					System.out.println("  [INT TIMER] Fim de Quantum Round-Robin.");
					break;
				case intIO_Console:
					System.out
							.println("  [INT RET CONSOLE] Interrupção de retorno de E/S do Console para PID=" + extraInfo + ".");
					break;
				case intIO_VM:
					System.out.println("  [INT RET IO-VM] Interrupção de retorno do Disco/VM (PID=" + extraInfo + ").");
					break;
				case intPageFault:
					System.out.println(
							"  [INT PAGE FAULT] CPU detectou Page Fault na Página " + extraInfo + " (PC=" + so.hw.cpu.pc + ")!");
					break;
				case intEnderecoInvalido:
					System.out.println("  [INT FATAL] Endereço inválido detectado na CPU no PC=" + so.hw.cpu.pc);
					break;
				case intInstrucaoInvalida:
					System.out.println("  [INT FATAL] Instrução inválida detectada na CPU no PC=" + so.hw.cpu.pc);
					break;
				case intOverflow:
					System.out.println("  [INT FATAL] Overflow aritmético detectado na CPU no PC=" + so.hw.cpu.pc);
					break;
				default:
					break;
			}
		}
	}

	public class SysCallHandling {
		private SO so;

		public SysCallHandling(SO _so) {
			so = _so;
		}

		public void stop() {
			System.out.println("  [SYSCALL] STOP executado.");
		}

		public void handle() {
			PCB pcb = so.hw.cpu.pcbCorrente;
			int tipo = so.hw.cpu.reg[8];
			int endLogico = so.hw.cpu.reg[9];
			boolean isWrite = (tipo == 1);
			int addrFisico = so.hw.cpu.translate(endLogico, isWrite);

			if (addrFisico == -1) {
				if (so.hw.cpu.irpt == Interrupts.intPageFault) {
					so.hw.cpu.pc--;
					so.ih.handle(Interrupts.intPageFault, so.hw.cpu.paginaPageFaultPendente);
					so.hw.cpu.saveContext();
					so.trataPageFault(pcb, so.hw.cpu.paginaPageFaultPendente);
					so.semaEscalonador.release();
					return;
				} else {
					so.ih.handle(Interrupts.intEnderecoInvalido);
					so.hw.cpu.interrompeExecucaoAtual();
					so.gp.finalizaProcessoCorrente();
					so.semaEscalonador.release();
					return;
				}
			}

			int frameAlvo = addrFisico / so.gm.tamPg;
			so.gm.marcaFrameEmIO(frameAlvo, true);

			if (tipo == 1) {
				System.out.println("  [SYSCALL IN] PID=" + pcb.id + " solicitou entrada no end lógico " + endLogico
						+ " (Físico: " + addrFisico + ").");
				so.gp.bloqueiaProcessoConsole(pcb, "ESPERANDO_IO (IN)");
				so.console.criaPedido(pcb.id, TipoIO.IN, addrFisico, endLogico, 0);
				so.semaEscalonador.release();

			} else if (tipo == 2) {
				int val = so.hw.mem.pos[addrFisico].p;
				System.out.println("  [SYSCALL OUT] PID=" + pcb.id + " solicitou saída do valor " + val + " do end lógico "
						+ endLogico + " (Físico: " + addrFisico + ").");
				so.gp.bloqueiaProcessoConsole(pcb, "ESPERANDO_IO (OUT)");
				so.console.criaPedido(pcb.id, TipoIO.OUT, addrFisico, endLogico, val);
				so.semaEscalonador.release();

			} else {
				so.gm.marcaFrameEmIO(frameAlvo, false);
				System.out.println("  [SYSCALL] Parâmetro inválido em reg[8]: " + tipo);
			}
		}
	}

	public class Utilities {
		private HW hw;
		private GerenteMemoria gm;

		public Utilities(HW _hw, GerenteMemoria _gm) {
			hw = _hw;
			gm = _gm;
		}

		public void carregaPagina(Word[] prog, int nroPagina, int frame) {
			Word[] m = hw.mem.pos;
			int iniWord = nroPagina * gm.tamPg;
			int fimWord = Math.min(iniWord + gm.tamPg, prog.length);
			int addrFisicoBase = frame * gm.tamPg;

			for (int i = 0; i < gm.tamPg; i++) {
				int idxProg = iniWord + i;
				int addrFisico = addrFisicoBase + i;
				if (idxProg < fimWord) {
					m[addrFisico].opc = prog[idxProg].opc;
					m[addrFisico].ra = prog[idxProg].ra;
					m[addrFisico].rb = prog[idxProg].rb;
					m[addrFisico].p = prog[idxProg].p;
				} else {
					m[addrFisico].opc = Opcode.DATA;
					m[addrFisico].ra = -1;
					m[addrFisico].rb = -1;
					m[addrFisico].p = 0;
				}
			}
		}

		public void dump(Word w) {
			System.out.print("[ ");
			System.out.print(w.opc);
			System.out.print(", ");
			System.out.print(w.ra);
			System.out.print(", ");
			System.out.print(w.rb);
			System.out.print(", ");
			System.out.print(w.p);
			System.out.println("  ] ");
		}

		public void dump(int ini, int fim) {
			Word[] m = hw.mem.pos;
			int max = Math.min(fim, m.length);
			for (int i = ini; i < max; i++) {
				System.out.print(String.format("%4d: ", i));
				dump(m[i]);
			}
		}

		public void dumpLogicoMem(int iniFisico, int tamPg, int iniLogico) {
			Word[] m = hw.mem.pos;
			for (int i = 0; i < tamPg && (iniFisico + i) < m.length; i++) {
				System.out.print(String.format("    Log=%3d (Fis=%4d): ", iniLogico + i, iniFisico + i));
				dump(m[iniFisico + i]);
			}
		}

		public void dumpLogicoDisco(Word[] blocoWords, int iniLogico, int blocoId) {
			for (int i = 0; i < blocoWords.length; i++) {
				System.out.print(String.format("    Log=%3d (SwapB%d+%2d): ", iniLogico + i, blocoId, i));
				dump(blocoWords[i]);
			}
		}

		public void dumpPCB(PCB pcb) {
			System.out.println("==========================================================================");
			System.out.println("PCB { id: " + pcb.id + ", nome: '" + pcb.nomePrograma + "', pc: " + pcb.pc + ", estado: "
					+ pcb.estado + (pcb.motivoBloqueio.isEmpty() ? "" : " [" + pcb.motivoBloqueio + "]") + ", instExec: "
					+ pcb.instrucoesExecutadas + ", pageFaults: " + pcb.pageFaults + " }");
			System.out.println("Registradores: " + Arrays.toString(pcb.reg));
			System.out.println("Tabela de Páginas (Resumo): " + pcb.resumoTabelaPaginas());
			System.out.println("Detalhamento das Páginas e Conteúdo de Memória do Processo:");
			for (EntradaPagina ep : pcb.tabelaPaginas) {
				int iniLog = ep.nroPagina * gm.tamPg;
				int fimLog = iniLog + gm.tamPg - 1;
				System.out.printf("  Página %2d (End. Lógicos %3d..%3d) -> ", ep.nroPagina, iniLog, fimLog);
				if (ep.presente && ep.frame >= 0) {
					int ini = ep.frame * gm.tamPg;
					System.out.printf("MEMÓRIA FÍSICA [Frame %d, pos %d..%d] (Modificada: %s)\n", ep.frame, ini,
							ini + gm.tamPg - 1, ep.modificada);
					dumpLogicoMem(ini, gm.tamPg, iniLog);
				} else if (ep.emDisco && ep.blocoDisco >= 0) {
					System.out.printf("DISCO SWAP [Bloco %d]\n", ep.blocoDisco);
					dumpLogicoDisco(so.disco.blocos[ep.blocoDisco], iniLog, ep.blocoDisco);
				} else {
					System.out.println("NUNCA CARREGADA (Apenas na imagem original do programa)");
				}
			}
			System.out.println("==========================================================================");
		}
	}

	public class SO {
		public HW hw;
		public Disco disco;
		public GerenteMemoria gm;
		public GerenteProcessos gp;
		public InterruptHandling ih;
		public SysCallHandling sc;
		public DispositivoConsole console;
		public DispositivoIOVM iovm;
		public Utilities utils;
		public Programs progs;

		public final Semaphore semaEscalonador = new Semaphore(0);
		private final AtomicBoolean running = new AtomicBoolean(true);

		private Thread schedulerThread;
		private Thread cpuThread;
		private Thread consoleThread;
		private Thread iovmThread;

		public SO(HW hw, int tamPg, int nroBlocosDisco) {
			this.hw = hw;
			this.disco = new Disco(nroBlocosDisco, tamPg);
			this.gm = new GerenteMemoria(hw.mem.pos.length, tamPg);
			this.gp = new GerenteProcessos(this);
			this.ih = new InterruptHandling(this);
			this.sc = new SysCallHandling(this);
			this.console = new DispositivoConsole(this);
			this.iovm = new DispositivoIOVM(this);
			this.progs = new Programs();

			this.hw.cpu.setAddressOfHandlers(ih, sc);
			this.utils = new Utilities(hw, gm);
			this.hw.cpu.setUtilities(utils);

			iniciaThreads();
		}

		private void iniciaThreads() {
			schedulerThread = new Thread(() -> {
				while (running.get()) {
					try {
						semaEscalonador.acquire();
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
						break;
					}

					if (!running.get())
						break;

					if (gp.rodando == null) {
						PCB prox = gp.despachaProximo();
						if (prox != null) {
							hw.cpu.setContext(prox);
							System.out.println(
									"[ESCALONADOR] Despachando PID=" + prox.id + " ('" + prox.nomePrograma + "') na CPU. PC=" + prox.pc);
							hw.cpu.semaCPU.release();
						}
					}
				}
			}, "Thread-Escalonador");
			schedulerThread.setDaemon(true);
			schedulerThread.start();

			cpuThread = new Thread(hw.cpu, "Thread-CPU");
			cpuThread.setDaemon(true);
			cpuThread.start();

			consoleThread = new Thread(console, "Thread-Console");
			consoleThread.setDaemon(true);
			consoleThread.start();

			iovmThread = new Thread(iovm, "Thread-IO-VM");
			iovmThread.setDaemon(true);
			iovmThread.start();
		}

		public synchronized void trataPageFault(PCB pcb, int pagFaltante) {
			pcb.pageFaults++;
			System.out.println("\n[ROTINA PAGE FAULT] PID=" + pcb.id + " ('" + pcb.nomePrograma + "') solicitou Página "
					+ pagFaltante + " (PC=" + pcb.pc + ").");
			System.out
					.println("  -> Tabela de Páginas ANTES do Page Fault (PID=" + pcb.id + "): " + pcb.resumoTabelaPaginas());

			int frameLivre = gm.alocaQuadroLivre(pcb.id, pagFaltante);

			if (frameLivre != -1) {
				pcb.tabelaPaginas[pagFaltante].frame = frameLivre;
				pcb.tabelaPaginas[pagFaltante].nuncaCarregada = false;

				System.out.println("  -> [GM] Quadro livre " + frameLivre + " alocado para PID=" + pcb.id + " (Pg="
						+ pagFaltante + "). Encomendando leitura ao Disco...");
				gp.bloqueiaProcessoVM(pcb, "PAGE_FAULT_CARGA(Pg" + pagFaltante + ")");
				iovm.encomendaCargaPagina(pcb.id, pcb.nomePrograma, pagFaltante, frameLivre);

			} else {
				OcupacaoFrame vitima = gm.escolheVitima(pcb.id);
				if (vitima == null) {
					System.err.println("[ERRO CRÍTICO VM] Não há quadros nem vítimas disponíveis!");
					return;
				}

				PCB pcbVitima = gp.getProcesso(vitima.pid);
				String nomeProgVitima = (pcbVitima != null ? pcbVitima.nomePrograma : "");
				System.out.println("  -> [GM - VITIMIZAÇÃO] Memória cheia! Quadro " + vitima.frame + " (de PID=" + vitima.pid
						+ ", Pg=" + vitima.nroPagina + ") escolhido como vítima (FIFO).");
				if (pcbVitima != null) {
					System.out.println(
							"  -> Tabela da Vítima ANTES do Swap-Out (PID=" + pcbVitima.id + "): " + pcbVitima.resumoTabelaPaginas());
				}

				gp.bloqueiaProcessoVM(pcb, "PAGE_FAULT_SWAP_OUT(Pg" + pagFaltante + ")");
				iovm.encomendaSalvamentoPagina(vitima.pid, nomeProgVitima, vitima.nroPagina, vitima.frame, pcb.id, pagFaltante);
			}
		}

		public synchronized void trataRetornoDisco(PedidoDisco pedido) {
			if (pedido.tipo == TipoOpDisco.SALVA_PAGINA) {
				PCB pcbVitima = gp.getProcesso(pedido.pid);
				if (pcbVitima != null) {
					System.out.println("[VM - FIM SALVAMENTO] Página " + pedido.nroPagina + " do PID=" + pedido.pid
							+ " salva em Disco. Tabela da Vítima APÓS Swap-Out: " + pcbVitima.resumoTabelaPaginas());
				}
				System.out.println(
						"[VM - CONTINUA PAGE FAULT (**)] Quadro " + pedido.frame + " liberado e repassado ao demandante PID="
								+ pedido.demandantePid + " (Pg=" + pedido.demandantePag + ").");

				PCB pcbDemandante = gp.getProcesso(pedido.demandantePid);
				if (pcbDemandante != null) {
					pcbDemandante.tabelaPaginas[pedido.demandantePag].frame = pedido.frame;
					pcbDemandante.tabelaPaginas[pedido.demandantePag].nuncaCarregada = false;
					pcbDemandante.motivoBloqueio = "PAGE_FAULT_CARGA(Pg" + pedido.demandantePag + ")";
					iovm.encomendaCargaPagina(pcbDemandante.id, pcbDemandante.nomePrograma, pedido.demandantePag, pedido.frame);
				}

			} else if (pedido.tipo == TipoOpDisco.CARGA_PAGINA) {
				PCB pcb = gp.getProcesso(pedido.pid);
				if (pcb != null) {
					EntradaPagina ep = pcb.tabelaPaginas[pedido.nroPagina];
					ep.presente = true;
					ep.frame = pedido.frame;
					ep.nuncaCarregada = false;
					gm.registraAlocacao(pedido.frame, pcb.id, pedido.nroPagina);
					System.out.println("[VM - FIM CARGA] Página " + pedido.nroPagina + " carregada no Quadro " + pedido.frame
							+ " para PID=" + pedido.pid + ".");
					System.out
							.println("  -> Tabela de Páginas APÓS o Page Fault (PID=" + pcb.id + "): " + pcb.resumoTabelaPaginas());
				}
				gp.desbloqueiaProcessoVM(pedido.pid);
			}
		}

		public synchronized void notificaRetornoConsole(int pid) {
			if (gp.rodando != null) {
				hw.cpu.notificaInterrupcaoConsole(pid);
			} else {
				ih.handle(Interrupts.intIO_Console, pid);
				gp.desbloqueiaProcessoConsole(pid);
			}
		}

		public synchronized void notificaRetornoVM(PedidoDisco pedido) {
			if (gp.rodando != null) {
				hw.cpu.notificaInterrupcaoVM(pedido);
			} else {
				ih.handle(Interrupts.intIO_VM, pedido.pid);
				trataRetornoDisco(pedido);
			}
		}

		public void shutdown() {
			running.set(false);
			semaEscalonador.release();
			hw.cpu.shutdown();
			console.shutdown();
			iovm.shutdown();
			if (schedulerThread != null)
				schedulerThread.interrupt();
			if (cpuThread != null)
				cpuThread.interrupt();
			if (consoleThread != null)
				consoleThread.interrupt();
			if (iovmThread != null)
				iovmThread.interrupt();
		}
	}

	public HW hw;
	public SO so;
	public Programs progs;

	public SistemaFinal(int tamMem, int tamPg, int nroBlocosDisco) {
		hw = new HW(tamMem);
		so = new SO(hw, tamPg, nroBlocosDisco);
		progs = new Programs();
	}

	public void shell() {
		Scanner scanner = new Scanner(System.in);
		System.out.println("==========================================================================");
		System.out.println("   SISTEMA OPERACIONAL (T2b - CONCORRÊNCIA E MEMÓRIA VIRTUAL COM SWAP)");
		System.out.println("   - Modelo de 3 estados: PRONTO, RODANDO, BLOQUEADO");
		System.out.println("   - Threads: CPU, Escalonador, Console, Disco/IO-VM e Shell concorrentes");
		System.out.println("   - Memória Virtual: Carga sob demanda da 1ª página e Page Fault");
		System.out.println("   - Substituição de Páginas (FIFO) com área de Swap em Disco");
		System.out.println("   Comandos:");
		System.out.println("     new <prog> [prog2...] : Cria e dispara processo(s) (carrega 1ª pág)");
		System.out.println("     in <val> ou in <id> <v>: Fornece entrada para processo esperando IO");
		System.out.println("     ps                    : Lista processos, estados, quadros e tabelas");
		System.out.println("     pt [id]               : Exibe Tabela de Páginas detalhada");
		System.out.println("     frames                : Exibe ocupação de todos os quadros da memória");
		System.out.println("     rm <id>               : Finaliza e remove processo");
		System.out.println("     dump <id>             : Exibe PCB, Tabela de Páginas e Memória do proc");
		System.out.println("     dumpM <ini> <fim>     : Exibe conteúdo da memória física");
		System.out.println("     setDelta <val>        : Altera quantum do escalonador");
		System.out.println("     setDelay <ms>         : Altera velocidade da CPU (ms por instrução)");
		System.out.println("     traceOn / traceOff    : Ativa/desativa rastreio detalhado da CPU");
		System.out.println("     progs                 : Lista programas disponíveis");
		System.out.println("     exit                  : Encerra o SO");
		System.out.println("==========================================================================");

		while (true) {
			System.out.print("SO> ");
			if (!scanner.hasNextLine())
				break;
			String line = scanner.nextLine().trim();
			if (line.isEmpty())
				continue;

			String[] parts = line.split("\\s+");
			String cmd = parts[0];

			if (cmd.equalsIgnoreCase("new")) {
				if (parts.length < 2) {
					System.out.println("Uso: new <nomeDePrograma> [prog2 ...]");
					continue;
				}
				for (int i = 1; i < parts.length; i++) {
					String nomeProg = parts[i];
					Program p = progs.retrieveProgramObj(nomeProg);
					if (p == null) {
						System.out.println("ERRO: Programa '" + nomeProg + "' não encontrado. Use 'progs' para listar.");
						continue;
					}
					PCB pcb = so.gp.criaProcesso(p);
					if (pcb == null) {
						System.out.println("ERRO: Falha ao criar o processo '" + nomeProg + "'.");
					}
				}

			} else if (cmd.equalsIgnoreCase("in")) {
				if (parts.length == 2) {
					try {
						int val = Integer.parseInt(parts[1]);
						Integer targetPid = so.console.getPrimeiroPidEsperandoInput();
						if (targetPid == null) {
							System.out.println("Nenhum processo aguardando entrada de dados no momento.");
						} else {
							so.console.enviaEntradaUsuario(targetPid, val);
							System.out.println("Entrada " + val + " enviada para o processo PID=" + targetPid + ".");
						}
					} catch (NumberFormatException e) {
						System.out.println("ERRO: Valor numérico inválido.");
					}
				} else if (parts.length >= 3) {
					try {
						int targetPid = Integer.parseInt(parts[1]);
						int val = Integer.parseInt(parts[2]);
						so.console.enviaEntradaUsuario(targetPid, val);
						System.out.println("Entrada " + val + " enviada para o processo PID=" + targetPid + ".");
					} catch (NumberFormatException e) {
						System.out.println("ERRO: PID ou valor inválido.");
					}
				} else {
					System.out.println("Uso: in <valor>  OU  in <pid> <valor>");
				}

			} else if (cmd.equalsIgnoreCase("ps")) {
				List<PCB> lista = so.gp.getProcessos();
				if (lista.isEmpty()) {
					System.out.println("Nenhum processo no sistema.");
				} else {
					System.out.printf("%-4s %-14s %-11s %-4s %-7s %-6s %-25s %-30s\n", "PID", "PROGRAMA", "ESTADO", "PC", "INST",
							"FAULTS", "MOTIVO_BLOQ", "TABELA_PAGINAS");
					for (PCB pcb : lista) {
						System.out.printf("%-4d %-14s %-11s %-4d %-7d %-6d %-25s %-30s\n",
								pcb.id,
								pcb.nomePrograma,
								pcb.estado,
								pcb.pc,
								pcb.instrucoesExecutadas,
								pcb.pageFaults,
								(pcb.motivoBloqueio.isEmpty() ? "-" : pcb.motivoBloqueio),
								pcb.resumoTabelaPaginas());
					}
				}

			} else if (cmd.equalsIgnoreCase("pt")) {
				if (parts.length < 2) {
					List<PCB> lista = so.gp.getProcessos();
					if (lista.isEmpty()) {
						System.out.println("Nenhum processo no sistema.");
					} else {
						for (PCB pcb : lista) {
							System.out.println("PID " + pcb.id + " ('" + pcb.nomePrograma + "', Estado=" + pcb.estado
									+ ", PageFaults=" + pcb.pageFaults + "): " + pcb.resumoTabelaPaginas());
						}
					}
				} else {
					try {
						int id = Integer.parseInt(parts[1]);
						PCB pcb = so.gp.getProcesso(id);
						if (pcb == null) {
							System.out.println("ERRO: Processo ID " + id + " não encontrado.");
						} else {
							System.out.println("Tabela de Páginas do PID=" + pcb.id + " ('" + pcb.nomePrograma + "', Estado="
									+ pcb.estado + ", PageFaults=" + pcb.pageFaults + "):");
							for (EntradaPagina ep : pcb.tabelaPaginas) {
								System.out.println("  " + ep.toString() + " [presente=" + ep.presente + ", frame=" + ep.frame
										+ ", emDisco=" + ep.emDisco + ", blocoDisco=" + ep.blocoDisco + ", modificada=" + ep.modificada
										+ ", nuncaCarregada=" + ep.nuncaCarregada + "]");
							}
						}
					} catch (NumberFormatException e) {
						System.out.println("ERRO: ID inválido.");
					}
				}

			} else if (cmd.equalsIgnoreCase("frames")) {
				System.out.println("Mapa de Ocupação dos Quadros da Memória Física (" + so.gm.nroFrames + " quadros de "
						+ so.gm.tamPg + " palavras):");
				System.out.printf("%-8s %-10s %-12s %-10s %-12s\n", "FRAME", "STATUS", "PID_DONO", "NRO_PAG", "END_FISICO");
				for (int f = 0; f < so.gm.nroFrames; f++) {
					boolean livre = so.gm.framesLivres[f];
					String dono = "-";
					String pag = "-";
					if (!livre) {
						for (OcupacaoFrame of : so.gm.fifoQuadros) {
							if (of.frame == f) {
								dono = "PID " + of.pid;
								pag = "Pg " + of.nroPagina;
								break;
							}
						}
					}
					int ini = f * so.gm.tamPg;
					int fim = ini + so.gm.tamPg - 1;
					System.out.printf("%-8d %-10s %-12s %-10s %-12s\n", f, (livre ? "LIVRE" : "OCUPADO"), dono, pag,
							ini + ".." + fim);
				}

			} else if (cmd.equalsIgnoreCase("rm")) {
				if (parts.length < 2) {
					System.out.println("Uso: rm <id>");
					continue;
				}
				try {
					int id = Integer.parseInt(parts[1]);
					boolean ok = so.gp.desalocaProcesso(id);
					if (!ok) {
						System.out.println("ERRO: Processo ID " + id + " não encontrado.");
					}
				} catch (NumberFormatException e) {
					System.out.println("ERRO: ID inválido.");
				}

			} else if (cmd.equalsIgnoreCase("setDelta")) {
				if (parts.length < 2) {
					System.out.println("Quantum atual (Delta): " + so.gp.delta);
					continue;
				}
				try {
					int val = Integer.parseInt(parts[1]);
					if (val <= 0) {
						System.out.println("ERRO: Delta deve ser > 0.");
					} else {
						so.gp.delta = val;
						System.out.println("Quantum (Delta) alterado para: " + val);
					}
				} catch (NumberFormatException e) {
					System.out.println("ERRO: Valor inválido.");
				}

			} else if (cmd.equalsIgnoreCase("setDelay")) {
				if (parts.length < 2) {
					System.out.println("Delay atual da CPU: " + hw.cpu.delayInstrucaoMs + " ms por instrução.");
					continue;
				}
				try {
					int val = Integer.parseInt(parts[1]);
					if (val < 0) {
						System.out.println("ERRO: Delay deve ser >= 0.");
					} else {
						hw.cpu.delayInstrucaoMs = val;
						System.out.println("Delay da CPU alterado para: " + val + " ms por instrução.");
					}
				} catch (NumberFormatException e) {
					System.out.println("ERRO: Valor inválido.");
				}

			} else if (cmd.equalsIgnoreCase("dump")) {
				if (parts.length < 2) {
					System.out.println("Uso: dump <id>");
					continue;
				}
				try {
					int id = Integer.parseInt(parts[1]);
					PCB pcb = so.gp.getProcesso(id);
					if (pcb == null) {
						System.out.println("ERRO: Processo ID " + id + " não encontrado.");
					} else {
						so.utils.dumpPCB(pcb);
					}
				} catch (NumberFormatException e) {
					System.out.println("ERRO: ID inválido.");
				}

			} else if (cmd.equalsIgnoreCase("dumpM")) {
				if (parts.length < 3) {
					System.out.println("Uso: dumpM <inicio> <fim>");
					continue;
				}
				try {
					int ini = Integer.parseInt(parts[1]);
					int fim = Integer.parseInt(parts[2]);
					so.utils.dump(ini, fim + 1);
				} catch (NumberFormatException e) {
					System.out.println("ERRO: Parâmetros inválidos.");
				}

			} else if (cmd.equalsIgnoreCase("traceOn")) {
				hw.cpu.setDebug(true);
				System.out.println("Modo trace ativado.");
			} else if (cmd.equalsIgnoreCase("traceOff")) {
				hw.cpu.setDebug(false);
				System.out.println("Modo trace desativado.");

			} else if (cmd.equalsIgnoreCase("keepMemOn")) {
				so.gp.keepMemOnFinish = true;
				System.out.println("Modo keepMemOn ativado: processos finalizados manterão seus quadros na RAM.");
			} else if (cmd.equalsIgnoreCase("keepMemOff")) {
				so.gp.keepMemOnFinish = false;
				System.out.println(
						"Modo keepMemOff ativado: processos finalizados liberarão seus quadros na RAM (salvando cópia no swap para dump).");

			} else if (cmd.equalsIgnoreCase("progs")) {
				System.out.println("Programas disponíveis para execução:");
				for (Program p : progs.progs) {
					int pags = (p.image.length + so.gm.tamPg - 1) / so.gm.tamPg;
					System.out.println(" - " + p.name + " (" + p.image.length + " palavras, " + pags + " páginas)");
				}

			} else if (cmd.equalsIgnoreCase("help") || cmd.equalsIgnoreCase("comandos") || cmd.equalsIgnoreCase("cmds")
					|| cmd.equalsIgnoreCase("?")) {
				System.out.println("==========================================================================");
				System.out.println("   LISTA DE COMANDOS DO SISTEMA OPERACIONAL:");
				System.out.println("     new <prog> [prog2...] : Cria e dispara processo(s) carregando a 1ª página");
				System.out.println("     in <val>              : Envia entrada <val> ao 1º processo aguardando IN");
				System.out.println("     in <pid> <val>        : Envia entrada <val> para o processo <pid>");
				System.out.println("     ps                    : Lista processos, estados, PC, page faults e tabelas");
				System.out.println("     pt [id]               : Exibe a Tabela de Páginas (todos ou de um PID)");
				System.out.println("     frames                : Exibe mapa de ocupação dos quadros da RAM");
				System.out.println("     dump <id>             : Exibe PCB, registradores e memória/swap do processo");
				System.out.println("     dumpM <ini> <fim>     : Exibe conteúdo da memória física entre <ini> e <fim>");
				System.out.println("     rm <id>               : Finaliza e remove processo liberando RAM e Swap");
				System.out.println("     setDelta <val>        : Altera o quantum (fatia de tempo) do escalonador");
				System.out.println("     setDelay <ms>         : Altera o tempo (ms) de execução de cada instrução");
				System.out.println("     traceOn / traceOff    : Ativa / desativa log de cada instrução na CPU");
				System.out.println("     keepMemOn / keepMemOff: Mantém ou libera quadros na RAM após término");
				System.out.println("     progs                 : Lista todos os programas disponíveis na imagem");
				System.out.println("     help / comandos       : Exibe esta lista de comandos e descrições");
				System.out.println("     exit                  : Encerra todas as threads e desliga o SO");
				System.out.println("==========================================================================");

			} else if (cmd.equalsIgnoreCase("exit")) {
				System.out.println("Encerrando o Sistema Operacional...");
				so.shutdown();
				break;

			} else {
				try {
					int val = Integer.parseInt(cmd);
					Integer targetPid = so.console.getPrimeiroPidEsperandoInput();
					if (targetPid != null) {
						so.console.enviaEntradaUsuario(targetPid, val);
						System.out.println("Entrada " + val + " enviada para o processo PID=" + targetPid + ".");
						continue;
					}
				} catch (NumberFormatException ignored) {
				}

				System.out.println("Comando desconhecido. Digite 'help' para ver os comandos disponíveis.");
			}
		}
		scanner.close();
	}

	public static void main(String args[]) {
		int tamMem = 128;
		if (args.length > 0) {
			try {
				tamMem = Integer.parseInt(args[0]);
			} catch (Exception ignored) {
			}
		}
		SistemaFinal s = new SistemaFinal(tamMem, 16, 64);
		s.shell();
	}

	public class Program {
		public String name;
		public Word[] image;

		public Program(String n, Word[] i) {
			name = n;
			image = i;
		}
	}

	public class Programs {

		public Program retrieveProgramObj(String pname) {
			for (Program p : progs) {
				if (p != null && p.name.equalsIgnoreCase(pname))
					return p;
			}
			return null;
		}

		public Word[] retrieveProgram(String pname) {
			Program p = retrieveProgramObj(pname);
			return (p != null) ? p.image : null;
		}

		public Program[] progs = {
				new Program("fatorial",
						new Word[] {
								new Word(Opcode.LDI, 0, -1, 7),
								new Word(Opcode.LDI, 1, -1, 1),
								new Word(Opcode.LDI, 6, -1, 1),
								new Word(Opcode.LDI, 7, -1, 8),
								new Word(Opcode.JMPIE, 7, 0, 0),
								new Word(Opcode.MULT, 1, 0, -1),
								new Word(Opcode.SUB, 0, 6, -1),
								new Word(Opcode.JMP, -1, -1, 4),
								new Word(Opcode.STD, 1, -1, 10),
								new Word(Opcode.STOP, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1)
						}),

				new Program("fatorialV2",
						new Word[] {
								new Word(Opcode.LDI, 0, -1, 5),
								new Word(Opcode.STD, 0, -1, 19),
								new Word(Opcode.LDD, 0, -1, 19),
								new Word(Opcode.LDI, 1, -1, -1),
								new Word(Opcode.LDI, 2, -1, 13),
								new Word(Opcode.JMPIL, 2, 0, -1),
								new Word(Opcode.LDI, 1, -1, 1),
								new Word(Opcode.LDI, 6, -1, 1),
								new Word(Opcode.LDI, 7, -1, 13),
								new Word(Opcode.JMPIE, 7, 0, 0),
								new Word(Opcode.MULT, 1, 0, -1),
								new Word(Opcode.SUB, 0, 6, -1),
								new Word(Opcode.JMP, -1, -1, 9),
								new Word(Opcode.STD, 1, -1, 18),
								new Word(Opcode.LDI, 8, -1, 2),
								new Word(Opcode.LDI, 9, -1, 18),
								new Word(Opcode.SYSCALL, -1, -1, -1),
								new Word(Opcode.STOP, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1)
						}),

				new Program("progMinimo",
						new Word[] {
								new Word(Opcode.LDI, 0, -1, 999),
								new Word(Opcode.STD, 0, -1, 8),
								new Word(Opcode.STD, 0, -1, 9),
								new Word(Opcode.STD, 0, -1, 10),
								new Word(Opcode.STD, 0, -1, 11),
								new Word(Opcode.STD, 0, -1, 12),
								new Word(Opcode.STOP, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1)
						}),

				new Program("fibonacci10",
						new Word[] {
								new Word(Opcode.LDI, 1, -1, 0),
								new Word(Opcode.STD, 1, -1, 20),
								new Word(Opcode.LDI, 2, -1, 1),
								new Word(Opcode.STD, 2, -1, 21),
								new Word(Opcode.LDI, 0, -1, 22),
								new Word(Opcode.LDI, 6, -1, 6),
								new Word(Opcode.LDI, 7, -1, 31),
								new Word(Opcode.LDI, 3, -1, 0),
								new Word(Opcode.ADD, 3, 1, -1),
								new Word(Opcode.LDI, 1, -1, 0),
								new Word(Opcode.ADD, 1, 2, -1),
								new Word(Opcode.ADD, 2, 3, -1),
								new Word(Opcode.STX, 0, 2, -1),
								new Word(Opcode.ADDI, 0, -1, 1),
								new Word(Opcode.SUB, 7, 0, -1),
								new Word(Opcode.JMPIG, 6, 7, -1),
								new Word(Opcode.STOP, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1)
						}),

				new Program("fibonacciREAD",
						new Word[] {
								new Word(Opcode.LDI, 8, -1, 1),
								new Word(Opcode.LDI, 9, -1, 55),
								new Word(Opcode.SYSCALL, -1, -1, -1),
								new Word(Opcode.LDD, 7, -1, 55),
								new Word(Opcode.LDI, 3, -1, 0),
								new Word(Opcode.ADD, 3, 7, -1),
								new Word(Opcode.LDI, 4, -1, 36),
								new Word(Opcode.LDI, 1, -1, -1),
								new Word(Opcode.STD, 1, -1, 41),
								new Word(Opcode.JMPIL, 4, 7, -1),
								new Word(Opcode.JMPIE, 4, 7, -1),
								new Word(Opcode.ADDI, 7, -1, 41),
								new Word(Opcode.LDI, 1, -1, 0),
								new Word(Opcode.STD, 1, -1, 41),
								new Word(Opcode.SUBI, 3, -1, 1),
								new Word(Opcode.JMPIE, 4, 3, -1),
								new Word(Opcode.ADDI, 3, -1, 1),
								new Word(Opcode.LDI, 2, -1, 1),
								new Word(Opcode.STD, 2, -1, 42),
								new Word(Opcode.SUBI, 3, -1, 2),
								new Word(Opcode.JMPIE, 4, 3, -1),
								new Word(Opcode.LDI, 0, -1, 43),
								new Word(Opcode.LDI, 6, -1, 25),
								new Word(Opcode.LDI, 5, -1, 0),
								new Word(Opcode.ADD, 5, 7, -1),
								new Word(Opcode.LDI, 7, -1, 0),
								new Word(Opcode.ADD, 7, 5, -1),
								new Word(Opcode.LDI, 3, -1, 0),
								new Word(Opcode.ADD, 3, 1, -1),
								new Word(Opcode.LDI, 1, -1, 0),
								new Word(Opcode.ADD, 1, 2, -1),
								new Word(Opcode.ADD, 2, 3, -1),
								new Word(Opcode.STX, 0, 2, -1),
								new Word(Opcode.ADDI, 0, -1, 1),
								new Word(Opcode.SUB, 7, 0, -1),
								new Word(Opcode.JMPIG, 6, 7, -1),
								new Word(Opcode.STOP, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1)
						}),

				new Program("ioLoop",
						new Word[] {
								new Word(Opcode.LDI, 8, -1, 1),
								new Word(Opcode.LDI, 9, -1, 10),
								new Word(Opcode.SYSCALL, -1, -1, -1),
								new Word(Opcode.LDD, 0, -1, 10),
								new Word(Opcode.ADDI, 0, -1, 100),
								new Word(Opcode.STD, 0, -1, 11),
								new Word(Opcode.LDI, 8, -1, 2),
								new Word(Opcode.LDI, 9, -1, 11),
								new Word(Opcode.SYSCALL, -1, -1, -1),
								new Word(Opcode.STOP, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1),
								new Word(Opcode.DATA, -1, -1, -1)
						}),

				new Program("PB", criaPB()),
				new Program("PC", criaPC())
		};

		private Word[] criaPB() {
			Word[] w = new Word[51];
			w[0] = new Word(Opcode.LDI, 0, -1, 7);
			w[1] = new Word(Opcode.STD, 0, -1, 50);
			w[2] = new Word(Opcode.LDD, 0, -1, 50);
			w[3] = new Word(Opcode.LDI, 1, -1, -1);
			w[4] = new Word(Opcode.LDI, 2, -1, 13);
			w[5] = new Word(Opcode.JMPIL, 2, 0, -1);
			w[6] = new Word(Opcode.LDI, 1, -1, 1);
			w[7] = new Word(Opcode.LDI, 6, -1, 1);
			w[8] = new Word(Opcode.LDI, 7, -1, 13);
			w[9] = new Word(Opcode.JMPIE, 7, 0, 0);
			w[10] = new Word(Opcode.MULT, 1, 0, -1);
			w[11] = new Word(Opcode.SUB, 0, 6, -1);
			w[12] = new Word(Opcode.JMP, -1, -1, 9);
			w[13] = new Word(Opcode.STD, 1, -1, 15);
			w[14] = new Word(Opcode.STOP, -1, -1, -1);
			for (int i = 15; i < 51; i++) {
				w[i] = new Word(Opcode.DATA, -1, -1, -1);
			}
			return w;
		}

		private Word[] criaPC() {
			Word[] w = new Word[100];
			w[0] = new Word(Opcode.LDI, 7, -1, 5);
			w[1] = new Word(Opcode.LDI, 6, -1, 5);
			w[2] = new Word(Opcode.LDI, 5, -1, 46);
			w[3] = new Word(Opcode.LDI, 4, -1, 47);
			w[4] = new Word(Opcode.LDI, 0, -1, 4);
			w[5] = new Word(Opcode.STD, 0, -1, 46);
			w[6] = new Word(Opcode.LDI, 0, -1, 3);
			w[7] = new Word(Opcode.STD, 0, -1, 47);
			w[8] = new Word(Opcode.LDI, 0, -1, 5);
			w[9] = new Word(Opcode.STD, 0, -1, 48);
			w[10] = new Word(Opcode.LDI, 0, -1, 1);
			w[11] = new Word(Opcode.STD, 0, -1, 49);
			w[12] = new Word(Opcode.LDI, 0, -1, 2);
			w[13] = new Word(Opcode.STD, 0, -1, 50);
			w[14] = new Word(Opcode.LDI, 3, -1, 25);
			w[15] = new Word(Opcode.STD, 3, -1, 99);
			w[16] = new Word(Opcode.LDI, 3, -1, 22);
			w[17] = new Word(Opcode.STD, 3, -1, 98);
			w[18] = new Word(Opcode.LDI, 3, -1, 38);
			w[19] = new Word(Opcode.STD, 3, -1, 97);
			w[20] = new Word(Opcode.LDI, 3, -1, 25);
			w[21] = new Word(Opcode.STD, 3, -1, 96);
			w[22] = new Word(Opcode.LDI, 6, -1, 0);
			w[23] = new Word(Opcode.ADD, 6, 7, -1);
			w[24] = new Word(Opcode.SUBI, 6, -1, 1);
			w[25] = new Word(Opcode.JMPIEM, -1, 6, 97);
			w[26] = new Word(Opcode.LDX, 0, 5, -1);
			w[27] = new Word(Opcode.LDX, 1, 4, -1);
			w[28] = new Word(Opcode.LDI, 2, -1, 0);
			w[29] = new Word(Opcode.ADD, 2, 0, -1);
			w[30] = new Word(Opcode.SUB, 2, 1, -1);
			w[31] = new Word(Opcode.ADDI, 4, -1, 1);
			w[32] = new Word(Opcode.SUBI, 6, -1, 1);
			w[33] = new Word(Opcode.JMPILM, -1, 2, 99);
			w[34] = new Word(Opcode.STX, 5, 1, -1);
			w[35] = new Word(Opcode.SUBI, 4, -1, 1);
			w[36] = new Word(Opcode.STX, 4, 0, -1);
			w[37] = new Word(Opcode.ADDI, 4, -1, 1);
			w[38] = new Word(Opcode.JMPIGM, -1, 6, 99);
			w[39] = new Word(Opcode.ADDI, 5, -1, 1);
			w[40] = new Word(Opcode.SUBI, 7, -1, 1);
			w[41] = new Word(Opcode.LDI, 4, -1, 0);
			w[42] = new Word(Opcode.ADD, 4, 5, -1);
			w[43] = new Word(Opcode.ADDI, 4, -1, 1);
			w[44] = new Word(Opcode.JMPIGM, -1, 7, 98);
			w[45] = new Word(Opcode.STOP, -1, -1, -1);
			for (int i = 46; i < 100; i++) {
				w[i] = new Word(Opcode.DATA, -1, -1, -1);
			}
			return w;
		}
	}
}