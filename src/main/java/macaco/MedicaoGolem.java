package macaco;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.SnowGolem;

/** /macaco medir golem: quanto o boneco de neve anda e quanto ele vive. */
class MedicaoGolem extends MedicaoBonecos {

    private final List<Estatistica.VidaMedida> medidas = new ArrayList<>();
    private final List<List<Double>> porIdade = new ArrayList<>();
    private final Estatistica.Chuvas chuvas = new Estatistica.Chuvas();
    private BufferedWriter idades;
    private long exposicaoSeca, exposicaoComChuva;

    MedicaoGolem(CommandSourceStack quem, Pedido pedido, Parametros p, boolean monstros) {
        super(quem, pedido, p);
        for (int i = 0; i < Estatistica.IDADES.length; i++) porIdade.add(new ArrayList<>());
        if (!monstros) return;
        exigirDificuldade();
        grupos.add(new Grupo(EntityTypes.CREEPER, "creeper", alvo(p.creepersPorColuna)));
        grupos.add(new Grupo(EntityTypes.ZOMBIE, "zombie", alvo(p.creepersPorColuna)));      // mesmo peso de spawn do creeper
        grupos.add(new Grupo(EntityTypes.SKELETON, "skeleton", alvo(p.creepersPorColuna)));
        grupos.add(new Grupo(EntityTypes.SPIDER, "spider", alvo(p.creepersPorColuna)));
        grupos.add(new Grupo(EntityTypes.ENDERMAN, "enderman", alvo(p.endermenPorColuna)));
    }

    @Override String nome() { return "golem"; }

    @Override void cabecalho() {
        escrever("# monstros=" + !grupos.isEmpty() + " dificuldade=" + nivel.getDifficulty());
        super.cabecalho();
    }

    @Override String colunas() { return "inicioTick,fimTick,duracao,desfecho,causa,atacante,chuvaNaMorte,x0,y0,z0,x1,y1,z1,distancia2,precipitacao"; }

    @Override void abrirExtras(String base) throws IOException {
        idades = criar(Path.of(base + "-idades.csv"));
        escrever(idades, "idade,distancia2");
    }

    @Override void observar(boolean chovendo) {
        if (chovendo) exposicaoComChuva += vidas.size();
        else exposicaoSeca += vidas.size();
        for (Iterator<Vida> i = vidas.iterator(); i.hasNext(); ) {
            Vida v = i.next();
            SnowGolem g = v.golem;
            if (morreu(g)) {
                String[] causa = causa(g);
                terminar(v, "MORREU", causa[0], causa[1], chovendo);
            } else if (saiu(g)) {
                chuvas.censurar(v);
                terminar(v, "SAIU", "", "", chovendo);
            } else {
                anotarIdade(v);
                continue;
            }
            retirar(g);
            i.remove();
        }
        chuvas.tick(chovendo, vidas);
        cuidarDosMonstros();
    }

    private static double distancia2(Vida v) {
        BlockPos p = bloco(v.golem.getX(), v.golem.getY(), v.golem.getZ());
        double dx = p.getX() - v.x0, dz = p.getZ() - v.z0;
        return dx * dx + dz * dz;
    }

    private void anotarIdade(Vida v) {
        for (int i = 0; i < Estatistica.IDADES.length; i++) {
            if (medidos - v.inicio != Estatistica.IDADES[i]) continue;
            double d2 = distancia2(v);
            porIdade.get(i).add(d2);
            escrever(idades, Estatistica.IDADES[i] + "," + (long) d2);
        }
    }

    private void terminar(Vida v, String desfecho, String causa, String atacante, boolean chovendo) {
        SnowGolem g = v.golem;
        BlockPos fim = bloco(g.getX(), g.getY(), g.getZ());
        String precipitacao = nivel.getBiome(fim).value().getPrecipitationAt(fim, nivel.getSeaLevel()).name();
        medidas.add(new Estatistica.VidaMedida(desfecho.equals("MORREU"), atacante.isEmpty() ? causa : causa + " (" + atacante + ")", chovendo));
        escrever(v.inicio + "," + medidos + "," + (medidos - v.inicio) + "," + desfecho + "," + causa + "," + atacante + "," + chovendo + ","
                + v.x0 + "," + v.y0 + "," + v.z0 + "," + fim.getX() + "," + fim.getY() + "," + fim.getZ() + "," + (long) distancia2(v) + "," + precipitacao);
    }

    @Override void terminarTudo(boolean chovendo) {
        for (Vida v : vidas) terminar(v, "INCOMPLETO", "", "", chovendo);
        apagarTodos();
    }

    @Override Supplier<List<String>> resumo(double ticksPorSegundo) {
        List<Estatistica.VidaMedida> copia = new ArrayList<>(medidas);
        List<double[]> d2 = porIdade.stream().map(l -> l.stream().mapToDouble(Double::doubleValue).toArray()).toList();
        long t = medidos, c = comChuva, seca = exposicaoSeca, molhada = exposicaoComChuva;
        long episodios = chuvas.episodios, noInicio = chuvas.noInicio, noFim = chuvas.noFim;
        return () -> Estatistica.resumoGolem(copia, d2, seca, molhada, episodios, noInicio, noFim, t, c, ticksPorSegundo);
    }
}
