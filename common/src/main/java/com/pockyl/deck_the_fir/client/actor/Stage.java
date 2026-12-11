package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The figures at one tree and what they get up to: who waits where, who plays which scene when there is nothing to hang, and
 * when two of them play one together. Every client runs its own.
 */
public final class Stage {
    /** What the figures ask of the world round them. Places are pixels round the tree's trunk. */
    public interface World {
        /** A little something in the air: {@code heart}, {@code note}, {@code spark}, {@code crumbs}. */
        void puff(String kind, Vector3f at);

        /** A soft sound: {@code bite}, {@code clap}. */
        void sound(String kind, Vector3f at);

        /** The branch next to {@code at} gets a nudge. */
        void nudge(Vector3f at);

        /** Whether a figure may wait at (x, z): open, on about the tree's floor. */
        boolean free(float x, float z);
    }

    /** How far (pixels) from the trunk the figures wait; further from a tree whose branches reach that far. */
    private static final float REST = 36.0F;
    /** The same at a tree one block tall: the camera sees less to its sides. */
    private static final float REST_LITTLE = 26.0F;
    /** A scene for two comes once in this many seconds, if both have nothing to do at some moment of the first {@link #OPEN}. */
    private static final double TURN = 45.0;
    private static final double OPEN = 26.0;
    /** The figures stand about for this many seconds, then sit for this many, all of them at about the same time. */
    private static final double STANDS = 130.0;
    private static final double SITS = 200.0;
    /** And no one changes how it stands or sits sooner than this (seconds), nor sits down sooner after it hung something. */
    private static final float STAY = 45.0F;
    /** How near (pixels) two figures may come without meaning to. */
    private static final float ROOM = 11.0F;
    /** Degrees round the trunk from the camera to where they wait. */
    private static final float REST_AT = 101.0F;

    final World world;
    private final List<Actor> actors = new ArrayList<>();
    /** How far the branches about a figure's body reach, and how tall the tree is, pixels. */
    public float skirt = 18.0F;
    /** The tree is only a block tall. */
    public boolean little;
    /** The tree stands on something, a table or a shelf: nobody can stand round its foot. */
    public boolean raised;
    public float height = 45.0F;
    /** The camera, pixels round the trunk. */
    public final Vector3f eye = new Vector3f(0.0F, 18.0F, -62.0F);
    /** Where the last ornament went. */
    final Vector3f lastHook = new Vector3f(0.0F, 24.0F, 0.0F);
    private final Random random;
    /** Seconds by the world's clock, the same for everyone who looks on: what two figures do together goes by it. */
    public double clock;
    private final long seed;
    /** The turn (see {@link #TURN}) that has had its scene for two, and how long the last figure has been here. */
    private long played = Long.MIN_VALUE;
    private float together;
    private boolean greeted;
    /** Which way the camera was seen from last, and for how long (seconds) it has stayed there. */
    private float eyeWas;
    private float eyeStill;
    /** Two-figure scene asked for by name (the preview), or null. */
    public String wanted;

    public Stage(World world, long seed) {
        this.world = world;
        this.seed = seed;
        this.random = new Random(seed ^ 0x2545F4914F6CDD1DL);
    }

    public Actor join(long seed) {
        Actor actor = new Actor(this, actors.size(), seed);
        actors.add(actor);
        together = 0.0F;
        greeted = false;
        return actor;
    }

    public void leave(Actor actor) {
        if (actor.script != null && actor.script.duet != null) {
            actor.script.duet.end();
        }
        actor.drop();
        actors.remove(actor);
    }

    public boolean isEmpty() {
        return actors.isEmpty();
    }

    public List<Actor> actors() {
        return actors;
    }

    public void update(float dt) {
        clock += dt;
        together += dt;
        eyeStill += dt;
        if (Math.abs(Actor.wrap(eyeAngle() - eyeWas)) > 2.0F) {
            eyeWas = eyeAngle();
            eyeStill = 0.0F;
        }
        Actor[] pair = due();
        boolean both = pair != null && pair[0].script == null && pair[1].script == null;
        if (both) {
            together(pair[0], pair[1]);
        }
        for (Actor actor : actors) {
            actor.astray = atRest(actor) ? 0.0F : actor.astray + dt;
            // Whoever is to play with another soon begins nothing of its own before it.
            boolean waits = pair != null && (actor == pair[0] || actor == pair[1]);
            if (!waits && actor.idle() && actor.script == null && (actor.restFor -= dt) <= 0.0F) {
                Scenes.next(actor);
            }
        }
        makeRoom();
        for (Actor actor : actors) {
            actor.update(dt);
        }
        apart(dt);
    }

