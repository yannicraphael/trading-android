package ch.privat.chartcraft.domain

/** Warum ein Trade im Simulator geschlossen wurde. */
enum class ExitReason { STOP_LOSS, TAKE_PROFIT, MANUAL, END_OF_DATA }
