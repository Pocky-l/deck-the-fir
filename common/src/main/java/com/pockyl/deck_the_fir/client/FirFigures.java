package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.client.actor.Actor;
import com.pockyl.deck_the_fir.client.actor.Figure;
import com.pockyl.deck_the_fir.client.actor.Stage;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.client.ModelWork;
import com.pockyl.diegesis.api.client.puppet.ModelPuppet;
import com.pockyl.diegesis.api.client.puppet.PuppetPose;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The players' models at a tree: what the figures of a {@link Stage} do, in the game. One company of them per tree; Diegesis
 * asks each for its pose every frame ({@link ModelPuppet}) and draws the player's model so.
 *
 * <p>Places on a stage are pixels round the foot of the trunk along the world's axes.
 */
final class FirFigures {
    private static final Map<BlockPos, Company> COMPANIES = new HashMap<>();
    private static final ItemStack COOKIE = new ItemStack(Items.COOKIE);
    /** Needles under this height (pixels) are those about a figure's body. */
    private static final float SHOULDERS = 24.0F;

    /** How large a thing is in their hands, of how the game draws it there: as large as it hangs on the tree. */
    private static final float IN_HAND = 0.64F;

    private FirFigures() {
    }

    static ModelPuppet create(BlockPos pos, AbstractClientPlayer player) {
        Company company = COMPANIES.get(pos);
        if (company == null || company.level != player.level()) {
            company = new Company(pos.immutable(), player.level());
            COMPANIES.put(company.pos, company);
        }
        Member member = new Member(company, player);
        company.members.add(member);
        return member;
    }

    /** Every branch is full. */
    static void celebrate(BlockPos pos) {
        Company company = COMPANIES.get(pos);
        if (company != null) {
            company.stage.celebrate();
        }
    }

    /** {@code player} has put something on the tree from the panel, or taken it off. */
    static void dressed(BlockPos pos, UUID player, boolean on) {
        Company company = COMPANIES.get(pos);
        if (company != null) {
            for (Member member : company.members) {
                if (member.id.equals(player)) {
                    company.stage.dress(member.actor, on);
                }
            }
        }
    }

    /** The figures at one tree. */
    private static final class Company implements Stage.World {
        final BlockPos pos;
        final Level level;
        final Stage stage;
        final List<Member> members = new ArrayList<>();
        private final RandomSource random = RandomSource.create();
        /** Counts the frames played. */
        private int turn;
        /** The last ornament any of them had in hand: what flies when one is thrown up. */
        private ItemStack ornament = ItemStack.EMPTY;
        private boolean looked;
        /** Blocks the floor they stand on lies over the foot of the tree: under it for a tree on a table or a shelf. */
        private double floor;
        private boolean floored;

        Company(BlockPos pos, Level level) {
            this.pos = pos;
            this.level = level;
            this.stage = new Stage(this, pos.asLong());
        }

        /** One frame for all of them, when the first is asked for its pose. */
        void play(Member first, ModelPuppet.Moment moment) {
            if (first.turn != turn) {
                first.turn = turn;
                return;
            }
            turn++;
            first.turn = turn;
            if (level.getBlockEntity(pos) instanceof FirTreeBlockEntity tree) {
                measure(TreeMotion.of(tree));
            }
            look(moment);
            float left = Math.min(moment.seconds(), 0.1F);
            stage.clock = (level.getGameTime() + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)) / 20.0 - left;
            while (left > 0.0F) {
                float step = Math.min(left, 0.025F);
                stage.update(step);
                left -= step;
            }
        }

        /**
         * Finds the floor, when the first of them comes: that round the foot of the tree, as it was planted; or, where nobody can
         * stand there (it is on a table, a shelf, a fence), the one that player stands on.
         */
        private void findFloor(AbstractClientPlayer first) {
            if (floored) {
                return;
            }
            floored = true;
            int room = 0;
            for (int i = 0; i < 8; i++) {
                float[] spot = Stage.round(i * 45.0F, 36.0F);
                room += free(spot[0], spot[1]) ? 1 : 0;
            }
            double feet = first.getY() - pos.getY();
            if (room < 2 && Math.abs(feet) <= 4.0) {
                floor = feet;
            }
        }

        /** How far out the needles about a figure's body reach, and how tall the tree is. */
        private void measure(TreeMotion motion) {
            float widest = floor < 0.0 ? 14.0F : 12.0F;
            float tallest = 8.0F;
            float up = (float) -floor * 16.0F;
            for (FirModel.Hook hook : motion.pose.model().hooks()) {
                Vector3f at = motion.pose.hook(hook, new Vector3f());
                at.y += up;
                tallest = Math.max(tallest, at.y);
                if (at.y < SHOULDERS) {
                    widest = Math.max(widest, (float) Math.hypot(at.x, at.z));
                }
            }
            stage.skirt = widest;
            stage.height = tallest;
            stage.raised = floor != 0.0;
            stage.little = motion.pose.model().size() == FirSize.TINY;
        }

