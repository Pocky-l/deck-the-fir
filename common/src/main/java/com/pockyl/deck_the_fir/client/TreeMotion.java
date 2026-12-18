package com.pockyl.deck_the_fir.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirPose;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeBlock;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.deck_the_fir.tree.OrnamentKind;
import com.pockyl.deck_the_fir.tree.Ornaments;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * How one tree moves on this client: every branch is a damped spring pulled down by what hangs on it, ornaments fly on and
 * off, and the local player's hover and drag show on it. Kept on the block entity ({@link FirTreeBlockEntity#clientState});
 * nothing of it is ever sent.
 */
public final class TreeMotion {
    /** How far a branch tip sinks under a full load, degrees. */
    private static final float FULL_BEND = 9.0F;
    /** Spring stiffness and damping of a branch, per second; slightly under critical so a branch settles with a soft bob. */
    private static final float STIFFNESS = 90.0F;
    private static final float DAMPING = 13.0F;
    /** Share of a branch's bend taken by its root; the rest bends the tip. */
    private static final float ROOT_SHARE = 0.3F;
    /** How fast a branch is knocked down as a thing lands on it, and up as one leaves, degrees a second. */
    private static final float LANDING_KICK = -55.0F;
    private static final float LEAVING_KICK = 40.0F;
    /** Share of a knock the branches beside it feel. */
    private static final float NEIGHBOUR_SHARE = 0.3F;
    /** An ornament's swing on its thread: a pendulum of about a second, dying away over a few. */
    private static final float SWING_STIFFNESS = 30.0F;
    private static final float SWING_DAMPING = 1.5F;
    private static final float SWING_LIMIT = 35.0F;
    /** How much of its branch's jolt a hanging thing takes into its swing, and how hard the wind swings it. */
    private static final float SWING_FROM_BEND = 0.08F;
    private static final float SWING_WIND = 60.0F;
    /** How far the wind sways a branch tip, degrees at a wind of 1 (rain). */
    private static final float SWAY = 1.0F;
    /** How fast (degrees a second) a chiming thing must swing to ring, and how long it is quiet after. */
    private static final float CHIME_SPEED = 45.0F;
    private static final float CHIME_REST = 0.45F;
    /** Branches further from the camera than this (blocks) are not moved: nobody sees them bob. */
    static final double NEAR = 40.0;
    private static final Branch[] NONE = new Branch[0];

    final FirPose pose;
    final Branch[] branches;
    private final Map<String, Branch> byHook = new HashMap<>();
    private long lastNanos;
    /** The most (seconds) an ornament waits for the player's model to hang it before it flies on by itself. */
    static final float WAIT_FOR_HAND = 14.0F;
    /** An ornament let go by the model's hand starts this far (pixels) under the hand's tip: in the fist, by its thread. */
    private static final float HAND_TO_THREAD = 1.0F;
    /** Seconds since this motion began, the clock of flights. */
    float time;

    /** The free or taken hook under the local player's cursor; null for none. */
    String hovered;
    /** What a click on {@link #hovered} would hang, shown see-through there; empty for nothing. */
    ItemStack preview = ItemStack.EMPTY;
    /**
     * Where the dressing box's red bauble floats for the local player working the tree by tracked hands (VR), model pixels;
     * null when they are not. Lit while a hand is at it.
     */
    Vector3f dressAt;
    boolean dressLit;
    /**
     * The preview is the thing out of a tracked hand's fist (VR), shown hanging on its hook as it will hang, solid and on its
     * thread, while the fist draws nothing: the hand would hide a see-through one.
     */
    boolean previewSolid;
    /** The hook whose ornament the local player drags, and where it is (model pixels); null when nothing is dragged. */
    String dragged;
    final Vector3f dragAt = new Vector3f();
    /** Ornaments on their way to a hook (key: the hook) or away from the tree. */
    final Map<String, Flight> flights = new HashMap<>();
    /** Hooks whose ornament the local player just took or moved, hidden until the server agrees, by when they show again. */
    final Map<String, Float> hidden = new HashMap<>();
    /** The work each waiting ornament's model was given, by hook, and whose model it is: so a take can call it off. */
    final Map<String, com.pockyl.diegesis.api.client.ModelWork> handWork = new HashMap<>();
    final Map<String, java.util.UUID> handOf = new HashMap<>();
    private int outFlights;
    private final Vector3f landing = new Vector3f();
    private final Vector3f flightEnd = new Vector3f();

