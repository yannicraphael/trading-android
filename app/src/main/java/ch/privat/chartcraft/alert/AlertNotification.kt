package ch.privat.chartcraft.alert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ch.privat.chartcraft.MainActivity
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.PriceAlert
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.NumberFormat

private const val CHANNEL = "price_alerts"

/** Die App öffnet damit den Live-Chart. */
const val OPEN_LIVE = "openLive"

/** Android fragt erst nach der Erlaubnis, wenn es den Kanal gibt. In den Einstellungen des Handys steht sein Name. */
internal fun createAlertChannel(context: Context) {
    val name = context.getString(R.string.alerts)
    val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_HIGH)
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/** Ohne Erlaubnis zeigt Android nichts an. Der Alarm steht dann trotzdem als ausgelöst in der App. */
internal fun showAlert(context: Context, alert: PriceAlert) {
    createAlertChannel(context)
    val open = Intent(context, MainActivity::class.java)
        .putExtra(OPEN_LIVE, true)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val price = NumberFormat.price(alert.price)
    val time = DateFormat.minute(alert.firedAt ?: alert.updatedAt)
    val notification = Notification.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_bell_filled)
        .setContentTitle(context.getString(if (alert.above) R.string.alert_rose else R.string.alert_fell, price))
        .setContentText(context.getString(R.string.alert_notification, time))
        .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
        .setAutoCancel(true)
        .build()
    context.getSystemService(NotificationManager::class.java).notify(alert.id, 0, notification)
}
