package me.matistan05.minecraftmanhunt.world;

import me.matistan05.minecraftmanhunt.config.Settings;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class WorldPool {
    private static final long TICKS_PER_SECOND = 20L;

    private final Settings settings;
    private final MainThread mainThread;
    private final Logger logger;
    private final WorldSets worldSets;
    private final WorldEvaluator evaluator;
    private final SeedSource seeds;
    private final BooleanSupplier matchInProgress;
    private final File file;
    private final Map<String, PoolEntry> entries = new LinkedHashMap<>();
    private @Nullable Batch batch;

    WorldPool(Settings settings, MainThread mainThread, Logger logger, WorldSets worldSets,
              WorldEvaluator evaluator, SeedSource seeds, BooleanSupplier matchInProgress, File file) {
        this.settings = settings;
        this.mainThread = mainThread;
        this.logger = logger;
        this.worldSets = worldSets;
        this.evaluator = evaluator;
        this.seeds = seeds;
        this.matchInProgress = matchInProgress;
        this.file = file;
    }

    public record Status(int ready, int preparing, int active, int used, int failed, boolean batchRunning) {
    }

    private static final class Batch {
        private int remaining;

        private Batch(int size) {
            this.remaining = size;
        }
    }

    void onStartup() {
        load();
        removeLeftovers();
        if (settings.matchWorldsEnabled() && settings.poolEnabled() && settings.preparePoolOnStartup()
                && count(PoolEntry.Status.READY) == 0) {
            mainThread.later(this::startBatch, settings.poolStartupDelaySeconds() * TICKS_PER_SECOND);
        }
    }

    public boolean isPreparing() {
        return batch != null;
    }

    public boolean startBatch() {
        if (batch != null) {
            return false;
        }
        batch = new Batch(settings.poolBatchSize());
        logger.info("Запущена подготовка матч-миров: " + batch.remaining);
        prepareNext(batch);
        return true;
    }

    private void prepareNext(Batch current) {
        if (batch != current) {
            return;
        }
        if (current.remaining == 0) {
            batch = null;
            logger.info("Подготовка матч-миров завершена, готово: " + count(PoolEntry.Status.READY));
            return;
        }
        long delay = settings.poolDelayBetweenWorldsSeconds() * TICKS_PER_SECOND;
        if (matchInProgress.getAsBoolean()) {
            mainThread.later(() -> prepareNext(current), delay);
            return;
        }
        current.remaining--;
        prepareWorld().whenCompleteAsync((ignored, failure) -> mainThread.later(() -> prepareNext(current),
                current.remaining == 0 ? 1 : delay), mainThread);
    }

    private CompletableFuture<Void> prepareWorld() {
        long now = System.currentTimeMillis();
        String id = now + "_" + UUID.randomUUID().toString().substring(0, 8);
        PoolEntry entry = new PoolEntry(id, PoolEntry.Status.PREPARING, settings.poolWorldPrefix() + id,
                seeds.next(entries.size()), now, null);
        put(entry);

        return worldSets.load(entry.baseName(), entry.seed())
                .thenComposeAsync(world -> evaluator.evaluate(world, entry.seed()), mainThread)
                .handleAsync((evaluation, failure) -> {
                    finishPreparation(entry, evaluation, failure);
                    return null;
                }, mainThread);
    }

    private void finishPreparation(PoolEntry entry, @Nullable Evaluation evaluation, @Nullable Throwable failure) {
        if (!entries.containsKey(entry.id())) {
            worldSets.retire(entry.baseName(), true);
            return;
        }
        if (evaluation == null) {
            logger.log(Level.SEVERE, "Не удалось подготовить матч-мир " + entry.baseName(), failure);
            discard(entry);
            return;
        }
        put(entry.ready(evaluation));
        logger.info("Подготовлен матч-мир " + entry.baseName() + ", оценка " + evaluation.score()
                + " (" + evaluation.details() + ")");
        if (settings.unloadReadyWorlds()) {
            keepOnlyBestLoaded();
        }
    }

    private void keepOnlyBestLoaded() {
        PoolEntry best = findBestReady().orElse(null);
        for (PoolEntry entry : entries.values()) {
            if (entry.status() == PoolEntry.Status.READY && entry != best) {
                worldSets.unloadIfEmpty(entry.baseName());
            }
        }
        if (best != null && !worldSets.isLoaded(best.baseName())) {
            worldSets.load(best.baseName(), best.seed());
        }
    }

    CompletableFuture<Optional<MatchWorldSession>> take() {
        PoolEntry entry = findBestReady().orElse(null);
        if (entry == null || entry.evaluation() == null) {
            if (settings.preparePoolOnMatchStart()) {
                startBatch();
            }
            return CompletableFuture.completedFuture(Optional.empty());
        }
        Evaluation evaluation = entry.evaluation();
        put(entry.withStatus(PoolEntry.Status.ACTIVE));
        return worldSets.load(entry.baseName(), entry.seed()).handleAsync((world, failure) -> {
            if (failure != null) {
                logger.log(Level.SEVERE, "Не удалось загрузить матч-мир " + entry.baseName(), failure);
                discard(entry);
                return Optional.empty();
            }
            return Optional.of(new MatchWorldSession(entry.baseName(), entry.id(), evaluation));
        }, mainThread);
    }

    void giveBack(MatchWorldSession session) {
        PoolEntry entry = entries.get(session.poolEntryId());
        if (entry != null) {
            put(entry.withStatus(PoolEntry.Status.READY));
        }
    }

    void release(MatchWorldSession session, boolean shuttingDown) {
        PoolEntry entry = entries.get(session.poolEntryId());
        boolean delete = settings.deleteUsedWorlds();
        if (entry != null) {
            put(entry.withStatus(PoolEntry.Status.USED));
        }
        if (shuttingDown) {
            if (worldSets.retireNow(session.baseName(), delete) && delete) {
                remove(session.poolEntryId());
            }
            return;
        }
        worldSets.retire(session.baseName(), delete).thenAccept(retired -> {
            if (retired && delete) {
                remove(session.poolEntryId());
            }
        });
    }

    public int clear() {
        batch = null;
        int removed = 0;
        for (PoolEntry entry : List.copyOf(entries.values())) {
            switch (entry.status()) {
                case ACTIVE -> {
                    continue;
                }
                case PREPARING -> remove(entry.id());
                default -> discard(entry);
            }
            removed++;
        }
        return removed;
    }

    public Status status() {
        return new Status(
                count(PoolEntry.Status.READY),
                count(PoolEntry.Status.PREPARING),
                count(PoolEntry.Status.ACTIVE),
                count(PoolEntry.Status.USED),
                count(PoolEntry.Status.FAILED),
                batch != null);
    }

    private Optional<PoolEntry> findBestReady() {
        return entries.values().stream()
                .filter(entry -> entry.status() == PoolEntry.Status.READY)
                .max(Comparator.comparingInt(PoolEntry::score).thenComparingLong(PoolEntry::createdAt));
    }

    private int count(PoolEntry.Status status) {
        return (int) entries.values().stream().filter(entry -> entry.status() == status).count();
    }

    private void removeLeftovers() {
        for (PoolEntry entry : List.copyOf(entries.values())) {
            switch (entry.status()) {
                case READY -> {
                }
                case PREPARING, FAILED -> discard(entry);
                case ACTIVE, USED -> {
                    if (settings.deleteUsedWorlds()) {
                        discard(entry);
                    } else {
                        put(entry.withStatus(PoolEntry.Status.USED));
                    }
                }
            }
        }
    }

    private void discard(PoolEntry entry) {
        if (!entry.baseName().toLowerCase(Locale.ROOT).startsWith(settings.poolWorldPrefix())) {
            logger.warning("Мир " + entry.baseName() + " не относится к пулу и не будет удалён.");
            remove(entry.id());
            return;
        }
        put(entry.withStatus(PoolEntry.Status.FAILED));
        worldSets.retire(entry.baseName(), true).thenAccept(retired -> {
            if (retired) {
                remove(entry.id());
            }
        });
    }

    private void put(PoolEntry entry) {
        entries.put(entry.id(), entry);
        save();
    }

    private void remove(@Nullable String id) {
        if (entries.remove(id) != null) {
            save();
        }
    }

    private void load() {
        ConfigurationSection section = YamlConfiguration.loadConfiguration(file).getConfigurationSection("entries");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry != null) {
                entries.put(id, PoolEntry.load(entry));
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection section = yaml.createSection("entries");
        entries.values().forEach(entry -> entry.save(section.createSection(entry.id())));
        try {
            yaml.save(file);
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Не удалось сохранить " + file.getName(), exception);
        }
    }
}