    /** One branch with a hook: its three bones and the spring of its bend. */
    static final class Branch {
        final FirModel.Hook hook;
        final int yaw;
        final int root;
        final int tip;
        /** Degrees, negative down. */
        float bend;
        float speed;
        float target;
        /** The swing of what hangs here on its thread, degrees towards +x and +z of the model, and how fast it goes. */
        float swingX;
        float swingZ;
        float swingSpeedX;
        float swingSpeedZ;
        /** Which way the branch points from the trunk: a unit step in the model's x and z. */
        float outX;
        float outZ = -1.0F;
        /** Where in the wind's beat this branch is. */
        final float phase;
        /** The branches beside this one, which feel a knock on it. */
        Branch[] neighbours = NONE;
        /** What hangs here, as last seen, and what it is like: read again only when the stack changes. */
        ItemStack stack = ItemStack.EMPTY;
        float load;
        boolean chimes;
        float glow;
        float chimeRest;

        Branch(FirModel.Hook hook) {
            this.hook = hook;
            this.phase = (hook.id().hashCode() & 0xFFFF) / 65535.0F * (float) (Math.PI * 2.0);
            FirModel.Bone tipBone = hook.bone();
            FirModel.Bone rootBone = hook.root() == tipBone ? null : hook.root();
            this.tip = tipBone.index;
            this.root = rootBone == null ? -1 : rootBone.index;
            this.yaw = rootBone == null || rootBone.parent == null ? -1 : rootBone.parent.index;
        }
    }

    /**
     * An ornament in the air: towards its hook ({@code to} null, it lands there), or from {@code from} to a point that may move
     * (a player walking off with it). Model pixels.
     */
    static final class Flight {
        final ItemStack stack;
        final Vector3f from;
        final Supplier<Vector3f> to;
        final float start;
        final float seconds;
        final boolean landing;

        Flight(ItemStack stack, Vector3f from, Supplier<Vector3f> to, float start, float seconds, boolean landing) {
            this.stack = stack;
            this.from = from;
            this.to = to;
            this.start = start;
            this.seconds = seconds;
            this.landing = landing;
        }

        float progress(float now) {
            return Math.min(1.0F, (now - start) / seconds);
        }

        /** Whether it waits for the player's model to hang it ({@link #await}): it is nowhere to be seen until then. */
        boolean waits() {
            return start == Float.POSITIVE_INFINITY;
        }
    }

    TreeMotion(FirModel model) {
        pose = new FirPose(model);
        java.util.List<FirModel.Hook> hooks = model.hooks();
        branches = new Branch[hooks.size()];
        for (int i = 0; i < hooks.size(); i++) {
            branches[i] = new Branch(hooks.get(i));
            byHook.put(hooks.get(i).id(), branches[i]);
        }
        pose.compute();
        Vector3f at = new Vector3f();
        for (Branch branch : branches) {
            pose.hook(branch.hook, at);
            float length = (float) Math.sqrt(at.x * at.x + at.z * at.z);
            if (length > 0.5F) {
                branch.outX = at.x / length;
                branch.outZ = at.z / length;
            }
        }
        // Beside: in the same tier or the next, pointing within about 55 degrees.
        java.util.List<Branch> near = new java.util.ArrayList<>();
        for (Branch branch : branches) {
            if (branch.hook.isTop()) {
                continue;
            }
            near.clear();
            for (Branch other : branches) {
                if (other != branch && !other.hook.isTop() && Math.abs(other.hook.tier() - branch.hook.tier()) <= 1
                        && branch.outX * other.outX + branch.outZ * other.outZ > 0.57F) {
                    near.add(other);
                }
            }
            branch.neighbours = near.toArray(NONE);
        }
    }

    /** How tall the tree was before it last grew or was cut back, of how tall it is; 1 for a tree that did neither. */
    private float grewFrom = 1.0F;
    /** Seconds it takes to grow a size, with a little spring at the end, and to shrink one. */
    private static final float GROWS = 0.9F;
    private static final float SHRINKS = 0.3F;

