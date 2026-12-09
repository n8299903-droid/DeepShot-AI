package ai.deepshot.app

import android.app.NotificationChannel
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.dnsoverhttps.DnsOverHttps
import java.util.concurrent.TimeUnit

private val Graphite = Color(0xFF17191C)
private val Panel = Color(0xFF24282D)
private val Amber = Color(0xFFFFB52E)
private val Orange = Color(0xFFFF7A24)
private val SoftWhite = Color(0xFFF4F4F2)
private val Muted = Color(0xFFA8ADB4)

private const val API_BASE_URL = "https://api.deepseek.com"
private const val PREFERRED_MODEL = "deepseek-flash"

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
    var photos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var instruction by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf("short") }
    var showSettings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apiKey by remember {
        mutableStateOf(runCatching { normalizeDeepSeekApiKey(securePreferences(context).getString("api_key", "").orEmpty()) }.getOrDefault(""))
    }
    var keyVisible by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Добавь фотографии, чтобы начать") }
    var answer by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(listOf<String>()) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { selected ->
        photos = (photos + selected).distinct().take(20)
        status = if (selected.size + photos.size > 20) "Для одного запроса можно выбрать до 20 фото. Лишние не добавлены." else "Выбрано фотографий: ${photos.size}/20"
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
                            if (photos.isEmpty()) {
                                status = "Сначала добавь хотя бы одну фотографию."
                            } else if (apiKey.isBlank()) {
                                status = "Добавь API-ключ в настройках."
                            } else {
                                scope.launch {
                                    isLoading = true
                                    answer = ""
                                    status = "Подготавливаю фотографии…"
                                    val result = runCatching {
                                        analyzePhotos(
                                            context, apiKey.trim(), photos, instruction, selectedMode,
                                            onProgress = { stage -> withContext(Dispatchers.Main) { status = stage } },
                                            onAnswer = { partial -> withContext(Dispatchers.Main) { answer = partial } }
                                        )
                                    }
                                    result.onSuccess { response ->
                                        answer = response
                                        status = "Готово. Ответ получен."
                                        history = (listOf(response) + history).take(30)
                                    }.onFailure { error ->
                                        val message = error.message ?: "Не удалось выполнить запрос."
                                        status = message
                                        answer = if (answer.isBlank()) "Не удалось получить ответ.\n\n$message"
                                            else "$answer\n\n$message"
                                    }
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Graphite),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Graphite)
                        else Text("Отправить на анализ", fontWeight = FontWeight.Bold)
                    }
                    Text(status, color = Muted, style = MaterialTheme.typography.bodySmall)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ОТВЕТ DEEPSHOT AI", color = Amber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            if (isLoading) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Amber)
                                    Text(status, color = Muted)
                                }
                            }
                            Text(
                                text = answer.ifBlank {
                                    if (isLoading) "Запрос выполняется. Ответ появится здесь автоматически."
                                    else "Здесь появится решение или ответ после анализа фотографии."
                                },
                                color = if (answer.isBlank()) Muted else SoftWhite
                            )
                        }
                    }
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
                    Text("Вставь API-ключ. Адрес сервера и выбор модели приложение настроит автоматически.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = normalizeDeepSeekApiKey(it) },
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
                    runCatching {
                        apiKey = normalizeDeepSeekApiKey(apiKey)
                        securePreferences(context).edit().putString("api_key", apiKey).apply()
                    }.onSuccess { status = if (apiKey.isBlank()) "API-ключ удалён." else "API-ключ сохранён на устройстве." }
                        .onFailure { status = "Не удалось безопасно сохранить ключ. Попробуй ещё раз." }
                    showSettings = false
                }) { Text("Сохранить", color = Amber) }
            }
        )
    }
}

private suspend fun analyzePhotos(
    context: Context,
    apiKey: String,
    photos: List<Uri>,
    instruction: String,
    mode: String,
    onProgress: suspend (String) -> Unit,
    onAnswer: suspend (String) -> Unit
): String = withContext(Dispatchers.IO) {
    onProgress("Подготавливаю запрос…")
    val prompt = buildString {
        append(if (mode == "full") {
            "Внимательно изучи все прикреплённые фотографии и реши задания подробно, пошагово. Объясни ход решения и выдели итоговый ответ."
        } else {
            "Внимательно изучи все прикреплённые фотографии и дай краткие и точные ответы на задания."
        })
        append(" Отвечай на русском языке, если пользователь явно не попросил другой язык.")
        append(" Не объявляй изображение нечитаемым без внимательного анализа. Рассмотри каждый участок, прочитай текст, формулы, варианты ответов и подписи. Если часть действительно неразборчива, назови конкретно её, но реши всё остальное. Не выдумывай данные.")
        if (instruction.isNotBlank()) append("\nДополнительная инструкция пользователя: ").append(instruction)
    }

    onProgress("Готовлю фотографии…")
    val parts = JSONArray().put(JSONObject().put("type", "text").put("text", prompt))
    photos.forEachIndexed { index, uri ->
        val data = imageAsDataUrl(context, uri)
        parts.put(
            JSONObject()
                .put("type", "image_url")
                .put("image_url", JSONObject().put("url", data).put("detail", "auto"))
        )
        onProgress("Подготовлено фото ${index + 1} из ${photos.size}.")
    }

    val messages = JSONArray()
        .put(JSONObject().put("role", "user").put("content", parts))
    val body = JSONObject()
        .put("model", "deepseek-flash")
        .put("messages", messages)
        .put("thinking", JSONObject().put("type", "disabled"))
        .put("max_tokens", if (mode == "full") 1800 else 700)

    onProgress("Отправляю фото напрямую в DeepSeek…")
    val raw = apiRequest(
        url = "$API_BASE_URL/chat/completions",
        apiKey = apiKey,
        method = "POST",
        body = body.toString(),
        readTimeoutMs = 120000
    )
    val root = JSONObject(raw)
    val content = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.opt("content")
    val result = when (content) {
        is String -> content.trim()
        is JSONArray -> buildString {
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                if (item.optString("type") == "text") append(item.optString("text"))
            }
        }.trim()
        else -> ""
    }
    if (result.isBlank()) throw IllegalStateException("DeepSeek вернул пустой ответ. Проверь, что ключ активен и на аккаунте есть баланс.")
    onAnswer(result)
    result
}

