package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * One player's figure at the tree: where it stands and walks, what it looks at, what it does now and does next. A script
 * says which pose it wants and where to be; everything that makes it alive lies here and is always on: the springs under
 * every move, the steps of the feet, the breath, the weight that shifts, the eyes that find a thing before the body turns,
 * the arms that lag behind a start and swing on after a stop.
 */
public final class Actor {
    /** An ornament to hang: where its hook is now, and what to tell when the hand is there (null: it never came). */
    public record Job(Supplier<Vector3f> hook, Consumer<Vector3f> done) {
    }

    private static final float ACCELERATION = 34.0F;
    private static final float BRAKE = 34.0F;
    /** How far (degrees) past the camera its eyes go at the least. */
    private static final float EYE_LINE = 24.0F;
    private static final float PI = (float) Math.PI;

    final Stage stage;
    /** The order of the figures at a tree, the same on every client. */
    final int order;
    final long seed;
    final Random random;
    public final Figure figure = new Figure();
    final Feet feet = new Feet();
    private final Springs springs = new Springs();
    private final Rig want = new Rig();
    private final Rig drawn = new Rig();

    float time;
    float x;
    float z;
    float vx;
    float vz;
    float yaw;
    private float turning;

    float goalX;
    float goalZ;
    private boolean walking;
    private Gait gait = Gait.WALK;
    /** What the body turns to where it stands, or a fixed way (degrees) when set. */
    private final Vector3f face = new Vector3f();
    private float faceYaw = Float.NaN;

    Posture posture = Posture.STAND;
    Script script;
    private final Deque<Job> jobs = new ArrayDeque<>();
    Job job;

    /** What a script has the eyes on this frame, else null; what they are on by themselves. */
    private Vector3f watched;
    private final Vector3f glance = new Vector3f();
    private float glanceFor;
    /** Whose face it has the eyes on by itself, and for how long; whether it has answered the look it gets from that one. */
    private Actor eyed;
    private float eyedFor;
    private boolean answered;
    /** Seconds it still looks down, shy of being looked at; the head on one side for somebody it is fond of. */
    private float shy;
    private float fond;
    private float lookYaw;
    private float lookPitch;
    private float lookYawSpeed;
    private float lookPitchSpeed;

    /** Where each hand reaches, as a script set it this frame, and as it is drawn. */
    private Vector3f handR;
    private Vector3f handL;
    private final Vector3f reachR = new Vector3f();
    private final Vector3f reachL = new Vector3f();

    /** What each hand holds, by name; null for nothing. {@link #ORNAMENT} is what the player carries. */
    public String propR;
    public String propL;
    public static final String ORNAMENT = "ornament";
    /** Whether the player has an ornament on the cursor, and what their cursor is on (world pixels); null for nothing. */
    public boolean carries;
    public Vector3f pointed;

    /** How much the arms are free to swing with the steps, eased; a script's poses take it down. */
    float armSwing = 1.0F;
    private float swinging = 1.0F;
    /** How close the springs follow: over 1 for something brisk. */
    float brisk = 1.0F;
    private float lagAhead;
    private float shiftIn;
    private float shift;
    private float shiftNow;

    /** Seconds since it last worked, till its next scene, in its posture, where it should not wait. */
    float sinceWork = 100.0F;
    float restFor;
    float held;
    float astray;
    private Posture heldPosture = Posture.STAND;
    /** Whether it has lain down since it last stood. */
    boolean lay;
    /** Seconds since it made room for another; whom it walks round now, and on which side. */
    float sinceAside = 100.0F;
    Actor passing;
    float passSide;
    /** How much of its pace it goes at: less, to let another by. */
    float ease = 1.0F;
    /** Where it was a moment ago, and for how long it has got nowhere; a goal it cannot get to, and for how long it lets it be. */
    private float wasX;
    private float wasZ;
    private float since;
    private float shutX;
    private float shutZ;
    private float shut;
    /** Whether it has had its first long look at the tree. */
    boolean wowed;
    final Deque<String> lately = new ArrayDeque<>();
    /** Set once the player is leaving: the figure plays nothing more. */
    boolean leaving;

