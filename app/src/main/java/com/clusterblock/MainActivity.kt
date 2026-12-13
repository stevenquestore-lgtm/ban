package com.clusterblock

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

class MainActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var banner: TextView
    private lateinit var pingBtn: Button
    private val pings = HashMap<Int, Long>()   // -1 = нет ответа
    private val handler = Handler(Looper.getMainLooper())
    private var introGone = false
    private val prefs by lazy { getSharedPreferences(Clusters.PREFS, MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun col(s: String) = Color.parseColor(s)
    private fun blocked(): Set<String> = prefs.getStringSet(Clusters.KEY_BLOCKED, emptySet())!!.toSet()

    private fun pill(color: String, radiusDp: Int) = GradientDrawable().apply {
        cornerRadius = dp(radiusDp).toFloat(); setColor(col(color))
    }

    private fun festiveButton(label: String, color: String, onClick: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 15f; setTextColor(Color.WHITE)
        background = pill(color, 22)
        setPadding(dp(18), dp(8), dp(18), dp(8))
        setOnClickListener { onClick() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = col("#0B1F4B")
        window.navigationBarColor = col("#2A5A94")

        val root = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(col("#0B1F4B"), col("#173B73"), col("#2A5A94"))
            )
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(GarlandView(this), LinearLayout.LayoutParams(-1, -2))

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(8))
        }
        head.addView(TextView(this).apply {
            text = "🎄 Bloodchaos Ban"; textSize = 28f
            setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
            setShadowLayer(dp(10).toFloat(), 0f, 0f, col("#FF4D4D"))
        })
        head.addView(TextView(this).apply {
            text = countdownText(); textSize = 14f; setTextColor(col("#FFD76B"))
        })
        val buttons = LinearLayout(this).apply { setPadding(0, dp(12), 0, dp(4)) }
        pingBtn = festiveButton("📶 Проверить пинг", "#C62828") { measure() }
        buttons.addView(pingBtn)
        buttons.addView(
            festiveButton("🔄 Обновить", "#2E7D32") { applyFilter() },
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) }
        )
        head.addView(buttons)
        banner = TextView(this).apply {
            textSize = 14f; setTextColor(Color.WHITE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = pill("#26FFFFFF", 16)
        }
        head.addView(banner, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        content.addView(head, LinearLayout.LayoutParams(-1, -2))

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(16))
        }
        content.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(content, FrameLayout.LayoutParams(-1, -1))
        root.addView(SnowView(this), FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        render()
        showIntro(root)
    }

    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }

    // ---------- Новогодняя заставка ----------
    private fun showIntro(root: FrameLayout) {
        val now = Calendar.getInstance()
        val m = now.get(Calendar.MONTH)
        val year = if (m == Calendar.DECEMBER) now.get(Calendar.YEAR) + 1 else now.get(Calendar.YEAR)
        val greeting = if (m == Calendar.DECEMBER || m == Calendar.JANUARY) "С Новым $year годом!" else "Добро пожаловать!"

        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(col("#F20A1A3D"))
            isClickable = true
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        }
        inner.addView(TextView(this).apply { text = "🎄"; textSize = 72f; gravity = Gravity.CENTER })
        inner.addView(TextView(this).apply {
            text = greeting; textSize = 30f; gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD); setTextColor(col("#FFD76B"))
            setShadowLayer(dp(12).toFloat(), 0f, 0f, col("#FF4D4D"))
        })
        inner.addView(TextView(this).apply {
            text = "Bloodchaos Ban ❄"; textSize = 18f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding(0, dp(8), 0, 0)
        })
        inner.addView(TextView(this).apply {
            text = "🎁  🎅  ⭐  🔔  🦌"; textSize = 26f; gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        })
        inner.addView(TextView(this).apply {
            text = "нажмите, чтобы продолжить"; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(col("#90CAF9")); setPadding(0, dp(24), 0, 0)
        })
        box.addView(inner)
        box.setOnClickListener { dismissIntro(box) }
        root.addView(box, FrameLayout.LayoutParams(-1, -1))

        inner.alpha = 0f; inner.scaleX = 0.7f; inner.scaleY = 0.7f
        inner.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(800)
            .setInterpolator(OvershootInterpolator()).start()
        handler.postDelayed({ dismissIntro(box) }, 3200)
    }

    private fun dismissIntro(box: LinearLayout) {
        if (introGone) return
        introGone = true
        box.animate().alpha(0f).setDuration(500)
            .withEndAction { (box.parent as? ViewGroup)?.removeView(box) }.start()
    }

    private fun countdownText(): String {
        val now = Calendar.getInstance()
        if (now.get(Calendar.MONTH) == Calendar.JANUARY && now.get(Calendar.DAY_OF_MONTH) <= 10)
            return "✨ С Новым годом! ✨"
        val target = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0)
        }
        val days = ceil((target.timeInMillis - now.timeInMillis) / 86400000.0).toInt()
        return "❄ До Нового года: $days дн. ❄"
    }

    // ---------- Список кластеров ----------
    private fun bestId(): Int? {
        val b = blocked()
        return pings.filter { it.value > 0 && it.key.toString() !in b }.minByOrNull { it.value }?.key
    }

    private fun render() {
        val b = blocked()
        val best = bestId()
        banner.text = if (b.isEmpty()) "❄ Фильтр выключен. Включите переключатель, чтобы заблокировать кластер."
        else "🎅 VPN-фильтр активен. Перезапустите игру, если она уже подключилась к кластеру."
        list.removeAllViews()
        for (c in Clusters.all) {
            val isBlocked = c.id.toString() in b
            val card = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    cornerRadius = dp(26).toFloat()
                    setColor(col(if (isBlocked) "#40E53935" else "#33FFFFFF"))
                    setStroke(dp(1), col(if (isBlocked) "#FF8A80" else "#80B9F6CA"))
                }
            }
            card.addView(TextView(this).apply {
                text = if (isBlocked) "⛔" else "🎁"; textSize = 26f
                setPadding(0, 0, dp(14), 0)
            })
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(TextView(this).apply {
                text = c.name + if (c.id == best) "  ⭐ лучший" else ""
                textSize = 20f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
            })
            texts.addView(TextView(this).apply {
                text = "${c.host}:${c.port}"; textSize = 13f; setTextColor(col("#B0BEC5"))
            })
            texts.addView(TextView(this).apply {
                text = if (isBlocked) "Заблокирован" else "Доступен"; textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(col(if (isBlocked) "#FF8A80" else "#69F0AE"))
            })
            val p = pings[c.id]
            texts.addView(TextView(this).apply {
                text = when {
                    isBlocked -> "Пинг: —"
                    p == null -> "Пинг: не измерен"
                    p < 0 -> "Пинг: нет ответа"
                    else -> "Пинг: $p мс"
                }
                textSize = 14f
                setTextColor(col(when {
                    isBlocked || p == null -> "#B0BEC5"
                    p < 0 -> "#FF8A80"
                    p < 60 -> "#69F0AE"
                    p < 120 -> "#FFE082"
                    else -> "#FF8A80"
                }))
            })
            card.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(Switch(this).apply {
                isChecked = isBlocked
                setOnCheckedChangeListener { _, on -> toggle(c.id, on) }
            })
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }

    // ---------- Пинг ----------
    private fun measure() {
        pingBtn.isEnabled = false; pingBtn.text = "⏳ Измеряю…"
        val skip = blocked()
        Thread {
            val res = ConcurrentHashMap<Int, Long>()
            val workers = Clusters.all.filter { it.id.toString() !in skip }.map { c ->
                Thread { res[c.id] = ping(c) }.also { t -> t.start() }
            }
            workers.forEach { t -> t.join() }
            runOnUiThread {
                pings.clear(); pings.putAll(res)
                pingBtn.isEnabled = true; pingBtn.text = "📶 Проверить пинг"
                render()
                val best = bestId()
                val msg = if (best != null) "⭐ Лучший: RU C$best (${pings[best]} мс)"
                else "Ответа нет. Выключите блокировку и проверьте интернет."
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    /** Время TCP-подключения к login-серверу, медиана из 3 попыток. */
    private fun ping(c: Cluster): Long {
        val addr = InetSocketAddress(c.host, c.port)
        if (addr.isUnresolved) return -1L
        val times = ArrayList<Long>()
        repeat(3) {
            try {
                Socket().use { s ->
                    val t0 = System.nanoTime()
                    s.connect(addr, 2000)
                    times.add(((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L))
                }
            } catch (_: Exception) { }
        }
        if (times.isEmpty()) return -1L
        times.sort()
        return times[times.size / 2]
    }

    // ---------- Блокировка ----------
    private fun toggle(id: Int, on: Boolean) {
        val s = blocked().toMutableSet()
        if (on) s.add(id.toString()) else s.remove(id.toString())
        prefs.edit().putStringSet(Clusters.KEY_BLOCKED, s).apply()
        render()
        applyFilter()
    }

    private fun applyFilter() {
        if (blocked().isEmpty()) {
            startService(Intent(this, BlockVpnService::class.java).setAction(BlockVpnService.ACTION_STOP))
            return
        }
        val ask = VpnService.prepare(this)
        if (ask != null) startActivityForResult(ask, 1) else startVpn()
    }

    private fun startVpn() { startService(Intent(this, BlockVpnService::class.java)) }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) startVpn()
    }
}