private val deepSeekHttpClient: OkHttpClient by lazy {
    val bootstrapClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val cloudflareDns = DnsOverHttps.Builder()
        .client(bootstrapClient)
        .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("1.1.1.1"),
            InetAddress.getByName("1.0.0.1")
        )
        .build()

    val googleDns = DnsOverHttps.Builder()
        .client(bootstrapClient)
        .url("https://dns.google/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("8.8.4.4")
        )
        .build()

    val automaticDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            try {
                return Dns.SYSTEM.lookup(hostname)
            } catch (systemError: UnknownHostException) {
                try {
                    return cloudflareDns.lookup(hostname)
                } catch (cloudflareError: Exception) {
                    try {
                        return googleDns.lookup(hostname)
                    } catch (googleError: Exception) {
                        systemError.addSuppressed(cloudflareError)
                        systemError.addSuppressed(googleError)
                        throw systemError
                    }
                }
            }
        }
    }

    OkHttpClient.Builder()
        .dns(automaticDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(150, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}

private fun apiRequest(url: String, apiKey: String, method: String, body: String? = null, readTimeoutMs: Int = 45000): String {
    val cleanApiKey = normalizeDeepSeekApiKey(apiKey)
    require(cleanApiKey.isNotBlank()) { "Сначала добавь API-ключ в настройках." }

    val requestBuilder = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $cleanApiKey")
        .header("Accept", "application/json")

    if (body != null) {
        requestBuilder.method(
            method,
            body.toRequestBody("application/json; charset=utf-8".toMediaType())
        )
    } else {
        requestBuilder.method(method, null)
    }

    try {
        deepSeekHttpClient.newBuilder()
            .readTimeout(readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .callTimeout((readTimeoutMs + 30000L), TimeUnit.MILLISECONDS)
            .build()
            .newCall(requestBuilder.build())
            .execute()
            .use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = runCatching {
                        val json = JSONObject(responseText)
                        json.optJSONObject("error")?.optString("message")
                            ?.takeIf { it.isNotBlank() }
                            ?: json.optString("message").takeIf { it.isNotBlank() }
                            ?: responseText.take(500)
                    }.getOrDefault(responseText.take(500))
                    val hint = when (response.code) {
                        401 -> "Ключ отклонён сервером (HTTP 401). Проверь API-ключ."
                        403 -> "Сервер запретил запрос (HTTP 403). Модель может быть не включена для ключа или недоступна на аккаунте."
                        404 -> "API-маршрут или модель не найдены (HTTP 404)."
                        429 -> "Превышен лимит запросов или квота (HTTP 429)."
                        else -> "Ошибка API: HTTP ${response.code}."
                    }
                    throw IllegalStateException("$hint\\nОтвет сервера: $detail")
                }
                return responseText
            }
    } catch (error: UnknownHostException) {
        throw IllegalStateException(
            "Не удалось автоматически найти сервер DeepSeek даже через резервные DNS Cloudflare и Google. Проверь доступность интернета или повтори попытку позже.",
            error
        )
    } catch (error: java.io.IOException) {
        throw IllegalStateException(
            "Не удалось связаться с DeepSeek: ${error.localizedMessage ?: "сетевая ошибка"}. Приложение уже попробовало системный DNS и резервные защищённые DNS.",
            error
        )
    }
}

private fun imageAsDataUrl(context: Context, uri: Uri): String {
    val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        ?: throw IllegalStateException("Не удалось открыть одно из выбранных фото.")
    val maxSide = 2048
    val scale = minOf(1f, maxSide.toFloat() / maxOf(source.width, source.height))
    val bitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1), true)
    } else source
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
    if (bitmap !== source) bitmap.recycle()
    source.recycle()
    return "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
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

private fun normalizeDeepSeekApiKey(raw: String): String {
    var key = raw
        .replace("\uFEFF", "")
        .replace("\u200B", "")
        .replace("\u200C", "")
        .replace("\u200D", "")
        .replace("\u2060", "")
        .trim()
        .removeSurrounding("\"")
        .removeSurrounding("'")
        .trim()

    if (key.startsWith("Authorization:", ignoreCase = true)) {
        key = key.substringAfter(":").trim()
    }
    if (key.startsWith("Bearer ", ignoreCase = true)) {
        key = key.substringAfter(" ").trim()
    }
    // API keys do not contain whitespace; remove line breaks/spaces accidentally copied with the key.
    return key.filterNot { it.isWhitespace() || it == '\uFEFF' || it == '\u200B' }
}

private fun securePreferences(context: Context) =
    EncryptedSharedPreferences.create(
        context,
        "deepshot_secure_settings",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
