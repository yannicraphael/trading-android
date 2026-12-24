package ch.privat.chartcraft.domain

/** Trefferquote, ab der sich Gewinne und Verluste ohne Gebühren ausgleichen. */
fun breakEvenHitRate(riskReward: Double): Double = 1 / (1 + riskReward)
