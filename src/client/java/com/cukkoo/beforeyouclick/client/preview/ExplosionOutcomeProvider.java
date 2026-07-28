package com.cukkoo.beforeyouclick.client.preview;

import com.cukkoo.beforeyouclick.client.config.BycConfig;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;

public final class ExplosionOutcomeProvider implements OutcomeProvider {
    private final ExplosionChainSession session = new ExplosionChainSession();
    private ExplosionChainSimulator.Result lastChain;
    private long completedWorldFingerprint;
    private long lastValidationTick = Long.MIN_VALUE;
    private PreviewResult cachedPreview;
    private ExplosionChainSimulator.Result cachedPreviewChain;
    private BlockPos cachedPlayerCell;
    private final SnapshotRevisionTracker revisionTracker = new SnapshotRevisionTracker();

    @Override
    public boolean supports(MinecraftClient client, HitResult hitResult, BycConfig config) {
        return config.enableExplosionPreview && identify(client, hitResult, config) != null;
    }

    @Override
    public PreviewResult preview(MinecraftClient client, HitResult hitResult, BycConfig config) {
        ExplosionSource source = identify(client, hitResult, config);
        if (source == null || client.world == null || client.player == null) return PreviewResult.empty();

        ClientWorld world = client.world;
        PreviewResult.Builder builder = PreviewResult.builder(
                PreviewMode.EXPLOSION, config.maxExplosionBlocks + 1);
        ExplosionChainSimulator.Explosive initial = new ExplosionChainSimulator.Explosive(
                source.id(), source.center(), source.radius() / 2.0f, source.type(),
                source.targetPos() == null ? Set.of(BlockPos.ofFloored(source.center()))
                        : Set.of(source.targetPos()),
                source.type() == ExplosionChainSimulator.Type.TNT_BLOCK
        );

        CacheKey cacheKey = new CacheKey(
                System.identityHashCode(world),
                source.id(),
                source.center(),
                source.targetPos() == null ? 0 : world.getBlockState(source.targetPos()).hashCode(),
                client.player.getMainHandStack().getItem(),
                client.player.getMainHandStack().getComponents(),
                client.player.getOffHandStack().getItem(),
                client.player.getOffHandStack().getComponents()
        );
        if (lastChain != null && lastChain.complete() && session.matches(cacheKey)
                && world.getTime() - lastValidationTick >= 10) {
            long currentFingerprint = worldFingerprint(
                    world, lastChain, source.center(), config.maxExplosionWaves);
            lastValidationTick = world.getTime();
            if (currentFingerprint != completedWorldFingerprint) {
                clearCache();
            }
        }

        ExplosionChainSimulator.Result chain = session.update(
                cacheKey,
                () -> ExplosionChainSimulator.start(
                        initial, config.maxExplosionEvents, config.maxExplosionWaves),
                () -> chainEnvironment(world, source.center(), config),
                config.maxExplosionEventsPerRefresh
        );
        long snapshotRevision = revisionTracker.update(chain);
        if (chain.complete() && (lastChain == null || !lastChain.complete())) {
            completedWorldFingerprint = worldFingerprint(
                    world, chain, source.center(), config.maxExplosionWaves);
            lastValidationTick = world.getTime();
        }
        lastChain = chain;
        builder.revision(snapshotRevision);

        BlockPos playerCell = BlockPos.ofFloored(client.player.getPos());
        if (cachedPreview != null && cachedPreviewChain == chain
                && Objects.equals(cachedPlayerCell, playerCell)) {
            return cachedPreview;
        }

        if (config.showExplosionAffectedBlocks) {
            List<Map.Entry<BlockPos, ExplosionChainSimulator.CellImpact>> impacts =
                    new ArrayList<>(chain.impacts().entrySet());
            impacts.sort(Comparator
                    .comparingInt((Map.Entry<BlockPos, ExplosionChainSimulator.CellImpact> e) ->
                            e.getValue().firstWave())
                    .thenComparingDouble(e -> Vec3d.ofCenter(e.getKey()).squaredDistanceTo(source.center())));
            for (var entry : impacts) {
                var impact = entry.getValue();
                PreviewCategory category = impact.definite()
                        ? PreviewCategory.EXPLOSION_DEFINITE
                        : PreviewCategory.EXPLOSION_POSSIBLE;
                if (!builder.addExplosion(entry.getKey(), category, world.getBlockState(entry.getKey()),
                        new ExplosionCellData(impact.firstWave(), impact.hitCount(), impact.definite()))) {
                    builder.markLimited();
                    break;
                }
            }
        }
        if (source.targetPos() != null) {
            builder.add(source.targetPos(), PreviewCategory.TARGET, world.getBlockState(source.targetPos()));
        }
        if (chain.partial()) builder.markLimited();

        ExplosionChainSimulator.CellImpact playerImpact = chain.danger().get(playerCell);
        String riskKey = playerImpact != null && playerImpact.definite()
                ? "hud.beforeyouclick.risk.danger"
                : playerImpact != null
                ? "hud.beforeyouclick.risk.possible"
                : "hud.beforeyouclick.risk.outside";

        List<ExplosionWaveData> eventData = chain.events().stream()
                .map(event -> new ExplosionWaveData(
                        event.explosive().center(), event.explosive().power() * 2.0f,
                        event.wave(),
                        event.certainty() == ExplosionChainSimulator.Certainty.POSSIBLE,
                        event.estimatedCenter()))
                .toList();
        builder.explosion(new ExplosionData(
                source.center(), source.radius(), source.translationKey(), riskKey,
                eventData, chain.waves(), chain.partial(), chain.limitReason(),
                !chain.complete(), chain.queuedEvents(), snapshotRevision));
        if (!chain.complete()) {
            builder.note("hud.beforeyouclick.note.explosion_chain_calculating");
        } else if (chain.partial()) {
            builder.note("hud.beforeyouclick.note.explosion_chain_partial");
        } else if (chain.events().size() > 1) {
            builder.note("hud.beforeyouclick.note.explosion_chain_estimate");
        } else {
            builder.note("hud.beforeyouclick.note.explosion_estimate");
        }
        PreviewResult preview = builder.build();
        cachedPreview = preview;
        cachedPreviewChain = chain;
        cachedPlayerCell = playerCell;
        return preview;
    }

