package net.deepmoat.nativesecrets.sample.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import net.deepmoat.nativesecrets.sample.android.ui.theme.NativeSecretsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NativeSecretsTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Secrets(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun Secrets(modifier: Modifier = Modifier) {
    val apiKey = remember { NativeSecrets.API_KEY }
    val databasePassword = remember { NativeSecrets.DATABASE_PASSWORD }

    Column(modifier = modifier) {
        Text(
            text = "API_KEY: $apiKey"
        )
        Text(
            text = "DATABASE_PASSWORD: $databasePassword"
        )
    }
}
