package com.auragallery.app

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.ViewGroup
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.auragallery.app.data.BlurCandidate
import com.auragallery.app.data.CastDevice
import com.auragallery.app.data.CastDiscoveryManager
import com.auragallery.app.data.DuplicateGroup
import com.auragallery.app.data.FileClipboard
import com.auragallery.app.data.FileClipboardMode
import com.auragallery.app.data.FileOpsManager
import com.auragallery.app.data.LgTvCastHelper
import com.auragallery.app.data.LocalMediaStreamer
import com.auragallery.app.data.MediaAlbum
import com.auragallery.app.data.MediaItem
import com.auragallery.app.data.MediaMaintenance
import com.auragallery.app.data.MediaRepository
import com.auragallery.app.data.PrivacyUtils
import com.auragallery.app.data.TrashEntry
import com.auragallery.app.data.TrashManager
import com.auragallery.app.data.VaultEntry
import com.auragallery.app.data.VaultManager
import com.auragallery.app.ui.theme.AuraGalleryTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MediaFilter(val label: String) {
    ALL("Tudo"),
    PHOTOS("Fotos"),
    VIDEOS("Vídeos")
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuraGalleryTheme {
                AuraGalleryScreen()
            }
        }
    }
}

private fun requiredPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasAnyMediaPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    else -> ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) String.format(Locale.getDefault(), "%.2f MB", mb)
    else String.format(Locale.getDefault(), "%.0f KB", kb)
}

private fun formatDate(seconds: Long): String {
    if (seconds <= 0) return "—"
    val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(seconds * 1000L))
}

private fun recommendedCastMethod(device: CastDevice): String = when {
    device.protocol.contains("LG", true) || device.protocol.contains("webOS", true) || device.name.contains("LG", true) ->
        "Recomendado: LG webOS / DLNA + DIAL"
    device.protocol.contains("Chromecast", true) || device.protocol.contains("Google", true) ->
        "Recomendado: Link HTTP local / Cast do sistema"
    device.protocol.contains("AirPlay", true) ->
        "Recomendado: Espelhamento / Link HTTP local"
    else -> "Recomendado: DLNA / AVTransport"
}

