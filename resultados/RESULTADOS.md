# Resultados

Medido no Minecraft 26.4.1 real, em servidor sem jogador, com mobs sempre ativos e no modo `enxuto`. **Um lugar só:** x=-80 z=-288, raio 20, semente 20261231.

**Resposta curta:** na melhor seed que achei, **74334**, metade das simulações zera até **cerca de 30 bilhões de anos** (11 a 206 bilhões nas pontas da medição da queda no portal). Isso depende de uma hipótese que não existe no jogo: 1 abóbora esculpida nova por ano. Sem ela (`fechado`), nada zerou em 1000 simulações de 1e15 anos.

| Mundo | Metade zera até |
|---|---|
| **Seed 74334** (neve, posto e portal perto; caminho no End) | **cerca de 30 bilhões de anos** |
| Mundo de exemplo (neve a uns 200 blocos) | 2,2 trilhões |
| Mundo do usuário (neve a uns 1.800 blocos) | 0 de 1000 em 1e15 anos |

Leia como ordem de grandeza do modelo, não como previsão. Nas seeds, o portal foi completado por comando: nascer com 12 olhos tem chance de 1 em 1 trilhão. Antes de medir a queda no portal, a conta da 74334 dava 2,2 bilhões.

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
| Novos, com escavação e End | 136 bilhões | |
| **Novos, com a queda no portal** | **2,2 trilhões** | |

Em `renovavel`, 1000 de 1000 zeraram em todos os casos. Em `fechado`, 0 em 1000 quer dizer chance menor que 0,3%.

Trocando um valor de cada vez, em `renovavel`, a partir dos 56 bilhões:

| Troca | Metade zera até |
|---|---|
| vidaDoGolemDias 0,91 / 1,20 (pontas do intervalo) | 80 / 39 bilhões |
| vidaDoGolemDias 14,4 (sem monstros) | 0,94 bilhão |
| difusaoDoGolem 0,035 (com monstros) | 97 bilhões |
| creeper das rodadas longas | 53 bilhões |

A vida do boneco é o que mais pesa.

## Busca de seeds

Feita com o gerador do próprio jogo, em 120 mil seeds. A seed precisa ter, ao mesmo tempo:

1. encosta ou pico nevado a até 48 blocos do portal (bosque nevado e `ice_spikes` não deram neve livre nas que gerei);
2. posto de saqueadores a até 500 blocos, com a peça das abóboras;
3. caminho entre a plataforma onde se chega no End e a ilha (o boneco de neve é imune a queda, então pode cair, mas não atravessa o vazio).

Passaram 75 (`seeds.csv`). A coluna `conferida` diz quais gerei no jogo. Simulações com os valores finais, `1e15 vezes=1000 semente=20261231`, `renovavel`; 1000 de 1000 zeraram em todas:

| Seed | Abóboras | Lugares com neve livre | Blocos acima do portal | Metade zera até |
|---|---|---|---|---|
| **74334** | 4 | 2208 | 54 | **35 bilhões** |
| 8657 | 2 | 2986 | 68 | 40 bilhões |
| 97700 | 2 | 1106 | 78 | 41 bilhões |
| 71382 | 2 | 752 | 19 | 48 bilhões |
| 41339 | 2 | 1016 | 43 | 142 bilhões |
| 51959 | 6 | 3809 | 35 | 313 bilhões |

Todas usam a queda no portal medida na 74334. Na 71382, com os valores medidos nela mesma, a metade vai a 367 bilhões, por causa da lava.

Trocando um valor de cada vez na 74334:

| Troca | Metade zera até |
|---|---|
| chanceCairNoPortalPorTick no chute antigo (0,001) | 2,2 bilhões |
| 1 abóbora nova a cada 100 anos | 3,5 trilhões |
| chance do cristal 10 vezes menor (pilares altos) | 37 bilhões |
| escavação de 0,079 em vez de 0,25 | 35 bilhões |

Na 74334, o portal fica em x=903 y=34 z=-1914 e as abóboras perto de x=680 y=90 z=-1927. Comandos: `/macaco varrer 782 -1905 13`, `/macaco completarportal`, `/macaco simular 1trilhao`. Varredura salva em `mundo-seed-74334.txt`.

**Conferido no jogo:** num mundo novo com essa seed, varrido no cliente do usuário com os valores medidos, `/macaco chance 1trilhao` deu 1000 de 1000, metade até 35,5 bilhões de anos (35,2 no terminal). Isso confirma a varredura e a conta, não as hipóteses do modelo.

**Seeds descartadas:** a 4021 tem neve e portal raso, e o modelo dá 181 bilhões, mas no End dela há um vazio de uns 14 blocos e nenhum de 112 bonecos chegou à ilha. A 16233 e a 19610 não têm neve livre.

## Mundo do usuário

Portal com 12 olhos, 4 abóboras e 1.241 lugares com neve livre, mas a neve mais próxima fica a uns 1.800 blocos do portal. Um boneco se afasta umas dezenas de blocos antes de morrer. Zeraram 0 de 1000 em 1e15 anos com os valores medidos, com 1 abóbora nova por ano, a cada 100 anos ou nenhuma. A conta só para abrir o poço passa de 1e30 anos. Com os chutes antigos e 1 abóbora por ano, zeraram 1000 de 1000, metade até 211 trilhões de anos. O arquivo veio de uma versão antiga do mod, sem dados de terreno; água e chuva só piorariam o resultado.

## Escavação em pedra

