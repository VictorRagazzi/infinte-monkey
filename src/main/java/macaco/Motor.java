package macaco;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Simula de milhares a trilhões de anos pulando de um acontecimento importante para o próximo.
 *
 * Ideia (algoritmo de Gillespie): se algo acontece em média 1 vez a cada X ticks, o tempo de espera
 * até acontecer é sorteado de uma exponencial de média X. Em vez de rodar cada tick, sorteamos a espera.
 */
public class Motor {

    public static final double TICKS_POR_DIA_DE_JOGO = 24000;
    public static final double TICKS_POR_ANO_REAL = 20.0 * 60 * 60 * 24 * 365.25;
    static final int LIMITE_DE_EVENTOS_GUARDADOS = 2000;

    public static class Evento {
        public double ano;
        public String texto;
        Evento(double ano, String texto) { this.ano = ano; this.texto = texto; }
        @Override public String toString() { return "Ano " + numero(ano) + ": " + texto; }
    }

    public static class Resultado {
        public List<Evento> eventos = new ArrayList<>();
        public List<String> avisos = new ArrayList<>();
        public double anosSimulados;
        public boolean zerou;
        public double golensNascidos;
        public int aboborasRestantes;
        public boolean caminhoAberto;
        public int explosoesNoCaminho, explosoesNecessarias;
        public boolean alguemEntrouNoEnd, dragaoJaFoiFerido;
        public double golensQueEntraramNoEnd, golensNoEndEmMedia;
        public int golensNoEnd;
        public List<int[]> golensVivos = new ArrayList<>();   // {x, y, z} no mundo normal, no fim da simulação
        public int cristais;
        public double vidaDragao;
    }

    /** Pequena contabilidade das probabilidades que dependem da geografia do mundo. */
    static class Geografia {
        double[] chanceVirarGolem;        // para cada abóbora: chance de virar boneco antes de se perder
        double[][] pesoDaNeve;            // para cada abóbora: quanto cada chunk de neve contribui
        double[] ticksPorColunaNoPortal;  // para cada chunk de neve: tempo que um golem de lá passa em cada coluna perto do portal
    }

    static Geografia calcularGeografia(Mundo m, Parametros p) {
        Geografia g = new Geografia();

        // Abóbora: passeio aleatório em 2D com chance de sumir a cada salto.
        // O número esperado de pousos numa coluna à distância d é K0(d / alcance) / (2 pi D).
        double dAbobora = p.saltoDaAbobora * p.saltoDaAbobora / 4;
        double alcanceAbobora = Math.sqrt(dAbobora / p.chancePerderAbobora);
        g.chanceVirarGolem = new double[m.aboboras.size()];
        g.pesoDaNeve = new double[m.aboboras.size()][m.neves.size()];
        // Com mapa do terreno, o plano infinito (K0) dá lugar à conta chunk a chunk do Relevo.
        Relevo relevo = m.terreno.isEmpty() ? null : new Relevo(m);
        Map<Long, double[]> porChunk = new HashMap<>();   // abóboras do mesmo chunk dividem a conta
        for (int i = 0; i < m.aboboras.size(); i++) {
            int[] a = m.aboboras.get(i);
            double pousosNaNeve = 0;
            int cx = Relevo.chunk(a[0]), cz = Relevo.chunk(a[2]);
            double[] noMapa = relevo == null ? null : porChunk.computeIfAbsent(Relevo.chave(cx, cz), c -> relevo.pousosDaAbobora(p, cx, cz));
            for (int j = 0; j < m.neves.size(); j++) {
                Mundo.Neve n = m.neves.get(j);
                double d = Math.max(8, Math.hypot(a[0] - n.x, a[2] - n.z));
                double porColuna = noMapa == null ? k0(d / alcanceAbobora) / (2 * Math.PI * dAbobora) : noMapa[j];
                double pousos = n.quantidade * porColuna;
                g.pesoDaNeve[i][j] = pousos;
                pousosNaNeve += pousos;
            }
            g.chanceVirarGolem[i] = pousosNaNeve / (1 + pousosNaNeve);
        }

        // Golem: também anda à toa, até morrer. Mesma fórmula, agora medindo tempo em vez de pousos.
        double alcanceGolem = Math.sqrt(p.difusaoDoGolem * p.vidaDoGolemDias * TICKS_POR_DIA_DE_JOGO);
        g.ticksPorColunaNoPortal = new double[m.neves.size()];
        if (relevo != null) {
            if (m.temPortal) g.ticksPorColunaNoPortal = relevo.tempoDoGolem(p);
            return g;
        }
        for (int j = 0; j < m.neves.size() && m.temPortal; j++) {
            Mundo.Neve n = m.neves.get(j);
            double d = Math.max(8, Math.hypot(n.x - m.portalX, n.z - m.portalZ));
            g.ticksPorColunaNoPortal[j] = k0(d / alcanceGolem) / (2 * Math.PI * p.difusaoDoGolem);
        }
        return g;
    }

