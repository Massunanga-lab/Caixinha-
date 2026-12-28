package com.metadia

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.text.NumberFormat
import java.util.Locale

class Voice(private val context: Context, private val storage: Storage) {

    private val br = Locale("pt", "BR")
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var prontoParaFalar = false

    var aoMudar: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context) {
            if (it == TextToSpeech.SUCCESS) {
                tts?.language = br
                prontoParaFalar = true
            }
        }
    }

    fun dinheiro(v: Double): String =
        NumberFormat.getCurrencyInstance(br).format(v)

    fun falar(texto: String) {
        if (prontoParaFalar) tts?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "caixinha")
    }

    fun ouvir(aoTerminar: (String) -> Unit) {
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val texto = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull() ?: ""
                aoTerminar(texto)
            }
            override fun onError(error: Int) { aoTerminar("") }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(r: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        }
        recognizer?.startListening(intent)
    }

    fun extrairValor(texto: String): Double? {
        val limpo = texto.lowercase(br)
            .replace("reais", " ").replace("real", " ")
            .replace("r$", " ")
        val achou = Regex("""(\d+)[,.]?(\d{0,2})""").find(limpo) ?: return null
        val inteiro = achou.groupValues[1]
        val centavos = achou.groupValues[2].padEnd(2, '0')
        return "$inteiro.$centavos".toDoubleOrNull()
    }

    fun resumo(periodo: String): String {
        val nome = when (periodo) { "semana" -> "nesta semana"; "mes" -> "neste mês"; else -> "hoje" }
        val s = storage
        val base = "$nome você fez ${s.qtdCorridas(periodo)} corridas e ganhou ${dinheiro(s.ganhos(periodo))}" +
            (if (s.extras(periodo) > 0) ", contando ${dinheiro(s.extras(periodo))} de extras" else "") + ". " +
            "Gastou ${dinheiro(s.combustivel(periodo))} de combustível, " +
            "${dinheiro(s.alimentacao(periodo))} de alimentação e " +
            "${dinheiro(s.variaveis(periodo))} de gastos variáveis. " +
            "Seu lucro foi ${dinheiro(s.lucro(periodo))}."
        val fim = if (periodo == "dia") {
            if (s.falta() > 0) " Faltaram ${dinheiro(s.falta())} pra meta." else " Você bateu a meta. Parabéns!"
        } else ""
        return nome.replaceFirstChar { it.uppercase() } + " " + base.removePrefix("$nome ") + fim
    }

    fun entender(texto: String) {
        val t = texto.lowercase(br).replace("caixinha", "").trim()
        val valor = extrairValor(t)
        when {
            t.contains("desfaz") || t.contains("apaga") -> {
                storage.desfazerUltimo()
                falar("Apaguei o último lançamento.")
            }
            t.contains("semana") -> falar(resumo("semana"))
            t.contains("mês") || t.contains("mes") -> falar(resumo("mes"))
            t.contains("resumo") || t.contains("fechar o dia") -> falar(resumo("dia"))
            t.contains("como estou") || t.contains("como tô") || t.contains("quanto falta") ->
                falar("Você já ganhou ${dinheiro(storage.ganhos())}. Faltam ${dinheiro(storage.falta())} pra meta.")
            t.contains("meta") && valor != null -> {
                storage.meta = valor
                falar("Meta do dia agora é ${dinheiro(valor)}.")
            }
            (t.contains("extra") || t.contains("gorjeta") || t.contains("bônus") || t.contains("bonus") ||
                t.contains("bonificação") || t.contains("bonificacao")) && valor != null -> {
                storage.adicionar("extra", valor)
                falar("Lancei ${dinheiro(valor)} de ganho extra. Faltam ${dinheiro(storage.falta())} pra meta.")
            }
            (t.contains("combustível") || t.contains("combustivel") || t.contains("gasolina") ||
                t.contains("etanol") || t.contains("abasteci")) && valor != null -> {
                storage.adicionar("combustivel", valor)
                falar("Lancei ${dinheiro(valor)} de combustível.")
            }
            (t.contains("almoço") || t.contains("almoco") || t.contains("lanche") ||
                t.contains("comida") || t.contains("alimentação") || t.contains("alimentacao")) && valor != null -> {
                storage.adicionar("alimentacao", valor)
                falar("Lancei ${dinheiro(valor)} de alimentação.")
            }
            (t.contains("gasto") || t.contains("pneu") || t.contains("conserto") ||
                t.contains("comprei") || t.contains("lavagem") || t.contains("manutenção") ||
                t.contains("manutencao")) && valor != null -> {
                storage.adicionar("variavel", valor)
                falar("Lancei ${dinheiro(valor)} de gasto variável.")
            }
            valor != null -> {
                storage.adicionar("corrida", valor)
                falar("Lancei corrida de ${dinheiro(valor)}. Faltam ${dinheiro(storage.falta())} pra meta.")
            }
            else -> falar("Não entendi. Diga, por exemplo, aceitei vinte e dois e noventa.")
        }
        aoMudar?.invoke()
    }

    fun fechar() {
        recognizer?.destroy()
        tts?.shutdown()
    }
}
