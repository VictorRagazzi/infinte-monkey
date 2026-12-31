package macaco;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * O que os três /macaco medir têm em comum: segurar os chunks, acelerar o jogo, achar terra firme,
 * manter os mobs ativos, gravar os arquivos e limpar tudo no fim.
 */
abstract class Medicao {

    static final String MARCA = "macaco_medicao";       // para apagar sobras: /kill @e[tag=macaco_medicao]
    static final long SEMENTE = 20261231;               // dos lugares onde os mobs nascem
    static final int RAIO_MAXIMO = 24, MOBS_MAXIMO = 300;
    private static final long ESPERA_MAXIMA_EM_NANOS = 300_000_000_000L;
    static final Logger LOG = LoggerFactory.getLogger("macaco-infinito");

    /** O que o comando pediu. parados = não zera o tempo sem ação; enxuto = sem random tick e sem outros mobs. */
    record Pedido(int x, int z, int raio, int quantos, long ticks, boolean parados, boolean enxuto) { }

    final MinecraftServer servidor;
    final ServerLevel nivel;
    final CommandSourceStack quem;
    final Pedido pedido;
    final SplittableRandom sorteio = new SplittableRandom(SEMENTE);

    private final ArrayDeque<int[]> fila = new ArrayDeque<>();
    private final List<int[]> area = new ArrayList<>();
    private final List<int[]> forcadosPorMim = new ArrayList<>();   // só estes são soltos no fim
    private final List<BufferedWriter> abertos = new ArrayList<>();

    Path csv;
    private Path txt;
    private BufferedWriter saida;

    long medidos, comChuva;
    private long comecouEm;
    private final long pedidoEm = System.nanoTime();
    private Integer randomTickAntes;          // só no modo enxuto, depois que começa a contar
    boolean medindo, acabou;

    Medicao(CommandSourceStack quem, Pedido pedido) {
        if (pedido.raio() < 2 || pedido.raio() > RAIO_MAXIMO) throw new IllegalArgumentException("O raio da medição vai de 2 a " + RAIO_MAXIMO + " chunks");
        if (pedido.quantos() < 1 || pedido.quantos() > MOBS_MAXIMO) throw new IllegalArgumentException("Use de 1 a " + MOBS_MAXIMO + " " + plural());
        if (pedido.ticks() < 1 || pedido.ticks() > 1_000_000_000) throw new IllegalArgumentException("Use de 1 a 1000000000 ticks");
        this.quem = quem;
        this.pedido = pedido;
        this.servidor = quem.getServer();
        this.nivel = servidor.overworld();
        for (int cx = (pedido.x() >> 4) - pedido.raio(); cx <= (pedido.x() >> 4) + pedido.raio(); cx++)
            for (int cz = (pedido.z() >> 4) - pedido.raio(); cz <= (pedido.z() >> 4) + pedido.raio(); cz++) area.add(new int[]{cx, cz});
        fila.addAll(area);
    }

    // ------------------------------------------------------------------ o que cada teste define

    abstract String nome();                       // começo do nome dos arquivos
    abstract String plural();                     // "endermans" ou "golens"
    abstract String colunas();                    // cabeçalho do CSV
    void cabecalho() { }                          // linhas # só deste teste
    void abrirExtras(String base) throws IOException { }
    abstract void completar();                    // repõe os mobs que faltam
    abstract boolean temAlguem();                 // algum dos mobs principais está no ar?
    abstract void observar(boolean chovendo);     // uma vez por tick medido
    abstract Iterable<? extends Mob> rastreados();
    abstract void terminarTudo(boolean chovendo); // anota os incompletos e apaga os mobs
    abstract Supplier<List<String>> resumo(double ticksPorSegundo);   // copia os dados; a conta pode rodar em outra thread

    void exigirDificuldade() {
        if (nivel.getDifficulty() == Difficulty.PEACEFUL) throw new IllegalStateException("No pacífico não existem monstros. Mude a dificuldade.");
    }

    void exigirMobGriefing() {
        if (!nivel.getGameRules().get(GameRules.MOB_GRIEFING)) throw new IllegalStateException("Com mobGriefing desligado os mobs não mexem em blocos. Ligue a regra.");
    }

    // ------------------------------------------------------------------ começo, meio e fim