    /** How large the tree is drawn now, 1 its own size: not it only while it grows or shrinks to it. */
    float grown() {
        if (grewFrom == 1.0F) {
            return 1.0F;
        }
        boolean grows = grewFrom < 1.0F;
        float t = time / (grows ? GROWS : SHRINKS);
        if (t >= 1.0F) {
            grewFrom = 1.0F;
            return 1.0F;
        }
        float left = 1.0F - t;
        float eased = grows ? 1.0F - left * left * ((GROW_OVERSHOOT + 1.0F) * left - GROW_OVERSHOOT) : 1.0F - left * left * left;
        return grewFrom + (1.0F - grewFrom) * eased;
    }

    private static final float GROW_OVERSHOOT = 1.9F;

    Branch branch(String hook) {
        return byHook.get(hook);
    }

    public static TreeMotion of(FirTreeBlockEntity tree) {
        FirModel model = tree.model();
        if (tree.clientState instanceof TreeMotion known && known.pose.model() == model) {
            return known;
        }
        TreeMotion motion = new TreeMotion(model);
        if (tree.clientState instanceof TreeMotion known && known.pose.model().seed() == model.seed()) {
            // The same tree grown or cut back: it goes from as tall as it was to as tall as it is.
            motion.grewFrom = known.pose.model().size().blocks / (float) model.size().blocks * known.grown();
        }
        motion.settle(tree.ornaments());
        tree.clientState = motion;
        return motion;
    }

    /** Puts every branch where its load holds it, without moving there. */
    void settle(Ornaments ornaments) {
        targets(ornaments);
        for (Branch branch : branches) {
            branch.bend = branch.target;
            branch.speed = 0.0F;
        }
        apply();
    }

    private void targets(Ornaments ornaments) {
        for (Branch branch : branches) {
            ItemStack stack = ornaments.get(branch.hook.id());
            Flight flight = flights.get(branch.hook.id());
            if (flight != null && flight.landing) {
                // On its way, or waiting for the model's hand: the branch carries it once it is there.
                stack = flight.progress(time) >= 1.0F ? flight.stack : ItemStack.EMPTY;
            }
            if (stack != branch.stack) {
                branch.stack = stack;
                branch.load = stack.isEmpty() ? 0.0F : OrnamentKind.weight(stack).load;
                branch.chimes = !stack.isEmpty() && OrnamentKind.chimes(stack);
                branch.glow = stack.isEmpty() ? 0.0F : OrnamentKind.glow(stack) / 15.0F;
            }
            branch.target = branch.hook.isTop() ? 0.0F : -FULL_BEND * branch.load;
        }
    }

    /**
     * Moves everything on by the time since the last frame. A tree further than {@link #NEAR} from the camera has its
     * branches put where their loads hold them, and nothing more is worked out for it.
     */
    void update(FirTreeBlockEntity tree, boolean near) {
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
        lastNanos = now;
        time += dt;
        for (Map.Entry<String, Flight> entry : new java.util.ArrayList<>(flights.entrySet())) {
            if (entry.getValue().waits() && time > entry.getValue().seconds) {
                // The model never came to hang it: it flies on by itself.
                hungByHand(entry.getKey(), null);
            }
        }
        land(tree);
        targets(tree.ornaments());
        if (!hidden.isEmpty()) {
            hidden.values().removeIf(until -> until < time);
        }
        if (!near) {
            boolean moved = false;
            for (Branch branch : branches) {
                if (branch.bend != branch.target || branch.speed != 0.0F || branch.swingX != 0.0F || branch.swingZ != 0.0F) {
                    branch.bend = branch.target;
                    branch.speed = 0.0F;
                    branch.swingX = branch.swingZ = branch.swingSpeedX = branch.swingSpeedZ = 0.0F;
                    moved = true;
                }
            }
            if (moved) {
                apply();
            }
            return;
        }
        weather.update(tree, dt);
        brush.update(tree, this, dt);
        if (dt > 0.0F) {
            step(tree, dt);
        }
        apply();
        // Now and then, at night, a lit bulb gives off a spark that drifts up and fades.
        if (sparkleReady && time >= nextSparkle) {
            sparkleReady = false;
            nextSparkle = time + 2.0F + random.nextFloat() * 1.5F;
            if (close && TreeEffects.dark(tree.getLevel())) {
                TreeEffects.sparkle(tree.getLevel(), toWorld(sparkle, tree.getBlockPos(), facing(tree)));
            }
        }
    }

