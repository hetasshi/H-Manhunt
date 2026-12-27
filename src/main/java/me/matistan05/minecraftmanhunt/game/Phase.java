package me.matistan05.minecraftmanhunt.game;

public enum Phase {
    IDLE,
    PREPARING,
    HEAD_START,
    RUNNING,
    PAUSED;

    public boolean isActive() {
        return this == HEAD_START || this == RUNNING || this == PAUSED;
    }
}
