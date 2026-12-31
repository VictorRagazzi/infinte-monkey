package macaco;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * As contas de "quem anda à toa até sumir" em cima do mapa medido, com 1 célula por chunk. Não usa o Minecraft.
 *
 * Em cada célula resolve o regime permanente da difusão com morte:
 *   soma nas 4 vizinhas de D_borda * (u_vizinha - u)  -  k * 256 * u  =  -fonte
 * A fonte vale 1 (um golem, ou uma abóbora) e u sai por coluna (por bloco²). Num mapa todo igual, u é o
 * mesmo K0(d / L) / (2 pi D) do plano infinito, com L = raiz(D / k). Fora da grade u = 0.
 *
 * Limite conhecido: com L menor que um chunk (16 blocos) a grade é grossa demais para a conta ser exata.
 * Isso só acontece onde o golem derrete (L de uns 2 blocos). Aceitamos: ali o valor é quase zero de todo jeito.
 */
class Relevo {

    static final int LADO_MAXIMO = 400;              // células por lado, no máximo
    static final double FRACAO_QUE_BLOQUEIA = 0.95;  // com tanta água o golem não entra
    private static final double COMPRIMENTOS_DE_FOLGA = 6;

    private final Mundo m;
    private final Map<Long, Mundo.Terreno> terreno = new HashMap<>();
    private int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    Relevo(Mundo m) {
        this.m = m;
        for (Mundo.Terreno t : m.terreno) { terreno.put(chave(t.cx, t.cz), t); incluir(t.cx, t.cz); }
        for (int[] a : m.aboboras) incluir(chunk(a[0]), chunk(a[2]));
        for (Mundo.Neve n : m.neves) incluir(chunk(n.x), chunk(n.z));
        if (m.temPortal) incluir(chunk(m.portalX), chunk(m.portalZ));
    }

    static int chunk(int bloco) { return Math.floorDiv(bloco, 16); }

    static long chave(int cx, int cz) { return ((long) cx << 32) | (cz & 0xffffffffL); }

    private void incluir(int cx, int cz) {
        minX = Math.min(minX, cx); maxX = Math.max(maxX, cx);
        minZ = Math.min(minZ, cz); maxZ = Math.max(maxZ, cz);
    }

    /** Para cada chunk de neve: ticks que um golem nascido lá passa em cada coluna do chunk do portal. */
    double[] tempoDoGolem(Parametros p) {
        double base = 1 / (p.vidaDoGolemDias * Motor.TICKS_POR_DIA_DE_JOGO);
        // A conta é simétrica: uma só, com a fonte no portal, vale para todos os chunks de neve.
        Janela j = new Janela(chunk(m.portalX), chunk(m.portalZ), Math.sqrt(p.difusaoDoGolem / base));
        double[] d = new double[j.nx * j.nz], morte = new double[d.length];
        for (int z = 0; z < j.nz; z++) {
            for (int x = 0; x < j.nx; x++) {
                Mundo.Terreno t = terreno.get(chave(j.x0 + x, j.z0 + z));
                // chunk não medido: chove e não tem água
                Mundo.Tipo tipo = t == null ? Mundo.Tipo.CHUVA : t.tipo;
                double agua = t == null ? 0 : t.fracaoAgua;
                double k = base;
                if (tipo == Mundo.Tipo.CHUVA) k += 1 / p.ticksAteChuva;
                if (tipo == Mundo.Tipo.QUENTE) k += 1 / p.ticksDerretendo;
                int i = z * j.nx + x;
                d[i] = agua >= FRACAO_QUE_BLOQUEIA ? 0 : p.difusaoDoGolem * (1 - agua);
                morte[i] = k * 256;
            }
        }
        return j.nasNeves(resolver(j.nx, j.nz, d, morte, j.fonte));
    }

    /**
     * Para cada chunk de neve: pousos esperados em cada coluna, de uma abóbora que sai do chunk (cx, cz).
     * A água não entra na conta: o Enderman atravessa teleportando.
     */
    double[] pousosDaAbobora(Parametros p, int cx, int cz) {
        double difusao = p.saltoDaAbobora * p.saltoDaAbobora / 4;
        Janela j = new Janela(cx, cz, Math.sqrt(difusao / p.chancePerderAbobora));
        double[] d = new double[j.nx * j.nz], morte = new double[d.length];
        java.util.Arrays.fill(d, difusao);
        java.util.Arrays.fill(morte, p.chancePerderAbobora * 256);
        return j.nasNeves(resolver(j.nx, j.nz, d, morte, j.fonte));
    }

