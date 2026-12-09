package com.example.pw1_tv_32_tymoshchenko.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridAuthViewModel
import com.example.pw1_tv_32_tymoshchenko.auth.MicrogridRole

/**
 * Екран перевірки токена, ролей та доступу до мікрогріду (Варіант 19).
 * Кнопка «Вийти з акаунта» робить токен простроченим і повертає на вікно авторизації.
 */
@Composable
fun MicrogridSecurityScreen(
    authViewModel: MicrogridAuthViewModel,
    fallbackRole: MicrogridRole? = null,
    onBackToMenu: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val state by authViewModel.uiState.collectAsState()

    val effectiveRole = state.decodedToken?.role ?: fallbackRole
    val isAdmin = effectiveRole == MicrogridRole.ADMIN
    val roleLabel = effectiveRole?.name ?: "Гість"

    val tokenStatusText = when {
        state.token.isNullOrBlank() -> "Токен відсутній"
        state.isTokenExpired -> "Прострочений (${state.token?.take(22)}...)"
        else -> "Bearer ${state.token?.take(24)}..."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Тест токена і ролі мікрогріду",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF28356E)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE3F5)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Роль: $roleLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2430)
                )
                Text(
                    text = "Токен: $tokenStatusText",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF394154)
                )
            }
        }

        Button(
            onClick = { authViewModel.loadProtectedMicrogridData() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF47568C)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Завантажити телеметрію")
        }

        if (isAdmin) {
            Button(
                onClick = { authViewModel.runAdminBalanceSwitch() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B4D6A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Керувати шиною балансування")
            }
        }

        state.protectedReport?.let { report ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF3F5FA)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = report.sectorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F2430)
                    )
                    Text(
                        text = "Генерація ВДЕ: ${report.generationKw} кВт | Навантаження: ${report.loadKw} кВт | АКБ: ${report.batterySocPercent}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1F2430)
                    )
                    Text(
                        text = report.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF394154)
                    )
                }
            }
        }

        state.adminActionMessage?.let { actionText ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE7EAF2)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = actionText,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF28356E)
                )
            }
        }

        val feedbackText = state.errorMessage ?: state.statusMessage
        if (!feedbackText.isNullOrBlank()) {
            Text(
                text = feedbackText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (state.errorMessage != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    Color(0xFF28356E)
                }
            )
        }

        OutlinedButton(
            onClick = onBackToMenu,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            Text("Назад до меню мікрогріду")
        }

        OutlinedButton(
            onClick = {
                authViewModel.simulateExpiredToken()
                onLogout()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            Text("Вийти з акаунта")
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}