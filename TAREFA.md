# Tarefa: medir no Minecraft real

Responda em português (pt-BR), curto e claro. O usuário está fora, com o computador desligado: siga sozinho até onde der.

## Contexto

Objetivo: descobrir em quantos anos um mundo de Minecraft "se zera sozinho". O motor pula entre eventos (Gillespie), então velocidade não é problema; faltam parâmetros reais.

Decisão do usuário: **jogador perto de tudo**, todos os mobs sempre ativos (noActionTime zerado). Sem jogador, os mobs param de passear depois de 100 ticks e o boneco fica a uns 6 blocos do início. Mantido ativo, chegou a 60,8 blocos (RMS) em 20400 ticks: difusão de cerca de 0,045 (38 bonecos; chute 0,1).

Já medido com Enderman SEM passear (só teleporte), em 500 mil ticks:
- saltoDaAbobora 68,0 (65,8 a 70,0; 2771 largadas; chute 60)
- chancePerderAbobora 0,0072 (0,0046 a 0,0110; 20 perdas em 2791, todas na água; chute 0,10)
- 39% das abóboras terminam mais de 8 blocos abaixo do início, o que o modelo 2D ignora
- uma viagem dura de 5 a 8 mil ticks, não 2000; hora do dia e chuva mudam muito o resultado

O modo `enxuto` não mostrou diferença detectável do jogo completo em tempo seco e mesma hora (62,2 contra 66,6 blocos, p=0,25). No notebook: ~100 ticks/s completo e ~550 enxuto, com 1681 chunks e 80 Endermans.

Lido no código do jogo: a chuva começa a cada 12000 a 180000 ticks e dura 12000 a 24000; o boneco tem 4 de vida e se machuca na água e na chuva.

## Passos

0. **Teste o ambiente primeiro:** Java 25 e `./gradlew build` baixando Minecraft e Fabric. Se a rede bloquear, não contorne: diga quais domínios faltam, faça só o que não depende do jogo e pare.
1. Leia `LEIAME.md` e `src/main/java/macaco/`. Os testes de golem e creeper passam com o servidor falso de `testes/`, mas nunca rodaram no jogo real nem foram revisados. Revise antes de confiar.
2. Monte `run/` (ignorado pelo Git): `eula.txt` com `eula=true` (o usuário aceitou a EULA para o servidor de teste deste projeto) e `server.properties` com server-ip=127.0.0.1, server-port=25566, enable-rcon=true, rcon.port=25576, senha RCON aleatória, white-list=true, pause-when-empty-seconds=0, max-tick-time=-1, difficulty=normal, view-distance=6, simulation-distance=6, level-seed=20261231. Rode `./gradlew runServer --args=nogui` e controle por RCON só em localhost.
3. Com mobs ativos (padrão) e `enxuto`, em x=-80 z=-288, raio 20 (perto de 0,0 é mar). Sempre um piloto pequeno antes:
   - `/macaco medir abobora`, de novo, agora com o Enderman ativo
   - `/macaco medir golem`, sem e com `monstros`
   - `/macaco medir creeper`

   Meta: 100 eventos por parâmetro, intervalo de 95% e vários ciclos de chuva.
4. Entregue em `resultados/`: CSVs; `RESULTADOS.md` com parâmetro, chute, medido, intervalo, eventos e o que não deu para medir; um `macaco-infinito.properties` novo; e `java -jar build/libs/<jar> 1e15 vezes=1000` com valores antigos e novos, em `renovavel` e `fechado`. O `mundo.txt` real ainda não existe: use o mundo de exemplo e diga isso.
5. Commit e push em uma branch própria a cada etapa. Sem merge na main.

## Regras

- Não invente nem ajuste número para "zerar". Resultado ruim ou inconclusivo vale.
- Zero eventos em N tentativas: informe só o limite 3/N.
- Se o jogo contrariar o `Motor.java`, avise em vez de forçar.
- O teste do dragão precisa do usuário no End: fica para depois.
- Repositório público: nada de senhas, e-mail, caminhos pessoais ou `run/`.
- Economize tokens (plano Pro): exploração com subagente Haiku, código com subagente Sonnet.