    /** O pedaço do mundo que entra numa conta: tudo que foi medido mais uma folga de 6 alcances. */
    private class Janela {
        final int x0, z0, nx, nz, fonte;

        Janela(int fonteX, int fonteZ, double alcanceEmBlocos) {
            int folga = (int) Math.min(LADO_MAXIMO, Math.ceil(COMPRIMENTOS_DE_FOLGA * alcanceEmBlocos / 16));
            // Se não couber, a janela fica centrada na fonte. O que sobra de fora está longe demais e vale 0.
            boolean cabeX = (long) maxX - minX + 1 + 2 * folga <= LADO_MAXIMO;
            boolean cabeZ = (long) maxZ - minZ + 1 + 2 * folga <= LADO_MAXIMO;
            x0 = cabeX ? minX - folga : fonteX - LADO_MAXIMO / 2;
            z0 = cabeZ ? minZ - folga : fonteZ - LADO_MAXIMO / 2;
            nx = cabeX ? maxX - minX + 1 + 2 * folga : LADO_MAXIMO;
            nz = cabeZ ? maxZ - minZ + 1 + 2 * folga : LADO_MAXIMO;
            fonte = (fonteZ - z0) * nx + (fonteX - x0);
        }

        double[] nasNeves(double[] u) {
            double[] valores = new double[m.neves.size()];
            for (int n = 0; n < valores.length; n++) {
                int x = chunk(m.neves.get(n).x) - x0, z = chunk(m.neves.get(n).z) - z0;
                if (x >= 0 && x < nx && z >= 0 && z < nz) valores[n] = Math.max(0, u[z * nx + x]);
            }
            return valores;
        }
    }

    /**
     * Gradiente conjugado com precondicionador diagonal (a matriz é simétrica e positiva definida).
     * d = difusão de cada célula (0 = bloqueada), morte = k * 256, fonte = índice da célula com a fonte.
     */
    static double[] resolver(int nx, int nz, double[] d, double[] morte, int fonte) {
        int n = nx * nz;
        double[] u = new double[n];
        if (d[fonte] <= 0) return u;                 // fonte dentro d'água: ninguém sai nem chega
        double[] lesteOeste = new double[n], norteSul = new double[n], diagonal = morte.clone();
        for (int i = 0; i < n; i++) {
            int x = i % nx, z = i / nx;
            if (x + 1 < nx) {
                double c = borda(d[i], d[i + 1]);
                lesteOeste[i] = c; diagonal[i] += c; diagonal[i + 1] += c;
            }
            if (z + 1 < nz) {
                double c = borda(d[i], d[i + nx]);
                norteSul[i] = c; diagonal[i] += c; diagonal[i + nx] += c;
            }
            // lados que dão para fora da grade, onde u = 0
            if (x == 0) diagonal[i] += d[i];
            if (x == nx - 1) diagonal[i] += d[i];
            if (z == 0) diagonal[i] += d[i];
            if (z == nz - 1) diagonal[i] += d[i];
        }

        double[] resto = new double[n], ajustado = new double[n], direcao = new double[n], produto = new double[n];
        resto[fonte] = 1;
        ajustado[fonte] = direcao[fonte] = 1 / diagonal[fonte];
        double antes = ajustado[fonte];
        double limite = 1e-20;                       // (resíduo relativo de 1e-10) ao quadrado
        for (int volta = 0; volta < 100_000; volta++) {
            double curvatura = 0;
            for (int i = 0; i < n; i++) {
                double v = diagonal[i] * direcao[i];
                if (i % nx > 0) v -= lesteOeste[i - 1] * direcao[i - 1];
                if (i % nx < nx - 1) v -= lesteOeste[i] * direcao[i + 1];
                if (i >= nx) v -= norteSul[i - nx] * direcao[i - nx];
                if (i < n - nx) v -= norteSul[i] * direcao[i + nx];
                produto[i] = v;
                curvatura += v * direcao[i];
            }
            double passo = antes / curvatura, sobra = 0, agora = 0;
            for (int i = 0; i < n; i++) {
                u[i] += passo * direcao[i];
                resto[i] -= passo * produto[i];
                sobra += resto[i] * resto[i];
                ajustado[i] = resto[i] / diagonal[i];
                agora += resto[i] * ajustado[i];
            }
            if (sobra <= limite) return u;
            for (int i = 0; i < n; i++) direcao[i] = ajustado[i] + agora / antes * direcao[i];
            antes = agora;
        }
        throw new IllegalStateException("A conta do relevo não convergiu.");
    }

    /** Difusão através da borda entre duas células: média harmônica. */
    private static double borda(double a, double b) { return a > 0 && b > 0 ? 2 * a * b / (a + b) : 0; }
}
