package ch.privat.chartcraft.domain

/** Warum eine Position geschlossen wurde. Die Namen stehen in der Datenbank und in der Sicherung und ändern nie. */
enum class ExitReason { STOP_LOSS, TAKE_PROFIT, MANUAL, END_OF_DATA, LIQUIDATION }
