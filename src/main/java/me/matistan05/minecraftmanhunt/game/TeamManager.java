package me.matistan05.minecraftmanhunt.game;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.List;

final class TeamManager {
    private static final String HUNTERS = "hunters";
    private static final String SPEEDRUNNERS = "speedrunners";

    void create(boolean friendlyFire) {
        remove();
        for (String name : List.of(HUNTERS, SPEEDRUNNERS)) {
            scoreboard().registerNewTeam(name).setAllowFriendlyFire(friendlyFire);
        }
    }

    void join(Participant participant, Player player) {
        player.setScoreboard(scoreboard());
        Team team = scoreboard().getTeam(participant instanceof Hunter ? HUNTERS : SPEEDRUNNERS);
        if (team != null) {
            team.addEntry(participant.name());
        }
    }

    void leave(Participant participant) {
        for (String name : List.of(HUNTERS, SPEEDRUNNERS)) {
            Team team = scoreboard().getTeam(name);
            if (team != null) {
                team.removeEntry(participant.name());
            }
        }
    }

    void remove() {
        for (String name : List.of(HUNTERS, SPEEDRUNNERS)) {
            Team team = scoreboard().getTeam(name);
            if (team != null) {
                team.unregister();
            }
        }
    }

    private static Scoreboard scoreboard() {
        return Bukkit.getScoreboardManager().getMainScoreboard();
    }
}
