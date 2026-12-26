# 19: Custom cheese-themed chess pieces

**Type**: design · **Module**: `composeApp` · **Depends on**: none

## Context
The pieces are Material Symbols glyphs, tinted in one color by `PieceGlyph`. **Decision**: the agent draws an own set and the maintainer approves it before integration.

## Step 1: design (stop for approval)
- [ ] Draw all six pieces as SVG in one consistent style that matches the logo (`webMain/resources/favicon.svg`) and the board colors in `ui/theme/`
- [ ] Every piece is recognisable by its silhouette at 18 dp (captured pieces) and at normal board size
- [ ] White and black pieces are clearly distinguishable on light and dark squares, in light and dark theme
- [ ] Produce one preview image with all twelve pieces on both square colors, at board size and at 18 dp
- [ ] **Show the preview to the maintainer and wait for approval. Do not integrate anything before that.**

## Step 2: integration
- [ ] Add the pieces as vector drawables in `composeResources/drawable` and switch `ChessIcons.kt` to them
- [ ] Adapt `PieceGlyph`, which currently tints the whole shape in one color. Details such as holes must stay visible. Keep the content descriptions.
- [ ] The promotion dialog, player bars, captured pieces and icon preloading use the new set
- [ ] Remove the old chess drawables, and adjust the Material Symbols notice only if none of its icons remain

## Implementation notes
Use only basic paths and fills, so that the vectors render the same on all four targets. The artwork must be original; do not trace existing sets.

## Done when
The maintainer has approved the design, `./gradlew build` passes, and screenshots of the running app in both themes are attached.
