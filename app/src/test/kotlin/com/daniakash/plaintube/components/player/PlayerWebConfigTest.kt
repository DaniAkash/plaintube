package com.daniakash.plaintube.components.player

import android.webkit.CookieManager
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerWebConfigTest {
  @Test
  fun everyVideoIsTreatedAsMadeForKids() {
    assertFalse("cookies", PLAYER_WEB_CONFIG.cookies)
    assertFalse("third-party cookies", PLAYER_WEB_CONFIG.thirdPartyCookies)
    assertFalse("file access", PLAYER_WEB_CONFIG.fileAccess)
    assertFalse("content access", PLAYER_WEB_CONFIG.contentAccess)
    assertTrue("YouTube's player needs JavaScript", PLAYER_WEB_CONFIG.javaScript)
    assertEquals(100, PLAYER_WEB_CONFIG.textZoom)
  }

  @Test
  fun thePlayersWebViewGetsExactlyThatSetupAndKeepsNoCookies() {
    val cookies = CookieManager.getInstance()
    cookies.setAcceptCookie(true)
    cookies.setCookie("https://www.youtube.com", "VISITOR=synthetic")
    val view = WebView(ApplicationProvider.getApplicationContext())

    applyPlayerWebConfig(view)

    assertFalse(cookies.acceptCookie())
    assertNull(cookies.getCookie("https://www.youtube.com"))
    with(view.settings) {
      assertTrue(javaScriptEnabled)
      assertTrue(domStorageEnabled)
      assertFalse(mediaPlaybackRequiresUserGesture)
      assertFalse(allowFileAccess)
      assertFalse(allowContentAccess)
      assertEquals(100, textZoom)
    }
  }
}
