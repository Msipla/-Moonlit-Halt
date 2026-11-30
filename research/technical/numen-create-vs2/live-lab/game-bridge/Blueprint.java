package lab;

import com.dwinovo.lua.LuaSandbox;
import com.dwinovo.numen.api.sdk.Doc;
import com.dwinovo.numen.api.sdk.Fn;
import com.dwinovo.numen.api.sdk.Pending;
import com.dwinovo.numen.api.sdk.ServerCall;
import com.dwinovo.numen.script.ApiError;
import com.dwinovo.numen.script.ErrorKind;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_3218;
import lab.EngineeringSite.Site;

public final class Blueprint {
    private Blueprint() {}

    private static final int SOURCE_BYTES = 65536;
    private static final int MAX_CELLS = 4096;
    private static final int SAVE_LIMIT = 32;
    private static final Gson JSON = new Gson();
    private static List<Frame> clearZones = List.of();
    private static final String KEYS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+/";
    private static final Set<String> MATERIALS = Set.of("minecraft:oak_planks", "minecraft:spruce_planks",
        "minecraft:stone_bricks", "minecraft:glass", "minecraft:barrel", "minecraft:stripped_spruce_log",
        "minecraft:oak_stairs", "minecraft:spruce_stairs");
    private static final LuaSandbox.Limits LIMITS = new LuaSandbox.Limits(250_000, 250_000, 262_144, Duration.ofMillis(180));
    private static final String DESIGN_ENV = "local _ENV = {put=put, box=geometry.box, gable=geometry.gable, "
        + "pairs=geometry.pairs, ipairs=geometry.ipairs, math=geometry.math, at=at}\n";

    public record Region(@Doc("Inclusive minimum x,y,z, within the configured work site.") class_2338 from,
                         @Doc("Inclusive maximum x,y,z, within the configured work site.") class_2338 to) {}
    public record Survey(class_2338 from, class_2338 to, List<String> legend, List<String> layers,
                         List<String> materials, List<String> surface_slots) {}
    public record Source(@Doc("Original Lua design using only put, box, gable, bounded loops and math; no markdown fences.") String source, Optional<Region> region) {}
    public record Saved(@Doc("ID returned by prepare, in this owner's current world.") String id) {}
    public record Cursor(String id, int first) {}
    public record Status(String id, int total, int confirmed, int empty, int conflicts, List<String> examples) {}
    public record Batch(List<Site.Cell> cells, int skipped, int next, String conflict) {}

    private record Cell(int x, int y, int z, String state) {
        class_2338 position() { return new class_2338(x, y, z); }
        Site.Cell forSite() {
            return new Site.Cell(position(), state, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        }
    }
    private record Plan(String source, List<Integer> region, List<Cell> cells) {}
    private record Frame(int x, int y, int z, int width, int height, int depth) {
        boolean contains(int px, int py, int pz) {
            return px>=x && px-x<width && py>=y && py-y<height && pz>=z && pz-z<depth;
        }
        int slot(int px, int py, int pz) {
            return 1+(px-x)+width*((pz-z)+depth*(py-y));
        }
        List<Integer> coordinates(int id) {
            if (id<1 || id>width*height*depth)
                throw new LuaSandbox.ScriptError("slot outside the surveyed region");
            int n = id-1;
            return List.of(x+n%width, y+n/width/depth, z+n/width%depth);
        }
        List<Integer> bounds() { return List.of(x, y, z, x+width-1, y+height-1, z+depth-1); }
    }

    static void configureClearZones() {
        var value = System.getProperty("engineering.blueprint.keep_clear", "");
        if (value.isBlank()) return;
        var zones = new ArrayList<Frame>();
        int[] site = EngineeringSite.blueprintBounds();
        for (String part : value.split(":", -1)) {
            var c = Arrays.stream(part.split(",", -1)).map(String::trim).mapToInt(Integer::parseInt).toArray();
            if (c.length!=6 || zones.size()>=16)
                throw new IllegalArgumentException("engineering.blueprint.keep_clear needs up to 16 six-coordinate boxes");
            for (int i=0; i<3; i++) {
                if (c[i]<site[i] || c[i+3]>site[i+3] || c[i]>c[i+3])
                    throw new IllegalArgumentException("blueprint keep-clear box must be inside engineering.site");
            }
            zones.add(new Frame(c[0], c[1], c[2], c[3]-c[0]+1, c[4]-c[1]+1, c[5]-c[2]+1));
        }
        clearZones = List.copyOf(zones);
    }

