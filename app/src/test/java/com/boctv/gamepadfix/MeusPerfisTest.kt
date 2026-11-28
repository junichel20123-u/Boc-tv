package com.boctv.gamepadfix

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.boctv.gamepadfix.ui.profiles.WebPad
import com.boctv.gamepadfix.ui.profiles.WebPadPreview
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MeusPerfisTest {
    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Store.init(ctx)
        MeusPerfis.init(ctx)
    }

    @Test fun duplicarSalvarEApagar() {
        val p = MeusPerfis.template("rx-ry-gatilho")
        assertEquals("meu-1", p.id)
        assertEquals("Meu perfil 1", p.nome)
        assertEquals(Fonte("eixo", 2, null), p.l2)
        assertEquals(4 to 5, p.direito)
        MeusPerfis.save(p)
        assertEquals("meu-2", MeusPerfis.newId())
        assertEquals(p, MeusPerfis.get("meu-1"))
        Store.setPerfil(Store.XCLOUD, "meu-1")
        assertTrue("meu-1" in ScriptBuilder.escolhiveis())
        assertEquals("Meu perfil 1", ScriptBuilder.nome("meu-1"))
        MeusPerfis.delete("meu-1")
        assertNull(MeusPerfis.get("meu-1"))
        assertEquals("auto", Store.perfil(Store.XCLOUD))
    }

    @Test fun vaiParaOScriptComoConfigMeus() {
        MeusPerfis.save(MeusPerfis.template("so-botao"))
        val a: JSONArray = MeusPerfis.scriptJson()
        assertEquals(1, a.length())
        val o = a.getJSONObject(0)
        assertEquals("botao", o.getJSONObject("l2").getString("tipo"))
        assertTrue(o.getJSONObject("l2").getBoolean("digital"))
        assertTrue(o.isNull("direito"))
    }

    @Test fun previaAplicaPerfilComoOScript() {
        // controle "desconhecido": L2/R2 em axes[4]/[5] com repouso −1, botões 6/7 digitais
        val pad = WebPad(floatArrayOf(0f, 0f, 0.3f, 0.1f, 0f, 1f), FloatArray(17).also { it[7] = 1f })
        val z = WebPadPreview.apply("z-rz-menos1", pad, null, null)
        assertEquals(0.5f, z.l2, 0.001f)
        assertEquals(1f, z.r2, 0.001f)
        assertEquals(0.3f, z.rx, 0.001f)
        val off = WebPadPreview.apply("desligado", pad, null, null)
        assertEquals(0f, off.l2, 0.001f)
        val auto = WebPadPreview.apply("auto", pad, floatArrayOf(0f, 0f, 0f, 0f, -1f, -1f), null)
        assertEquals(0.5f, auto.l2, 0.001f)
        val custom = WebPadPreview.applyCustom(MeuPerfil("meu-9", "X", Fonte("eixo", 2, 0), Fonte("botao", 7, digital = true), 4 to 5), pad, null)
        assertEquals(0.3f, custom.l2, 0.001f)
        assertEquals(1f, custom.r2, 0.001f)
        assertEquals(0f, custom.rx, 0.001f)
        assertEquals(1f, custom.ry, 0.001f)
    }
}
