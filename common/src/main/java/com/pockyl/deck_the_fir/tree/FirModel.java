package com.pockyl.deck_the_fir.tree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.DeckTheFir;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fir as Blockbench made it (a Bedrock geometry file in the mod's jar), read back into Blockbench's own space: x and z
 * centred on the trunk, y up from the floor of the stand block, 16 pixels to a block, front towards -z. Bones keep their
 * rest turn; the quads of a bone are in model space with their cube's own turn applied, so a bone's matrix is all that moves
 * them. Hooks are the model's locators named {@code hook_<id>}. Read once, the same on the client and the server.
 */
public final class FirModel {
    private static final String PATH = "/assets/" + DeckTheFir.MOD_ID + "/geo/fir_tree.geo.json";
    private static FirModel instance;

    private final List<Bone> bones;
    private final Map<String, Bone> byName;
    private final List<Hook> hooks;
    private final Map<String, Hook> hooksById;

    private FirModel(List<Bone> bones, List<Hook> hooks) {
        this.bones = Collections.unmodifiableList(bones);
        Map<String, Bone> names = new LinkedHashMap<>();
        bones.forEach(bone -> names.put(bone.name, bone));
        this.byName = Collections.unmodifiableMap(names);
        this.hooks = Collections.unmodifiableList(hooks);
        Map<String, Hook> ids = new LinkedHashMap<>();
        hooks.forEach(hook -> ids.put(hook.id, hook));
        this.hooksById = Collections.unmodifiableMap(ids);
    }

    public static synchronized FirModel get() {
        if (instance == null) {
            try (InputStream in = FirModel.class.getResourceAsStream(PATH)) {
                if (in == null) {
                    throw new IllegalStateException("Missing " + PATH);
                }
                instance = read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot read " + PATH, e);
            }
        }
        return instance;
    }

    /** Bones with every parent before its children. */
    public List<Bone> bones() {
        return bones;
    }

    public Bone bone(String name) {
        return byName.get(name);
    }

    /** Every hook in the model's order: the tiers from the bottom, then the top. */
    public List<Hook> hooks() {
        return hooks;
    }

    public Hook hook(String id) {
        return hooksById.get(id);
    }

    /** One part of the rig: turns about {@code pivot}, after its parent. */
    public static final class Bone {
        public final int index;
        public final String name;
        public final Bone parent;
        /** Pixels, model space. */
        public final Vector3f pivot;
        /** Rest turn, degrees about x, y, z (applied x first, then y, then z). */
        public final Vector3f rotation;
        public final List<Quad> quads = new ArrayList<>();

        Bone(int index, String name, Bone parent, Vector3f pivot, Vector3f rotation) {
            this.index = index;
            this.name = name;
            this.parent = parent;
            this.pivot = pivot;
            this.rotation = rotation;
        }

        /** How many bones up to the root: a branch's yaw bone is one below the trunk. */
        public int depth() {
            int depth = 0;
            for (Bone b = parent; b != null; b = b.parent) {
                depth++;
            }
            return depth;
        }
    }

    /**
     * A textured face: four corners counter-clockwise seen from the front, in model pixels; texture coordinates as shares of
     * the sheet; the normal it faces at rest.
     */
    public record Quad(float[] positions, float[] uvs, Vector3f normal) {
    }

    /** A place an ornament hangs from, at the end of a branch (or on the top). */
    public record Hook(String id, int index, Bone bone, Vector3f position, int tier) {
        public boolean isTop() {
            return tier < 0;
        }
    }

    /** The bone's turn about its pivot, as a matrix in model pixels; {@code extra} degrees are added to its rest turn. */
    public static Matrix4f local(Bone bone, float extraX, float extraY, float extraZ, Matrix4f out) {
        return out.translation(bone.pivot)
                .rotateZ((float) Math.toRadians(bone.rotation.z + extraZ))
                .rotateY((float) Math.toRadians(bone.rotation.y + extraY))
                .rotateX((float) Math.toRadians(bone.rotation.x + extraX))
                .translate(-bone.pivot.x, -bone.pivot.y, -bone.pivot.z);
    }

    // ---------------------------------------------------------------------------------------------------------------

    private static FirModel read(JsonObject root) {
        JsonObject geometry = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        JsonObject description = geometry.getAsJsonObject("description");
        float width = description.get("texture_width").getAsFloat();
        float height = description.get("texture_height").getAsFloat();
        List<Bone> bones = new ArrayList<>();
        Map<String, Bone> byName = new LinkedHashMap<>();
        List<JsonObject> pending = new ArrayList<>();
        geometry.getAsJsonArray("bones").forEach(element -> pending.add(element.getAsJsonObject()));
        List<Hook> hooks = new ArrayList<>();
        Hook top = null;
        // Parents first: the file lists them so, but a hand-edited file may not.
        while (!pending.isEmpty()) {
            boolean progressed = false;
            for (int i = 0; i < pending.size(); i++) {
                JsonObject json = pending.get(i);
                String parentName = json.has("parent") ? json.get("parent").getAsString() : null;
                if (parentName != null && !byName.containsKey(parentName)) {
                    continue;
                }
                pending.remove(i--);
                progressed = true;
                Vector3f pivot = mirrored(vector(json, "pivot"));
                Vector3f turn = turn(vector(json, "rotation"));
                Bone bone = new Bone(bones.size(), json.get("name").getAsString(), byName.get(parentName), pivot, turn);
                bones.add(bone);
                byName.put(bone.name, bone);
                if (json.has("cubes")) {
                    for (JsonElement cube : json.getAsJsonArray("cubes")) {
                        addCube(bone, cube.getAsJsonObject(), width, height);
                    }
                }
                if (json.has("locators")) {
                    for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("locators").entrySet()) {
                        if (!entry.getKey().startsWith("hook_")) {
                            continue;
                        }
                        JsonElement value = entry.getValue();
                        JsonArray at = value.isJsonArray() ? value.getAsJsonArray() : value.getAsJsonObject().getAsJsonArray("offset");
                        String id = entry.getKey().substring("hook_".length());
                        Vector3f position = mirrored(new Vector3f(at.get(0).getAsFloat(), at.get(1).getAsFloat(), at.get(2).getAsFloat()));
                        if (id.equals("top")) {
                            top = new Hook(id, -1, bone, position, -1);
                        } else {
                            hooks.add(new Hook(id, -1, bone, position, Integer.parseInt(id.substring(0, id.indexOf('_')))));
                        }
                    }
                }
            }
            if (!progressed) {
                throw new IllegalStateException("Bones with a missing parent: " + pending.size());
            }
        }
        hooks.sort((a, b) -> a.tier != b.tier ? Integer.compare(a.tier, b.tier)
                : Integer.compare(Integer.parseInt(a.id.substring(a.id.indexOf('_') + 1)), Integer.parseInt(b.id.substring(b.id.indexOf('_') + 1))));
        if (top != null) {
            hooks.add(top);
        }
        List<Hook> indexed = new ArrayList<>();
        for (Hook hook : hooks) {
            indexed.add(new Hook(hook.id, indexed.size(), hook.bone, hook.position, hook.tier));
        }
        return new FirModel(bones, indexed);
    }

    private static Vector3f vector(JsonObject json, String key) {
        if (!json.has(key)) {
            return new Vector3f();
        }
        JsonArray array = json.getAsJsonArray(key);
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }

    /** Bedrock files mirror x; this brings a point back. */
    private static Vector3f mirrored(Vector3f point) {
        return point.set(-point.x, point.y, point.z);
    }

    /** A Bedrock turn back in Blockbench's space: the mirror flips the turns about x and y. */
    private static Vector3f turn(Vector3f rotation) {
        return rotation.set(-rotation.x, -rotation.y, rotation.z);
    }

    private static void addCube(Bone bone, JsonObject cube, float width, float height) {
        Vector3f origin = vector(cube, "origin");
        Vector3f size = vector(cube, "size");
        float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0.0F;
        float x0 = -(origin.x + size.x) - inflate;
        float x1 = -origin.x + inflate;
        float y0 = origin.y - inflate;
        float y1 = origin.y + size.y + inflate;
        float z0 = origin.z - inflate;
        float z1 = origin.z + size.z + inflate;
        Matrix4f turn = new Matrix4f();
        if (cube.has("rotation")) {
            Vector3f pivot = mirrored(vector(cube, "pivot"));
            Vector3f rotation = turn(vector(cube, "rotation"));
            turn.translation(pivot)
                    .rotateZ((float) Math.toRadians(rotation.z))
                    .rotateY((float) Math.toRadians(rotation.y))
                    .rotateX((float) Math.toRadians(rotation.x))
                    .translate(-pivot.x, -pivot.y, -pivot.z);
        }
        JsonObject uv = cube.getAsJsonObject("uv");
        for (Map.Entry<String, JsonElement> face : uv.entrySet()) {
            JsonObject spec = face.getValue().getAsJsonObject();
            JsonArray at = spec.getAsJsonArray("uv");
            JsonArray span = spec.getAsJsonArray("uv_size");
            float u = at.get(0).getAsFloat();
            float v = at.get(1).getAsFloat();
            float w = span.get(0).getAsFloat();
            float h = span.get(1).getAsFloat();
            String side = face.getKey();
            // Blockbench writes the top and bottom faces turned half round for Bedrock.
            boolean flipped = side.equals("up") || side.equals("down");
            float u0 = (flipped ? u + w : u) / width;
            float v0 = (flipped ? v + h : v) / height;
            float u1 = (flipped ? u : u + w) / width;
            float v1 = (flipped ? v : v + h) / height;
            float[] c = corners(side, x0, y0, z0, x1, y1, z1);
            if (c == null) {
                continue;
            }
            Vector3f normal = switch (side) {
                case "north" -> new Vector3f(0, 0, -1);
                case "south" -> new Vector3f(0, 0, 1);
                case "east" -> new Vector3f(1, 0, 0);
                case "west" -> new Vector3f(-1, 0, 0);
                case "up" -> new Vector3f(0, 1, 0);
                default -> new Vector3f(0, -1, 0);
            };
            turn.transformDirection(normal).normalize();
            Vector3f p = new Vector3f();
            for (int i = 0; i < 4; i++) {
                turn.transformPosition(p.set(c[i * 3], c[i * 3 + 1], c[i * 3 + 2]));
                c[i * 3] = p.x;
                c[i * 3 + 1] = p.y;
                c[i * 3 + 2] = p.z;
            }
            // Corners go top-left, bottom-left, bottom-right, top-right of the face's picture.
            bone.quads.add(new Quad(c, new float[] {u0, v0, u0, v1, u1, v1, u1, v0}, normal));
        }
    }

    /** The face's corners as its picture is laid on it, counter-clockwise seen from outside; null for a face without area. */
    private static float[] corners(String side, float x0, float y0, float z0, float x1, float y1, float z1) {
        float[] c = switch (side) {
            case "north" -> new float[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0};
            case "south" -> new float[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1};
            case "east" -> new float[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0};
            case "west" -> new float[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1};
            case "up" -> new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
            case "down" -> new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1};
            default -> null;
        };
        if (c == null) {
            return null;
        }
        boolean flat = switch (side) {
            case "north", "south" -> x0 == x1 || y0 == y1;
            case "east", "west" -> z0 == z1 || y0 == y1;
            default -> x0 == x1 || z0 == z1;
        };
        return flat ? null : c;
    }
}
