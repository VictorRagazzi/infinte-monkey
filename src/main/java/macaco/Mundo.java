package macaco;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** O que foi medido no mundo. Não depende do Minecraft: pode ser salvo e lido de um arquivo de texto. */
public class Mundo {

    /** Um chunk que tem pilhas de 2 blocos de neve com ar em cima (onde um boneco pode nascer). */
    public static class Neve {
        public int x, y, z;       // uma das pilhas do chunk: posição do bloco de neve de baixo
        public int quantidade;    // quantas pilhas existem no chunk

        public Neve(int x, int y, int z, int quantidade) {
            this.x = x; this.y = y; this.z = z; this.quantidade = quantidade;
        }
    }

    /** Como é o tempo num chunk, para o boneco de neve. */
    public enum Tipo {
        NEVE,     // neva: o golem está a salvo
        CHUVA,    // chove: o golem morre na primeira chuva
        SECO,     // nunca cai nada do céu e não derrete
        QUENTE    // o golem derrete
    }

    /** O terreno de um chunk medido. */
    public static class Terreno {
        public int cx, cz;            // coordenadas do chunk
        public Tipo tipo;
        public double fracaoAgua;     // parte da superfície que é água, de 0 a 1

        public Terreno(int cx, int cz, Tipo tipo, double fracaoAgua) {
            this.cx = cx; this.cz = cz; this.tipo = tipo; this.fracaoAgua = fracaoAgua;
        }
    }

    public List<int[]> aboboras = new ArrayList<>();   // {x, y, z} de cada abóbora esculpida
    public List<Neve> neves = new ArrayList<>();
    public List<Terreno> terreno = new ArrayList<>();  // vazio = sem mapa: a conta usa um plano sem relevo
    public long nevesCobertas = 0;                     // pilhas tampadas por camada de neve (não servem)
    public long colunasVarridas = 0;

    public boolean temPortal = false;
    public int portalX, portalY, portalZ;
    public int olhos = 0;                              // 12 = portal aceso
    public int blocosAcimaDoPortal = 0;                // blocos sólidos entre a sala e a superfície

    public int cristais = 10;
    public double vidaDragao = 200;

    /** Mundo inventado, só para experimentar o simulador fora do jogo. */
    public static Mundo exemplo() {
        Mundo m = new Mundo();
        m.colunasVarridas = 1024 * 1024;
        for (int i = 0; i < 6; i++) m.aboboras.add(new int[]{i * 4, 70, 0});
        for (int i = 0; i < 20; i++) m.neves.add(new Neve(250 + 16 * (i % 5), 90, 16 * (i / 5), 40));
        m.temPortal = true;
        m.portalX = 450; m.portalY = 30; m.portalZ = 60;
        m.olhos = 12;
        m.blocosAcimaDoPortal = 28;
        return m;
    }

    public void salvar(Path arquivo) throws IOException {
        List<String> linhas = new ArrayList<>();
        linhas.add("varrido " + colunasVarridas + " " + nevesCobertas);
        if (temPortal) linhas.add("portal " + portalX + " " + portalY + " " + portalZ + " " + olhos + " " + blocosAcimaDoPortal);
        linhas.add("dragao " + cristais + " " + vidaDragao);
        for (int[] a : aboboras) linhas.add("abobora " + a[0] + " " + a[1] + " " + a[2]);
        for (Neve n : neves) linhas.add("neve " + n.x + " " + n.y + " " + n.z + " " + n.quantidade);
        for (Terreno t : terreno) linhas.add("terreno " + t.cx + " " + t.cz + " " + t.tipo + " " + t.fracaoAgua);
        Files.write(arquivo, linhas);
    }

    public static Mundo ler(Path arquivo) throws IOException {
        Mundo m = new Mundo();
        for (String linha : Files.readAllLines(arquivo)) {
            String[] p = linha.trim().split("\\s+");
            switch (p[0].toLowerCase(Locale.ROOT)) {
                case "varrido" -> { m.colunasVarridas = Long.parseLong(p[1]); m.nevesCobertas = Long.parseLong(p[2]); }
                case "portal" -> {
                    m.temPortal = true;
                    m.portalX = Integer.parseInt(p[1]); m.portalY = Integer.parseInt(p[2]); m.portalZ = Integer.parseInt(p[3]);
                    m.olhos = Integer.parseInt(p[4]); m.blocosAcimaDoPortal = Integer.parseInt(p[5]);
                }
                case "dragao" -> { m.cristais = Integer.parseInt(p[1]); m.vidaDragao = Double.parseDouble(p[2]); }
                case "abobora" -> m.aboboras.add(new int[]{Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])});
                case "neve" -> m.neves.add(new Neve(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])));
                case "terreno" -> m.terreno.add(new Terreno(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Tipo.valueOf(p[3]), Double.parseDouble(p[4])));
                default -> { }
            }
        }
        return m;
    }
}
