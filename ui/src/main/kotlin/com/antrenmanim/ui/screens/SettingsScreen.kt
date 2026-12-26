package com.antrenmanim.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.antrenmanim.data.settings.AppSettings
import com.antrenmanim.ui.animation.PressScaleButton
import com.antrenmanim.ui.animation.PressScaleOutlinedButton
import com.antrenmanim.ui.components.NeonBadge
import com.antrenmanim.ui.components.SectionHeaderRow
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii

@Composable
fun SettingsScreen(
    settings: AppSettings,
    nanoStatusText: String = "Kontrol ediliyor...",
    hasCloudApiKey: Boolean = false,
    maskedApiKey: String = "",
    mineruTestStatus: String? = null,
    onTestMinerUServer: (String) -> Unit = {},
    onSaveCloudApiKey: (String) -> Unit = {},
    onClearCloudApiKey: () -> Unit = {},
    onUpdateSettings: (AppSettings) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onBack: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var mineruUrlInput by remember { mutableStateOf(settings.mineruServerUrl) }
    var showConsentDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.mineruServerUrl) {
        if (mineruUrlInput.isBlank() && settings.mineruServerUrl.isNotBlank()) {
            mineruUrlInput = settings.mineruServerUrl
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri", tint = GymColors.TextPrimary)
                }
                Text("Ayarlar", style = MaterialTheme.typography.headlineMedium, color = GymColors.TextPrimary)
            }

            Surface(
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderRow(title = "Zamanlayıcı & Geri Bildirim")
                    SettingSwitchRow("Ses Efektleri", "Son 3 saniye ve bitiş bip sesi", settings.soundEnabled) {
                        onUpdateSettings(settings.copy(soundEnabled = it))
                    }
                    SettingSwitchRow("Titreşim / Haptic", "Son 10 saniye her saniye ve bitişte titreşim", settings.vibrationEnabled) {
                        onUpdateSettings(settings.copy(vibrationEnabled = it))
                    }
                    SettingSwitchRow("Türkçe Sesli Anons (TTS)", "\"Dinlenme bitti, sıradaki...\" anonsu", settings.ttsEnabled) {
                        onUpdateSettings(settings.copy(ttsEnabled = it))
                    }
                    SettingSwitchRow("Ekranı Açık Tut", "Antrenman modundayken ekran kapanmaz", settings.keepScreenOn) {
                        onUpdateSettings(settings.copy(keepScreenOn = it))
                    }

                    Spacer(Modifier.size(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Varsayılan Dinlenme", style = MaterialTheme.typography.titleMedium, color = GymColors.TextPrimary)
                        Text("${settings.defaultRestSeconds} sn", style = MaterialTheme.typography.labelLarge, color = GymColors.NeonLime)
                    }
                    Slider(
                        value = settings.defaultRestSeconds.toFloat(),
                        onValueChange = { onUpdateSettings(settings.copy(defaultRestSeconds = (it / 5f).toInt() * 5)) },
                        valueRange = 30f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = GymColors.NeonLime,
                            activeTrackColor = GymColors.NeonLime,
                            inactiveTrackColor = GymColors.SurfaceHighlight
                        )
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderRow(title = "Görsel & Performans")
                    SettingSwitchRow(
                        "AGSL Neon Shader",
                        "Yavaş akan degrade arka plan (API 33+)",
                        settings.shaderEnabled
                    ) { onUpdateSettings(settings.copy(shaderEnabled = it)) }
                    SettingSwitchRow(
                        "Animasyonları Azalt",
                        "Düşük performans veya erişilebilirlik için sadeleştirir",
                        settings.reduceMotion
                    ) { onUpdateSettings(settings.copy(reduceMotion = it)) }
                }
            }

            Surface(
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.ElectricCyan.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GymColors.ElectricCyan, modifier = Modifier.size(18.dp))
                            Text("Hibrit AI PDF Analizi", style = MaterialTheme.typography.titleLarge, color = GymColors.TextPrimary)
                        }
                        NeonBadge(text = "Opsiyonel", color = GymColors.ElectricCyan)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cihaz İçi Gemini Nano", style = MaterialTheme.typography.bodyLarge, color = GymColors.TextPrimary)
                        Text(nanoStatusText, style = MaterialTheme.typography.labelSmall, color = GymColors.ElectricCyan)
                    }

                    SettingSwitchRow(
                        "Bulut AI Analizi (Gemini)",
                        "Varsayılan kapalıdır. Yalnızca düşük güvenli PDF satırları gönderilir.",
                        settings.cloudAiEnabled
                    ) { enabled ->
                        if (enabled && !settings.cloudAiConsentAccepted) {
                            showConsentDialog = true
                        } else {
                            onUpdateSettings(settings.copy(cloudAiEnabled = enabled))
                        }
                    }

                    if (hasCloudApiKey) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Kayıtlı anahtar (şifreli): $maskedApiKey",
                                style = MaterialTheme.typography.labelMedium,
                                color = GymColors.SuccessGreen
                            )
                            IconButton(onClick = onClearCloudApiKey) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Anahtarı Sil", tint = GymColors.NeonRed)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Gemini API Anahtarı") },
                        placeholder = { Text("Kendi anahtarınızı girin (şifreli saklanır)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(GymRadii.Button)
                    )
                    PressScaleOutlinedButton(
                        onClick = {
                            if (apiKeyInput.isNotBlank()) {
                                onSaveCloudApiKey(apiKeyInput.trim())
                                apiKeyInput = ""
                                if (!settings.cloudAiEnabled && !settings.cloudAiConsentAccepted) {
                                    showConsentDialog = true
                                }
                            }
                        },
                        enabled = apiKeyInput.isNotBlank(),
                        reduceMotion = settings.reduceMotion,
                        borderColor = GymColors.NeonLime,
                        contentColor = GymColors.NeonLime,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Text("Anahtarı Şifreli Kaydet")
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Lan, contentDescription = null, tint = GymColors.ElectricCyan, modifier = Modifier.size(18.dp))
                            Text("MinerU Yerel Sunucu", style = MaterialTheme.typography.titleLarge, color = GymColors.TextPrimary)
                        }
                        NeonBadge(text = "Yerel Wi-Fi", color = GymColors.ElectricCyan)
                    }

                    SettingSwitchRow(
                        "Aynı Wi-Fi'de MinerU Kullan",
                        "Varsayılan kapalıdır. PDF yüklerken Mac'teki yerel FastAPI sunucusunu dener, ulaşılamazsa cihaz içi analiz çalışır.",
                        settings.mineruServerEnabled
                    ) {
                        onUpdateSettings(
                            settings.copy(
                                mineruServerEnabled = it,
                                mineruServerUrl = mineruUrlInput.trim()
                            )
                        )
                    }

                    OutlinedTextField(
                        value = mineruUrlInput,
                        onValueChange = { mineruUrlInput = it },
                        label = { Text("Sunucu Adresi") },
                        placeholder = { Text("http://192.168.1.20:8766") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(GymRadii.Button)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PressScaleOutlinedButton(
                            onClick = {
                                onUpdateSettings(settings.copy(mineruServerUrl = mineruUrlInput.trim()))
                            },
                            enabled = mineruUrlInput.isNotBlank(),
                            reduceMotion = settings.reduceMotion,
                            borderColor = GymColors.ElectricCyan,
                            contentColor = GymColors.ElectricCyan,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            Text("Kaydet", maxLines = 1)
                        }

                        PressScaleButton(
                            onClick = {
                                val trimmed = mineruUrlInput.trim()
                                onUpdateSettings(settings.copy(mineruServerUrl = trimmed))
                                onTestMinerUServer(trimmed)
                            },
                            enabled = mineruUrlInput.isNotBlank(),
                            reduceMotion = settings.reduceMotion,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            Text("Test Et", maxLines = 1)
                        }
                    }

                    if (!mineruTestStatus.isNullOrBlank()) {
                        Text(
                            text = mineruTestStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (mineruTestStatus.startsWith("Bağlantı başarılı")) GymColors.SuccessGreen else GymColors.AmberWarning
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeaderRow(title = "Yedekleme (JSON)")
                    Text(
                        "Tüm programlar, geçmiş antrenmanlar ve ayarlar cihazınızda JSON olarak dışa veya içe aktarılabilir.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymColors.TextSecondary
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PressScaleOutlinedButton(
                            onClick = onImportJson,
                            reduceMotion = settings.reduceMotion,
                            borderColor = GymColors.ElectricCyan,
                            contentColor = GymColors.ElectricCyan,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("İçe Aktar")
                        }
                        PressScaleButton(
                            onClick = onExportJson,
                            reduceMotion = settings.reduceMotion,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dışa Aktar")
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.SurfaceElevated.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = GymColors.ElectricCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Gizlilik: Bulut AI varsayılan kapalıdır; açmadığınız sürece PDF metni cihaz dışına çıkmaz. API anahtarı EncryptedSharedPreferences / Android Keystore ile saklanır, loglanmaz ve JSON yedeğine dahil edilmez. Not: Rive ikili (.riv) dosyası üretilemediği için etkileşimli maskot Compose Canvas ile gerçeklenmiştir.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymColors.TextSecondary
                    )
                }
            }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            containerColor = GymColors.SurfaceElevated,
            title = { Text("Bulut AI Veri Onayı") },
            text = {
                Text("Bulut analizi açıldığında, düşük güvenli veya ayrıştırılamayan PDF metinleri analiz için Google Gemini API'ye gönderilecektir. Onaylıyor musunuz?")
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsentDialog = false
                    onUpdateSettings(settings.copy(cloudAiConsentAccepted = true, cloudAiEnabled = true))
                }) {
                    Text("Onayla ve Aç", color = GymColors.NeonLime)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text("Vazgeç", color = GymColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = GymColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = GymColors.OnNeon,
                checkedTrackColor = GymColors.NeonLime,
                uncheckedTrackColor = GymColors.SurfaceHighlight
            )
        )
    }
}
