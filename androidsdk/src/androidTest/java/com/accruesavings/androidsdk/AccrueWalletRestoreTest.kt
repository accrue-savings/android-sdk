package com.accruesavings.androidsdk

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private val CONTAINER_ID = View.generateViewId()
private const val WALLET_TAG = "wallet"
private const val TIMEOUT_MS = 10_000L

class WalletHostActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(FrameLayout(this).apply { id = CONTAINER_ID })
    }

    val wallet: AccrueWallet
        get() = supportFragmentManager.findFragmentByTag(WALLET_TAG) as AccrueWallet

    fun show(wallet: AccrueWallet) {
        supportFragmentManager.beginTransaction()
            .replace(CONTAINER_ID, wallet, WALLET_TAG)
            .commitNow()
    }
}

@RunWith(AndroidJUnit4::class)
class AccrueWalletRestoreTest {
    private val firstUser = AccrueContextData(
        userData = AccrueUserData(
            referenceId = "first",
            email = "first@example.com",
            phoneNumber = "+12125550100",
            additionalData = mapOf("firstName" to "First", "consent" to "true"),
            stableReferenceId = "first-stable"
        ),
        settingsData = AccrueSettingsData(shouldInheritAuthentication = false)
    )
    private val secondUser = AccrueContextData(AccrueUserData(referenceId = "second"))
    private val signedOut = AccrueContextData()

    @Test
    fun recreatedWallet_keepsAllContextData() = withWallet(firstUser) { scenario ->
        scenario.recreate()

        assertContextData(firstUser, scenario)
    }

    @Test
    fun recreatedWallet_keepsLastUpdatedContextData() = withWallet(signedOut) { scenario ->
        scenario.onActivity { it.wallet.updateContextData(firstUser) }
        scenario.recreate()
        assertContextData(firstUser, scenario)

        scenario.onActivity { it.wallet.updateContextData(secondUser) }
        scenario.recreate()
        assertContextData(secondUser, scenario)
    }

    @Test
    fun recreatedWallet_staysSignedOutAfterLogout() = withWallet(firstUser) { scenario ->
        scenario.onActivity { it.wallet.updateContextData(signedOut) }
        scenario.recreate()

        assertContextData(signedOut, scenario)
    }

    @Test
    fun newWalletWithSavedState_keepsContextDataFromHost() = withWallet(firstUser) { scenario ->
        scenario.onActivity { activity ->
            val savedState = activity.supportFragmentManager.saveFragmentInstanceState(activity.wallet)
            activity.show(newWallet(signedOut).apply { setInitialSavedState(savedState) })
        }

        assertContextData(signedOut, scenario)
    }

    @Test
    fun recreatedWallet_keepsUrlConfiguration() = withWallet(firstUser) { scenario ->
        scenario.recreate()

        val url = evaluate(scenario, "location.protocol === 'file:' ? location.href : null")
        assertTrue(url, url.startsWith(WALLET_URL))
        assertTrue(url, url.contains("merchantId=merchant"))
        assertTrue(url, url.contains("redirectionToken=token"))
    }

    private fun newWallet(contextData: AccrueContextData) = AccrueWallet.newInstance(
        merchantId = "merchant",
        redirectionToken = "token",
        isSandbox = true,
        url = WALLET_URL,
        contextData = contextData
    )

    private fun withWallet(
        contextData: AccrueContextData,
        block: (ActivityScenario<WalletHostActivity>) -> Unit
    ) {
        ActivityScenario.launch(WalletHostActivity::class.java).use { scenario ->
            scenario.onActivity { it.show(newWallet(contextData)) }
            block(scenario)
        }
    }

    private fun assertContextData(
        expected: AccrueContextData,
        scenario: ActivityScenario<WalletHostActivity>
    ) {
        val json = evaluate(scenario, "location.protocol === 'file:' ? window.AccrueWallet.getContextData() : null")
        val contextData = JSONObject(json).getJSONObject("contextData")
        val userData = contextData.getJSONObject("userData")
        val additionalData = userData.getJSONObject("additionalData")

        assertEquals(
            expected,
            AccrueContextData(
                userData = AccrueUserData(
                    referenceId = userData.stringOrNull("referenceId"),
                    email = userData.stringOrNull("email"),
                    phoneNumber = userData.stringOrNull("phoneNumber"),
                    additionalData = additionalData.keys().asSequence()
                        .associateWith { additionalData.getString(it) },
                    stableReferenceId = userData.stringOrNull("stableReferenceId")
                ),
                settingsData = AccrueSettingsData(
                    contextData.getJSONObject("settingsData").getBoolean("shouldInheritAuthentication")
                )
            )
        )
    }

    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key)) null else getString(key)

    private fun evaluate(scenario: ActivityScenario<WalletHostActivity>, script: String): String {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            val latch = CountDownLatch(1)
            var result = "null"
            scenario.onActivity { activity ->
                (activity.wallet.requireView() as WebView).evaluateJavascript(script) {
                    result = it
                    latch.countDown()
                }
            }
            assertTrue("WebView did not answer", latch.await(TIMEOUT_MS, TimeUnit.MILLISECONDS))
            if (result != "null") return JSONArray("[$result]").getString(0)
            SystemClock.sleep(100)
        }
        throw AssertionError("Wallet page did not load")
    }

    private companion object {
        const val WALLET_URL = "file:///android_asset/wallet.html"
    }
}
