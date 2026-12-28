package com.metadia

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Lancamento(val tipo: String, val valor: Double, val data: String, val hora: String)

// Tipos: corrida, extra (gorjeta, bonificação), combustivel, alimentacao, variavel (pneu, conserto, compras)
class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("caixinha", Context.MODE_PRIVATE)
    private val fmtData = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun hoje(): String = fmtData.format(Date())

    var meta: Double
        get() = prefs.getFloat("meta", 250f).toDouble()
        set(v) { prefs.edit().putFloat("meta", v.toFloat()).apply() }

    private fun todos(): List<Lancamento> {
        val arr = JSONArray(prefs.getString("lista", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Lancamento(
                o.getString("tipo"), o.getDouble("valor"),
                o.getString("data"), o.getString("hora")
            )
        }
    }

    private fun salvar(lista: List<Lancamento>) {
        val arr = JSONArray()
        lista.forEach {
            arr.put(
                JSONObject().put("tipo", it.tipo).put("valor", it.valor)
                    .put("data", it.data).put("hora", it.hora)
            )
        }
        prefs.edit().putString("lista", arr.toString()).apply()
    }

    fun adicionar(tipo: String, valor: Double) {
        val hora = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        salvar(todos() + Lancamento(tipo, valor, hoje(), hora))
    }

    fun desfazerUltimo() {
        val l = todos()
        if (l.isNotEmpty()) salvar(l.dropLast(1))
    }

    fun zerarHoje() {
        salvar(todos().filter { it.data != hoje() })
    }

    // Períodos: "dia", "semana" (segunda a hoje), "mes" (dia 1 a hoje)
    fun doPeriodo(periodo: String): List<Lancamento> {
        val cal = Calendar.getInstance()
        when (periodo) {
            "semana" -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                val dif = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
                cal.add(Calendar.DAY_OF_YEAR, -dif)
            }
            "mes" -> cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        val inicio = if (periodo == "dia") hoje() else fmtData.format(cal.time)
        return todos().filter { it.data >= inicio }
    }

    private fun soma(periodo: String, vararg tipos: String) =
        doPeriodo(periodo).filter { it.tipo in tipos }.sumOf { it.valor }

    fun corridas(p: String = "dia") = soma(p, "corrida")
    fun extras(p: String = "dia") = soma(p, "extra")
    fun ganhos(p: String = "dia") = soma(p, "corrida", "extra")
    fun combustivel(p: String = "dia") = soma(p, "combustivel")
    fun alimentacao(p: String = "dia") = soma(p, "alimentacao")
    fun variaveis(p: String = "dia") = soma(p, "variavel")
    fun gastos(p: String = "dia") = combustivel(p) + alimentacao(p) + variaveis(p)
    fun lucro(p: String = "dia") = ganhos(p) - gastos(p)
    fun qtdCorridas(p: String = "dia") = doPeriodo(p).count { it.tipo == "corrida" }

    // A meta do dia conta só o que entrou, corridas e extras
    fun falta() = (meta - ganhos("dia")).coerceAtLeast(0.0)
}
