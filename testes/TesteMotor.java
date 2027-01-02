package macaco;
import java.util.*;
/** Compara o motor (que pula golems irrelevantes) com uma versão ingênua, que simula golem por golem. */
public class TesteMotor {
    static double ingenuo(Mundo m, Parametros p, long semente) {
        SplittableRandom s = new SplittableRandom(semente);
        Motor.Resultado r = new Motor.Resultado();
        Motor.Geografia g = Motor.calcularGeografia(m, p);
        Motor.Velocidades v = new Motor.Velocidades(p);
        r.cristais = m.cristais; r.vidaDragao = m.vidaDragao;
        r.explosoesNecessarias = (int) Math.ceil(m.blocosAcimaDoPortal / p.blocosPorExplosao);
        double anos = 0;
        while (r.vidaDragao > 0) {
            anos += -Math.log(1 - s.nextDouble()) * p.anosReaisPorAboboraNova;
            int i = s.nextInt(m.aboboras.size());
            if (s.nextDouble() >= g.chanceVirarGolem[i]) continue;
            int j = Motor.sortearPeso(g.pesoDaNeve[i], s);
            Motor.viverGolem(g.ticksPorColunaNoPortal[j], false, anos, r, p, v, s);
        }
        return anos;
    }
    static void certo(boolean b, String o) { System.out.println((b ? "OK    " : "FALHOU ") + o); if (!b) System.exit(1); }
    static double media(double[] a) { return Arrays.stream(a).average().orElse(0); }
    static double erro(double[] a) { double m = media(a); return Math.sqrt(Arrays.stream(a).map(x -> (x-m)*(x-m)).sum() / a.length / a.length); }
    static Mundo.Tipo SECO = Mundo.Tipo.SECO;
    /** Mapa todo seco e sem água, bem maior que a folga da conta, com o portal no chunk (0, 0). */
    static void relevoIgualAoPlano() {
        Parametros p = new Parametros();
        Mundo m = new Mundo(); m.temPortal = true; m.portalX = 8; m.portalZ = 8; m.aboboras.add(new int[]{8, 70, 8});
        int[][] alvos = {{5, 0}, {10, 0}, {0, 15}, {20, 0}, {25, 0}, {12, 16}};
        for (int[] c : alvos) m.neves.add(new Mundo.Neve(c[0] * 16 + 8, 90, c[1] * 16 + 8, 1));
        for (int cx = -90; cx <= 115; cx++) for (int cz = -90; cz <= 106; cz++) m.terreno.add(new Mundo.Terreno(cx, cz, SECO, 0));
        Motor.Geografia g = Motor.calcularGeografia(m, p);
        double lGolem = Math.sqrt(p.difusaoDoGolem * p.vidaDoGolemDias * 24000), dA = p.saltoDaAbobora * p.saltoDaAbobora / 4, lA = Math.sqrt(dA / p.chancePerderAbobora);
        double piorGolem = 0, piorAbobora = 0;
        for (int j = 0; j < alvos.length; j++) {
            double d = 16 * Math.hypot(alvos[j][0], alvos[j][1]);
            double golem = g.ticksPorColunaNoPortal[j] / (Motor.k0(d / lGolem) / (2 * Math.PI * p.difusaoDoGolem)) - 1;
            double abobora = g.pesoDaNeve[0][j] / (Motor.k0(d / lA) / (2 * Math.PI * dA)) - 1;
            System.out.printf(Locale.ROOT, "      %4.0f chunks: golem %+.2f%%, abóbora %+.2f%% em relação ao K0%n", d / 16, 100 * golem, 100 * abobora);
            piorGolem = Math.max(piorGolem, Math.abs(golem)); piorAbobora = Math.max(piorAbobora, Math.abs(abobora));
        }
        certo(piorGolem < 0.03 && piorAbobora < 0.03, "mapa uniforme: conta na grade = K0 do plano (até 3%)");
    }

