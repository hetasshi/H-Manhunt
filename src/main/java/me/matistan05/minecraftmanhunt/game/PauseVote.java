package me.matistan05.minecraftmanhunt.game;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class PauseVote {
    private final Set<UUID> voters = new HashSet<>();

    boolean add(UUID voter) {
        return voters.add(voter);
    }

    boolean remove(UUID voter) {
        return voters.remove(voter);
    }

    int count() {
        return voters.size();
    }

    boolean isPassed(Set<UUID> eligible) {
        return !voters.isEmpty() && voters.containsAll(eligible);
    }

    void clear() {
        voters.clear();
    }
}
