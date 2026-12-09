package com.pockyl.deck_the_fir.tree;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The fir in one moment: an extra turn for every bone on top of its rest turn, and the matrices that follow from them, in
 * model pixels. One per animated tree; {@link #compute()} after changing the turns. Allocates nothing once made.
 */
public final class FirPose {
    private final FirModel model;
    /** Degrees added to each bone's rest turn, by {@link FirModel.Bone#index}. */
    public final float[] turnX;
    public final float[] turnY;
    public final float[] turnZ;
    private final Matrix4f[] matrices;
    private final Matrix4f local = new Matrix4f();

    public FirPose(FirModel model) {
        this.model = model;
        int bones = model.bones().size();
        turnX = new float[bones];
        turnY = new float[bones];
        turnZ = new float[bones];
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
