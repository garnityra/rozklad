package com.school.schedule

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import java.util.*

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }

        val tv = TextView(this).apply {
            text = "Фоновий віджет розкладу активовано.\nПеревірте шторку сповіщень з 08:00 до кінця уроків."
            textSize = 18f
            setPadding(40, 60, 40, 40)
        }
        setContentView(tv)

        val serviceIntent = Intent(this, ScheduleService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }
}

class ScheduleService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val channelId = "schedule_channel"
    private val notifId = 101

    private val bells = listOf(
        Pair(9 * 60 + 0, 9 * 60 + 45),
        Pair(9 * 60 + 55, 10 * 60 + 40),
        Pair(11 * 60 + 0, 11 * 60 + 45),
        Pair(12 * 60 + 5, 12 * 60 + 50),
        Pair(13 * 60 + 10, 13 * 60 + 55),
        Pair(14 * 60 + 5, 14 * 60 + 50),
        Pair(15 * 60 + 0, 15 * 60 + 45)
    )

    private val schedule = mapOf(
        Calendar.MONDAY to listOf(
            Pair("Алгебра", "каб. 42"),
            Pair("Англійська мова", "каб. 10"),
            Pair("Хімія", "каб. 65"),
            Pair("Географія", "каб. 62"),
            Pair("Українська мова", "каб. 47"),
            null,
            Pair("Фізична культура", "Спортзал №2")
        ),
        Calendar.TUESDAY to listOf(
            Pair("Українська література", "каб. 47"),
            Pair("Фізика", "каб. 57"),
            Pair("Біологія", "каб. 57"),
            Pair("Геометрія", "каб. 42"),
            null,
            Pair("Англійська мова", "каб. 42"),
            Pair("Фізична культура", "Спортзал №2")
        ),
        Calendar.WEDNESDAY to listOf(
            Pair("Хімія", "каб. 65"),
            Pair("Німецька мова", "каб. 42"),
            Pair("Українська мова", "каб. 47"),
            Pair("Алгебра", "каб. 42"),
            Pair("Технології", "каб. 33"),
            Pair("Історія: Україна і світ", "каб. 60"),
            Pair("Зарубіжна література", "каб. 47")
        ),
        Calendar.THURSDAY to listOf(
            Pair("Англійська мова", "каб. 53"),
            Pair("Історія: Україна і світ", "каб. 60"),
            Pair("Українська література", "каб. 47"),
            Pair("Геометрія", "каб. 42"),
            Pair("Географія", "каб. 60"),
            Pair("Німецька мова", "каб. 42"),
            Pair("Фізична культура", "Спортзал №2")
        ),
        Calendar.FRIDAY to listOf(
            Pair("Фізика", "каб. 54"),
            Pair("Біологія", "каб. 57"),
            Pair("Українська мова", "каб. 47"),
            Pair("Алгебра", "каб. 42"),
            Pair("Англійська мова", "каб. 10"),
            Pair("Мистецтво", "каб. 14"),
            Pair("Інформатика", "каб. 46 / 27")
        )
    )

    private val updater = object : Runnable {
        override fun run() {
            updateNotification()
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        startForeground(notifId, buildNotif("Розклад", "Очікування початку уроків..."))
        handler.post(updater)
        return START_STICKY
    }

    private fun updateNotification() {
        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_WEEK)
        val curMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val manager = getSystemService(NotificationManager::class.java)

        val dayLessons = schedule[day]
        if (dayLessons == null || curMins < 8 * 60) {
            manager.cancel(notifId)
            return
        }

        for (i in bells.indices) {
            val lesson = dayLessons.getOrNull(i) ?: continue
            val startMins = bells[i].first

            if (curMins < startMins) {
                val diff = startMins - curMins
                val h = diff / 60
                val m = diff % 60
                val timeStr = if (h > 0) "$h год $m хв" else "$m хв"
                val startFormatted = String.format("%02d:%02d", startMins / 60, startMins % 60)

                val title = "Наступний (${i + 1} урок): ${lesson.first}"
                val text = "Кабінет: ${lesson.second} • Початок через $timeStr ($startFormatted)"
                manager.notify(notifId, buildNotif(title, text))
                return
            }
        }
        manager.cancel(notifId)
    }

    private fun buildNotif(title: String, text: String): Notification {
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Розклад уроків", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
