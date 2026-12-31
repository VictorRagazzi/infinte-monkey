# Resultados

Medido no Minecraft 26.4.1 real, em servidor sem jogador, com mobs sempre ativos e no modo `enxuto`. **Um lugar só:** x=-80 z=-288, raio 20, semente 20261231.

**Resposta curta:** com os números medidos, no mundo de exemplo, metade das simulações zera até **56 bilhões de anos**. Com os chutes antigos eram 6,2 bilhões. Isso só vale se surgir 1 abóbora esculpida nova por ano, o que não existe no jogo. Sem isso (`fechado`), 0 de 1000 zeraram em 1e15 anos.

Vários parâmetros continuam sendo chute (lista no fim). Leia 56 bilhões como ordem de grandeza do modelo, não como previsão.

## Parâmetros

| Parâmetro | Chute | Medido | IC 95% | Eventos |
|---|---|---|---|---|
| saltoDaAbobora | 60 | **83,4** | 81,9 a 85,0 | 6614 largadas |
| chancePerderAbobora | 0,10 | **0,0223** | 0,0191 a 0,0261 | 151 perdas em 6765 |
| difusaoDoGolem, sem monstros, 16 mil ticks | 0,1 | **0,048** | 0,042 a 0,056 | 243 bonecos |
| difusaoDoGolem, com monstros, 16 mil ticks | 0,1 | 0,035 | 0,026 a 0,044 | 88 bonecos |
| vidaDoGolemDias, seco, com monstros | 20 | **1,04** | 0,91 a 1,20 | 209 mortes |
| vidaDoGolemDias, seco, sem monstros | 20 | 14,4 | 11,2 a 18,9 | 60 mortes (abaixo da meta) |
| sobreviver a uma chuva, sem monstros | 0 no motor | 0,19 | 0,14 a 0,25 | 35 em 188, 5 chuvas |
| sobreviver a uma chuva, com monstros | 0 no motor | 0,05 | 0,01 a 0,17 | 2 em 39, 4 chuvas |
| ticksEntreEncontros | 2000 | **1595** | 1278 a 2004 | 108 encontros |
| chanceExplodirNoEncontro | 0,5 | **0,944** | 0,90 a 0,98 | 102 em 108 |
| chanceGolemMorrerNaExplosao | 0,9 | **0,618** | 0,55 a 0,69 | 63 em 102 |

Em **negrito**, o que foi para `macaco-infinito.properties`. Os três do creeper têm intervalo reamostrado por rodada (27 rodadas). Nos outros, o intervalo trata cada mob como independente; como eles dividem terreno e hora, a incerteza real é maior.

Abóbora: a perda é 0,45% se a viagem começa no seco e 10% se começa chovendo. Uma viagem dura em média 6900 ticks. 1,1% saíram da área, então o salto pode ser um pouco maior.

## Escolhas que mudam o resultado

- **Creeper, rodadas curtas:** usei 27 rodadas de 40 mil ticks (`creeper-curtas/`). Nas três longas, de 800 mil, os creepers perto dos bonecos explodem, os outros ficam longe e nada os renova. Elas deram 4959 ticks, 0,54 e 0,72, com 73 encontros. Decidi pelas curtas depois de ver duas longas, por esse defeito. Mesmo nas curtas o meio tem menos creepers que a área toda.
- **Primeira rodada de creeper descartada** (`creeper-20261231-194705.csv`): contava como encontro o boneco reposto na chuva ao lado de um creeper.
- **Vida com monstros:** o teste repõe na hora o zumbi e o esqueleto que queimam de dia, então 1,04 pode ser curto demais. As mortes também variaram de 79 a 3 por 100 mil ticks.
- **Difusão sem monstros:** tem mais bonecos. Com monstros, só sobram para medir os que ficaram em cantos protegidos.

## Simulações

`java -jar macaco-infinito-1.0.0.jar 1e15 vezes=1000 semente=20261231`, no **mundo de exemplo**: o `mundo.txt` real ainda não existe. Esse mundo não tem terreno, então a chuva não entra na vida do boneco.

| Valores | renovavel: metade zera até | fechado |
|---|---|---|
| Antigos | 6,2 bilhões de anos | 0 de 1000 |
| **Novos** | **56 bilhões** | 0 de 1000 |

Em `renovavel`, 1000 de 1000 zeraram nos dois casos. Em `fechado`, 0 em 1000 quer dizer chance menor que 0,3%.

Trocando um valor de cada vez, em `renovavel`:

| Troca | Metade zera até |
|---|---|
| vidaDoGolemDias 0,91 / 1,20 (pontas do intervalo) | 80 / 39 bilhões |
| vidaDoGolemDias 14,4 (sem monstros) | 0,94 bilhão |
| difusaoDoGolem 0,035 (com monstros) | 97 bilhões |
| creeper das rodadas longas | 53 bilhões |

A vida do boneco é o que mais pesa.

## Onde o jogo contraria o `Motor.java`

- **Chuva:** o motor mata todo boneco na primeira chuva. No jogo, 5% a 19% sobrevivem.
- **Altura:** 47% das abóboras largadas terminam mais de 8 blocos abaixo do início. O modelo é 2D.
- **Viagem do Enderman:** cerca de 6900 ticks, não 2000. Quase não muda o resultado: a espera até alguém pegar a abóbora é de uns 11 milhões de ticks.
- **Difusão:** cai com a idade (0,057 aos 8 mil ticks, 0,040 aos 32 mil). O boneco não anda totalmente à toa: o terreno o segura.

## Defeitos corrigidos no mod

1. Mobs só nasciam em colunas de ar. A neve deixada pelos bonecos esgotava os lugares, e a medição do golem parava.
2. Encontros com chuva inflavam a conta do creeper. Agora ficam fora, com uma coluna `chuva` no CSV.

As medições de abóbora e golem usam a correção 1; as de creeper em que me baseei usam as duas.

## O que não deu para medir

- **Continuam chute:** fracaoNaSuperficie, raioDoPoco, blocosPorExplosao, chanceCairNoPortalPorTick, tudo que acontece no End e anosReaisPorAboboraNova. A cratera teve em média 3,4 blocos na coluna mais funda, mas em solo de superfície, não na pedra do portal.
- **Dragão:** precisa de você no End.
- **Outros biomas:** a área medida é toda de chuva. Neve, deserto e montanha podem dar outros números.
- **Modo completo:** só um piloto pequeno. As medições longas são todas `enxuto`.

## Arquivos

- `macaco-infinito.properties`: os valores novos.
- `medicoes/`: um CSV por medição. `creeper-exposicao.csv` traz os golem-ticks de cada rodada de creeper; `nuvem-piloto/` são os testes curtos, anteriores às correções.
- Os `medido-*.properties` são de antes desta sessão.
