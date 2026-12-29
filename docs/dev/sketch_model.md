# Sketch Model

A `Survey` contains two `Sketch` objects: one for the plan view and one for the extended elevation. Each sketch is a container of drawn elements called **sketch details**.

## Class Hierarchy

```
SketchDetail (abstract)
├── LineDetail          — a drawn line (list of Coord2D points), typed by LineType
├── AreaDetail          — a filled region (e.g. water) with optional holes, typed by AreaType
├── PointDetail (abstract)
│   ├── SymbolDetail    — a cave symbol at a fixed location
│   ├── TextDetail      — a text label
│   └── CrossSectionDetail — reference to a cross-section view
└── DeletedDetail       — undo/redo wrapper (not a real element)
```

All `SketchDetail` subclasses are **immutable** — colour and geometry cannot be changed in place. To "edit" an element you delete it and add a new one.

The one exception is a `CrossSectionDetail`'s sub-sketch: committing an edit from the cross-section editor replaces it in place (`CrossSectionDetail.setSketch`). This is deliberate — it keeps the detail's identity stable so references held by the plan's undo/redo stacks don't go stale. Geometry changes to a cross-section (move, rotate) still follow the immutable delete-and-add pattern and remain undoable.

## The Sketch Container

`Sketch` holds:
- `List<LineDetail> lineDetails`
- `List<AreaDetail> areaDetails`
- `List<SymbolDetail> symbolDetails`
- `List<TextDetail> textDetails`
- `List<CrossSectionDetail> crossSectionDetails`
- `LineDetail activePath` — the path currently being drawn (null when not drawing)
- `Colour activeColour` — colour applied to new elements (default: BLACK)
- `LineType activeLineType` — line type applied to new paths (default: SKETCH)
- `List<SketchDetail> sketchHistory` / `undoneHistory` — undo/redo stacks

The undo/redo stacks are **not persisted** — only the current state is saved to disk.

## Drawing a Path

Path drawing is a multi-step operation driven by touch events in `SketchView`:

1. `sketch.startNewPath(Coord2D)` — creates `activePath`, optionally snapping to a nearby existing path endpoint
2. `activePath.lineTo(Coord2D)` — called repeatedly on touch move
3. `sketch.finishPath(minimumSize)` — moves `activePath` into `lineDetails` and applies point simplification (`Space2DUtils.simplify()`). A stroke whose bounding box is smaller than `minimumSize` in both directions is dropped as an accidental tap. `SketchView` passes a fixed on-screen size (10dp, shared with the minimum area size) converted at the current zoom for typed lines, and zero for freehand SKETCH lines, where a tap deliberately leaves a dot

### Line Types

`LineType` types a path as SKETCH (a plain freehand line, the historical behaviour) or as a semantic cave feature, each named after the Therion line it exports as: WALL, PRESUMED_WALL and UNDERLYING_WALL (wall-kind); PIT and FLOOR_STEP (ticked, solid); CHIMNEY and CEILING_STEP (ticked, dashed); OVERHANG (toothed); SLOPE (hachured: alternating long and short ticks); ROCK_BORDER and ROCK_EDGE (plain, thinner than a wall). Therion's default symbol set draws pit and floor-step identically, and likewise chimney and ceiling-step; here the steps get shorter ticks so they can be told apart while sketching. `LineType.isOriented` is true for wall-kind, stamped and outline types — the ones where flipping changes anything — and gates the context menu's Flip and Tools → Flip Last Line. The active line type is picked from a toolbar that opens when the line tool is tapped while already selected (mirroring the symbol toolbar), and is persisted in `SketchPreferences`. Eraser fragments keep the type of the path they came from. Long-pressing a line with the move, select or edit tool opens a line context menu (`LineContextMenu`) to flip it, reshape it, change its type or delete it. The tools that draw (line, area, symbol, text) do not offer that menu, so a pause while drawing along an existing border is not taken for a long press on it; only a long press on a station still opens its menu there, and abandons the stroke just begun. Erase acts on touch-down, so doesn't offer a menu either. Retyping (`Sketch.retypeLineDetail`) is a delete-and-replace, so one undo step. Retyping keeps the point order, even into a wall, so a line only ever turns round when drawn or deliberately flipped. A sketch line gaining ornamentation takes its ornament size from the current zoom, since a sketch line's stored size is never shown or saved.

Each type is defined entirely by its constructor arguments — stroke width factor, optional dash pattern, optional tick stamp, wall-ness — so adding a type needs no logic changes and there are no switch statements over the enum. Ornamented types (pit/chimney ticks) use a small stamp path repeated along the line via `PathDashPathEffect` — the TopoDroid approach — so drawing them is a plain `drawPath` call with a per-type `Paint`. Where a type needs both dashes and ticks, the gaps are built into the stamp rather than composing effects. A stamp is a baseline bar plus either one or more ticks spaced evenly along it (one for pit and the rest, a long and a short for slope) or a triangular tooth (overhang); while a stamp effect is in use the paint is FILL_AND_STROKE so teeth come out solid, reverting to STROKE when the effect is dropped (too small on screen), since filling a plain path would fill the area it encloses.

When the "Clip to Walls" quick setting is on (`SketchPreferences.Toggle.CLIP_TO_WALLS`), `Sketch.finishPath` clips lines whose type `isClippedToWalls` — every semantic type except the wall kinds — the same way areas are clipped: `PolygonUtils.clipLineToInteriorOf` cuts the line where it crosses a wall (walls extended a little past their ends), and keeps each piece that lies mostly on the interior side of its nearest wall. If nothing would be cut off, or everything would be, the line is kept as drawn. The surviving pieces are added in a single undo step. Walls aren't clipped because they're what does the clipping, and an underlying wall crosses the walls above by definition. Freehand lines aren't clipped because they can be anything, including notes outside the passage.