    Actor(Stage stage, int order, long seed) {
        this.stage = stage;
        this.order = order;
        this.seed = seed;
        this.random = new Random(seed * 0x5DEECE66DL + 0x9E3779B97F4A7C15L);
        random.nextInt();
        time = random.nextFloat() * 20.0F;
    }

    /** Puts it down at once, standing. */
    public void place(float px, float pz, float facing) {
        x = goalX = px;
        z = goalZ = pz;
        vx = vz = 0.0F;
        yaw = facing;
        walking = false;
        feet.snap(x, z, yaw);
        posture.pose(want);
        springs.snap(want);
        turnTo(0.0F, 0.0F);
        solve();
    }

    // --- What scripts say -----------------------------------------------------------------------------------------------

    /** Walks to a place. */
    void goTo(float px, float pz, Gait how) {
        if (shut > 0.0F && Math.hypot(px - shutX, pz - shutZ) < 3.0F) {
            return;
        }
        if (!walking || Math.abs(goalX - px) > 0.2F || Math.abs(goalZ - pz) > 0.2F) {
            walking = walking || distance(px, pz) > 0.5F;
            goalX = px;
            goalZ = pz;
        }
        gait = how;
    }

    /** Slides to a place at once, the feet stepping along under it: for two figures that move as one. */
    void carryTo(float px, float pz) {
        vx = 0.0F;
        vz = 0.0F;
        x = goalX = px;
        z = goalZ = pz;
        walking = false;
    }

    /** Whether another is right next to it. */
    boolean besideOther() {
        Actor o = stage.other(this);
        return o != null && o.distance(x, z) < 17.0F;
    }

    /** Pushed a little, out of another. */
    void push(float dx, float dz) {
        x += dx;
        z += dz;
        if (!walking) {
            goalX += dx;
            goalZ += dz;
        }
    }

    boolean walking() {
        return walking;
    }

    boolean arrived() {
        return !walking;
    }

    void stop() {
        goalX = x + vx * 0.12F;
        goalZ = z + vz * 0.12F;
    }

    void turnTo(float px, float pz) {
        face.set(px, 0.0F, pz);
        faceYaw = Float.NaN;
    }

    void turnTo(Vector3f place) {
        turnTo(place.x, place.z);
    }

    void turnTo(Actor other) {
        turnTo(other.x, other.z);
    }

    void turnYaw(float degrees) {
        faceYaw = degrees;
    }

    void look(Vector3f place) {
        watched = place;
    }

    void reachR(Rig p, Vector3f place) {
        handR = place;
        p.put(Rig.REACH_R, 1.0F);
    }

    void reachL(Rig p, Vector3f place) {
        handL = place;
        p.put(Rig.REACH_L, 1.0F);
    }

    void kick(int channel, float amount) {
        springs.kick(channel, amount);
    }

    float distance(float px, float pz) {
        return (float) Math.hypot(px - x, pz - z);
    }

    /** The place {@code ahead} pixels before it and {@code right} to its right. */
    float[] beside(float ahead, float right) {
        float rad = yaw * PI / 180.0F;
        float sin = (float) Math.sin(rad);
        float cos = (float) Math.cos(rad);
        return new float[] {x - sin * ahead - cos * right, z + cos * ahead - sin * right};
    }

    // --- Work ------------------------------------------------------------------------------------------------------------

    public void give(Job next) {
        jobs.add(next);
    }

    /** Forgets a job not done yet; false when there is none such. */
    public boolean takeBack(Job which) {
        if (jobs.remove(which)) {
            return true;
        }
        if (job == which) {
            job = null;
            script = null;
            if (jobs.isEmpty()) {
                sinceWork = 0.0F;
            }
            return true;
        }
        return false;
    }

    public boolean working() {
        return job != null || !jobs.isEmpty() || script != null && script.work;
    }

