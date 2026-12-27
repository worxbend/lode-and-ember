package io.worxbend.lodeember.core.api;

/** The one enemy that would call the next wave early. @param call01 how close it is to that, 0 to 1 */
public record ScoutView(EnemyView enemy, float call01) {}
