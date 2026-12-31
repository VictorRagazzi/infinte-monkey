package macaco;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Quem está "em encontro" com quem. Começa quando a distância fica dentro de entrada; o mesmo par só
 * conta de novo depois de se afastar além de saida. Não usa o Minecraft.
 */
class Encontros<G, C> {

    static class Encontro<G, C> {
        final G golem;
        final C creeper;
        final long inicio;
        double minima;
        Encontro(G golem, C creeper, long inicio, double distancia) {
            this.golem = golem; this.creeper = creeper; this.inicio = inicio; this.minima = distancia;
        }
    }

    private record Par<G, C>(G golem, C creeper) { }

    final double entrada, saida;
    private final Map<Par<G, C>, Encontro<G, C>> abertos = new LinkedHashMap<>();

    Encontros(double entrada, double saida) { this.entrada = entrada; this.saida = saida; }

    /** Informa a distância de um par neste tick. Devolve o encontro se ele acabou por separação. */
    Encontro<G, C> distancia(G golem, C creeper, double d, long tick) {
        Par<G, C> par = new Par<>(golem, creeper);
        Encontro<G, C> e = abertos.get(par);
        if (e == null) {
            if (d <= entrada) abertos.put(par, new Encontro<>(golem, creeper, tick, d));
            return null;
        }
        e.minima = Math.min(e.minima, d);
        return d > saida ? abertos.remove(par) : null;
    }

    List<Encontro<G, C>> fecharDoGolem(G golem) { return fechar(e -> e.golem == golem); }

    List<Encontro<G, C>> fecharDoCreeper(C creeper) { return fechar(e -> e.creeper == creeper); }

    List<Encontro<G, C>> fecharTudo() { return fechar(e -> true); }

    private List<Encontro<G, C>> fechar(Predicate<Encontro<G, C>> quais) {
        List<Encontro<G, C>> fechados = new ArrayList<>();
        for (Iterator<Encontro<G, C>> i = abertos.values().iterator(); i.hasNext(); ) {
            Encontro<G, C> e = i.next();
            if (quais.test(e)) { fechados.add(e); i.remove(); }
        }
        return fechados;
    }
}
