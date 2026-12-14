package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.PricingEngine
import com.example.domain.latinDigits
import com.example.domain.YerRoundingMode
import com.example.ui.TaseerahUiState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldPrice
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    uiState: TaseerahUiState,
    onUpdateRates: (Double, Double) -> Unit,
    onSetYerRounding: (YerRoundingMode) -> Unit,
    onUpdatePin: suspend (String, String) -> Boolean,
    vm: com.example.ui.TaseerahViewModel,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sarRateText by remember { mutableStateOf("") }
    var usdRateText by remember { mutableStateOf("") }

    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.settings) {
        sarRateText = PricingEngine.formatNumber(uiState.settings.sarToYerRate, true).replace(",", "")
        usdRateText = PricingEngine.formatNumber(uiState.settings.usdToYerRate, true).replace(",", "")

    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!com.example.BuildConfig.DEMO || com.example.BuildConfig.AI_PILOT) item {
            SettingsCard("الذكاء الاصطناعي", "قراءة صور الفواتير وملفات PDF", Icons.Filled.CloudQueue) {
                ReaderSettings(vm)
            }
        }
        // 1. Exchange Rates & YER Rounding
        item {
            SettingsCard(
                title = "أسعار الصرف والتقريب التلقائي",
                subtitle = "يؤثر الصرف الجديد على تكلفة الاستبدال والفواتير الجديدة فقط.",
                icon = Icons.Filled.CurrencyExchange
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sarRateText,
                        onValueChange = { sarRateText = it.latinDigits() },
                        label = { Text("السعودي (SAR ← YER)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sar_rate_input")
                    )
                    OutlinedTextField(
                        value = usdRateText,
                        onValueChange = { usdRateText = it.latinDigits() },
                        label = { Text("الدولار (USD ← YER)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("usd_rate_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        val sar = sarRateText.toDoubleOrNull()
                        val usd = usdRateText.toDoubleOrNull()
                        if (sar != null && sar > 0 && usd != null && usd > 0) {
                            onUpdateRates(sar, usd)
                        } else {
                            onNotify("يرجى إدخال أسعار صرف صحيحة أكبر من صفر")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrice),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_rates_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحديث أسعار الصرف فوراً", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "التقريب الافتراضي عند تعديل أسعار البيع جماعياً",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    YerRoundingMode.entries.forEach { mode ->
                        val selected = uiState.settings.yerRounding == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSetYerRounding(mode) },
                            label = {
                                Text(
                                    text = mode.arabicLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rounding_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 2. Backup & Export (Offline-First)
        item {
            SettingsCard(
                title = "النسخ الاحتياطي وتصدير الأسعار",
                subtitle = "جميع البيانات محفوظة محلياً وتعمل بدون إنترنت.",
                icon = Icons.Filled.Download
            ) {
                ExportPanel(vm, uiState, onNotify)
            }
        }

        // 3. Owner PIN Change
        item {
            SettingsCard(
                title = "حماية وضع المالك (رمز PIN)",
                subtitle = "استخدم رمزاً خاصاً من 4 إلى 8 أرقام قبل تسليم الجهاز للبائع.",
                icon = Icons.Filled.LockReset
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                currentPin = it
                                pinError = null
                            }
                        },
                        label = { Text("الرمز الحالي") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                newPin = it
                                pinError = null
                            }
                        },
                        label = { Text("الرمز الجديد (4+ أرقام)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pinError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = pinError!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            if (onUpdatePin(currentPin, newPin)) {
                                currentPin = ""
                                newPin = ""
                                pinError = null
                            } else {
                                pinError = "الرمز الحالي غير صحيح أو الرمز الجديد أقل من 4 أرقام"
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("change_pin_button")
                ) {
                    Text("تحديث الرمز السري", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!com.example.BuildConfig.DEMO) item {
            SettingsCard("مزامنة أسعار البيع", "يرى كل جهاز مصرّح له قائمة البيع فقط.", Icons.Filled.CloudQueue) {
                SyncPanel(vm.sync, uiState.sync, true)
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, DividerSubtle),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NavyPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
