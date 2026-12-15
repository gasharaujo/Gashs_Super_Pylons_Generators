# Gash's Super Pylons Generators

Addon de **Gasharaujo** para [Gash's Super Pylons](https://github.com/gasharaujo/gash_super_pylons), versão 1.4.3 ou posterior. Cada Super Pylon comporta um gerador e entrega Forge Energy às seis faces. Os JARs são separados por versão do Minecraft e loader.

| Gerador | Produção base | Combustível ou condição | Receita sem formato |
|---|---:|---|---|
| Redstone | 80 FE/t | Uma redstone a cada 8 s | Energy I + bloco de redstone |
| Slime | 60 FE/t | Uma bola de slime a cada 16 s | Energy I + bloco de slime |
| Solar | 35 FE/t | Coluna acima livre como a de um beacon, inclusive através de bedrock | Energy II + sensor de luz solar |
| Magmático | 60 FE/t | 50 mB de lava por segundo | Energy II + dois baldes de lava |
| Carvão | 60 FE/t | Combustível de fornalha | Energy I + fornalha |
| Bio | Conforme o combustível | Líquidos do Fuel Generator do Oritech e químicos do Gas-Burning Generator do Mekanism | Energy IV + Biogerador do Oritech ou Gas-Burning Generator do Mekanism Generators |
| Raios | 40.000 FE por raio | Atrai raios naturais quando exposto | Energy IV + para-raios |
| Brotamento | 1.000 FE por crescimento | Intercepta o crescimento nas seis faces de cada bloco de brotamento adjacente ao pylon | Energy IV + bloco de ametista |

Use o gerador na mão sobre o pylon para instalar. O buffer inicial corresponde ao nível de Energy da receita. Um upgrade Energy acima desse nível amplia o buffer. O Magmático tem um tanque exclusivo para lava. No Bio, os upgrades de Inserir e Extrair Líquidos controlam a transferência de líquidos e químicos pela face de trabalho. Capacity define o volume e a taxa de transferência. Os fios de líquidos transferem químicos entre pylons com Bio. Itens já guardados no Bio podem ser retirados.

Quantity multiplica a produção e o consumo. Speed multiplica a produção por `nível + 1` e o consumo por `1 + 1,2 × nível`. Super dobra a produção sem combustível. Nos geradores com combustível, Super sozinho dobra a produção e muda o coeficiente de Speed no consumo para `0,8`. Super com Quantity converte as reservas de combustível imediatamente até preencher o buffer, preservando o que ainda pode ser queimado.

Com Super, o Gerador de Raios faz uma tentativa conforme o intervalo do Speed, com 25% em céu limpo, 50% na chuva e 100% na tempestade. Quantity divide o intervalo pelo nível mais um. No nível VI, o intervalo usa segundos. No Gerador de Brotamento, Super usa Speed e Quantity para rodar tentativas adicionais, distribuídas entre os blocos de brotamento adjacentes. O pacote pode acrescentar blocos compatíveis à tag `gash_super_pylons_generators:budding_blocks`.

O painel de inspeção mostra o combustível já carregado como tempo de queima ou energia no modo Super com Quantity, junto com o volume restante nos tanques.

Oritech, Mekanism e Mekanism Generators são opcionais. A receita do Bio aparece quando uma das duas máquinas está registrada. O Bio usa o volume por queima, a duração e a produção por tick do Fuel Generator do Oritech e dos combustíveis do Gas-Burning Generator. Os upgrades do pylon são aplicados sobre esses valores. O teste com Oritech cobre NeoForge 1.21.1 e 26.1.2. O teste com Mekanism cobre a API de gases do Forge 1.20.1 e a API de químicos do NeoForge 1.21.1.

## Compilação

| Módulo | JDK |
|---|---:|
| `forge-1.20.1` | 17 |
| `neoforge-1.21.1` | 21 |
| `neoforge-26.1.2` | 25 |
| `neoforge-26.3` | 25 |

Execute `gradlew build` de dentro do módulo. Opcionalmente, passe `-PsuperPylonsJar=<caminho>` para compilar contra uma cópia local do mod base. O JAR gerado aparece em `build/libs`.

## Upgrades por datapack

Os geradores são definidos em `data/gash_super_pylons_generators/pylon_upgrades`. O campo `addon` seleciona o gerador e `value` e `multiplier` ajustam a geração. Use `parameters.capacity` e `parameters.transfer` para a reserva e a taxa de FE. Com `parameters.native_tick` em 0, use `action` ou `function` para substituir a geração padrão.