SLOPE's hachures hang on the line's left in Therion's frame, as Therion draws them by default, which the export y-flip makes the right on screen. Therion requires a slope to carry an `l-size` (the hachure extent) on at least one point, so the th2 exporter writes one after the first point: the long hachure length (`LineType.getTherionLineSize`) at the export scale. Therion interpolates it along the line.

Stamp and dash measurements are multiples of an **ornament size**. On screen it is a fixed dp size (the "Line ornament size" preference) times `Viewport.getPatternScale`, which zooms the ornamentation with the cave — so it stays put over the rock instead of crawling along the line — but re-picks its density each time the zoom doubles or halves, keeping it within a factor of √2 of its designed size. Zoomed far out it is also capped at `MAX_PATTERN_METRES_PER_DP` of cave per dp, so a tick can't dwarf the line it's on; past the cap the pattern just shrinks with the cave. Because the jump is a factor of two, the ticks already shown stay where they are and new ones appear between them (or every other one drops out). Area fills are sized the same way. Nothing is stored on the line, so every line of a type looks alike at a given zoom. Exports use the fixed `LineType.EXPORT_ORNAMENT_SIZE` (in metres) instead: the SVG exporter's dash array, and the slope `l-size` Therion requires. Therion draws all other line ornamentation itself.

Lines are oriented by point order (Therion's convention: the side matters for walls and ticked types). With the "Auto-Orientation" quick setting on (`SketchPreferences.Toggle.AUTO_ORIENTATION`, default on), wall-kind lines are auto-oriented when the stroke is finished: `LineOrienter` infers the passage-interior side from the survey centreline (per-segment votes for the side the nearest leg is on, weighted by length; legs rather than stations, since the nearest station may be far off down a long leg while a station of a parallel passage is just beyond the wall, and splays are left out as they run to the walls and possibly beyond) and reverses the stored point order if needed, so the data is canonical whichever way the user drew it. Ticked types can't in general be inferred — only the user knows which side the drop is — so they keep the drawn direction, with live tick rendering as feedback. The exception is a line drawn round something (`LineType.isOrientedByLoop`): a hole edge (`LineType.isHoleEdge`: PIT and CHIMNEY) round its hole, or a boulder outline (`LineType.isOutline`: ROCK_BORDER). With Auto-Orientation on, `LoopOrienter.orientInsideOfLoop` reverses it if needed so its inside is on the side given by `LineType.hasLoopInsideOnRight`: for a hole edge, the side its ticks fall on, so they point inwards; for a boulder outline, the right on screen, which after the export y-flip puts the rock on the left as the Therion wiki asks of rock-border. The line encloses something if its ends meet (within the Snap to Lines distance), or if both ends meet the same wall, in which case the stretch of wall between them closes the loop; the loop's winding (`PolygonUtils.signedArea`) gives which side its inside is on. Steps, slopes and overhangs are left alone, since a loop of those could as well be a raised block as a hollow. Before that, an outline whose ends come within the same distance is closed, by adding its first point again at the end, so Therion fills it (it fills closed rock-borders with the background colour). This happens whatever the Auto-Orientation setting, as it changes the shape rather than the direction. A boulder outline has no ornamentation, so nothing on screen shows its direction; it only shows in the export. Tools → Flip Last Line reverses the most recently drawn oriented line (`Sketch.flipLineDetail`, a delete-and-replace so it's one undo step). Every wall-kind line has its rock side (the side away from the passage interior) shaded on screen, so a wrong auto-orientation guess can be spotted anywhere in the sketch. The shading (`WallRockSide`) is a faint gradient, stronger against the wall, with fine stipple fading out into the rock; like ornamentation it's stamped along the line with `PathDashPathEffect`, sized by the ornament size. It's feedback only — never exported and not shown on a stroke in progress. Ticked types get no shading since their ornamentation already shows their orientation.

Two rendering caveats: path effects only work on a hardware-accelerated canvas from API 28, so on older devices `SketchView` draws in software instead (slower, but the ornamentation shows); and zoomed far enough out the ornamentation would render as a smear, so below a minimum on-screen advance the effect is dropped and the line drawn as a plain stroke. `LineRenderer` caches one `Paint` per type (and one per layer of wall rock-side shading) alongside the on-screen ornament size its effect was built for, rebuilding only when that changes (i.e. on zoom) rather than every frame.

On export, semantic lines become first-class Therion `line wall` / `line pit` etc. commands in the th2 — Therion draws the ornamentation itself. This can be turned off with the "Export typed lines" Therion export setting. Unlike areas, semantic lines also stay in the XVI tracing background (all paths do), so the tracing is always a complete record of the sketch whether or not th2 line export is on; the duplication is harmless since the XVI is only a background reference. SVG gets a class attribute naming the type plus the width factor and (for dashed types) a dash array; tick ornamentation is not reproduced in SVG yet.

## Drawing an Area

An area is sketched like a path — `sketch.startNewArea(Coord2D, AreaType)` creates the `activePath`, `lineTo` extends it — but `sketch.finishArea(AreaType)` closes the outline into a polygon and adds an `AreaDetail` instead of a path. Degenerate outlines (fewer than 3 points after simplification) are discarded, as is anything enclosing less than a minimum area: a square 10dp across on screen, converted at the current zoom (`TouchTolerances.getMinimumArea`), so a stray tap or a tiny lobe doesn't leave a speck behind. Erasing applies the same minimum to the pieces that survive, dropping slivers.

