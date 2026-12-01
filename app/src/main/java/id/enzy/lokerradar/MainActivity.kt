package id.enzy.lokerradar

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import id.enzy.lokerradar.data.AppDatabase
import id.enzy.lokerradar.data.BackupService
import id.enzy.lokerradar.data.JobEntity
import id.enzy.lokerradar.data.SecurePreferences
import id.enzy.lokerradar.search.SearchCoordinator
import id.enzy.lokerradar.util.ContentReader
import id.enzy.lokerradar.worker.ScanScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private enum class AppScreen(val label: String) {
    DASHBOARD("Beranda"), EXPLORE("Jelajahi"), SAVED("Tersimpan"), APPLICATIONS("Lamaran"), DISCOVERY("Discovery"), SETTINGS("Pengaturan")
}

object IncomingShare {
    val payload = MutableSharedFlow<String>(extraBufferCapacity = 1)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShare(intent)
        setContent { LokerRadarApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { IncomingShare.payload.tryEmit(it) }
        }
    }
}

@Composable
private fun LokerRadarTheme(dark: Boolean, content: @Composable () -> Unit) {
    val light = lightColorScheme(
        primary = Color(0xFF123B5D), onPrimary = Color.White,
        secondary = Color(0xFF0F766E), onSecondary = Color.White,
        tertiary = Color(0xFFB45309), background = Color(0xFFF5F8FB),
        surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE8EEF3)
    )
    val darkScheme = darkColorScheme(
        primary = Color(0xFF8BC5E8), onPrimary = Color(0xFF07314D),
        secondary = Color(0xFF74D2C4), onSecondary = Color(0xFF003731),
        tertiary = Color(0xFFF5BD76), background = Color(0xFF101820),
        surface = Color(0xFF17232D), surfaceVariant = Color(0xFF293A48)
    )
    MaterialTheme(colorScheme = if (dark) darkScheme else light, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LokerRadarApp() {
    val context = LocalContext.current
    val database = remember { AppDatabase.get(context) }
    val dao = remember { database.jobDao() }
    val logDao = remember { database.scanLogDao() }
    val preferences = remember { SecurePreferences(context) }
    val coordinator = remember { SearchCoordinator(context) }
    val scope = rememberCoroutineScope()
    val allJobs by dao.observeAll().collectAsState(initial = emptyList())
    val savedJobs by dao.observeSaved().collectAsState(initial = emptyList())
    val applications by dao.observeApplications().collectAsState(initial = emptyList())
    val logs by logDao.observeLatest().collectAsState(initial = emptyList())
    val totalCount by dao.observeCount().collectAsState(initial = 0)
    val newCount by dao.observeNewCount(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000).collectAsState(initial = 0)

    var screen by remember { mutableStateOf(AppScreen.DASHBOARD) }
    var selectedJob by remember { mutableStateOf<JobEntity?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var isDark by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf("system") }
    var apiKeyReady by remember { mutableStateOf(false) }
    var gpsLocationUpdate by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val outcome = runCatching { ContentReader.readImage(context, uri) }
            outcome.onSuccess { text ->
                val imported = coordinator.importSharedText(text, "OCR poster")
                message = if (imported != null) "Teks poster berhasil diimpor. Periksa kembali hasil ekstraksinya." else "Teks poster belum dikenali sebagai lowongan."
            }.onFailure { message = "OCR gagal: ${it.message}" }
        }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val outcome = runCatching { ContentReader.readPdf(context, uri) }
            outcome.onSuccess { text ->
                val imported = coordinator.importSharedText(text, "OCR PDF")
                message = if (imported != null) "PDF diproses (maksimal 6 halaman awal). Periksa kembali hasilnya." else "Belum ditemukan teks lowongan di PDF."
            }.onFailure { message = "Pembacaan PDF gagal: ${it.message}" }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val result = runCatching { BackupService.export(context, uri, dao) }
            message = result.fold({ "Backup berhasil: ${it} lowongan diekspor." }, { "Backup gagal: ${it.message}" })
        }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val result = runCatching { BackupService.restore(context, uri, dao) }
            message = result.fold({ "Restore selesai: ${it} data diproses." }, { "Restore gagal: ${it.message}" })
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch {
                val result = runCatching {
                    val fused = LocationServices.getFusedLocationProviderClient(context)
                    val current = fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
                        ?: fused.lastLocation.await()
                        ?: throw IllegalStateException("Lokasi belum tersedia. Aktifkan lokasi perangkat dan coba lagi.")
                    val place = withContext(Dispatchers.IO) {
                        @Suppress("DEPRECATION")
                        Geocoder(context, Locale("id", "ID")).getFromLocation(current.latitude, current.longitude, 1)?.firstOrNull()
                    }
                    place?.let { address ->
                        listOfNotNull(address.subAdminArea ?: address.locality, address.adminArea, address.countryName)
                            .distinct().joinToString(", ")
                    }?.takeIf { it.isNotBlank() } ?: "${current.latitude}, ${current.longitude}"
                }
                result.onSuccess { place -> preferences.setLocation(place); gpsLocationUpdate = place; message = "Lokasi GPS disetel: $place." }
                    .onFailure { message = it.message ?: "Gagal membaca lokasi." }
            }
        } else message = "Izin lokasi tidak diberikan; gunakan lokasi manual."
    }

    LaunchedEffect(Unit) {
        val chosenTheme = preferences.getTheme()
        themeMode = chosenTheme
        isDark = when (chosenTheme) {
            "dark" -> true
            "light" -> false
            else -> context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        apiKeyReady = preferences.getApiKey().isNotBlank()
        ScanScheduler.schedule(context, preferences.getInterval())
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        IncomingShare.payload.collect { content ->
            val imported = coordinator.importSharedText(content)
            message = if (imported != null) "Konten yang dibagikan berhasil disimpan. Verifikasi detail lowongannya." else "Konten dibagikan, tetapi belum bisa dikenali."
            screen = AppScreen.EXPLORE
        }
    }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            message = null
        }
    }

    LokerRadarTheme(isDark) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("LokerRadar", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Your Personal Job Discovery Engine", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = {
                        TextButton(onClick = { screen = AppScreen.DISCOVERY }) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(4.dp)); Text("Sumber")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    listOf(
                        AppScreen.DASHBOARD to Icons.Filled.Home,
                        AppScreen.EXPLORE to Icons.Filled.Search,
                        AppScreen.SAVED to Icons.Filled.Bookmark,
                        AppScreen.APPLICATIONS to Icons.Filled.Work,
                        AppScreen.DISCOVERY to Icons.Filled.Search,
                        AppScreen.SETTINGS to Icons.Filled.Settings
                    ).forEach { (target, icon) ->
                        NavigationBarItem(
                            selected = screen == target,
                            onClick = { screen = target },
                            icon = { Icon(icon, contentDescription = target.label) },
                            label = { Text(target.label, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (screen) {
                    AppScreen.DASHBOARD -> DashboardScreen(
                        allJobs = allJobs, totalCount = totalCount, newCount = newCount,
                        apiKeyReady = apiKeyReady, isScanning = isScanning,
                        onSearch = {
                            scope.launch {
                                isScanning = true
                                val result = runCatching { coordinator.runSearch() }
                                isScanning = false
                                message = result.fold(
                                    { "Pencarian selesai: ${it.newJobs} lowongan baru, ${it.mergedJobs} duplikat digabungkan. ${it.errors.size} sumber/kueri gagal." },
                                    { it.message ?: "Pencarian gagal." }
                                )
                            }
                        },
                        onSettings = { screen = AppScreen.SETTINGS },
                        onOpenJob = { selectedJob = it },
                        onImportImage = { imagePicker.launch("image/*") },
                        onImportPdf = { pdfPicker.launch("application/pdf") }
                    )
                    AppScreen.EXPLORE -> ExploreScreen(allJobs, onOpenJob = { selectedJob = it })
                    AppScreen.SAVED -> JobListScreen("Lowongan tersimpan", savedJobs, "Belum ada lowongan tersimpan.", onOpenJob = { selectedJob = it })
                    AppScreen.APPLICATIONS -> ApplicationsScreen(applications, onOpenJob = { selectedJob = it }, onSetStatus = { id, status -> scope.launch { dao.setApplicationStatus(id, status) } })
                    AppScreen.DISCOVERY -> DiscoveryScreen(logs, allJobs.size, onImportImage = { imagePicker.launch("image/*") }, onImportPdf = { pdfPicker.launch("application/pdf") }, onSearchNow = { ScanScheduler.runNow(context); message = "Pencarian dimasukkan ke antrean WorkManager." })
                    AppScreen.SETTINGS -> SettingsScreen(
                        preferences = preferences,
                        apiKeyReady = apiKeyReady,
                        currentTheme = themeMode,
                        onSavedKey = { apiKeyReady = it },
                        onThemeChanged = { mode ->
                            themeMode = mode
                            isDark = when (mode) {
                                "dark" -> true
                                "light" -> false
                                else -> context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
                            }
                        },
                        onExport = { exportPicker.launch("lokerradar-backup.json") },
                        onRestore = { restorePicker.launch(arrayOf("application/json", "text/*")) },
                        onUseGps = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                scope.launch {
                                    val found = runCatching {
                                        val fused = LocationServices.getFusedLocationProviderClient(context)
                                        val current = fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
                                            ?: fused.lastLocation.await()
                                            ?: throw IllegalStateException("Lokasi belum tersedia. Aktifkan lokasi perangkat dan coba lagi.")
                                        val place = withContext(Dispatchers.IO) {
                                            @Suppress("DEPRECATION")
                                            Geocoder(context, Locale("id", "ID")).getFromLocation(current.latitude, current.longitude, 1)?.firstOrNull()
                                        }
                                        place?.let { address ->
                                            listOfNotNull(address.subAdminArea ?: address.locality, address.adminArea, address.countryName)
                                                .distinct().joinToString(", ")
                                        }?.takeIf { it.isNotBlank() } ?: "${current.latitude}, ${current.longitude}"
                                    }
                                    found.onSuccess { place ->
                                        preferences.setLocation(place)
                                        message = "Lokasi GPS disetel: $place. Kamu masih bisa mengubahnya secara manual."
                                        gpsLocationUpdate = place
                                    }.onFailure { message = it.message ?: "Gagal membaca lokasi." }
                                }
                            } else locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        gpsLocationUpdate = gpsLocationUpdate,
                        onMessage = { message = it }
                    )
                }
            }
        }
        selectedJob?.let { job ->
            JobDetailDialog(
                job = job,
                onDismiss = { selectedJob = null },
                onToggleSaved = { scope.launch { dao.setSaved(job.id, !job.isSaved) }; selectedJob = job.copy(isSaved = !job.isSaved) },
                onSetStatus = { status -> scope.launch { dao.setApplicationStatus(job.id, status) }; selectedJob = job.copy(applicationStatus = status) },
                onOpenUrl = { url ->
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            .onFailure { message = "Tautan tidak dapat dibuka." }
                    } else message = "Tautan sumber tidak tersedia."
                }
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    allJobs: List<JobEntity>, totalCount: Int, newCount: Int, apiKeyReady: Boolean,
    isScanning: Boolean, onSearch: () -> Unit, onSettings: () -> Unit,
    onOpenJob: (JobEntity) -> Unit, onImportImage: () -> Unit, onImportPdf: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Temukan peluang kerja lebih dekat.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Prioritas pencarian: Kabupaten Jeneponto dan sekitarnya.", color = Color(0xFFD9E7F1), fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp)); Text("Jeneponto · Sulawesi Selatan", color = Color.White, fontSize = 12.sp)
                    }
                    Button(onClick = onSearch, enabled = !isScanning, modifier = Modifier.fillMaxWidth()) {
                        if (isScanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp)); Text(if (isScanning) "Sedang mencari..." else "Cari Sekarang")
                    }
                }
            }
        }
        if (!apiKeyReady) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Aktifkan pencarian otomatis", fontWeight = FontWeight.Bold)
                        Text("Tambahkan API key Tavily gratis di Pengaturan. Impor tautan, poster, dan PDF tetap dapat digunakan tanpa API key.", fontSize = 13.sp)
                        TextButton(onClick = onSettings) { Text("Buka Pengaturan") }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Tersimpan di perangkat", totalCount.toString(), Modifier.weight(1f))
                MetricCard("Ditemukan 7 hari", newCount.toString(), Modifier.weight(1f))
            }
        }
        item {
            Text("Impor konten", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImportImage, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Image, null); Spacer(Modifier.width(5.dp)); Text("Poster")
                }
                OutlinedButton(onClick = onImportPdf, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Description, null); Spacer(Modifier.width(5.dp)); Text("PDF")
                }
            }
        }
        item { Text("Lowongan terbaru", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        if (allJobs.isEmpty()) {
            item { EmptyState("Belum ada lowongan", "Mulai pencarian atau bagikan tautan lowongan ke LokerRadar.") }
        } else {
            items(allJobs.take(6), key = { it.id }) { JobCard(it, onClick = { onOpenJob(it) }) }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExploreScreen(jobs: List<JobEntity>, onOpenJob: (JobEntity) -> Unit) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Semua") }
    val categories = listOf("Semua", "Administrasi", "Perkantoran", "BUMN", "IT / Komputer", "Keuangan", "Customer Service", "Lainnya")
    val filtered = jobs.filter { job ->
        val matchesQuery = query.isBlank() || listOf(job.title, job.company, job.description, job.location, job.category)
            .any { it.contains(query, ignoreCase = true) }
        val matchesCategory = category == "Semua" || job.category == category
        matchesQuery && matchesCategory
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Cari posisi, perusahaan, lokasi...") }, leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true, shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(categories) { item ->
                FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item, fontSize = 11.sp) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("${filtered.size} hasil", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            if (filtered.isEmpty()) item { EmptyState("Tidak ada hasil", "Ubah kata kunci atau kategori, atau jalankan pencarian baru.") }
            items(filtered, key = { it.id }) { JobCard(it, onClick = { onOpenJob(it) }) }
        }
    }
}

@Composable
private fun JobListScreen(title: String, jobs: List<JobEntity>, emptyText: String, onOpenJob: (JobEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (jobs.isEmpty()) item { EmptyState("Belum ada data", emptyText) }
            items(jobs, key = { it.id }) { JobCard(it, onClick = { onOpenJob(it) }) }
        }
    }
}

