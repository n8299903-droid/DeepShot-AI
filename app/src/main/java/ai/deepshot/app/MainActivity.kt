package ai.deepshot.app

import android.app.NotificationChannel
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Graphite = Color(0xFF17191C)
private val Panel = Color(0xFF24282D)
private val Amber = Color(0xFFFFB52E)
private val Orange = Color(0xFFFF7A24)
private val SoftWhite = Color(0xFFF4F4F2)
private val Muted = Color(0xFFA8ADB4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val channel = NotificationChannel("deepshot_answers", "DeepShot answers", android.app.NotificationManager.IMPORTANCE_DEFAULT)
        getSystemService(android.app.NotificationManager::class.java).createNotificationChannel(channel)
        setContent { DeepShotApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeepShotApp() {
    var photos by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var instruction by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf("short") }
    var showSettings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var apiKey by remember {
        mutableStateOf(runCatching { securePreferences(context).getString("api_key", "").orEmpty() }.getOrDefault(""))
    }
    var keyVisible by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Добавь фотографии, чтобы начать") }
    var history by remember { mutableStateOf(listOf<String>()) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { selected ->
        photos = (photos + selected).distinct().take(20)
        status = "Выбрано фотографий: ${photos.size}/20"
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Amber, secondary = Orange, background = Graphite, surface = Panel,
        onPrimary = Graphite, onBackground = SoftWhite, onSurface = SoftWhite
    )) {
        Scaffold(
            containerColor = Graphite,
            topBar = {
                TopAppBar(
                    title = { Column {
                        Text("DeepShot AI", fontWeight = FontWeight.Bold, color = SoftWhite)
                        Text("PHOTO INTELLIGENCE", style = MaterialTheme.typography.labelSmall, color = Muted)
                    } },
                    actions = {
                        IconButton(onClick = { showHistory = !showHistory }) { Icon(Icons.Default.History, "История", tint = SoftWhite) }
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Настройки", tint = SoftWhite) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Graphite)
                )
            }
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (showHistory) {
                    SectionTitle("История запросов")
                    if (history.isEmpty()) Text("Здесь появятся твои запросы и ответы.", color = Muted)
                    history.forEach { Text(it, color = SoftWhite, modifier = Modifier.fillMaxWidth().padding(10.dp)) }
                    OutlinedButton(onClick = { history = emptyList() }) { Text("Очистить историю") }
                } else {
                    Text("АНАЛИЗ ФОТОГРАФИЙ", color = Amber, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("Загрузи снимки и выбери формат ответа.", color = Muted)
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Фотографии", color = SoftWhite, fontWeight = FontWeight.SemiBold)
                                    Text("${photos.size} из 20", color = Muted, style = MaterialTheme.typography.bodySmall)
                                }
                                FilledTonalButton(
                                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Amber, contentColor = Graphite)
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Добавить")
                                }
                            }
                            if (photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(photos) { index, _ ->
                                    AssistChip(onClick = { photos = photos.filterIndexed { i, _ -> i != index } },
                                        label = { Text("Фото ${index + 1}  ×") })
                                }
                            }
                        }
                    }
                    SectionTitle("Формат ответа")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModeButton("Без решения", "short", selectedMode) { selectedMode = it }
                        ModeButton("С решением", "full", selectedMode) { selectedMode = it }
                    }
                    SectionTitle("Дополнительная инструкция")
                    OutlinedTextField(
                        value = instruction, onValueChange = { instruction = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Например: реши только второе задание") },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Amber, unfocusedBorderColor = Muted,
                            focusedTextColor = SoftWhite, unfocusedTextColor = SoftWhite
                        )
                    )
                    Button(
                        onClick = {
                            status = when {
                                photos.isEmpty() -> "Сначала добавь хотя бы одну фотографию."
                                apiKey.isBlank() -> "Добавь API-ключ в настройках."
                                else -> "API-ключ сохранён. Подключение анализа будет доступно после настройки API провайдера."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Graphite),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Отправить на анализ", fontWeight = FontWeight.Bold) }
                    Text(status, color = Muted, style = MaterialTheme.typography.bodySmall)
                    Text("Не публикуй API-ключ в GitHub.", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (showSettings) AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Panel,
            title = { Text("Настройки API", color = SoftWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Для подключения достаточно одного ключа. Остальные параметры приложение задаёт самостоятельно.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it.trim() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("API-ключ") },
                        placeholder = { Text("Вставь API-ключ") },
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (keyVisible) "Скрыть ключ" else "Показать ключ",
                                    tint = Muted)
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Amber, unfocusedBorderColor = Muted,
                            focusedTextColor = SoftWhite, unfocusedTextColor = SoftWhite,
                            cursorColor = Amber
                        )
                    )
                    Text("Ключ хранится в зашифрованном виде на этом устройстве и не добавляется в GitHub.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { securePreferences(context).edit().putString("api_key", apiKey.trim()).apply() }
                        .onSuccess { status = if (apiKey.isBlank()) "API-ключ удалён." else "API-ключ сохранён на устройстве." }
                        .onFailure { status = "Не удалось безопасно сохранить ключ. Попробуй ещё раз." }
                    showSettings = false
                }) { Text("Сохранить", color = Amber) }
            }
        )
    }
}

@Composable
private fun SectionTitle(value: String) {
    Text(value, color = SoftWhite, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun RowScope.ModeButton(label: String, value: String, selected: String, onSelect: (String) -> Unit) {
    val active = selected == value
    Button(
        onClick = { onSelect(value) },
        modifier = Modifier.weight(1f).height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (active) Amber else Panel, contentColor = if (active) Graphite else SoftWhite),
        shape = RoundedCornerShape(12.dp)
    ) { Text(label, fontWeight = FontWeight.SemiBold) }
}


private fun securePreferences(context: Context) =
    EncryptedSharedPreferences.create(
        context,
        "deepshot_secure_settings",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
