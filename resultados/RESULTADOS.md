# Resultados (parcial)

**Nenhuma medição nova foi feita.** A rede da sessão na nuvem bloqueou o Fabric e a Mojang, então o jogo não abriu. Aqui está só o que dava para fazer sem ele: testes com o servidor falso, revisão do código, releitura dos CSVs que já estavam no repositório e simulações.

## Ambiente

- Java 25: ok. Gradle 9.9.4: ok.
- `./gradlew build`: falha ao baixar o plugin `fabric-loom` de `maven.fabricmc.net` (403 da rede).
- Também recusados: `meta.fabricmc.net`, `piston-meta.mojang.com`, `launchermeta.mojang.com`, `piston-data.mojang.com`, `libraries.minecraft.net`, `resources.download.minecraft.net`.
- `testes/rodar.sh`: tudo certo, com Java 25.

## Parâmetros

Tudo em um lugar só (x=-80 z=-288). "Piloto" = os CSVs `golem-20261231-162252`: um teste de 15000 ticks, raio 12, com monstros e no modo enxuto.

| Parâmetro | Chute | Medido | IC 95% | Eventos | Situação |
|---|---|---|---|---|---|
| saltoDaAbobora | 60 | 68,0 | 65,8 a 70,0 | 2771 largadas | Enderman sem passear; falta repetir ativo |
| chancePerderAbobora | 0,10 | 0,0072 | 0,0046 a 0,0110 | 20 perdas em 2791 | idem; todas por afogamento |
| difusaoDoGolem, sem monstros | 0,1 | 0,045 | não calculado | 38 bonecos | piloto anterior, valor do TAREFA.md |
| difusaoDoGolem, com monstros | 0,1 | 0,056 (idade 8000) | 0,044 a 0,067 | 39 bonecos | piloto |
| vidaDoGolemDias, seco, com monstros | 20 | 0,67 | 0,48 a 0,96 | 35 mortes | piloto; abaixo da meta de 100 |
| ticksEntreEncontros | 2000 | não medido | | 0 encontros | ver revisão, item 1 |
| chanceExplodirNoEncontro | 0,5 | não medido | | 0 encontros | |
| chanceGolemMorrerNaExplosao | 0,9 | não medido | | 0 encontros | |
| sobreviver a uma chuva | | não medido | | nenhuma chuva completa | |

Os intervalos tratam cada boneco como independente. Eles dividem a mesma área e a mesma hora, então a incerteza real é maior.

Causas das 35 mortes no seco: flecha de esqueleto 15, zumbi 8, creeper 6, fogo 2, aranha 2, afogado 2. Depois que começou a chover, 3472 bonecos morreram na água, vivendo em média 165 ticks.

Não há `macaco-infinito.properties` novo: ele só repetiria `medido-com-jogador-perto.properties`.

## Simulações

1e15 anos, 1000 vezes, semente 20261231, **no mundo de exemplo** (o `mundo.txt` real ainda não existe). Como não há jar, rodei a mesma classe do jar (`macaco.Terminal`) compilada direto.

| Valores | renovavel | fechado |
|---|---|---|
| Antigos (só chutes) | 1000 de 1000; metade até 6,2 bilhões de anos | 0 de 1000 |
| `medido-com-jogador-perto.properties` | 1000 de 1000; metade até 397 milhões | 0 de 1000 |
| Os mesmos, com vidaDoGolemDias=0,67 do piloto | 1000 de 1000; metade até 121 bilhões | 0 de 1000 |

- `fechado` com 0 em 1000: a chance é menor que 0,3%.
- `renovavel` supõe 1 abóbora nova por ano, o que não existe no jogo.
- A vida do boneco sozinha muda o resultado umas 300 vezes. Medi-la bem importa mais do que refazer a abóbora.
- O mundo de exemplo não tem terreno, então a chuva não entra nessas contas.

## Revisão do código (lido, não rodado no jogo)

1. **`medir creeper` com muitos bonecos esvazia o meio.** Creeper novo não nasce a menos de 24 blocos de um boneco. Com 60 bonecos e raio 12, isso cobre 99% da área onde eles nascem (com raio 20, 87%). Isso pode explicar o piloto com zero encontros, que por isso não serve de limite. Com raio 20 e 10 bonecos a cobertura cai para 29%; com 5, 16%.
2. **Uma explosão perto de vários bonecos conta várias vezes** em `chanceExplodirNoEncontro` e no total de explosões. O intervalo sai estreito demais. Menos bonecos também reduz isso.
3. **A cratera não é `blocosPorExplosao`.** O teste dá a coluna mais cavada, no solo da superfície. O motor quer o quanto o poço avança, na pedra.
4. **Possível viés no nascimento:** `seco()` exige ar, então recusa colunas com grama alta ou camada de neve. Os bonecos deixam neve por onde andam, e os lugares aceitos podem ir mudando. Conferir no jogo.
5. **Monstros repostos na hora:** zumbi e esqueleto queimam de dia e são trocados em seguida, de dia ou de noite. A vida medida com `monstros` pode sair curta demais.
6. Não achei erro nas fórmulas de difusão, Wilson, Garwood e `ticksEntreEncontros`, nem na detecção de explosão.

## Onde o jogo contraria o `Motor.java`

- **Viagem do Enderman:** 5 a 8 mil ticks, não 2000. Quase não muda o resultado: a espera até alguém pegar a abóbora é de uns 11 milhões de ticks.
- **Vida do boneco com monstros:** muito menor que 20 dias, mesmo sem chuva (piloto, com a ressalva 5).
- **Altura:** 39% das abóboras largadas terminam mais de 8 blocos abaixo do início. O modelo é 2D e ignora isso.

O `LEIAME.md` e o `TAREFA.md` dizem que golem e creeper nunca rodaram no jogo, mas há CSVs dos dois em `medicoes/`. O do creeper está vazio e sem resumo; não sei se rodou até o fim.

## Falta

Com a rede liberada: os passos 2 e 3 inteiros. Sugestão para `creeper`: raio 20 e no máximo 10 bonecos. O teste do dragão continua para depois.