    void clearCache() {
        session.clear();
        lastChain = null;
        completedWorldFingerprint = 0L;
        lastValidationTick = Long.MIN_VALUE;
        cachedPreview = null;
        cachedPreviewChain = null;
        cachedPlayerCell = null;
        revisionTracker.clear();
    }

    private static long worldFingerprint(
            ClientWorld world,
            ExplosionChainSimulator.Result chain,
            Vec3d center,
            int maxWaves
    ) {
        long hash = 0xcbf29ce484222325L;
        for (BlockPos pos : chain.danger().keySet()) {
            long entry = pos.asLong() * 0x9e3779b97f4a7c15L
                    ^ world.getBlockState(pos).hashCode();
            hash += Long.rotateLeft(entry, (int) (pos.asLong() & 63));
        }
        for (ExplosionChainSimulator.Event event : chain.events()) {
            hash += event.explosive().id().hashCode() * 0x100000001b3L;
        }
        Box entityBounds = new Box(center, center).expand(14.0 * maxWaves);
        for (EndCrystalEntity crystal : world.getEntitiesByClass(
                EndCrystalEntity.class, entityBounds, Entity::isAlive)) {
            hash += Long.rotateLeft(
                    ((long) crystal.getId() << 32) ^ crystal.getBlockPos().asLong(), 17);
        }
        for (TntMinecartEntity minecart : world.getEntitiesByClass(
                TntMinecartEntity.class, entityBounds, Entity::isAlive)) {
            hash += Long.rotateLeft(
                    ((long) minecart.getId() << 32) ^ minecart.getBlockPos().asLong(), 29);
        }
        return hash;
    }