    boolean hurried() {
        return !jobs.isEmpty();
    }

    /** Free for a scene: nothing to do for the tree. */
    boolean idle() {
        return !leaving && !working();
    }

    /** Gives up everything: its player has gone. */
    public void drop() {
        leaving = true;
        Job now = job;
        job = null;
        script = null;
        if (now != null) {
            now.done.accept(null);
        }
        while (!jobs.isEmpty()) {
            jobs.poll().done.accept(null);
        }
    }

    /** What it is hanging now; null for nothing. */
    public Job job() {
        return job;
    }

    /** Its player has left: gets up, gives up what it does and trots back to them. True once it is there. */
    public boolean goHome(float px, float pz, float facing) {
        if (!leaving) {
            if (script != null && script.duet != null) {
                script.duet.end();
            }
            drop();
            if (posture.ground()) {
                start(new Script("home").into(Posture.STAND));
            }
        }
        if (script != null) {
            return false;
        }
        float left = distance(px, pz);
        goTo(px, pz, Gait.BRISK);
        if (left < 8.0F) {
            turnYaw(facing);
        }
        return left < 2.0F;
    }

    /** Its player is back before it was gone. */
    public void comeBack() {
        leaving = false;
    }

    void start(Script next) {
        if (script != null && script.duet != null && script.duet != next.duet) {
            script.duet.end();
        }
        script = next;
        remember(next.name);
    }

    private void remember(String name) {
        lately.addLast(name);
        while (lately.size() > 5) {
            lately.removeFirst();
        }
    }

    // --- Every frame -----------------------------------------------------------------------------------------------------

    void update(float dt) {
        time += dt;
        sinceWork += dt;
        sinceAside += dt;
        held = posture == heldPosture ? held + dt : 0.0F;
        heldPosture = posture;
        lay &= posture != Posture.STAND;
        watched = null;
        handR = null;
        handL = null;
        armSwing = 1.0F;
        brisk = 1.0F;
        if (script == null || !script.work) {
            propR = carries && (script == null || script.duet == null) ? ORNAMENT : null;
            propL = null;
        }
        if (job == null && !jobs.isEmpty() && (script == null || !script.work || script.name.equals("after"))) {
            job = jobs.poll();
            start(Hanging.script(this, job));
        }
        posture.pose(want);
        if (propR != null && posture == Posture.STAND) {
            hold(want);
        }
        Script playing = script;
        if (playing != null && playing.advance(this, want, dt)) {
            Script over = playing;
            if (script == playing) {
                script = null;
            }
            // A pause to breathe and look about between one thing and the next.
            restFor = over.work ? 0.8F : 1.6F + random.nextFloat() * 2.6F;
        }
        walk(dt);
        turn(dt);
        eyes(dt);
        swinging += (armSwing - swinging) * (1.0F - (float) Math.exp(-6.0F * dt));
        springs.follow(want, dt, brisk);
        alive(dt);
        ease(reachR, handR, figure.handR, Rig.REACH_R, dt);
        ease(reachL, handL, figure.handL, Rig.REACH_L, dt);
        solve();
    }

    /** The carried thing held up before the chest. */
    private void hold(Rig p) {
        p.armR(46.0F, -5.0F);
    }

    private void ease(Vector3f drawnAt, Vector3f to, Vector3f hand, int channel, float dt) {
        if (to == null) {
            // Where the hand is anyway, so that the next reach sets off from there.
            if (springs.now.v[channel] < 0.05F) {
                drawnAt.set(hand);
            }
            return;
        }
        drawnAt.lerp(to, 1.0F - (float) Math.exp(-6.5F * dt));
    }

    private void solve() {
        figure.solve(drawn, x, z, yaw, lookYaw, lookPitch, feet.right.at, feet.left.at, reachR, reachL);
    }

