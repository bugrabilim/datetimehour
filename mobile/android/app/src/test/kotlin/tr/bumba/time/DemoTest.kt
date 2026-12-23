package tr.bumba.time

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Demo vitrini (Demo.kt): hesapsız örnek halka ve gruplar; sunucuya istek gitmez, yazma "demo" hatası verir */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DemoTest {
    private var network = 0

    @Before fun setUp() {
        RuntimeEnvironment.setQualifiers("+tr")
        val app = RuntimeEnvironment.getApplication()
        Prefs.init(app)
        Account.init(app)
        Account.transport = { _, _, _, _ -> network++; Account.Resp(0, "", null) }
        Demo.start(app)
    }

    @After fun tearDown() { Demo.stop() }

    @Test fun circlesAndGroupsWithoutAccount() = runBlocking {
        assertFalse(Account.signedIn)
        assertTrue(Account.active)
        val circles = Circles.list().value!!.first
        assertEquals(listOf("zikir", "hatim"), circles.map { it.kind })
        assertEquals("Cuma salavatı", circles[0].name)
        assertEquals(11, Circles.detail("demo-hatim").value!!.doneJuz)
        val groups = Groups.list().value!!
        assertEquals(listOf("geri-sayim", "dunya", "oylama", "odak", "alarm", "gozlem"), groups.map { it.getString("tur") })
        for (g in groups) assertEquals(g.getString("tur"), Groups.detail(g.getString("id")).value!!.getString("tur"))
        // Göreli zamanlar şimdiye göre doldurulur
        val target = groups[0].getLong("hedef")
        assertTrue(target > System.currentTimeMillis() + 23 * 86_400_000L)
        val slots = Groups.detail("demo-g3").value!!.getJSONArray("saatler")
        assertTrue(slots.getLong(0) > System.currentTimeMillis() / 60_000)
        assertEquals(0, network)
    }

    @Test fun writesAreRefused() = runBlocking {
        assertEquals("demo.readOnly", Circles.addZikir("demo-zikir", 1).err)
        assertEquals("demo.readOnly", Groups.op("demo-g3", "oy", JSONObject()).err)
        assertEquals(0, network)
    }

    @Test fun stopsOnExitAndSignIn() = runBlocking {
        Demo.stop()
        assertFalse(Account.active)
        Demo.start(RuntimeEnvironment.getApplication())
        Account.transport = { _, p, _, _ ->
            if (p.startsWith("/v1/kayitlar") || p.startsWith("/v1/rozetler")) Account.Resp(200, """{"kayitlar":{},"rozetler":[],"simdi":1}""", null)
            else Account.Resp(200, JSONObject().put("token", "t").put("user", JSONObject().put("id", "u1").put("email", "a@example.com").put("lang", "tr")).toString(), null)
        }
        Account.signIn("a@example.com", "Guclu-sifre-1")
        assertFalse(Demo.on)
        Account.resetForTest()
    }
}