    /** The two whose turn it is to play something together, the one who begins it first; null when it is no one's. */
    private Actor[] due() {
        long turn = turn();
        boolean hello = !greeted && together > 2.0F;
        if (wanted == null && !hello && (turn == played || clock - turn * TURN > OPEN || together < 10.0F)) {
            return null;
        }
        List<Actor> free = new ArrayList<>();
        for (Actor actor : actors) {
            if (actor.idle() && (wanted != null || actor.wowed && actor.sinceWork > 2.0F)) {
                free.add(actor);
            }
        }
        if (free.size() < 2) {
            return null;
        }
        // Everyone who looks on is to see the same scene at the same time: it goes by the world's clock and who they are.
        free.sort(java.util.Comparator.comparingLong(actor -> actor.seed));
        java.util.Collections.shuffle(free, new Random(seed * 31L + turn * 0x9E3779B97F4A7C15L));
        Actor a = free.get(0);
        Actor b = free.get(1);
        boolean swap = a.posture.ground() != b.posture.ground() ? a.posture.ground() : praised(a, b) && a.sinceWork < b.sinceWork;
        Actor[] pair = swap ? new Actor[] {b, a} : new Actor[] {a, b};
        return wanted != null || hello || !kinds(pair[0], pair[1]).isEmpty() ? pair : null;
    }

    private long turn() {
        return (long) Math.floor(clock / TURN);
    }

    /** Whether one of them has just hung something. */
    private static boolean praised(Actor a, Actor b) {
        return Math.min(a.sinceWork, b.sinceWork) < 12.0F;
    }

    /** What two can play as they are: no one gets up or sits down only for that, but to go over and sit beside the other. */
    private List<String> kinds(Actor a, Actor b) {
        boolean rest = !a.carries && !b.carries && mood() == Posture.SIT && a.sinceWork > STAY && b.sinceWork > STAY;
        if (a.posture == Posture.STAND && b.posture == Posture.STAND) {
            return rest && Math.min(a.held, b.held) > STAY ? Duets.SEATED : praised(a, b) ? Duets.PRAISE : Duets.STANDING;
        }
        return rest && a.posture != Posture.BACK && b.posture != Posture.BACK ? Duets.SEATED : List.of();
    }

    private void together(Actor a, Actor b) {
        if (wanted != null) {
            Duets.start(wanted, a, b);
            wanted = null;
            greeted = true;
            return;
        }
        if (!greeted) {
            greeted = true;
            Duets.start("hello", a, b);
            return;
        }
        played = turn();
        Duets.start(Duets.choose(kinds(a, b), seed, played), a, b);
    }

    /** {@code by} has hung something at {@code at}: those who only wait may be glad of it. */
    void hung(Actor by, Vector3f at) {
        lastHook.set(at);
        for (Actor actor : actors) {
            if (actor != by && actor.idle() && (actor.script == null || actor.script.duet == null) && actor.posture == Posture.STAND
                    && random.nextFloat() < 0.5F) {
                actor.start(Scenes.cheerFor(by));
            }
        }
    }

    /** Every branch is full: all of them are beside themselves. */
    public void celebrate() {
        for (Actor actor : actors) {
            if (actor.idle()) {
                actor.start(Scenes.celebrate());
            }
        }
    }

    /** {@code by} has put a garland on the tree, or taken it off, with a wave of the hands. */
    public void dress(Actor by, boolean on) {
        if (by.idle() && (by.script == null || by.script.duet == null)) {
            by.start(Scenes.dress(on));
        }
    }

    Actor other(Actor actor) {
        for (Actor o : actors) {
            if (o != actor) {
                return o;
            }
        }
        return null;
    }

    // --- Places ---------------------------------------------------------------------------------------------------------

    static float angle(float x, float z) {
        return (float) Math.toDegrees(Math.atan2(z, x));
    }

    public static float[] round(float degrees, float radius) {
        double rad = Math.toRadians(degrees);
        return new float[] {(float) Math.cos(rad) * radius, (float) Math.sin(rad) * radius};
    }

    float eyeAngle() {
        return angle(eye.x, eye.z);
    }

    private float rest() {
        return Math.max(little ? REST_LITTLE : REST, skirt + 14.0F);
    }