@Composable
private fun ApplicationsScreen(
    jobs: List<JobEntity>, onOpenJob: (JobEntity) -> Unit, onSetStatus: (String, String) -> Unit
) {
    val statuses = listOf("Dilamar", "Seleksi", "Wawancara", "Diterima", "Ditolak")
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Pelacakan lamaran", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (jobs.isEmpty()) item { EmptyState("Belum ada lamaran", "Buka detail lowongan dan ubah status setelah kamu mengirim lamaran.") }
            items(jobs, key = { it.id }) { job ->
                Column {
                    JobCard(job, onClick = { onOpenJob(job) })
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        items(statuses) { status ->
                            FilterChip(selected = job.applicationStatus == status, onClick = { onSetStatus(job.id, status) }, label = { Text(status, fontSize = 10.sp) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryScreen(
    logs: List<id.enzy.lokerradar.data.ScanLogEntity>, total: Int,
    onImportImage: () -> Unit, onImportPdf: () -> Unit, onSearchNow: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Discovery Center", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Cakupan pencarian, impor konten, dan diagnostik sumber.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        item {
            MetricCard("Lowongan di database lokal", total.toString(), Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSearchNow, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Refresh, null); Text("Jalankan") }
                OutlinedButton(onClick = onImportImage, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Image, null); Text("Poster") }
                OutlinedButton(onClick = onImportPdf, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Description, null); Text("PDF") }
            }
        }
        item { Text("Riwayat dan status sumber", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        if (logs.isEmpty()) item { EmptyState("Belum ada aktivitas", "Log pencarian dan impor akan muncul di sini.") }
        items(logs, key = { it.id }) { log ->
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.source, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(log.status, color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp)
                    }
                    Text(log.query, fontSize = 12.sp)
                    if (log.message.isNotBlank()) Text(log.message, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(log.createdAt)), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    preferences: SecurePreferences, apiKeyReady: Boolean, currentTheme: String,
    onSavedKey: (Boolean) -> Unit, onThemeChanged: (String) -> Unit,
    onExport: () -> Unit, onRestore: () -> Unit, onUseGps: () -> Unit,
    gpsLocationUpdate: String?, onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var apiKey by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Kabupaten Jeneponto, Sulawesi Selatan") }
    var interval by remember { mutableStateOf(6) }
    var radius by remember { mutableStateOf(50) }
    var showKey by remember { mutableStateOf(false) }
    var savedTheme by remember { mutableStateOf(currentTheme) }
    LaunchedEffect(Unit) {
        location = preferences.getLocation()
        interval = preferences.getInterval()
        radius = preferences.getRadius()
        savedTheme = preferences.getTheme()
    }
    LaunchedEffect(gpsLocationUpdate) {
        if (!gpsLocationUpdate.isNullOrBlank()) location = gpsLocationUpdate
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pengaturan", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mesin pencarian web", fontWeight = FontWeight.Bold)
                Text("Provider: Tavily Search API · paket gratis tersedia", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (apiKeyReady) "API key tersimpan terenkripsi di perangkat." else "API key belum diatur.", fontSize = 12.sp)
                OutlinedTextField(
                    value = apiKey, onValueChange = { apiKey = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("API key Tavily") }, placeholder = { Text("tvly-...") }, singleLine = true,
                    visualTransformation = if (showKey) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = showKey, onCheckedChange = { showKey = it })
                    Spacer(Modifier.width(6.dp)); Text("Tampilkan key", fontSize = 12.sp)
                }
                Button(onClick = {
                    scope.launch {
                        val provided = apiKey.isNotBlank()
                        if (!provided) {
                            onMessage("Masukkan API key terlebih dahulu. Gunakan tombol Hapus API key untuk menghapus key tersimpan.")
                            return@launch
                        }
                        preferences.saveApiKey(apiKey)
                        onSavedKey(true)
                        apiKey = ""
                        onMessage("API key disimpan.")
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Simpan API key") }
                TextButton(onClick = { scope.launch { preferences.saveApiKey(""); onSavedKey(false); apiKey = ""; onMessage("API key dihapus dari perangkat.") } }) { Text("Hapus API key") }
                Text("Kunci disimpan dengan Android Keystore. Karena pencarian dilakukan langsung dari perangkat, key tetap dapat diekstrak oleh pihak yang menguasai perangkat atau APK.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Lokasi pencarian", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = location, onValueChange = { location = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Lokasi manual") }, singleLine = true)
                OutlinedButton(onClick = onUseGps, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.LocationOn, null); Spacer(Modifier.width(6.dp)); Text("Gunakan lokasi GPS perangkat")
                }
                Text("Radius pencarian (petunjuk kueri, bukan radius geospasial akurat)", fontSize = 12.sp)
                ChipChoices(listOf(10, 25, 50, 100, 0).map { if (it == 0) "Seluruh wilayah" else "$it km" }, selected = if (radius == 0) "Seluruh wilayah" else "$radius km") { choice ->
                    radius = if (choice == "Seluruh wilayah") 0 else choice.substringBefore(' ').toIntOrNull() ?: 50
                }
                Button(onClick = { scope.launch { preferences.setLocation(location); preferences.setRadius(radius); onMessage("Lokasi pencarian disimpan.") } }) { Text("Simpan lokasi") }
                Text("GPS tidak diaktifkan otomatis. Lokasi manual tetap menjadi acuan utama.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Jadwal pencarian", fontWeight = FontWeight.Bold)
                ChipChoices(listOf("3 jam", "6 jam", "12 jam", "24 jam"), selected = "$interval jam") { choice -> interval = choice.substringBefore(' ').toIntOrNull() ?: 6 }
                Button(onClick = { scope.launch { preferences.setInterval(interval); ScanScheduler.schedule(context, interval); onMessage("Jadwal otomatis diperbarui: setiap $interval jam (waktu eksekusi mengikuti Android).") } }) { Text("Simpan jadwal") }
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tampilan", fontWeight = FontWeight.Bold)
                ChipChoices(listOf("system" to "Sistem", "light" to "Terang", "dark" to "Gelap").map { it.second }, selected = when (savedTheme) { "light" -> "Terang"; "dark" -> "Gelap"; else -> "Sistem" }) { choice ->
                    savedTheme = when (choice) { "Terang" -> "light"; "Gelap" -> "dark"; else -> "system" }
                    onThemeChanged(savedTheme)
                    scope.launch { preferences.setTheme(savedTheme) }
                }
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup lokal", fontWeight = FontWeight.Bold)
                Text("Ekspor dan pulihkan data lowongan serta status lamaran dalam file JSON. API key tidak disertakan.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExport, modifier = Modifier.weight(1f)) { Text("Ekspor") }
                    OutlinedButton(onClick = onRestore, modifier = Modifier.weight(1f)) { Text("Restore") }
                }
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Privasi dan batasan", fontWeight = FontWeight.Bold)
                Text("Tanpa login, Firebase, VPS, atau backend pribadi. Pencarian hanya membaca hasil web publik yang disediakan provider dan tidak menerobos login/CAPTCHA/grup tertutup.", fontSize = 12.sp)
                Text("Tavily gratis menyediakan kuota bulanan; penggunaan dapat terhenti ketika kuota habis. Pengaturan API key tetap menjadi tanggung jawab pemilik akun.", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipChoices(options: List<String>, selected: String, onSelected: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { option -> FilterChip(selected = option == selected, onClick = { onSelected(option) }, label = { Text(option, fontSize = 11.sp) }) }
    }
}

@Composable
private fun JobCard(job: JobEntity, onClick: () -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(job.category, color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(job.trustLevel, fontSize = 10.sp, color = if (job.trustLevel == "Mencurigakan") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(job.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(job.company, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(4.dp)); Text(job.location, fontSize = 11.sp)
                Spacer(Modifier.width(12.dp)); Text(job.salary, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
            }
            Text(job.description.take(170).ifBlank { "Deskripsi belum tersedia." }, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(job.status, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Skor relevansi ${job.score}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun JobDetailDialog(
    job: JobEntity, onDismiss: () -> Unit, onToggleSaved: () -> Unit,
    onSetStatus: (String) -> Unit, onOpenUrl: (String) -> Unit
) {
    val statuses = listOf("Belum dilamar", "Dilamar", "Seleksi", "Wawancara", "Diterima", "Ditolak")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(job.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("${job.company} · ${job.category}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                Text("Lokasi: ${job.location}\nGaji: ${job.salary}\nDeadline: ${job.deadline}", fontSize = 12.sp)
                Divider()
                Text("Persyaratan", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(job.requirements, fontSize = 12.sp)
                Text("Deskripsi / konten sumber", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(job.description, fontSize = 12.sp)
                Divider()
                Text("Kepercayaan: ${job.trustLevel}", fontSize = 12.sp)
                Text("Status: ${job.status}", fontSize = 12.sp)
                Text("Status lamaran: ${job.applicationStatus}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                ChipChoices(statuses, job.applicationStatus, onSetStatus)
                Text("Sumber: ${job.sourceName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Tautan sumber: ${job.sourceUrls.ifBlank { "Tidak tersedia" }}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onOpenUrl(job.sourceUrl) }) {
                Icon(Icons.Filled.OpenInNew, null); Spacer(Modifier.width(4.dp)); Text("Buka sumber")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onToggleSaved) { Text(if (job.isSaved) "Hapus simpan" else "Simpan") }
                TextButton(onClick = onDismiss) { Text("Tutup") }
            }
        }
    )
}

@Composable
private fun EmptyState(title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.secondary)
        }
        Text(title, fontWeight = FontWeight.Bold)
        Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
