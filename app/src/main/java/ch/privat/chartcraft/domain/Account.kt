package ch.privat.chartcraft.domain

/*
 * Die Namen aller Werte hier stehen in der Datenbank und in der Sicherung und ändern nie.
 */

/** Live handelt zum heutigen Kurs, Replay auf der Kursgeschichte und in den Übungen. */
enum class AccountKind { LIVE, REPLAY }

/** Spielgeld in der Währung der Kurse: Live-Kurse sind in Franken, die Kursgeschichte ist in Dollar. */
enum class Currency { CHF, USD }

val AccountKind.currency: Currency
    get() = when (this) {
        AccountKind.LIVE -> Currency.CHF
        AccountKind.REPLAY -> Currency.USD
    }

enum class OrderType { MARKET, LIMIT, STOP }

/** [REJECTED]: Der Kurs lag beim Ausführen schon jenseits von Stop-Loss, Take-Profit oder Liquidation. */
enum class OrderStatus { PENDING, FILLED, CANCELLED, REJECTED }