    private void walk(float dt) {
        float tx = goalX - x;
        float tz = goalZ - z;
        float left = (float) Math.hypot(tx, tz);
        float wantX = 0.0F;
        float wantZ = 0.0F;
        if (walking) {
            float[] way = stage.way(this, goalX, goalZ);
            float pace = Math.min(gait.pace() * ease, (float) Math.sqrt(2.0F * BRAKE * left) + 1.5F);
            float wx = way[0] - x;
            float wz = way[1] - z;
            float length = Math.max(0.01F, (float) Math.hypot(wx, wz));
            wantX = wx / length * pace;
            wantZ = wz / length * pace;
        }
        // Somebody is where it wants to be: here will do.
        shut -= dt;
        since = walking && left > 2.0F ? since + dt : 0.0F;
        if (since == 0.0F) {
            wasX = x;
            wasZ = z;
        } else if (since > 0.9F) {
            if (distance(wasX, wasZ) < 2.5F) {
                shutX = goalX;
                shutZ = goalZ;
                shut = 3.0F;
                stop();
                walking = false;
            }
            since = 0.0F;
        }
        float dvx = wantX - vx;
        float dvz = wantZ - vz;
        float dv = (float) Math.hypot(dvx, dvz);
        float most = (walking ? ACCELERATION + gait.pace() : 80.0F) * dt;
        float share = dv <= most ? 1.0F : most / dv;
        vx += dvx * share;
        vz += dvz * share;
        x += vx * dt;
        z += vz * dt;
        if (walking && Math.hypot(goalX - x, goalZ - z) < 0.7F) {
            walking = false;
        }
        if (!walking && left < 2.0F) {
            float settle = 1.0F - (float) Math.exp(-5.0F * dt);
            x += (goalX - x) * settle;
            z += (goalZ - z) * settle;
        }
    }

    private void turn(float dt) {
        float speed = (float) Math.hypot(vx, vz);
        float target;
        float left = (float) Math.hypot(goalX - x, goalZ - z);
        if (walking && gait.turns() && speed > 3.0F && left > 5.0F) {
            target = (float) Math.toDegrees(Math.atan2(-vx, vz));
        } else if (!Float.isNaN(faceYaw)) {
            target = faceYaw;
        } else {
            target = (float) Math.toDegrees(Math.atan2(-(face.x - x), face.z - z));
        }
        float off = wrap(target - yaw);
        float w = 4.6F;
        turning = (turning + dt * w * w * off) / (1.0F + 2.0F * 0.9F * w * dt + w * w * dt * dt);
        turning = Figure.clamp(turning, -170.0F, 170.0F);
        yaw = wrap(yaw + turning * dt);
    }

