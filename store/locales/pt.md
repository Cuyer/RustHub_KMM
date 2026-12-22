# Português — Play (pt-BR) + App Store (pt-BR)

Same pipeline as the EN files; `copy/build.py` parses every fence below,
applies the Apple deltas to the Play body to produce the Apple body, and runs
the gates. Headings state the limit; `build.py` prints the live counts.

**This file is Brazilian Portuguese on purpose.** The live listing serves
*European* Portuguese («telemóvel», «ecrã», «foguetões») to the Brazil
storefront, and Brazil is the far larger Rust market. Enter this copy under
**pt-BR** in both consoles; keep (or retire) the live pt-PT text separately —
if pt-PT stays, the only wanted deltas are telemóvel/ecrã-class vocabulary,
not content.

## Data this file stands on (extracted 2026-08-30)

- **Live incumbent (Play, hl=pt-BR):** the TITLE is the English one
  (`RustHub: Rust Mobile Companion`) over a European-Portuguese description.
  The gates cut from that body: «nunca mais perca um wipe», «Nunca mais perca
  o momento perfeito», «companheiro móvel definitivo», «100% Sem anúncios»,
  «Notificações push instantâneas», «domine», the console claim («jogadores
  de PC e Consolas») and all emoji.
- **App Store (country=br):** companion competitors are EN-named (`Rust Raid
  Tool`); the games around them localize («Sobrevivência») — no localized
  rival occupies Portuguese feature terms.
- **App vocabulary (moko pt)** is rough in places («Crega de limpeza»,
  «Unid») — the listing uses the community's words instead: wipe, raid, loot,
  craft, servidores, monumentos, itens.

## Play title (limit 30)

```
RustHub: Parceiro Rust Mobile
```

Localizes the descriptor («Parceiro» is the natural BR word) while keeping the
owner's top query `Rust Mobile` intact. Incumbent, if the swap is not wanted
blind: `RustHub: Rust Mobile Companion`.

## Play short description (limit 80)

```
Servidores Rust e wipes: mapas, itens, monumentos, calculadora de raid.
```

## Play full description (limit 4000)

