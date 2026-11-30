---
name: lua_blueprint
description: Draw and actually build a Lua blueprint when the player asks to build, furnish, or decorate a creative site. Saves it for safe resume. Use for vehicle or static construction.
---

Only use this workflow for an explicit construction request in the authorized site.

1. Scan once. Replace the min and max with the player's ordered box. No further tool/module investigation is needed.

```lua
local s = engineering.blueprint.scan(min, max)
print(s.materials)
for _,row in ipairs(s.surface_slots) do print(row) end
```

Each row shows absolute Y and X, followed by pairs `slotID@Z` for supported empty positions. Keep the entrance, access, and reserved spaces open. Choose your own style, layout, and small number of blocks. A furnished vehicle only needs enough blocks to distinguish its functional areas, including an actual new barrel if requested. Use only the returned IDs; benches or berths can be stairs or planks. For a freestanding building, also read `s.layers` in the same call. Layers have absolute Y and Z, with ascending X columns.

2. Use the next call to build. Put your own Lua between the long string delimiters. For a vehicle write one `at(slotID,"minecraft:block")` for each chosen slot, with no local redefinition of at. Pass the actual scan corners. For freestanding designs you can use `put(x,y,z,block)`, `box(x1,y1,z1,x2,y2,z2,block)`, or `gable(x1,z1,x2,z2,y,block,axis,overhang,endBlock)` and bounded loops. Every position appears only once.

```lua
print(engineering.blueprint.build(source, {from=min,to=max}))
```

3. Report confirmed, written, and pending counts and the saved ID from the receipt. If the Lua or material is invalid, revise the draft once. Preserve every existing occupied cell. When a conflict or permission refusal occurs, report what blocked it, and wait for the player. When asked to resume, call `print(engineering.blueprint.resume(saved_id))`. Ordinary conversation and mechanical production workflows continue normally.
