package com.metadia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView

class FloatingService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var botao: TextView
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var storage: Storage
    private lateinit var voice: Voice
    private val main = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        storage = Storage(this)
        voice = Voice(this, storage)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        criarNotificacao()
        criarBotao()
    }

    private fun criarNotificacao() {
        val canal = "caixinha"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(canal, "Caixinha", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, canal)
            .setContentTitle("Caixinha ativo")
            .setContentText("Toque no botão verde e fale")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(1, n)
    }

    private fun criarBotao() {
        botao = TextView(this).apply {
            text = "🎤"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1DB954"))
            }
        }
        params = WindowManager.LayoutParams(
            170, 170,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 300
        }

        var inicioX = 0; var inicioY = 0
        var toqueX = 0f; var toqueY = 0f
        var moveu = false

        botao.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    inicioX = params.x; inicioY = params.y
                    toqueX = e.rawX; toqueY = e.rawY
                    moveu = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - toqueX).toInt()
                    val dy = (e.rawY - toqueY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moveu = true
                    params.x = inicioX + dx
                    params.y = inicioY + dy
                    wm.updateViewLayout(botao, params)
                }
                MotionEvent.ACTION_UP -> if (!moveu) aoTocar()
            }
            true
        }
        wm.addView(botao, params)
    }

    private fun aoTocar() {
        pintar("#E53935")
        voice.ouvir { texto ->
            main.post {
                pintar("#1DB954")
                voice.entender(texto)
            }
        }
    }

    private fun pintar(cor: String) {
        (botao.background as GradientDrawable).setColor(Color.parseColor(cor))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        if (::botao.isInitialized) wm.removeView(botao)
        voice.fechar()
        super.onDestroy()
    }
}