    public static Resultado simular(Mundo m, Parametros p, double anos, boolean renovavel, long semente) {
        return simular(m, p, calcularGeografia(m, p), anos, renovavel, semente);
    }

    /** Igual, com a geografia já calculada: quem repete a simulação faz a conta do mapa uma vez só. */
    static Resultado simular(Mundo m, Parametros p, Geografia g, double anos, boolean renovavel, long semente) {
        SplittableRandom sorteio = new SplittableRandom(semente);
        Resultado r = new Resultado();
        double fim = anos * TICKS_POR_ANO_REAL;
        double agora = 0;

        Velocidades v = new Velocidades(p);

        // ---------- estado ----------
        List<Integer> estoque = new ArrayList<>();
        for (int i = 0; i < m.aboboras.size(); i++) estoque.add(i);
        boolean portalFunciona = m.temPortal && m.olhos == 12;
        r.explosoesNecessarias = (int) Math.ceil(m.blocosAcimaDoPortal / p.blocosPorExplosao);
        r.caminhoAberto = portalFunciona && r.explosoesNecessarias == 0;
        r.cristais = m.cristais;
        r.vidaDragao = m.vidaDragao;
        boolean jaNasceuGolem = false;
        double novas = renovavel && !m.aboboras.isEmpty() ? 1 / (p.anosReaisPorAboboraNova * TICKS_POR_ANO_REAL) : 0;
        double golensSemHistoria = 0, entradasSemHistoria = 0;    // médias dos que não mudaram nada

        avisar(m, p, r, renovavel, portalFunciona);
        if (m.vidaDragao <= 0) r.avisos.add("O dragão deste mundo já está morto.");

        while (r.vidaDragao > 0) {
            // Chance de uma abóbora nova virar golem, e de esse golem mudar alguma coisa no mundo de agora.
            double golemQualquer = 0, golemImportante = 0, golemNoEnd = 0;
            double[] utilidade = new double[m.neves.size()];
            for (int j = 0; j < utilidade.length; j++) utilidade[j] = portalFunciona ? utilidade(g.ticksPorColunaNoPortal[j], r, v) : 0;
            double[] importantes = new double[m.aboboras.size()];
            for (int i = 0; i < m.aboboras.size(); i++) {
                double virar = g.chanceVirarGolem[i] / m.aboboras.size();
                double pesos = 0, uteis = 0, entram = 0;
                for (int j = 0; j < utilidade.length; j++) {
                    pesos += g.pesoDaNeve[i][j];
                    uteis += g.pesoDaNeve[i][j] * utilidade[j];
                    if (r.caminhoAberto) entram += g.pesoDaNeve[i][j] * chanceDeCair(g.ticksPorColunaNoPortal[j], v);
                }
                if (pesos <= 0) continue;
                golemQualquer += virar;
                importantes[i] = virar * uteis / pesos;
                golemImportante += importantes[i];
                golemNoEnd += virar * entram / pesos;
            }

            // O primeiro golem sempre vira notícia. Depois, só sorteamos os que mudam alguma coisa.
            double vNova = novas * (jaNasceuGolem ? golemImportante : golemQualquer);
            double vEstoque = estoque.size() / v.vidaDaAbobora;
            double total = vNova + vEstoque;
            double espera = total > 0 ? -Math.log(1 - sorteio.nextDouble()) / total : Double.POSITIVE_INFINITY;
            double passou = Math.min(espera, fim - agora);
            if (jaNasceuGolem) {
                golensSemHistoria += novas * (golemQualquer - golemImportante) * passou;
                entradasSemHistoria += novas * Math.max(0, golemNoEnd - golemImportante) * passou;
            }
            r.golensNoEndEmMedia = novas * golemNoEnd / v.morteNoEnd;
            if (agora + espera >= fim) { agora = fim; break; }
            agora += espera;
            double ano = agora / TICKS_POR_ANO_REAL;

            // ---------- a abóbora chegou ao fim da vida: virou golem ou se perdeu ----------
            boolean nova = sorteio.nextDouble() * total < vNova;
            boolean precisaImportar = nova && jaNasceuGolem;
            int abobora;
            if (nova) {
                abobora = sortearPeso(precisaImportar ? importantes : g.chanceVirarGolem, sorteio);
            } else {
                abobora = estoque.remove(sorteio.nextInt(estoque.size()));
                boolean virou = sorteio.nextDouble() < g.chanceVirarGolem[abobora];
                if (estoque.isEmpty()) anotar(r, ano, "a última abóbora esculpida original " + (virou ? "virou boneco de neve" : "se perdeu") + ".");
                if (!virou) continue;
            }
            r.golensNascidos++;
            double[] pesos = g.pesoDaNeve[abobora].clone();
            if (precisaImportar) for (int j = 0; j < pesos.length; j++) pesos[j] *= utilidade[j];
            int lugar = sortearPeso(pesos, sorteio);
            Mundo.Neve n = m.neves.get(lugar);
            if (!jaNasceuGolem) {
                jaNasceuGolem = true;
                anotar(r, ano, "um Enderman largou uma abóbora em cima da neve e nasceu o PRIMEIRO boneco de neve, perto de x=" + n.x + " z=" + n.z + ".");
            }
            if (portalFunciona) viverGolem(g.ticksPorColunaNoPortal[lugar], precisaImportar, ano, r, p, v, sorteio);
        }

        // ---------- retrato final ----------
        r.anosSimulados = agora / TICKS_POR_ANO_REAL;
        r.golensNascidos += poisson(golensSemHistoria, sorteio);
        r.golensQueEntraramNoEnd += poisson(entradasSemHistoria, sorteio);
        r.golensNoEnd = (int) Math.min(r.golensQueEntraramNoEnd, poisson(r.golensNoEndEmMedia, sorteio));
        r.aboborasRestantes = estoque.size();
        double vidaGolem = Math.min(agora, p.vidaDoGolemDias * TICKS_POR_DIA_DE_JOGO);
        for (int i = 0; i < m.aboboras.size() && r.golensNascidos > 0; i++) {
            double nascimentosPorTick = novas / m.aboboras.size() * g.chanceVirarGolem[i];
            double vivos = poisson(nascimentosPorTick * vidaGolem, sorteio);
            for (int k = 0; k < vivos && r.golensVivos.size() < 200; k++) {
                Mundo.Neve n = m.neves.get(sortearPeso(g.pesoDaNeve[i], sorteio));
                r.golensVivos.add(new int[]{n.x, n.y, n.z});
            }
        }
        return r;
    }

