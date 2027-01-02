package macaco;
import java.util.*;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.monster.Creeper;
/** Digita os comandos num servidor de mentira (testes/fake) que imita as classes do Minecraft. */
public class TesteMod {
    static MinecraftServer s; static CommandSourceStack eu; static CommandDispatcher<CommandSourceStack> d = new CommandDispatcher<>();
    static int cmd(String c) throws Exception { System.out.println("> /" + c); return d.execute(c, eu); }
    static void ticks(int n) { for (int i = 0; i < n; i++) { while (!s.q.isEmpty()) s.q.poll().run(); ServerTickEvents.END_SERVER_TICK.l.get(0).onEndTick(s); } }
    static void certo(boolean b, String o) { System.out.println((b ? "OK    " : "FALHOU ") + o); if (!b) System.exit(1); }
    static void novo() {
        s = new MinecraftServer(); eu = new CommandSourceStack(s); ServerLevel o = s.overworld();
        o.precipitacao = (x, z) -> x >= 32 ? Biome.Precipitation.SNOW : x < -64 ? Biome.Precipitation.NONE : Biome.Precipitation.RAIN;
        o.derrete = (x, z) -> z >= 64;
        for (int x = 16; x < 32; x++) for (int z = -48; z < -32; z++) o.por(x, 63, z, "Block{minecraft:water}[level=0]");
        o.por(3, 64, 3, "Block{minecraft:carved_pumpkin}[facing=north]");
        for (int x = 40; x < 60; x++) for (int z = 0; z < 10; z++) { o.por(x, 64, z, "Block{minecraft:snow_block}"); o.por(x, 65, z, "Block{minecraft:snow_block}"); if (z == 0) o.por(x, 66, z, "Block{minecraft:snow}[layers=1]"); }
        for (int i = -1; i <= 1; i++) { m(o, i, -2, "south"); m(o, i, 2, "north"); m(o, -2, i, "east"); m(o, 2, i, "west"); }
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 31; y < 35; y++) o.por(-60 + x, y, -60 + z, "Block{minecraft:air}");
        o.e.add(new LivingEntity("creeper", 10, 64, 10)); o.e.add(new LivingEntity("creeper", 200, 64, 10)); o.e.add(new Enderman()); o.e.add(new Entity("item", 1, 64, 1));
    }
    static void m(ServerLevel o, int dx, int dz, String f) { o.por(-60 + dx, 30, -60 + dz, "Block{minecraft:end_portal_frame}[eye=" + (dx == 0) + ",facing=" + f + "]"); }
    static List<Enderman> vivos() { return s.overworld().e.stream().filter(x -> x instanceof Enderman en && en.marcas.contains("macaco_medicao") && !en.isRemoved()).map(x -> (Enderman) x).toList(); }
    static List<SnowGolem> golens() { return s.overworld().e.stream().filter(x -> x instanceof SnowGolem && !x.isRemoved()).map(x -> (SnowGolem) x).toList(); }
    static List<Creeper> creepers() { return s.overworld().e.stream().filter(x -> x instanceof Creeper && !x.isRemoved()).map(x -> (Creeper) x).toList(); }
    static void comecar(MacacoInfinitoMod mod, String comando) throws Exception {
        cmd(comando); for (int i = 0; i < 1000 && mod.medicao != null && !mod.medicao.medindo; i++) ticks(1);
    }
    /** Espera o resumo, que é feito em outra thread, e devolve o CSV. */
    static List<String> csvNoFim(int antes) throws Exception {
        for (int i = 0; i < 500 && eu.ditos.stream().skip(antes).noneMatch(t -> t.contains("Viagens uma a uma")); i++) { Thread.sleep(20); ticks(1); }
        String fim = eu.ditos.stream().skip(antes).filter(t -> t.contains("Viagens uma a uma")).findFirst().orElseThrow();
        return java.nio.file.Files.readAllLines(java.nio.file.Path.of(fim.substring(fim.indexOf(": ") + 2)));
    }
    static void ativosEEnxuto(MacacoInfinitoMod mod) throws Exception {
        for (String opcao : new String[]{"", " parados"}) {
            novo(); ticks(1); comecar(mod, "macaco medir abobora 0 0 4 2 100" + opcao);
            Enderman e = vivos().get(0); e.setNoActionTime(500); ticks(1);
            certo(e.getNoActionTime() == (opcao.isEmpty() ? 0 : 500), opcao.isEmpty() ? "mobs ativos: zera o tempo sem ação" : "parados: não mexe no tempo sem ação");
            String cabecalho = java.nio.file.Files.readString(mod.medicao.csv);
            int antes = eu.ditos.size(); cmd("macaco medir parar"); List<String> csv = csvNoFim(antes);
            certo(csv.contains("# mobsAtivos=" + opcao.isEmpty()) && csv.contains("# enxuto=false"), "cabeçalho mobsAtivos=" + opcao.isEmpty());
        }
        for (String fim : new String[]{"sem enxuto", "normal", "parar", "servidor"}) {
            novo(); ticks(1); ServerLevel o = s.overworld();
            Mob vaca = new Mob("cow", 10, 64, 10), longe = new Mob("cow", 500, 64, 0); LivingEntity suporte = new LivingEntity("armor_stand", 5, 64, 5);
            o.e.add(vaca); o.e.add(longe); o.e.add(suporte);
            boolean enxuto = !fim.equals("sem enxuto");
            comecar(mod, "macaco medir abobora 0 0 4 2 20" + (enxuto ? " enxuto" : ""));
            certo(o.regras.randomTick == (enxuto ? 0 : 3) && vaca.isRemoved() == enxuto && !longe.isRemoved() && !suporte.isRemoved() && vivos().size() == 2,
                    fim + ": mobs da área apagados e random tick 0 só no modo enxuto");
            if (fim.equals("parar")) cmd("macaco medir parar");
            else if (fim.equals("servidor")) ServerLifecycleEvents.SERVER_STOPPING.l.get(0).onServerStopping(s);
            else ticks(30);
            certo(mod.medicao == null && o.regras.randomTick == 3, fim + ": random tick volta a 3");
        }
    }
    static void medirGolem(MacacoInfinitoMod mod) throws Exception {
        novo(); ticks(1); ServerLevel o = s.overworld();
        comecar(mod, "macaco medir golem 0 0 8 3 1100 monstros");
        List<SnowGolem> g = golens();
        certo(g.size() == 3 && creepers().size() == 4 && o.e.stream().filter(x -> x instanceof Mob m && m.finalizado).count() >= 16, "3 golens e monstros na densidade do modelo");
        certo(creepers().stream().allMatch(c -> g.stream().allMatch(b -> Math.hypot(c.getX() - b.getX(), c.getZ() - b.getZ()) >= 24)), "monstros nascem longe dos golens");
        ticks(10); g.get(0).morrer("mob_attack", creepers().get(0)); g.get(1).snapTo(500, 64, 0); creepers().get(1).morrer("onFire"); ticks(1);
        certo(golens().size() == 3 && creepers().size() == 4 && !golens().contains(g.get(0)) && !golens().contains(g.get(1)), "repõe golens e monstros");
        o.chovendo = true; ticks(5); golens().get(0).morrer("drown"); ticks(5); o.chovendo = false; ticks(1);
        int antes = eu.ditos.size(); ticks(1100); List<String> csv = csvNoFim(antes);
        certo(csv.stream().anyMatch(t -> t.contains(",MORREU,mob_attack,creeper,false,")) && csv.stream().anyMatch(t -> t.contains(",MORREU,drown,,true,")) && csv.stream().anyMatch(t -> t.contains(",SAIU,")) && csv.stream().filter(t -> t.contains(",INCOMPLETO,")).count() == 3, "CSV das vidas");
        java.nio.file.Path ultimo = java.nio.file.Path.of(eu.ditos.stream().skip(antes).filter(t -> t.contains("Viagens uma a uma")).findFirst().orElseThrow().split(": ", 2)[1].replace(".csv", "-idades.csv"));
        certo(java.nio.file.Files.readAllLines(ultimo).size() >= 2, "CSV das idades");
        eu.ditos.stream().skip(antes).forEach(System.out::println);
        certo(eu.ditos.stream().skip(antes).anyMatch(t -> t.contains("sobreviver a uma chuva = 0.6667")) && golens().isEmpty() && creepers().isEmpty(), "sobrevivência à chuva 2 de 3, e limpa tudo");
    }
    /** Os bonecos deixam camadas de neve: com o chão todo coberto ainda tem de haver lugar para nascer. */
    static void nascerNaNeve(MacacoInfinitoMod mod) throws Exception {
        novo(); ticks(1); ServerLevel o = s.overworld();
        for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) o.por(x, 64, z, "Block{minecraft:snow}");
        comecar(mod, "macaco medir golem 0 0 4 3 100");
        certo(golens().size() == 3 && golens().stream().allMatch(g -> g.getY() == 64), "golem nasce em cima de camada de neve");
        cmd("macaco medir parar");
    }
    static void medirCreeper(MacacoInfinitoMod mod) throws Exception {
        novo(); ticks(1); ServerLevel o = s.overworld();
        comecar(mod, "macaco medir creeper 0 0 8 1 200");
        SnowGolem g = golens().get(0); g.snapTo(0.5, 64, 0.5); Creeper c = creepers().get(0);
        c.snapTo(5.5, 64, 0.5); ticks(1); c.snapTo(30.5, 64, 0.5); ticks(1);                  // encontra e separa
        c.snapTo(5.5, 64, 0.5); ticks(1); c.snapTo(2.5, 64, 0.5); c.inchado = 0.5f; ticks(1);   // volta e incha
        for (int y = 61; y < 64; y++) o.por(3, y, 0, "Block{minecraft:air}");
        c.inchado = 1.1f; c.discard(); g.morrer("explosion.player", c); ticks(1);
        SnowGolem g2 = golens().get(0); Creeper c2 = creepers().get(0); g2.snapTo(0.5, 64, 0.5); c2.snapTo(4.5, 64, 0.5); ticks(1); c2.morrer("onFire"); ticks(1);
        int antes = eu.ditos.size(); cmd("macaco medir parar"); List<String> csv = csvNoFim(antes);
        csv.forEach(System.out::println); eu.ditos.stream().skip(antes).forEach(System.out::println);
        certo(csv.stream().anyMatch(t -> t.contains(",SEPAROU,false,")), "encontro que acaba por separação");
        certo(csv.stream().anyMatch(t -> t.contains(",EXPLODIU,true,") && t.contains(",-1,") == false && t.matches(".*,3,[0-9.]+,false$")), "explosão: golem morreu, cratera de 3");
        certo(csv.stream().anyMatch(t -> t.contains(",CREEPER_MORREU,false,")), "creeper que morre de outro jeito não conta como explosão");
    }
    static void medir(MacacoInfinitoMod mod) throws Exception {
        novo(); ticks(1); ServerLevel o = s.overworld(); o.forcados.add(0L);      // o chunk 0,0 já era forçado por outra pessoa
        certo(cmd("macaco medir abobora 0 0 30 3 100") == 0 && cmd("macaco medir parar") == 0, "medição com raio demais e parar sem medição são recusados");
        cmd("macaco medir abobora 0 0 4 3 100"); certo(cmd("macaco medir abobora 0 0 4 3 100") == 0, "uma medição por vez");
        for (int i = 0; i < 1000 && vivos().isEmpty(); i++) ticks(1);
        certo(vivos().size() == 3 && o.forcados.size() == 81 && s.tickRateManager().pedido == 100, "3 endermans, 81 chunks forçados, sprint pedido");
        List<Enderman> e = vivos(); ticks(5);
        Enderman larga = e.get(0), morre = e.get(1), foge = e.get(2);
        int bx = (int) Math.floor(larga.getX()) + 1, by = (int) larga.getY(), bz = (int) Math.floor(larga.getZ());
        o.por(bx, by, bz, "Block{minecraft:carved_pumpkin}[facing=north]"); larga.b = null;
        morre.morrer("drown"); ItemEntity caiu = new ItemEntity(Items.CARVED_PUMPKIN, morre.getX(), morre.getY(), morre.getZ()), outro = new ItemEntity(Items.ENDER_PEARL, 500, 64, 500); o.e.add(caiu); o.e.add(outro);
        foge.snapTo(200, 64, 0);
        ticks(1);
        certo(o.getBlockState(new BlockPos(bx, by, bz)).isAir(), "a abóbora largada é retirada");
        certo(caiu.isRemoved() && !outro.isRemoved(), "limpa só o item que ele derrubou");
        certo(vivos().size() == 3 && Collections.disjoint(vivos(), e), "cada viagem usa um Enderman novo");
        for (int i = 0; i < 200 && mod.medicao != null; i++) ticks(1);
        for (int i = 0; i < 300 && eu.ditos.stream().noneMatch(t -> t.contains("Viagens uma a uma")); i++) { Thread.sleep(20); ticks(1); }
        certo(mod.medicao == null && vivos().isEmpty() && o.forcados.equals(Set.of(0L)) && s.tickRateManager().pedido == 0, "no fim limpa e só solta o que forçou");
        String fim = eu.ditos.stream().filter(t -> t.contains("Viagens uma a uma")).findFirst().orElse("");
        java.nio.file.Path csv = java.nio.file.Path.of(fim.substring(fim.indexOf(": ") + 2));
        List<String> linhas = java.nio.file.Files.readAllLines(csv); linhas.forEach(System.out::println);
        certo(linhas.stream().anyMatch(t -> t.contains(",LARGOU,bloco,")) && linhas.stream().anyMatch(t -> t.contains(",PERDEU,drown,")) && linhas.stream().anyMatch(t -> t.contains(",SAIU,borda,")) && linhas.stream().filter(t -> t.contains(",INCOMPLETO,")).count() == 3, "CSV com os quatro desfechos");
        cmd("macaco medir abobora 0 0 2 1 1000"); ticks(3); cmd("macaco medir parar");
        certo(mod.medicao == null && vivos().isEmpty() && o.forcados.equals(Set.of(0L)), "parar limpa tudo");
        cmd("macaco medir abobora 0 0 2 1 1000"); ticks(3); ServerLifecycleEvents.SERVER_STOPPING.l.get(0).onServerStopping(s);
        certo(mod.medicao == null && vivos().isEmpty() && o.forcados.equals(Set.of(0L)), "fechar o servidor limpa tudo");
    }
    public static void main(String[] a) throws Exception {
        novo(); MacacoInfinitoMod mod = new MacacoInfinitoMod(); mod.onInitialize();
        CommandRegistrationCallback.EVENT.l.get(0).register(d, null, Commands.CommandSelection.ALL);
        cmd("macaco"); certo(cmd("macaco simular 10") == 0, "simular sem medir é recusado");
        cmd("macaco varrer 5"); for (int i = 0; i < 5000 && !mod.chunksNaFila.isEmpty(); i++) ticks(1);
        certo(mod.mundo.colunasVarridas == 121 * 256, "varreu 121 chunks");
        certo(mod.mundo.aboboras.size() == 1, "1 abóbora"); certo(mod.mundo.neves.stream().mapToInt(n -> n.quantidade).sum() == 180 && mod.mundo.nevesCobertas == 20, "180 pilhas livres, 20 cobertas");
        certo(mod.mundo.neves.stream().allMatch(n -> n.y == 64), "posição da pilha é o bloco de baixo");
        certo(mod.mundo.temPortal && mod.mundo.portalX == -60 && mod.mundo.portalZ == -60 && mod.mundo.olhos == 2, "portal no centro certo, 2 olhos"); certo(mod.mundo.blocosAcimaDoPortal == 29, "blocos acima = " + mod.mundo.blocosAcimaDoPortal);
        certo(cmd("macaco varrer 5") == 0, "não varre a mesma área duas vezes");
        long[] porTipo = new long[4]; for (Mundo.Terreno t : mod.mundo.terreno) porTipo[t.tipo.ordinal()]++;
        certo(mod.mundo.terreno.size() == 121 && Arrays.equals(porTipo, new long[]{36, 54, 9, 22}), "terreno: neve, chuva, seco, quente = " + Arrays.toString(porTipo));
        certo(mod.mundo.terreno.stream().filter(t -> t.fracaoAgua > 0).allMatch(t -> t.cx == 1 && t.cz == -3 && t.fracaoAgua == 1) && mod.mundo.terreno.stream().anyMatch(t -> t.fracaoAgua == 1), "água medida só no lago");
        cmd("macaco mundo"); certo(eu.ditos.get(eu.ditos.size() - 1).contains("36 neve, 54 chuva, 9 seco, 22 quente"), "/macaco mundo conta o terreno");
        cmd("macaco completarportal"); System.out.println(s.getCommands().feitos.get(0)); certo(s.getCommands().feitos.size() == 13 && s.getCommands().feitos.get(12).endsWith("fill -61 30 -61 -59 30 -59 minecraft:end_portal"), "12 olhos + 9 blocos de portal");
        cmd("macaco simular 1trilhao"); for (int i = 0; i < 200 && mod.ultimo == null; i++) { Thread.sleep(20); ticks(1); } certo(mod.ultimo != null && mod.ultimo.zerou, "simulou e zerou"); ticks(800);
        certo(eu.ditos.stream().anyMatch(t -> t.contains("DRAGÃO MORREU")), "contou no chat"); 
        cmd("macaco chance 100bilhoes fechado"); Thread.sleep(800); ticks(2);
        certo(cmd("macaco aplicar") == 0, "aplicar pede confirmação");
        s.getCommands().feitos.clear(); s.fim().e.add(new LivingEntity("ender_dragon", 0, 80, 0)); for (int i = 0; i < 10; i++) s.fim().e.add(new Entity("end_crystal", 0, 80, 0));
        mod.ultimo.golensVivos.add(new int[]{41, 64, 2}); cmd("macaco aplicar confirmar"); ticks(120); s.getCommands().feitos.forEach(System.out::println);
        certo(s.getCommands().feitos.stream().anyMatch(t -> t.contains("kill @e[type=minecraft:ender_dragon]")) && s.getCommands().feitos.stream().anyMatch(t -> t.contains("limit=10")), "aplicou no End");
        cmd("macaco mobs 100"); certo(eu.ditos.get(eu.ditos.size() - 1).contains("1x") , "mobs por raio"); cmd("macaco mobs");
        cmd("macaco real 5"); certo(s.getCommands().feitos.get(s.getCommands().feitos.size() - 1).equals("tick sprint 6000t"), "tick sprint");
        ((Enderman) s.overworld().e.get(2)).b = new BlockState("Block{minecraft:carved_pumpkin}[facing=north]"); s.overworld().e.add(new LivingEntity("snow_golem", 42, 64, 3)); int antes = eu.ditos.size(); ticks(60);
        certo(eu.ditos.size() == antes + 2, "vigia avisou 1 vez cada"); cmd("macaco golens"); cmd("macaco vigiar");
        certo(cmd("macaco varrer abc") == 0 && cmd("macaco simular -5") == 0 && cmd("macaco simular 10 xyz") == 0, "entradas ruins são recusadas");
        novo(); ticks(1); certo(mod.mundo.colunasVarridas == 0, "trocar de mundo esquece as medidas");
        medir(mod);
        ativosEEnxuto(mod);
        medirGolem(mod);
        nascerNaNeve(mod);
        medirCreeper(mod);
        System.out.println("TUDO CERTO");
    }
}
