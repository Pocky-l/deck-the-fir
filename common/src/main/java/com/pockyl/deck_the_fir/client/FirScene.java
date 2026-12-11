package com.pockyl.deck_the_fir.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.scene.SceneDefinition;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * The decorating scene: its look and camera come from {@code assets/deck_the_fir/fir/scene.json}, and one invisible node per
 * hook of the model is added here, so a new branch in the model needs no change to the scene. The file's camera is that of a
 * tree of three blocks; a smaller or a taller one has its own in {@link #SHOTS}.
 */
final class FirScene {
    private static final String PATH = "/assets/" + DeckTheFir.MOD_ID + "/fir/scene.json";
    /** The prefix of a hook's node id. */
    static final String NODE = "hook_";
    /** Scene pixels from the block's corner to the trunk. */
    static final float CENTRE = 8.0F;
    /** Where every hook node stands before the frame moves it onto its hook, model pixels. */
    static final org.joml.Vector3fc REST = new org.joml.Vector3f(0.0F, 24.0F, 0.0F);

    /**
     * Where the camera stands for a tree of one size, scene pixels.
     *
     * @param height   how high the eye is, {@code target} what it looks at, {@code away} how far from the trunk it stands
     * @param low      how far it may go down from there, {@code high} up, {@code climb} pixels a second
     * @param fov      how wide the view is, degrees: narrow for a little tree, seen from where the players' models pass before the eye
     * @param near     how far it stays at the top of the way up, of its distance at the foot: the tree is a cone
     * @param zoom     the nearest and the furthest the wheel takes it, of its own distance
     */
    private record Shot(float height, float target, float away, float low, float high, float climb, float fov, float near, float[] zoom) {
    }

    private static final Map<FirSize, Shot> SHOTS = Map.of(
            FirSize.TINY, new Shot(16.0F, 8.0F, 54.0F, -5.0F, 6.0F, 9.0F, 32.0F, 0.85F, new float[] {0.5F, 1.3F}),
            FirSize.SMALL, new Shot(21.0F, 14.5F, 60.0F, -7.0F, 11.0F, 14.0F, 44.0F, 0.72F, new float[] {0.45F, 1.2F}),
            FirSize.TALL, new Shot(38.0F, 33.0F, 88.0F, -15.0F, 24.0F, 25.0F, 55.0F, 0.56F, new float[] {0.36F, 1.1F}),
            FirSize.GRAND, new Shot(46.0F, 41.0F, 106.0F, -20.0F, 31.0F, 30.0F, 55.0F, 0.5F, new float[] {0.32F, 1.1F}));

    private FirScene() {
    }

    static void register(FirSize size) {
        JsonObject json;
        try (InputStream in = FirScene.class.getResourceAsStream(PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + PATH);
            }
            json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot read " + PATH, e);
        }
        JsonArray nodes = json.getAsJsonArray("nodes");
        for (int i = 0; i < size.maxHooks; i++) {
            nodes.add(hookNode(i));
        }
        Shot shot = SHOTS.get(size);
        if (shot != null) {
            aim(json.getAsJsonObject("camera"), shot);
        }
        SceneDefinition scene = SceneDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                .getOrThrow(false, error -> DeckTheFir.LOGGER.error("The fir's scene is broken: {}", error));
        DiegesisClient.registerScene(FirStation.id(size), scene);
    }

    private static void aim(JsonObject camera, Shot shot) {
        camera.add("position", vector(CENTRE, shot.height, CENTRE - shot.away));
        camera.add("target", vector(CENTRE, shot.target, CENTRE));
        camera.addProperty("fov", shot.fov);
        JsonObject orbit = camera.getAsJsonObject("orbit");
        orbit.add("zoom", range(shot.zoom[0], shot.zoom[1]));
        JsonObject keys = orbit.getAsJsonObject("keys");
        keys.add("rise", range(shot.low, shot.high));
        keys.addProperty("climb", shot.climb);
        keys.add("distance", range(1.0F, shot.near));
    }

    private static JsonArray range(float from, float to) {
        JsonArray array = new JsonArray();
        array.add(from);
        array.add(to);
        return array;
    }

    /**
     * A hook's node: no look, a box that takes the hook and what hangs under it, strokes (also with Shift) so a press can
     * sweep on to other hooks. It stands where the hook is at rest; {@link Decorating} moves it with the branch.
     */
    private static JsonObject hookNode(int index) {
        JsonObject node = new JsonObject();
        node.addProperty("id", NODE + index);
        node.add("pos", vector(REST.x() + CENTRE, REST.y(), REST.z() + CENTRE));
        JsonObject collider = new JsonObject();
        collider.add("from", vector(-3.5F, -10.0F, -3.5F));
        collider.add("to", vector(3.5F, 3.0F, 3.5F));
        node.add("collider", collider);
        node.addProperty("strokes", true);
        // Shift + click takes an ornament off: the press must reach the hook, not pass through to a slot behind it.
        node.addProperty("shift_strokes", true);
        node.addProperty("precise", true);
        return node;
    }

    private static JsonArray vector(float x, float y, float z) {
        JsonArray array = new JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }
}