    /** Acontecimentos por tick, calculados uma vez a partir dos parâmetros. */
    static class Velocidades {
        double vidaDaAbobora;             // ticks até a abóbora virar golem ou se perder
        double explodirNoPoco;            // por tick que o golem passa em cada coluna perto do portal
        double cairNoPortal;              // idem, com o caminho aberto
        double cristal;                   // por golem no End, por cristal sem grade
        double dragao;                    // por golem no End
        double morteNoEnd;                // por golem no End
        double cristalComGrade;

        Velocidades(Parametros p) {
            double pegar = p.endermenPorColuna * p.fracaoNaSuperficie * 16 * p.chancePegarPorTick / p.celulasPegar;
            double ticksPorSalto = 1 / pegar + 1 / p.chanceSoltarPorTick;
            vidaDaAbobora = ticksPorSalto / p.chancePerderAbobora;

            double creepers = p.creepersPorColuna * p.fracaoNaSuperficie;
            double areaDoGolem = Math.PI * p.raioDoGolem * p.raioDoGolem;
            double areaDoPoco = Math.PI * p.raioDoPoco * p.raioDoPoco;
            explodirNoPoco = creepers * areaDoGolem * p.chanceExplodirNoEncontro / p.ticksEntreEncontros * areaDoPoco;
            cairNoPortal = 9 * p.chanceCairNoPortalPorTick;      // o portal tem 3x3 colunas

            double creepersNoEnd = cairNoPortal * creepers * p.vidaDoCreeperNoEndDias * TICKS_POR_DIA_DE_JOGO;
            double explosoesNoEnd = Math.min(1, creepersNoEnd * areaDoGolem / p.areaDaIlhaDoEnd)
                    * p.chanceExplodirNoEncontro / p.ticksEntreEncontros;
            dragao = explosoesNoEnd * p.chanceDragaoPertoDaExplosao;
            morteNoEnd = 1 / (p.vidaDoGolemNoEndDias * TICKS_POR_DIA_DE_JOGO)
                    + explosoesNoEnd * (1 - p.chanceDragaoPertoDaExplosao) * p.chanceGolemMorrerNaExplosao;
            cristal = p.chanceBolaAcertarCristal / 20;           // o golem atira 1 bola por segundo
            cristalComGrade = p.dificuldadeCristalComGrade;
        }