    private static boolean reserved(int x, int y, int z) {
        return clearZones.stream().anyMatch(zone -> zone.contains(x,y,z));
    }

    private static Frame frame(class_3218 level, Region region) {
        var from = region.from();
        var to = region.to();
        Site.check(level, from);
        Site.check(level, to);
        Site.require(to.method_10263()>=from.method_10263() && to.method_10264()>=from.method_10264()
            && to.method_10260()>=from.method_10260(), "use ordered region corners");
        var frame = new Frame(from.method_10263(), from.method_10264(), from.method_10260(),
            to.method_10263()-from.method_10263()+1, to.method_10264()-from.method_10264()+1,
            to.method_10260()-from.method_10260()+1);
        Site.require((long)frame.width()*frame.height()*frame.depth()<=MAX_CELLS,
            "use a region of at most 4096 cells");
        return frame;
    }

    @Fn("Read real site blocks in one compact matrix. Each layer starts with absolute Y; each row starts with absolute Z; "
        + "columns are ascending X from from.x. Legend indices use 0..9, A..Z, a..z, +, /; 0 is vacant. "
        + "Send from,to once for the player's authorized build region. surface_slots lists observed air over solid support as ID@Z at X,Y. No writes.")
    public static Survey scan(ServerCall call, Region args) {
        var level = Site.level(call);
        var from = args.from();
        var to = args.to();
        var frame = frame(level, args);
        var palette = new LinkedHashMap<String,Integer>();
        palette.put("minecraft:air", 0);
        var layers = new ArrayList<String>();
        var slots = new LinkedHashMap<String,StringBuilder>();
        for (int y=from.method_10264(); y<=to.method_10264(); y++) {
            var layer = new StringBuilder().append(y).append(':');
            for (int z=from.method_10260(); z<=to.method_10260(); z++) {
                layer.append(' ').append(z).append('=');
                for (int x=from.method_10263(); x<=to.method_10263(); x++) {
                    var pos = new class_2338(x, y, z);
                    Site.check(level, pos);
                    var state = level.method_8320(pos);
                    var id = vacant(state) && reserved(x,y,z) ? "[keep clear]" : Site.id(state);
                    var below = pos.method_10074();
                    if (vacant(state) && !reserved(x,y,z) && !level.method_8320(below).method_26218(level, below).method_1110()) {
                        slots.computeIfAbsent("Y="+y+" X="+x, k->new StringBuilder(k+":"))
                            .append(' ').append(frame.slot(x,y,z)).append('@').append(z);
                    }
                    var index = palette.get(id);
                    if (index == null) {
                        Site.require(palette.size()<KEYS.length(), "too many block types; scan a smaller region");
                        index = palette.size();
                        palette.put(id, index);
                    }
                    layer.append(KEYS.charAt(index));
                }
            }
            layers.add(layer.toString());
        }
        return new Survey(from, to, List.copyOf(palette.keySet()), layers, MATERIALS.stream().sorted().toList(),
            slots.values().stream().map(StringBuilder::toString).toList());
    }