private fun launchSmartTvCast(context: Context, item: MediaItem, targetDevice: CastDevice? = null) {
    val castIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(item.uri, item.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val label = if (targetDevice != null) "Transmitir para ${targetDevice.name}" else "Transmitir para Smart TV"
    runCatching {
        context.startActivity(Intent.createChooser(castIntent, label))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
        }.onFailure {
            Toast.makeText(context, "Nenhum aplicativo de transmissão disponível.", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun requestBiometricUnlock(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val canAuth = BiometricManager.from(activity)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
        onError("Biometria/credencial indisponível neste dispositivo.")
        return
    }
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errString.toString())
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Desbloquear Cofre Aura")
        .setSubtitle("Confirme sua biometria ou senha para acessar o Cofre")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
    prompt.authenticate(info)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuraGalleryScreen() {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val repository = remember { MediaRepository(context) }
    val vault = remember { VaultManager(context) }
    val trash = remember { TrashManager(context) }
    val castManager = remember { CastDiscoveryManager(context) }
    val streamer = remember { LocalMediaStreamer(context) }

    var hasPermission by remember { mutableStateOf(hasAnyMediaPermission(context)) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var mediaItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    // 0=Fotos, 1=Álbuns, 2=Cofre, 3=Limpeza, 4=Lixeira, 5=Ajustes
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedAlbum by remember { mutableStateOf<MediaAlbum?>(null) }
    var viewerItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(-1) }

    var gridColumns by remember { mutableIntStateOf(3) }
    var activeFilter by remember { mutableStateOf(MediaFilter.ALL) }

    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val selectionMode = selectedIds.isNotEmpty()
    var clipboard by remember { mutableStateOf<FileClipboard?>(null) }
    var showFolderDialog by remember { mutableStateOf<FileClipboardMode?>(null) }
    var targetFolderInput by remember { mutableStateOf("AuraGallery") }

    // Cofre: sempre exige biometria ao entrar na aba ou voltar do segundo plano
    var vaultUnlocked by remember { mutableStateOf(false) }
    var vaultEntries by remember { mutableStateOf<List<VaultEntry>>(emptyList()) }
    var activeVaultBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingVaultItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var showVaultModeDialog by remember { mutableStateOf(false) }

    // Lixeira (30 dias)
    var trashEntries by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }
    var restoreMissingFolderEntry by remember { mutableStateOf<TrashEntry?>(null) }
    var restoreFolderInput by remember { mutableStateOf("DCIM/Restaurados") }

    // Limpeza otimizada
    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var blurCandidates by remember { mutableStateOf<List<BlurCandidate>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var scanStatus by remember { mutableStateOf("") }
    var pendingCleanupIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCleanupSummaryDialog by remember { mutableStateOf(false) }

    // Transmissão
    var castTargetItem by remember { mutableStateOf<MediaItem?>(null) }
    var discoveredDevices by remember { mutableStateOf<List<CastDevice>>(emptyList()) }
    var castStatus by remember { mutableStateOf("Pronto para buscar na rede") }
    var isDiscoveringCast by remember { mutableStateOf(false) }
    var castErrorMessage by remember { mutableStateOf<String?>(null) }
    var manualTvIp by remember { mutableStateOf("") }

    var confirmExitOnHome by remember { mutableStateOf(true) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val albums = remember(mediaItems) { repository.groupByAlbum(mediaItems) }
    val filteredMedia = remember(mediaItems, searchQuery, activeFilter) {
        mediaItems.filter { item ->
            val matchesFilter = when (activeFilter) {
                MediaFilter.ALL -> true
                MediaFilter.PHOTOS -> !item.isVideo
                MediaFilter.VIDEOS -> item.isVideo
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.displayName.contains(searchQuery, ignoreCase = true) ||
                item.bucketName.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val reloadMedia: () -> Unit = {
        scope.launch {
            isLoading = true
            mediaItems = repository.loadAllMedia()
            isLoading = false
        }
    }

    val refreshVault: () -> Unit = {
        scope.launch { vaultEntries = vault.listEntries() }
    }

    val refreshTrash: () -> Unit = {
        scope.launch { trashEntries = trash.listEntriesAndPurgeExpired() }
    }

    val startCastDiscovery: () -> Unit = {
        isDiscoveringCast = true
        discoveredDevices = emptyList()
        castManager.startDiscovery(
            onDevicesUpdated = { devices -> discoveredDevices = devices },
            onStatusChanged = { msg -> castStatus = msg }
        )
        scope.launch {
            val withSsdp = castManager.probeSsdpDevices(discoveredDevices)
            val lgDevices = LgTvCastHelper.discoverLgTvs()
            val merged = linkedMapOf<String, CastDevice>()
            (withSsdp + lgDevices).forEach { merged["${it.host}:${it.name}"] = it }
            val finalList = merged.values.toList()
            discoveredDevices = finalList
            isDiscoveringCast = false
            castStatus = if (finalList.isEmpty()) {
                "Nenhum dispositivo encontrado. Use IP manual, link HTTP local ou espelhamento."
            } else {
                "${finalList.size} dispositivo(s) encontrado(s) na rede."
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            castManager.stopDiscovery()
            streamer.stop()
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewerStartIndex = -1
            selectedAlbum = null
            selectedIds = emptySet()
            pendingCleanupIds = emptySet()
            showCleanupSummaryDialog = false
            reloadMedia()
            refreshTrash()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val granted = hasAnyMediaPermission(context)
        hasPermission = granted
        if (!granted) permissionDeniedOnce = true
    }

    val moveItemsToTrashAndDelete: (List<MediaItem>) -> Unit = { targets ->
        scope.launch {
            var moved = 0
            val movedUris = mutableListOf<Uri>()
            targets.forEach { item ->
                if (trash.moveToTrash(item)) {
                    moved++
                    movedUris.add(item.uri)
                }
            }
            refreshTrash()
            if (movedUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intentSender = MediaStore.createDeleteRequest(context.contentResolver, movedUris).intentSender
                deleteLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            } else {
                Toast.makeText(context, "$moved item(ns) enviado(s) para a Lixeira (30 dias).", Toast.LENGTH_LONG).show()
                selectedIds = emptySet()
                reloadMedia()
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            castTargetItem != null -> { castManager.stopDiscovery(); castTargetItem = null }
            activeVaultBytes != null -> activeVaultBytes = null
            viewerStartIndex >= 0 -> viewerStartIndex = -1
            selectionMode -> selectedIds = emptySet()
            searchActive -> { searchActive = false; searchQuery = "" }
            selectedAlbum != null -> selectedAlbum = null
            selectedTab != 0 -> {
                if (selectedTab == 2) vaultUnlocked = false
                selectedTab = 0
            }
            confirmExitOnHome -> showExitDialog = true
            else -> activity?.finish()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasAnyMediaPermission(context)
                refreshTrash()
            } else if (event == Lifecycle.Event.ON_STOP) {
                vaultUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            reloadMedia()
            refreshTrash()
        }
    }

    LaunchedEffect(selectedTab, vaultUnlocked) {
        if (selectedTab == 2 && vaultUnlocked) refreshVault()
        if (selectedTab == 4) refreshTrash()
    }

    // Diálogo: manter original ou mover ao enviar para o Cofre
    if (showVaultModeDialog && pendingVaultItems.isNotEmpty()) {
        val count = pendingVaultItems.size
        AlertDialog(
            onDismissRequest = { showVaultModeDialog = false; pendingVaultItems = emptyList() },
            title = { Text("Enviar $count item(ns) para o Cofre") },
            text = { Text("Deseja manter a foto/vídeo original na galeria ou mover para o Cofre (removendo da galeria)?") },
            confirmButton = {
                Button(onClick = {
                    val items = pendingVaultItems
                    showVaultModeDialog = false
                    pendingVaultItems = emptyList()
                    scope.launch {
                        var okCount = 0
                        val uris = mutableListOf<Uri>()
                        items.forEach {
                            if (vault.importUri(it.uri, it.displayName)) {
                                okCount++
                                uris.add(it.uri)
                            }
                        }
                        selectedIds = emptySet()
                        refreshVault()
                        if (uris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val sender = MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
                            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        } else {
                            Toast.makeText(context, "$okCount item(ns) movido(s) ao Cofre.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("Mover (remover original)") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val items = pendingVaultItems
                    showVaultModeDialog = false
                    pendingVaultItems = emptyList()
                    scope.launch {
                        var okCount = 0
                        items.forEach { if (vault.importUri(it.uri, it.displayName)) okCount++ }
                        selectedIds = emptySet()
                        refreshVault()
                        Toast.makeText(context, "$okCount item(ns) copiado(s) ao Cofre (original mantido).", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Manter original") }
            }
        )
    }

    // Diálogo: pasta de destino para Copiar / Mover / Colar
    if (showFolderDialog != null) {
        val mode = showFolderDialog!!
        AlertDialog(
            onDismissRequest = { showFolderDialog = null },
            title = { Text(if (mode == FileClipboardMode.MOVE) "Mover para pasta" else "Copiar para pasta") },
            text = {
                OutlinedTextField(
                    value = targetFolderInput,
                    onValueChange = { targetFolderInput = it },
                    label = { Text("Nome da pasta em DCIM/") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val chosen = mediaItems.filter { it.id in selectedIds }
                    val folder = targetFolderInput.trim().ifBlank { "AuraGallery" }
                    showFolderDialog = null
                    scope.launch {
                        val res = FileOpsManager.copyOrMoveToFolder(context, chosen, folder, mode == FileClipboardMode.MOVE)
                        if (res.isSuccess) {
                            val n = res.getOrNull() ?: 0
                            Toast.makeText(context, "$n item(ns) processado(s) em DCIM/$folder.", Toast.LENGTH_LONG).show()
                            if (mode == FileClipboardMode.MOVE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val sender = MediaStore.createDeleteRequest(context.contentResolver, chosen.map { it.uri }).intentSender
                                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            } else {
                                selectedIds = emptySet()
                                reloadMedia()
                            }
                        } else {
                            Toast.makeText(context, res.exceptionOrNull()?.message ?: "Falha na operação.", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { showFolderDialog = null }) { Text("Cancelar") } }
        )
    }

    // Diálogo: pasta original apagada ao restaurar da Lixeira
    if (restoreMissingFolderEntry != null) {
        val entry = restoreMissingFolderEntry!!
        AlertDialog(
            onDismissRequest = { restoreMissingFolderEntry = null },
            title = { Text("Pasta original não encontrada") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("A pasta '${entry.originalRelativePath}' não existe mais. Escolha um novo local para restaurar '${entry.displayName}'.")
                    OutlinedTextField(
                        value = restoreFolderInput,
                        onValueChange = { restoreFolderInput = it },
                        label = { Text("Novo caminho (ex: DCIM/Restaurados)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val dest = restoreFolderInput.trim().ifBlank { "DCIM/Restaurados" }
                    restoreMissingFolderEntry = null
                    scope.launch {
                        val r = trash.restoreEntry(entry, dest)
                        refreshTrash()
                        reloadMedia()
                        Toast.makeText(context, r.getOrElse { it.message ?: "Erro ao restaurar" }, Toast.LENGTH_LONG).show()
                    }
                }) { Text("Restaurar aqui") }
            },
            dismissButton = { TextButton(onClick = { restoreMissingFolderEntry = null }) { Text("Cancelar") } }
        )
    }

    // BottomSheet de Transmissão amigável com recomendação automática
    if (castTargetItem != null) {
        val itemToCast = castTargetItem!!
        LaunchedEffect(itemToCast.id) {
            castErrorMessage = null
            startCastDiscovery()
        }
        ModalBottomSheet(
            onDismissRequest = { castManager.stopDiscovery(); castTargetItem = null }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Transmitir mídia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(itemToCast.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = startCastDiscovery) { Icon(Icons.Default.Refresh, contentDescription = "Buscar novamente") }
                    }
                    if (isDiscoveringCast) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(castStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (castErrorMessage != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Erro na transmissão", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                Text(castErrorMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                items(discoveredDevices, key = { "${it.host}:${it.name}" }) { device ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                            scope.launch {
                                castErrorMessage = null
                                castStatus = "Enviando para ${device.name}..."
                                val isLg = device.name.contains("LG", true) || device.protocol.contains("LG", true) || device.protocol.contains("webOS", true)
                                val res = if (isLg) LgTvCastHelper.sendMediaToLgTv(streamer, device, itemToCast)
                                else streamer.sendToDlnaDevice(device, itemToCast)
                                if (res.isSuccess) {
                                    Toast.makeText(context, res.getOrNull() ?: "Enviado", Toast.LENGTH_LONG).show()
                                    castManager.stopDiscovery()
                                    castTargetItem = null
                                } else {
                                    val msg = res.exceptionOrNull()?.message ?: "Falha na transmissão."
                                    castErrorMessage = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        ListItem(
                            headlineContent = { Text(device.name, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text("${recommendedCastMethod(device)} • ${device.host}") },
                            leadingContent = { Icon(Icons.Default.Tv, contentDescription = null) }
                        )
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = manualTvIp,
                            onValueChange = { manualTvIp = it },
                            label = { Text("IP manual da TV") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = {
                            val ip = manualTvIp.trim()
                            if (ip.isBlank()) {
                                castErrorMessage = "Informe o IP da TV na rede Wi-Fi."
                                return@OutlinedButton
                            }
                            scope.launch {
                                castErrorMessage = null
                                val dev = CastDevice("TV ($ip)", "DLNA Manual", ip, 1900, "http://$ip:9197/dmr/tv_description.xml")
                                val res = streamer.sendToDlnaDevice(dev, itemToCast)
                                if (res.isSuccess) {
                                    Toast.makeText(context, res.getOrNull() ?: "Enviado", Toast.LENGTH_LONG).show()
                                    castManager.stopDiscovery()
                                    castTargetItem = null
                                } else {
                                    val msg = res.exceptionOrNull()?.message ?: "Falha por IP manual."
                                    castErrorMessage = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }) { Text("Enviar") }
                    }
                }

                item {
                    OutlinedButton(onClick = {
                        scope.launch {
                            castErrorMessage = null
                            val lgList = LgTvCastHelper.discoverLgTvs()
                            if (lgList.isNotEmpty()) {
                                val res = LgTvCastHelper.sendMediaToLgTv(streamer, lgList.first(), itemToCast)
                                if (res.isSuccess) {
                                    Toast.makeText(context, res.getOrNull() ?: "Enviado para TV LG", Toast.LENGTH_LONG).show()
                                    castManager.stopDiscovery()
                                    castTargetItem = null
                                } else {
                                    castErrorMessage = res.exceptionOrNull()?.message ?: "Erro na TV LG."
                                }
                            } else {
                                castErrorMessage = "Nenhuma TV LG detectada. Ative LG Connect Apps ou informe o IP."
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Transmitir para TV LG (webOS / DLNA / DIAL)") }
                }

                item {
                    OutlinedButton(onClick = {
                        val url = streamer.startForItem(itemToCast)
                        if (url != null) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("AuraGallery Stream", url))
                            Toast.makeText(context, "Link copiado: $url", Toast.LENGTH_LONG).show()
                        } else {
                            castErrorMessage = "Sem IP Wi-Fi local para iniciar o servidor HTTP."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Copiar link HTTP local (Navegador / VLC / Kodi)") }
                }

                item {
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                            .onFailure { castErrorMessage = "Espelhamento de tela indisponível neste aparelho." }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Espelhar tela (Miracast / Cast)") }
                }

                item {
                    Button(onClick = {
                        launchSmartTvCast(context, itemToCast)
                        castManager.stopDiscovery()
                        castTargetItem = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Compartilhar arquivo (fallback)")
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Sair do AuraGallery?") },
            text = { Text("Deseja fechar o aplicativo?") },
            confirmButton = { TextButton(onClick = { showExitDialog = false; activity?.finish() }) { Text("Fechar") } },
            dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Sobre o AuraGallery") },
            text = { Text("Versão 0.13.0-alpha (build 13) • Lixeira 30 dias, menu de contexto completo, biometria obrigatória no Cofre e transmissão multi-TV.") },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK") } }
        )
    }

    if (showCleanupSummaryDialog && pendingCleanupIds.isNotEmpty()) {
        val itemsToDelete = mediaItems.filter { it.id in pendingCleanupIds }
        val totalBytes = itemsToDelete.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        AlertDialog(
            onDismissRequest = { showCleanupSummaryDialog = false },
            title = { Text("Confirmar limpeza") },
            text = { Text("Enviar ${itemsToDelete.size} item(ns) para a Lixeira de 30 dias (${formatFileSize(totalBytes)})?") },
            confirmButton = {
                Button(onClick = {
                    showCleanupSummaryDialog = false
                    moveItemsToTrashAndDelete(itemsToDelete)
                }) { Text("Mover para Lixeira") }
            },
            dismissButton = { TextButton(onClick = { showCleanupSummaryDialog = false }) { Text("Cancelar") } }
        )
    }

    if (activeVaultBytes != null) {
        VaultBytesViewer(bytes = activeVaultBytes!!, onBack = { activeVaultBytes = null })
        return
    }

    if (viewerStartIndex >= 0 && viewerItems.isNotEmpty()) {
        FullScreenMediaPager(
            items = viewerItems,
            initialIndex = viewerStartIndex.coerceIn(0, viewerItems.lastIndex),
            onBack = { viewerStartIndex = -1 },
            onCastToTv = { item -> castTargetItem = item },
            onShare = { item, cleanExif ->
                scope.launch {
                    val uri = if (cleanExif && !item.isVideo) PrivacyUtils.createCleanShareUri(context, item) ?: item.uri else item.uri
                    context.startActivity(Intent.createChooser(PrivacyUtils.buildShareIntent(uri, if (cleanExif && !item.isVideo) "image/jpeg" else item.mimeType), "Compartilhar"))
                }
            },
            onMoveToVault = { item ->
                pendingVaultItems = listOf(item)
                showVaultModeDialog = true
            },
            onSetWallpaper = { item ->
                scope.launch {
                    runCatching {
                        val wm = WallpaperManager.getInstance(context)
                        context.contentResolver.openInputStream(item.uri)?.use { wm.setStream(it) }
                        Toast.makeText(context, "Papel de parede atualizado.", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, "Não foi possível definir papel de parede.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDelete = { item -> moveItemsToTrashAndDelete(listOf(item)) }
        )
        return
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                var menuExpanded by remember { mutableStateOf(false) }
                val selectedItems = mediaItems.filter { it.id in selectedIds }
                TopAppBar(
                    title = { Text("${selectedIds.size} selecionado(s)") },
                    navigationIcon = {
                        IconButton(onClick = { selectedIds = emptySet() }) { Icon(Icons.Default.Close, contentDescription = "Cancelar") }
                    },
                    actions = {
                        TooltipIconButton(Icons.Default.DriveFileMove, "Mover arquivo(s)") {
                            targetFolderInput = "Movidos"
                            showFolderDialog = FileClipboardMode.MOVE
                        }
                        TooltipIconButton(Icons.Default.ContentCopy, "Copiar arquivo(s)") {
                            clipboard = FileClipboard(selectedItems, FileClipboardMode.COPY)
                            Toast.makeText(context, "${selectedItems.size} copiado(s). Use Colar na pasta desejada.", Toast.LENGTH_SHORT).show()
                        }
                        if (clipboard != null) {
                            TooltipIconButton(Icons.Default.ContentPaste, "Colar aqui") {
                                targetFolderInput = selectedAlbum?.name ?: "Colados"
                                showFolderDialog = clipboard!!.mode
                            }
                        }
                        TooltipIconButton(Icons.Default.Delete, "Apagar (Lixeira 30 dias)") {
                            moveItemsToTrashAndDelete(selectedItems)
                        }
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Enviar ao Cofre (manter ou mover)") }, onClick = {
                                menuExpanded = false
                                pendingVaultItems = selectedItems
                                showVaultModeDialog = true
                            })
                            DropdownMenuItem(text = { Text("Transmitir primeiro item") }, onClick = {
                                menuExpanded = false
                                selectedItems.firstOrNull()?.let { castTargetItem = it }
                            })
                            DropdownMenuItem(text = { Text("Compartilhar sem GPS/EXIF") }, onClick = {
                                menuExpanded = false
                                selectedItems.firstOrNull()?.let { item ->
                                    scope.launch {
                                        val uri = if (!item.isVideo) PrivacyUtils.createCleanShareUri(context, item) ?: item.uri else item.uri
                                        context.startActivity(Intent.createChooser(PrivacyUtils.buildShareIntent(uri, item.mimeType), "Compartilhar"))
                                    }
                                }
                            })
                            DropdownMenuItem(text = { Text("Definir como papel de parede") }, onClick = {
                                menuExpanded = false
                                selectedItems.firstOrNull()?.let { item ->
                                    scope.launch {
                                        runCatching {
                                            val wm = WallpaperManager.getInstance(context)
                                            context.contentResolver.openInputStream(item.uri)?.use { wm.setStream(it) }
                                            Toast.makeText(context, "Papel de parede atualizado.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            })
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = when {
                                    selectedAlbum != null -> selectedAlbum!!.name
                                    selectedTab == 2 -> "Cofre Privado"
                                    selectedTab == 3 -> "Limpeza"
                                    selectedTab == 4 -> "Lixeira (30 dias)"
                                    selectedTab == 5 -> "Ajustes"
                                    else -> "AuraGallery"
                                },
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            if (hasPermission && selectedTab in listOf(0, 1, 2)) {
                                Text("Grade ${gridColumns}x • Toque e segure nos ícones para ajuda", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    navigationIcon = {
                        if (selectedAlbum != null) {
                            IconButton(onClick = { selectedAlbum = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                        }
                    },
                    actions = {
                        if (hasPermission && selectedTab in listOf(0, 1, 2)) {
                            TooltipIconButton(Icons.Default.GridView, "Tamanho das miniaturas") {
                                gridColumns = when (gridColumns) { 2 -> 3; 3 -> 4; 4 -> 5; else -> 2 }
                            }
                        }
                        if (selectedTab == 0 && selectedAlbum == null && hasPermission) {
                            TooltipIconButton(Icons.Default.Search, "Buscar") {
                                searchActive = !searchActive
                                if (!searchActive) searchQuery = ""
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (hasPermission && selectedAlbum == null && !selectionMode) {
                NavigationBar {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { vaultUnlocked = false; selectedTab = 0 }, icon = { Icon(Icons.Outlined.PhotoLibrary, null) }, label = { Text("Fotos") })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { vaultUnlocked = false; selectedTab = 1 }, icon = { Icon(Icons.Outlined.Folder, null) }, label = { Text("Álbuns") })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { vaultUnlocked = false; selectedTab = 2 }, icon = { Icon(Icons.Outlined.Lock, null) }, label = { Text("Cofre") })
                    NavigationBarItem(selected = selectedTab == 3, onClick = { vaultUnlocked = false; selectedTab = 3 }, icon = { Icon(Icons.Outlined.CleaningServices, null) }, label = { Text("Limpeza") })
                    NavigationBarItem(selected = selectedTab == 4, onClick = { vaultUnlocked = false; selectedTab = 4 }, icon = { Icon(Icons.Outlined.Delete, null) }, label = { Text("Lixeira") })
                    NavigationBarItem(selected = selectedTab == 5, onClick = { vaultUnlocked = false; selectedTab = 5 }, icon = { Icon(Icons.Outlined.Settings, null) }, label = { Text("Ajustes") })
                }
            }
        }
    ) { innerPadding ->
        when {
            !hasPermission -> {
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Precisamos de acesso às fotos e vídeos locais.")
                    Button(onClick = { permissionLauncher.launch(requiredPermissions()) }, modifier = Modifier.padding(top = 16.dp)) { Text("Permitir acesso") }
                    if (permissionDeniedOnce) {
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = Uri.fromParts("package", context.packageName, null) })
                        }, modifier = Modifier.padding(top = 8.dp)) { Text("Abrir configurações") }
                    }
                }
            }
            selectedTab == 2 -> {
                VaultScreen(
                    unlocked = vaultUnlocked,
                    entries = vaultEntries,
                    gridColumns = gridColumns,
                    onGridColumnsChange = { gridColumns = it },
                    modifier = Modifier.padding(innerPadding),
                    onUnlock = {
                        if (activity != null) {
                            requestBiometricUnlock(
                                activity = activity,
                                onSuccess = { vaultUnlocked = true; refreshVault() },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
                            )
                        }
                    },
                    onLock = { vaultUnlocked = false },
                    onOpenEntry = { entry -> scope.launch { activeVaultBytes = vault.readDecryptedBytes(entry) } },
                    onDeleteEntry = { entry -> scope.launch { vault.deleteEntry(entry); refreshVault() } }
                )
            }
            selectedTab == 3 -> {
                MaintenanceScreen(
                    isScanning = isScanning,
                    progress = scanProgress,
                    status = scanStatus,
                    duplicates = duplicates,
                    blurCandidates = blurCandidates,
                    selectedCleanupIds = pendingCleanupIds,
                    modifier = Modifier.padding(innerPadding),
                    onScan = {
                        scope.launch {
                            isScanning = true
                            scanProgress = 0f
                            val report = MediaMaintenance.scanWithProgress(context, mediaItems) { p, msg -> scanProgress = p; scanStatus = msg }
                            duplicates = report.duplicates
                            blurCandidates = report.blurCandidates
                            pendingCleanupIds = report.duplicates.flatMap { it.items.drop(1) }.map { it.id }.toSet()
                            isScanning = false
                        }
                    },
                    onToggleId = { id -> pendingCleanupIds = if (id in pendingCleanupIds) pendingCleanupIds - id else pendingCleanupIds + id },
                    onMoveSelectedToTrash = {
                        val targets = mediaItems.filter { it.id in pendingCleanupIds }
                        if (targets.isNotEmpty()) moveItemsToTrashAndDelete(targets)
                    },
                    onReviewChanges = { showCleanupSummaryDialog = true }
                )
            }
            selectedTab == 4 -> {
                TrashScreen(
                    entries = trashEntries,
                    modifier = Modifier.padding(innerPadding),
                    onRestore = { entry ->
                        if (trash.originalFolderExists(entry)) {
                            scope.launch {
                                val r = trash.restoreEntry(entry, entry.originalRelativePath)
                                refreshTrash()
                                reloadMedia()
                                Toast.makeText(context, r.getOrElse { it.message ?: "Erro" }, Toast.LENGTH_LONG).show()
                            }
                        } else {
                            restoreFolderInput = "DCIM/Restaurados"
                            restoreMissingFolderEntry = entry
                        }
                    },
                    onDeletePermanent = { entry -> scope.launch { trash.deletePermanently(entry); refreshTrash() } },
                    onEmptyTrash = {
                        scope.launch {
                            val removed = trash.emptyTrash()
                            refreshTrash()
                            Toast.makeText(context, "$removed item(ns) removido(s) da Lixeira.", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            selectedTab == 5 -> {
                SettingsScreen(confirmExitOnHome, { confirmExitOnHome = it }, { showAboutDialog = true }, { showExitDialog = true }, Modifier.padding(innerPadding))
            }
            isLoading -> Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            mediaItems.isEmpty() -> Column(modifier = Modifier.fillMaxSize().padding(innerPadding), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nenhuma foto ou vídeo encontrado.")
                Button(onClick = reloadMedia, modifier = Modifier.padding(top = 12.dp)) { Text("Atualizar") }
            }
            selectedAlbum != null -> {
                val albumItems = selectedAlbum!!.items
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    LayoutSelectorRow(gridColumns = gridColumns, onSelectColumns = { gridColumns = it })
                    MediaGrid(
                        items = albumItems,
                        columns = gridColumns,
                        onColumnsChange = { gridColumns = it },
                        selectedIds = selectedIds,
                        modifier = Modifier.weight(1f),
                        onItemClick = { index ->
                            if (selectionMode) {
                                val id = albumItems[index].id
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            } else { viewerItems = albumItems; viewerStartIndex = index }
                        },
                        onItemLongClick = { item -> selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id }
                    )
                }
            }
            selectedTab == 0 -> {
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (searchActive) {
                        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text("Buscar...") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MediaFilter.entries) { filter ->
                            FilterChip(selected = activeFilter == filter, onClick = { activeFilter = filter }, label = { Text(filter.label) })
                        }
                        item { LayoutSelectorChips(gridColumns = gridColumns, onSelectColumns = { gridColumns = it }) }
                    }
                    MediaGrid(
                        items = filteredMedia,
                        columns = gridColumns,
                        onColumnsChange = { gridColumns = it },
                        selectedIds = selectedIds,
                        modifier = Modifier.weight(1f),
                        onItemClick = { index ->
                            if (selectionMode) {
                                val id = filteredMedia[index].id
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            } else { viewerItems = filteredMedia; viewerStartIndex = index }
                        },
                        onItemLongClick = { item -> selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id }
                    )
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    LayoutSelectorRow(gridColumns = gridColumns, onSelectColumns = { gridColumns = it })
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns.coerceIn(2, 5)),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(albums, key = { it.name }) { album -> AlbumCard(album = album, onClick = { selectedAlbum = album }) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TooltipIconButton(icon: ImageVector, label: String, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.size(48.dp).combinedClickable(
            onClick = onClick,
            onLongClick = { Toast.makeText(context, label, Toast.LENGTH_SHORT).show() }
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint)
    }
}

@Composable
private fun LayoutSelectorRow(gridColumns: Int, onSelectColumns: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { LayoutSelectorChips(gridColumns = gridColumns, onSelectColumns = onSelectColumns) }
    }
}

@Composable
private fun LayoutSelectorChips(gridColumns: Int, onSelectColumns: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(2, 3, 4, 5).forEach { cols ->
            FilterChip(selected = gridColumns == cols, onClick = { onSelectColumns(cols) }, label = { Text("${cols}x") })
        }
    }
}

@Composable
private fun TrashScreen(
    entries: List<TrashEntry>,
    modifier: Modifier = Modifier,
    onRestore: (TrashEntry) -> Unit,
    onDeletePermanent: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${entries.size} item(ns) • retenção de 30 dias", style = MaterialTheme.typography.bodyMedium)
            if (entries.isNotEmpty()) {
                OutlinedButton(onClick = onEmptyTrash) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Esvaziar")
                }
            }
        }
        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("A Lixeira está vazia.") }
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ListItem(
                            headlineContent = { Text(entry.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("Restam ${entry.daysRemaining} dia(s) • Origem: ${entry.originalRelativePath} • ${formatFileSize(entry.sizeBytes)}") },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { onRestore(entry) }) { Icon(Icons.Default.Restore, contentDescription = "Restaurar") }
                                    IconButton(onClick = { onDeletePermanent(entry) }) { Icon(Icons.Default.Delete, contentDescription = "Excluir definitivo") }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(confirmExitOnHome: Boolean, onToggleConfirmExit: (Boolean) -> Unit, onOpenAbout: () -> Unit, onExitApp: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        ListItem(headlineContent = { Text("Confirmar ao fechar na tela inicial") }, trailingContent = { Switch(checked = confirmExitOnHome, onCheckedChange = onToggleConfirmExit) })
        HorizontalDivider()
        ListItem(headlineContent = { Text("Sobre o aplicativo") }, supportingContent = { Text("Versão 0.13.0-alpha (build 13)") }, leadingContent = { Icon(Icons.Default.Info, null) }, modifier = Modifier.clickable(onClick = onOpenAbout))
        HorizontalDivider()
        ListItem(headlineContent = { Text("Fechar aplicativo") }, leadingContent = { Icon(Icons.AutoMirrored.Outlined.ExitToApp, null) }, modifier = Modifier.clickable(onClick = onExitApp))
    }
}

@Composable
private fun MaintenanceScreen(
    isScanning: Boolean,
    progress: Float,
    status: String,
    duplicates: List<DuplicateGroup>,
    blurCandidates: List<BlurCandidate>,
    selectedCleanupIds: Set<Long>,
    modifier: Modifier = Modifier,
    onScan: () -> Unit,
    onToggleId: (Long) -> Unit,
    onMoveSelectedToTrash: () -> Unit,
    onReviewChanges: () -> Unit
) {
    val reclaimable = (duplicates.flatMap { it.items.drop(1) } + blurCandidates.map { it.item })
        .distinctBy { it.id }
        .filter { it.id in selectedCleanupIds }
        .sumOf { it.sizeBytes.coerceAtLeast(0L) }

    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Limpeza otimizada", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Detecta duplicatas exatas (SHA-256) e fotos borradas. Envie os selecionados para a Lixeira de 30 dias.", style = MaterialTheme.typography.bodyMedium)
                    if (isScanning) {
                        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text(status, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onScan, enabled = !isScanning) { Text(if (isScanning) "Analisando..." else "Varredura") }
                        if (selectedCleanupIds.isNotEmpty() && !isScanning) {
                            OutlinedButton(onClick = onMoveSelectedToTrash) { Text("Lixeira (${selectedCleanupIds.size})") }
                            OutlinedButton(onClick = onReviewChanges) { Text("Resumo") }
                        }
                    }
                    if (reclaimable > 0) Text("Espaço a liberar: ${formatFileSize(reclaimable)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (duplicates.isNotEmpty()) {
            item { Text("Duplicatas (${duplicates.size})", fontWeight = FontWeight.Bold) }
            items(duplicates) { group ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Mantendo: ${group.items.first().displayName}", style = MaterialTheme.typography.bodySmall)
                        group.items.drop(1).forEach { dup ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = dup.id in selectedCleanupIds, onCheckedChange = { onToggleId(dup.id) })
                                Text(dup.displayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatFileSize(dup.sizeBytes), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        if (blurCandidates.isNotEmpty()) {
            item { Text("Fotos borradas (${blurCandidates.size})", fontWeight = FontWeight.Bold) }
            items(blurCandidates, key = { it.item.id }) { candidate ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = candidate.item.id in selectedCleanupIds, onCheckedChange = { onToggleId(candidate.item.id) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(candidate.item.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Nitidez: ${String.format(Locale.getDefault(), "%.1f", candidate.sharpnessScore)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGrid(
    items: List<MediaItem>,
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    selectedIds: Set<Long>,
    modifier: Modifier = Modifier,
    onItemClick: (Int) -> Unit,
    onItemLongClick: (MediaItem) -> Unit
) {
    var pinchAccum by remember(columns) { mutableFloatStateOf(1f) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns.coerceIn(2, 5)),
        modifier = modifier.fillMaxSize().pointerInput(columns) {
            detectTransformGestures { _, _, zoom, _ ->
                pinchAccum *= zoom
                if (pinchAccum > 1.35f && columns > 2) { onColumnsChange(columns - 1); pinchAccum = 1f }
                else if (pinchAccum < 0.72f && columns < 5) { onColumnsChange(columns + 1); pinchAccum = 1f }
            }
        },
        contentPadding = PaddingValues(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(items.size, key = { idx -> "${items[idx].isVideo}_${items[idx].id}" }) { index ->
            val item = items[index]
            MediaGridTile(item, item.id in selectedIds, { onItemClick(index) }, { onItemLongClick(item) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridTile(item: MediaItem, isSelected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val context = LocalContext.current
    val request = remember(item.uri, item.isVideo) {
        ImageRequest.Builder(context).data(item.uri).crossfade(true).apply { if (item.isVideo) decoderFactory(VideoFrameDecoder.Factory()) }.build()
    }
    Box(
        modifier = Modifier.aspectRatio(1f).background(Color.DarkGray)
            .then(if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(model = request, contentDescription = item.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (isSelected) Icon(Icons.Default.CheckCircle, "Selecionado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.White, CircleShape))
        if (item.isVideo) Box(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(4.dp)) {
            Icon(Icons.Default.PlayArrow, "Vídeo", tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun VaultScreen(
    unlocked: Boolean,
    entries: List<VaultEntry>,
    gridColumns: Int,
    onGridColumnsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onOpenEntry: (VaultEntry) -> Unit,
    onDeleteEntry: (VaultEntry) -> Unit
) {
    if (!unlocked) {
        Column(modifier = modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Lock, null, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("Cofre criptografado (AES-256)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onUnlock) { Text("Desbloquear com biometria") }
        }
        return
    }
    Column(modifier = modifier.fillMaxSize()) {
        LayoutSelectorRow(gridColumns = gridColumns, onSelectColumns = onGridColumnsChange)
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${entries.size} item(ns) no cofre", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onLock) { Text("Bloquear") }
        }
        if (entries.isEmpty()) Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Cofre vazio.") }
        else LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns.coerceIn(2, 5)),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(entries, key = { it.file.absolutePath }) { entry ->
                Column(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { onOpenEntry(entry) }.padding(10.dp)) {
                    Text(entry.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    IconButton(onClick = { onDeleteEntry(entry) }) { Icon(Icons.Default.Delete, "Remover") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultBytesViewer(bytes: ByteArray, onBack: () -> Unit) {
    Scaffold(containerColor = Color.Black, topBar = {
        TopAppBar(title = { Text("Cofre", color = Color.White) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black))
    }) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
            AsyncImage(model = bytes, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AlbumCard(album: MediaAlbum, onClick: () -> Unit) {
    val context = LocalContext.current
    val request = remember(album.coverUri, album.coverIsVideo) {
        ImageRequest.Builder(context).data(album.coverUri).crossfade(true).apply { if (album.coverIsVideo) decoderFactory(VideoFrameDecoder.Factory()) }.build()
    }
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Color.DarkGray)) {
            AsyncImage(model = request, contentDescription = album.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(album.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${album.count} itens", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenMediaPager(
    items: List<MediaItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    onCastToTv: (MediaItem) -> Unit,
    onShare: (MediaItem, Boolean) -> Unit,
    onMoveToVault: (MediaItem) -> Unit,
    onSetWallpaper: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })
    val currentItem = items[pagerState.currentPage]
    var showInfo by remember { mutableStateOf(false) }
    var videoFullscreen by remember { mutableStateOf(false) }
    var swipeUpAccum by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = videoFullscreen) { videoFullscreen = false }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Detalhes da mídia") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Nome", currentItem.displayName)
                    InfoRow("Pasta", currentItem.bucketName)
                    InfoRow("Data", formatDate(currentItem.dateAdded))
                    InfoRow("Tamanho", formatFileSize(currentItem.sizeBytes))
                    if (currentItem.width > 0 && currentItem.height > 0) InfoRow("Resolução", "${currentItem.width} × ${currentItem.height}")
                    InfoRow("Tipo", currentItem.mimeType)
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Fechar") } }
        )
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            if (!videoFullscreen) {
                TopAppBar(
                    title = { Text(currentItem.displayName, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = { TooltipIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", Color.White, onBack) },
                    actions = {
                        if (currentItem.isVideo) TooltipIconButton(Icons.Default.Fullscreen, "Tela cheia", Color.White) { videoFullscreen = true }
                        TooltipIconButton(Icons.Default.Cast, "Transmitir para TV", Color.White) { onCastToTv(currentItem) }
                        TooltipIconButton(Icons.Default.Info, "Detalhes da mídia", Color.White) { showInfo = true }
                        TooltipIconButton(Icons.Default.Lock, "Mover ao Cofre", Color.White) { onMoveToVault(currentItem) }
                        if (!currentItem.isVideo) {
                            TooltipIconButton(Icons.Default.Wallpaper, "Definir como papel de parede", Color.White) { onSetWallpaper(currentItem) }
                            TooltipIconButton(Icons.Default.Shield, "Compartilhar sem GPS/EXIF", Color.White) { onShare(currentItem, true) }
                        }
                        TooltipIconButton(Icons.Default.Share, "Compartilhar", Color.White) { onShare(currentItem, false) }
                        TooltipIconButton(Icons.Default.Delete, "Mover para Lixeira", Color.White) { onDelete(currentItem) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black.copy(alpha = 0.7f))
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(if (videoFullscreen) PaddingValues(0.dp) else innerPadding).background(Color.Black)
                .pointerInput(currentItem.id) {
                    detectDragGestures(
                        onDragEnd = { swipeUpAccum = 0f },
                        onDragCancel = { swipeUpAccum = 0f }
                    ) { _, dragAmount ->
                        if (dragAmount.y < 0) {
                            swipeUpAccum += -dragAmount.y
                            if (swipeUpAccum > 180f) {
                                showInfo = true
                                swipeUpAccum = 0f
                            }
                        }
                    }
                }
        ) {
            HorizontalPager(state = pagerState, userScrollEnabled = !videoFullscreen, modifier = Modifier.fillMaxSize()) { page ->
                val item = items[page]
                if (item.isVideo) VideoPlayerBox(item.uri, videoFullscreen) { videoFullscreen = !videoFullscreen }
                else ZoomableImage(item)
            }
            if (videoFullscreen) {
                IconButton(onClick = { videoFullscreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)) {
                    Icon(Icons.Default.FullscreenExit, "Sair da tela cheia", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ZoomableImage(item: MediaItem) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    val request = remember(item.uri) { ImageRequest.Builder(context).data(item.uri).crossfade(true).build() }
    Box(modifier = Modifier.fillMaxSize().pointerInput(item.id) {
        detectTransformGestures { _, pan, zoom, _ ->
            val s = (scale * zoom).coerceIn(1f, 4f)
            scale = s
            offset = if (s > 1f) Offset(offset.x + pan.x, offset.y + pan.y) else Offset.Zero
        }
    }, contentAlignment = Alignment.Center) {
        AsyncImage(model = request, contentDescription = item.displayName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y))
    }
}

@Composable
private fun VideoPlayerBox(uri: Uri, isFullscreen: Boolean, onToggleFullscreen: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black).pointerInput(uri, isFullscreen) { detectTapGestures(onDoubleTap = { onToggleFullscreen() }) }, contentAlignment = Alignment.Center) {
        AndroidView(factory = { ctx ->
            VideoView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                val mc = MediaController(ctx); mc.setAnchorView(this); setMediaController(mc)
                setVideoURI(uri); setOnPreparedListener { it.isLooping = false }; start()
            }
        }, modifier = if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label:", fontWeight = FontWeight.SemiBold)
        Text(value, modifier = Modifier.weight(1f))
    }
}
