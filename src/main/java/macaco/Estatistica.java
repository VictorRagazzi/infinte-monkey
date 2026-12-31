package macaco;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.function.Predicate;

/** As contas em cima das viagens medidas por /macaco medir. Não usa o Minecraft. */
class Estatistica {

    static final int REAMOSTRAS = 2000;
    static final long SEMENTE_DA_REAMOSTRAGEM = 12345;

    /** Como terminou a viagem de um Enderman carregando uma abóbora. */
    enum Desfecho { LARGOU, PERDEU, SAIU, INCOMPLETO }

    /** distancia2 = distância horizontal ao quadrado; chuva e dia valem para o começo da viagem. */
    record Voo(Desfecho desfecho, double distancia2, long duracao, boolean chuva, boolean dia) { }

    /** Intervalo de Wilson de 95% para k acontecimentos em n tentativas: {baixo, alto}. */
    static double[] wilson(long k, long n) {
        double z = 1.959963984540054, p = (double) k / n, z2 = z * z / n;
        double centro = (p + z2 / 2) / (1 + z2);
        double meia = z * Math.sqrt(p * (1 - p) / n + z2 / (4 * n)) / (1 + z2);
        return new double[]{Math.max(0, centro - meia), Math.min(1, centro + meia)};
    }

    /** Intervalo de 95% da média, por reamostragem (bootstrap de percentis): {baixo, alto}. */
    static double[] bootstrapDaMedia(double[] valores, int reamostras, long semente) {
        SplittableRandom s = new SplittableRandom(semente);
        double[] medias = new double[reamostras];
        for (int r = 0; r < reamostras; r++) {
            double soma = 0;
            for (int i = 0; i < valores.length; i++) soma += valores[s.nextInt(valores.length)];
            medias[r] = soma / valores.length;
        }
        Arrays.sort(medias);
        return new double[]{medias[(int) (0.025 * (reamostras - 1))], medias[(int) Math.ceil(0.975 * (reamostras - 1))]};
    }

    // ------------------------------------------------------------------ golem e creeper

    static final int[] IDADES = {1000, 2000, 4000, 8000, 16000, 32000};

    record VidaMedida(boolean morreu, String causa, boolean chuva) { }

    /** chuva = choveu em algum momento do encontro; esses ficam fora das contas. */
    record EncontroMedido(String desfecho, boolean golemMorreuNaExplosao, int profundidade, boolean chuva) { }

    /** Quantos bonecos vivos no começo de cada chuva ainda estavam vivos no fim dela. */
    static class Chuvas {
        long episodios, noInicio, noFim;
        private Boolean antes;                 // null no primeiro tick: chuva já em andamento não conta
        private Set<Object> acompanhados;

        void censurar(Object vida) { if (acompanhados != null) acompanhados.remove(vida); }

        void tick(boolean chovendo, Collection<?> vivos) {
            if (antes != null && chovendo && !antes) {
                acompanhados = Collections.newSetFromMap(new IdentityHashMap<>());
                acompanhados.addAll(vivos);
            } else if (antes != null && !chovendo && antes && acompanhados != null) {
                episodios++;
                noInicio += acompanhados.size();
                for (Object v : vivos) if (acompanhados.contains(v)) noFim++;
                acompanhados = null;
            }
            antes = chovendo;
        }
    }

    /** Intervalo exato de 95% (Garwood) para a média de uma contagem de Poisson que deu k: {baixo, alto}. */
    static double[] garwood(long k) {
        return new double[]{k == 0 ? 0 : mediaPoisson(k - 1, 0.975), mediaPoisson(k, 0.025)};
    }

    /** A média λ em que P(X <= k) vale o alvo, por bisseção. */
    private static double mediaPoisson(long k, double alvo) {
        double baixo = 0, alto = k + 20 + 10 * Math.sqrt(k + 1.0);
        for (int i = 0; i < 60; i++) {
            double meio = (baixo + alto) / 2;
            if (acumuladaPoisson(k, meio) > alvo) baixo = meio; else alto = meio;
        }
        return (baixo + alto) / 2;
    }