    /**
     * Where {@code actor} waits: beside the tree as the camera sees it, a little behind it, so that a look at the tree shows its
     * face. The nearest such place that no one else has.
     */
    float[] restSpot(Actor actor) {
        float[] best = null;
        // Past the edge of the table, if it stands on one.
        for (float out = 0.0F; best == null && out <= (raised ? 24.0F : 0.0F); out += 6.0F) {
            for (float side : new float[] {1.0F, -1.0F}) {
                for (float more : new float[] {0.0F, 15.0F, -15.0F, 30.0F, -30.0F}) {
                    float[] spot = round(eyeAngle() + side * (REST_AT + more), rest() + out);
                    if (world.free(spot[0], spot[1]) && !taken(actor, spot, 17.0F)
                            && (best == null || cost(actor, spot, more) < cost(actor, best, 0.0F))) {
                        best = spot;
                    }
                }
            }
        }
        return best != null ? best : new float[] {actor.x, actor.z};
    }

    private static float cost(Actor actor, float[] spot, float more) {
        return actor.distance(spot[0], spot[1]) + Math.abs(more) * 0.3F;
    }

    /** Whether another is at {@code spot}, or on its way there. */
    private boolean taken(Actor actor, float[] spot, float room) {
        for (Actor o : actors) {
            if (o != actor && (o.distance(spot[0], spot[1]) < room || Math.hypot(o.goalX - spot[0], o.goalZ - spot[1]) < room)) {
                return true;
            }
        }
        return false;
    }

    /** Where two meet who are to do something together: on the side {@code actor} is on. */
    float[] meeting(Actor actor, float radius) {
        float off = Actor.wrap(angle(actor.x, actor.z) - eyeAngle());
        float side = off < 0.0F ? -1.0F : 1.0F;
        for (float more : new float[] {0.0F, 14.0F, -14.0F, 28.0F, 180.0F}) {
            float[] spot = round(eyeAngle() + side * (REST_AT + more), radius);
            if (world.free(spot[0], spot[1])) {
                return spot;
            }
        }
        return new float[] {actor.x, actor.z};
    }

    boolean atRest(Actor actor) {
        float off = Math.abs(Actor.wrap(angle(actor.x, actor.z) - eyeAngle()));
        float far = (float) Math.hypot(actor.x, actor.z);
        boolean ground = actor.posture.ground();
        return off > (ground ? 38.0F : 58.0F) && off < (ground ? 160.0F : 145.0F) && far > skirt + (ground ? 4.0F : 6.0F) && far < 60.0F;
    }

    /** Whether {@code actor} should go and wait elsewhere: not at every turn of the camera, only once it has stayed a while. */
    boolean astray(Actor actor) {
        boolean ground = actor.posture.ground();
        return actor.astray > (!actor.wowed ? 0.3F : ground ? 8.0F : 2.5F) && (!actor.wowed || eyeStill > (ground ? 5.0F : 2.0F));
    }

    /** How the figures pass the time now: by the world's clock, so that those at one tree do it together. */
    private Posture mood() {
        double t = (clock + (seed & 255)) % (STANDS + SITS);
        return t < STANDS ? Posture.STAND : Posture.SIT;
    }

    /** How {@code actor} is to stand, sit or lie now: as it does already, but for a change every few minutes. */
    Posture settled(Actor actor) {
        if (actor.carries && actor.posture.ground()) {
            return Posture.STAND;
        }
        if (actor.carries || actor.held < STAY) {
            return actor.posture;
        }
        switch (actor.posture) {
            case STAND:
                return mood() == Posture.SIT && actor.sinceWork > STAY ? Posture.SIT : Posture.STAND;
            case SIT:
                if (mood() == Posture.STAND) {
                    return Posture.STAND;
                }
                if (!actor.lay && actors.size() == 1 && actor.held > STAY * 1.5F) {
                    actor.lay = true;
                    return actor.random.nextFloat() < 0.5F ? Posture.BACK : Posture.SIT;
                }
                return Posture.SIT;
            default:
                return Posture.SIT;
        }
    }

    /** Another place for {@code actor} to wait, on the side it is on: nearer whoever looks or further behind the tree. */
    float[] wander(Actor actor) {
        float off = Actor.wrap(angle(actor.x, actor.z) - eyeAngle());
        float side = off < 0.0F ? -1.0F : 1.0F;
        float to = Math.abs(off) > 106.0F ? 86.0F + actor.random.nextFloat() * 10.0F : 118.0F + actor.random.nextFloat() * 18.0F;
        float[] spot = round(eyeAngle() + side * to, Math.max(little ? REST_LITTLE : REST, skirt + 12.0F));
        return world.free(spot[0], spot[1]) && !taken(actor, spot, 14.0F) ? spot : new float[] {actor.x, actor.z};
    }

