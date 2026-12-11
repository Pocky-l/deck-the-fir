package com.pockyl.deck_the_fir.tree;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The fir in one moment: an extra turn for every bone on top of its rest turn, and the matrices that follow from them, in
 * model pixels. One per animated tree; {@link #compute()} after changing the turns, which works out only the bones that moved
 * since. Allocates nothing once made.
 */
public final class FirPose {
    private final FirModel model;
    /** Degrees added to each bone's rest turn, by {@link FirModel.Bone#index}. */
    public final float[] turnX;
    public final float[] turnY;
    public final float[] turnZ;
    private final Matrix4f[] matrices;
    private final Matrix4f local = new Matrix4f();
    /** The turns the matrices were last worked out with (x, y, z of each bone), and which bones that moved. */
    private final float[] done;
    private final boolean[] moved;

    public FirPose(FirModel model) {
        this.model = model;
        int bones = model.bones().size();
        turnX = new float[bones];
        turnY = new float[bones];
        turnZ = new float[bones];
        done = new float[bones * 3];
        java.util.Arrays.fill(done, Float.NaN);
        moved = new boolean[bones];
        matrices = new Matrix4f[bones];
        for (int i = 0; i < bones; i++) {
            matrices[i] = new Matrix4f();
        }
        compute();
    }

    public FirModel model() {
        return model;
    }

    public void compute() {
        List<FirModel.Bone> bones = model.bones();
        for (int i = 0; i < bones.size(); i++) {
            FirModel.Bone bone = bones.get(i);
            boolean turned = turnX[i] != done[i * 3] || turnY[i] != done[i * 3 + 1] || turnZ[i] != done[i * 3 + 2];
            moved[i] = turned || bone.parent != null && moved[bone.parent.index];
            if (!moved[i]) {
                continue;
            }
            done[i * 3] = turnX[i];
            done[i * 3 + 1] = turnY[i];
            done[i * 3 + 2] = turnZ[i];
            FirModel.local(bone, turnX[i], turnY[i], turnZ[i], local);
            if (bone.parent == null) {
                matrices[i].set(local);
            } else {
                matrices[bone.parent.index].mul(local, matrices[i]);
            }
        }
    }

    /** Where the bone's quads and points go, model pixels in and out. */
    public Matrix4f matrix(FirModel.Bone bone) {
        return matrices[bone.index];
    }

    /** Where the hook is now, in model pixels. */
    public Vector3f hook(FirModel.Hook hook, Vector3f out) {
        return matrices[hook.bone().index].transformPosition(out.set(hook.position()));
    }
}