    Medicao iniciar() throws IOException {
        Path pasta = FabricLoader.getInstance().getGameDir().resolve("macaco-infinito").resolve("medicoes");
        Files.createDirectories(pasta);
        String base = nome() + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        String livre = base;
        for (int n = 2; saida == null; n++) {
            csv = pasta.resolve(livre + ".csv");
            try { saida = criar(csv); }
            catch (FileAlreadyExistsException e) { livre = base + "-" + n; }
        }
        txt = pasta.resolve(livre + ".txt");
        escrever("# x=" + pedido.x() + " z=" + pedido.z() + " raio=" + pedido.raio() + " " + plural() + "=" + pedido.quantos() + " ticks=" + pedido.ticks() + " semente=" + SEMENTE);
        escrever("# mobsAtivos=" + !pedido.parados());
        escrever("# enxuto=" + pedido.enxuto());
        cabecalho();
        escrever(colunas());
        abrirExtras(pasta.resolve(livre).toString());

        // Sem jogador o servidor vazio para de dar ticks depois de um tempo. O sprint mantém acordado enquanto carrega.
        servidor.tickRateManager().requestGameToSprint(Integer.MAX_VALUE / 2);
        MacacoInfinitoMod.dizer(quem, "§7Medição pedida: carregando " + area.size() + " chunks. Resultado em " + csv);
        return this;
    }

    /** Cria um arquivo novo: nunca sobrescreve. Fica aberto até o fim da medição. */
    BufferedWriter criar(Path arquivo) throws IOException {
        BufferedWriter w = Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        abertos.add(w);
        return w;
    }

    void aCadaTick() {
        if (!medindo) { carregar(); return; }
        medidos++;
        boolean chovendo = nivel.isRaining();
        if (chovendo) comChuva++;
        observar(chovendo);
        if (medidos >= pedido.ticks()) { encerrar(false); return; }
        if (!servidor.tickRateManager().isSprinting()) servidor.tickRateManager().requestGameToSprint((int) (pedido.ticks() - medidos));
        completar();
        ativar();
        if (medidos % 200 == 0) descarregarArquivos();
    }

    /**
     * "Jogador perto de tudo": sem jogador por perto o tempo sem ação só cresce e, passando de 100,
     * o mob para de passear. Zerar a cada tick deixa todos ativos.
     */
    private void ativar() {
        if (pedido.parados()) return;
        for (Mob mob : rastreados()) mob.setNoActionTime(0);
    }

    /** Segura os chunks aos poucos e só começa quando todos estiverem movendo entidades. */
    private void carregar() {
        long limite = System.nanoTime() + 30_000_000;
        while (!fila.isEmpty() && System.nanoTime() < limite) {
            int[] c = fila.poll();
            if (nivel.setChunkForced(c[0], c[1], true)) forcadosPorMim.add(c);    // false = já estava forçado
            nivel.getChunk(c[0], c[1]);
        }
        boolean pronto = fila.isEmpty();
        for (int i = 0; pronto && i < area.size(); i++)
            pronto = nivel.isPositionEntityTicking(new BlockPos(area.get(i)[0] * 16 + 8, 64, area.get(i)[1] * 16 + 8));
        if (pronto) {
            if (pedido.enxuto()) enxugar();
            completar();
            if (!temAlguem()) { cancelar("§cNão achei terra firme no meio da área para soltar os mobs."); return; }
            ativar();
            medindo = true;
            comecouEm = System.nanoTime();
            servidor.tickRateManager().requestGameToSprint((int) pedido.ticks());
            MacacoInfinitoMod.dizer(quem, "§7Medindo " + pedido.ticks() + " ticks com " + pedido.quantos() + " " + plural() + ".");
        } else if (System.nanoTime() - pedidoEm > ESPERA_MAXIMA_EM_NANOS) {
            cancelar("§cOs chunks não ficaram prontos em 5 minutos.");
        }
    }

