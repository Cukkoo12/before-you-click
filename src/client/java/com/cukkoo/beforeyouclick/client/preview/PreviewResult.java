package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PreviewResult {
    private static final PreviewResult EMPTY = new PreviewResult(
            PreviewMode.NONE, List.of(), false, null, null, 0L
    );

    private final PreviewMode mode;
    private final List<PreviewCell> cells;
    private final boolean limited;
    private final String noteTranslationKey;
    private final ExplosionData explosionData;
    private final long revision;

    private PreviewResult(
            PreviewMode mode,
            List<PreviewCell> cells,
            boolean limited,
            String noteTranslationKey,
            ExplosionData explosionData,
            long revision
    ) {
        this.mode = mode;
        this.cells = List.copyOf(cells);
        this.limited = limited;
        this.noteTranslationKey = noteTranslationKey;
        this.explosionData = explosionData;
        this.revision = revision;
    }

    public static PreviewResult empty() {
        return EMPTY;
    }

    public PreviewMode mode() {
        return mode;
    }

    public List<PreviewCell> cells() {
        return cells;
    }

    public boolean limited() {
        return limited;
    }

    public Optional<String> noteTranslationKey() {
        return Optional.ofNullable(noteTranslationKey);
    }

    public Optional<ExplosionData> explosionData() {
        return Optional.ofNullable(explosionData);
    }

    public long revision() {
        return revision;
    }

    public int count(PreviewCategory category) {
        int count = 0;
        for (PreviewCell cell : cells) {
            if (cell.category() == category) {
                count++;
            }
        }
        return count;
    }

    public boolean isEmpty() {
        return mode == PreviewMode.NONE || (cells.isEmpty() && explosionData == null);
    }

    public static Builder builder(PreviewMode mode, int limit) {
        return new Builder(mode, limit);
    }

    public static final class Builder {
        private final PreviewMode mode;
        private final int limit;
        private final Map<BlockPos, PreviewCell> cells = new LinkedHashMap<>();
        private boolean limited;
        private String noteTranslationKey;
        private ExplosionData explosionData;
        private long revision;

        private Builder(PreviewMode mode, int limit) {
            this.mode = mode;
            this.limit = Math.max(1, limit);
        }

        public boolean add(BlockPos pos, PreviewCategory category, BlockState originalState) {
            return addCell(new PreviewCell(
                    pos.toImmutable(),
                    category,
                    originalState
            ));
        }

        public boolean addFluid(
                BlockPos pos,
                PreviewCategory category,
                BlockState originalState,
                FluidPreviewData fluidData
        ) {
            return addCell(new PreviewCell(
                    pos.toImmutable(),
                    category,
                    originalState,
                    fluidData
            ));
        }

        public boolean addExplosion(
                BlockPos pos,
                PreviewCategory category,
                BlockState originalState,
                ExplosionCellData explosionData
        ) {
            BlockPos immutable = pos.toImmutable();
            PreviewCell current = cells.get(immutable);
            if (current != null && current.explosionData() != null) {
                ExplosionCellData old = current.explosionData();
                boolean definite = old.definite() || explosionData.definite();
                ExplosionCellData merged = new ExplosionCellData(
                        Math.min(old.firstWave(), explosionData.firstWave()),
                        Math.min(4, old.hitCount() + explosionData.hitCount()),
                        definite
                );
                PreviewCategory mergedCategory = definite
                        ? PreviewCategory.EXPLOSION_DEFINITE
                        : PreviewCategory.EXPLOSION_POSSIBLE;
                cells.put(immutable, new PreviewCell(
                        immutable, mergedCategory, originalState, null, merged));
                return true;
            }
            return addCell(new PreviewCell(
                    immutable, category, originalState, null, explosionData));
        }

        private boolean addCell(PreviewCell candidate) {
            BlockPos immutable = candidate.pos();
            PreviewCell current = cells.get(immutable);
            if (current != null) {
                if (candidate.category().priority() > current.category().priority()
                        || (candidate.category() == current.category()
                        && candidate.fluidData() != null)) {
                    cells.put(immutable, candidate);
                }
                return true;
            }
            if (cells.size() >= limit) {
                limited = true;
                return false;
            }
            cells.put(immutable, candidate);
            return true;
        }

        public boolean contains(BlockPos pos) {
            return cells.containsKey(pos);
        }

        public int size() {
            return cells.size();
        }

        public void markLimited() {
            limited = true;
        }

        public void note(String translationKey) {
            noteTranslationKey = translationKey;
        }

        public void explosion(ExplosionData data) {
            explosionData = data;
        }

        public Builder revision(long revision) {
            this.revision = Math.max(0L, revision);
            return this;
        }

        public PreviewResult build() {
            return new PreviewResult(
                    mode,
                    Collections.unmodifiableList(new ArrayList<>(cells.values())),
                    limited,
                    noteTranslationKey,
                    explosionData,
                    revision
            );
        }
    }
}
