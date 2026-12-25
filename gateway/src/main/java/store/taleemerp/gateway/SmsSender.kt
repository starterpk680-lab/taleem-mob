package store.taleemerp.gateway

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/**
 * Sends one SMS from the chosen SIM and waits for Android to say whether it
 * left the phone. A "delivered" report from the network comes later and is
 * collected in [SmsResults.delivered] to be reported with the next batch.
 */
class SmsSender(private val context: Context, private val phone: PhoneInfo) {

    suspend fun send(job: SmsJob): SmsResult = tryToSend(job).also { EventLog(context).add(SmsOutcome.event(it.status), SmsOutcome.detail(job, it)) }

    private suspend fun tryToSend(job: SmsJob): SmsResult {
        val manager = managerFor(job.simSlot) ?: return SmsResult(job.id, "failed", "This phone cannot send SMS.")
        val parts = try {
            manager.divideMessage(job.body).ifEmpty { arrayListOf(job.body) }
        } catch (e: Exception) {
            return SmsResult(job.id, "failed", "Could not prepare the SMS.")
        }
        val waits = parts.map { CompletableDeferred<Int>() }
        val sent = ArrayList<PendingIntent>()
        waits.forEach { d ->
            val code = SmsResults.next()
            SmsResults.pending[code] = d
            sent += pending(code, SmsResultReceiver.SENT, job.id)
        }
        val delivered = ArrayList<PendingIntent?>(parts.map { null }).apply { this[size - 1] = pending(SmsResults.next(), SmsResultReceiver.DELIVERED, job.id) }
        try {
            if (parts.size == 1) manager.sendTextMessage(job.to, null, parts[0], sent[0], delivered[0])
            else manager.sendMultipartTextMessage(job.to, null, parts, sent, delivered)
        } catch (e: SecurityException) {
            return SmsResult(job.id, "retry", "SMS permission is off. Open the TaleemERP SMS app and allow SMS.", "no_permission")
        } catch (e: Exception) {
            return SmsResult(job.id, "failed", (e.message ?: "The phone could not send this SMS.").take(150))
        }
        val codes = withTimeoutOrNull(90_000) { waits.map { it.await() } }
        return SmsOutcome.of(job.id, codes)
    }

    /** How many SMS Android counts for this message. */
    fun parts(job: SmsJob): Int = runCatching { managerFor(job.simSlot)?.divideMessage(job.body)?.size }.getOrNull() ?: job.segments

    @Suppress("DEPRECATION")
    private fun managerFor(slot: Int?): SmsManager? {
        val subId = slot?.let { s -> phone.sims().firstOrNull { it.slot == s }?.subscriptionId }?.takeIf { it >= 0 }
        return try {
            when {
                Build.VERSION.SDK_INT >= 31 -> context.getSystemService(SmsManager::class.java)?.let { m -> if (subId != null) m.createForSubscriptionId(subId) else m }
                Build.VERSION.SDK_INT >= 22 && subId != null -> SmsManager.getSmsManagerForSubscriptionId(subId)
                else -> SmsManager.getDefault()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun pending(code: Int, action: String, id: Long): PendingIntent {
        val i = Intent(context, SmsResultReceiver::class.java).setAction(action).setPackage(context.packageName)
            .putExtra(SmsResultReceiver.CODE, code).putExtra(SmsResultReceiver.ID, id)
        val flags = PendingIntent.FLAG_ONE_SHOT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        return PendingIntent.getBroadcast(context, code, i, flags)
    }
}

/** Waiting sends and delivered reports, shared between the sender and the receiver. */
object SmsResults {
    private val counter = AtomicInteger((System.currentTimeMillis() % 100_000).toInt() * 10)
    val pending = ConcurrentHashMap<Int, CompletableDeferred<Int>>()
    val delivered = ConcurrentLinkedQueue<Long>()

    fun next() = counter.incrementAndGet()

    fun drainDelivered(): List<Long> = generateSequence { delivered.poll() }.toList().distinct()
}

class SmsResultReceiver : BroadcastReceiver() {
    companion object {
        const val SENT = "store.taleemerp.gateway.SENT"
        const val DELIVERED = "store.taleemerp.gateway.DELIVERED"
        const val CODE = "code"
        const val ID = "id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SENT -> SmsResults.pending.remove(intent.getIntExtra(CODE, -1))?.complete(resultCode)
            DELIVERED -> if (resultCode == Activity.RESULT_OK) intent.getLongExtra(ID, 0).takeIf { it > 0 }?.let { SmsResults.delivered.add(it) }
        }
    }
}

/** Turns Android's result codes into what the school is told (kept plain so it can be tested). */
object SmsOutcome {
    /** For the log on the phone: never the text of the message. */
    fun event(status: String): String = when (status) {
        "sent" -> "Sent"
        "retry" -> "Later"
        else -> "Not sent"
    }

    fun detail(job: SmsJob, r: SmsResult): String =
        "SMS ${job.id} to ${EventLog.mask(job.to)}" + listOfNotNull(r.reason, r.error?.replace(job.body, "")).joinToString(": ").let { if (it.isBlank()) "" else " ($it)" }

    const val OK = -1 // Activity.RESULT_OK
    private const val GENERIC = 1
    private const val RADIO_OFF = 2
    private const val NULL_PDU = 3
    private const val NO_SERVICE = 4
    private const val LIMIT = 5

    fun of(id: Long, codes: List<Int>?): SmsResult {
        if (codes == null) return SmsResult(id, "retry", "The phone did not confirm sending in time.", "unconfirmed")
        val bad = codes.firstOrNull { it != OK } ?: return SmsResult(id, "sent")
        return when (bad) {
            NO_SERVICE -> SmsResult(id, "retry", "No mobile signal on the SIM.", "no_signal")
            RADIO_OFF -> SmsResult(id, "retry", "Airplane mode is on or the SIM is off.", "radio_off")
            LIMIT -> SmsResult(id, "retry", "Android's SMS limit was reached. Allow unlimited SMS for TaleemERP SMS.", "limit")
            NULL_PDU -> SmsResult(id, "failed", "The number or message could not be sent.")
            GENERIC -> SmsResult(id, "failed", "The SIM could not send it — check the SMS package or balance.")
            else -> SmsResult(id, "failed", "The phone could not send it (code $bad).")
        }
    }
}
