# Dragonfruit (built, switched off)

Dragonfruit is a fully built cactus crop that is switched off until its look is redone. Nothing about it reaches players
while `ProduceType.DRAGONFRUIT_ENABLED` is `false`.

## What is built

- `ProduceType.DRAGONFRUIT` (food 4 / 3.2, fruit eat speed), `ProduceHeads` head (minecraft-heads "Dragon Fruit"),
  `PlacedFoodType.DRAGONFRUIT`, Farmer trade (10 per emerald), lang `produce.dragonfruit` in every locale.
- `CropType.DRAGONFRUIT`: `Soil.SANDY` (sand, red sand or dirt), regrows, 5 stages over 80 minutes, back to stage 2
  when picked, 2-4 fruit, follows cactus seasons. Bone meal stops at flowering (stage 3).
- Look (`CropLayout.dragonfruit`): a vanilla cactus stalk (1 tall, then 2) with one item display per arching stem
  (pack models `dragonfruit_stem_long`, `_wide`, `_tall`, `_young`), `dragonfruit_flower` displays at stage 3 and
  dragonfruit heads on the outside of each stem's bend at stage 4. About 9 displays per ripe plant.
- Guards in `CropListener` (the stalk breaks as a crop, nothing grows on top of a crop, dropped dragonfruit survives the
  cactus) and `PricklyPearUtils.tickTower` (stalks never grow Prickly Pears).
- Wild growth: a pass 2 `WildGrowth` group (patches of 2-4 in savanna, savanna plateau, windswept savanna, wooded
  badlands and sparse jungle). Pass 2 only exists while Dragonfruit is on. Re-running `/trees regen <world>` then grows
  only pass 2 plants in worlds that were already grown.

The texture and model generators are in `temp/dragonfruit/` (`stems.py` for the stem models and texture, `stem.py`
for the flower, `icon2.py` for the item icon). The pack files are still in `pack/assets/aranarthcore`, unused.

## Turning it on

1. Set `ProduceType.DRAGONFRUIT_ENABLED` to `true`. That puts it in `/ac give`, `/creative items`, Farmer trades,
   planting, `/treetest`, the food guide, grass drops and wild growth (pass 2).
2. Add the brews below to BreweryX `recipes.yml` and `cauldron.yml` on both servers, then add their `BrewRecipe`
   entries. They are kept out of the enum for now, as the brew shop and vote crates list every entry.
3. Rebuild the resource pack, then run `/trees regen <world>` on each world that was already grown.

## Brews

`BrewRecipe` entries:

```text
DRAGONFRUIT_COOLER("dragonfruit_cooler", Tier.COMMON, 10000, -1, false),  // diff 2
DRAGONFRUIT_WINE("dragonfruit_wine", Tier.RARE, 0, -1, false),  // diff 5, age 5 Acacia
```

`recipes.yml`:

```yaml
  dragonfruit_cooler:
    name: Pink Water/Dragonfruit Cooler/Dragonfruit Lime Cooler
    ingredients:
    - aranarthcore:dragonfruit/3
    - aranarthcore:lime/1
    - SNOWBALL/2
    - SUGAR/2
    cookingtime: 2
    distillruns: 0
    color: E8317A
    difficulty: 2
    alcohol: 0
    lore:
    - +++ &dBright pink and ice cold
    effects:
    - FIRE_RESISTANCE/1/60-120
  dragonfruit_wine:
    name: Cloudy Pink Wine/Dragonfruit Wine/Moonbloom Dragonfruit Wine
    ingredients:
    - aranarthcore:dragonfruit/10
    - SUGAR/2
    - CACTUS_FLOWER/1
    cookingtime: 7
    distillruns: 0
    wood: 5
    age: 5
    color: C2185B
    difficulty: 5
    alcohol: 12
    lore:
    - +++ &dBlooms only under the moon
    glint: true
    effects:
    - NIGHT_VISION/1/60-180
    - REGENERATION/1/10-20
```

`cauldron.yml`:

```yaml
  ac_dragonfruit:
    name: Dragonfruit juice
    ingredients:
    - aranarthcore:dragonfruit
    color: E8317A
    cookParticles:
    - E8317A/4
    - 8B1D49/12
```
