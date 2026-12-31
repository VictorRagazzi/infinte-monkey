package macaco;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Comandos /macaco: medem o mundo, rodam a simulação e mostram os acontecimentos no chat. */
public class MacacoInfinitoMod implements ModInitializer {

    // tipos de bloco que interessam na varredura
    static final int CHEIO = 0, VAZIO = 1, NEVE = 2, CAMADA_DE_NEVE = 3, ABOBORA = 4, MOLDURA = 5, MOLDURA_COM_OLHO = 6;

    static class Tarefa {
        int espera;          // em ticks, contados depois da tarefa anterior
        Runnable acao;
        Tarefa(int espera, Runnable acao) { this.espera = espera; this.acao = acao; }
    }

    static class Moldura {
        int x, y, z;
        boolean olho;
        String direcao;
    }

    MinecraftServer servidorAtual;
    Mundo mundo = new Mundo();
    Motor.Resultado ultimo;
    boolean simulando = false;
    Medicao medicao;              // /macaco medir em andamento, ou null

    Set<Long> chunksVarridos = new HashSet<>();
    ArrayDeque<int[]> chunksNaFila = new ArrayDeque<>();
    CommandSourceStack quemVarre;
    List<Moldura> molduras = new ArrayList<>();
    List<Moldura> portalEscolhido = new ArrayList<>();
    IdentityHashMap<BlockState, Integer> tipos = new IdentityHashMap<>();

    ArrayDeque<Tarefa> tarefas = new ArrayDeque<>();

