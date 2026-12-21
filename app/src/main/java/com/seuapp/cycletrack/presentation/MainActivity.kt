package com.seuapp.cycletrack.presentation

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.seuapp.cycletrack.CycleTrackApplication
import com.seuapp.cycletrack.R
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
        // Achado S01 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): sem isso,
        // a miniatura em "Recentes" e capturas de tela/gravação expõem dados clínicos
        // sensíveis (sintomas, gestação, relatórios) mesmo sem o app estar desbloqueado ou
        // aberto. Única Activity do app — cobre todas as telas, não só as clínicas.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            var attempt by remember { mutableIntStateOf(0) }
            var storageReady by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(attempt) {
                storageReady = (application as CycleTrackApplication).openLocalStorage()
            }
            CycleTrackTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (storageReady) {
                        true -> CycleTrackApp()
                        null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        false -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.storage_open_error))
                                Button(onClick = {
                                    storageReady = null
                                    attempt++
                                }) {
                                    Text(stringResource(R.string.storage_try_again))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
