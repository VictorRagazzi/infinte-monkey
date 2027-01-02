# Resultados

Medido no Minecraft 26.4.1 real, em servidor sem jogador, com mobs sempre ativos e no modo `enxuto`. **Um lugar só:** x=-80 z=-288, raio 20, semente 20261231.

**Resposta curta:** depende quase só da distância entre a neve e o portal, e de uma hipótese que não existe no jogo (1 abóbora esculpida nova por ano). Com ela e os números medidos, metade das simulações zera até:

| Mundo | Metade zera até |
|---|---|
| Seed 4021 (neve em cima do portal, portal completado por comando) | 10 bilhões na conta do modelo, **mas no jogo não zera assim** (veja o aviso) |
| Mundo de exemplo (neve a uns 200 blocos) | 118 bilhões |
| Mundo do usuário (neve a uns 1.800 blocos) | nunca, na prática: 0 de 1000 em 1e15 anos |

**Aviso sobre a 4021:** no End dela há um vazio de uns 14 blocos entre a plataforma de chegada e a ilha. De 112 bonecos soltos na plataforma, nenhum chegou à ilha e 97 caíram no vazio. O motor ignora isso e põe todos na ilha. Uma seed com caminho no End está sendo conferida.

Sem a abóbora nova (`fechado`), nenhum deles zerou em 1000 simulações de 1e15 anos.

No mundo de exemplo, só com os valores da superfície, são 56 bilhões. Com os chutes antigos eram 6,2 bilhões. Isso só vale se surgir 1 abóbora esculpida nova por ano, o que não existe no jogo. Sem isso (`fechado`), 0 de 1000 zeraram em 1e15 anos.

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

`java -jar macaco-infinito-1.0.0.jar 1e15 vezes=1000 semente=20261231`, no **mundo de exemplo**: inventado. Ele não tem terreno, então a chuva não entra na vida do boneco.

| Valores | renovavel: metade zera até | fechado |
|---|---|---|
| Antigos | 6,2 bilhões de anos | 0 de 1000 |
| Novos, só superfície | 56 bilhões | 0 de 1000 |
| **Novos, com escavação e End** | **118 bilhões** | |

Em `renovavel`, 1000 de 1000 zeraram nos dois casos. Em `fechado`, 0 em 1000 quer dizer chance menor que 0,3%.

Trocando um valor de cada vez, em `renovavel`:

| Troca | Metade zera até |
|---|---|
| vidaDoGolemDias 0,91 / 1,20 (pontas do intervalo) | 80 / 39 bilhões |
| vidaDoGolemDias 14,4 (sem monstros) | 0,94 bilhão |
| difusaoDoGolem 0,035 (com monstros) | 97 bilhões |
| creeper das rodadas longas | 53 bilhões |

A vida do boneco é o que mais pesa.

## Seed 4021

Achada com o gerador do próprio jogo: em 20 mil seeds (1001 a 21000), 815 combinações de posto, fortaleza e neve a até 500 blocos entre si. Montando os postos peça por peça, 395 têm a peça das abóboras (`seeds.csv`; posições calculadas, só a 4021 foi conferida por completo no terreno). No jogo, com `/macaco varrer` (`mundo-seed-4021.txt`):

- portal em x=1051 y=44 z=1126, com 14 blocos até a superfície;
- 1.899 lugares com neve livre, inclusive em cima do portal;
- 4 abóboras no posto, perto de x=650 z=1340, a uns 440 blocos;
- 87% dos chunks são de neve, onde a chuva não mata o boneco.

O portal **não** nasceu completo: usei `/macaco completarportal`. Nascer com 12 olhos tem chance de 1 em 1 trilhão por portal.

`1e15 vezes=1000 semente=20261231`, `renovavel`; 1000 de 1000 zeraram em todos:

| Valores | Metade zera até |
|---|---|
| Chutes antigos | 5,9 bilhões de anos |
| Medidos na superfície | 4,7 bilhões |
| + escavação em pedra, 0,25 / 0,079 | 4,7 / 4,8 bilhões |
| + End medido (abaixo) | 9,9 / 10,0 bilhões |

