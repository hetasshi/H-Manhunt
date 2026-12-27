package me.matistan05.minecraftmanhunt.world;

import me.matistan05.minecraftmanhunt.config.Settings;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MatchWorldManager {
    private final Settings settings;
    private final MainThread mainThread;
    private final Logger logger;
    private final WorldSets worldSets;
    private final WorldEvaluator evaluator;
    private final SeedSource seeds;
    private final WorldPool pool;
    private long lastWorldTimestamp;

    public MatchWorldManager(Plugin plugin, Settings settings, BooleanSupplier matchInProgress) {
        this.settings = settings;
        this.logger = plugin.getLogger();
        this.mainThread = new MainThread(plugin);
        this.worldSets = new WorldSets(mainThread, logger);
        this.evaluator = new WorldEvaluator(settings, mainThread);
        this.seeds = new SeedSource(settings);
        this.pool = new WorldPool(settings, mainThread, logger, worldSets, evaluator, seeds, matchInProgress,
                new File(plugin.getDataFolder(), "match-world-pool.yml"));
    }

    public void onStartup() {
        pool.onStartup();
        removeOldMatchWorlds();
    }

    public WorldPool pool() {
        return pool;
    }

    public record Preparation(@Nullable MatchWorldSession session, @Nullable String failure) {
    }

    public CompletableFuture<Preparation> prepare() {
        CompletableFuture<Preparation> preparation = settings.poolEnabled() ? takeFromPool() : generate();
        return preparation.handleAsync((result, failure) -> {
            if (failure != null) {
                logger.log(Level.SEVERE, "Не удалось подготовить матч-мир", failure);
                return new Preparation(null, "внутренняя ошибка, подробности в консоли сервера");
            }
            if (result.session() != null) {
                logger.info("Матч-мир " + result.session().baseName() + ": " + result.session().details());
            }
            return result;
        }, mainThread);
    }

    private CompletableFuture<Preparation> takeFromPool() {
        return pool.take().thenApply(session -> session
                .map(ready -> new Preparation(ready, null))
                .orElseGet(() -> new Preparation(null, pool.isPreparing()
                        ? "миры ещё готовятся, попробуйте чуть позже"
                        : "в пуле нет готовых миров, выполните /manhunt worlds prepare")));
    }

    private CompletableFuture<Preparation> generate() {
        return generate(1, null).thenApply(best -> {
            if (best.evaluation().score() < settings.minScoreToAccept() && !settings.acceptBestCandidate()) {
                worldSets.retire(best.baseName(), true);
                return new Preparation(null, "ни один сид не набрал нужную оценку");
            }
            return new Preparation(new MatchWorldSession(best.baseName(), null, best.evaluation()), null);
        });
    }

    private record Candidate(String baseName, Evaluation evaluation) {
    }

    private CompletableFuture<Candidate> generate(int attempt, @Nullable Candidate previous) {
        String baseName = settings.matchWorldPrefix() + nextTimestamp();
        long seed = seeds.next(attempt - 1);
        return worldSets.load(baseName, seed)
                .thenComposeAsync(world -> evaluator.evaluate(world, seed), mainThread)
                .whenComplete((evaluation, failure) -> {
                    if (failure != null) {
                        worldSets.retire(baseName, true);
                    }
                })
                .thenComposeAsync(evaluation -> {
                    Candidate best = chooseBetter(previous, new Candidate(baseName, evaluation));
                    boolean goodEnough = best.evaluation().score() >= settings.minScoreToAccept();
                    return goodEnough || attempt >= settings.maxGenerationAttempts()
                            ? CompletableFuture.completedFuture(best)
                            : generate(attempt + 1, best);
                }, mainThread);
    }

    private Candidate chooseBetter(@Nullable Candidate first, Candidate second) {
        if (first == null) {
            return second;
        }
        boolean secondWins = second.evaluation().score() > first.evaluation().score();
        worldSets.retire((secondWins ? first : second).baseName(), true);
        return secondWins ? second : first;
    }

    private long nextTimestamp() {
        lastWorldTimestamp = Math.max(lastWorldTimestamp + 1, System.currentTimeMillis());
        return lastWorldTimestamp;
    }

    public void giveBack(MatchWorldSession session) {
        if (session.poolEntryId() != null) {
            pool.giveBack(session);
        } else {
            worldSets.retire(session.baseName(), true);
        }
    }

    public void release(MatchWorldSession session, boolean shuttingDown) {
        if (session.poolEntryId() != null) {
            pool.release(session, shuttingDown);
        } else if (shuttingDown) {
            worldSets.retireNow(session.baseName(), false);
        } else {
            worldSets.retire(session.baseName(), false).thenRun(this::removeOldMatchWorlds);
        }
    }

    private void removeOldMatchWorlds() {
        List<String> found = worldSets.findOnDisk(settings.matchWorldPrefix());
        found.stream()
                .skip(settings.keepLatestWorlds())
                .filter(baseName -> !worldSets.isLoaded(baseName))
                .forEach(baseName -> worldSets.retire(baseName, true));
    }
}