        double acertarCristal(int cristais) {
            return cristal * (Math.max(0, cristais - 2) + Math.min(2, cristais) * cristalComGrade);
        }
    }

    static double chanceDeCair(double ticksPorColuna, Velocidades v) {
        double cair = v.cairNoPortal * ticksPorColuna;
        return cair / (1 + cair);
    }

    /** Chance de um golem nascido num certo lugar mudar o estado do mundo. */
    static double utilidade(double ticksPorColuna, Resultado r, Velocidades v) {
        if (!r.caminhoAberto) {
            double explodir = v.explodirNoPoco * ticksPorColuna;
            return explodir / (1 + explodir);
        }
        double cair = chanceDeCair(ticksPorColuna, v);
        if (!r.alguemEntrouNoEnd) return cair;                   // a primeira entrada é notícia por si só
        double util = v.acertarCristal(r.cristais) + (r.cristais == 0 || !r.dragaoJaFoiFerido ? v.dragao : 0);
        return cair * util / (util + v.morteNoEnd);
    }

    /** A vida de um golem. Se precisaImportar, já sabemos que ele fará algo importante. */
    static void viverGolem(double ticksPorColuna, boolean precisaImportar, double ano, Resultado r, Parametros p, Velocidades v, SplittableRandom sorteio) {
        while (!r.caminhoAberto) {
            double explodir = v.explodirNoPoco * ticksPorColuna;
            if (!precisaImportar && sorteio.nextDouble() * (explodir + 1) >= explodir) return;      // morreu antes
            precisaImportar = false;
            r.explosoesNoCaminho++;
            if (r.explosoesNoCaminho >= r.explosoesNecessarias) {
                r.caminhoAberto = true;
                anotar(r, ano, "explosões de creeper terminaram de abrir o caminho até o portal do End.");
            } else {
                anotar(r, ano, "um boneco provocou um creeper e a explosão cavou o caminho do portal ("
                        + r.explosoesNoCaminho + "/" + r.explosoesNecessarias + ").");
            }
            if (sorteio.nextDouble() < p.chanceGolemMorrerNaExplosao) return;
        }

        if (!precisaImportar && sorteio.nextDouble() >= chanceDeCair(ticksPorColuna, v)) return;    // não caiu no portal
        r.golensQueEntraramNoEnd++;
        if (!r.alguemEntrouNoEnd) {
            r.alguemEntrouNoEnd = true;
            precisaImportar = false;
            anotar(r, ano, "o primeiro boneco de neve caiu no portal e chegou ao End.");
        }

        // Dentro do End: acertar um cristal, ser pego numa explosão ao lado do dragão ou morrer à toa.
        while (r.vidaDragao > 0) {
            double cristal = v.acertarCristal(r.cristais);
            double dragao = precisaImportar && r.cristais > 0 && r.dragaoJaFoiFerido ? 0 : v.dragao;
            double morte = precisaImportar ? 0 : v.morteNoEnd;
            double dado = sorteio.nextDouble() * (cristal + dragao + morte);
            precisaImportar = false;
            if (dado < cristal) {
                r.cristais--;
                anotar(r, ano, "uma bola de neve perdida destruiu um cristal do End (restam " + r.cristais + ").");
            } else if (dado < cristal + dragao) {
                double dano = danoNoDragao(p, sorteio);
                if (r.cristais > 0) {
                    // Com cristal vivo ele recupera 1 de vida a cada 10 ticks: até a próxima explosão já sarou.
                    if (!r.dragaoJaFoiFerido) anotar(r, ano, "primeira explosão de creeper no dragão (" + numero(dano) + " de dano). Ele se curou com os cristais.");
                } else {
                    r.vidaDragao = Math.max(0, r.vidaDragao - dano);
                    if (r.vidaDragao > 0) {
                        anotar(r, ano, "um creeper explodiu no dragão: -" + numero(dano) + " (vida " + numero(r.vidaDragao) + "/200).");
                    } else {
                        r.zerou = true;
                        anotar(r, ano, "O DRAGÃO MORREU. O Minecraft se zerou sozinho.");
                    }
                }
                r.dragaoJaFoiFerido = true;
                if (sorteio.nextDouble() < p.chanceGolemMorrerNaExplosao) return;
            } else {
                return;
            }
        }
    }