```text
RustHub é um aplicativo companheiro para o jogo de sobrevivência Rust no PC e no console: um navegador de servidores com acompanhamento de wipes, bancos de dados de itens e monumentos, uma calculadora de raid, um planejador elétrico, um planejador de genes e um planejador de raids — tudo junto, no seu celular.

O que o RustHub não é: é um aplicativo companheiro e rastreador de servidores para quem joga Rust no PC ou no console. Não é uma versão mobile jogável do jogo.

Aplicativo não oficial

O RustHub é um aplicativo companheiro independente e não é afiliado, apoiado ou patrocinado pela Facepunch Studios. Rust é uma marca registrada da Facepunch Studios. As informações de servidores, itens e monumentos são reunidas de fontes públicas e do próprio jogo, e podem ficar atrás de uma atualização do jogo.

Encontre um servidor que valha o seu wipe

Pesquise servidores de Rust com filtros por região, país, tipo de mapa, dificuldade (vanilla, softcore, hardcore, primitive), calendário de wipes, limite de grupo, oficial ou de comunidade, com ou sem mods — e ordene por último ou próximo wipe para cair num mapa recém-limpo. A página do servidor mostra o mapa atual, os horários de wipe, os jogadores online e os dados de conexão; o IP você copia ou compartilha com o time em um toque.

Alertas de wipe para os servidores que você joga de verdade

Siga um servidor e o RustHub avisa você antes do próximo wipe dele, mais um lembrete antes do force wipe mensal. O calendário na página do servidor mostra o que vem por aí.

Servidores do Rust Console Edition

Mude para console: servidores oficiais e da comunidade por região, plataforma (PlayStation, Xbox ou crossplay), limite de grupo e PvE, com os wipes mais recentes primeiro. Siga um e o RustHub avisa você quando detectar um wipe.

O banco de dados de itens

Consulte um item no meio da run: estatísticas, custos de craft, custos de pesquisa e da árvore tecnológica, rendimento de reciclagem, fontes de loot, onde encontrar e receitas da mesa de mistura. O banco fica em cache no seu celular — a resposta está lá mesmo onde o sinal não está.

Calculadora de raid

Abra uma parede, uma porta ou qualquer peça de construção e veja o que é preciso para atravessar: C4, foguetes, munição explosiva, satchels e mais.

Monumentos, puzzles e códigos de câmeras

As páginas de monumentos cobrem o loot, as rotas dos puzzles de cartão, os spawns de NPCs e inimigos, os recicladores, as informações de mineração e máquinas de venda, os códigos das câmeras CCTV e um mapa do monumento — onde o monumento os tem.

Planejador elétrico da base

Monte circuitos elétricos, de água e industriais: painéis solares, baterias, aspersores, esteiras e fornalhas. Simule o dia e a noite para ver o que tem energia e para onde vai cada item, ou comece com circuitos prontos.

O planejador de genes

Digite as sequências de genes dos seus vasos (G, Y, H, W, X) e o RustHub calcula quais clones cruzar rumo ao seu objetivo — crescimento, colheita ou uma mistura equilibrada — com as chances mostradas antes de você gastar sementes num ciclo ruim.

Planeje o raid, não só a briga

Agende um raid e um alarme toca no seu celular na hora marcada. Adicione alvos pelo SteamID e veja quando estiveram online. Três raids agendados são grátis; o RustHub Pro tira o limite.

RustHub Pro

De graça você tem tudo o que está acima, com até três raids agendados — com anúncios, que você pode desligar por um dia inteiro assistindo a um breve vídeo com recompensa.

O Pro remove todos os anúncios e libera as ferramentas de raid: raids ilimitados, um lembrete assim que o raid começa e alertas de presença dos jogadores monitorados. Mensal, anual ou uma compra única vitalícia.

Não precisa se cadastrar para navegar. Uma conta gratuita sincroniza favoritos, notificações e raids entre aparelhos, e você pode excluí-la a qualquer momento de dentro do aplicativo.
```

## What's New (limit 500)

```text
• A lista de servidores agora abre no top 500, com o wipe mais recente primeiro. Você pode mudar isso nos filtros.
• O número no botão de filtros também conta o top 500.
• Nova tela de boas-vindas com um breve resumo do app. Você pode entrar sem conta.
• Os erros dizem o que deu errado, e o login pode ser cancelado.
• Corrigido: algumas bandeiras de servidores apareciam erradas.
```

## Apple name (limit 30)

```
RustHub: Parceiro Rust Mobile
```

## Apple subtitle (limit 30)

```
Alertas de wipe e raids
```

## Apple keywords (limit 100 bytes)

```
servidor,mapa,itens,monumento,craft,reciclagem,genes,fazenda,loot,puzzle,sucata,calculadora,console
```

Composes `servidor rust`, `mapa rust`, `calculadora de raids` (subtitle),
`sucata` (scrap). Excluded: marks, `console`, `skins`.

## Apple promotional text (limit 170)

```
Um wipe fresco é um começo limpo. Seus servidores favoritos, alertas de wipe, planos de raid e o banco de itens — a um toque quando a fila finalmente abre.
```

## Apple deltas

### Delta 1 — Play

```
tudo junto, no seu celular.
```

### Delta 1 — Apple

```
tudo junto, no seu iPhone e iPad.
```

### Delta 2 — Play

```
Agende um raid e um alarme toca no seu celular na hora marcada.
```

### Delta 2 — Apple

```
Agende um raid e um lembrete é criado neste aparelho para a hora marcada.
```

### Delta 3 — Play

```
Mensal, anual ou uma compra única vitalícia.
```

### Delta 3 — Apple

```
Mensal, anual ou uma compra única vitalícia — cobrada pela App Store e restaurada por ela.
```

### Legal links

```
Termos de uso: https://rusthub.me/terms
Política de privacidade: https://rusthub.me/privacy
```
