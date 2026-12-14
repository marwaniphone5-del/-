package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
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

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches taseerah`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("تسعيرة", appName)
    }

    @Test
    fun `full critical user journey across staff mode, currency switch, and all owner tabs`() {
        composeTestRule.waitForIdle()
        // 1. Top currency bar & role button render immediately
        composeTestRule.onNodeWithTag("currency_tab_yer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("currency_tab_sar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("currency_tab_usd").assertIsDisplayed()
        composeTestRule.onNodeWithTag("role_toggle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("catalog_search_input").assertIsDisplayed()

        // 2. Seeded sample catalog loads and displays products
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule
                .onAllNodesWithTag("product_card_prod_head_shoulders")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("product_card_prod_head_shoulders").assertIsDisplayed()

        // 3. Switch currency instantaneously (SAR & USD & back to YER)
        composeTestRule.onNodeWithTag("currency_tab_sar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("currency_tab_usd").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("currency_tab_yer").performClick()
        composeTestRule.waitForIdle()

        // 4. Open Barcode dialog and close cleanly
        composeTestRule.onNodeWithTag("barcode_scan_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("manual_barcode_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_barcode_scanner").performClick()
        composeTestRule.waitForIdle()

        // 5. Unlock Owner Mode with default PIN 1234
        composeTestRule.onNodeWithTag("role_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("owner_pin_input").performTextInput("1234")
        composeTestRule.onNodeWithTag("owner_pin_confirm_button").performClick()
        composeTestRule.waitForIdle()

        // 6. Verify all 4 Owner NavigationBar tabs render and navigate cleanly
        composeTestRule.onNodeWithTag("nav_tab_suppliers").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("supplier_card_sup_ruwad_usd").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_invoice_scanner").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("invoice_supplier_selector").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_settings").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sar_rate_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_rates_button").assertExists()
    }
}
