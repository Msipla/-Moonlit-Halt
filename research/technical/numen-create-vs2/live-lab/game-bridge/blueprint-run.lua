local M = {}

---Build or resume a saved additive design through the same authorized construction path.
---@param id string Blueprint id returned by engineering.blueprint.prepare.
---@return table The full site's readback and the current attempt's write count.
function M.resume(id)
  local blueprints = engineering.blueprint
  local readback = blueprints.verify(id)
  local receipt = {id = id, written = 0, total = readback.total, confirmed = readback.confirmed}
  if readback.conflicts > 0 then
    receipt.stage, receipt.conflicts = "conflict", readback.examples
    return receipt
  end
  local first, batches = 1, 0
  while first <= readback.total and batches < 8 do
    local batch = blueprints.batch(id, first)
    if batch.conflict ~= "" then
      receipt.stage, receipt.conflicts = "conflict", {batch.conflict}
      break
    end
    if #batch.cells > 0 then
      local work = engineering.construction.construct(batch.cells)
      receipt.written = receipt.written + work.written
      if work.stage ~= "complete" then
        receipt.stage, receipt.error, receipt.rejects = work.stage, work.error, work.rejects
        break
      end
      batches = batches + 1
    end
    first = batch.next
  end
  readback = blueprints.verify(id)
  receipt.confirmed, receipt.pending = readback.confirmed, readback.empty
  if readback.conflicts > 0 then
    receipt.stage, receipt.conflicts = "conflict", readback.examples
  elseif not receipt.stage then
    receipt.stage = readback.empty == 0 and "complete" or "checkpoint"
  end
  return receipt
end

---Compile and save the original design before passing any edits to the construction path.
---@param source string Additive Lua using put, box or gable.
---@return table The verified construction receipt, including the saved blueprint id.
---@param region? table Optional same ordered {from,to} surveyed for numeric at() slots.
function M.build(source, region)
  local plan
  if region then plan = engineering.blueprint.prepare(source, {region = region})
  else plan = engineering.blueprint.prepare(source) end
  print("Saved blueprint " .. plan.id .. " (" .. plan.total .. " cells)")
  return M.resume(plan.id)
end

return M