    /** Where {@code actor} faces as it waits: between the tree and whoever looks. */
    void faceRest(Actor actor) {
        float length = Math.max(1.0F, (float) Math.hypot(eye.x, eye.z));
        actor.turnTo(eye.x / length * 34.0F, eye.z / length * 34.0F);
    }

    /** Along the picture, to the right, for who looks at the tree. */
    float[] across() {
        float length = Math.max(1.0F, (float) Math.hypot(eye.x, eye.z));
        return new float[] {eye.z / length, -eye.x / length};
    }

    /** A step of the way to (gx, gz) that keeps out of the branches and round the other figures. */
    float[] way(Actor actor, float gx, float gz) {
        float far = (float) Math.hypot(actor.x, actor.z);
        float goalFar = (float) Math.hypot(gx, gz);
        float keep = Math.min(skirt + 4.0F, Math.min(far, goalFar)) - 0.4F;
        float dx = gx - actor.x;
        float dz = gz - actor.z;
        float length = Math.max(0.01F, (float) Math.hypot(dx, dz));
        float along = Figure.clamp(-(actor.x * dx + actor.z * dz) / (length * length), 0.0F, 1.0F);
        float near = (float) Math.hypot(actor.x + dx * along, actor.z + dz * along);
        float ax = gx;
        float az = gz;
        if (near < keep) {
            float from = angle(actor.x, actor.z);
            float turn = Actor.wrap(angle(gx, gz) - from);
            float step = Math.copySign(Math.min(Math.abs(turn), 32.0F), turn);
            float radius = Math.max(keep + 1.5F, far + (goalFar - far) * Math.abs(step / (turn == 0.0F ? 1.0F : turn)));
            float[] on = round(from + step, radius);
            ax = on[0];
            az = on[1];
        }
        return past(actor, gx, gz, ax, az, keep);
    }

    /** The same way led round the other figures: to its own right of one that comes straight at it. */
    private float[] past(Actor actor, float gx, float gz, float ax, float az, float keep) {
        Actor partner = actor.script != null && actor.script.duet != null ? actor.script.duet.other(actor) : null;
        float tx = ax - actor.x;
        float tz = az - actor.z;
        float tl = Math.max(0.01F, (float) Math.hypot(tx, tz));
        tx /= tl;
        tz /= tl;
        float goal = actor.distance(gx, gz);
        Actor passed = null;
        actor.ease = 1.0F;
        for (Actor o : actors) {
            if (o == actor || o == partner) {
                continue;
            }
            float[] body = middle(o);
            float ox = body[0] - actor.x;
            float oz = body[1] - actor.z;
            float before = ox * tx + oz * tz;
            float aside = oz * tx - ox * tz;
            // As much room as there is, where it goes right up to the other.
            float need = Math.min(o.posture.ground() ? 14.0F : 12.0F, Math.max(6.0F, (float) Math.hypot(gx - body[0], gz - body[1]) - 1.0F));
            if (before < -2.0F || before > Math.min(32.0F, goal + 5.0F) || Math.abs(aside) > need) {
                continue;
            }
            if (actor.passing != o) {
                actor.passSide = aside < -0.5F ? 1.0F : -1.0F;
            }
            passed = o;
            if (o.walking() && before > 0.0F && before < 17.0F && Math.abs(aside) < 9.0F) {
                // Lets them by.
                actor.ease = 0.35F;
            }
            float cx = body[0] - tz * actor.passSide * need;
            float cz = body[1] + tx * actor.passSide * need;
            if (Math.hypot(cx, cz) < keep) {
                // The tree is on that side.
                actor.passSide = -actor.passSide;
                cx = body[0] - tz * actor.passSide * need;
                cz = body[1] + tx * actor.passSide * need;
            }
            ax = cx + tx * 8.0F;
            az = cz + tz * 8.0F;
        }
        actor.passing = passed;
        return new float[] {ax, az};
    }

    /** The middle of what {@code actor} takes up on the ground: with its legs, when it sits. */
    private static float[] middle(Actor actor) {
        return actor.posture.ground() ? actor.beside(5.0F, 0.0F) : new float[] {actor.x, actor.z};
    }