    CommandSourceStack vigia;     // quem pediu /macaco vigiar, ou null
    Set<UUID> jaVistos = new HashSet<>();
    int contadorDoVigia = 0;

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, contexto, ambiente) -> dispatcher.register(comandos()));
        ServerTickEvents.END_SERVER_TICK.register(this::aCadaTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(servidor -> {
            if (medicao != null && servidor == servidorAtual) medicao.encerrar(true);
            medicao = null;
        });
    }

    // ------------------------------------------------------------------ comandos

    LiteralArgumentBuilder<CommandSourceStack> comandos() {
        LiteralArgumentBuilder<CommandSourceStack> raiz = LiteralArgumentBuilder.<CommandSourceStack>literal("macaco")
                .requires(soOperador())
                .executes(c -> executar(c.getSource(), "", this::ajuda));
        comando(raiz, "ajuda", this::ajuda);
        comando(raiz, "varrer", this::varrer);
        comando(raiz, "limpar", this::limpar);
        comando(raiz, "mundo", this::mostrarMundo);
        comando(raiz, "simular", this::simular);
        comando(raiz, "chance", this::chance);
        comando(raiz, "mobs", this::mobs);
        comando(raiz, "golens", this::golens);
        comando(raiz, "vigiar", this::vigiar);
        comando(raiz, "real", this::real);
        comando(raiz, "completarportal", this::completarPortal);
        comando(raiz, "aplicar", this::aplicar);
        comando(raiz, "medir", this::medir);
        return raiz;
    }

    interface Acao { void rodar(CommandSourceStack quem, String[] args) throws Exception; }

    void comando(LiteralArgumentBuilder<CommandSourceStack> raiz, String nome, Acao acao) {
        raiz.then(LiteralArgumentBuilder.<CommandSourceStack>literal(nome)
                .executes(c -> executar(c.getSource(), "", acao))
                .then(RequiredArgumentBuilder.<CommandSourceStack, String>argument("opcoes", textoLivre())
                        .executes(c -> executar(c.getSource(), c.getArgument("opcoes", String.class), acao))));
    }

    int executar(CommandSourceStack quem, String texto, Acao acao) {
        trocarDeServidor(quem.getServer());
        try {
            acao.rodar(quem, texto.isBlank() ? new String[0] : texto.trim().split("\\s+"));
            return 1;
        } catch (NumberFormatException e) {
            dizer(quem, "§cNúmero inválido. Veja /macaco ajuda");
        } catch (Exception e) {
            dizer(quem, "§c" + e.getMessage());
        }
        return 0;
    }

    void ajuda(CommandSourceStack quem, String[] a) {
        dizer(quem, "§e/macaco varrer [raio] §7ou §e[x z raio]§7: mede o mundo (raio em chunks). Pode repetir em lugares diferentes.");
        dizer(quem, "§e/macaco mundo§7: o que já foi medido.  §e/macaco limpar§7: esquece tudo.");
        dizer(quem, "§e/macaco simular 2bilhoes [renovavel|fechado]§7: passa os anos e mostra os acontecimentos.");
        dizer(quem, "§e/macaco chance 2bilhoes [fechado]§7: repete 1000 vezes e conta quantas zeraram.");
        dizer(quem, "§e/macaco aplicar§7: coloca no mundo o resultado da última simulação (faça backup).");
        dizer(quem, "§e/macaco completarportal§7: põe os 12 olhos no portal encontrado.");
        dizer(quem, "§e/macaco mobs [raio]§7: conta os mobs carregados.  §e/macaco golens§7: onde estão os bonecos de neve.");
        dizer(quem, "§e/macaco real [minutos]§7: acelera o jogo DE VERDADE.  §e/macaco vigiar§7: avisa quando nasce um boneco.");
        dizer(quem, "§e/macaco medir abobora|golem|creeper x z raio quantidade ticks§7 [monstros] [parados] [enxuto]: mede dentro do jogo.  §e/macaco medir parar§7.");
        dizer(quem, "§7monstros (só golem) solta monstros; parados não mantém os mobs ativos; §cenxuto APAGA os animais e mobs da área§7 e desliga o random tick.");
    }

    // ------------------------------------------------------------------ medir o mundo

    void varrer(CommandSourceStack quem, String[] a) {
        if (!chunksNaFila.isEmpty()) throw new IllegalStateException("Já estou varrendo. Faltam " + chunksNaFila.size() + " chunks.");
        Vec3 pos = quem.getPosition();
        int x = (int) Math.floor(pos.x), z = (int) Math.floor(pos.z), raio = 8;
        if (a.length == 1) raio = Integer.parseInt(a[0]);
        if (a.length == 3) { x = Integer.parseInt(a[0]); z = Integer.parseInt(a[1]); raio = Integer.parseInt(a[2]); }
        if (a.length == 2 || a.length > 3) throw new IllegalArgumentException("Use /macaco varrer [raio] ou /macaco varrer x z raio");
        if (raio < 0 || raio > 32) throw new IllegalArgumentException("O raio vai de 0 a 32 chunks");
        for (int cx = (x >> 4) - raio; cx <= (x >> 4) + raio; cx++)
            for (int cz = (z >> 4) - raio; cz <= (z >> 4) + raio; cz++)
                if (chunksVarridos.add(chave(cx, cz))) chunksNaFila.add(new int[]{cx, cz});
        if (chunksNaFila.isEmpty()) throw new IllegalStateException("Essa área já foi varrida.");
        quemVarre = quem;
        dizer(quem, "§7Varrendo " + chunksNaFila.size() + " chunks do mundo normal (os que não existem serão gerados)...");
    }

    static long chave(int cx, int cz) { return ((long) cx << 32) | (cz & 0xffffffffL); }

    int tipo(BlockState estado) {
        Integer t = tipos.get(estado);
        if (t == null) {
            String nome = estado.toString();    // ex.: Block{minecraft:end_portal_frame}[eye=true,facing=north]
            if (estado.isAir()) t = VAZIO;
            else if (nome.contains("minecraft:snow_block")) t = NEVE;
            else if (nome.contains("{minecraft:snow}")) t = CAMADA_DE_NEVE;
            else if (nome.contains("minecraft:carved_pumpkin")) t = ABOBORA;
            else if (nome.contains("minecraft:end_portal_frame")) t = nome.contains("eye=true") ? MOLDURA_COM_OLHO : MOLDURA;
            else if (nome.contains("_leaves") || nome.contains("minecraft:water")) t = VAZIO;
            else t = CHEIO;
            tipos.put(estado, t);
        }
        return t;
    }

    void varrerChunk(ServerLevel nivel, int cx, int cz) {
        nivel.getChunk(cx, cz);                 // carrega, ou gera se ainda não existir
        int pilhas = 0;
        int[] exemplo = null;
        for (int x = cx * 16; x < cx * 16 + 16; x++) {
            for (int z = cz * 16; z < cz * 16 + 16; z++) {
                int anterior = CHEIO, antesDoAnterior = CHEIO;
                for (int y = nivel.getMinY(); y <= nivel.getMaxY(); y++) {
                    BlockState estado = nivel.getBlockState(new BlockPos(x, y, z));
                    int t = tipo(estado);
                    boolean duasNeves = anterior == NEVE && antesDoAnterior == NEVE;
                    if (duasNeves && estado.isAir()) {
                        pilhas++;
                        exemplo = new int[]{x, y - 2, z};
                    }
                    if (duasNeves && t == CAMADA_DE_NEVE) mundo.nevesCobertas++;
                    if (t == ABOBORA) mundo.aboboras.add(new int[]{x, y, z});
                    if (t == MOLDURA || t == MOLDURA_COM_OLHO) {
                        Moldura m = new Moldura();
                        m.x = x; m.y = y; m.z = z;
                        m.olho = t == MOLDURA_COM_OLHO;
                        String nome = estado.toString();
                        m.direcao = nome.contains("north") ? "north" : nome.contains("south") ? "south" : nome.contains("west") ? "west" : "east";
                        molduras.add(m);
                    }
                    antesDoAnterior = anterior;
                    anterior = t;
                }
            }
        }
        mundo.terreno.add(medirTerreno(nivel, cx, cz));
        if (pilhas > 0) mundo.neves.add(new Mundo.Neve(exemplo[0], exemplo[1], exemplo[2], pilhas));
        mundo.colunasVarridas += 256;
    }

    /** Olha 16 colunas do chunk (4x4), na superfície: o tempo que faz ali e se é água. */
    Mundo.Terreno medirTerreno(ServerLevel nivel, int cx, int cz) {
        int[] votos = new int[Mundo.Tipo.values().length];
        int agua = 0;
        for (int x = cx * 16 + 2; x < cx * 16 + 16; x += 4) {
            for (int z = cz * 16 + 2; z < cz * 16 + 16; z += 4) {
                int y = nivel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);    // primeiro espaço livre
                BlockPos pos = new BlockPos(x, y, z);
                Mundo.Tipo tipo;
                // a mesma pergunta que o boneco de neve faz a cada tick
                if (nivel.environmentAttributes().getValue(EnvironmentAttributes.SNOW_GOLEM_MELTS, new Vec3(x + 0.5, y, z + 0.5))) tipo = Mundo.Tipo.QUENTE;
                else tipo = switch (nivel.getBiome(pos).value().getPrecipitationAt(pos, nivel.getSeaLevel())) {
                    case SNOW -> Mundo.Tipo.NEVE;
                    case RAIN -> Mundo.Tipo.CHUVA;
                    case NONE -> Mundo.Tipo.SECO;
                };
                votos[tipo.ordinal()]++;
                if (nivel.getBlockState(new BlockPos(x, y - 1, z)).toString().contains("minecraft:water")) agua++;
            }
        }
        int maior = 0;
        for (int i = 1; i < votos.length; i++) if (votos[i] > votos[maior]) maior = i;
        return new Mundo.Terreno(cx, cz, Mundo.Tipo.values()[maior], agua / 16.0);
    }

    /** Entre os portais achados, fica com o que tem mais olhos. Um portal são 12 molduras em volta de 3x3. */
    void escolherPortal(ServerLevel nivel) {
        portalEscolhido = new ArrayList<>();
        int melhorOlhos = -1;
        for (Moldura inicio : molduras) {
            List<Moldura> grupo = new ArrayList<>();
            int olhos = 0;
            for (Moldura m : molduras) {
                if (m.y != inicio.y || Math.abs(m.x - inicio.x) > 4 || Math.abs(m.z - inicio.z) > 4) continue;
                grupo.add(m);
                if (m.olho) olhos++;
            }
            if (grupo.size() == 12 && olhos > melhorOlhos) { melhorOlhos = olhos; portalEscolhido = grupo; }
        }
        if (portalEscolhido.isEmpty()) return;
        int somaX = 0, somaZ = 0;
        for (Moldura m : portalEscolhido) { somaX += m.x; somaZ += m.z; }
        mundo.temPortal = true;
        mundo.portalX = Math.floorDiv(somaX, 12);
        mundo.portalY = portalEscolhido.get(0).y;
        mundo.portalZ = Math.floorDiv(somaZ, 12);
        mundo.olhos = melhorOlhos;
        mundo.blocosAcimaDoPortal = blocosAcima(nivel);
    }

    /** Menor quantidade de blocos sólidos entre a sala do portal e o céu, procurando até 8 blocos para cada lado. */
    int blocosAcima(ServerLevel nivel) {
        int menor = Integer.MAX_VALUE;
        for (int x = mundo.portalX - 8; x <= mundo.portalX + 8; x++) {
            for (int z = mundo.portalZ - 8; z <= mundo.portalZ + 8; z++) {
                nivel.getChunk(x >> 4, z >> 4);
                int solidos = 0;
                for (int y = mundo.portalY + 2; y <= nivel.getMaxY(); y++) {
                    int t = tipo(nivel.getBlockState(new BlockPos(x, y, z)));
                    if (t != VAZIO && t != CAMADA_DE_NEVE) solidos++;
                }
                menor = Math.min(menor, solidos);
            }
        }
        return menor;
    }

    void limpar(CommandSourceStack quem, String[] a) {
        esquecer();
        dizer(quem, "§7Esqueci o que tinha medido.");
    }

    void esquecer() {
        mundo = new Mundo();
        ultimo = null;
        chunksVarridos.clear();
        chunksNaFila.clear();
        molduras.clear();
        portalEscolhido = new ArrayList<>();
        tarefas.clear();
    }

    void mostrarMundo(CommandSourceStack quem, String[] a) {
        if (mundo.colunasVarridas == 0) throw new IllegalStateException("Nada medido ainda. Use /macaco varrer");
        long pilhas = 0;
        for (Mundo.Neve n : mundo.neves) pilhas += n.quantidade;
        dizer(quem, "§eÁrea medida: §f" + mundo.colunasVarridas / 256 + " chunks");
        dizer(quem, "§eAbóboras esculpidas: §f" + mundo.aboboras.size() + (mundo.aboboras.isEmpty() ? "" : " (a primeira em " + texto(mundo.aboboras.get(0)) + ")"));
        dizer(quem, "§ePilhas de neve prontas: §f" + pilhas + " §7(mais " + mundo.nevesCobertas + " tampadas por camada de neve)");
        dizer(quem, "§ePortal do End: §f" + (mundo.temPortal
                ? mundo.olhos + "/12 olhos em " + mundo.portalX + " " + mundo.portalY + " " + mundo.portalZ + ", " + mundo.blocosAcimaDoPortal + " blocos até a superfície"
                : "não encontrado"));
        int[] porTipo = new int[Mundo.Tipo.values().length];
        for (Mundo.Terreno t : mundo.terreno) porTipo[t.tipo.ordinal()]++;
        dizer(quem, "§eTerreno (chunks): §f" + porTipo[Mundo.Tipo.NEVE.ordinal()] + " neve, " + porTipo[Mundo.Tipo.CHUVA.ordinal()] + " chuva, "
                + porTipo[Mundo.Tipo.SECO.ordinal()] + " seco, " + porTipo[Mundo.Tipo.QUENTE.ordinal()] + " quente");
    }

    // ------------------------------------------------------------------ simular

    Parametros lerParametros() throws IOException {
        return Parametros.ler(FabricLoader.getInstance().getConfigDir().resolve("macaco-infinito.properties"));
    }

    boolean lerModo(String[] a) {
        if (a.length < 1 || a.length > 2) throw new IllegalArgumentException("Diga quantos anos. Exemplo: /macaco simular 2bilhoes");
        if (a.length == 1 || a[1].equals("renovavel")) return true;
        if (a[1].equals("fechado")) return false;
        throw new IllegalArgumentException("O modo é renovavel ou fechado");
    }

    void simular(CommandSourceStack quem, String[] a) throws IOException {
        boolean renovavel = lerModo(a);
        double anos = Terminal.lerAnos(a[0]);
        Parametros p = lerParametros();
        long semente = System.nanoTime();
        emOutraThread(quem, m -> {
            Motor.Resultado r = Motor.simular(m, p, anos, renovavel, semente);
            Path arquivo = gravar(m, r, semente);
            quem.getServer().execute(() -> {
                if (quem.getServer() != servidorAtual) return;
                ultimo = r;
                narrar(quem, r, arquivo);
            });
        });
    }

    void chance(CommandSourceStack quem, String[] a) throws IOException {
        boolean renovavel = lerModo(a);
        double anos = Terminal.lerAnos(a[0]);
        Parametros p = lerParametros();
        emOutraThread(quem, m -> {
            String texto = Terminal.chance(m, p, anos, renovavel, System.nanoTime(), 1000);
            quem.getServer().execute(() -> dizer(quem, "§a" + texto));
        });
    }

    interface Trabalho { void fazer(Mundo m) throws Exception; }

    /** A conta roda fora do servidor para o jogo não travar. */
    void emOutraThread(CommandSourceStack quem, Trabalho trabalho) {
        if (mundo.colunasVarridas == 0) throw new IllegalStateException("Primeiro meça o mundo: /macaco varrer");
        if (!chunksNaFila.isEmpty()) throw new IllegalStateException("Espere a varredura terminar.");
        if (simulando) throw new IllegalStateException("Já tem uma simulação rodando.");
        simulando = true;
        Mundo m = mundo;
        Thread t = new Thread(() -> {
            try { trabalho.fazer(m); }
            catch (Throwable e) { quem.getServer().execute(() -> dizer(quem, "§cA simulação falhou: " + e)); }
            finally { quem.getServer().execute(() -> simulando = false); }
        }, "macaco-infinito");
        t.setDaemon(true);
        t.start();
    }

    Path gravar(Mundo m, Motor.Resultado r, long semente) throws IOException {
        Path pasta = FabricLoader.getInstance().getGameDir().resolve("macaco-infinito");
        Files.createDirectories(pasta);
        m.salvar(pasta.resolve("mundo.txt"));
        List<String> linhas = new ArrayList<>();
        linhas.add("Semente da simulação: " + semente);
        for (String aviso : r.avisos) linhas.add("! " + aviso);
        for (Motor.Evento e : r.eventos) linhas.add(e.toString());
        linhas.add("");
        linhas.addAll(Motor.relatorio(r));
        Path arquivo = pasta.resolve("simulacao-" + semente + ".txt");
        Files.write(arquivo, linhas);
        return arquivo;
    }

    /** Mostra os acontecimentos aos poucos no chat, como se o tempo estivesse passando. */
    void narrar(CommandSourceStack quem, Motor.Resultado r, Path arquivo) {
        for (String aviso : r.avisos) dizer(quem, "§6! " + aviso);
        int total = r.eventos.size();
        for (int i = 0; i < total; i++) {
            if (total > 40 && i == 30) {
                int pulados = total - 40;
                tarefas.add(new Tarefa(10, () -> dizer(quem, "§7... mais " + pulados + " acontecimentos (todos estão no arquivo) ...")));
                i = total - 10;
            }
            String linha = r.eventos.get(i).toString();
            tarefas.add(new Tarefa(10, () -> dizer(quem, "§b" + linha)));
        }
        tarefas.add(new Tarefa(10, () -> {
            for (String linha : Motor.relatorio(r)) dizer(quem, (r.zerou ? "§a" : "§f") + linha);
            dizer(quem, "§7Registro completo: " + arquivo);
        }));
    }

    // ------------------------------------------------------------------ medir dentro do jogo

    void medir(CommandSourceStack quem, String[] a) throws IOException {
        if (a.length == 1 && a[0].equals("parar")) {
            if (medicao == null) throw new IllegalStateException("Nenhuma medição rodando.");
            medicao.encerrar(false);
            medicao = null;
            dizer(quem, "§7Medição parada.");
            return;
        }
        String uso = "Use /macaco medir abobora|golem|creeper x z raio quantidade ticks [monstros] [parados] [enxuto], ou /macaco medir parar";
        if (a.length < 6 || !(a[0].equals("abobora") || a[0].equals("golem") || a[0].equals("creeper"))) throw new IllegalArgumentException(uso);
        boolean monstros = false, parados = false, enxuto = false;
        for (int i = 6; i < a.length; i++) {
            if (a[i].equals("monstros") && a[0].equals("golem")) monstros = true;
            else if (a[i].equals("parados")) parados = true;
            else if (a[i].equals("enxuto")) enxuto = true;
            else throw new IllegalArgumentException(uso);
        }
        if (medicao != null) throw new IllegalStateException("Já tem uma medição rodando. Pare com /macaco medir parar");
        Medicao.Pedido pedido = new Medicao.Pedido(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]),
                Integer.parseInt(a[4]), Long.parseLong(a[5]), parados, enxuto);
        Medicao nova = switch (a[0]) {
            case "abobora" -> new MedicaoAbobora(quem, pedido);
            case "golem" -> new MedicaoGolem(quem, pedido, lerParametros(), monstros);
            default -> new MedicaoCreeper(quem, pedido, lerParametros());
        };
        medicao = nova.iniciar();
    }

    // ------------------------------------------------------------------ mobs de verdade

    void mobs(CommandSourceStack quem, String[] a) {
        double raio = a.length > 0 ? Double.parseDouble(a[0]) : Double.POSITIVE_INFINITY;
        Vec3 p = quem.getPosition();
        Map<String, Integer> contagem = new HashMap<>();
        int total = 0;
        for (Entity e : quem.getLevel().getAllEntities()) {
            if (!(e instanceof LivingEntity)) continue;
            double dx = e.getX() - p.x, dy = e.getY() - p.y, dz = e.getZ() - p.z;
            if (dx * dx + dy * dy + dz * dz > raio * raio) continue;
            contagem.merge(nome(e), 1, Integer::sum);
            total++;
        }
        List<String> nomes = new ArrayList<>(contagem.keySet());
        nomes.sort((n1, n2) -> contagem.get(n2) - contagem.get(n1));
        dizer(quem, "§e" + total + " mobs " + (a.length > 0 ? "até " + a[0] + " blocos" : "nos chunks carregados") + ":");
        for (String n : nomes) dizer(quem, "§f" + contagem.get(n) + "x §7" + n);
    }

    void golens(CommandSourceStack quem, String[] a) {
        int total = 0;
        for (Entity e : quem.getLevel().getAllEntities()) {
            if (!nome(e).equals("snow_golem")) continue;
            total++;
            if (total <= 20) dizer(quem, "§fBoneco de neve em " + texto(posicao(e)));
        }
        dizer(quem, "§e" + total + " bonecos de neve nos chunks carregados desta dimensão.");
    }

    void vigiar(CommandSourceStack quem, String[] a) {
        if (vigia != null) {
            vigia = null;
            dizer(quem, "§7Parei de vigiar.");
            return;
        }
        ligarVigia(quem);
        dizer(quem, "§7Vigiando. Aviso quando um Enderman pegar uma abóbora ou nascer um boneco. Repita para parar.");
    }

    void ligarVigia(CommandSourceStack quem) {
        vigia = null;
        jaVistos.clear();
        olharMobs(quem.getServer());    // marca os que já existem, sem avisar
        vigia = quem;
    }

    void olharMobs(MinecraftServer servidor) {
        for (ServerLevel nivel : servidor.getAllLevels()) {
            for (Entity e : nivel.getAllEntities()) {
                String aviso = null;
                if (nome(e).equals("snow_golem")) aviso = "§aNasceu um boneco de neve em ";
                if (e instanceof Enderman enderman && enderman.getCarriedBlock() != null && tipo(enderman.getCarriedBlock()) == ABOBORA)
                    aviso = "§6Um Enderman está carregando uma abóbora esculpida em ";
                if (aviso != null && jaVistos.add(e.getUUID()) && vigia != null) dizer(vigia, aviso + texto(posicao(e)));
            }
        }
    }

    /** Usa o /tick sprint do próprio jogo: todos os ticks acontecem de verdade, o mais rápido que o PC aguentar. */
    void real(CommandSourceStack quem, String[] a) {
        int minutos = a.length > 0 ? Integer.parseInt(a[0]) : 20;
        if (minutos < 1 || minutos > 1000000) throw new IllegalArgumentException("Use de 1 a 1000000 minutos de jogo");
        ligarVigia(quem);
        comandoDoJogo(quem.getServer(), "tick sprint " + (long) minutos * 1200 + "t");
        dizer(quem, "§7Acelerando " + minutos + " minutos de jogo. Fique parado aqui: mob só nasce perto de jogador. Para parar: /tick sprint stop");
    }

    // ------------------------------------------------------------------ mexer no mundo

    void completarPortal(CommandSourceStack quem, String[] a) {
        if (portalEscolhido.isEmpty()) throw new IllegalStateException("Nenhum portal medido. Vá até a fortaleza (/locate structure minecraft:stronghold) e use /macaco varrer");
        MinecraftServer s = quem.getServer();
        s.overworld().getChunk(mundo.portalX >> 4, mundo.portalZ >> 4);
        for (Moldura m : portalEscolhido) {
            s.overworld().getChunk(m.x >> 4, m.z >> 4);
            noMundo(s, "setblock " + m.x + " " + m.y + " " + m.z + " minecraft:end_portal_frame[eye=true,facing=" + m.direcao + "]");
            m.olho = true;
        }
        int x = mundo.portalX, y = mundo.portalY, z = mundo.portalZ;
        noMundo(s, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:end_portal");
        mundo.olhos = 12;
        dizer(quem, "§aPortal completo em " + x + " " + y + " " + z + ".");
    }

    void aplicar(CommandSourceStack quem, String[] a) {
        if (ultimo == null) throw new IllegalStateException("Rode /macaco simular antes.");
        if (a.length == 0 || !a[0].equals("confirmar"))
            throw new IllegalArgumentException("Isso muda o mundo de verdade (abre o caminho do portal, tira cristais, mata o dragão) e não tem desfazer. Faça backup e use /macaco aplicar confirmar");
        Motor.Resultado r = ultimo;
        ultimo = null;                                   // evita aplicar duas vezes
        MinecraftServer s = quem.getServer();

        for (int[] g : r.golensVivos) {
            s.overworld().getChunk(g[0] >> 4, g[2] >> 4);
            noMundo(s, "setblock " + g[0] + " " + g[1] + " " + g[2] + " minecraft:air");
            noMundo(s, "setblock " + g[0] + " " + (g[1] + 1) + " " + g[2] + " minecraft:air");
            noMundo(s, "summon minecraft:snow_golem " + g[0] + " " + g[1] + " " + g[2]);
        }
        dizer(quem, "§a" + r.golensVivos.size() + " bonecos de neve colocados no mundo.");

        if (r.caminhoAberto && r.explosoesNoCaminho > 0) {
            int x = mundo.portalX, z = mundo.portalZ;
            for (int cx = (x - 1) >> 4; cx <= (x + 1) >> 4; cx++)
                for (int cz = (z - 1) >> 4; cz <= (z + 1) >> 4; cz++) s.overworld().getChunk(cx, cz);
            noMundo(s, "fill " + (x - 1) + " " + (mundo.portalY + 1) + " " + (z - 1) + " " + (x + 1) + " " + s.overworld().getMaxY() + " " + (z + 1) + " minecraft:air");
            dizer(quem, "§aPoço aberto até o portal em " + x + " " + z + ".");
        }

        if (r.cristais == mundo.cristais && r.golensNoEnd == 0 && r.vidaDragao == mundo.vidaDragao) return;
        // O End precisa estar carregado. Pedimos os chunks e esperamos 5 segundos.
        noEnd(s, "forceload add -64 -64 64 64");
        dizer(quem, "§7Carregando o End...");
        tarefas.add(new Tarefa(100, () -> {
            Entity dragao = null;
            int cristais = 0;
            for (ServerLevel nivel : s.getAllLevels()) {
                if (nivel.dimension() != Level.END) continue;
                for (Entity e : nivel.getAllEntities()) {
                    if (nome(e).equals("ender_dragon")) dragao = e;
                    if (nome(e).equals("end_crystal")) cristais++;
                }
            }
            if (dragao == null) {
                dizer(quem, "§cNão há dragão no End. Ele só aparece depois que um jogador entra lá uma vez. Entre, volte, simule e aplique de novo.");
            } else {
                int tirar = cristais - r.cristais;
                if (tirar > 0) noEnd(s, "kill @e[type=minecraft:end_crystal,limit=" + tirar + ",sort=random]");
                for (int i = 0; i < Math.min(50, r.golensNoEnd); i++) noEnd(s, "summon minecraft:snow_golem 100 50 0");
                if (r.vidaDragao <= 0) noEnd(s, "kill @e[type=minecraft:ender_dragon]");
                else noEnd(s, "data modify entity @e[type=minecraft:ender_dragon,limit=1] Health set value " + (float) r.vidaDragao + "f");
                dizer(quem, "§aEnd atualizado: " + r.cristais + " cristais, " + (r.vidaDragao <= 0 ? "dragão morto." : "dragão com " + Motor.numero(r.vidaDragao) + " de vida."));
            }
            noEnd(s, "forceload remove -64 -64 64 64");
        }));
    }

    void noMundo(MinecraftServer s, String comando) { comandoDoJogo(s, "execute in minecraft:overworld run " + comando); }
    void noEnd(MinecraftServer s, String comando) { comandoDoJogo(s, "execute in minecraft:the_end run " + comando); }
    void comandoDoJogo(MinecraftServer s, String comando) { s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), comando); }

    // ------------------------------------------------------------------ a cada tick

    void trocarDeServidor(MinecraftServer servidor) {
        if (servidor == servidorAtual) return;
        servidorAtual = servidor;      // abriu outro mundo: nada do anterior vale
        esquecer();
        vigia = null;
        simulando = false;
        medicao = null;
    }

    void aCadaTick(MinecraftServer servidor) {
        trocarDeServidor(servidor);

        if (!chunksNaFila.isEmpty()) {
            long limite = System.nanoTime() + 30_000_000;     // no máximo uns 30 ms por tick
            while (!chunksNaFila.isEmpty() && System.nanoTime() < limite) {
                int[] c = chunksNaFila.poll();
                varrerChunk(servidor.overworld(), c[0], c[1]);
                if (chunksNaFila.size() % 200 == 0 && !chunksNaFila.isEmpty()) dizer(quemVarre, "§7Faltam " + chunksNaFila.size() + " chunks...");
            }
            if (chunksNaFila.isEmpty()) {
                escolherPortal(servidor.overworld());
                dizer(quemVarre, "§aVarredura pronta.");
                mostrarMundo(quemVarre, new String[0]);
            }
        }

        if (medicao != null) {
            medicao.aCadaTick();
            if (medicao.acabou) medicao = null;
        }

        if (!tarefas.isEmpty() && --tarefas.peek().espera <= 0) tarefas.poll().acao.run();

        if (vigia != null && ++contadorDoVigia % 20 == 0) olharMobs(servidor);
    }

    // ------------------------------------------------------------------ utilidades

    static void dizer(CommandSourceStack quem, String texto) { quem.sendSystemMessage(Component.literal(texto)); }

    static String nome(Entity e) { return EntityType.getKey(e.getType()).toString().replace("minecraft:", ""); }

    static int[] posicao(Entity e) { return new int[]{(int) Math.floor(e.getX()), (int) Math.floor(e.getY()), (int) Math.floor(e.getZ())}; }

    static String texto(int[] p) { return p[0] + " " + p[1] + " " + p[2]; }

    // Estas duas peças mudaram de tipo na 26.4. São chamadas pelo nome para o mod não depender do tipo exato.

    @SuppressWarnings("unchecked")
    static ArgumentType<String> textoLivre() {
        try {
            return (ArgumentType<String>) Class.forName("net.minecraft.commands.arguments.StringArgument").getMethod("greedyString").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Macaco Infinito: esta versão do Minecraft não é compatível (precisa da 26.4.x)", e);
        }
    }

    @SuppressWarnings("unchecked")
    static Predicate<CommandSourceStack> soOperador() {
        try {
            Object nivel = Class.forName("net.minecraft.commands.CommandPermissionLevels").getField("LEVEL_GAMEMASTERS").get(null);
            for (java.lang.reflect.Method m : Class.forName("net.minecraft.commands.Commands").getMethods())
                if (m.getName().equals("hasPermission") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(nivel))
                    return (Predicate<CommandSourceStack>) m.invoke(null, nivel);
            throw new NoSuchMethodException("Commands.hasPermission");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Macaco Infinito: esta versão do Minecraft não é compatível (precisa da 26.4.x)", e);
        }
    }
}