        /** Whose eyes they play to: the camera of the player who decorates here, else the picture the first of them has. */
        private void look(ModelPuppet.Moment moment) {
            boolean mine = members.stream().anyMatch(member -> member.local && !member.leaving);
            if (!mine && moment.station() == null) {
                return;
            }
            Vec3 from = mine ? Minecraft.getInstance().gameRenderer.mainCamera().position() : moment.station().toWorld(8.0F, 26.0F, -54.0F);
            Vector3f eye = toStage(from);
            if (Math.hypot(eye.x, eye.z) < 8.0) {
                return;
            }
            // As the camera flies in they are not to run after it.
            stage.eye.lerp(eye, looked ? 1.0F - (float) Math.exp(-4.0F * moment.seconds()) : 1.0F);
            looked = true;
        }

        Vector3f toStage(Vec3 world) {
            return new Vector3f((float) (world.x - pos.getX() - 0.5) * 16.0F, (float) (world.y - pos.getY() - floor) * 16.0F,
                    (float) (world.z - pos.getZ() - 0.5) * 16.0F);
        }

        Vec3 toWorld(Vector3f at) {
            return new Vec3(pos.getX() + 0.5 + at.x / 16.0, pos.getY() + floor + at.y / 16.0, pos.getZ() + 0.5 + at.z / 16.0);
        }

        ItemStack item(String prop, ItemStack own) {
            if (prop == null) {
                return ItemStack.EMPTY;
            }
            return switch (prop) {
                case "cookie" -> COOKIE;
                default -> own.isEmpty() ? ornament : own;
            };
        }

        // --- What the figures ask of the world ------------------------------------------------------------------------

        @Override
        public void puff(String kind, Vector3f at) {
            Vec3 place = toWorld(at);
            switch (kind) {
                case "heart" -> particle(ParticleTypes.HEART, place.add(0.0, 0.25, 0.0), 0.0, 0.0, 0.0, 0.6F);
                case "note" -> particle(ParticleTypes.NOTE, place.add(0.0, 0.2, 0.0), random.nextInt(25) / 24.0, 0.0, 0.0, 0.6F);
                case "spark" -> {
                    for (int i = 0; i < 4; i++) {
                        particle(ParticleTypes.END_ROD, place, spread(0.05), spread(0.05), spread(0.05), 0.5F);
                    }
                }
                case "crumbs" -> scatter(COOKIE, place, 5);
                default -> {
                }
            }
        }