`/macacofim cavar 30`: poço de 28 blocos em pedra maciça, explosões de creeper sorteadas a até 4 blocos do centro (`raioDoPoco`, que continua chute), 30 poços por modo.

| Onde explode | Blocos por explosão | IC 95% |
|---|---|---|
| no chão da coluna sorteada | 0,079 | 0,077 a 0,081 |
| no ponto mais baixo aonde se desce dali | 0,25 | 0,16 a 0,42 |

O chute era 2. O valor real depende de quanto os creepers descem no buraco, o que não medi. Neve e terra, que também cobrem o portal, cedem mais fácil que pedra.

No terreno real das seeds (teste abaixo), o modo sem descer deu 543 a 653 explosões para 54 blocos e 182 a 255 para 19, isto é, cerca de 0,09 por explosão. Com metade das explosões descendo, 108 a 273 e 50 a 192.

## Queda no portal

`/macacofim queda`: abre o poço sobre o portal com explosões e mantém 60 mobs soltos num raio de 24 blocos. 8 poços por linha, 40 mil ticks cada. A chance é o número de entradas dividido pelo tempo que os mobs passariam nas 9 colunas do portal, pela densidade entre 12 e 24 blocos. O chute era 1e-3.

| Seed | Mob | Entraram | Chance por tick | IC 95% (por poço) | Mortes no poço |
|---|---|---|---|---|---|
| **74334** | boneco | 12 | **2,5e-4** | 1,3e-4 a 3,6e-4 | 28 afogados |
| **74334** | creeper | 3 | **8,4e-5** | 0 a 2,1e-4 | 504 da queda |
| 71382 | boneco | 5 | 5,6e-5 | 0 a 1,3e-4 | 1008 na lava |
| 71382 | creeper | 3 | 3,7e-5 | 0 a 1,1e-4 | 900 na lava e 64 queimados |

- São poucas entradas, sobretudo de creeper: a incerteza é grande.
- O motor usa um número só para os dois mobs. Separando boneco (2,5e-4) e creeper (8,4e-5) numa cópia do motor, a 74334 dá 30 bilhões; nas pontas, 11 (3,6e-4 e 2,1e-4) e 206 bilhões (1,3e-4 e 2e-5, pois com 0 creepers nunca zera). O `macaco-infinito.properties` traz 1,45e-4, a média geométrica, que dá 35 bilhões. Não mexi no `Motor.java`.
- Cair no poço não é entrar no portal: muitos mobs caem no poço e param numa borda, na água ou na lava, sem tocar o portal.

## End

`/macacofim tiros`, com 70 Endermans e o dragão criado pelas rotinas do próprio jogo, sem jogador. Cristais quebrados e bonecos mortos são repostos. Três ilhas com 60 bonecos: B completou 500 mil ticks, 4021 completou 200 mil, e A foi cortada pelo meu limite de tempo perto de 235 mil, sem o resumo final.

| Parâmetro | Chute | Medido | Base |
|---|---|---|---|
| vidaDoGolemNoEndDias | 36500 | **8,1** (7,2 a 9,1) | 290 mortes |
| chanceBolaAcertarCristal | 1e-7 | **4,0e-7** (1,8e-7 a 7,6e-7) | 9 cristais quebrados, média dos 8 sem grade |
| chanceDragaoPertoDaExplosao | 2e-4 | **8,5e-5** | 355 em 4,2 milhões, ilhas B e 4021 |

Os intervalos tratam cada evento como independente. O valor do cristal está na unidade do motor, que supõe 1 bola por segundo por boneco; na ilha B a média foi de 0,11.

**O End ainda é otimista no modelo:**

- **Altura do cristal:** 8 das 9 quebras foram no pilar mais baixo (topo 76) e 1 no de 91. Nos de 94 ou mais e nos 2 com grade não houve nenhuma. O motor usa a mesma chance para todos.
- **Chegada:** quem cai no portal aparece numa plataforma longe do centro, e o motor põe todos na ilha. Bonecos que passaram de x=60 rumo à ilha:

| Seed | Caminho previsto | Chegaram |
|---|---|---|
| 16233 | sim | 45 de 53 |
| 74334 | sim | 14 de 29 |
| 71382 | sim | 11 de 27 |
| 20261231 (A) | sim, caindo | 4 de 29 |
| 777 (B) | não | 0 de 123 |
| 4021 | não | 0 de 112 |

Vários ainda estavam vivos e a caminho quando o teste acabou. A primeira rodada da plataforma, com 40 bonecos juntos, foi descartada: 8.231 mortes por esmagamento.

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

- **Continuam chute:** fracaoNaSuperficie, raioDoPoco, vidaDoCreeperNoEndDias, areaDaIlhaDoEnd, dificuldadeCristalComGrade e anosReaisPorAboboraNova.
- **Morte do dragão:** ninguém viu o dragão morrer por creepers; só medi com que frequência uma explosão o alcançaria.
- **Outros biomas:** a área medida é toda de chuva. Neve, deserto e montanha podem dar outros números.
- **Modo completo:** só um piloto pequeno. As medições longas são todas `enxuto`.

## Arquivos

- `macaco-infinito.properties`: os valores novos.
- `seeds.csv` e `mundo-seed-*.txt`: a busca e as varreduras das seeds.
- `medicoes/`: um CSV por medição; `fim/` é o End. `creeper-exposicao.csv` traz os golem-ticks de cada rodada de creeper; `nuvem-piloto/` são os testes curtos, anteriores às correções.
- Os `medido-*.properties` são de antes desta sessão.
