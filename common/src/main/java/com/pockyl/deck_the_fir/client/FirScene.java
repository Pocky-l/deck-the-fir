package com.pockyl.deck_the_fir.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.scene.SceneDefinition;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * The decorating scene: its look and camera come from {@code assets/deck_the_fir/fir/scene.json}, and one invisible node per
 * hook of the model is added here, so a new branch in the model needs no change to the scene.
 */
final class FirScene {
    private static final String PATH = "/assets/" + DeckTheFir.MOD_ID + "/fir/scene.json";
    /** The prefix of a hook's node id. */
    static final String NODE = "hook_";
    /** Scene pixels from the block's corner to the trunk. */
    static final float CENTRE = 8.0F;
    /** Where every hook node stands before the frame moves it onto its hook, model pixels. */
    static final org.joml.Vector3fc REST = new org.joml.Vector3f(0.0F, 24.0F, 0.0F);

    private FirScene() {
    }

    static void register() {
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
        for (int i = 0; i < FirModel.maxHooks(); i++) {
            nodes.add(hookNode(i));
        }
        SceneDefinition scene = SceneDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                .getOrThrow(false, error -> DeckTheFir.LOGGER.error("The fir's scene is broken: {}", error));
        DiegesisClient.registerScene(FirStation.ID, scene);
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