To be sure of closing an outline, people tend to carry on past where they started. Closed as drawn, that overshoot (and any lead-in before the crossing) would enclose a little flap outside the shape, left as a jagged spike or notch where the ends meet. So before anything else, `PolygonUtils.trimOvershoot` looks for a crossing between the stroke's opening and closing stretches (the first and last 15% of its length) and cuts the stroke there, joining the ends at the crossing. The window is kept well short of a quarter because a figure of eight started at one end crosses itself a quarter of the way along, and that must not cost it a lobe. A stroke that falls short is closed with a straight line, after `PolygonUtils.trimHooks` has cut off any hooks: ends that came close together and then curled away from each other as the finger lifted, which would leave a kink either side of the closing line. The stroke is cut where its ends came closest. To avoid misreading a narrow channel (whose two sides are about as close as its ends) and lopping off its tip, hooks are only looked for within twice the final gap of each end, and only trimmed if the ends came within half that gap.

A single stroke can also cross itself elsewhere. `PolygonUtils.normalise` resolves such a stroke using the *winding* fill rule and keeps only outermost contours, so the crossing is absorbed into the boundary rather than punching a hole: interior loops from one drawing action are always discarded. This is a deliberate choice — a caver is far more likely to cross a stroke by accident than to draw a hole that way, and stray holes would be an annoying artefact. Deliberate holes come from erasing or merging instead (see below). A self-crossing stroke can also enclose two disjoint lobes, in which case each becomes its own area. If the platform op fails or returns nothing, `finishArea` falls back to using the stroke as drawn rather than silently discarding the user's work.

If the new polygon overlaps existing areas of the same type *and* colour, they are all merged into one via `PolygonUtils.union` as a single undoable operation. So a patch of sand drawn across a pool stays a separate area on top of it. Long-pressing an area — on its edge, or anywhere in its filled part when no other detail's edge is nearer — with the move, select, line, area or symbol tool opens `AreaContextMenu`, to change its type or colour or delete it. Retyping (`Sketch.retypeAreaDetail`) is a delete-and-replace that goes through the same merging, so a retyped area joins any of its new type and colour that it overlaps, in one undo step; it takes the new type's auto colour if that mode is on (Blue Water, Brown Mud), and otherwise keeps its colour. When the "Blue Water" toggle is on, new water and sump areas record `Colour.BLUE` (mirroring the water symbol behaviour).

### Area types and fills

`AreaType` lists the kinds of area (water, sump, sand, clay, pebbles, debris, blocks), each named after the Therion area it exports as. The user picks one from the area type toolbar, opened by tapping the area tool while it is already selected (as with line types and symbols); the choice is remembered in `SketchPreferences`.

