package tr.bumba.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** E-posta listesi (standart 5.43, madde 6): servisle aynı adres kalıbı, `riza` ve `donus` gönderilmez */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ListFormTest {
    @Before fun setup() = Strings.init(RuntimeEnvironment.getApplication())

    @Test fun validatesLikeService() {
        assertTrue(ListForm.valid("kisi@example.com"))
        assertFalse(ListForm.valid("kisi@example"))
        assertFalse(ListForm.valid("kisi example@x.com"))
        assertFalse(ListForm.valid("a,b@example.com"))
        assertFalse(ListForm.valid("x".repeat(250) + "@a.com"))
    }

    @Test fun noConsentField() {
        val f = ListForm.fields("kisi@example.com")
        assertEquals("saat-tarih", f["site"])
        assertNull(f["riza"])
        assertNull(f["donus"])
        assertEquals("", f["web_sitesi"])
        assertTrue(f["gizlilik"]!!.startsWith("https://time.bumba.tr/"))
    }
}
