package macaco;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * /macaco medir abobora: solta Endermen carregando abóboras numa área mantida carregada, deixa o próprio
 * jogo rodar acelerado e anota onde cada abóbora foi parar. Cada viagem usa um Enderman novo.
 */
class MedicaoAbobora extends Medicao {

    /** Um Enderman no ar. */
    private static class Viagem {
        Enderman enderman;
        long inicio, hora;
        boolean chuva;
        int x0, y0, z0;
        double x, y, z;        // onde ele estava no fim do tick anterior
    }

    private final List<Viagem> noAr = new ArrayList<>();
    private final List<Estatistica.Voo> voos = new ArrayList<>();

    MedicaoAbobora(CommandSourceStack quem, Pedido pedido) {
        super(quem, pedido);
        exigirDificuldade();
        exigirMobGriefing();
    }

    @Override String nome() { return "abobora"; }
    @Override String plural() { return "endermans"; }

    @Override void cabecalho() {
        escrever("# tempos em ticks medidos; horaInicio de 0 a 23999 (dia antes de 12000); posições em blocos");
    }

    @Override String colunas() { return "inicioTick,fimTick,duracao,horaInicio,chuvaInicio,chuvaFim,desfecho,causa,x0,y0,z0,x1,y1,z1,distancia2"; }

    /** Solta um Enderman novo para cada vaga. Sem lugar seco agora, tenta de novo no próximo tick. */
    @Override void completar() {
        while (noAr.size() < pedido.quantos()) {
            BlockPos lugar = secoNoMeio();
            if (lugar == null) return;
            Enderman e = soltar(EntityTypes.ENDERMAN, lugar, novo -> novo.setCarriedBlock(Blocks.CARVED_PUMPKIN.defaultBlockState()));
            if (e == null) return;
            Viagem v = new Viagem();
            v.enderman = e;
            v.inicio = medidos;
            v.hora = Math.floorMod(nivel.getOverworldClockTime(), 24000L);
            v.chuva = nivel.isRaining();
            v.x0 = lugar.getX(); v.y0 = lugar.getY(); v.z0 = lugar.getZ();
            v.x = e.getX(); v.y = e.getY(); v.z = e.getZ();
            noAr.add(v);
        }
    }

    @Override boolean temAlguem() { return !noAr.isEmpty(); }

    @Override void observar(boolean chovendo) {
        for (Iterator<Viagem> i = noAr.iterator(); i.hasNext(); ) if (acabou(i.next(), chovendo)) i.remove();
    }

    @Override Iterable<? extends Mob> rastreados() { return noAr.stream().map(v -> v.enderman).toList(); }

    private static boolean abobora(BlockState b) { return b != null && b.toString().contains("minecraft:carved_pumpkin"); }

    /** Verdadeiro se a viagem acabou neste tick. */
    private boolean acabou(Viagem v, boolean chovendo) {
        Enderman e = v.enderman;
        if (!e.isAlive()) {
            Entity.RemovalReason saida = e.getRemovalReason();
            if (saida == null || saida == Entity.RemovalReason.KILLED) {
                DamageSource dano = e.getLastDamageSource();
                terminar(v, Estatistica.Desfecho.PERDEU, dano == null ? "desconhecida" : dano.getMsgId(), bloco(e.getX(), e.getY(), e.getZ()), chovendo);
                limparItens(e.getX(), e.getY(), e.getZ());
            } else {
                terminar(v, Estatistica.Desfecho.SAIU, saida.name().toLowerCase(Locale.ROOT), bloco(e.getX(), e.getY(), e.getZ()), chovendo);
            }
        } else if (!abobora(e.getCarriedBlock())) {
            largou(v, chovendo);
        } else if (naBorda(e.getX(), e.getZ())) {
            terminar(v, Estatistica.Desfecho.SAIU, "borda", bloco(e.getX(), e.getY(), e.getZ()), chovendo);
        } else {
            v.x = e.getX(); v.y = e.getY(); v.z = e.getZ();
            return false;
        }
        e.discard();
        return true;
    }