Each type carries a `Fill`: a square tile of marks (polylines, closed polygons, filled dots, outlined rings) measured in dp. This one definition drives everything: `AreaRenderer` renders each tile into an `ALPHA_8` bitmap once and fills areas through a repeating `BitmapShader` (an alpha mask, so it takes the area's colour from the paint), rendered at twice its on-screen size and scaled by `getPatternScale` so the pattern is anchored to the cave as lines' ornamentation is, and `SvgExporter` writes the same marks into an SVG `<pattern>`, converting dp to metres at `Fill.METRES_PER_DP`. Marks stay inside their tile, apart from lines meant to join up with the next tile (water's hatching), so the repeats butt together seamlessly. The toolbar icons (`drawable/area_*.xml`) show the same patterns, drawn larger inside a common pool outline.

### Holes

An `AreaDetail` has an outline contour plus zero or more *holes* — unfilled islands within it. Holes arise from two routes: erasing into the middle of a pool punches one, and merging areas that together enclose a gap (four "walls" of water forming a ring, say) turns that gap into one. Both are handled by the same mechanism, so neither needs special-casing. Note that drawing a self-crossing outline in one stroke is deliberately *not* a third route — see above.

Holes are not nested — a hole never contains a further filled region. That can't arise from drawing, merging or erasing without deliberate effort, and if it somehow does, the even-odd fill rule renders the innermost contour filled, which is the sensible picture anyway.

Because the courtyard of a ring isn't part of the area, `PolygonUtils.overlap` tests against the whole contour set rather than just the outline: an area drawn inside a courtyard stays separate instead of merging and filling it in.

`PolygonUtils` (control/geometry) implements region union/subtraction on top of `android.graphics.Path` boolean ops, recovering contours by reading the result's vertices back with `Path.approximate` (so untouched stretches of boundary survive any number of operations unchanged; only the eraser's curved cut is approximated) and then sorting them into regions (a contour inside another is a hole). Inputs and outputs both use the even-odd fill rule.

Note that under Robolectric, `Path`'s shadow implements neither real boolean geometry nor multi-contour `PathMeasure` iteration, so union/subtract/overlap can only be exercised on a device or emulator. Below Android 8 (no `Path.approximate`) the contours are sampled with `PathMeasure` instead, which cuts corners a little each time. The contour-splitting and grouping steps are pure geometry and are unit tested directly (`PolygonUtilsTest`).

### Export

Areas are exported to SVG as `<path>` elements with `fill-rule="evenodd"` — one closed subpath per contour, so holes come out unfilled — filled with a `<pattern>` for that combination of area type and colour (see SvgExporter). Therion th2 gets one closed `line border:invisible` per contour plus an `area <type>` command (`area water`, `area sand`, ...) referencing them all; Therion treats the borders after the first as holes, so this maps directly (see Th2Exporter). The XVI tracing background deliberately omits areas — the th2 carries them as first-class editable objects, so baking them into the background would just duplicate them. The PocketTopo exporter does not emit areas.

## Adding Other Elements

```java
sketch.addTextDetail(Coord2D location, String text, float size)
sketch.addSymbolDetail(Coord2D location, Symbol symbol, float size, float angle)
sketch.addCrossSection(CrossSection crossSection, Coord2D touchPointOnSurvey)
```

Every add clears the redo stack and sets `isSaved = false`.

## Deletion

```java
sketch.deleteDetail(SketchDetail toDelete, List<SketchDetail> replacements)
```

When erasing a path fragment (rather than the whole path), `replacements` contains the surviving path segments. Erasing part of an area similarly subtracts a disc from the region; the survivors become the replacements — possibly one shrunken region, possibly one with a new hole if the user erased into the middle, possibly two or more if the notch split it, possibly none if the disc swallowed it. The deleted detail(s) are wrapped in a `DeletedDetail` and pushed onto `sketchHistory`. `deleteDetails` deletes several details in one undoable step (used when merging areas).

Between `startGroupingDeletions` and `endGroupingDeletions`, each deletion is merged into the previous one (`DeletedDetail.followedBy`) rather than pushed as a new entry, so an erasing drag is a single undo step. Anything the group added as a replacement and then deleted again (a fragment erased twice) drops out of the merged entry, as it wasn't there before the group began. `EraseTool.eraseAlong` steps along the gap between touch events so a quick drag doesn't skip over a line; unlike a tap it ignores cross-section bodies, and area interiors unless deleting fragments.

## Undo / Redo

`SketchDetail` entries in `sketchHistory` are either real details (additions) or `DeletedDetail` wrappers (deletions).

- **Undo an addition:** remove the detail from its collection
- **Undo a deletion:** restore the original detail; remove any replacement fragments
- **Redo** reverses the above

## Symbols

`Symbol` is an enum of 26 cave symbols (stalactite, entrance, water flow, etc.). Each has:
- `isDirectional()` — directional symbols (entrance, gradient, etc.) take an angle; non-directional ones are placed immediately
- `getAutoColour()` — `AutoColour.WATER` for water flow, `AutoColour.MUD` for sand and clay, otherwise `NONE`; when that mode ("Auto-Blue Water" or "Auto-Brown Mud" in the drawing pop-up menu) is on, `Sketch.addSymbolDetail` records its colour on the new SymbolDetail instead of the active colour. Area types carry an AutoColour too, applied when an area is drawn or retyped
- `therionName` — used by the Therion exporter
- `svgFilename` — SVG asset used by the SVG exporter
- `createDrawable()` — creates a mutable `Drawable` for rendering

Long-pressing a symbol opens `SymbolContextMenu`, to move or resize it, swap it for another symbol, change its colour or delete it; text's menu offers Move and Resize too. Both switch to a temporary tool extending `DragDetailTool` (`MoveDetailTool`, `ResizeDetailTool`), which highlights the detail, previews it as the next drag would leave it, and makes the change when the drag ends (`Sketch.moveDetail` or `Sketch.resizeDetail`, one undo step) before going back to the tool in use before. Dragging up makes it bigger and down smaller.

The line menu's Reshape works the same way, through `ReshapeLineTool`: a drag starting on the line takes the nearest point on it with the drag, and the line either side follows less and less (a smoothstep falloff along the line), curving back to its old course a reach away (`LineReshaper`, via `LineDetail.pulled`). The reach grows with the pull, 2.5 times its length but at least 40dp, so a short tug makes a small bulge and a long pull a sweeping curve. Points are added along the bent stretch first, so even a long straight segment curves, and that stretch alone is then simplified as a drawn line is; the rest of the line keeps its stored points exactly. An open line's ends stay put, so it stays joined to whatever it met, unless the drag starts within 12dp of one, which then takes the end itself. A closed loop bends round past its start and stays closed. The point order is kept, so the line faces the same way. `Sketch.reshapeLineDetail` is a delete-and-replace, one undo step. A touch away from the line cancels.

## CrossSectionDetail

A `CrossSectionDetail` marks a position on the plan sketch where a cross-section view appears. It holds a reference to a `Station` and an angle. The actual cross-section geometry is **computed dynamically** at render time from the survey legs at that station — it is not stored in the sketch.

## Colour

`Colour` is an enum of 160+ named colours, each with an `intValue` (ARGB, full alpha) and `baseValue` (RGB only). `SketchDetail.getDrawColour(isDarkModeActive)` auto-converts BLACK to WHITE in dark mode at render time — the stored colour is never changed.

The UI exposes only 8 colours via `BrushColour` (BLACK, BROWN, GREY, RED, ORANGE, GREEN, BLUE, PURPLE), each mapping to the corresponding `Colour` entry.

## Coordinate System

Sketch coordinates are in **survey space** (metres). `SketchView` converts to screen pixels through its `Viewport`, which holds the pan offset and the scale in pixels per metre (default 60.0f, range 0.1–500.0f). Hot drawing loops copy the offset and scale into locals and apply the transform inline rather than calling `Viewport.toView` per point. Avoid storing pixel coordinates in sketch data.

## Serialization

`SketchJsonTranslater` serializes to/from JSON. Top-level keys:

| Key | Contents |
|-----|----------|
| `"paths"` | array of `{colour, line-type, points:[{x,y}...]}` (`line-type` omitted for SKETCH, as in pre-line-type files) |
| `"areas"` | array of `{area-type, colour, points:[{x,y}...], holes:[[{x,y}...]...]}` (absent in pre-area files; `holes` omitted when the area has none) |
| `"symbols"` | array of `{location, symbol-id, colour, size, angle}` |
| `"labels"` | array of `{location, text, colour, size}` |
| `"x-sections"` | array of `{station-id, location, angle}` |

Path simplification is re-applied on load. History stacks are not serialized.

## Rendering Overview

`SketchRenderer.draw()` draws a sketch's details in this order, through `AreaRenderer`, `LineRenderer` and `PointRenderer`:
- **Areas:** drawn first (underneath lines): each region is filled with its type's pattern through a repeating bitmap shader and its contours outlined (an even-odd `Path`, so holes are outlined but left unfilled); the shader is anchored to survey space so the pattern doesn't crawl when panning. Only water and sump (`AreaType.hasDefinedEdge`) are outlined at full line weight, since a shoreline is a real edge; other areas get a light outline, at the weight of their fill marks and faded to `AreaType.LIGHT_OUTLINE_OPACITY`, so they don't compete with walls (likewise in SVG export)
- **Paths:** SKETCH paths are batched into `float[]` arrays for `canvas.drawLines()`, the paint colour only being changed when a path's colour differs from the one before; semantic lines are drawn individually via `canvas.drawPath()` with their type's paint so dashes and tick stamps can apply
- **Text:** font size = `textSize * viewport.getScale()`; supports `\n` for multiline
- **Symbols:** rendered as scaled, optionally rotated `Drawable` objects with a colour filter

Off-screen and sub-pixel details are culled via `Viewport.couldBeVisible()` before rendering. Cross-sections are drawn by `CrossSectionLayer` (below), not `SketchRenderer`: `CrossSectionDetail.getProjection()` computes the legs, drawn with a dashed connector line to the actual station.

## The Sketch View

`SketchView` (an Android `View`; `CrossSectionView` extends it for the cross-section editor) is mostly wiring. It owns the parts below, passes the activity's setters on to them, routes touches, and lists the drawing steps in `onDraw`.

Two objects are shared by every part:

- **`Viewport`**: the pan offset and the scale (pixels per metre). It converts between survey and view coordinates, turns an on-screen size in dp into metres at the current zoom (`dpToSurvey`), gives the pattern scale for ornamentation and fills, and holds the visible bounds used for culling. It's plain Java and unit-tested.
- **`SketchState`**: the survey, sketch and projection being shown, the current tool and those it interrupted (a one-use tool interrupts an ordinary one, a pinch or pan either, and each goes back to what it interrupted when done), and the brush colour. The view's setters write here, and the parts read from here rather than asking the view.

**Drawing.** `onDraw` draws, in order:

1. the grid (`OverlayRenderer`)
2. linked surveys, faded; `ConnectedSurveys` keeps them lined up with the survey being shown
3. the survey itself: its sketch (`SketchRenderer`), its cross-sections (`CrossSectionLayer`, main survey only), then its legs and stations (`SurveyDataRenderer`, which calls back for each station so the cross-section layer can draw its facing indicator)
4. the legend and compass (`OverlayRenderer`), the hot corners (`HotCorners`) and, in debug mode, debugging info

Each of these owns its paints and sets them up in an `initialise` method, which `SketchView.initialisePaint` calls. `SketchPaints` holds only what they share (the solid and faded alphas, applying the anti-aliasing preference, looking up theme colours), and `ScreenUnits` converts dp and sp to pixels. The busiest loops (lines, areas, the grid) copy the viewport's offset and scale into locals and do the transform inline, rather than calling `Viewport.toView` for every point.

**Touch.** `onTouchEvent` first deals with what applies whatever the tool:

- a pinch (the scale detector), which also ends an erasing drag
- the end of a modal tool
- a two-finger or hot-corner pan, which switches to `MODAL_MOVE`
- a press on a cross-section's handle or body

It then passes the event to the current tool's `ToolHandler`, looked up in a map from `SketchTool` to handler (`createSketchToolMap`). Each tool class (`MoveTool`, `LineTool`, `AreaTool`, `EraseTool`, `SymbolTool`, `TextTool`, `SelectTool`) keeps its own gesture state and settings: the line type lives on `LineTool`, the area type on `AreaTool`, the symbol on `SymbolTool`. `TouchTolerances` gives touch radii and minimum detail sizes, fixed on screen and converted at the current zoom, and `SketchSelector` finds the station, sketch detail or linked survey under the finger. A tool can also draw feedback on what it's in the middle of doing over the survey (`ToolHandler.drawFeedback`, which does nothing by default), such as the guide line while rotating a cross-section or the highlighted symbol or text being moved or resized; `SketchView.drawToolFeedback` asks the tool in use, or while a pinch or pan interrupts it, the tool it interrupted (`SketchState.getUnderlyingSketchTool`). A tool drawing a detail as feedback can also have it left out of the sketch's normal drawing (`ToolHandler.getHiddenDetail`). Tools reach the view only through `ToolHost` (redraw, context, toast, announcing a survey change, opening a station menu), which a private inner class implements so the view's public API stays small. A long press opens the station menu, or a menu for the detail under the finger: `LineContextMenu`, `AreaContextMenu`, `SymbolContextMenu` (move or resize the symbol, swap it, keeping its place, size and angle, or delete it) or `TextContextMenu` (move, resize, edit or delete). All four also offer a Colour submenu of the brush colours (`ColourSubMenu`, backed by the `Sketch.recolour…` methods); a colour chosen this way holds even where an auto colour (blue water, brown mud) would otherwise apply. Each change is one undo step. Which tools allow these menus is a `SketchTool` trait. Placing text and editing it share `TextEntryDialog`.

**Cross-sections** are one vertical slice, `CrossSectionLayer`, because drawing and touch share state there. Drawing records where each handle is, for touch to hit-test, and the move and rotate gestures keep the in-progress drag or angle, for drawing to preview. The layer owns its paints, its drawing, hit-testing, the position, move and rotate tools, and opening the editor. It draws each section's legs and centre mark through `SurveyDataRenderer`, and its sub-sketch through `SketchRenderer`. Its host adds `getViewContext` to `ToolHost`.

The cross-section editor (`CrossSectionActivity`, with `CrossSectionView`) draws the splays of a section on a leg in two colours, one per station, and a bar of four buttons chooses whose are shown: the first station (upstream), the second (downstream), both, or neither (`CrossSectionView.StationFilter`). `CrossSection.getProjectionOf` gives the splays of one station, each station's part is drawn in its own pass through `SurveyDataRenderer.drawLegs`, and the bar is hidden for a section at a station, which has only its own splays. The bar's buttons are tall and bold, and the one chosen is filled with its colour; every splay in the editor ends in a dot (`SurveyDataRenderer.setSplayEndDotted`), so the dots outline the walls. The tools are in the top row of the toolbar and the colours under them.

`CrossSectionView` changes the view's behaviour by overriding `getViewContext`, `isLegInPlane`, `isCompassShown`, `checkForChangedSurvey` and `onDraw`.

## Key Files

| File | Purpose |
|------|---------|
| `model/sketch/Sketch.java` | Main container |
| `model/sketch/LineDetail.java` | Path/line element |
| `model/sketch/LineType.java` | Line type enum (wall, pit etc.) with per-type appearance |
| `model/sketch/AreaDetail.java` | Filled region element (outline plus holes) |
| `model/sketch/AreaType.java` | Area type enum, with each type's Therion name and fill pattern |
| `control/geometry/PolygonUtils.java` | Polygon union/subtraction (Path ops) |
| `model/sketch/SymbolDetail.java` | Symbol element |
| `model/sketch/TextDetail.java` | Text label element |
| `model/sketch/CrossSectionDetail.java` | Cross-section element |
| `model/sketch/DeletedDetail.java` | Undo/redo wrapper |
| `model/sketch/Symbol.java` | Symbol enum |
| `model/sketch/Colour.java` | Colour enum |
| `model/sketch/BrushColour.java` | UI colour picker enum |
| `control/sketch/SketchView.java` | Rendering and touch handling |
| `control/sketch/Viewport.java` | Pan and zoom; survey↔screen coordinates, dp to metres at the current zoom, pattern scale; culling |
| `control/sketch/SketchState.java` | The survey, sketch and projection being shown, and the current tool and those it interrupted; shared by the view and its parts |
| `control/sketch/SketchPaints.java` | What paints share: solid/faded alphas, anti-alias preference, theme colours |
| `control/sketch/ScreenUnits.java` | dp and sp to pixels |
| `control/sketch/SketchRenderer.java` | Draws a sketch: areas, then lines, then text and symbols |
| `control/sketch/LineRenderer.java` | Plain and typed lines, ornament and rock-side shading paints and caches |
| `control/sketch/AreaRenderer.java` | Area fills and outlines, fill pattern shaders |
| `control/sketch/PointRenderer.java` | Text and symbols, the details placed at a point |
| `control/sketch/SurveyDataRenderer.java` | Legs, splays and stations, with their paints, labels, icons and the active station's highlight |
| `control/sketch/OverlayRenderer.java` | Grid, legend and scale bar, compass, debugging info |
| `control/sketch/HotCorners.java` | Hot corners (top right, bottom left, bottom right): hit-testing for the modal pan, and drawing |
| `model/sketch/SketchMode.java` | The toolbar menus (create, modify, delete, settings): each mode's tool buttons, default tool and next mode |
| `control/sketch/LineContextMenu.java` | The long-press menu on a line: flip it or change its type |
| `control/sketch/CrossSectionLayer.java` | Cross-sections on the sketch: drawing, hit-testing, and the place/move/rotate/open gestures |
| `control/sketch/*Tool.java` | One class per sketch tool (`ToolHandler`), each owning its gesture state; dispatched from `SketchView.onTouchEvent` by tool |
| `control/sketch/TouchTolerances.java` | Touch radii and minimum detail sizes, fixed on screen and converted at the current zoom |
| `control/sketch/SketchSelector.java` | Finds the station or line under the finger |
| `control/io/basic/SketchJsonTranslater.java` | Serialization |

## Toolbar modes (portrait)

In portrait the bottom bar shows the tools of one `SketchMode` at a time. A small arrow on each side of the menu name in the bar header steps to the previous or next mode, as a hint that the bar can be swiped, and the fold button at the right end of the tools row hides the colour row, the pop-up pickers and every tool but the one in use. Its place on the bar does not change when folded. The bar is a `SwipeModeBar`: swiping it sideways steps to the next or previous mode, without disturbing taps on its buttons. `SketchActivity.updateToolbarForMode` applies all of this, and runs whenever a tool or mode is selected; a tool chosen some other way moves the bar to its mode. The folded state is kept in `SketchPreferences`. Landscape still uses the older side toolbars, so `updateToolbarForMode` returns at once there.

The main menu over the top left of the sketch is gone: the side buttons and the wheel reach every mode, and the tile at the middle of the wheel steps through all five, and a sideways swipe over the round button (`SketchActivity.onWheelButtonTouch`) steps to the next or the previous one without opening the wheel, so manage and settings are a swipe or two away. The wheel has a second, outer arc of commands that are the same on every menu: pan, info and settings (`ToolWheelView.Item` with `isOuter`). The portrait layout no longer shows the bottom bar: it stays in the layout, hidden, because the tool buttons in it are still the source of the icons, labels and click handling, and `SketchActivity` drives them as before. The drawing has the whole screen, with controls floating over it. Undo, redo and the two zoom buttons keep their ids and sit in the corners. A round button at the bottom right (`buttonToolWheel`) shows the tool in use and opens a `ToolWheelView`: the tools of the active mode fanned out around the button, plus the reset to the standard settings when the tool has options. The tile at the middle of the wheel shows the mode and steps to the next one. A strip at the bottom (`pill`) shows the colour, which opens the colour row (`colourBar`, now floating above the strip), and the type of line, area or symbol, which opens the matching pop-up picker, or the size and filters of an eraser. `SketchActivity.updateFloatingControls` keeps all of them in step, and `floatingLayout` is false in the layouts that do not have them (landscape, the cross-section editor), where the old behaviour is unchanged. A long press on empty space does not open the wheel: a long press is for the menu of whatever is under the finger.

Down the left side of the sketch, above the legend and compass at the bottom left, are six fixed buttons: create, erase, modify, pan, zoom and info (`rail`, with `SketchActivity.onRailTouch`). A button works while a finger is on it (with two held at once, letting go of both goes back to what was in use before the first), so one thumb can hold erase while the other hand drags over the lines; the tool and mode in use before are put back as soon as the finger lifts. A double tap keeps the tool on without the finger, until that button is tapped again. The touches reach the sketch and the side buttons separately because the views split multi-touch events. Create, erase and modify each bring back the tool last used in their menu (`lastToolInMode`). Modify brings back the tool last used in its menu, the reshape tool at first: `TransformTool` of kind RESHAPE, where a tap picks a line, which stays highlighted, and only a drag that starts on the picked line pulls it into a new shape (the line either side bends to follow, as in `LineDetail.pulled`); a drag that starts elsewhere pans, and a tap on empty space lets go. A cross-section put on a leg is cut at the point of the leg nearest to where it was tapped or long-pressed (`SketchView.legTouchOnView`, `CrossSectionLayer.startPositioningOnLeg`), not half way along; the following tap still places its drawing. Letting go of a side button leaves a step like that alone, rather than cancelling it. Pan is the move tool, zoom (`ZoomTool`) zooms by a vertical drag around where the finger landed, and info pans like the move tool and tells what is tapped (`SketchView.showInfoAt`): the name of a station; the type and length in metres of a line; the type, surface in square metres and perimeter of an area, which is also found by a tap inside it once nothing nearer is; the name of a symbol; the words of a text; or the length, azimuth and inclination of a leg. A seventh button, cut, puts the cross-section tool (`CutLineTool`) in use: a line dragged across the plan is drawn with arrows on the side the section will face (to the right of the drag), and on letting go `SketchSelector.findCut` takes the station the line passes close to or, failing that, the leg it crosses nearest to its middle, and `CrossSectionLayer.startPositioningCut` cuts there at that angle (the fraction along the leg being the crossing point); a tap still cuts at the station or leg tapped. The drag does not pan the view while this tool is in use. Zoom and info are not saved as the selected tool, so they never come back after a restart. The floating controls cover most of the hot corners and the pan button does their job, so `SketchView.suppressHotCorners` turns them off in this layout.

The modes offer these tools:

- Create: line, symbol, area, text, and cross-section. The cross-section tool pans like the move tool, and a tap on a station or a leg starts positioning a cross-section there, as the long-press menus do (plan and extended elevation only).
- Modify: move (pan) and edit. The edit tool also pans, and a tap opens the same context menu as a long press on a station, leg or detail, which is where reshape, move and resize live. `SketchView.openMenuAt` is shared by both.
- Delete: the eraser, delete instance, and delete drawing. Delete instance is `EraseTool` built for taps only, which always removes the detail whole. Tapping the eraser or delete instance again opens `EraseOptionsDialog`: the eraser size (`SketchPreferences.getEraserScale`, from half to five times the standard reach, not used by delete instance) and the filters (`SketchPreferences.EraseFilter`) that say which kinds of detail may be erased, which both tools respect. Delete drawing is an action, not a tool: after a confirmation it calls `Sketch.deleteAllDrawing`, one undo step that leaves cross-sections alone.
- Manage: move a gallery, put it back, and change how a gallery is shown. See "Moving galleries" and "How a gallery is shown" below.
- Settings: the existing quick settings menu, a button that keeps the options as they are as the standard, and a factory reset (with confirmation). The Standard pill in the bar header puts the options of the tool in use back to the standard. `SketchPreferences` keeps the standard as prefixed copies of the option keys, and an option with no value is at its factory value.

Not built yet: the rotate tool and the landscape layout.

## Moving, resizing and turning drawings

The Modify menu has three tools, each a `TransformTool` of one kind (`TRANSFORM_MOVE`, `TRANSFORM_RESIZE`, `TRANSFORM_ROTATE`). A tap picks the nearest line, area, symbol or text (cross-sections are not offered) and highlights it; then a drag that starts anywhere changes it, shown as it will be while the finger is down. Moving translates it by the drag, resizing scales it about its middle by a factor that follows the drag to the right or up (e to the power of the drag over 150 dp, kept between 0.1 and 10), and turning rotates it about its middle by the angle the finger sweeps round it. The change is made when the finger lifts, as one undoable step (`Sketch.deleteDetail` with the changed copy as replacement), and the changed detail stays picked. A tap on another detail picks that one, a tap on empty space lets go, and with nothing picked a touch pans. The tools pick again from scratch whenever another tool is chosen. The existing Edit tool (a long press for a menu, including reshaping a line) stays as the reshape tool, and the one-use move and resize tools of its menu are unchanged.

## Moving galleries

A gallery is the part of the survey that starts at any station but the origin: the leg that leads to the station, and everything onward from it. The drawing can move one for readability without touching the survey data. `Sketch` keeps a map from the name of a gallery's first station (the one the leading leg leads to) to an offset, saved in the sketch file under `galleries`. `GalleryLayout.apply` takes a projection and returns it with each offset added to every station of the gallery and to the leading leg too, so the gallery moves as one rigid piece and the fork stays put. It is used where the sketch view gets its projection (`SketchActivity.getProjection`) and by the SVG, Therion and export-frame code, so drawings and exports line up. Offsets are passed on downstream: a gallery moved within another adds its offset to the other's (`GalleryLayout.getOffsetAt` sums them along the way from the origin). Renaming a station that starts a moved gallery drops its offset.

`GalleryTool` does the selecting and dragging. A tap on a station, or on a leg for the station it leads to, selects the gallery that starts there and highlights it (the origin cannot start one); a tap on empty space lets go. Only a drag that starts on the selected gallery moves it, so any other touch pans and nothing moves by accident. A ghost of the gallery follows the finger and, on release, `Sketch.moveGallery` records one undo step (`GalleryMove`) that changes the offset and replaces the details attached to the gallery with moved copies. `GalleryLayout.findAttachedDetails` decides what is attached: a line, area, symbol or text is attached if it is nearer to the gallery's legs and splays (the leading leg included) than to any other, and a cross-section if its anchor is. The gallery can also be selected from the station long-press menu on the plan (Move from here), which selects the move tool and the gallery together.

Details are tied to a gallery when they are drawn. Each `SketchDetail` has an optional layer, the name of the station it was drawn beside (`GalleryLayout.findAnchor`: the station the nearest leg leads to, or for a splay the one it starts from). `Sketch` has a layer resolver, set by `SketchView.setSketch` on the plan only, and tags every detail as it enters the history, in `addSketchDetail` and `deleteDetails` (replacements included); a detail that is moved with a gallery keeps its tag. The layer is saved with each line, area, symbol and text under `layer`. `GalleryLayout.findAttachedDetails` takes a detail with a layer by that station, if the station still exists, so it moves with the gallery that holds it, and falls back to nearness for a detail with no layer, such as one drawn before layers existed. Cross-sections go by their anchor as before.

A moved gallery is joined to the station it branches from by a dashed line, drawn by `GalleryLinkRenderer` from that station to where the gallery's leading leg now starts.

Putting back at the origin does not use a tool. The Put galleries back button in Manage opens `GalleryDialogs.showReset`, a list of the galleries that have been moved and by how much, where a tap on one puts it back and a button puts them all back, and the station long-press menu has Put back at its origin from here. Putting back works from a station onward and is passed on downstream too: `GalleryLayout.planPutBack` sets the offset of that station so that it and everything after it is where the survey puts it, drops the offsets of the galleries moved inside it, and moves the attached details back by how far each stretch was shifted, all as one undoable step (`Sketch.moveGalleries`). What comes before the station stays as it is, so only part of a moved gallery can be put back.

## Galleries stacked in the plan

`GalleryUnderlay` works out, for drawing only, how galleries (the trunk and each branch from a fork) lie over one another in the plan. A gallery counts as higher where its legs are more than a metre higher than the other's at a point its passage covers; a passage covers the ground within the typical splay length of its legs, but only once walls have been drawn in that gallery within reach of the point, so nothing is dashed under a gallery that has no borders yet. Where a gallery lies under another, its wall lines are drawn as underlying walls (dashed), its other details are left out, and the colour of the dashes tells apart the galleries of a stack: the first underneath keeps the colour of its walls and has green arrows, the next ones are magenta, then green, blue and orange. A colour the user has given a gallery (gallery style) wins over these, for its dashes and arrows, and a style's line type never turns underlying walls solid. `SketchView` draws a copy of the sketch made with `Sketch.showingDetails` from the result, worked out again only when the survey or the sketch changes.

When a gallery has been moved, its first stretch (the walls within 6 m of its start, nothing else) stays where the survey puts it, as faint dashes (`ghost`), and an arrow runs from it to the same stretch of the moved gallery, which keeps all its details. The sketch itself is never changed by any of this, and the exports do not show it yet.

## How a gallery is shown

A gallery can be shown in a colour of its own, fainter, or with all its lines of one type, to read a crowded plan. `GalleryStyle` (colour, opacity as a percentage, line type, each optional) is kept by `Sketch` for the first station of a gallery (`getGalleryStyles`, saved under `gallery-styles`) and never changes the details. A style applies to everything after its station unless a later station has one of its own. `GalleryStyling.apply` sorts the details to draw (the sketch's, or those `GalleryUnderlay` leaves) into layers by opacity, copying the details of a styled gallery in the colour or line type asked for; the gallery of a detail is its layer, or the nearest station if it has none. `SketchView` draws each layer with its own alpha, the first with the line being drawn, and works the layers out again only when the survey or the sketch has changed. `GalleryStyleDialogs` is the dialog, reached from Manage (Look of a gallery, for the gallery selected with Move a gallery) and from the station long-press menu on the plan. Changing a style is not an undo step.

## Symbols the user draws

A custom symbol (`CustomSymbol`) is a set of strokes in a square from -0.5 to 0.5 each way, each in one of at most three colours. The symbols are kept as JSON in the sketch preferences by `CustomSymbolLibrary`, with the one in use. `CustomSymbolDialogs` has the list (choose, delete, new) and the editor, which draws with `CustomSymbolEditorView`; changing a colour slot in the editor recolours every stroke drawn in it.

The Your own symbols tool (`CUSTOM_SYMBOL`, in Create) stamps a copy where the finger lifts: `CustomSymbol.createDetails` returns the strokes as ordinary line details at the placed size, and `Sketch.addDetails` adds them as one undoable step. Because a stamp is plain lines, it renders, exports and saves like any drawing, and the eraser removes it a stroke at a time; the delete-instance tool removes one stroke. Only the library lives outside the sketch, so it does not travel with a survey file.
