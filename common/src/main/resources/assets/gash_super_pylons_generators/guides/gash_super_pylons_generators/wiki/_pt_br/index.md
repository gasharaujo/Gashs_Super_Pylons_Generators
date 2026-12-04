---
navigation:
  title: Geradores de energia
  icon: gash_super_pylons_generators:redstone_generator
  position: 0
---

# Geradores de energia

Use o item do gerador no Super Pylon para instalá-lo. Cada pylon comporta um gerador e envia Forge Energy pelas seis faces. O nível de Energy da receita determina o buffer inicial. Instale um Energy de nível superior para ampliá-lo.

- [Gerador de Redstone](redstone_generator.md)
- [Gerador de Slime](slime_generator.md)
- [Gerador Solar](solar_generator.md)
- [Gerador Magmático](magmatic_generator.md)
- [Gerador a Carvão](coal_generator.md)
- [Biogerador](bio_generator.md)
- [Gerador de Raios](lightning_generator.md)
- [Gerador de Brotamento](budding_generator.md)

## Upgrades e combustível

- **Speed** multiplica a produção pelo nível mais um. O consumo de combustível é multiplicado por `1 + 1,2 × nível de Speed`.
- **Quantity** multiplica a produção e o consumo juntos. O multiplicador vai de 2 no nível I a 64 no nível VI.
- **Super** dobra a produção de geradores sem combustível. Em geradores a combustível sem Quantity, dobra a produção e muda o coeficiente de Speed no consumo de 1,2 para 0,8. Com Quantity instalado, Super queima o combustível disponível à medida que houver espaço no buffer.

Passe o cursor sobre um gerador e use o atalho do GuideME para abrir sua página. O painel de inspeção do pylon mostra o tempo ou a energia restante da queima em andamento e o combustível nos tanques.