    /** What the tree is dressed in, laid over this tree's limbs. */
    final DecorDraw.Shapes decor = new DecorDraw.Shapes();
    /** Needle bones drawn from the snowy copies of their sprays, by bone index (only {@link FirModel.Bone#snowable} ones). */
    final java.util.BitSet snowy = new java.util.BitSet();

    /** The air round the tree: how hard the wind blows on it (0 still, 1 rain, 2 a thunderstorm), eased. */
    final Weather weather = new Weather();
    /** Who walks through the branches. */
    private final Brush brush = new Brush();

    private void step(FirTreeBlockEntity tree, float dt) {
        float wind = weather.wind;
        float gust = wind * (0.75F + 0.25F * (float) Math.sin(time * 0.37F));
        for (Branch branch : branches) {
            if (branch.hook.isTop()) {
                continue;
            }
            float sway = gust * SWAY * ((float) Math.sin(time * 1.3F + branch.phase) + 0.4F * (float) Math.sin(time * 3.1F + branch.phase * 1.9F));
            float pull = (branch.target + sway - branch.bend) * STIFFNESS - branch.speed * DAMPING;
            branch.speed += pull * dt;
            branch.bend += branch.speed * dt;
            if (branch.stack.isEmpty()) {
                branch.swingX = branch.swingZ = branch.swingSpeedX = branch.swingSpeedZ = 0.0F;
                continue;
            }
            // The thread hangs from the tip: the tip's jolts and the wind set what hangs there swinging.
            float push = -pull * SWING_FROM_BEND;
            float windX = gust * SWING_WIND * (float) Math.sin(time * 0.9F + branch.phase);
            float windZ = gust * SWING_WIND * 0.6F * (float) Math.cos(time * 0.7F + branch.phase * 1.3F);
            branch.swingSpeedX += (-SWING_STIFFNESS * branch.swingX - SWING_DAMPING * branch.swingSpeedX + branch.outX * push + windX) * dt;
            branch.swingSpeedZ += (-SWING_STIFFNESS * branch.swingZ - SWING_DAMPING * branch.swingSpeedZ + branch.outZ * push + windZ) * dt;
            branch.swingX = Math.max(-SWING_LIMIT, Math.min(SWING_LIMIT, branch.swingX + branch.swingSpeedX * dt));
            branch.swingZ = Math.max(-SWING_LIMIT, Math.min(SWING_LIMIT, branch.swingZ + branch.swingSpeedZ * dt));
            if (branch.chimeRest > 0.0F) {
                branch.chimeRest -= dt;
            } else if (branch.chimes) {
                float swing = (float) Math.sqrt(branch.swingSpeedX * branch.swingSpeedX + branch.swingSpeedZ * branch.swingSpeedZ);
                if (swing > CHIME_SPEED) {
                    TreeSounds.chime(tree, this, branch, Math.min(1.0F, swing / (CHIME_SPEED * 4.0F)));
                    branch.chimeRest = CHIME_REST;
                }
            }
        }
    }

    /** Sets what hangs on {@code hook} swinging, degrees a second towards +x and +z. */
    void swing(String hook, float x, float z) {
        Branch branch = byHook.get(hook);
        if (branch != null) {
            branch.swingSpeedX += x;
            branch.swingSpeedZ += z;
        }
    }

    /** The whole tree shaken, by a hit: every branch bobs, everything on it swings and rings. */
    void shake(FirTreeBlockEntity tree, float strength) {
        for (Branch branch : branches) {
            kick(branch.hook.id(), (random.nextFloat() * 2.0F - 1.0F) * 60.0F * strength);
            branch.swingSpeedX += (random.nextFloat() * 2.0F - 1.0F) * 90.0F * strength;
            branch.swingSpeedZ += (random.nextFloat() * 2.0F - 1.0F) * 90.0F * strength;
        }
    }

    final java.util.Random random = new java.util.Random();

    /** Ends the flights that arrived: a landing knocks its branch down and is heard. */
    /** When the sparkle of a tree just filled goes off (after the last ornament lands); below zero for none. */
    private float celebrateAt = -1.0F;
    /** When a star landed on the top and a wave of light ran down the string lights; below zero for none. */
    float pulseAt = -1.0F;
    /** A bulb picked by the last frame for the next sparkle of the night, in model pixels, and whether one is picked. */
    final Vector3f sparkle = new Vector3f();
    boolean sparkleReady;
    private float nextSparkle;
    /** Whether the camera is close enough for the night's sparkles; set by the renderer. */
    boolean close;