    /** Neve, chuva e um muro de água com uma passagem: a grade contra golems sorteados andando chunk a chunk. */
    static void relevoContraSorteio() {
        Parametros p = new Parametros();
        Mundo m = new Mundo(); m.temPortal = true; m.portalX = 8; m.portalZ = 8; m.neves.add(new Mundo.Neve(6 * 16, 90, 0, 1));
        for (int cx = -3; cx <= 9; cx++) for (int cz = -6; cz <= 6; cz++) {
            double agua = cx == 3 && cz != 3 ? 1 : cx == 2 ? 0.5 : 0;
            m.terreno.add(new Mundo.Terreno(cx, cz, cx >= 4 ? Mundo.Tipo.NEVE : Mundo.Tipo.CHUVA, agua));
        }
        double conta = Motor.calcularGeografia(m, p).ticksPorColunaNoPortal[0];

        // Sorteio independente da grade: monta as próprias taxas, num plano sem borda.
        Map<String, Mundo.Terreno> mapa = new HashMap<>();
        for (Mundo.Terreno t : m.terreno) mapa.put(t.cx + " " + t.cz, t);
        int lado = 301, meio = 150;
        double[] d = new double[lado * lado], morte = new double[d.length];
        for (int z = 0; z < lado; z++) for (int x = 0; x < lado; x++) {
            Mundo.Terreno t = mapa.get((x - meio) + " " + (z - meio));
            double agua = t == null ? 0 : t.fracaoAgua;
            d[z * lado + x] = agua >= 0.95 ? 0 : p.difusaoDoGolem * (1 - agua);
            morte[z * lado + x] = 1 / (p.vidaDoGolemDias * 24000) + (t == null || t.tipo == Mundo.Tipo.CHUVA ? 1 / p.ticksAteChuva : 0);
        }
        int[] passo = {1, -1, lado, -lado};
        SplittableRandom s = new SplittableRandom(42);
        int n = 400_000, portal = meio * lado + meio; double[] tempo = new double[n]; double[] taxa = new double[4];
        for (int i = 0; i < n; i++) {
            for (int c = meio * lado + meio + 6; ; ) {
                double total = morte[c];
                for (int v = 0; v < 4; v++) { double a = d[c], b = d[c + passo[v]]; taxa[v] = b > 0 ? 2 * a * b / (a + b) / 256 : 0; total += taxa[v]; }
                if (c == portal) tempo[i] += 1 / total / 256;       // tempo médio parado ali, por coluna
                double dado = s.nextDouble() * total - morte[c];
                if (dado < 0) break;
                int v = 0; while (v < 3 && dado >= taxa[v]) dado -= taxa[v++];
                c += passo[v];
            }
        }
        double sorteio = media(tempo), e = erro(tempo), z = (conta - sorteio) / e;
        System.out.printf(Locale.ROOT, "      grade %.5g, sorteio %.5g +- %.2g (%.2f%%), z=%.2f%n", conta, sorteio, e, 100 * e / sorteio, z);
        certo(e / sorteio < 0.03 && Math.abs(z) < 4, "mapa com chuva, neve e água: grade bate com o sorteio");
    }

