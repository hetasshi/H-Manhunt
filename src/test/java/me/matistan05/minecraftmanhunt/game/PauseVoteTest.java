package me.matistan05.minecraftmanhunt.game;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PauseVoteTest {
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final PauseVote vote = new PauseVote();

    @Test
    void needsEveryoneOnline() {
        assertTrue(vote.add(first));
        assertFalse(vote.add(first));
        assertFalse(vote.isPassed(Set.of(first, second)));
        vote.add(second);
        assertTrue(vote.isPassed(Set.of(first, second)));
    }

    @Test
    void passesWhenLastUndecidedPlayerLeaves() {
        vote.add(first);
        assertTrue(vote.isPassed(Set.of(first)));
    }

    @Test
    void doesNotPassWithoutVotes() {
        assertFalse(vote.isPassed(Set.of()));
    }
}
