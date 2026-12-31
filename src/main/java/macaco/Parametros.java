package macaco;

import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Números usados na simulação. Todos viram linhas do arquivo config/macaco-infinito.properties.
 *
 * REGRA DO JOGO = número tirado do código do Minecraft.
 * CHUTE         = estimativa minha. Mude e veja como o resultado muda.
 */
public class Parametros {

    // ---- REGRA DO JOGO ----
    public double chancePegarPorTick = 1.0 / 20;       // Enderman de mãos vazias tenta pegar um bloco
    public double celulasPegar = 4 * 3 * 4;            // e sorteia 1 posição nessa caixa ao redor dele
    public double chanceSoltarPorTick = 1.0 / 2000;    // Enderman carregando tenta soltar
    public double raioDoGolem = 10;                    // alcance da bola de neve
    public double raioExplosaoCreeper = 3;
    public double ticksAteChuva = 60250;               // espera média até chover: tempo seco sorteado de 12000 a 180000 ticks, E[D²]/(2 E[D])
    public double ticksDerretendo = 40;                // tempo que o golem aguenta onde derrete

    // ---- CONTA APROXIMADA: limite de 70 monstros por 289 chunks x peso de spawn de cada mob ----
    public double endermenPorColuna = 70.0 * 10 / 515 / (289 * 256);
    public double creepersPorColuna = 70.0 * 100 / 515 / (289 * 256);

    // ---- CHUTE ----
    public double fracaoNaSuperficie = 0.3;            // o resto nasce em caverna
    public double saltoDaAbobora = 60;                 // blocos que ela anda cada vez que é carregada
    public double chancePerderAbobora = 0.10;          // Enderman morre (chuva, por exemplo) e ela some
    public double vidaDoGolemDias = 20;                // dias de jogo; chuva mata boneco de neve
    public double difusaoDoGolem = 0.1;                // blocos² por tick andando à toa
    public double ticksEntreEncontros = 2000;          // tempo até um creeper novo cruzar com o golem
    public double chanceExplodirNoEncontro = 0.5;
    public double chanceGolemMorrerNaExplosao = 0.9;
    public double raioDoPoco = 4;                      // explosões até essa distância cavam o caminho do portal
    public double blocosPorExplosao = 2;               // profundidade cavada por explosão
    public double chanceCairNoPortalPorTick = 0.001;   // mob em cima do poço aberto
    public double vidaDoGolemNoEndDias = 36500;
    public double vidaDoCreeperNoEndDias = 365;
    public double chanceBolaAcertarCristal = 1e-7;     // bola perdida que acerta um cristal específico
    public double dificuldadeCristalComGrade = 0.1;    // os 2 últimos são protegidos por grade
    public double chanceDragaoPertoDaExplosao = 2e-4;
    public double areaDaIlhaDoEnd = 30000;
    public double anosReaisPorAboboraNova = 1;         // só no modo "renovavel"

    public static Parametros ler(Path arquivo) throws IOException {
        Parametros p = new Parametros();
        if (!Files.exists(arquivo)) {
            p.salvar(arquivo);
            return p;
        }
        Properties props = new Properties();
        try (Reader r = Files.newBufferedReader(arquivo)) { props.load(r); }
        for (Field f : campos()) {
            String texto = props.getProperty(f.getName());
            if (texto == null) continue;
            double valor;
            try { valor = Double.parseDouble(texto.trim()); }
            catch (NumberFormatException e) { throw new IOException(f.getName() + " não é um número: " + texto); }
            if (!(valor > 0) || Double.isInfinite(valor)) throw new IOException(f.getName() + " precisa ser maior que zero");
            boolean chance = f.getName().startsWith("chance") || f.getName().startsWith("fracao") || f.getName().startsWith("dificuldade");
            if (chance && valor > 1) throw new IOException(f.getName() + " é uma probabilidade: vai de 0 a 1");
            try { f.setDouble(p, valor); } catch (IllegalAccessException e) { throw new IOException(e); }
        }
        return p;
    }

    public void salvar(Path arquivo) throws IOException {
        List<String> linhas = new ArrayList<>();
        linhas.add("# Macaco Infinito. Explicação de cada número: LEIAME.md");
        for (Field f : campos()) {
            try { linhas.add(f.getName() + "=" + f.getDouble(this)); } catch (IllegalAccessException e) { throw new IOException(e); }
        }
        if (arquivo.getParent() != null) Files.createDirectories(arquivo.getParent());
        Files.write(arquivo, linhas);
    }

    private static List<Field> campos() {
        List<Field> lista = new ArrayList<>();
        for (Field f : Parametros.class.getFields())
            if (f.getType() == double.class && !Modifier.isStatic(f.getModifiers())) lista.add(f);
        return lista;
    }
}