    private static double acumuladaPoisson(long k, double media) {
        // soma de trás para a frente, a partir do termo k, para não dar estouro em médias grandes
        double logTermo = k * Math.log(media) - media;
        for (long i = 2; i <= k; i++) logTermo -= Math.log(i);
        double termo = 1, soma = 1;
        for (long i = k; i > 0 && termo > soma * 1e-17; i--) {
            termo *= i / media;
            soma += termo;
            if (soma > 1e300) { logTermo += Math.log(soma); termo /= soma; soma = 1; }
        }
        return Math.exp(logTermo + Math.log(soma));
    }

    /**
     * Motor: explosões por golem por tick = creepers por coluna * pi r² * chanceExplodirNoEncontro / ticksEntreEncontros.
     * Logo ticksEntreEncontros = creepers por coluna * pi r² * golem-ticks / encontros.
     */
    static double ticksEntreEncontros(double creepersPorColuna, double raio, double golemTicks, double encontros) {
        return creepersPorColuna * Math.PI * raio * raio * golemTicks / encontros;
    }

    /** Uma chance k em n, com Wilson; sem nenhum caso, só o limite 3/N. */
    private static String chance(String nome, long k, long n) {
        if (n == 0) return nome + ": sem dados";
        if (k == 0) return String.format(Locale.ROOT, "%s: NÃO MEDIDA, nenhum caso em %d. Só dá para dizer que é menor que %.2g", nome, n, Math.min(1, 3.0 / n));
        double[] ic = wilson(k, n);
        return String.format(Locale.ROOT, "%s = %.4f (IC 95%%: %.4f a %.4f), %d em %d", nome, (double) k / n, ic[0], ic[1], k, n);
    }

    /** Uma taxa de Poisson: k acontecimentos em tanta exposição. */
    private static String taxa(String nome, long k, double exposicao, double escala) {
        if (exposicao <= 0) return nome + ": sem dados";
        if (k == 0) return String.format(Locale.ROOT, "%s: NÃO MEDIDA, nenhum caso. Só dá para dizer que é menor que %.3g", nome, escala * 3 / exposicao);
        double[] ic = garwood(k);
        return String.format(Locale.ROOT, "%s = %.3g (IC 95%%: %.3g a %.3g), %d casos", nome, escala * k / exposicao, escala * ic[0] / exposicao, escala * ic[1] / exposicao, k);
    }

    private static String inicioDoResumo(long ticks, long ticksComChuva, double ticksPorSegundo) {
        return String.format(Locale.ROOT, "Ticks medidos: %d (chovendo em %.1f%%), %.0f ticks por segundo", ticks,
                ticks > 0 ? 100.0 * ticksComChuva / ticks : 0, ticksPorSegundo);
    }

    static List<String> resumoGolem(List<VidaMedida> vidas, List<double[]> d2PorIdade, long exposicaoSeca, long exposicaoComChuva,
                                    long episodios, long noInicio, long noFim, long ticks, long ticksComChuva, double ticksPorSegundo) {
        List<String> l = new ArrayList<>();
        l.add(inicioDoResumo(ticks, ticksComChuva, ticksPorSegundo));
        l.add("Difusão do golem (só entre os que ainda estavam vivos em cada idade):");
        for (int i = 0; i < IDADES.length; i++) {
            double[] d = d2PorIdade.get(i).clone();
            if (d.length == 0) { l.add("[idade " + IDADES[i] + "] difusaoDoGolem: sem dados"); continue; }
            for (int j = 0; j < d.length; j++) d[j] /= 4.0 * IDADES[i];
            double[] ic = bootstrapDaMedia(d, REAMOSTRAS, SEMENTE_DA_REAMOSTRAGEM);
            l.add(String.format(Locale.ROOT, "[idade %d] difusaoDoGolem = %.4f (IC 95%%: %.4f a %.4f), %d golens", IDADES[i],
                    Arrays.stream(d).average().orElse(0), ic[0], ic[1], d.length));
        }
        long secas = vidas.stream().filter(v -> v.morreu() && !v.chuva()).count();
        long molhadas = vidas.stream().filter(v -> v.morreu() && v.chuva()).count();
        l.add(taxa("Mortes por tick SEM chuva", secas, exposicaoSeca, 1) + ", " + exposicaoSeca + " golem-ticks");
        l.add(taxa("Mortes por tick COM chuva", molhadas, exposicaoComChuva, 1) + ", " + exposicaoComChuva + " golem-ticks");
        if (exposicaoSeca == 0) l.add("vidaDoGolemDias: sem dados");
        else if (secas == 0) l.add(String.format(Locale.ROOT, "vidaDoGolemDias: NÃO MEDIDA, nenhuma morte sem chuva. Só dá para dizer que é maior que %.3g", exposicaoSeca / 3.0 / 24000));
        else {
            double[] ic = garwood(secas);
            l.add(String.format(Locale.ROOT, "vidaDoGolemDias (sem chuva) = %.3g (IC 95%%: %.3g a %.3g)", exposicaoSeca / 24000.0 / secas,
                    exposicaoSeca / 24000.0 / ic[1], exposicaoSeca / 24000.0 / ic[0]));
        }
        l.add(chance("Chance de sobreviver a uma chuva", noFim, noInicio) + " (" + episodios + " chuvas completas)");
        Map<String, Integer> causas = new TreeMap<>();
        for (VidaMedida v : vidas) if (v.morreu()) causas.merge(v.causa(), 1, Integer::sum);
        l.add("Mortes por causa: " + (causas.isEmpty() ? "nenhuma" : causas));
        return l;
    }