    static void relevoCercado() {
        Parametros p = new Parametros();
        Mundo m = Mundo.exemplo(); m.portalX = 8; m.portalZ = 8;
        for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++)
            m.terreno.add(new Mundo.Terreno(cx, cz, SECO, Math.max(Math.abs(cx), Math.abs(cz)) == 3 ? 1 : 0));
        double[] t = Motor.calcularGeografia(m, p).ticksPorColunaNoPortal;
        certo(Arrays.stream(t).allMatch(v -> v == 0), "portal cercado de água: nenhum tick de golem chega");
        Motor.Resultado r = Motor.simular(m, p, 1e12, true, 1);
        certo(!r.zerou && r.explosoesNoCaminho == 0 && r.golensNascidos > 0, "cercado: nascem bonecos mas não chegam ao portal");
    }

    static void relevoNoArquivo() throws Exception {
        Parametros p = new Parametros();
        Mundo m = Mundo.exemplo(); m.terreno.add(new Mundo.Terreno(-2, 3, Mundo.Tipo.QUENTE, 0.0625)); m.terreno.add(new Mundo.Terreno(16, 0, Mundo.Tipo.NEVE, 0));
        java.nio.file.Path f = java.nio.file.Files.createTempFile("t", ".txt"); m.salvar(f);
        Mundo l = Mundo.ler(f);
        String a = m.terreno.stream().map(t -> t.cx + " " + t.cz + " " + t.tipo + " " + t.fracaoAgua).toList().toString();
        String b = l.terreno.stream().map(t -> t.cx + " " + t.cz + " " + t.tipo + " " + t.fracaoAgua).toList().toString();
        certo(a.equals(b) && Motor.simular(l, p, 1e10, true, 9).anosSimulados == Motor.simular(m, p, 1e10, true, 9).anosSimulados, "salvar e ler o terreno");
        // arquivo sem terreno: mesmos números que o motor dava antes de existir o terreno
        Mundo.exemplo().salvar(f);
        double[][] antes = {{9, 6.583341072530775E9, 3.8396341E7, 90, -2075034387}, {1, 4.390431333075167E9, 2.5610622E7, 77, 1836106314}, {2, 5.180643438509848E9, 3.0212677E7, 89, 1507802918}};
        boolean igual = true;
        for (double[] x : antes) {
            Motor.Resultado r = Motor.simular(Mundo.ler(f), p, 1e10, true, (long) x[0]);
            igual &= r.anosSimulados == x[1] && r.golensNascidos == x[2] && r.eventos.size() == x[3] && r.eventos.toString().hashCode() == x[4];
        }
        certo(igual, "arquivo antigo, sem terreno: resultado idêntico ao de antes");
    }

    static void avisoDoPortalNaAgua() {
        Parametros p = new Parametros(); Mundo m = Mundo.exemplo(); m.portalX = 8; m.portalZ = 8;
        Mundo.Terreno t = new Mundo.Terreno(0, 0, SECO, 1); m.terreno.add(t);
        boolean comAgua = Motor.simular(m, p, 1000, true, 1).avisos.stream().anyMatch(a -> a.contains("debaixo d'água"));
        t.fracaoAgua = 0.5;
        boolean semAgua = Motor.simular(m, p, 1000, true, 1).avisos.stream().noneMatch(a -> a.contains("debaixo d'água"));
        certo(comAgua && semAgua, "avisa quando o portal está debaixo d'água");
    }

    static void estatistica() {
        double[] a = Estatistica.wilson(10, 100), b = Estatistica.wilson(0, 10), c = Estatistica.wilson(5, 10);
        certo(Math.abs(a[0] - 0.05523) < 1e-4 && Math.abs(a[1] - 0.17437) < 1e-4 && b[0] == 0 && Math.abs(b[1] - 0.27754) < 1e-4 && Math.abs(c[0] - 0.23659) < 1e-4 && Math.abs(c[1] - 0.76341) < 1e-4, "intervalo de Wilson");
        SplittableRandom s = new SplittableRandom(7); double[] d = new double[4000];
        for (int i = 0; i < d.length; i++) d[i] = -100 * Math.log(1 - s.nextDouble());     // exponencial de média 100
        double m = media(d), meia = 1.96 * erro(d); double[] ic = Estatistica.bootstrapDaMedia(d, 2000, 1);
        System.out.printf(Locale.ROOT, "      bootstrap %.2f a %.2f, teoria %.2f a %.2f%n", ic[0], ic[1], m - meia, m + meia);
        certo(Math.abs(ic[0] - (m - meia)) < 0.2 * meia && Math.abs(ic[1] - (m + meia)) < 0.2 * meia, "bootstrap bate com a teoria");
        List<Estatistica.Voo> v = new ArrayList<>();
        for (int i = 0; i < 30; i++) v.add(new Estatistica.Voo(Estatistica.Desfecho.LARGOU, 2500, 100, false, true));
        String zero = String.join("\n", Estatistica.resumo(v, 1000, 0, 1));
        certo(zero.contains("[tudo] saltoDaAbobora = 50.0") && zero.contains("NÃO MEDIDA") && zero.contains("menor que 0.10") && !zero.contains("chancePerderAbobora =") && !zero.contains("ATENÇÃO"), "sem perdas só informa o limite 3/N");
        for (int i = 0; i < 10; i++) v.add(new Estatistica.Voo(Estatistica.Desfecho.PERDEU, 0, 100, true, false));
        for (int i = 0; i < 5; i++) v.add(new Estatistica.Voo(Estatistica.Desfecho.SAIU, 9999, 100, false, true));
        String com = String.join("\n", Estatistica.resumo(v, 1000, 250, 1));
        certo(com.contains("[tudo] chancePerderAbobora = 0.2500") && com.contains("[começou chovendo] chancePerderAbobora = 1.0000") && com.contains("ATENÇÃO") && com.contains("chovendo em 25.0%"), "perdas, grupos e aviso de SAIU");
    }

    static void golemECreeper() {
        double[] zero = Estatistica.garwood(0), dez = Estatistica.garwood(10), mil = Estatistica.garwood(10000);
        certo(zero[0] == 0 && Math.abs(zero[1] - 3.689) < 0.001 && Math.abs(dez[0] - 4.795) < 0.001 && Math.abs(dez[1] - 18.390) < 0.001, "intervalo de Garwood: 0 e 10 casos");
        certo(Math.abs(mil[0] - 9804.9) < 2 && Math.abs(mil[1] - 10197.0) < 2, "Garwood com muitos casos");
        // caso inventado: 0,001 creeper por coluna, raio 10, ticksEntreEncontros 2000 verdadeiro
        double golemTicks = 4e6, esperados = golemTicks * 0.001 * Math.PI * 100 / 2000;
        certo(Math.abs(Estatistica.ticksEntreEncontros(0.001, 10, golemTicks, esperados) - 2000) < 1e-9, "ticksEntreEncontros pela densidade");

        Estatistica.Chuvas c = new Estatistica.Chuvas();
        Object a = new Object(), b = new Object(), d = new Object(), novo = new Object();
        c.tick(true, List.of(a)); c.tick(false, List.of(a));                     // já chovia no começo: não conta
        c.tick(true, List.of(a, b, d)); c.censurar(d); c.tick(true, List.of(a, novo)); c.tick(false, List.of(a, novo));
        c.tick(true, List.of(a, novo));                                          // chuva que não acabou
        certo(c.episodios == 1 && c.noInicio == 2 && c.noFim == 1, "sobrevivência por chuva: 1 de 2, quem saiu não conta");

        Encontros<String, String> e = new Encontros<>(10, 16);
        boolean fora = e.distancia("g", "c", 12, 0) == null && e.fecharTudo().isEmpty();
        e.distancia("g", "c", 9, 1); boolean segue = e.distancia("g", "c", 15, 2) == null && e.distancia("g", "c", 8, 3) == null;
        var fim = e.distancia("g", "c", 16.5, 4);
        boolean entre = e.distancia("g", "c", 12, 5) == null && e.fecharTudo().isEmpty();
        e.distancia("g", "c", 10, 6);
        certo(fora && segue && fim != null && fim.inicio == 1 && fim.minima == 8 && entre && e.fecharDoCreeper("c").size() == 1, "encontro começa em 10 e só recomeça depois de passar de 16");

        List<double[]> idades = new ArrayList<>(); for (int i = 0; i < 6; i++) idades.add(i == 0 ? new double[]{400, 400} : new double[0]);
        String g = String.join("\n", Estatistica.resumoGolem(new ArrayList<>(), idades, 480000, 0, 0, 0, 0, 10, 0, 1));
        certo(g.contains("difusaoDoGolem = 0.1000") && g.contains("vidaDoGolemDias: NÃO MEDIDA") && g.contains("maior que 6.67") && g.contains("menor que 6.25e-06"), "resumo do golem sem mortes");
        String k = String.join("\n", Estatistica.resumoCreeper(new ArrayList<>(), 1_000_000, 0.001, 0.001, 10, 10, 0, 1));
        certo(k.contains("ticksEntreEncontros: NÃO MEDIDO") && k.contains("chanceExplodirNoEncontro: sem dados") && k.contains("menor que 3.00"), "resumo do creeper sem encontros");
        String cc = String.join("\n", Estatistica.resumoCreeper(List.of(new Estatistica.EncontroMedido("EXPLODIU", true, 3, false), new Estatistica.EncontroMedido("GOLEM_MORREU", false, -1, true)), 1_000_000, 0.001, 0.0005, 10, 10, 5, 1));
        certo(cc.contains("Encontros no seco: 1 (1 terminados)") && cc.contains("fora da conta: 1") && cc.contains("chanceExplodirNoEncontro = 1.0000") && cc.contains("densidade do meio = 1.571e+05"), "encontro com chuva fica fora da conta");
    }

    public static void main(String[] x) throws Exception {
        certo(Math.abs(Motor.k0(1) - 0.4210244) < 1e-6 && Math.abs(Motor.k0(2) - 0.1138939) < 1e-6 && Math.abs(Motor.k0(5) - 0.00369110) < 1e-7, "Bessel K0 em 1, 2 e 5");
        Mundo m = Mundo.exemplo(); m.portalX = 330; m.blocosAcimaDoPortal = 6; m.vidaDragao = 15; m.cristais = 4;
        Parametros p = new Parametros(); p.chanceBolaAcertarCristal = 1e-3; p.chanceDragaoPertoDaExplosao = 0.05; p.chanceCairNoPortalPorTick = 0.05; p.chanceExplodirNoEncontro = 1; p.creepersPorColuna *= 20;
        int n = 3000; double[] a = new double[n], b = new double[n];
        for (int i = 0; i < n; i++) { a[i] = Motor.simular(m, p, 1e14, true, i).anosSimulados; b[i] = ingenuo(m, p, 777777 + i); }
        double z = (media(a) - media(b)) / Math.hypot(erro(a), erro(b));
        System.out.printf(Locale.ROOT, "      media motor %.0f +- %.0f, ingenuo %.0f +- %.0f, z=%.2f%n", media(a), erro(a), media(b), erro(b), z);
        certo(Math.abs(z) < 3.5, "motor e versão ingênua dão o mesmo tempo médio");
        certo(Motor.simular(m, p, 1e9, true, 5).eventos.toString().equals(Motor.simular(m, p, 1e9, true, 5).eventos.toString()), "mesma semente, mesma história");
        Mundo q = Mundo.exemplo(); q.olhos = 11;
        Motor.Resultado r = Motor.simular(q, new Parametros(), 1e12, true, 1); certo(!r.zerou && !r.caminhoAberto && r.golensNascidos > 1e6, "portal incompleto nunca zera, mas nascem bonecos");
        q = Mundo.exemplo(); q.neves.clear(); certo(Motor.simular(q, new Parametros(), 1e12, true, 1).golensNascidos == 0, "sem neve não há boneco");
        q = Mundo.exemplo(); q.aboboras.clear(); certo(Motor.simular(q, new Parametros(), 1e12, true, 1).golensNascidos == 0, "sem abóbora não há boneco");
        q = new Mundo(); certo(!Motor.simular(q, new Parametros(), 1e12, true, 1).zerou, "mundo vazio não quebra");
        double nasceu = 0; for (int i = 0; i < 100000; i++) nasceu += Motor.simular(Mundo.exemplo(), new Parametros(), 1e6, false, i).golensNascidos > 0 ? 1 : 0;
        double esperado = 1; for (double c : Motor.calcularGeografia(Mundo.exemplo(), new Parametros()).chanceVirarGolem) esperado *= 1 - c; esperado = 1 - esperado;
        System.out.printf(Locale.ROOT, "      modo fechado: %.4f mediu, %.4f esperado%n", nasceu / 100000, esperado);
        certo(Math.abs(nasceu / 100000 - esperado) < 0.002, "modo fechado bate com a conta");
        java.nio.file.Path f = java.nio.file.Files.createTempFile("m", ".txt"); Mundo.exemplo().salvar(f);
        certo(Motor.simular(Mundo.ler(f), new Parametros(), 1e10, true, 9).anosSimulados == Motor.simular(Mundo.exemplo(), new Parametros(), 1e10, true, 9).anosSimulados, "salvar e ler o mundo");
        certo(Terminal.lerAnos("2bilhoes") == 2e9 && Terminal.lerAnos("2,5milhões") == 2.5e6 && Terminal.lerAnos("mil") == 1000 && Terminal.lerAnos("1e12") == 1e12, "ler anos");
        relevoIgualAoPlano();
        relevoContraSorteio();
        relevoCercado();
        relevoNoArquivo();
        avisoDoPortalNaAgua();
        estatistica();
        golemECreeper();
    }
}
