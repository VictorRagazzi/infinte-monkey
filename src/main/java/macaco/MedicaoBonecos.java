package macaco;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.SnowGolem;

/**
 * O que os testes de golem e de creeper têm em comum: bonecos de neve no meio da área, repostos quando
 * morrem ou saem, e uma população fixa de monstros na área toda.
 */
abstract class MedicaoBonecos extends Medicao {

    static final double LONGE_DOS_BONECOS = 24;   // monstro novo nasce pelo menos a esta distância

    /** A vida de um boneco. */
    static class Vida {
        SnowGolem golem;
        long inicio;
        int x0, y0, z0;
    }

    /** Um tipo de monstro e quantos manter. */
    static class Grupo {
        final EntityType<? extends Mob> tipo;
        final String nome;
        final int alvo;
        final List<Mob> vivos = new ArrayList<>();
        Grupo(EntityType<? extends Mob> tipo, String nome, int alvo) { this.tipo = tipo; this.nome = nome; this.alvo = alvo; }
    }

    final Parametros parametros;
    final List<Vida> vidas = new ArrayList<>();
    final List<Grupo> grupos = new ArrayList<>();
    private final List<Entity> montarias = new ArrayList<>();   // galinha do zumbi bebê, esqueleto em cima da aranha

    MedicaoBonecos(CommandSourceStack quem, Pedido pedido, Parametros parametros) {
        super(quem, pedido);
        this.parametros = parametros;
    }

    @Override String plural() { return "golens"; }

    /** Monstros na área toda, na densidade de superfície do modelo. */
    int alvo(double porColuna) { return (int) Math.round(porColuna * parametros.fracaoNaSuperficie * colunasDaArea()); }

    @Override void cabecalho() {
        for (Grupo g : grupos) escrever("# " + g.nome + "=" + g.alvo);
    }

    @Override boolean temAlguem() { return !vidas.isEmpty(); }

    @Override void completar() {
        while (vidas.size() < pedido.quantos()) {
            BlockPos lugar = secoNoMeio();
            if (lugar == null) break;
            SnowGolem golem = soltar(EntityTypes.SNOW_GOLEM, lugar, novo -> { });
            if (golem == null) break;
            Vida v = new Vida();
            v.golem = golem;
            v.inicio = medidos;
            v.x0 = lugar.getX(); v.y0 = lugar.getY(); v.z0 = lugar.getZ();
            vidas.add(v);
        }
        for (Grupo g : grupos) {
            for (int tentativa = 0; g.vivos.size() < g.alvo && tentativa < 20 * g.alvo; tentativa++) {
                BlockPos lugar = secoNaArea();
                if (lugar == null || pertoDeBoneco(lugar)) continue;
                Mob mob = soltarMonstro(g.tipo, lugar);
                if (mob != null) g.vivos.add(mob);
            }
        }
    }

    private boolean pertoDeBoneco(BlockPos p) {
        for (Vida v : vidas) {
            double dx = v.golem.getX() - p.getX() - 0.5, dz = v.golem.getZ() - p.getZ() - 0.5;
            if (dx * dx + dz * dz < LONGE_DOS_BONECOS * LONGE_DOS_BONECOS) return true;
        }
        return false;
    }

    /** Como o nascimento natural: finalizeSpawn dá o arco do esqueleto e pode criar um par montado. */
    private Mob soltarMonstro(EntityType<? extends Mob> tipo, BlockPos lugar) {
        Mob mob = soltar(tipo, lugar, novo -> novo.finalizeSpawn(nivel, nivel.getCurrentDifficultyAt(lugar), EntitySpawnReason.NATURAL, null));
        if (mob == null) return null;
        List<Entity> junto = new ArrayList<>(mob.getPassengers());
        // o zumbi bebê também monta em galinha que já existia: essa não é nossa
        if (mob.getVehicle() != null && mob.getVehicle().tickCount == 0) junto.add(mob.getVehicle());
        for (Entity e : mob.getPassengers()) nivel.addFreshEntity(e);    // a montaria o jogo já põe no mundo sozinho
        for (Entity e : junto) {
            e.addTag(MARCA);
            montarias.add(e);
        }
        return mob;
    }

    /** Tira da lista os monstros que morreram ou saíram da área; completar() repõe. */
    void cuidarDosMonstros() {
        for (Grupo g : grupos) {
            for (Iterator<Mob> i = g.vivos.iterator(); i.hasNext(); ) {
                Mob mob = i.next();
                if (mob.isAlive() && naArea(mob.getX(), mob.getZ())) continue;
                if (!mob.isAlive()) limparItensNovos(mob.getX(), mob.getY(), mob.getZ(), 6);
                mob.discard();
                i.remove();
            }
        }
        montarias.removeIf(e -> !e.isAlive());
    }

    @Override Iterable<? extends Mob> rastreados() {
        List<Mob> todos = new ArrayList<>();
        for (Vida v : vidas) todos.add(v.golem);
        for (Grupo g : grupos) todos.addAll(g.vivos);
        for (Entity e : montarias) if (e instanceof Mob mob) todos.add(mob);
        return todos;
    }

    static boolean morreu(SnowGolem g) {
        return !g.isAlive() && (g.getRemovalReason() == null || g.getRemovalReason() == Entity.RemovalReason.KILLED);
    }

    /** Sumiu sem morrer, ou chegou ao anel de fora. */
    boolean saiu(SnowGolem g) { return !morreu(g) && (!g.isAlive() || naBorda(g.getX(), g.getZ())); }

    /** {causa do dano, tipo de quem atacou ou vazio}. */
    static String[] causa(SnowGolem g) {
        DamageSource dano = g.getLastDamageSource();
        if (dano == null) return new String[]{"desconhecida", ""};
        return new String[]{dano.getMsgId().toLowerCase(Locale.ROOT), dano.getEntity() == null ? "" : MacacoInfinitoMod.nome(dano.getEntity())};
    }

    /** Apaga o boneco e o que ele derrubou. */
    void retirar(SnowGolem g) {
        if (!g.isAlive()) limparItensNovos(g.getX(), g.getY(), g.getZ(), 3);
        g.discard();
    }

    void apagarTodos() {
        for (Vida v : vidas) v.golem.discard();
        for (Grupo g : grupos) { g.vivos.forEach(Entity::discard); g.vivos.clear(); }
        montarias.forEach(Entity::discard);
        montarias.clear();
        vidas.clear();
    }
}