    /** Those who only stand about step out of the way of one who goes somewhere; from where one is to work, the others go. */
    private void makeRoom() {
        for (Actor actor : actors) {
            if (!actor.idle() || actor.walking() || actor.sinceAside < 2.5F || actor.script != null && actor.script.duet != null) {
                continue;
            }
            for (Actor o : actors) {
                if (o == actor || !o.walking() || o.distance(actor.x, actor.z) > 44.0F) {
                    continue;
                }
                float speed = Math.max(0.01F, (float) Math.hypot(o.vx, o.vz));
                float dx = o.vx / speed;
                float dz = o.vz / speed;
                float before = (actor.x - o.x) * dx + (actor.z - o.z) * dz;
                float aside = (actor.z - o.z) * dx - (actor.x - o.x) * dz;
                boolean onWay = actor.posture == Posture.STAND && o.working() && speed > 4.0F && before > 0.0F && before < 26.0F && Math.abs(aside) < 10.0F
                        && before < o.distance(o.goalX, o.goalZ) + 6.0F;
                boolean there = actor.distance(o.goalX, o.goalZ) < 11.0F && (o.working() || actor.posture == Posture.STAND);
                if (!onWay && !there) {
                    continue;
                }
                float ax = there ? actor.x - o.goalX : -dz * Math.copySign(1.0F, aside);
                float az = there ? actor.z - o.goalZ : dx * Math.copySign(1.0F, aside);
                stepAside(actor, o, ax, az, there ? 15.0F : 13.0F - Math.abs(aside));
                break;
            }
        }
    }

    /** {@code actor} goes {@code far} pixels that way, or else out from the tree, with its eyes on {@code o}, and is as it was again. */
    private void stepAside(Actor actor, Actor o, float dx, float dz, float far) {
        float length = Math.max(0.01F, (float) Math.hypot(dx, dz));
        float[] spot = {actor.x + dx / length * far, actor.z + dz / length * far};
        if (Math.hypot(spot[0], spot[1]) < skirt + 8.0F || taken(actor, spot, 13.0F) || !world.free(spot[0], spot[1])) {
            float out = Math.max(1.0F, (float) Math.hypot(actor.x, actor.z));
            spot = new float[] {actor.x + actor.x / out * 13.0F, actor.z + actor.z / out * 13.0F};
            if (taken(actor, spot, 13.0F) || !world.free(spot[0], spot[1])) {
                spot = restSpot(actor);
            }
        }
        float[] to = spot;
        actor.sinceAside = 0.0F;
        boolean sat = actor.posture.ground();
        Script s = new Script("aside");
        if (sat) {
            s.into(Posture.STAND);
        }
        s.go(x -> to, Gait.STEP, (x, p, t) -> x.look(o.figure.face));
        s.play(1.4F, (x, p, t) -> {
            x.look(o.figure.face);
            p.head(0.0F, 0.0F, 7.0F);
        });
        if (sat) {
            s.run(this::faceRest).pause(0.6F).into(Posture.SIT);
        }
        actor.start(s);
    }

    /** No two stand in each other: whoever has the least to do gives way. */
    private void apart(float dt) {
        for (int i = 0; i < actors.size(); i++) {
            for (int j = i + 1; j < actors.size(); j++) {
                Actor a = actors.get(i);
                Actor b = actors.get(j);
                if (a.script != null && a.script.duet != null && b.script != null && b.script.duet == a.script.duet) {
                    continue;
                }
                float dx = b.x - a.x;
                float dz = b.z - a.z;
                float gap = (float) Math.hypot(dx, dz);
                float ga = gives(a);
                float gb = gives(b);
                if (gap >= ROOM || ga + gb <= 0.0F) {
                    continue;
                }
                if (gap < 0.5F) {
                    dx = 1.0F;
                    dz = 0.0F;
                    gap = 1.0F;
                }
                float by = Math.min((ROOM - gap) * 5.0F, 22.0F) * dt / gap / (ga + gb);
                a.push(-dx * by * ga, -dz * by * ga);
                b.push(dx * by * gb, dz * by * gb);
            }
        }
    }

    private static float gives(Actor actor) {
        if (actor.posture.ground()) {
            return 0.0F;
        }
        return actor.working() && !actor.walking() ? 0.1F : actor.idle() ? 1.0F : 0.4F;
    }