    void celebrate() {
        celebrateAt = time + 0.45F;
    }

    private void land(FirTreeBlockEntity tree) {
        if (celebrateAt >= 0.0F && time >= celebrateAt) {
            celebrateAt = -1.0F;
            TreeEffects.decorated(tree, this);
            TreeSounds.decorated(tree);
        }
        Iterator<Map.Entry<String, Flight>> it = flights.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Flight> entry = it.next();
            Flight flight = entry.getValue();
            if (flight.progress(time) < 1.0F) {
                continue;
            }
            if (flight.landing) {
                FirModel.Hook hook = pose.model().hook(entry.getKey());
                if (hook != null) {
                    OrnamentKind.Weight weight = OrnamentKind.weight(flight.stack);
                    kick(hook.id(), LANDING_KICK * (0.5F + weight.load));
                    // It goes on a little the way it came, and swings back.
                    pose.hook(hook, landing);
                    float dx = landing.x - flight.from.x;
                    float dz = landing.z - flight.from.z;
                    float length = Math.max(1.0F, (float) Math.sqrt(dx * dx + dz * dz));
                    swing(hook.id(), dx / length * 40.0F, dz / length * 40.0F);
                    TreeSounds.hung(tree, this, hook, flight.stack);
                    if (hook.isTop() && OrnamentKind.isStar(flight.stack)) {
                        TreeSounds.star(tree, this, hook);
                        TreeEffects.starBurst(tree, this, hook);
                        pulseAt = time;
                    }
                    if (weight.load >= OrnamentKind.Weight.HEAVY.load) {
                        TreeEffects.needles(tree, this, hook, weight == OrnamentKind.Weight.VERY_HEAVY ? 5 : 3);
                    }
                }
            }
            it.remove();
        }
    }

    /** Pushes a branch's spring, negative down; the branches beside it feel a share. */
    void kick(String hook, float speed) {
        Branch branch = byHook.get(hook);
        if (branch != null && !branch.hook.isTop()) {
            branch.speed += speed;
            for (Branch near : branch.neighbours) {
                near.speed += speed * NEIGHBOUR_SHARE;
            }
        }
    }

    void kickUp(String hook) {
        kick(hook, LEAVING_KICK);
    }

    /** Sends {@code stack} flying onto {@code hook} from {@code from} (model pixels), unless it is already on its way. */
    void flyOn(String hook, ItemStack stack, Vector3f from) {
        Flight flight = flights.get(hook);
        if (flight != null && flight.landing) {
            return;
        }
        FirModel.Hook at = pose.model().hook(hook);
        if (at == null) {
            return;
        }
        Vector3f end = pose.hook(at, landing);
        float seconds = 0.28F + Math.min(0.22F, end.distance(from) / 300.0F);
        flights.put(hook, new Flight(stack.copyWithCount(1), new Vector3f(from), null, time, seconds, true));
    }

    /**
     * {@code stack} goes onto {@code hook} when the player's model hangs it ({@link #hungByHand}): until then it is nowhere, and its
     * branch carries nothing. {@code fallback} (model pixels) is where it flies on from if the hand never comes, after
     * {@link #WAIT_FOR_HAND} seconds at most.
     */
    void await(String hook, ItemStack stack, Vector3f fallback) {
        flights.put(hook, new Flight(stack.copyWithCount(1), new Vector3f(fallback), null, Float.POSITIVE_INFINITY, time + WAIT_FOR_HAND,
                true));
    }

    /**
     * The model's hand let go of the ornament waiting for {@code hook} at {@code hand} (model pixels; null: the model never got
     * there): it goes onto its hook from there, quickly from a hand at the hook, and lands as any other.
     */
    void hungByHand(String hook, Vector3f hand) {
        Flight waiting = flights.get(hook);
        if (waiting == null || !waiting.waits()) {
            return;
        }
        flights.remove(hook);
        FirModel.Hook at = pose.model().hook(hook);
        if (at == null) {
            return;
        }
        Vector3f from = hand != null ? hand.add(0.0F, -HAND_TO_THREAD, 0.0F) : waiting.from;
        float distance = pose.hook(at, landing).distance(from);
        // From a hand at the hook it is there at once; thrown up to a high one it takes its time.
        float seconds = hand != null && distance < 6.0F ? 0.06F + distance * 0.03F
                : 0.28F + Math.min(0.22F, distance / 300.0F) + (hand == null ? 0.0F : Math.min(0.4F, Math.max(0.0F, distance - 20.0F) / 70.0F));
        flights.put(hook, new Flight(waiting.stack, new Vector3f(from), null, time, seconds, true));
    }

    /** Whether an ornament waits for the player's model to hang it on {@code hook}. */
    boolean waitsFor(String hook) {
        Flight flight = flights.get(hook);
        return flight != null && flight.waits();
    }

    /** The ornament waiting for {@code hook} will not be hung after all (taken, or another one is there): it is forgotten. */
    void stopWaiting(String hook) {
        Flight waiting = flights.get(hook);
        if (waiting != null && waiting.waits()) {
            flights.remove(hook);
        }
    }

    /** Sends {@code stack} off the tree from {@code from} towards wherever {@code to} says (model pixels). */
    void flyOff(ItemStack stack, Vector3f from, Supplier<Vector3f> to) {
        flights.put("off_" + outFlights++, new Flight(stack.copyWithCount(1), new Vector3f(from), to, time, 0.35F, false));
    }

    /** Hides a hook's ornament for a moment: the local player took it, and the server's word is on its way. */
    void hide(String hook) {
        hidden.put(hook, time + 1.5F);
    }

    void reveal(String hook) {
        hidden.remove(hook);
    }

    /** The hook {@code flight} lands on, where it is now; null for a flight off the tree. */
    Vector3f flightAt(String key, Flight flight, Vector3f out) {
        float t = flight.progress(time);
        Vector3f end;
        if (flight.landing) {
            FirModel.Hook hook = pose.model().hook(key);
            if (hook == null) {
                return null;
            }
            end = pose.hook(hook, flightEnd);
        } else {
            end = flight.to.get();
        }
        // Fast off the hand, soft onto the hook, over a low arc.
        float eased = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        out.set(flight.from).lerp(end, eased);
        out.y += (float) Math.sin(Math.PI * t) * Math.min(10.0F, flight.from.distance(end) * 0.2F);
        return out;
    }

    private void apply() {
        float[] turnZ = pose.turnZ;
        for (Branch branch : branches) {
            if (branch.root >= 0) {
                turnZ[branch.root] = 0.0F;
            }
        }
        // A limb's root bends with everything on it: its tip fully, its twigs by how far out they sit.
        for (Branch branch : branches) {
            if (branch.hook.isTop()) {
                continue;
            }
            if (branch.root >= 0) {
                turnZ[branch.root] += branch.bend * ROOT_SHARE * branch.hook.leverage();
            }
            turnZ[branch.tip] = branch.bend * (1.0F - ROOT_SHARE);
        }
        pose.compute();
    }

    /** How hard the wind blows on one tree: looked at every two seconds, eased in between. */
    static final class Weather {
        float wind;
        private float target;
        private float wait;
        private boolean known;

        void update(FirTreeBlockEntity tree, float dt) {
            wait -= dt;
            if (wait <= 0.0F) {
                wait = 2.0F;
                target = windAt(tree);
                if (!known) {
                    wind = target;
                    known = true;
                }
            }
            wind += (target - wind) * Math.min(1.0F, dt * 0.5F);
        }

        /** A draught indoors, a breeze under the sky, more in rain or snow, most in a thunderstorm. */
        private static float windAt(FirTreeBlockEntity tree) {
            Level level = tree.getLevel();
            if (level == null) {
                return 0.0F;
            }
            if (!level.canSeeSky(tree.getBlockPos().above(tree.size().blocks))) {
                return 0.06F;
            }
            return level.isThundering() ? 2.0F : level.isRaining() ? 1.0F : 0.35F;
        }
    }

    /** Whoever walks through the branches parts them: looked for ten times a second. */
    static final class Brush {
        private static final Predicate<Entity> SOLID = entity -> !entity.isSpectator();
        private float wait;
        private float rustleRest;
        private AABB reach;
        private final Vector3f at = new Vector3f();
        private final Vector3f tip = new Vector3f();

        void update(FirTreeBlockEntity tree, TreeMotion motion, float dt) {
            rustleRest -= dt;
            wait -= dt;
            Level level = tree.getLevel();
            if (wait > 0.0F || level == null) {
                return;
            }
            wait = 0.1F;
            BlockPos base = tree.getBlockPos();
            if (reach == null) {
                FirSize size = motion.pose.model().size();
                double out = size == FirSize.MEDIUM ? 1.4 : size.reach() / 16.0 - 0.1;
                reach = new AABB(base).inflate(out, 0.0, out).expandTowards(0.0, size.blocks - 0.8, 0.0);
            }
            List<Entity> found = level.getEntities((Entity) null, reach, SOLID);
            if (found.isEmpty()) {
                return;
            }
            Direction facing = facing(tree);
            double angle = Math.toRadians(-turn(facing));
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (Entity entity : found) {
                double dx = entity.getX() - entity.xo;
                double dz = entity.getZ() - entity.zo;
                double speed = Math.sqrt(dx * dx + dz * dz);
                if (speed < 0.02) {
                    continue;
                }
                toModel(entity.position(), base, facing, at);
                float wayX = (float) ((dx * cos + dz * sin) / speed);
                float wayZ = (float) ((-dx * sin + dz * cos) / speed);
                float radius = entity.getBbWidth() * 8.0F + 5.0F;
                float bottom = at.y - 2.0F;
                float top = at.y + entity.getBbHeight() * 16.0F + 3.0F;
                float strength = (float) Math.min(1.0, speed * 6.0);
                float touched = 0.0F;
                for (Branch branch : motion.branches) {
                    if (branch.hook.isTop()) {
                        continue;
                    }
                    motion.pose.hook(branch.hook, tip);
                    if (tip.y < bottom || tip.y > top) {
                        continue;
                    }
                    float off = (float) Math.sqrt((tip.x - at.x) * (tip.x - at.x) + (tip.z - at.z) * (tip.z - at.z));
                    if (off > radius) {
                        continue;
                    }
                    // Pushed up and aside where it is met, more the nearer and the faster.
                    float push = strength * (1.0F - off / radius);
                    branch.speed += 35.0F * push;
                    branch.swingSpeedX += wayX * 90.0F * push;
                    branch.swingSpeedZ += wayZ * 90.0F * push;
                    touched = Math.max(touched, push);
                }
                if (touched > 0.15F && rustleRest <= 0.0F) {
                    rustleRest = 0.3F;
                    TreeSounds.brushed(tree, entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ(), touched);
                    TreeEffects.needles(level, entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ(), 1 + (int) (touched * 2.0F), 0.4);
                }
            }
        }
    }

    // --- Model space and the world ---------------------------------------------------------------------------------

    /** The turn the renderer gives the model for a tree facing {@code facing}, degrees about the up axis. */
    static float turn(Direction facing) {
        return 180.0F - facing.toYRot();
    }

    /** A point of the world in the model's pixels for the tree standing on {@code base}. */
    static Vector3f toModel(Vec3 world, BlockPos base, Direction facing, Vector3f out) {
        double x = (world.x - base.getX() - 0.5) * 16.0;
        double y = (world.y - base.getY()) * 16.0;
        double z = (world.z - base.getZ() - 0.5) * 16.0;
        double angle = Math.toRadians(-turn(facing));
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return out.set((float) (x * cos + z * sin), (float) y, (float) (-x * sin + z * cos));
    }

    /** A point of the model in the world, for the tree standing on {@code base}. */
    static Vec3 toWorld(Vector3f model, BlockPos base, Direction facing) {
        double angle = Math.toRadians(turn(facing));
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double x = model.x * cos + model.z * sin;
        double z = -model.x * sin + model.z * cos;
        return new Vec3(base.getX() + 0.5 + x / 16.0, base.getY() + model.y / 16.0, base.getZ() + 0.5 + z / 16.0);
    }

    static Direction facing(FirTreeBlockEntity tree) {
        return tree.getBlockState().hasProperty(FirTreeBlock.FACING) ? tree.getBlockState().getValue(FirTreeBlock.FACING) : Direction.NORTH;
    }
}
