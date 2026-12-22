package com.questify.quest.domain;

public enum Difficulty {

    EASY(10, 2),
    MEDIUM(30, 5),
    HARD(100, 15);

    private final int xp;
    private final int gold;

    Difficulty(int xp, int gold) {
        this.xp = xp;
        this.gold = gold;
    }

    public int xp() {
        return xp;
    }

    public int gold() {
        return gold;
    }
}