    /**
     * Where {@code actor} stands to hang something at {@code hook}: an arm's length from it, out of the needles, past it on the
     * side away from the camera, so that it never stands before what it hangs. A little further off for what it throws up.
     */
    float[] standFor(Actor actor, Vector3f hook) {
        float far = (float) Math.hypot(hook.x, hook.z);
        boolean thrown = hook.y > Hanging.HIGH;
        float radius = thrown ? skirt + 11.0F : Math.min(Math.max(31.0F, skirt + 6.0F), Math.max(far + 8.5F, skirt + 3.5F));
        float at = far < 2.0F ? angle(actor.x, actor.z) : angle(hook.x, hook.z);
        float off = Actor.wrap(at - eyeAngle());
        float side = Math.signum(Math.abs(off) < 10.0F ? Actor.wrap(angle(actor.x, actor.z) - eyeAngle()) : off);
        side = side == 0.0F ? 1.0F : side;
        boolean top = far < 2.0F || thrown;
        if (top) {
            // The very top, or near it: from beside the tree, where it is seen best.
            at = eyeAngle() + side * Figure.clamp(Math.abs(off), 48.0F, 105.0F);
        }
        float[] spot = top ? round(at, radius) : beside(hook, at, side, Math.abs(off) < 80.0F ? 34.0F : 12.0F, radius, far);
        // At a tree on a table the figure is as large as the picture: never before it.
        if (!fits(actor, spot) || raised && before(spot)) {
            // A wall there, or another at work: from its other side, or straight on.
            float[][] others = {top ? round(2.0F * eyeAngle() - at, radius) : beside(hook, at, -side, 34.0F, radius, far), round(at, radius),
                    round(at + side * 46.0F, radius), round(at - side * 46.0F, radius)};
            for (float[] to : others) {
                if (fits(actor, to) && !((top || raised) && before(to))) {
                    return to;
                }
            }
            // Nor there, as round a tree on a table: as near as it can get.
            for (float out = 4.0F; out <= 24.0F; out += 4.0F) {
                for (float aside : new float[] {0.0F, 30.0F, -30.0F, 60.0F, -60.0F}) {
                    float[] to = round(at + side * aside, radius + out);
                    if (fits(actor, to) && !((top || raised) && before(to))) {
                        return to;
                    }
                }
            }
            for (float[] to : others) {
                if (fits(actor, to)) {
                    return to;
                }
            }
        }
        return spot;
    }

    /** Whether one at {@code spot} stands between the tree and whoever looks. */
    private boolean before(float[] spot) {
        return Math.abs(Actor.wrap(angle(spot[0], spot[1]) - eyeAngle())) < 40.0F;
    }

    /** Whether {@code actor} can work or stand at {@code spot}: open, and nobody at work there. */
    boolean fits(Actor actor, float[] spot) {
        for (Actor o : actors) {
            if (o != actor && o.working() && (o.distance(spot[0], spot[1]) < 11.0F || Math.hypot(o.goalX - spot[0], o.goalZ - spot[1]) < 11.0F)) {
                return false;
            }
        }
        return world.free(spot[0], spot[1]);
    }

    private static float[] beside(Vector3f hook, float at, float side, float most, float radius, float far) {
        float away = most;
        float[] spot = round(at + side * away, radius);
        while (away > 6.0F && Math.hypot(spot[0] - hook.x, spot[1] - hook.z) > Math.max(14.0F, radius - far + 2.5F)) {
            away -= 4.0F;
            spot = round(at + side * away, radius);
        }
        return spot;
    }

    /** What {@code actor} has a fond look at: the other one, when there is one, else the tree. */
    Vector3f dear(Actor actor) {
        Actor other = other(actor);
        return other != null ? other.figure.face : new Vector3f(0.0F, height * 0.6F, 0.0F);
    }

    /** Something worth a look for {@code actor}; the other figure when it is that one's face, else null. */
    Actor interest(Actor actor, Vector3f out) {
        Actor other = other(actor);
        float roll = actor.random.nextFloat();
        if (other != null && other.working() && roll < 0.7F) {
            out.set(other.figure.face).lerp(other.figure.handR, actor.random.nextFloat());
        } else if (other != null && roll < 0.42F) {
            out.set(other.figure.face);
            return other;
        } else if (roll < 0.58F) {
            out.set(0.0F, height - 2.0F, 0.0F);
        } else if (roll < 0.74F) {
            out.set(lastHook);
        } else {
            float[] on = round(angle(actor.x, actor.z) + (actor.random.nextFloat() - 0.5F) * 70.0F, skirt * 0.5F);
            out.set(on[0], (0.15F + 0.7F * actor.random.nextFloat()) * height, on[1]);
        }
        return null;
    }
}