    private void eyes(float dt) {
        glanceFor -= dt;
        Vector3f at = watched;
        if (at == null && pointed != null && posture == Posture.STAND) {
            at = pointed;
        }
        if (at == null) {
            if (glanceFor <= 0.0F) {
                glanceFor = 2.6F + random.nextFloat() * 3.6F;
                gaze(stage.interest(this, glance));
            }
            looks(dt);
            at = glance;
        } else {
            eyed = null;
        }
        fond += ((watched == null && eyed != null || shy > 0.0F ? 8.0F : 0.0F) - fond) * (1.0F - (float) Math.exp(-3.0F * dt));
        float dx = at.x - figure.face.x;
        float dy = at.y - figure.face.y;
        float dz = at.z - figure.face.z;
        float flat = (float) Math.hypot(dx, dz);
        float toYaw = flat < 2.0F ? 0.0F : wrap((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
        if (Math.abs(toYaw) > 110.0F && watched == null) {
            // Behind its back: not worth a wrung neck.
            toYaw = 0.0F;
        }
        toYaw = Figure.clamp(toYaw, -75.0F, 75.0F);
        float toPitch = (float) Math.toDegrees(Math.atan2(-dy, Math.max(flat, 3.0F)));
        toYaw = offCamera(toYaw, toPitch);
        float w = 5.4F;
        lookYawSpeed = (lookYawSpeed + dt * w * w * (toYaw - lookYaw)) / (1.0F + 1.7F * w * dt + w * w * dt * dt);
        lookYaw += lookYawSpeed * dt;
        lookPitchSpeed = (lookPitchSpeed + dt * w * w * (Figure.clamp(toPitch, -55.0F, 26.0F) - lookPitch)) / (1.0F + 1.7F * w * dt + w * w * dt * dt);
        lookPitch += lookPitchSpeed * dt;
    }

    private void gaze(Actor at) {
        eyed = at;
        eyedFor = 0.0F;
        // A glance goes over a little dip, as heads do.
        springs.kick(Rig.HEAD_P, 16.0F + random.nextFloat() * 14.0F);
    }

    /** Looks met: one at whom the other looks for a while looks back, and before long one of them looks down, shy. */
    private void looks(float dt) {
        shy -= dt;
        eyedFor += dt;
        if (eyed != null) {
            glance.set(eyed.figure.face);
        }
        Actor o = stage.other(this);
        if (o == null || o.eyed != this) {
            answered = false;
            return;
        }
        if (!answered && eyed != o && o.eyedFor > 0.9F) {
            answered = true;
            if (random.nextFloat() < 0.75F) {
                glanceFor = 3.2F;
                o.glanceFor = Math.max(o.glanceFor, 3.2F);
                gaze(o);
            }
        } else if (answered && eyed == o && eyedFor > 1.9F) {
            float[] toes = beside(9.0F, 2.0F);
            glance.set(toes[0], 3.0F, toes[1]);
            eyed = null;
            shy = glanceFor = 1.7F;
            if (random.nextFloat() < 0.35F) {
                stage.world.puff("heart", figure.headTop);
            }
        }
    }

    /** A look that would go to whoever looks on goes past them, on the tree's side: this is a play, and they are not in it. */
    private float offCamera(float toYaw, float toPitch) {
        float dx = stage.eye.x - figure.face.x;
        float dz = stage.eye.z - figure.face.z;
        float eyeYaw = wrap((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
        float eyePitch = (float) Math.toDegrees(Math.atan2(figure.face.y - stage.eye.y, Math.max(1.0F, (float) Math.hypot(dx, dz))));
        float off = wrap(toYaw - eyeYaw);
        if (Math.abs(off) >= EYE_LINE || Math.abs(toPitch - eyePitch) > 30.0F) {
            return toYaw;
        }
        float tree = wrap((float) Math.toDegrees(Math.atan2(x, -z)) - yaw - eyeYaw);
        return Figure.clamp(eyeYaw + Math.copySign(EYE_LINE, tree), -75.0F, 75.0F);
    }

    /** Lays life over the sprung pose: the steps, the breath, the weight, what lags behind. */
    private void alive(float dt) {
        drawn.set(springs.now);
        float[] v = drawn.v;
        float rad = yaw * PI / 180.0F;
        float fx = -(float) Math.sin(rad);
        float fz = (float) Math.cos(rad);
        float ahead = vx * fx + vz * fz;
        float speed = (float) Math.hypot(vx, vz);
        float going = Figure.clamp(speed / 22.0F, 0.0F, 1.0F);
        feet.update(drawn, x, z, yaw, vx, vz, gait.step(), gait.lift() * (0.55F + 0.45F * going), dt);

        // The arms and shoulders go against the feet, the hips over the foot that stands.
        float rightAhead = ((feet.right.at.x - x) * fx + (feet.right.at.z - z) * fz) / Figure.SCALE - v[Rig.FOOT_RZ];
        float leftAhead = ((feet.left.at.x - x) * fx + (feet.left.at.z - z) * fz) / Figure.SCALE - v[Rig.FOOT_LZ];
        float stride = Figure.clamp((rightAhead - leftAhead) * 0.5F, -6.0F, 6.0F) * going;
        float swing = stride * 5.5F * gait.swing() * swinging;
        v[Rig.ARM_R] -= swing * (1.0F - v[Rig.REACH_R]);
        v[Rig.ARM_L] += swing * (1.0F - v[Rig.REACH_L]);
        v[Rig.BODY_Y] += stride * 1.1F;
        float up = Math.max(lifted(feet.right), lifted(feet.left));
        v[Rig.HIP_Y] += (up - 0.75F) * gait.bounce() * going;
        float over = lifted(feet.left) - lifted(feet.right);
        v[Rig.HIP_X] += over * 0.7F * Math.max(going, 0.35F);
        v[Rig.BODY_R] -= over * 1.2F * going;
        v[Rig.HEAD_P] += (up - 0.6F) * 1.2F * going;

        // Leaning into a start, back out of a stop; the arms hang behind and swing on.
        lagAhead += (ahead - lagAhead) * (1.0F - (float) Math.exp(-5.0F * dt));
        float surge = Figure.clamp(ahead - lagAhead, -22.0F, 22.0F);
        v[Rig.BODY_P] += surge * 0.32F + Figure.clamp(ahead, -20.0F, 40.0F) * 0.1F;
        v[Rig.HEAD_P] -= surge * 0.3F;
        v[Rig.ARM_R] -= surge * 0.5F * swinging;
        v[Rig.ARM_L] -= surge * 0.5F * swinging;
        v[Rig.BODY_R] += Figure.clamp(turning * ahead * 0.0022F, -9.0F, 9.0F);
        v[Rig.BODY_Y] += Figure.clamp(turning * 0.02F, -6.0F, 6.0F);
        // Breath, and the weight going from foot to foot.
        float breath = (float) Math.sin(time * 1.7F);
        v[Rig.BODY_P] -= breath * 0.9F;
        v[Rig.SHRUG_R] += breath * 0.2F;
        v[Rig.SHRUG_L] += breath * 0.2F;
        v[Rig.HEAD_P] += breath * 0.9F;
        v[Rig.ARM_R + 1] += breath * 0.9F;
        v[Rig.ARM_L + 1] += breath * 0.9F;
        v[Rig.SQUASH] += breath * 0.004F;
        shiftIn -= dt;
        if (shiftIn <= 0.0F) {
            shiftIn = 4.0F + random.nextFloat() * 4.0F;
            shift = shift > 0.0F ? -0.5F - random.nextFloat() * 0.6F : 0.5F + random.nextFloat() * 0.6F;
        }
        shiftNow += (shift - shiftNow) * (1.0F - (float) Math.exp(-1.5F * dt));
        float still = (1.0F - going) * (posture == Posture.STAND ? 1.0F : 0.4F);
        v[Rig.HIP_X] += shiftNow * 1.1F * still;
        v[Rig.BODY_R] -= shiftNow * 2.6F * still;
        v[Rig.HEAD_R] += (shiftNow * 2.4F + wander(0.13F, 1.0F) * 2.2F + fond * (order % 2 == 0 ? 1.0F : -1.0F)) * still;
        v[Rig.BODY_Y] += (wander(0.1F, 5.0F) * 2.0F + lookYaw * 0.14F * v[Rig.LOOK]) * still;
        v[Rig.ARM_R] += wander(0.16F, 9.0F) * 2.0F;
        v[Rig.ARM_L] += wander(0.15F, 13.0F) * 2.0F;
        if ((script == null || script.duet == null) && besideOther()) {
            // Next to another it leans less, so that their heads keep apart.
            v[Rig.HEAD_R] *= 0.45F;
            v[Rig.BODY_R] *= 0.45F;
        }
    }

    private static float lifted(Feet.Foot foot) {
        return foot.stands() ? 0.0F : (float) Math.sin(Math.PI * foot.share);
    }

    /** A slow wandering between -1 and 1. */
    private float wander(float beat, float seed) {
        float t = time * beat * 6.2832F + seed + order * 2.3F;
        return (float) (Math.sin(t) * 0.6 + Math.sin(t * 1.83 + seed) * 0.4);
    }

    float turning() {
        return turning;
    }

    static float wrap(float degrees) {
        float d = degrees % 360.0F;
        return d > 180.0F ? d - 360.0F : d < -180.0F ? d + 360.0F : d;
    }
}
