---
navigation:
  title: Energy Generators
  icon: gash_super_pylons_generators:redstone_generator
  position: 0
---

# Energy Generators

Use a generator item on a Super Pylon to install it. Each pylon holds one generator and sends Forge Energy through all six faces. The recipe's Energy tier determines the starting buffer. Install a higher Energy tier to expand it.

- [Redstone Generator](redstone_generator.md)
- [Slime Generator](slime_generator.md)
- [Solar Generator](solar_generator.md)
- [Magmatic Generator](magmatic_generator.md)
- [Coal Generator](coal_generator.md)
- [Bio Generator](bio_generator.md)
- [Lightning Generator](lightning_generator.md)
- [Budding Generator](budding_generator.md)

## Upgrades and fuel

- **Speed** multiplies production by its level plus one. Fuel use is multiplied by `1 + 1.2 × Speed level`.
- **Quantity** scales production and fuel use together. Its multiplier ranges from 2 at tier I to 64 at tier VI.
- **Super** doubles output for generators without fuel. On fueled generators without Quantity, it doubles output and changes the Speed coefficient for fuel use from 1.2 to 0.8. With Quantity installed, Super burns available fuel as quickly as the buffer can receive energy.

Open the GuideME page for a generator by hovering over the item and pressing the GuideME hotkey. The pylon's inspection panel shows the remaining burn time or the energy in the active burn, plus any fuel in its tanks.
