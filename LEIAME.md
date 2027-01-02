# Macaco Infinito

Mod Fabric para Minecraft Java 26.4.x. Mede o seu mundo, passa milhares ou trilhões de anos e mostra só os acontecimentos.

**Estado:** o motor da simulação foi testado. Os três `/macaco medir` rodaram num servidor 26.4.1 de verdade (veja `resultados/RESULTADOS.md`). `varrer`, `simular`, `mundo` e `completarportal` também rodaram no jogo. Os outros comandos só foram testados contra um servidor de mentira com as mesmas assinaturas (`testes/`).

## Instalar

1. Instale o Fabric Loader (0.20.1 ou mais novo) para a 26.4.1.
2. Coloque na pasta `mods` o `macaco-infinito-1.0.0.jar` e o Fabric API da 26.4.1.
3. Crie o mundo com comandos ativados.

## Roteiro

1. `/locate structure minecraft:pillager_outpost` e vá até lá. É onde há abóboras esculpidas. Use `/macaco varrer 8`.
2. `/locate structure minecraft:stronghold` e vá até lá. Use `/macaco varrer 8`. As medidas se somam.
3. Varra também uma área com neve. Se as três ficarem perto, `/macaco varrer x z 32` pega tudo, sem você sair do lugar.
4. `/macaco mundo` mostra o que foi encontrado.
5. `/macaco completarportal` se o portal não tiver os 12 olhos.
6. `/macaco simular 2bilhoes`

| Comando | O que faz |
|---|---|
| `/macaco simular 1trilhao` | passa os anos, com abóboras se renovando |
| `/macaco simular 1trilhao fechado` | só com as abóboras que existem no mundo |
| `/macaco chance 2bilhoes` | 1000 simulações e quantas zeraram |
| `/macaco aplicar confirmar` | põe o resultado no mundo. Não tem desfazer |
| `/macaco mobs 64` | conta os mobs em volta, por tipo |
| `/macaco golens` | posição de cada boneco de neve |
| `/macaco real 60` | 60 minutos de jogo de verdade, acelerados |
| `/macaco vigiar` | avisa quando um Enderman pega abóbora ou nasce um boneco |
| `/macaco medir abobora x z raio endermans ticks` | mede no jogo quanto a abóbora anda e se perde |
| `/macaco medir golem x z raio golens ticks [monstros]` | mede quanto o boneco anda e quanto vive |
| `/macaco medir creeper x z raio golens ticks` | mede encontros com creepers e explosões |
| `/macaco medir parar` | para a medição, limpa e grava o que tem |
| `/macacofim tiros golens endermans ticks [plataforma]` | mede cristais, dragão e vida do boneco no End. **Estraga o End: só em mundo de teste** |
| `/macacofim cavar vezes` | mede a escavação em pedra. **Estraga o terreno perto de 0 0** |
| `/macacofim queda x y z pocos ticks golem\|creeper` | abre poços até o portal em x y z e conta quem entra nele. **Estraga o terreno: só em mundo de teste** |

Sem abrir o jogo (Java 21 ou mais novo): `java -jar macaco-infinito-1.0.0.jar 2bilhoes`.
Para usar o mundo medido no jogo: acrescente `mundo=caminho/macaco-infinito/mundo.txt`. O mod grava esse arquivo a cada simulação.

## Medir dentro do jogo

`/macaco medir abobora 0 0 16 200 200000` funciona no console, sem jogador. O mod segura os chunks (raio de 2 a 24), solta Endermen carregando abóboras em terra firme no meio da área, acelera o jogo e anota cada viagem até ele largar, morrer ou sair. O resultado fica em `macaco-infinito/medicoes/` (um `.csv` com as viagens e um `.txt` com `saltoDaAbobora` e `chancePerderAbobora`). Ele não muda o seu `config/macaco-infinito.properties`: copie os números se quiser usá-los.

**Golem** (`golem`): bonecos no meio da área, repostos quando morrem ou saem. Com `monstros`, a área fica com creepers, zumbis, esqueletos, aranhas e endermen na densidade de superfície do modelo; sem, não solta nenhum. O resumo dá `difusaoDoGolem` por idade, mortes por tick com e sem chuva, `vidaDoGolemDias` (sem chuva) e a chance de sobreviver a uma chuva. Há um segundo arquivo `-idades.csv`.

