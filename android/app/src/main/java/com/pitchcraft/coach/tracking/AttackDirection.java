package com.pitchcraft.coach.tracking;

/** Which goal a team is attacking in a given period. */
public enum AttackDirection {
    PLUS_X, MINUS_X;

    public AttackDirection flipped() {
        return this == PLUS_X ? MINUS_X : PLUS_X;
    }
}
