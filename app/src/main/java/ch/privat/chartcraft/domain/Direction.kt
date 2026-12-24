package ch.privat.chartcraft.domain

/** Long setzt auf steigende, Short auf fallende Kurse. */
enum class Direction(val sign: Int) { LONG(1), SHORT(-1) }