    @Fn("Compile and save an additive Lua design inside the authorized creative site. Reject duplicate cells, invalid "
        + "materials, NBT, and occupied cells. Returns id, counts and conflicts before construction; no blocks changed.")
    public static Pending<Status> prepare(ServerCall call, Source args) {
        var level = Site.level(call);
        var source = args.source();
        byte[] bytes = source.getBytes(StandardCharsets.UTF_8);
        Site.require(bytes.length>0 && bytes.length<=SOURCE_BYTES, "blueprint source must be 1..65536 UTF-8 bytes");
        var frame = args.region().map(region -> frame(level, region));
        var layout = frame.map(Frame::bounds).orElse(List.of());
        String id = digest((layout+"\n"+source).getBytes(StandardCharsets.UTF_8));
        var file = path(call, level, id);
        if (Files.isRegularFile(file)) return Pending.of(status(level, id, read(file)));

        var pending = Pending.<Plan>create();
        var server = level.method_8503();
        int[] bounds = frame.map(f -> f.bounds().stream().mapToInt(Integer::intValue).toArray()).orElseGet(EngineeringSite::blueprintBounds);
        var cells = new ArrayList<Cell>();
        var seen = new HashSet<class_2338>();
        LuaSandbox.HostFunction put = values -> {
            var cell = emit(values, bounds);
            if (cells.size()>=MAX_CELLS || !seen.add(cell.position()))
                throw new LuaSandbox.ScriptError("duplicate blueprint position or more than 4096 cells: "+cell.position());
            cells.add(cell);
            return null;
        };
        LuaSandbox.builder(LIMITS).function("put", put).function("at", argsAt -> {
            if (frame.isEmpty() || argsAt.size()!=2 || !(argsAt.get(0) instanceof Number idValue)
                || idValue.doubleValue()!=idValue.intValue() || !(argsAt.get(1) instanceof String state))
                throw new LuaSandbox.ScriptError("use at(integer_slot_id, block_state) with the surveyed region");
            var location = frame.get().coordinates(idValue.intValue());
            return put.call(List.of(location.get(0), location.get(1), location.get(2), state));
        }).modules(new LuaSandbox.ModuleSource() {
            public String code(String name) { return name.equals("geometry") ? Geometry.SOURCE : null; }
            public List<String> names() { return List.of("geometry"); }
        }).build().start("engineering-blueprint", DESIGN_ENV+source, List.of(), result -> server.execute(() -> {
            try {
                if (!result.finished()) pending.fail(bad("Lua blueprint "+result.ending()+": "+result.message()));
                else if (cells.isEmpty()) pending.fail(bad("blueprint returned no cells"));
                else pending.complete(new Plan(source, layout, List.copyOf(cells)));
            } catch (IllegalStateException cancelled) {
                // The original Numen program may have stopped while the bounded calculation was running.
            }
        }));
        return pending.then(plan -> {
            Site.require(Site.level(call)==level, "owner or companion changed worlds during blueprint preparation");
            // Resolve all names and occupied cells before saving the executable plan.
            var result = status(level, id, plan);
            save(file, plan);
            return result;
        });
    }

    @Fn("Re-read all saved design cells. Same state is confirmed, empty cells are pending, other states are conflicts. "
        + "Use this for independent final readback and restarting safely from the saved id.")
    public static Status verify(ServerCall call, Saved args) {
        var level = Site.level(call);
        return status(level, args.id(), read(path(call, level, args.id())));
    }

    @Fn("Read the next up-to-64 saved cells, starting at first (1-based). Skip already confirmed states. "
        + "Returns pending cells only, or a conflict. Changing the world still requires the existing Numen site apply path.")
    public static Batch batch(ServerCall call, Cursor args) {
        var level = Site.level(call);
        var cells = read(path(call, level, args.id())).cells();
        Site.require(args.first()>=1 && args.first()<=cells.size(), "start at first=1 or at the previous next cursor");
        int limit = Math.min(args.first()-1+64, cells.size());
        var remaining = new ArrayList<Site.Cell>();
        int skipped = 0;
        for (int i=args.first()-1; i<limit; i++) {
            var cell = cells.get(i);
            var current = state(level, cell);
            if (matches(current, cell)) skipped++;
            else if (vacant(current)) remaining.add(cell.forSite());
            else return new Batch(List.of(), 0, args.first(), conflict(cell, current));
        }
        return new Batch(remaining, skipped, limit+1, "");
    }

    private static Status status(class_3218 level, String id, Plan plan) {
        int confirmed = 0, empty = 0, conflicts = 0;
        var examples = new ArrayList<String>();
        for (var cell : plan.cells()) {
            var current = state(level, cell);
            if (matches(current, cell)) confirmed++;
            else if (vacant(current)) empty++;
            else {
                conflicts++;
                if (examples.size()<8) examples.add(conflict(cell, current));
            }
        }
        return new Status(id, plan.cells().size(), confirmed, empty, conflicts, examples);
    }

    private static class_2680 state(class_3218 level, Cell cell) {
        Site.check(level, cell.position());
        Site.require(!reserved(cell.x(),cell.y(),cell.z()), "blueprint would occupy a keep-clear cell "+cell.position());
        return level.method_8320(cell.position());
    }

