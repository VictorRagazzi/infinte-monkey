package macaco;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

/** Roda a simulação sem abrir o Minecraft: java -jar macaco-infinito-1.0.0.jar 2000000000 */
public class Terminal {

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            System.out.println("Uso: java -jar macaco-infinito-1.0.0.jar <anos> [renovavel|fechado] [semente=N] [mundo=arquivo.txt] [config=arquivo.properties] [vezes=N]");
            return;
        }
        double anos = lerAnos(args[0]);
        boolean renovavel = true;
        long semente = System.nanoTime();
        int vezes = 1;
        Mundo mundo = null;
        Parametros p = new Parametros();
        for (int i = 1; i < args.length; i++) {
            String a = args[i];
            if (a.equals("fechado")) renovavel = false;
            else if (a.equals("renovavel")) renovavel = true;
            else if (a.startsWith("semente=")) semente = Long.parseLong(a.substring(8));
            else if (a.startsWith("vezes=")) vezes = Integer.parseInt(a.substring(6));
            else if (a.startsWith("mundo=")) mundo = Mundo.ler(Path.of(a.substring(6)));
            else if (a.startsWith("config=")) p = Parametros.ler(Path.of(a.substring(7)));
            else { System.out.println("Não entendi: " + a); return; }
        }
        if (mundo == null) {
            System.out.println("(usando um mundo inventado; no jogo, /macaco varrer mede o seu mundo de verdade)");
            mundo = Mundo.exemplo();
        }
        if (vezes > 1) {
            System.out.println(chance(mundo, p, anos, renovavel, semente, vezes));
            return;
        }
        System.out.println("Semente " + semente);
        Motor.Resultado r = Motor.simular(mundo, p, anos, renovavel, semente);
        r.avisos.forEach(a -> System.out.println("! " + a));
        r.eventos.forEach(System.out::println);
        System.out.println();
        Motor.relatorio(r).forEach(System.out::println);
    }

    /** Aceita 1000, 2.5e9, 10mil, 3milhoes, 2bilhoes, 1trilhao. */
    public static double lerAnos(String texto) {
        String t = texto.toLowerCase().replace("õ", "o").replace("ã", "a").replace("_", "");
        double vezes = 1;
        String[] nomes = {"trilhoes", "trilhao", "bilhoes", "bilhao", "milhoes", "milhao", "mil"};
        double[] valores = {1e12, 1e12, 1e9, 1e9, 1e6, 1e6, 1e3};
        for (int i = 0; i < nomes.length; i++) {
            if (t.endsWith(nomes[i])) { vezes = valores[i]; t = t.substring(0, t.length() - nomes[i].length()); break; }
        }
        double anos;
        try { anos = (t.isEmpty() ? 1 : Double.parseDouble(t.replace(',', '.'))) * vezes; }
        catch (NumberFormatException e) { throw new IllegalArgumentException("não entendi o número de anos: " + texto + " (exemplos: 1000, 2.5bilhoes, 1trilhao)"); }
        if (!(anos > 0) || anos > 1e15) throw new IllegalArgumentException("use um número de anos maior que 0 e até 1e15");
        return anos;
    }

    /** Repete a simulação várias vezes e conta quantas zeraram. */
    public static String chance(Mundo m, Parametros p, double anos, boolean renovavel, long semente, int vezes) {
        double[] quando = new double[vezes];
        int zeraram = 0;
        Motor.Geografia g = Motor.calcularGeografia(m, p);
        for (int i = 0; i < vezes; i++) {
            Motor.Resultado r = Motor.simular(m, p, g, anos, renovavel, semente + i);
            quando[i] = r.zerou ? r.anosSimulados : Double.POSITIVE_INFINITY;
            if (r.zerou) zeraram++;
        }
        Arrays.sort(quando);
        double meio = quando[vezes / 2];
        return "Zerou em " + zeraram + " de " + vezes + " simulações de " + Motor.numero(anos) + " anos"
                + (Double.isInfinite(meio) ? "." : ". Metade zerou até o ano " + Motor.numero(meio) + ".");
    }
}
