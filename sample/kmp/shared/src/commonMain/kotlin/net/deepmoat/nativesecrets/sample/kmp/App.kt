package net.deepmoat.nativesecrets.sample.kmp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp


@Composable
fun App() {
    MaterialTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            Secrets(
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
fun Secrets(modifier: Modifier = Modifier) {

    val apiKey = remember { NativeSecrets.API_KEY }
    val databasePassword = remember { NativeSecrets.DATABASE_PASSWORD }

    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = "Platform: ${getPlatform().name}"
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(
                text = "API_KEY: "
            )
            BasicTextField(
                readOnly = true,
                value = apiKey,
                onValueChange = {}
            )
        }
        Row {
            Text(
                text = "DATABASE_PASSWORD: "
            )
            BasicTextField(
                readOnly = true,
                value = databasePassword,
                onValueChange = {}
            )
        }
    }

}