    private static boolean vacant(class_2680 state) {
        return Site.id(state).equals("minecraft:air");
    }

    private static boolean matches(class_2680 current, Cell cell) {
        var parsed = Site.parseState(cell.state());
        return current.method_26204()==parsed.comp_622().method_26204()
            && parsed.comp_623().entrySet().stream().allMatch(p -> p.getValue().equals(current.method_11656().get(p.getKey())));
    }

    private static String conflict(Cell cell, class_2680 actual) {
        return cell.x()+","+cell.y()+","+cell.z()+" occupied by "+CreateReadings.commandState(actual);
    }

    private static Cell emit(List<Object> values, int[] bounds) {
        if ((values.size()!=4 && values.size()!=5) || !(values.get(3) instanceof String state)
            || !state.matches("[a-z0-9_:/.,=\\[\\]-]{1,219}")
            || !MATERIALS.contains(state.split("\\[", 2)[0])
            || values.size()==5 && values.get(4)!=null && !values.get(4).equals("minecraft:air"))
            throw new LuaSandbox.ScriptError("invalid additive material or expected state: "
                +(values.size()>3 && values.get(3) instanceof String badState
                    ? badState.substring(0, Math.min(100,badState.length())) : "missing block state")
                +"; allowed IDs: "+MATERIALS.stream().sorted().toList());
        int[] p = new int[3];
        for (int i=0; i<3; i++) {
            if (!(values.get(i) instanceof Number number))
                throw new LuaSandbox.ScriptError("blueprint needs three integer coordinates");
            double n = number.doubleValue();
            if (!(n>=bounds[i] && n<=bounds[i+3] && n==Math.floor(n)))
                throw new LuaSandbox.ScriptError("blueprint cell outside the site or not an integer coordinate");
            p[i] = (int)n;
        }
        if (reserved(p[0],p[1],p[2]))
            throw new LuaSandbox.ScriptError("keep-clear coordinate "+p[0]+","+p[1]+","+p[2]);
        return new Cell(p[0], p[1], p[2], state);
    }

    private static Path path(ServerCall call, class_3218 level, String id) {
        Site.require(id.matches("[a-f0-9]{32}"), "use the saved blueprint id returned by prepare");
        var owner = call.her().resolveOwnerPlayer().method_5667();
        return level.method_14183().method_44228(new class_2960("engineering", "blueprints/"+owner+"/"+id), ".json");
    }

    private static Plan read(Path file) {
        if (Files.notExists(file)) throw bad("saved blueprint does not exist in this owner's world");
        try {
            Site.require(Files.size(file)<=2_000_000, "saved blueprint is too large");
            var plan = JSON.fromJson(Files.readString(file), Plan.class);
            Site.require(plan!=null && plan.source()!=null && plan.cells()!=null && !plan.cells().isEmpty()
                && plan.cells().size()<=MAX_CELLS, "invalid saved blueprint");
            return plan;
        } catch (IOException | JsonParseException failure) {
            throw bad("could not read saved blueprint");
        }
    }

    private static void save(Path file, Plan plan) {
        if (Files.isRegularFile(file)) return;
        try {
            Files.createDirectories(file.getParent());
            try (var names = Files.list(file.getParent())) {
                Site.require(names.filter(p -> p.getFileName().toString().matches("[a-f0-9]{32}\\.json"))
                    .limit(SAVE_LIMIT).count()<SAVE_LIMIT, "blueprint save limit reached; ask the owner to archive old plans");
            }
            var temp = Files.createTempFile(file.getParent(), "blueprint-", ".tmp");
            try {
                Files.writeString(temp, JSON.toJson(plan), StandardCharsets.UTF_8);
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException failure) {
            throw bad("could not save blueprint before construction");
        }
    }

    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes), 0, 16); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static ApiError bad(String message) {
        return new ApiError(ErrorKind.BAD_ARGUMENT, message, null);
    }

    private static final class Geometry {
        static final String SOURCE = load();
        private static String load() {
            try (var stream = Blueprint.class.getResourceAsStream("/engineering/blueprint-geometry.lua")) {
                if (stream == null) throw new IOException("missing blueprint geometry");
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException failure) {
                throw new IllegalStateException(failure);
            }
        }
    }
}