**Creeper** (`creeper`): encontro é um creeper chegar a `raioDoGolem` blocos de um boneco; o mesmo par só conta de novo depois de passar de 16. O resumo dá `ticksEntreEncontros`, `chanceExplodirNoEncontro`, `chanceGolemMorrerNaExplosao`, explosões por milhão de golem-ticks e a profundidade das crateras. Creeper novo nasce a 24 blocos ou mais dos bonecos, então com muitos bonecos há menos creepers no meio: compare as duas densidades do resumo. **As explosões destroem o terreno.**

Os mobs ficam sempre ativos, como se houvesse um jogador perto de tudo (sem isso param de passear). Opções no fim do comando: `parados` desliga isso, para comparar; `enxuto` põe `random_tick_speed` em 0 durante a medição e **apaga os animais e outros mobs da área**, que não voltam.

Rode numa cópia do mundo: as abóboras largadas são retiradas, mas uma que forme um boneco consome os blocos embaixo. Se o servidor cair no meio, sobram mobs marcados (`/kill @e[tag=macaco_medicao]`) e chunks forçados (`/forceload query`); no modo `enxuto`, `random_tick_speed` fica em 0 (`/gamerule random_tick_speed 3`).

## Por que não roda todos os ticks

Um ano real tem 631 milhões de ticks. Mesmo a 10.000 ticks por segundo, 2 bilhões de anos levariam 4 milhões de anos. O mod sorteia quanto tempo falta para o próximo acontecimento importante e pula até lá (algoritmo de Gillespie). "Ano" aqui é ano real de servidor ligado.

## A cadeia simulada

1. Um Enderman pega uma abóbora esculpida e a larga em algum lugar. Ela anda à toa até cair em cima de 2 blocos de neve ou se perder.
2. O boneco anda à toa até morrer. Perto do portal, ele provoca creepers, e cada explosão cava o caminho.
3. Com o caminho aberto, bonecos e creepers caem no End.
4. Bolas de neve perdidas quebram os cristais.
5. Explosões de creeper ferem o dragão. Bola de neve não fere. Com cristal vivo, ele se cura.

## O que é fato e o que é chute

Medido no seu mundo: abóboras, neve, portal, olhos, distâncias, profundidade e o terreno de cada chunk (neva, chove, é seco ou derrete, e quanto é água).

Regras lidas no código da 26.4: chance de pegar (1/20 por tick) e de largar (1/2000), as caixas onde ele procura, dragão curando 1 de vida a cada 10 ticks.

Chutes, todos em `config/macaco-infinito.properties`: quanto a abóbora anda, chance de ela se perder, vida do boneco, frequência das explosões, chance de uma bola acertar um cristal e de o dragão estar perto de uma explosão. **O ano em que zera depende muito deles.** `chanceBolaAcertarCristal` foi ajustado para o mundo de exemplo zerar em bilhões de anos, a mesma ordem do vídeo do RedLogic, então concordar com ele não prova nada.

O terreno vale para o caminho dos bonecos: onde chove eles morrem na primeira chuva, onde é quente derretem, e na água não entram (um chunk quase todo de água é uma parede). A conta é feita num mapa com 1 célula por chunk (`Relevo.java`). Chunk não varrido conta como chuvoso e sem água, então varra também o caminho entre a neve e o portal. Um `mundo.txt` antigo, sem terreno, continua valendo com a conta antiga, de plano sem relevo.

Os dois números novos, em `config/macaco-infinito.properties`: `ticksAteChuva` (60250, espera média até chover) e `ticksDerretendo` (40, quanto o boneco aguenta no calor).

Simplificações: tudo se move ao acaso. Morros e cavernas não entram, e a água não atrapalha a abóbora (o Enderman teleporta). Cada chunk tem um tipo só. Onde derrete, 1 célula por chunk é grossa demais para uma conta exata. O terreno não muda, exceto o poço do portal. Bonecos não interagem entre si. Todos os chunks contam como carregados e com mobs nascendo, o que o jogo normal não faz sem jogador por perto.

## Compilar

`./gradlew build` com Java 25. O jar sai em `build/libs`. O arquivo `.github/workflows/build.yml` faz o mesmo no GitHub. Se a API tiver mudado, os erros aparecem aqui.
