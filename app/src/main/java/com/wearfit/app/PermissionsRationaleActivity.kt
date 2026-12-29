package com.wearfit.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wearfit.app.ui.theme.WearFitTheme

class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            WearFitTheme {
                Scaffold { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Privacidade e Health Connect",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "O WearFit usa o Health Connect apenas em modo de leitura no seu dispositivo para:",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "• Localizar a sessão de treino gravada pelo seu Galaxy Watch 4 (via Samsung Health) no mesmo horário do treino.\n" +
                                "• Ler frequência cardíaca (média e máxima) e calorias ativas desse período para exibir no seu histórico.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "O WearFit não grava sessões duplicadas e nenhum dado é enviado para servidores externos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { finish() }) {
                            Text("Fechar")
                        }
                    }
                }
            }
        }
    }
}