    static List<String> resumoCreeper(List<EncontroMedido> todos, long golemTicks, double densidade, double densidadeNoMeio,
                                      double raio, long ticks, long ticksComChuva, double ticksPorSegundo) {
        List<String> l = new ArrayList<>();
        l.add(inicioDoResumo(ticks, ticksComChuva, ticksPorSegundo));
        List<EncontroMedido> encontros = todos.stream().filter(e -> !e.chuva()).toList();
        long total = encontros.size();
        long terminados = encontros.stream().filter(e -> !e.desfecho().equals("INCOMPLETO")).count();
        long explosoes = encontros.stream().filter(e -> e.desfecho().equals("EXPLODIU")).count();
        long mortos = encontros.stream().filter(EncontroMedido::golemMorreuNaExplosao).count();
        l.add(String.format(Locale.ROOT, "Encontros no seco: %d (%d terminados) em %d golem-ticks; com chuva, fora da conta: %d", total, terminados, golemTicks, todos.size() - total));
        l.add(String.format(Locale.ROOT, "Creepers por coluna medidos: %.3g na área toda, %.3g no terço do meio", densidade, densidadeNoMeio));
        if (golemTicks == 0 || densidade <= 0) l.add("ticksEntreEncontros: sem dados");
        else if (total == 0) l.add(String.format(Locale.ROOT, "ticksEntreEncontros: NÃO MEDIDO, nenhum encontro. Só dá para dizer que é maior que %.3g",
                ticksEntreEncontros(densidade, raio, golemTicks, 3)));
        else {
            double[] ic = garwood(total);
            l.add(String.format(Locale.ROOT, "ticksEntreEncontros = %.4g (IC 95%%: %.4g a %.4g), %d encontros", ticksEntreEncontros(densidade, raio, golemTicks, total),
                    ticksEntreEncontros(densidade, raio, golemTicks, ic[1]), ticksEntreEncontros(densidade, raio, golemTicks, ic[0]), total));
            // os creepers que chegam perto explodem e o meio esvazia; com a densidade de lá a conta é mais justa
            if (densidadeNoMeio > 0) l.add(String.format(Locale.ROOT, "ticksEntreEncontros com a densidade do meio = %.4g (IC 95%%: %.4g a %.4g)", ticksEntreEncontros(densidadeNoMeio, raio, golemTicks, total),
                    ticksEntreEncontros(densidadeNoMeio, raio, golemTicks, ic[1]), ticksEntreEncontros(densidadeNoMeio, raio, golemTicks, ic[0])));
        }
        l.add(chance("chanceExplodirNoEncontro", explosoes, terminados));
        l.add(chance("chanceGolemMorrerNaExplosao", mortos, explosoes));
        l.add(taxa("Explosões por milhão de golem-ticks", explosoes, golemTicks, 1e6));
        int[] fundos = encontros.stream().filter(e -> e.desfecho().equals("EXPLODIU") && e.profundidade() >= 0).mapToInt(EncontroMedido::profundidade).toArray();
        l.add(fundos.length == 0 ? "Profundidade da cratera: sem dados"
                : String.format(Locale.ROOT, "Profundidade da cratera (coluna mais cavada): média %.2f, máxima %d, %d explosões",
                        Arrays.stream(fundos).average().orElse(0), Arrays.stream(fundos).max().orElse(0), fundos.length));
        return l;
    }

