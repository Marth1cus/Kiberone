package com.kiberzapis.app

import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kiberzapis.app.presentation.common.LegalLinks
import com.kiberzapis.app.presentation.theme.KiberzapisTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LegalLinksTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun opensPublishedDocumentsInLightTheme() = checkLinks("LIGHT")

    @Test
    fun opensPublishedDocumentsInDarkTheme() = checkLinks("DARK")

    private fun checkLinks(themeMode: String) {
        val opened = mutableListOf<String>()
        val handler = object : UriHandler {
            override fun openUri(uri: String) {
                opened.add(uri)
            }
        }
        composeRule.setContent {
            KiberzapisTheme(themeMode = themeMode) {
                Surface {
                    CompositionLocalProvider(LocalUriHandler provides handler) {
                        LegalLinks()
                    }
                }
            }
        }

        composeRule.onNodeWithText("Политика конфиденциальности").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Пользовательское соглашение").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals(
                listOf("https://kiber-zapis.ru/privacy", "https://kiber-zapis.ru/terms"),
                opened,
            )
        }
    }
}
