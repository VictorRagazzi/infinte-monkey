package macaco;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.state.BlockState;

/** /macaco medir creeper: de quanto em quanto tempo um creeper cruza um boneco, e o que acontece então. */
class MedicaoCreeper extends MedicaoBonecos {

    private static final int ALCANCE_DA_CRATERA = 3;

    /** Os blocos sólidos em volta de um creeper que está inchando. */
    private record Foto(BlockPos centro, List<BlockPos> solidos) { }

    private final Encontros<Vida, Mob> encontros;
    private final Grupo creepers;
    private final Map<Mob, Foto> fotos = new IdentityHashMap<>();
    private final List<Estatistica.EncontroMedido> feitos = new ArrayList<>();
    private long golemTicks, creeperTicks, creeperTicksNoMeio;       // só com tempo seco
    private long ultimaChuva = -1;

    MedicaoCreeper(CommandSourceStack quem, Pedido pedido, Parametros p) {
        super(quem, pedido, p);
        exigirDificuldade();
        exigirMobGriefing();
        encontros = new Encontros<>(p.raioDoGolem, Math.max(16, p.raioDoGolem + 6));
        creepers = new Grupo(EntityTypes.CREEPER, "creeper", Math.max(1, alvo(p.creepersPorColuna)));
        grupos.add(creepers);
    }

    @Override String nome() { return "creeper"; }

    @Override void cabecalho() {
        escrever("# raioDoEncontro=" + encontros.entrada + " raioDaSeparacao=" + encontros.saida + " dificuldade=" + nivel.getDifficulty());
        super.cabecalho();
    }

    @Override String colunas() {
        return "inicioTick,fimTick,desfecho,golemMorreuNaExplosao,golemX,golemY,golemZ,creeperX,creeperY,creeperZ,profundidade,distanciaMinima,chuva";
    }

    @Override void observar(boolean chovendo) {
        // Na chuva o boneco morre em segundos e o substituto pode cair ao lado de um creeper: não é encontro de verdade.
        if (chovendo) ultimaChuva = medidos;
        else {
            golemTicks += vidas.size();
            creeperTicks += creepers.vivos.size();
            for (Mob c : creepers.vivos) if (noTercoDoMeio(c.getX(), c.getZ())) creeperTicksNoMeio++;
        }

        // 1) creepers que explodiram: fecham os encontros deles
        for (Mob mob : creepers.vivos) {
            Creeper c = (Creeper) mob;
            if (c.isAlive()) {
                if (c.getSwelling(1) > 0) fotografar(c);
                else fotos.remove(c);
            } else if (explodiu(c)) {
                int fundura = profundidade(fotos.get(c));
                for (var e : encontros.fecharDoCreeper(c))
                    anotar(e, "EXPLODIU", morreuDaExplosao(e.golem.golem, c), fundura);
                limparItensNovos(c.getX(), c.getY(), c.getZ(), 7);
                fotos.remove(c);
            }
        }
        // 2) bonecos que morreram ou saíram
        for (Iterator<Vida> i = vidas.iterator(); i.hasNext(); ) {
            Vida v = i.next();
            boolean morto = morreu(v.golem);
            if (!morto && !saiu(v.golem)) continue;
            for (var e : encontros.fecharDoGolem(v)) anotar(e, morto ? "GOLEM_MORREU" : "INCOMPLETO", false, -1);
            retirar(v.golem);
            i.remove();
        }
        // 3) creepers que morreram de outro jeito ou saíram da área
        for (Mob c : creepers.vivos) {
            if (c.isAlive() && naArea(c.getX(), c.getZ())) continue;
            for (var e : encontros.fecharDoCreeper(c)) anotar(e, "CREEPER_MORREU", false, -1);
            fotos.remove(c);
        }
        cuidarDosMonstros();
        // 4) distâncias entre os que sobraram
        for (Vida v : vidas) {
            for (Mob c : creepers.vivos) {
                double dx = v.golem.getX() - c.getX(), dy = v.golem.getY() - c.getY(), dz = v.golem.getZ() - c.getZ();
                var separado = encontros.distancia(v, c, Math.sqrt(dx * dx + dy * dy + dz * dz), medidos);
                if (separado != null) anotar(separado, "SEPAROU", false, -1);
            }
        }
    }