    private static ExplosionChainSimulator.Environment chainEnvironment(
            ClientWorld world, Vec3d origin, BycConfig config) {
        double scanRadius = 14.0 * config.maxExplosionWaves;
        Box scanBox = new Box(origin, origin).expand(scanRadius);
        List<ExplosionChainSimulator.Explosive> entityExplosives = new ArrayList<>();
        for (EndCrystalEntity crystal : world.getEntitiesByClass(
                EndCrystalEntity.class, scanBox, entity -> entity.isAlive())) {
            entityExplosives.add(entityExplosive(crystal, ExplosionChainSimulator.Type.END_CRYSTAL,
                    6.0f, false));
        }
        for (TntMinecartEntity minecart : world.getEntitiesByClass(
                TntMinecartEntity.class, scanBox, entity -> entity.isAlive())) {
            entityExplosives.add(entityExplosive(minecart, ExplosionChainSimulator.Type.TNT_MINECART,
                    4.0f, true));
        }

        return new ExplosionChainSimulator.Environment() {
            public ExplosionRayMarcher.Result trace(
                    ExplosionChainSimulator.Explosive explosive,
                    Set<BlockPos> definitelyRemoved) {
                PreviewDebugCounters.RAY_MARCHES.incrementAndGet();
                return ExplosionRayMarcher.trace(
                        explosionEnvironment(world, definitelyRemoved),
                        explosive.center(), explosive.power());
            }

            public Collection<ExplosionChainSimulator.Explosive> explosivesIn(Set<BlockPos> affected) {
                Map<String, ExplosionChainSimulator.Explosive> found = new LinkedHashMap<>();
                for (BlockPos pos : affected) {
                    if (world.getBlockState(pos).isOf(Blocks.TNT)) {
                        String id = "tnt:" + pos.asLong();
                        found.put(id, new ExplosionChainSimulator.Explosive(
                                id, new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5),
                                4.0f, ExplosionChainSimulator.Type.TNT_BLOCK,
                                Set.of(pos.toImmutable()), true));
                    }
                }
                for (ExplosionChainSimulator.Explosive entity : entityExplosives) {
                    for (BlockPos cell : entity.triggerCells()) {
                        if (affected.contains(cell)) {
                            found.put(entity.id(), entity);
                            break;
                        }
                    }
                }
                return found.values();
            }
        };
    }

    private static ExplosionChainSimulator.Explosive entityExplosive(
            Entity entity, ExplosionChainSimulator.Type type, float power, boolean moving) {
        Set<BlockPos> cells = cellsIn(entity.getBoundingBox());
        return new ExplosionChainSimulator.Explosive(
                "entity:" + entity.getId(), entity.getBoundingBox().getCenter(),
                power, type, cells, moving);
    }

    private static Set<BlockPos> cellsIn(Box box) {
        Set<BlockPos> cells = new LinkedHashSet<>();
        int minX = (int) Math.floor(box.minX), minY = (int) Math.floor(box.minY);
        int minZ = (int) Math.floor(box.minZ);
        int maxX = (int) Math.floor(box.maxX - 1.0E-7);
        int maxY = (int) Math.floor(box.maxY - 1.0E-7);
        int maxZ = (int) Math.floor(box.maxZ - 1.0E-7);
        for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++)
            for (int z = minZ; z <= maxZ; z++) cells.add(new BlockPos(x, y, z));
        return cells;
    }

    private static ExplosionRayMarcher.Environment explosionEnvironment(
            ClientWorld world, Set<BlockPos> removed) {
        return new ExplosionRayMarcher.Environment() {
            public boolean inBounds(BlockPos pos) { return world.isInBuildLimit(pos); }
            public float resistance(BlockPos pos) {
                if (removed.contains(pos)) return -1.0f;
                BlockState block = world.getBlockState(pos);
                var fluid = world.getFluidState(pos);
                if (block.isAir() && fluid.isEmpty()) return -1.0f;
                return block.getBlock().getBlastResistance();
            }
            public boolean isTarget(BlockPos pos) {
                return !removed.contains(pos) && !world.getBlockState(pos).isAir();
            }
        };
    }

    private static ExplosionSource identify(MinecraftClient client, HitResult hitResult, BycConfig config) {
        if (client.world == null) return null;
        if (hitResult instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof EndCrystalEntity crystal) {
            return new ExplosionSource("entity:" + crystal.getId(), crystal.getBoundingBox().getCenter(),
                    12.0f, "hud.beforeyouclick.explosion.end_crystal", null,
                    ExplosionChainSimulator.Type.END_CRYSTAL);
        }
        if (!(hitResult instanceof BlockHitResult blockHit)) return null;
        BlockPos pos = blockHit.getBlockPos().toImmutable();
        BlockState state = client.world.getBlockState(pos);
        if (state.isOf(Blocks.TNT) && (config.previewTntWithoutIgniter || holdsIgniter(client))) {
            return new ExplosionSource("tnt:" + pos.asLong(),
                    new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5),
                    8.0f, "hud.beforeyouclick.explosion.tnt", pos,
                    ExplosionChainSimulator.Type.TNT_BLOCK);
        }
        if (state.getBlock() instanceof BedBlock && !skipsDefaultBlockInteraction(client)
                && !client.world.getDimension().bedWorks()) {
            return new ExplosionSource("initial:bed:" + pos.asLong(), Vec3d.ofCenter(pos),
                    10.0f, "hud.beforeyouclick.explosion.bed", pos,
                    ExplosionChainSimulator.Type.INITIAL);
        }
        if (state.isOf(Blocks.RESPAWN_ANCHOR)
                && state.contains(RespawnAnchorBlock.CHARGES)
                && state.get(RespawnAnchorBlock.CHARGES) > 0
                && !willChargeRespawnAnchor(client, state)
                && !skipsDefaultBlockInteraction(client)
                && !client.world.getDimension().respawnAnchorWorks()) {
            return new ExplosionSource("initial:anchor:" + pos.asLong(), Vec3d.ofCenter(pos),
                    10.0f, "hud.beforeyouclick.explosion.respawn_anchor", pos,
                    ExplosionChainSimulator.Type.INITIAL);
        }
        return null;
    }

    private static boolean willChargeRespawnAnchor(MinecraftClient client, BlockState state) {
        return client.player != null
                && state.get(RespawnAnchorBlock.CHARGES) < RespawnAnchorBlock.MAX_CHARGES
                && client.player.getMainHandStack().isOf(Items.GLOWSTONE);
    }

    private static boolean skipsDefaultBlockInteraction(MinecraftClient client) {
        return client.player != null && client.player.shouldCancelInteraction()
                && (!client.player.getMainHandStack().isEmpty()
                || !client.player.getOffHandStack().isEmpty());
    }

    private static boolean holdsIgniter(MinecraftClient client) {
        return client.player != null && (isIgniter(client.player.getMainHandStack())
                || isIgniter(client.player.getOffHandStack()));
    }

    private static boolean isIgniter(ItemStack stack) {
        return stack.isOf(Items.FLINT_AND_STEEL) || stack.isOf(Items.FIRE_CHARGE);
    }

    private record ExplosionSource(
            String id, Vec3d center, float radius, String translationKey,
            BlockPos targetPos, ExplosionChainSimulator.Type type) {}

    private record CacheKey(
            int worldIdentity,
            String sourceId,
            Vec3d center,
            int targetState,
            Object mainItem,
            Object mainComponents,
            Object offItem,
            Object offComponents
    ) {}
}
