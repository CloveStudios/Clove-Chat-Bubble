<p align="center">
  <img src="arte/logo.png" alt="Clove Chat Bubble" width="100%">
</p>

<p align="center">
  <b>Balões de fala animados para Minecraft.</b><br>
  Cada letra entra de um jeito, a fala tem ritmo, e cada personagem pode ter a sua voz.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square">
  <img src="https://img.shields.io/badge/NeoForge-21.1-E06C3C?style=flat-square">
  <img src="https://img.shields.io/badge/feito%20por-Clove's%20Studios-EE6FA6?style=flat-square">
</p>

---

<p align="center">
  <img src="arte/balao.gif" alt="Balão escrevendo letra por letra e empilhando" width="640">
</p>

## O que é

O chat do Minecraft fica lá no canto da tela e ninguém sabe quem falou o quê. Com o **Clove Chat Bubble**, o que alguém escreve aparece num balão em cima da cabeça dessa pessoa, letra por letra, com um somzinho a cada letra. Pausa na vírgula, pausa maior no ponto. Parece gente falando.

Se a pessoa manda várias mensagens seguidas, os balões empilham: o novo aparece embaixo e empurra os antigos para cima.

Além do chat, a staff do servidor consegue fazer NPC falar, abrir diálogo de narrador na tela e mandar aviso de reinício com contagem.

## Estilos

São 17 estilos prontos, e dá para criar outros sem sair do jogo.

<p align="center">
  <img src="arte/print-estilos.png" alt="Quatro aldeões falando em estilos diferentes" width="100%">
</p>

| Estilo | Como é |
|---|---|
| `classico` | texto claro, letras em onda |
| `magico` | azul-escuro com contorno lilás e som de cofre |
| `gameboy` | verde de Game Boy com bipe |
| `clo` | rosa de cerejeira com sininho |
| `narrador` | lento, roxo, para contar histórias |
| `ar` `terra` `fogo` `escuridao` | um para cada elemento: vento, pedra, brasa, sussurro do Vazio |
| `fantasma` `robo` `sussurro` `grito` `pixel` `arcoiris` | o nome já diz |
| `sistema` `aviso` | para recados do servidor |

Alguns estilos destacam palavras sozinhos. No `escuridao`, por exemplo, "Vazio" aparece roxo e tremendo.

## Na tela e em cima da hotbar

Nem toda fala precisa estar em cima de alguém. O narrador aparece numa caixa de diálogo com o nome de quem fala, e recados curtos aparecem logo acima da barra de itens.

<p align="center">
  <img src="arte/print-tela.png" alt="Diálogo do narrador na tela e recado acima da hotbar" width="80%">
</p>

## Aviso da administração

Quando o servidor vai reiniciar, ninguém deveria ser pego de surpresa. O aviso aparece grande no topo da tela, com sino, uma barra de contagem, e nos últimos segundos a borda pisca e toca um bipe por segundo.

<p align="center">
  <img src="arte/print-aviso.png" alt="Aviso de reinício com contagem" width="100%">
</p>

## Como usar

### Jogador

Não precisa fazer nada: é só falar no chat. Se quiser mudar como você vê o chat dos outros:

```
/balao modo balao_e_chat   (balão e a mensagem no chat, o padrão)
/balao modo so_balao       (só o balão)
/balao modo so_chat        (sem balões)
/balao testar cabeca fogo oi!   (vê como fica um estilo)
```

### Staff (precisa ser OP)

```
/bolha cabeca <entidade> <estilo> <texto>      faz qualquer entidade falar
/bolha tela <jogadores> <estilo> "<nome>" <texto>   diálogo na tela
/bolha hotbar <jogadores> <estilo> <texto>     recado em cima da hotbar
/bolha aviso <jogadores> <texto>               aviso da administração
/bolha reinicio <segundos> [motivo]            aviso de reinício com contagem para todos
/bolha estilo <jogadores> <estilo>             muda o estilo do balão do chat de alguém
```

### Criar um estilo sem sair do jogo

```
/bolha estilos criar meuestilo pixel                         começa a partir de outro estilo
/bolha estilos editar meuestilo cor #FFD0F0                  cor do texto
/bolha estilos editar meuestilo gradiente #FFD0F0 #FF9AD5    degradê que corre pelas letras
/bolha estilos editar meuestilo animacao pular               onda, pular, flutuar, tremer ou nada
/bolha estilos som meuestilo minecraft:entity.cat.ambient 1.6 0.3   qualquer som do jogo, tom e volume
```

O estilo novo chega na hora para todo mundo que está no servidor, sem pacote de recursos. Dá para mudar também contorno, fundo, tamanho, velocidade, pausas e o rabinho do balão. `/bolha estilos ver <nome>` mostra tudo.

## Disponibilidade

O Clove Chat Bubble é usado nos servidores da **Clove's Studios**, como o Aetherbound RP. Ele só funciona em servidores com licença emitida pela Clove's Studios. Quer usar no seu? Fala com a gente no [Discord](https://discord.gg/T7Ga6THzEE).

## Créditos

Criado e programado por **Logic (7001L)**, dev e dono (CEO) da Clove's Studios.

A animação das letras é baseada no [fishText](https://discord.com/channels/1129805506354085959/1527684043569627207), script para Figura feito por **Lua_Fish** e distribuído sob licença MIT. O balão com rabinho e a ideia de empilhar vieram de scripts da comunidade do Figura. Obrigado a todo mundo de lá.

<p align="center"><sub>© 2026 Logic (7001L) · Clove's Studios. Todos os direitos reservados, exceto as partes do fishText (MIT). Veja <a href="mod/LICENSE.txt">LICENSE.txt</a>.</sub></p>
