package com.boctv.gamepadfix

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** De onde vem um gatilho no WebView: eixo axes[i] ou botão buttons[i]. */
data class Fonte(
    val tipo: String,          // "eixo" | "botao"
    val indice: Int,
    /** Só para eixo: −1 (de −1 a 1), 0 (de 0 a 1) ou null (automático). */
    val repouso: Int? = null,
    /** Só para botão: vira 0/1. */
    val digital: Boolean = false,
) {
    val eixo get() = tipo == "eixo"

    fun toJson(): JSONObject = JSONObject().apply {
        put("tipo", tipo); put("indice", indice)
        if (repouso != null) put("repouso", repouso) else put("repouso", JSONObject.NULL)
        put("digital", digital)
    }

    companion object {
        fun from(o: JSONObject) = Fonte(
            o.optString("tipo", "botao"), o.optInt("indice", 6),
            if (o.isNull("repouso")) null else o.optInt("repouso"), o.optBoolean("digital", false),
        )
    }
}

/** Perfil criado pelo usuário (cópia editável de um perfil pronto). */
data class MeuPerfil(
    val id: String,
    val nome: String,
    val l2: Fonte,
    val r2: Fonte,
    /** Analógico direito vindo de axes[x]/axes[y], ou null para deixar como está. */
    val direito: Pair<Int, Int>? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("nome", nome)
        put("l2", l2.toJson()); put("r2", r2.toJson())
        put("direito", direito?.let { JSONObject().put("x", it.first).put("y", it.second) } ?: JSONObject.NULL)
    }

    companion object {
        fun from(o: JSONObject) = MeuPerfil(
            o.getString("id"), o.optString("nome", "Meu perfil"),
            Fonte.from(o.getJSONObject("l2")), Fonte.from(o.getJSONObject("r2")),
            o.optJSONObject("direito")?.let { it.getInt("x") to it.getInt("y") },
        )
    }
}

/** Guarda os perfis do usuário e dá os modelos para "Duplicar" cada perfil pronto. */
object MeusPerfis {
    private lateinit var prefs: SharedPreferences

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("boctv_perfis", Context.MODE_PRIVATE)
    }

    fun list(): List<MeuPerfil> = try {
        val a = JSONArray(prefs.getString("lista", "[]"))
        (0 until a.length()).map { MeuPerfil.from(a.getJSONObject(it)) }
    } catch (_: Exception) {
        emptyList()
    }

    fun get(id: String) = list().firstOrNull { it.id == id }

    private fun write(l: List<MeuPerfil>) =
        prefs.edit().putString("lista", JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()).apply()

    fun save(p: MeuPerfil) {
        val l = list().toMutableList()
        val i = l.indexOfFirst { it.id == p.id }
        if (i >= 0) l[i] = p else l += p
        write(l)
    }

    /** Apaga e devolve os apps que usavam o perfil para o Automático. */
    fun delete(id: String) {
        write(list().filterNot { it.id == id })
        for (alvo in listOf(Store.XCLOUD, Store.TVBRO)) if (Store.perfil(alvo) == id) Store.setPerfil(alvo, "auto")
    }

    fun newId(): String {
        val used = list().mapNotNull { it.id.removePrefix("meu-").toIntOrNull() }.toSet()
        return "meu-" + (1..999).first { it !in used }
    }

    fun newName(): String {
        val used = list().map { it.nome }.toSet()
        return (1..999).map { "Meu perfil $it" }.first { it !in used }
    }

    /** Equivalente editável de um perfil pronto (no espaço do WebView: axes[]/buttons[]). */
    fun template(presetId: String): MeuPerfil {
        val id = newId()
        val nome = newName()
        fun calib(o: JSONObject?): Fonte? = o?.let {
            if (it.optString("tipo") == "eixo") Fonte("eixo", it.optInt("indice"), if (it.isNull("repouso")) null else it.optInt("repouso"))
            else Fonte("botao", it.optInt("indice"))
        }
        return when (presetId) {
            "z-rz-0a1" -> MeuPerfil(id, nome, Fonte("eixo", 4, 0), Fonte("eixo", 5, 0))
            "rx-ry-gatilho" -> MeuPerfil(id, nome, Fonte("eixo", 2, null), Fonte("eixo", 3, null), 4 to 5)
            "so-botao" -> MeuPerfil(id, nome, Fonte("botao", 6, digital = true), Fonte("botao", 7, digital = true))
            "padrao" -> MeuPerfil(id, nome, Fonte("botao", 6), Fonte("botao", 7))
            "calibrado" -> {
                val c = Store.calib()?.let { runCatching { JSONObject(it) }.getOrNull() }
                val d = c?.optJSONObject("direito")
                MeuPerfil(
                    id, nome,
                    calib(c?.optJSONObject("l2")) ?: Fonte("eixo", 4, -1),
                    calib(c?.optJSONObject("r2")) ?: Fonte("eixo", 5, -1),
                    d?.let { it.optInt("x") to it.optInt("y") },
                )
            }
            else -> get(presetId)?.copy(id = id, nome = nome) // duplicar um perfil seu
                ?: MeuPerfil(id, nome, Fonte("eixo", 4, -1), Fonte("eixo", 5, -1)) // auto / z-rz-menos1
        }
    }

    /** Lista para embutir no script (CONFIG.meus). */
    fun scriptJson(): JSONArray = JSONArray().apply { list().forEach { put(it.toJson()) } }
}