    // ------------------------------------------------------------------ abóbora

    static List<String> resumo(List<Voo> voos, long ticks, long ticksComChuva, double ticksPorSegundo) {
        List<String> l = new ArrayList<>();
        l.add(String.format(Locale.ROOT, "Ticks medidos: %d (chovendo em %.1f%%), %.0f ticks por segundo", ticks,
                ticks > 0 ? 100.0 * ticksComChuva / ticks : 0, ticksPorSegundo));
        long saiu = voos.stream().filter(v -> v.desfecho() == Desfecho.SAIU).count();
        long incompleto = voos.stream().filter(v -> v.desfecho() == Desfecho.INCOMPLETO).count();
        double duracao = voos.stream().filter(Estatistica::terminou).mapToLong(Voo::duracao).average().orElse(Double.NaN);
        int total = Math.max(1, voos.size());
        l.add(String.format(Locale.ROOT, "Viagens: %d. SAIU: %d (%.1f%%). INCOMPLETO: %d (%.1f%%)", voos.size(),
                saiu, 100.0 * saiu / total, incompleto, 100.0 * incompleto / total));
        l.add(Double.isNaN(duracao) ? "Duração média: sem viagens terminadas"
                : String.format(Locale.ROOT, "Duração média de uma viagem terminada: %.0f ticks", duracao));
        grupo(l, "tudo", voos, v -> true);
        if (saiu > 0.05 * total) l.add("ATENÇÃO: mais de 5% das viagens saíram da área. saltoDaAbobora está SUBESTIMADO; use um raio maior.");
        grupo(l, "começou seco", voos, v -> !v.chuva());
        grupo(l, "começou chovendo", voos, Voo::chuva);
        grupo(l, "de dia", voos, Voo::dia);
        grupo(l, "de noite", voos, v -> !v.dia());
        return l;
    }

    private static boolean terminou(Voo v) { return v.desfecho() == Desfecho.LARGOU || v.desfecho() == Desfecho.PERDEU; }

    /** saltoDaAbobora e chancePerderAbobora de um pedaço das viagens. */
    private static void grupo(List<String> l, String nome, List<Voo> voos, Predicate<Voo> quais) {
        double[] d2 = voos.stream().filter(quais).filter(v -> v.desfecho() == Desfecho.LARGOU).mapToDouble(Voo::distancia2).toArray();
        long perdeu = voos.stream().filter(quais).filter(v -> v.desfecho() == Desfecho.PERDEU).count();
        long n = perdeu + d2.length;
        if (d2.length == 0) l.add("[" + nome + "] saltoDaAbobora: sem dados (nenhuma abóbora largada)");
        else {
            double[] ic = bootstrapDaMedia(d2, REAMOSTRAS, SEMENTE_DA_REAMOSTRAGEM);
            l.add(String.format(Locale.ROOT, "[%s] saltoDaAbobora = %.1f (IC 95%%: %.1f a %.1f), %d largadas", nome,
                    Math.sqrt(Arrays.stream(d2).average().orElse(0)), Math.sqrt(ic[0]), Math.sqrt(ic[1]), d2.length));
        }
        if (n == 0) l.add("[" + nome + "] chancePerderAbobora: sem dados");
        else if (perdeu == 0) {
            l.add(String.format(Locale.ROOT, "[%s] chancePerderAbobora: NÃO MEDIDA, nenhuma perda em %d viagens. Só dá para dizer que é menor que %.2g", nome, n, Math.min(1, 3.0 / n)));
        } else {
            double[] ic = wilson(perdeu, n);
            l.add(String.format(Locale.ROOT, "[%s] chancePerderAbobora = %.4f (IC 95%%: %.4f a %.4f), %d perdas em %d", nome,
                    (double) perdeu / n, ic[0], ic[1], perdeu, n));
        }
    }
}