    /** Acha a abóbora perto de onde ele estava quando largou, anota e tira do mundo. */
    private void largou(Viagem v, boolean chovendo) {
        Enderman e = v.enderman;
        BlockPos posta = procurar(v.x, v.y, v.z);
        if (posta == null) posta = procurar(e.getX(), e.getY(), e.getZ());
        if (posta != null) {
            nivel.removeBlock(posta, false);
            terminar(v, Estatistica.Desfecho.LARGOU, "bloco", posta, chovendo);
            return;
        }
        // Se a abóbora completou um boneco, ela sumiu e há um boneco recém-nascido no lugar.
        List<SnowGolem> bonecos = nivel.getEntitiesOfClass(SnowGolem.class, new AABB(v.x - 2, v.y - 3, v.z - 2, v.x + 2, v.y + 3, v.z + 2), g -> g.tickCount <= 2);
        if (!bonecos.isEmpty()) {
            SnowGolem g = bonecos.get(0);
            terminar(v, Estatistica.Desfecho.LARGOU, "boneco", bloco(g.getX(), g.getY(), g.getZ()), chovendo);
            g.discard();
        } else {
            terminar(v, Estatistica.Desfecho.LARGOU, "nao_achei_o_bloco", bloco(v.x, v.y, v.z), chovendo);
        }
    }

    /** O jogo larga o bloco até 1 bloco para os lados e de 0 a 2 acima dos pés. */
    private BlockPos procurar(double x, double y, double z) {
        for (int bx = (int) Math.floor(x - 1); bx <= (int) Math.floor(x + 1); bx++)
            for (int by = (int) Math.floor(y); by <= (int) Math.floor(y) + 2; by++)
                for (int bz = (int) Math.floor(z - 1); bz <= (int) Math.floor(z + 1); bz++) {
                    BlockPos p = new BlockPos(bx, by, bz);
                    if (abobora(nivel.getBlockState(p))) return p;
                }
        return null;
    }

    /** O Enderman morto derruba a abóbora e às vezes uma pérola: apaga só o que acabou de aparecer ali. */
    private void limparItens(double x, double y, double z) {
        for (ItemEntity item : nivel.getEntitiesOfClass(ItemEntity.class, new AABB(x - 3, y - 2, z - 3, x + 3, y + 4, z + 3),
                i -> i.tickCount <= 2 && (i.getItem().is(Items.CARVED_PUMPKIN) || i.getItem().is(Items.ENDER_PEARL))))
            item.discard();
    }

    private void terminar(Viagem v, Estatistica.Desfecho desfecho, String causa, BlockPos fim, boolean chovendo) {
        double dx = fim.getX() - v.x0, dz = fim.getZ() - v.z0, d2 = dx * dx + dz * dz;
        voos.add(new Estatistica.Voo(desfecho, d2, medidos - v.inicio, v.chuva, v.hora < 12000));
        escrever(v.inicio + "," + medidos + "," + (medidos - v.inicio) + "," + v.hora + "," + v.chuva + "," + chovendo + ","
                + desfecho + "," + causa + "," + v.x0 + "," + v.y0 + "," + v.z0 + "," + fim.getX() + "," + fim.getY() + "," + fim.getZ() + "," + (long) d2);
    }

    @Override void terminarTudo(boolean chovendo) {
        for (Viagem v : noAr) {
            Enderman e = v.enderman;
            terminar(v, Estatistica.Desfecho.INCOMPLETO, "", bloco(e.getX(), e.getY(), e.getZ()), chovendo);
            e.discard();
        }
        noAr.clear();
    }

    @Override Supplier<List<String>> resumo(double ticksPorSegundo) {
        List<Estatistica.Voo> copia = new ArrayList<>(voos);
        long t = medidos, c = comChuva;
        return () -> Estatistica.resumo(copia, t, c, ticksPorSegundo);
    }
}
