package com.kiberzapis.app.presentation.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.kiberzapis.app.R

@Composable
fun LegalLinks(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    var cannotOpenLink by remember { mutableStateOf(false) }
    val documents = listOf(
        R.string.legal_privacy_policy to "https://kiber-zapis.ru/privacy",
        R.string.legal_terms to "https://kiber-zapis.ru/terms",
    )

    Column(modifier) {
        documents.forEach { (label, url) ->
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    cannotOpenLink = try {
                        uriHandler.openUri(url)
                        false
                    } catch (_: IllegalArgumentException) {
                        true
                    }
                },
            ) {
                Text(stringResource(label))
            }
        }
        if (cannotOpenLink) {
            Text(
                stringResource(R.string.legal_browser_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