Com a chance do cristal 10 vezes menor (3,4e-8), por causa dos pilares altos, a metade vai a 13,6 bilhões. Com o portal raso e a neve em cima, a escavação quase não pesa.

## Mundo do usuário

Portal com 12 olhos, 4 abóboras e 1.241 lugares com neve livre, mas a neve mais próxima fica a uns 1.800 blocos do portal. Um boneco se afasta umas dezenas de blocos antes de morrer. Zeraram 0 de 1000 em 1e15 anos com os valores medidos, com 1 abóbora nova por ano, a cada 100 anos ou nenhuma. A conta só para abrir o poço passa de 1e30 anos. Com os chutes antigos e 1 abóbora por ano, zeraram 1000 de 1000, metade até 211 trilhões de anos. O arquivo veio de uma versão antiga do mod, sem dados de terreno; água e chuva só piorariam o resultado.

## Escavação em pedra

`/macacofim cavar 30`: poço de 28 blocos em pedra maciça, explosões de creeper sorteadas a até 4 blocos do centro (`raioDoPoco`, que continua chute), 30 poços por modo.

| Onde explode | Blocos por explosão | IC 95% |
|---|---|---|
| no chão da coluna sorteada | 0,079 | 0,077 a 0,081 |
| no ponto mais baixo aonde se desce dali | 0,25 | 0,16 a 0,42 |

O chute era 2. O valor real depende de quanto os creepers descem no buraco, o que não medi. Neve e terra, que também cobrem o portal, cedem mais fácil que pedra.

## End

`/macacofim tiros`, com 70 Endermans e o dragão criado pelas rotinas do próprio jogo, sem jogador. Cristais quebrados e bonecos mortos são repostos. Duas ilhas com 60 bonecos: B completou 500 mil ticks; A foi cortada pelo meu limite de tempo perto de 235 mil, sem o resumo final.

| Parâmetro | Chute | Medido | Base |
|---|---|---|---|
| vidaDoGolemNoEndDias | 36500 | **7,9** (7,0 a 9,0) | 232 mortes, 196 pelo dragão |
| chanceBolaAcertarCristal | 1e-7 | **3,4e-7** (1,2e-7 a 7,4e-7) | 6 cristais quebrados, média dos 8 sem grade |
| chanceDragaoPertoDaExplosao | 2e-4 | **1e-4** | 287 em 3 milhões, só na ilha B |

Os valores do cristal estão na unidade do motor, que supõe 1 bola por segundo por boneco. Na ilha B, a média foi de 0,11 bola por segundo.

**O End ainda é otimista no modelo:**

- **Altura do cristal:** 5 das 6 quebras foram no pilar mais baixo (topo 76) e 1 no de 91. Nos de 94 ou mais e nos 2 com grade não houve nenhuma. O motor usa a mesma chance para todos, mas os mais altos devem demorar muito mais.
- **Chegada:** quem cai no portal aparece numa plataforma longe do centro. Passaram de x=60 rumo à ilha 4 de 29 bonecos no mundo A e 0 de 123 no B; muitos caem no vazio. O motor põe todos na ilha. A primeira rodada da plataforma, com 40 bonecos juntos, foi descartada: 8.231 mortes por esmagamento.
- O End da própria seed 4021 está sendo medido agora.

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

- **Continuam chute:** fracaoNaSuperficie, raioDoPoco, chanceCairNoPortalPorTick, vidaDoCreeperNoEndDias, areaDaIlhaDoEnd, dificuldadeCristalComGrade e anosReaisPorAboboraNova.
- **Morte do dragão:** ninguém viu o dragão morrer por creepers; só medi com que frequência uma explosão o alcançaria.
- **Outros biomas:** a área medida é toda de chuva. Neve, deserto e montanha podem dar outros números.
- **Modo completo:** só um piloto pequeno. As medições longas são todas `enxuto`.

## Arquivos

- `macaco-infinito.properties`: os valores novos.
- `medicoes/`: um CSV por medição. `creeper-exposicao.csv` traz os golem-ticks de cada rodada de creeper; `nuvem-piloto/` são os testes curtos, anteriores às correções.
- Os `medido-*.properties` são de antes desta sessão.
