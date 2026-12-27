package me.matistan05.minecraftmanhunt.game;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

public final class Roster {
    private final List<Hunter> hunters = new ArrayList<>();
    private final List<Speedrunner> speedrunners = new ArrayList<>();

    public List<Hunter> hunters() {
        return Collections.unmodifiableList(hunters);
    }

    public List<Speedrunner> speedrunners() {
        return Collections.unmodifiableList(speedrunners);
    }

    public List<Participant> all() {
        return Stream.<Participant>concat(speedrunners.stream(), hunters.stream()).toList();
    }

    public List<Player> onlinePlayers() {
        return online(all());
    }

    public static List<Player> online(List<? extends Participant> participants) {
        List<Player> players = new ArrayList<>(participants.size());
        for (Participant participant : participants) {
            Player player = participant.player();
            if (player != null) {
                players.add(player);
            }
        }
        return players;
    }

    public boolean hasBothRoles() {
        return !hunters.isEmpty() && !speedrunners.isEmpty();
    }

    public boolean contains(UUID id) {
        return hunter(id) != null || speedrunner(id) != null;
    }

    public @Nullable Hunter hunter(@Nullable UUID id) {
        return find(hunters, id);
    }

    public @Nullable Speedrunner speedrunner(@Nullable UUID id) {
        return find(speedrunners, id);
    }

    public @Nullable Participant byName(String name) {
        return all().stream()
                .filter(participant -> participant.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    public void add(Participant participant) {
        remove(participant.id());
        switch (participant) {
            case Hunter hunter -> hunters.add(hunter);
            case Speedrunner speedrunner -> speedrunners.add(speedrunner);
        }
    }

    public void remove(UUID id) {
        hunters.removeIf(hunter -> hunter.id().equals(id));
        speedrunners.removeIf(speedrunner -> speedrunner.id().equals(id));
    }

    public void clear() {
        hunters.clear();
        speedrunners.clear();
    }

    private static <T extends Participant> @Nullable T find(List<T> participants, @Nullable UUID id) {
        for (T participant : participants) {
            if (participant.id().equals(id)) {
                return participant;
            }
        }
        return null;
    }
}