    /** O creeper que explode some por discard() já totalmente inchado. */
    private static boolean explodiu(Creeper c) {
        return c.getRemovalReason() == Entity.RemovalReason.DISCARDED && c.getSwelling(1) >= 1;
    }

    private static boolean morreuDaExplosao(SnowGolem g, Creeper c) {
        DamageSource dano = g.getLastDamageSource();
        return morreu(g) && dano != null && dano.getDirectEntity() == c;
    }

    private boolean solido(BlockPos p) {
        BlockState b = nivel.getBlockState(p);
        return !b.isAir() && b.getFluidState().isEmpty() && !b.canBeReplaced();
    }

    private void fotografar(Creeper c) {
        BlockPos centro = bloco(c.getX(), c.getY(), c.getZ());
        Foto antiga = fotos.get(c);
        if (antiga != null && antiga.centro().getX() == centro.getX() && antiga.centro().getY() == centro.getY() && antiga.centro().getZ() == centro.getZ()) return;
        List<BlockPos> solidos = new ArrayList<>();
        for (int dx = -ALCANCE_DA_CRATERA; dx <= ALCANCE_DA_CRATERA; dx++)
            for (int dz = -ALCANCE_DA_CRATERA; dz <= ALCANCE_DA_CRATERA; dz++) {
                if (dx * dx + dz * dz > ALCANCE_DA_CRATERA * ALCANCE_DA_CRATERA) continue;
                for (int dy = -5; dy <= 3; dy++) {
                    BlockPos p = new BlockPos(centro.getX() + dx, centro.getY() + dy, centro.getZ() + dz);
                    if (solido(p)) solidos.add(p);
                }
            }
        fotos.put(c, new Foto(centro, solidos));
    }

    /** Blocos sólidos que sumiram na coluna mais cavada; -1 se não houve foto. */
    private int profundidade(Foto foto) {
        if (foto == null) return -1;
        Map<Long, Integer> porColuna = new java.util.HashMap<>();
        int maior = 0;
        for (BlockPos p : foto.solidos())
            if (!solido(p)) maior = Math.max(maior, porColuna.merge(Relevo.chave(p.getX(), p.getZ()), 1, Integer::sum));
        return maior;
    }

    private void anotar(Encontros.Encontro<Vida, Mob> e, String desfecho, boolean morreu, int fundura) {
        SnowGolem g = e.golem.golem;
        Mob c = e.creeper;
        boolean chuva = ultimaChuva >= e.inicio;
        feitos.add(new Estatistica.EncontroMedido(desfecho, morreu, fundura, chuva));
        BlockPos pg = bloco(g.getX(), g.getY(), g.getZ()), pc = bloco(c.getX(), c.getY(), c.getZ());
        escrever(e.inicio + "," + medidos + "," + desfecho + "," + morreu + "," + pg.getX() + "," + pg.getY() + "," + pg.getZ() + ","
                + pc.getX() + "," + pc.getY() + "," + pc.getZ() + "," + fundura + "," + String.format(java.util.Locale.ROOT, "%.1f", e.minima) + "," + chuva);
    }

    @Override void terminarTudo(boolean chovendo) {
        for (var e : encontros.fecharTudo()) anotar(e, "INCOMPLETO", false, -1);
        fotos.clear();
        apagarTodos();
    }

    @Override Supplier<List<String>> resumo(double ticksPorSegundo) {
        List<Estatistica.EncontroMedido> copia = new ArrayList<>(feitos);
        long t = medidos, c = comChuva, g = golemTicks;
        long secos = t - c;
        double densidade = secos > 0 ? creeperTicks / (double) secos / colunasDaArea() : 0;
        double meio = 2 * ((2 * pedido.raio() + 1) * 16 / 6) + 1;
        double noMeio = secos > 0 ? creeperTicksNoMeio / (double) secos / (meio * meio) : 0;
        double raio = encontros.entrada;
        return () -> Estatistica.resumoCreeper(copia, g, densidade, noMeio, raio, t, c, ticksPorSegundo);
    }
}
