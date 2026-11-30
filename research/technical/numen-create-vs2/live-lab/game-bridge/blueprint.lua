-- Standalone entry point for the same geometry used in game.
local input = assert(io.open(arg[1], "rb"))
local source = input:read(65537) or ""
input:close()
assert(#source <= 65536, "Blueprint source exceeds 64 KiB")

local cells, seen = {}, {}
local lo, hi = {}, {}
for axis = 1, 3 do
  lo[axis], hi[axis] = assert(tonumber(arg[axis + 1])), assert(tonumber(arg[axis + 4]))
end

local function put(x, y, z, state, expected)
  for axis, n in ipairs({x, y, z}) do
    assert(math.type(n) == "integer" and n >= lo[axis] and n <= hi[axis], "Blueprint cell outside its site")
  end
  assert(math.type(x) and math.type(y) and math.type(z), "Blueprint position needs three integers")
  local at = string.format("%d,%d,%d", x, y, z)
  assert(not seen[at], "Duplicate blueprint position " .. at)
  local function safe(value)
    return type(value) == "string" and #value <= 220 and value:match("^[a-z0-9_:=,%[%.%]/%-]+$")
  end
  assert(safe(state) and (expected == nil or safe(expected)), "Invalid blueprint state at " .. at)
  assert(state ~= "minecraft:air" or (expected and expected ~= state), "Removal requires a non-air expected state")
  assert(#cells < 4096, "Too many blueprint cells")
  seen[at] = true
  cells[#cells + 1] = table.concat({at, state, expected or "minecraft:air"}, "\t")
end

local folder = arg[0]:match("^(.*[/\\])") or ""
local helper = setmetatable({put = put}, {__index = _G})
local env = assert(loadfile(folder .. "blueprint-geometry.lua", "t", helper))()
env.put = put
local program = assert(load(source, "blueprint", "t", env))
local steps = 0
debug.sethook(function()
  steps = steps + 1000
  assert(steps < 2000000, "Blueprint instruction budget reached")
end, "", 1000)
program()
debug.sethook()
assert(#cells > 0, "Blueprint returned no cells")
io.write(table.concat(cells, "\n"), "\n")
