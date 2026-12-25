package ch.privat.chartcraft.data.user

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.OrderStatus
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.Topic
import kotlinx.serialization.Serializable

/*
 * Nutzerdaten gemäss Brief 4.6. Alle Zeitpunkte sind UTC-Millisekunden, alle `id` sind UUIDs.
 * Enums stehen mit ihrem Namen in der Datenbank, darum darf ein Name nie ändern.
 * Jede Änderung hier braucht eine neue Version, eine Migration und einen Test dafür. Dieselben Felder
 * stehen in der Sicherungsdatei, darum ist auch deren `FORMAT_VERSION` zu prüfen.
 *
 * `card_progress`, `quiz_session` und `quiz_answer` stammen aus der Zeit vor dem Neuaufbau. Die App zeigt sie
 * nicht mehr an, sie bleiben aber erhalten und kommen weiterhin in die Sicherung.
 */

@Serializable
@Entity(tableName = "card_progress")
data class CardProgress(
    @PrimaryKey val cardId: String,
    val understood: Boolean,
    val updatedAt: Long,
)

/** [questionIds] ist eine JSON-Liste in der Reihenfolge der Fragen. */
@Serializable
@Entity(tableName = "quiz_session")
data class QuizSession(
    @PrimaryKey val id: String,
    val questionIds: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
)