    static void avisar(Mundo m, Parametros p, Resultado r, boolean renovavel, boolean portalFunciona) {
        if (m.aboboras.isEmpty()) r.avisos.add("Nenhuma abóbora esculpida na área varrida: nenhum boneco pode nascer. Elas aparecem em postos de saqueadores.");
        if (m.neves.isEmpty()) r.avisos.add("Nenhuma pilha de 2 blocos de neve com ar em cima: nenhum boneco pode nascer.");
        if (!m.temPortal) r.avisos.add("Nenhum portal do End na área varrida: não tem como zerar.");
        else if (!portalFunciona) r.avisos.add("O portal tem " + m.olhos + "/12 olhos e nenhum mob coloca olho: não tem como zerar. Chance de um portal nascer completo: 1 em 1 trilhão.");
        if (m.temPortal && portalNaAgua(m))
            r.avisos.add("O portal está debaixo d'água: neste modelo os golems não chegam até ele e o mundo não tem como zerar.");
        r.avisos.add(renovavel
                ? "Modo renovável: aparece 1 abóbora esculpida nova a cada " + numero(p.anosReaisPorAboboraNova) + " ano(s). Isso NÃO existe no jogo; é a hipótese que a teoria precisa."
                : "Modo fechado: só existem as abóboras do mundo. Acabou, acabou.");
    }

    /** Com mapa do terreno: o chunk do portal tem tanta água que o golem não entra? */
    static boolean portalNaAgua(Mundo m) {
        for (Mundo.Terreno t : m.terreno)
            if (t.cx == Relevo.chunk(m.portalX) && t.cz == Relevo.chunk(m.portalZ)) return t.fracaoAgua >= Relevo.FRACAO_QUE_BLOQUEIA;
        return false;
    }

