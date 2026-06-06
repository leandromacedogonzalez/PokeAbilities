package com.pokebox.pokeabilities.model;

public enum ActivationType {

    RIGHT_CLICK,
    LEFT_CLICK,
    SHIFT_RIGHT_CLICK,
    SHIFT_LEFT_CLICK,
    HIT_PLAYER,
    RECEIVE_DAMAGE,
    KILL_PLAYER,
    PROJECTILE_HIT,
    CONSUME,
    PASSIVE;

    public boolean isShift() {
        return this == SHIFT_RIGHT_CLICK || this == SHIFT_LEFT_CLICK;
    }

    public boolean isClick() {
        return this == RIGHT_CLICK || this == LEFT_CLICK
                || this == SHIFT_RIGHT_CLICK || this == SHIFT_LEFT_CLICK;
    }

    public boolean isPassive() {
        return this == PASSIVE;
    }

    public boolean isCombat() {
        return this == HIT_PLAYER || this == RECEIVE_DAMAGE
                || this == KILL_PLAYER || this == PROJECTILE_HIT;
    }

    public boolean isRightClick() {
        return this == RIGHT_CLICK || this == SHIFT_RIGHT_CLICK;
    }

    public boolean isLeftClick() {
        return this == LEFT_CLICK || this == SHIFT_LEFT_CLICK;
    }
}
