package com.seuapp.cycletrack.presentation

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.seuapp.cycletrack.util.AppLanguage
import dagger.hilt.android.AndroidEntryPoint
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackTheme
import com.seuapp.cycletrack.presentation.navigation.CycleTrackApp

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Reforça o wrap de locale também no Context da Activity (cobre o caso de a Activity
    // ser recriada isoladamente, ex.: rotação ou troca de idioma via AppLanguage.restart).
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CycleTrackTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CycleTrackApp()
                }
            }
        }
    }
}