        private void scatter(ItemStack of, Vec3 place, int count) {
            ItemParticleOption bits = new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(of));
            for (int i = 0; i < count; i++) {
                particle(bits, place, spread(0.08), 0.06 + spread(0.05), spread(0.08), 0.6F);
            }
        }

        private double spread(double by) {
            return (random.nextDouble() * 2.0 - 1.0) * by;
        }

        private void particle(ParticleOptions what, Vec3 at, double dx, double dy, double dz, float scale) {
            Particle particle = Minecraft.getInstance().particleEngine.createParticle(what, at.x, at.y, at.z, dx, dy, dz);
            if (particle != null) {
                particle.scale(scale);
            }
        }

        @Override
        public void sound(String kind, Vector3f at) {
            switch (kind) {
                case "bite" -> play(at, SoundEvents.GENERIC_EAT.value(), 0.25F, 1.2F);
                // 26.4: block sounds are data-driven sets, no longer constants of SoundEvents.
                case "clap" -> play(at, SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.wool.place")), 0.5F, 1.8F);
                default -> {
                }
            }
        }

        private void play(Vector3f at, SoundEvent sound, float volume, float pitch) {
            Vec3 place = toWorld(at);
            level.playLocalSound(place.x, place.y, place.z, sound, SoundSource.PLAYERS, volume, pitch + (random.nextFloat() - 0.5F) * 0.15F,
                    false);
        }

        @Override
        public void nudge(Vector3f at) {
            if (!(level.getBlockEntity(pos) instanceof FirTreeBlockEntity tree)) {
                return;
            }
            TreeMotion motion = TreeMotion.of(tree);
            Vector3f place = TreeMotion.toModel(toWorld(at), pos, TreeMotion.facing(tree), new Vector3f());
            String nearest = null;
            float best = 10.0F;
            for (FirModel.Hook hook : motion.pose.model().hooks()) {
                float far = motion.pose.hook(hook, new Vector3f()).distance(place);
                if (far < best) {
                    best = far;
                    nearest = hook.id();
                }
            }
            if (nearest != null) {
                motion.kick(nearest, 2.2F);
                motion.kickUp(nearest);
            }
        }

        @Override
        public boolean free(float x, float z) {
            Vec3 feet = toWorld(new Vector3f(x, 0.0F, z));
            AABB body = new AABB(feet.x - 0.28, feet.y + 0.3, feet.z - 0.28, feet.x + 0.28, feet.y + 1.8, feet.z + 0.28);
            AABB under = new AABB(feet.x - 0.15, feet.y - 0.2, feet.z - 0.15, feet.x + 0.15, feet.y + 0.2, feet.z + 0.15);
            return level.noCollision(body) && !level.noCollision(under);
        }
    }

    /** One player's figure. */
    private static final class Member implements ModelPuppet {
        private final Company company;
        private final AbstractClientPlayer player;
        final UUID id;
        final boolean local;
        private Actor actor;
        private final Map<ModelWork, Actor.Job> works = new HashMap<>();
        private final Map<Actor.Job, ItemStack> stacks = new HashMap<>();
        boolean leaving;
        int turn;

        Member(Company company, AbstractClientPlayer player) {
            this.company = company;
            this.player = player;
            this.id = player.getUUID();
            this.local = player.isLocalPlayer();
            company.findFloor(player);
            this.actor = company.stage.join(id.getLeastSignificantBits() ^ company.pos.asLong());
            this.turn = company.turn;
            Vector3f at = company.toStage(player.position());
            actor.place(at.x, at.z, player.yBodyRot);
        }

        @Override
        public void frame(Moment moment, PuppetPose pose) {
            ItemStack carried = local && !moment.leaving() ? player.containerMenu.getCarried() : moment.carried();
            actor.carries = !carried.isEmpty();
            actor.pointed = moment.pointed() == null || !actor.carries ? null
                    : company.toStage(moment.station().toWorld(moment.pointed().x(), moment.pointed().y(), moment.pointed().z()));
            Vector3f home = company.toStage(moment.feet());
            leaving = moment.leaving();
            if (leaving) {
                pose.gone = actor.goHome(home.x, home.z, moment.yaw());
            } else {
                actor.comeBack();
            }
            company.play(this, moment);

            Figure figure = actor.figure;
            pose.feet = company.toWorld(figure.root);
            pose.yaw = figure.yaw;
            pose.crown = company.toWorld(figure.headTop);
            part(figure, Figure.HEAD, pose.head);
            part(figure, Figure.BODY, pose.body);
            part(figure, Figure.RIGHT_ARM, pose.rightArm);
            part(figure, Figure.LEFT_ARM, pose.leftArm);
            part(figure, Figure.RIGHT_LEG, pose.rightLeg);
            part(figure, Figure.LEFT_LEG, pose.leftLeg);
            pose.tipForward = figure.tipPitch;
            pose.tipRight = figure.tipRoll;
            pose.tipAt = figure.tipAt;
            pose.tall = figure.tall;
            pose.wide = figure.wide;
            ItemStack own = stacks.getOrDefault(actor.job(), carried);
            if (!own.isEmpty()) {
                company.ornament = own;
            }
            pose.heldSize = IN_HAND;
            pose.rightHand = company.item(actor.propR, own);
            pose.leftHand = company.item(actor.propL, own);
        }

        private static void part(Figure figure, int index, PuppetPose.Part to) {
            to.at.set(figure.at[index]);
            to.turn.set(figure.turn[index]);
            to.length = figure.length[index];
        }

        @Override
        public boolean work(ModelWork work) {
            if (leaving) {
                return false;
            }
            // Scene pixels of the tree's own station: the tree's model turned as the block is.
            Vector3f at = new Vector3f(work.point()).sub(FirScene.CENTRE, 0.0F, FirScene.CENTRE);
            Vector3f hook = company.level.getBlockEntity(company.pos) instanceof FirTreeBlockEntity tree
                    ? company.toStage(TreeMotion.toWorld(at, company.pos, TreeMotion.facing(tree))) : at;
            Actor.Job[] self = new Actor.Job[1];
            self[0] = new Actor.Job(() -> hook, hand -> {
                works.remove(work);
                stacks.remove(self[0]);
                work.done().accept(hand == null ? null : company.toWorld(hand));
            });
            works.put(work, self[0]);
            stacks.put(self[0], work.item());
            actor.give(self[0]);
            return true;
        }

        @Override
        public boolean cancelWork(ModelWork work) {
            Actor.Job job = works.remove(work);
            if (job == null || !actor.takeBack(job)) {
                return false;
            }
            stacks.remove(job);
            work.done().accept(null);
            return true;
        }

        @Override
        public void removed() {
            company.stage.leave(actor);
            company.members.remove(this);
            if (company.members.isEmpty()) {
                COMPANIES.remove(company.pos, company);
            }
        }
    }
}