    /** Motor enxuto: sem random tick e sem os outros mobs da área (os animais somem de vez). */
    private void enxugar() {
        randomTickAntes = nivel.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        nivel.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, servidor);
        List<Entity> outros = new ArrayList<>();
        for (Entity e : nivel.getAllEntities())
            if (e instanceof Mob && naArea(e.getX(), e.getZ())) outros.add(e);
        outros.forEach(Entity::discard);
        LOG.info("Modo enxuto: " + outros.size() + " mobs da área apagados, random_tick_speed estava em " + randomTickAntes);
    }

    private void cancelar(String motivo) {
        MacacoInfinitoMod.dizer(quem, motivo);
        LOG.warn(motivo.substring(2));
        encerrar(false);
    }

    /** Termina (no fim, no /macaco medir parar ou com o servidor fechando): limpa tudo e grava o resumo. */
    void encerrar(boolean servidorFechando) {
        if (acabou) return;
        acabou = true;
        terminarTudo(nivel.isRaining());
        if (randomTickAntes != null) nivel.getGameRules().set(GameRules.RANDOM_TICK_SPEED, randomTickAntes, servidor);
        for (int[] c : forcadosPorMim) nivel.setChunkForced(c[0], c[1], false);
        forcadosPorMim.clear();
        if (servidor.tickRateManager().isSprinting()) servidor.tickRateManager().stopSprinting(null);
        for (BufferedWriter w : abertos) {
            try { w.close(); } catch (IOException e) { LOG.warn("Não consegui fechar um arquivo da medição: " + e); }
        }

        double segundos = medindo ? (System.nanoTime() - comecouEm) / 1e9 : 0;
        Supplier<List<String>> conta = resumo(segundos > 0 ? medidos / segundos : 0);
        Path arquivoCsv = csv, arquivoTxt = txt;
        Runnable resumir = () -> {
            List<String> linhas = conta.get();
            linhas.add("Viagens uma a uma: " + arquivoCsv);
            for (String linha : linhas) LOG.info(linha);
            try { Files.write(arquivoTxt, linhas, StandardOpenOption.CREATE_NEW); }
            catch (IOException e) { LOG.warn("Não consegui gravar " + arquivoTxt + ": " + e); }
            if (!servidorFechando) servidor.execute(() -> { for (String linha : linhas) MacacoInfinitoMod.dizer(quem, "§f" + linha); });
        };
        if (servidorFechando) resumir.run();
        else new Thread(resumir, "macaco-medicao").start();    // a reamostragem pode demorar: fora do servidor
    }

    // ------------------------------------------------------------------ lugares e mobs

    private int primeiroBloco(int centro) { return ((centro >> 4) - pedido.raio()) * 16; }

    private int lado() { return (2 * pedido.raio() + 1) * 16; }

    /** Quantas colunas (blocos²) tem a área inteira. */
    double colunasDaArea() { return (double) lado() * lado(); }

    boolean naArea(double x, double z) {
        double dx = x - primeiroBloco(pedido.x()), dz = z - primeiroBloco(pedido.z());
        return dx >= 0 && dx < lado() && dz >= 0 && dz < lado();
    }

    boolean noTercoDoMeio(double x, double z) {
        int meia = lado() / 6;
        return Math.abs(x - pedido.x()) <= meia && Math.abs(z - pedido.z()) <= meia;
    }

    /** No anel de chunks de fora, ou além dele. */
    boolean naBorda(double x, double z) {
        return Math.max(Math.abs(((int) Math.floor(x) >> 4) - (pedido.x() >> 4)), Math.abs(((int) Math.floor(z) >> 4) - (pedido.z() >> 4))) >= pedido.raio();
    }

    /** Coluna sorteada no terço do meio da área. */
    BlockPos secoNoMeio() {
        int meia = lado() / 6;
        for (int tentativa = 0; tentativa < 50; tentativa++) {
            BlockPos p = seco(pedido.x() + sorteio.nextInt(2 * meia + 1) - meia, pedido.z() + sorteio.nextInt(2 * meia + 1) - meia);
            if (p != null) return p;
        }
        return null;
    }

    /** Uma coluna sorteada na área inteira, ou null se caiu na água, na lava ou num lugar apertado (grama e camada de neve servem). */
    BlockPos secoNaArea() {
        return seco(primeiroBloco(pedido.x()) + sorteio.nextInt(lado()), primeiroBloco(pedido.z()) + sorteio.nextInt(lado()));
    }

    private BlockPos seco(int x, int z) {
        int y = nivel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (!nivel.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty()) return null;
        // 3 blocos de ar: o Enderman tem quase 3 de altura
        for (int i = 0; i < 3; i++) if (!daParaFicar(nivel.getBlockState(new BlockPos(x, y + i, z)))) return null;
        return new BlockPos(x, y, z);
    }

    /** Ar, grama ou camada de neve. Os bonecos deixam neve por onde andam: exigir ar esgotava os lugares. */
    private static boolean daParaFicar(BlockState b) { return b.isAir() || b.canBeReplaced() && b.getFluidState().isEmpty(); }

    /** Cria um mob marcado no lugar. antes = ajustes feitos antes de entrar no mundo. */
    <T extends Mob> T soltar(EntityType<T> tipo, BlockPos lugar, Consumer<T> antes) {
        T mob = tipo.create(nivel, EntitySpawnReason.COMMAND);
        if (mob == null) return null;
        mob.snapTo(lugar.getX() + 0.5, lugar.getY(), lugar.getZ() + 0.5);
        mob.addTag(MARCA);
        antes.accept(mob);
        return nivel.addFreshEntity(mob) ? mob : null;
    }

    /** Apaga itens que acabaram de aparecer em volta (o que o mob derrubou ou a explosão arrancou). */
    void limparItensNovos(double x, double y, double z, int alcance) {
        for (ItemEntity item : nivel.getEntitiesOfClass(ItemEntity.class, caixa(x, y, z, alcance), i -> i.tickCount <= 2)) item.discard();
    }

    static AABB caixa(double x, double y, double z, int alcance) {
        return new AABB(x - alcance, y - alcance, z - alcance, x + alcance, y + alcance, z + alcance);
    }

    static BlockPos bloco(double x, double y, double z) { return new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)); }

    // ------------------------------------------------------------------ arquivos

    void escrever(String linha) { escrever(saida, linha); }

    static void escrever(BufferedWriter arquivo, String linha) {
        try { arquivo.write(linha); arquivo.newLine(); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private void descarregarArquivos() {
        try { for (BufferedWriter w : abertos) w.flush(); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
