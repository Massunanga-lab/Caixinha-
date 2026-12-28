package com.metadia

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var storage: Storage
    private lateinit var resumoDia: TextView
    private lateinit var resumoSemana: TextView
    private lateinit var resumoMes: TextView
    private lateinit var barra: ProgressBar

    private fun texto(tam: Float, cor: String) = TextView(this).apply {
        textSize = tam
        setTextColor(Color.parseColor(cor))
        setPadding(0, 16, 0, 16)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = Storage(this)

        val tela = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            setBackgroundColor(Color.parseColor("#101418"))
        }

        val titulo = texto(30f, "#FFFFFF").apply { text = "Caixinha" }
        barra = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        resumoDia = texto(20f, "#CFD8DC")
        resumoSemana = texto(18f, "#90A4AE")
        resumoMes = texto(18f, "#90A4AE")

        fun botao(rotulo: String, acao: () -> Unit) = Button(this).apply {
            text = rotulo
            textSize = 18f
            setOnClickListener { acao() }
        }

        tela.addView(titulo)
        tela.addView(barra)
        tela.addView(resumoDia)
        tela.addView(resumoSemana)
        tela.addView(resumoMes)

        tela.addView(botao("1. Liberar microfone") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        tela.addView(botao("2. Liberar botão sobre outros apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        tela.addView(botao("3. Ligar o botão flutuante") {
            startForegroundService(Intent(this, FloatingService::class.java))
        })
        tela.addView(botao("Lançar corrida de teste (22,90)") {
            storage.adicionar("corrida", 22.90)
            atualizar()
        })
        tela.addView(botao("Zerar o dia de hoje") {
            storage.zerarHoje()
            atualizar()
        })

        setContentView(ScrollView(this).apply { addView(tela) })
    }

    override fun onResume() {
        super.onResume()
        atualizar()
    }

    private fun bloco(nome: String, p: String): String =
        "$nome\nGanhos: R$ %.2f (corridas %.2f + extras %.2f)\nGastos: R$ %.2f (combustível %.2f, alimentação %.2f, variáveis %.2f)\nLucro: R$ %.2f".format(
            storage.ganhos(p), storage.corridas(p), storage.extras(p),
            storage.gastos(p), storage.combustivel(p), storage.alimentacao(p), storage.variaveis(p),
            storage.lucro(p)
        )

    private fun atualizar() {
        val pct = if (storage.meta > 0) ((storage.ganhos() / storage.meta) * 100).toInt() else 0
        barra.progress = pct.coerceAtMost(100)
        resumoDia.text = "Meta do dia: R$ %.2f | Falta: R$ %.2f\n".format(storage.meta, storage.falta()) +
            bloco("HOJE", "dia")
        resumoSemana.text = bloco("SEMANA", "semana")
        resumoMes.text = bloco("MÊS", "mes")
    }
}
