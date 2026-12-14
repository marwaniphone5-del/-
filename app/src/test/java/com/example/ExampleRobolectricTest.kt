package com.example

import android.content.Context
import com.example.data.local.SettingsDataStore
import com.example.data.local.TaseerahDatabase
import com.example.data.local.TaseerahRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule(order = 0)
    val fixture = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            runBlocking(Dispatchers.IO) {
                TaseerahRepository(TaseerahDatabase.getInstance(context), SettingsDataStore(context)).ensureSeeded()
            }
        }
    }

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches taseerah`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("تسعيرة", appName)
    }

    // Tab changes reach Compose through a StateFlow on Dispatchers.Default.
    private fun awaitTabControl(tag: String) {
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
    }

    private fun capture(name: String) {
        if (System.getenv("TASEERAH_SCREENSHOTS") != "1") return
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            val view = composeTestRule.activity.window.decorView
            val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            val directory = java.io.File("build/screenshots").apply { mkdirs() }
            java.io.File(directory, "$name.png").outputStream().use {
                check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
            image.recycle()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-rYE-w390dp-h844dp-xhdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun `Arabic seller can browse and search without owner controls`() {
        composeTestRule.waitUntil(timeoutMillis = 15_000L) {
            composeTestRule.onAllNodesWithTag("category_شامبو").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("currency_tab_yer").assertDoesNotExist()
        composeTestRule.onNodeWithTag("product_card_prod_head_shoulders").assertDoesNotExist()
        capture("catalog")
        composeTestRule.onNodeWithTag("category_شامبو").performClick()
        composeTestRule.onNodeWithTag("catalog_search_input").performTextInput("DEMO-001")
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("product_card_prod_head_shoulders").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_tab_settings").assertDoesNotExist()
        capture("search")
    }

    @Test
    fun `seller starts in categories and owner can open invoice review`() {
        composeTestRule.waitUntil(timeoutMillis = 15_000L) {
            composeTestRule.onAllNodesWithTag("category_شامبو").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("currency_tab_yer").assertDoesNotExist()
        composeTestRule.onNodeWithTag("product_card_prod_head_shoulders").assertDoesNotExist()
        composeTestRule.onNodeWithTag("category_شامبو").performClick()
        composeTestRule.onNodeWithTag("catalog_search_input").performTextInput("DEMO-001")
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("product_card_prod_head_shoulders").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_tab_settings").assertDoesNotExist()
        composeTestRule.onNodeWithTag("role_toggle_button").performClick()
        composeTestRule.onNodeWithTag("owner_pin_input").performTextInput("1234")
        composeTestRule.onNodeWithTag("owner_pin_repeat").performTextInput("1234")
        composeTestRule.onNodeWithTag("owner_pin_confirm_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("nav_tab_invoice_scanner").fetchSemanticsNodes().isNotEmpty()
        }
        if (!BuildConfig.DEMO || BuildConfig.AI_PILOT) {
            composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
            awaitTabControl("ai_config")
            composeTestRule.onNodeWithTag("provider_OPENAI").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("ai_key").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithTag("provider_ROUTER").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("ai_model").assertExists()
        }
        composeTestRule.onNodeWithTag("nav_tab_invoice_scanner").performClick()
        awaitTabControl("manual_invoice")
        composeTestRule.onNodeWithText("مراجعة الفاتورة").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_invoice").assertDoesNotExist()
        composeTestRule.onNodeWithTag("invoice_supplier_selector").assertExists()
    }
}