/** Pro Durchgang zählt jede Frage höchstens einmal. [choiceId] ist null bei «Weiss ich nicht». */
@Serializable
@Entity(
    tableName = "quiz_answer",
    foreignKeys = [ForeignKey(entity = QuizSession::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index("sessionId", "questionId", unique = true), Index("topic", "answeredAt")],
)
data class QuizAnswer(
    @PrimaryKey val id: String,
    val sessionId: String,
    val questionId: String,
    val topic: Topic,
    val choiceId: String?,
    val correct: Boolean,
    val answeredAt: Long,
)

/** [isRepeat]: Die Übung war schon bekannt und zählt nicht in die Statistik. */
@Serializable
@Entity(tableName = "sim_session")
data class SimSession(
    @PrimaryKey val id: String,
    val scenarioId: String,
    val visibleCount: Int,
    val isRepeat: Boolean,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
)

/** [entry] und [exit] sind null, solange der Auftrag wartet oder der Trade offen ist. */
@Serializable
@Entity(
    tableName = "sim_trade",
    foreignKeys = [ForeignKey(entity = SimSession::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index("sessionId")],
)
data class SimTrade(
    @PrimaryKey val id: String,
    val sessionId: String,
    val direction: Direction,
    val stopLoss: Double,
    val takeProfit: Double,
    val decisionIndex: Int,
    val entry: Double?,
    val exit: Double?,
    val exitReason: ExitReason?,
    val ambiguous: Boolean,
    /** JSON-Liste der angehakten Punkte. */
    val checkedItems: String,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "sim_drawing",
    foreignKeys = [ForeignKey(entity = SimSession::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index("sessionId")],
)
data class SimDrawing(
    @PrimaryKey val id: String,
    val sessionId: String,
    val kind: String,
    val anchorsJson: String,
    val updatedAt: Long,
)

/**
 * Spielgeldkonto. Ein Zurücksetzen eröffnet eines mit der nächsten [number], es gilt jeweils das höchste je [kind].
 * Die [id] ergibt sich aus Art und Nummer. So ist sie auf jedem Gerät gleich, und eine Sicherung passt dazu.
 */
@Serializable
@Entity(tableName = "account", indices = [Index("kind", "number", unique = true)])
data class Account(
    @PrimaryKey val id: String,
    val kind: AccountKind,
    val number: Int,
    val currency: Currency,
    val startBalance: Double,
    val openedAt: Long,
    val updatedAt: Long,
)

fun accountId(kind: AccountKind, number: Int): String = "$kind-$number"

/** Aufgeladenes Spielgeld. Es zählt zum Kontostand, aber nie als Gewinn. */
@Serializable
@Entity(
    tableName = "account_deposit",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"])],
    indices = [Index("accountId")],
)
data class AccountDeposit(
    @PrimaryKey val id: String,
    val accountId: String,
    val amount: Double,
    val at: Long,
    val updatedAt: Long,
)

/** Freies Replay auf der Kursgeschichte [dataset]. [currentTime] ist der Beginn der neuesten sichtbaren Kerze. */
@Serializable
@Entity(
    tableName = "replay_session",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"])],
    indices = [Index("accountId")],
)
data class ReplaySession(
    @PrimaryKey val id: String,
    val accountId: String,
    val dataset: String,
    val timeframe: String,
    val startTime: Long,
    val currentTime: Long,
    /** Datum und Zeit bleiben verdeckt, damit man den Verlauf nicht wiedererkennt. */
    val hidden: Boolean,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
)

/**
 * Auftrag, der auf seinen Kurs wartet. [reserved] ist das Geld, das er bis dahin bindet, in der Währung des Kontos.
 * Zu [rate] siehe [Position.rate].
 */
@Serializable
@Entity(
    tableName = "trade_order",
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"]),
        ForeignKey(entity = ReplaySession::class, parentColumns = ["id"], childColumns = ["replayId"]),
    ],
    indices = [Index("accountId", "status"), Index("replayId")],
)
data class TradeOrder(
    @PrimaryKey val id: String,
    val accountId: String,
    val replayId: String?,
    val market: String,
    val type: OrderType,
    val direction: Direction,
    val quantity: Double,
    val leverage: Int,
    val reserved: Double,
    val triggerPrice: Double?,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val status: OrderStatus,
    val placedAt: Long,
    /** Bis zu diesem Zeitpunkt ist bekannt, dass der Kurs nicht erreicht wurde. */
    val checkedUntil: Long,
    val doneAt: Long?,
    val updatedAt: Long,
    val rate: Double? = null,
)

/**
 * Offene oder geschlossene Position. Kurse sind in Dollar, [margin] und [funding] in der Währung des Kontos.
 * [exit] und [closedAt] sind null, solange sie offen ist.
 * [replayId] ist null am Live-Markt und in Übungen. Eine Position aus einer Übung hat dieselbe [id] wie ihr [SimTrade].
 */
@Serializable
@Entity(
    tableName = "position",
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"]),
        ForeignKey(entity = ReplaySession::class, parentColumns = ["id"], childColumns = ["replayId"]),
    ],
    indices = [Index("accountId", "closedAt"), Index("replayId")],
)
data class Position(
    @PrimaryKey val id: String,
    val accountId: String,
    val replayId: String?,
    /** `BTC` am Live-Markt und im Replay, sonst die Übung. */
    val market: String,
    val direction: Direction,
    val quantity: Double,
    val entry: Double,
    val leverage: Int,
    /** Einsatz, mit dem diese Position haftet. */
    val margin: Double,
    /** Gebühr pro Kauf und Verkauf zum Zeitpunkt des Handels, damit alte Ergebnisse nie ändern. */
    val feeRate: Double,
    /** null bei Positionen, die nie liquidiert werden: alle von vor dem Hebel und jene aus Übungen. */
    val liquidationPrice: Double?,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val openedAt: Long,
    /** Bis zu diesem Zeitpunkt ist bekannt, dass keine Marke erreicht wurde. */
    val checkedUntil: Long,
    val exit: Double?,
    val exitReason: ExitReason?,
    val ambiguous: Boolean,
    val closedAt: Long?,
    val updatedAt: Long,
    /** Stop-Loss beim Eröffnen. Er misst das Risiko, auch wenn [stopLoss] danach verschoben wird. */
    val plannedStop: Double? = null,
    /** Höchster und tiefster Kurs seit dem Eröffnen. null bei Trades von vor Version 7 und aus Übungen. */
    val highest: Double? = null,
    val lowest: Double? = null,
    /** Bisher bezahltes Funding, negativ wenn es Geld einbrachte. 0 bei Trades von vor Version 8. */
    @ColumnInfo(defaultValue = "0") val funding: Double = 0.0,
    /**
     * Wert eines Dollars in der Währung des Kontos beim Eröffnen. null, wenn die Kurse schon in dieser Währung stehen:
     * im Replay und bei Live-Trades von vor Version 8, deren Kurse in Franken sind.
     */
    val rate: Double? = null,
)

/** Zeichnung im freien Chart. Die Punkte hängen an der Zeit, damit sie in jeder Zeiteinheit am selben Ort liegen. */
@Serializable
@Entity(
    tableName = "chart_drawing",
    foreignKeys = [ForeignKey(entity = ReplaySession::class, parentColumns = ["id"], childColumns = ["replayId"])],
    indices = [Index("replayId")],
)
data class SavedDrawing(
    @PrimaryKey val id: String,
    /** null am Live-Markt. */
    val replayId: String?,
    val tool: String,
    val anchorsJson: String,
    val updatedAt: Long,
    /** Farbe, Stärke und Strichart. null bedeutet Standard. */
    val styleJson: String? = null,
    val label: String? = null,
    /** Gesperrt lässt sich eine Zeichnung weder verschieben noch löschen. */
    @ColumnInfo(defaultValue = "0") val locked: Boolean = false,
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
    /** Reihenfolge von unten nach oben. Bei gleichem Wert liegt die neuere Zeichnung oben. */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    /** Das Replay hält an, sobald der Kurs diese Linie berührt. */
    @ColumnInfo(defaultValue = "0") val haltsReplay: Boolean = false,
    /** false bei Zeichnungen im Live-Chart, deren Punkte noch in Franken stehen. */
    @ColumnInfo(defaultValue = "0") val inDollars: Boolean = false,
)

/** Eintrag im Journal zu einer [Position]. Ein geleerter Eintrag bleibt stehen, sonst brächte ihn ein Import zurück. */
@Serializable
@Entity(
    tableName = "trade_note",
    foreignKeys = [ForeignKey(entity = Position::class, parentColumns = ["id"], childColumns = ["positionId"])],
)
data class TradeNote(
    @PrimaryKey val positionId: String,
    val setup: String?,
    val mistakesJson: String,
    val text: String,
    val updatedAt: Long,
)

/**
 * Meldet einmal, dass der Bitcoin-Kurs [price] erreicht. Mit [above] kommt er von unten, sonst von oben.
 * [firedAt] ist null, solange der Alarm wartet.
 */
@Serializable
@Entity(tableName = "price_alert")
data class PriceAlert(
    @PrimaryKey val id: String,
    val market: String,
    /** In Dollar. */
    val price: Double,
    val above: Boolean,
    val createdAt: Long,
    /** Bis zu diesem Zeitpunkt ist bekannt, dass der Kurs nicht erreicht wurde. */
    val checkedUntil: Long,
    val firedAt: Long?,
    val updatedAt: Long,
)
