package com.example.infodorik

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.infodorik.ui.theme.InfOdorikTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InfOdorikTheme {
                AppNavigation(
                    hasCredentials = CredentialsStore(this).hasCredentials,
                    onCredentialsSaved = { recreate() },
                )
            }
        }
    }
}
