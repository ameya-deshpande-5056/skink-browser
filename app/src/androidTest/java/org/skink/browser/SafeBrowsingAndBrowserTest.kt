package org.skink.browser

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.WebRequestError

@RunWith(AndroidJUnit4::class)
class SafeBrowsingAndBrowserTest {

    @Test
    fun safeBrowsing_blocksGoogleTestMalwareAndPhishingPages() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var malwareBlocked = false
            var phishingBlocked = false

            scenario.onActivity { activity ->
                activity.openUrlForTest("https://testsafebrowsing.appspot.com/s/malware.html")
            }

            val deadline = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < deadline && !malwareBlocked) {
                Thread.sleep(500)
                scenario.onActivity { activity ->
                    val state = activity.currentUiStateForTest()
                    val tab = state.tabs.lastOrNull()
                    if (tab?.lastErrorCode == WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI) {
                        malwareBlocked = true
                    }
                }
            }
            assertTrue("Expected Safe Browsing to block Google malware test page", malwareBlocked)

            scenario.onActivity { activity ->
                activity.openUrlForTest("https://testsafebrowsing.appspot.com/s/phishing.html")
            }

            val deadline2 = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < deadline2 && !phishingBlocked) {
                Thread.sleep(500)
                scenario.onActivity { activity ->
                    val state = activity.currentUiStateForTest().tabs.lastOrNull()
                    if (state?.lastErrorCode == WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI) {
                        phishingBlocked = true
                    }
                }
            }
            assertTrue("Expected Safe Browsing to block Google phishing test page", phishingBlocked)
        }
    }
}