    // ---------- sorteios ----------

    static int sortearPeso(double[] pesos, SplittableRandom sorteio) {
        double total = 0;
        for (double w : pesos) total += w;
        double dado = sorteio.nextDouble() * total;
        int ultimo = 0;
        for (int i = 0; i < pesos.length; i++) {
            if (pesos[i] <= 0) continue;
            ultimo = i;
            dado -= pesos[i];
            if (dado < 0) return i;
        }
        return ultimo;
    }

    /** Fórmula de dano de explosão do jogo, com o dragão em um ponto qualquer da bola de alcance. */
    static double danoNoDragao(Parametros p, SplittableRandom sorteio) {
        double alcance = 2 * p.raioExplosaoCreeper;
        double impacto = 1 - Math.cbrt(sorteio.nextDouble());     // 0 = longe, 1 = colado
        double dano = (impacto * impacto + impacto) / 2 * 7 * alcance + 1;
        boolean naCabeca = sorteio.nextDouble() < 0.1;
        return naCabeca ? dano : dano / 4 + 1;                    // fora da cabeça o dano é 1/4 + 1
    }

    static double poisson(double media, SplittableRandom sorteio) {
        if (media <= 0) return 0;
        if (media > 500) return Math.max(0, Math.rint(media + Math.sqrt(media) * sorteio.nextGaussian()));
        double limite = Math.exp(-media), produto = sorteio.nextDouble();
        int n = 0;
        while (produto > limite) { n++; produto *= sorteio.nextDouble(); }
        return n;
    }

    /** Função de Bessel K0 (Abramowitz e Stegun 9.8.5 e 9.8.6). */
    static double k0(double x) {
        if (x <= 2) {
            double t = x * x / 14.0625;
            double i0 = 1 + t * (3.5156229 + t * (3.0899424 + t * (1.2067492 + t * (0.2659732 + t * (0.0360768 + t * 0.0045813)))));
            double y = x * x / 4;
            return -Math.log(x / 2) * i0 - 0.57721566 + y * (0.42278420 + y * (0.23069756 + y * (0.03488590 + y * (0.00262698 + y * (0.00010750 + y * 0.0000074)))));
        }
        double y = 2 / x;
        return Math.exp(-x) / Math.sqrt(x) * (1.25331414 + y * (-0.07832358 + y * (0.02189568 + y * (-0.01062446 + y * (0.00587872 + y * (-0.00251540 + y * 0.00053208))))));
    }

    static void anotar(Resultado r, double ano, String texto) {
        if (r.eventos.size() < LIMITE_DE_EVENTOS_GUARDADOS) r.eventos.add(new Evento(ano, texto));
    }

    // ---------- texto ----------

    public static String numero(double v) {
        if (v == 0) return "0";
        Locale br = Locale.forLanguageTag("pt-BR");
        if (v >= 100) return String.format(br, "%,.0f", v);
        if (v >= 0.1) return String.format(br, "%.1f", v);
        return String.format(br, "%.2g", v);
    }

    public static List<String> relatorio(Resultado r) {
        List<String> l = new ArrayList<>();
        l.add(r.zerou ? "ZEROU no ano " + numero(r.anosSimulados) : "NÃO ZEROU em " + numero(r.anosSimulados) + " anos");
        l.add("Bonecos de neve que já nasceram: " + numero(r.golensNascidos));
        l.add("Bonecos vivos agora: " + r.golensVivos.size() + " no mundo normal, " + r.golensNoEnd + " no End (" + numero(r.golensQueEntraramNoEnd) + " já entraram)");
        l.add("Abóboras esculpidas originais que restam: " + r.aboborasRestantes);
        l.add("Caminho até o portal: " + (r.caminhoAberto ? "aberto" : r.explosoesNoCaminho + "/" + r.explosoesNecessarias + " explosões"));
        l.add("Cristais: " + r.cristais + "/10. Vida do dragão: " + numero(r.vidaDragao) + "/200");
        return l;
    }
}
