package macaco;

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * /macacofim: as medidas do End e da escavação. Só funciona no jogo de verdade (não entra em testes/rodar.sh).
 *
 *   /macacofim tiros golens endermans ticks [plataforma]   bolas de neve, cristais, vida do boneco e voo do dragão
 *   /macacofim cavar vezes                                  explosões de creeper até abrir um poço na pedra
 *   /macacofim queda x y z pocos ticks golem|creeper     mobs soltos em volta de um poço aberto até o portal em x y z
 *   /macacofim parar
 *
 * ESTRAGA o End e um pedaço do céu do mundo normal: use um mundo de teste.
 */
public class MedirNoFim implements ModInitializer {

    private static final int RAIO_EM_CHUNKS = 8;
    private static final String MARCA = "macaco_medicao";

    private Tiros tiros;
    private Queda queda;

    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((d, c, a) -> d.register(LiteralArgumentBuilder.<CommandSourceStack>literal("macacofim")
                .requires(MacacoInfinitoMod.soOperador())
                .then(RequiredArgumentBuilder.<CommandSourceStack, String>argument("opcoes", MacacoInfinitoMod.textoLivre())
                        .executes(x -> { rodar(x.getSource(), x.getArgument("opcoes", String.class).trim().split("\\s+")); return 1; }))));
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            try { if (queda != null && queda.tick()) queda = null; }
            catch (Exception e) { Medicao.LOG.error("macacofim parou", e); queda = null; }
            if (tiros == null) return;
            try { if (tiros.tick()) tiros = null; }
            catch (Exception e) { Medicao.LOG.error("macacofim parou", e); tiros = null; }
        });
    }

    private void rodar(CommandSourceStack quem, String[] a) {
        try {
            if (a[0].equals("parar")) { if (tiros != null) { tiros.terminar(); tiros = null; } if (queda != null) { queda.terminar(); queda = null; } }
            else if (a[0].equals("cavar")) cavar(quem, Integer.parseInt(a[1]));
            else if (a[0].equals("queda") && queda == null)
                queda = new Queda(quem, new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])), Integer.parseInt(a[4]), Integer.parseInt(a[5]), a[6].equals("creeper"));
            else if (a[0].equals("tiros") && tiros == null)
                tiros = new Tiros(quem, Integer.parseInt(a[1]), Integer.parseInt(a[2]), Long.parseLong(a[3]), a.length > 4 && a[4].equals("plataforma"));
            else MacacoInfinitoMod.dizer(quem, "Use tiros golens endermans ticks [plataforma], cavar vezes, queda x y z pocos ticks golem|creeper ou parar");
        } catch (Exception e) { Medicao.LOG.error("macacofim", e); MacacoInfinitoMod.dizer(quem, "Erro: " + e); }
    }

    private static Path arquivo(String nome) throws IOException {
        Path pasta = FabricLoader.getInstance().getGameDir().resolve("macaco-infinito").resolve("medicoes");
        Files.createDirectories(pasta);
        return pasta.resolve(nome + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".csv");
    }

    // ------------------------------------------------------------------ escavação

    /**
     * Um bloco de pedra com 28 de fundura. Cada explosão (a do creeper, força 3) acontece numa coluna sorteada a até
     * raioDoPoco do centro, no chão daquela coluna ("solto") ou no ponto mais baixo aonde se desce dali ("escorrega").
     * Conta quantas são precisas até uma das 3x3 colunas do portal ficar aberta a cada fundura.
     */
    private static void cavar(CommandSourceStack quem, int vezes) throws IOException {
        ServerLevel n = quem.getServer().overworld();
        int lado = 12, fundo = 200, topo = 228, cx = 8, cz = 8;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) n.getChunk(x, z);
        SplittableRandom s = new SplittableRandom(20261231);
        Path csv = arquivo("cavar");
        try (BufferedWriter w = Files.newBufferedWriter(csv)) {
            w.write("modo,vez,fundura,explosoes"); w.newLine();
            for (String modo : new String[]{"solto", "escorrega"}) for (int vez = 0; vez < vezes; vez++) {
                for (int x = -lado; x <= lado; x++) for (int z = -lado; z <= lado; z++) for (int y = fundo - 6; y < topo + 4; y++) {
                    BlockState quer = y < topo ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    BlockPos p = new BlockPos(cx + x, y, cz + z);
                    if (n.getBlockState(p) != quer) n.setBlock(p, quer, 2);
                }
                int feito = 0;
                for (int k = 1; k <= 2000 && feito < topo - fundo; k++) {
                    double ang = s.nextDouble() * 2 * Math.PI, r = 4 * Math.sqrt(s.nextDouble());
                    int x = (int) Math.floor(cx + 0.5 + r * Math.cos(ang)), z = (int) Math.floor(cz + 0.5 + r * Math.sin(ang));
                    int y = chao(n, x, z, topo, fundo - 6);
                    while (modo.equals("escorrega")) {
                        int mx = x, mz = z, my = y;
                        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                            int outro = chao(n, x + dx, z + dz, topo, fundo - 6);
                            if (outro < my) { my = outro; mx = x + dx; mz = z + dz; }
                        }
                        if (my == y) break;
                        x = mx; z = mz; y = my;
                    }
                    n.explode(null, x + 0.5, y, z + 0.5, 3, Level.ExplosionInteraction.MOB);
                    for (ItemEntity i : n.getEntitiesOfClass(ItemEntity.class, new AABB(cx - 30, fundo - 30, cz - 30, cx + 30, topo + 30, cz + 30))) i.discard();
                    int aberto = 0;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) aberto = Math.max(aberto, topo - chao(n, cx + dx, cz + dz, topo, fundo - 6));
                    for (; feito < Math.min(aberto, topo - fundo); ) { feito++; w.write(modo + "," + vez + "," + feito + "," + k); w.newLine(); }
                }
            }
        }
        MacacoInfinitoMod.dizer(quem, "Cavar terminou: " + csv.getFileName());
        Medicao.LOG.info("FIM cavar " + csv.getFileName());
    }

    /** O y do primeiro ar acima do chão, descendo pela coluna aberta a partir do topo. */
    private static int chao(ServerLevel n, int x, int z, int topo, int fundo) {
        int y = topo;
        while (y > fundo && n.getBlockState(new BlockPos(x, y - 1, z)).isAir()) y--;
        return y;
    }

    // ------------------------------------------------------------------ queda no portal

    /**
     * Abre o poço sobre o portal com explosões sorteadas a até 4 blocos (raioDoPoco) e mantém 60 mobs soltos num
     * círculo de 24 blocos. Conta quantos entram no portal e quanto tempo os mobs passam em cada distância dele.
     */
    private static class Queda {
        static final int RAIO = 24, MOBS = 60, CAIXA = 20;
        static final double[] ANEIS = {2, 4, 6, 8, 12, 16, 20, 24};
        final CommandSourceStack quem;
        final ServerLevel n, fim;
        final BlockPos portal;
        final int pocos, ticks;
        final boolean creeper;
        final SplittableRandom s = new SplittableRandom();
        final List<Mob> mobs = new ArrayList<>();
        final Map<Mob, Integer> idade = new IdentityHashMap<>();
        final Map<BlockPos, BlockState> antes = new HashMap<>();
        final Map<String, Integer> fins = new TreeMap<>();
        final long[] amostras = new long[ANEIS.length];
        final BufferedWriter w;
        final Path csv;
        int poco = -1, t, explosoes, entraram, chegaramNoFim, topo;
        boolean pronto;

        Queda(CommandSourceStack quem, BlockPos portal, int pocos, int ticks, boolean creeper) throws IOException {
            this.quem = quem; this.portal = portal; this.pocos = pocos; this.ticks = ticks; this.creeper = creeper;
            n = quem.getServer().overworld();
            fim = quem.getServer().getLevel(Level.END);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) n.setChunkForced((portal.getX() >> 4) + x, (portal.getZ() >> 4) + z, true);
            quem.getServer().tickRateManager().requestGameToSprint(Integer.MAX_VALUE / 2);
            csv = arquivo("queda-" + (creeper ? "creeper" : "golem"));
            w = Files.newBufferedWriter(csv);
            w.write("modo,poco,ticks,explosoes,entraram,chegaramNoFim,outrosFins"); for (double a : ANEIS) w.write(",ate" + (int) a); w.newLine();
            MacacoInfinitoMod.dizer(quem, "Medindo quedas: " + csv.getFileName());
        }

        boolean tick() throws IOException {
            if (!pronto) {
                for (int x = -RAIO; x <= RAIO; x += 8) for (int z = -RAIO; z <= RAIO; z += 8) if (!n.isPositionEntityTicking(portal.offset(x, 0, z))) return false;
                topo = 0;
                for (int x = -CAIXA; x <= CAIXA; x++) for (int z = -CAIXA; z <= CAIXA; z++) topo = Math.max(topo, n.getHeight(Heightmap.Types.WORLD_SURFACE, portal.getX() + x, portal.getZ() + z));
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) n.setBlock(portal.offset(x, 0, z), Blocks.END_PORTAL.defaultBlockState(), 2);
                for (BlockPos p : BlockPos.betweenClosed(portal.offset(-CAIXA, -4, -CAIXA), new BlockPos(portal.getX() + CAIXA, topo + 1, portal.getZ() + CAIXA))) antes.put(p.immutable(), n.getBlockState(p));
                pronto = true;
                abrirPoco();
            }
            t++;
            for (Iterator<Mob> i = mobs.iterator(); i.hasNext(); ) {
                Mob m = i.next();
                double r = Math.hypot(m.getX() - portal.getX() - 0.5, m.getZ() - portal.getZ() - 0.5);
                if (m.isRemoved() || !m.isAlive()) {
                    if (m.getRemovalReason() == Entity.RemovalReason.CHANGED_DIMENSION) entraram++;
                    else fins.merge(m.getLastDamageSource() == null ? "sumiu" : m.getLastDamageSource().getMsgId(), 1, Integer::sum);
                    i.remove(); idade.remove(m);
                } else if (r > RAIO || idade.merge(m, 1, Integer::sum) > 24000) { m.discard(); i.remove(); idade.remove(m); }
                else {
                    m.setNoActionTime(0);
                    if (t % 20 == 0) for (int k = 0; k < ANEIS.length; k++) if (r <= ANEIS[k]) { amostras[k]++; break; }
                }
            }
            while (mobs.size() < MOBS) soltar();
            if (t % 20 == 0) {
                List<Entity> la = new ArrayList<>();
                for (Entity e : fim.getAllEntities()) if (e instanceof Mob && e.entityTags().contains(MARCA)) la.add(e);
                chegaramNoFim += la.size();
                la.forEach(Entity::discard);
            }
            if (t < ticks) return false;
            escrever();
            if (poco + 1 >= pocos) { terminar(); return true; }
            abrirPoco();
            return false;
        }

        private void soltar() {
            while (true) {
                double ang = s.nextDouble() * 2 * Math.PI, r = RAIO * Math.sqrt(s.nextDouble());
                int x = (int) Math.floor(portal.getX() + 0.5 + r * Math.cos(ang)), z = (int) Math.floor(portal.getZ() + 0.5 + r * Math.sin(ang));
                int y = n.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                // dentro do poço não: o chão dali desceu muito em relação ao original
                if (r < CAIXA - 1 && !antes.getOrDefault(new BlockPos(x, y + 2, z), Blocks.AIR.defaultBlockState()).getCollisionShape(n, new BlockPos(x, y + 2, z)).isEmpty()) continue;
                if (!n.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty()) continue;
                Mob m = creeper ? EntityTypes.CREEPER.create(n, EntitySpawnReason.COMMAND) : EntityTypes.SNOW_GOLEM.create(n, EntitySpawnReason.COMMAND);
                m.snapTo(x + 0.5, y, z + 0.5);
                m.addTag(MARCA);
                n.addFreshEntity(m);
                mobs.add(m); idade.put(m, 0);
                return;
            }
        }

        /** Poços pares: explode no chão da coluna sorteada. Ímpares: metade delas no ponto mais baixo aonde se desce dali. */
        private void abrirPoco() throws IOException {
            poco++; t = 0; explosoes = 0; entraram = 0; chegaramNoFim = 0; fins.clear(); java.util.Arrays.fill(amostras, 0);
            for (Mob m : mobs) m.discard();
            mobs.clear(); idade.clear();
            antes.forEach((p, b) -> { if (n.getBlockState(p) != b) n.setBlock(p, b, 2 | 16); });
            int px = portal.getX(), pz = portal.getZ(), fundo = portal.getY() - 3;
            while (explosoes < 20000) {
                boolean aberto = false;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) aberto |= chao(n, px + dx, pz + dz, topo + 1, fundo) == portal.getY() + 1;
                if (aberto) break;
                double ang = s.nextDouble() * 2 * Math.PI, r = 4 * Math.sqrt(s.nextDouble());
                boolean escorrega = poco % 2 == 1 && s.nextBoolean();    // sempre escorregando, o poço pode parar ao lado do portal e nunca abrir
                int x = (int) Math.floor(px + 0.5 + r * Math.cos(ang)), z = (int) Math.floor(pz + 0.5 + r * Math.sin(ang)), y = chao(n, x, z, topo + 1, fundo);
                while (escorrega) {
                    int mx = x, mz = z, my = y;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        int outro = chao(n, x + dx, z + dz, topo + 1, fundo);
                        if (outro < my) { my = outro; mx = x + dx; mz = z + dz; }
                    }
                    if (my == y) break;
                    x = mx; z = mz; y = my;
                }
                n.explode(null, x + 0.5, y, z + 0.5, 3, Level.ExplosionInteraction.MOB);
                explosoes++;
            }
            for (ItemEntity i : n.getEntitiesOfClass(ItemEntity.class, new AABB(px - 40, fundo - 40, pz - 40, px + 40, topo + 40, pz + 40))) i.discard();
            Medicao.LOG.info("Poço " + poco + " aberto com " + explosoes + " explosões");
        }

        private void escrever() throws IOException {
            w.write((poco % 2 == 0 ? "solto" : "metade escorrega") + "," + poco + "," + t + "," + explosoes + "," + entraram + "," + chegaramNoFim + "," + fins.toString().replace(",", ";"));
            for (long a : amostras) w.write("," + a);
            w.newLine(); w.flush();
        }

        void terminar() throws IOException {
            w.close();
            for (Mob m : mobs) m.discard();
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) n.setChunkForced((portal.getX() >> 4) + x, (portal.getZ() >> 4) + z, false);
            Medicao.LOG.info("FIM queda " + csv.getFileName());
        }
    }

    // ------------------------------------------------------------------ End

    private static class Bola {
        double x, y, z;
        final double y0, subida;
        final double[] minima;
        final String alvo;
        Bola(Snowball b, int cristais, String alvo) {
            x = b.getX(); y = b.getY(); z = b.getZ(); y0 = y;
            Vec3 v = b.getDeltaMovement();
            subida = v.y / Math.max(1e-9, v.length());
            minima = new double[cristais];
            java.util.Arrays.fill(minima, 1e9);
            this.alvo = alvo;
        }
    }

    private static class Torre {
        EndSpikeFeature.EndSpike pilar;
        EndCrystal cristal;
        double x, y, z;
        final Map<BlockPos, BlockState> antes = new HashMap<>();
        int quebras;
    }

    private record Boneco(SnowGolem golem, long inicio) { }

    private static class Tiros {
        final CommandSourceStack quem;
        final MinecraftServer servidor;
        final ServerLevel n;
        final int golens, endermans;
        final long ticks;
        final boolean plataforma;
        final SplittableRandom s = new SplittableRandom();
        final List<Torre> torres = new ArrayList<>();
        final List<Boneco> bonecos = new ArrayList<>();
        final List<Mob> enders = new ArrayList<>();
        final Map<Snowball, Bola> bolas = new IdentityHashMap<>();
        final Map<String, Long> conta = new TreeMap<>();
        final double[] raios = {1.5, 2, 3, 4, 6, 8, 12, 16};
        final long[][] passou = new long[10][raios.length];
        EnderDragon dragao;
        EnderDragonFight luta;
        BufferedWriter mortes, quebras;
        Path csv;
        boolean medindo;
        long t, golemTicks, atiradas, pontos, pontosPerto, pontosDeBoneco, bonecosPerto;
        double maiorAltura;

        Tiros(CommandSourceStack quem, int golens, int endermans, long ticks, boolean plataforma) throws Exception {
            this.quem = quem; this.golens = golens; this.endermans = endermans; this.ticks = ticks; this.plataforma = plataforma;
            servidor = quem.getServer();
            n = servidor.getLevel(Level.END);
            for (int x = -RAIO_EM_CHUNKS; x <= RAIO_EM_CHUNKS; x++) for (int z = -RAIO_EM_CHUNKS; z <= RAIO_EM_CHUNKS; z++) n.setChunkForced(x, z, true);
            servidor.tickRateManager().requestGameToSprint(Integer.MAX_VALUE / 2);
            csv = arquivo(plataforma ? "fim-plataforma" : "fim-ilha");
            MacacoInfinitoMod.dizer(quem, "Carregando o End: " + csv.getFileName());
        }

        boolean tick() throws Exception {
            if (!medindo) { preparar(); return false; }
            t++;
            observarBolas();
            observarCristais();
            observarBonecos();
            observarDragao();
            completar();
            for (Boneco b : bonecos) b.golem.setNoActionTime(0);
            for (Mob e : enders) e.setNoActionTime(0);
            dragao.setHealth(dragao.getMaxHealth());
            if (t % 100 == 0) chamar("updateCrystalCount");
            if (t % 2000 == 0) { mortes.flush(); quebras.flush(); }
            if (t >= ticks) { terminar(); return true; }
            return false;
        }

        private void chamar(String metodo) throws Exception {
            Method m = EnderDragonFight.class.getDeclaredMethod(metodo);
            m.setAccessible(true);
            m.invoke(luta);
        }

        /** Sem jogador o jogo não cria o dragão nem conta os cristais: chama os mesmos métodos que ele chamaria. */
        private void preparar() throws Exception {
            for (int x = -RAIO_EM_CHUNKS; x <= RAIO_EM_CHUNKS; x++) for (int z = -RAIO_EM_CHUNKS; z <= RAIO_EM_CHUNKS; z++)
                if (!n.isPositionEntityTicking(new BlockPos(x * 16 + 8, 64, z * 16 + 8))) return;
            luta = n.getDragonFight();
            if (n.getDragons().isEmpty()) { chamar("scanState"); chamar("createNewDragon"); }
            if (n.getDragons().isEmpty()) return;
            dragao = n.getDragons().get(0);
            for (EndSpikeFeature.EndSpike p : EndSpikeFeature.getSpikesForLevel(n)) {
                Torre a = new Torre();
                a.pilar = p; a.x = p.getCenterX() + 0.5; a.y = p.getHeight() + 1; a.z = p.getCenterZ() + 0.5;
                List<EndCrystal> achados = n.getEntitiesOfClass(EndCrystal.class, p.getTopBoundingBox());
                if (achados.isEmpty()) { Medicao.LOG.info("esperando cristal em " + p.getCenterX() + " " + p.getCenterZ()); torres.clear(); return; }
                a.cristal = achados.get(0);
                for (BlockPos b : BlockPos.betweenClosed(p.getCenterX() - 7, p.getHeight() - 4, p.getCenterZ() - 7, p.getCenterX() + 7, p.getHeight() + 6, p.getCenterZ() + 7))
                    a.antes.put(b.immutable(), n.getBlockState(b));
                torres.add(a);
            }
            chamar("updateCrystalCount");
            mortes = Files.newBufferedWriter(csv);
            mortes.write("inicioTick,fimTick,desfecho,causa,x,y,z"); mortes.newLine();
            quebras = Files.newBufferedWriter(Path.of(csv.toString().replace(".csv", "-cristais.csv")));
            quebras.write("tick,pilarX,pilarZ,altura,grade,bolaMaisPerto,alvoDaBola"); quebras.newLine();
            completar();
            medindo = true;
            servidor.tickRateManager().requestGameToSprint((int) ticks);
            Medicao.LOG.info("Medindo no End: cristais vivos " + luta.aliveCrystals());
        }

        private <T extends Mob> T soltar(EntityType<T> tipo, double x, double y, double z) {
            T m = tipo.create(n, EntitySpawnReason.COMMAND);
            m.snapTo(x, y, z);
            m.addTag(MARCA);
            return n.addFreshEntity(m) ? m : null;
        }

        /** Uma coluna com chão, sorteada na ilha (círculo de 120 blocos), fora dos pilares. */
        private BlockPos chaoDaIlha() {
            while (true) {
                int x = s.nextInt(241) - 120, z = s.nextInt(241) - 120;
                if (x * x + z * z > 120 * 120) continue;
                int y = n.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y <= n.getMinY() + 1 || !n.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.END_STONE)) continue;
                return new BlockPos(x, y, z);
            }
        }

        private void completar() {
            while (bonecos.size() < golens) {
                SnowGolem g;
                if (plataforma) {
                    EndPlatformFeature.createEndPlatform(n, ServerLevel.END_SPAWN_POINT.below(), true);   // como o portal faz
                    g = soltar(EntityTypes.SNOW_GOLEM, ServerLevel.END_SPAWN_POINT.getX() + 0.5, ServerLevel.END_SPAWN_POINT.getY(), ServerLevel.END_SPAWN_POINT.getZ() + 0.5);
                } else {
                    BlockPos p = chaoDaIlha();
                    g = soltar(EntityTypes.SNOW_GOLEM, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                }
                bonecos.add(new Boneco(g, t));
            }
            while (enders.size() < endermans) {
                BlockPos p = chaoDaIlha();
                enders.add(soltar(EntityTypes.ENDERMAN, p.getX() + 0.5, p.getY(), p.getZ() + 0.5));
            }
        }

        private void observarBolas() {
            for (Entity e : n.getAllEntities()) {
                if (!(e instanceof Snowball b) || bolas.containsKey(b)) continue;
                String alvo = b.getOwner() instanceof SnowGolem g && g.getTarget() != null ? MacacoInfinitoMod.nome(g.getTarget()) : "?";
                bolas.put(b, new Bola(b, torres.size(), alvo));
                atiradas++;
                conta.merge("bolas em " + alvo, 1L, Long::sum);
            }
            for (Iterator<Map.Entry<Snowball, Bola>> i = bolas.entrySet().iterator(); i.hasNext(); ) {
                var par = i.next();
                Snowball b = par.getKey();
                Bola v = par.getValue();
                for (int k = 0; k < torres.size(); k++) {
                    Torre a = torres.get(k);
                    v.minima[k] = Math.min(v.minima[k], distancia(v.x, v.y, v.z, b.getX(), b.getY(), b.getZ(), a.x, a.y + 1, a.z));
                }
                v.x = b.getX(); v.y = b.getY(); v.z = b.getZ();
                maiorAltura = Math.max(maiorAltura, v.y);
            }
        }

        private void observarCristais() throws IOException {
            for (int k = 0; k < torres.size(); k++) {
                Torre a = torres.get(k);
                if (!a.cristal.isRemoved()) continue;
                a.quebras++;
                double perto = 1e9; String alvo = "";
                for (Bola v : bolas.values()) if (v.minima[k] < perto) { perto = v.minima[k]; alvo = v.alvo; }
                quebras.write(t + "," + a.pilar.getCenterX() + "," + a.pilar.getCenterZ() + "," + a.pilar.getHeight() + "," + a.pilar.isGuarded() + ","
                        + String.format(Locale.ROOT, "%.2f", perto) + "," + alvo);
                quebras.newLine();
                // põe tudo de volta, para a próxima quebra encontrar o mesmo pilar
                a.antes.forEach((p, b) -> { if (n.getBlockState(p) != b) n.setBlock(p, b, 2); });
                a.cristal = new EndCrystal(n, a.x, a.y, a.z);
                n.addFreshEntity(a.cristal);
            }
            // bolas que acabaram: soma nas distâncias mínimas
            for (Iterator<Map.Entry<Snowball, Bola>> i = bolas.entrySet().iterator(); i.hasNext(); ) {
                var par = i.next();
                if (par.getKey().isAlive()) continue;
                for (int k = 0; k < torres.size(); k++) for (int r = 0; r < raios.length; r++) if (par.getValue().minima[k] <= raios[r]) passou[k][r]++;
                i.remove();
            }
        }

        private void observarBonecos() throws IOException {
            golemTicks += bonecos.size();
            for (Iterator<Boneco> i = bonecos.iterator(); i.hasNext(); ) {
                Boneco b = i.next();
                SnowGolem g = b.golem;
                if (g.isAlive()) continue;
                String causa = g.getLastDamageSource() == null ? "desconhecida" : g.getLastDamageSource().getMsgId();
                if (g.getLastDamageSource() != null && g.getLastDamageSource().getEntity() != null) causa += " (" + MacacoInfinitoMod.nome(g.getLastDamageSource().getEntity()) + ")";
                escreverBoneco(b, "MORREU", causa);
                conta.merge("mortes por " + causa, 1L, Long::sum);
                i.remove();
            }
            for (Iterator<Mob> i = enders.iterator(); i.hasNext(); ) {
                Mob e = i.next();
                if (e.isAlive()) continue;
                i.remove();
                conta.merge("endermans mortos", 1L, Long::sum);
            }
            if (t % 200 == 0) for (Entity e : n.getAllEntities()) if (e instanceof ItemEntity) conta.merge("itens vistos", 1L, Long::sum);
        }

        private void escreverBoneco(Boneco b, String desfecho, String causa) throws IOException {
            mortes.write(b.inicio + "," + t + "," + desfecho + "," + causa + "," + (int) Math.floor(b.golem.getX()) + "," + (int) Math.floor(b.golem.getY()) + "," + (int) Math.floor(b.golem.getZ()));
            mortes.newLine();
        }

        /** Uma explosão de creeper (alcance 6) num ponto sorteado do chão pegaria o dragão ou uma parte dele? */
        private void observarDragao() {
            conta.merge("dragao " + dragao.getPhaseManager().getCurrentPhase().getPhase(), 1L, Long::sum);
            if (t % 10 != 0) return;
            for (int k = 0; k < 20; k++) {
                BlockPos p = chaoDaIlha();
                pontos++;
                if (alcanca(p.getX() + 0.5, p.getY(), p.getZ() + 0.5)) pontosPerto++;
            }
            for (Boneco b : bonecos) { pontosDeBoneco++; if (alcanca(b.golem.getX(), b.golem.getY(), b.golem.getZ())) bonecosPerto++; }
        }

        private boolean alcanca(double x, double y, double z) {
            if (dragao.distanceToSqr(x, y, z) <= 36) return true;
            for (Entity parte : dragao.getSubEntities()) if (parte.distanceToSqr(x, y, z) <= 36) return true;
            return false;
        }

        void terminar() throws IOException {
            List<String> l = new ArrayList<>();
            l.add("golens=" + golens + " endermans=" + endermans + " ticks=" + t + " plataforma=" + plataforma + " golemTicks=" + golemTicks);
            l.add("bolas=" + atiradas + " maiorAltura=" + String.format(Locale.ROOT, "%.1f", maiorAltura));
            for (int k = 0; k < torres.size(); k++) {
                Torre a = torres.get(k);
                StringBuilder linha = new StringBuilder("pilar " + a.pilar.getCenterX() + " " + a.pilar.getCenterZ() + " altura=" + a.pilar.getHeight() + " grade=" + a.pilar.isGuarded() + " quebras=" + a.quebras + " passaram");
                for (int r = 0; r < raios.length; r++) linha.append(" ").append(raios[r]).append(":").append(passou[k][r]);
                l.add(linha.toString());
            }
            l.add("explosao pega dragao, ponto da ilha: " + pontosPerto + " em " + pontos);
            l.add("explosao pega dragao, lugar de boneco: " + bonecosPerto + " em " + pontosDeBoneco);
            conta.forEach((c, v) -> l.add(c + ": " + v));
            for (Boneco b : bonecos) { escreverBoneco(b, "INCOMPLETO", ""); b.golem.discard(); }
            for (Mob e : enders) e.discard();
            dragao.discard();
            mortes.close(); quebras.close();
            for (int x = -RAIO_EM_CHUNKS; x <= RAIO_EM_CHUNKS; x++) for (int z = -RAIO_EM_CHUNKS; z <= RAIO_EM_CHUNKS; z++) n.setChunkForced(x, z, false);
            Files.write(Path.of(csv.toString().replace(".csv", ".txt")), l);
            l.forEach(Medicao.LOG::info);
            Medicao.LOG.info("FIM tiros " + csv.getFileName());
        }

        /** Distância do ponto p ao segmento a-b. */
        private static double distancia(double ax, double ay, double az, double bx, double by, double bz, double px, double py, double pz) {
            double dx = bx - ax, dy = by - ay, dz = bz - az, c = dx * dx + dy * dy + dz * dz;
            double u = c == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy + (pz - az) * dz) / c));
            return Math.sqrt(Math.pow(ax + u * dx - px, 2) + Math.pow(ay + u * dy - py, 2) + Math.pow(az + u * dz - pz, 2));
        }
    }
}
