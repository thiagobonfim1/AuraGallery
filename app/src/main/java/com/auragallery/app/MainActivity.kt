package com.auragallery.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.auragallery.app.data.DuplicateGroup
import com.auragallery.app.data.MediaAlbum
import com.auragallery.app.data.MediaItem
import com.auragallery.app.data.MediaMaintenance
import com.auragallery.app.data.MediaRepository
import com.auragallery.app.data.PrivacyUtils
import com.auragallery.app.data.VaultEntry
import com.auragallery.app.data.VaultManager
import com.auragallery.app.ui.theme.AuraGalleryTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

private fun requiredPermissions(): Array<String> {
    return when {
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
}

private fun hasAnyMediaPermission(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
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

private fun requestBiometricUnlock(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val canAuth = BiometricManager.from(activity)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
        onSuccess()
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
        .setSubtitle("Confirme sua identidade para acessar as mídias privadas")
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

    var hasPermission by remember { mutableStateOf(hasAnyMediaPermission(context)) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var mediaItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedAlbum by remember { mutableStateOf<MediaAlbum?>(null) }
    var viewerItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(-1) }

    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val selectionMode = selectedIds.isNotEmpty()

    var vaultUnlocked by remember { mutableStateOf(false) }
    var vaultEntries by remember { mutableStateOf<List<VaultEntry>>(emptyList()) }
    var activeVaultBytes by remember { mutableStateOf<ByteArray?>(null) }

    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var blurCandidates by remember { mutableStateOf<List<BlurCandidate>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }

    val albums = remember(mediaItems) { repository.groupByAlbum(mediaItems) }
    val filteredMedia = remember(mediaItems, searchQuery) {
        if (searchQuery.isBlank()) mediaItems
        else mediaItems.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.bucketName.contains(searchQuery, ignoreCase = true)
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
        scope.launch {
            vaultEntries = vault.listEntries()
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewerStartIndex = -1
            selectedAlbum = null
            selectedIds = emptySet()
            reloadMedia()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val granted = hasAnyMediaPermission(context)
        hasPermission = granted
        if (!granted) permissionDeniedOnce = true
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasAnyMediaPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) reloadMedia()
    }

    LaunchedEffect(selectedTab, vaultUnlocked) {
        if (selectedTab == 2 && vaultUnlocked) refreshVault()
    }

    if (activeVaultBytes != null) {
        VaultBytesViewer(
            bytes = activeVaultBytes!!,
            onBack = { activeVaultBytes = null }
        )
        return
    }

    if (viewerStartIndex >= 0 && viewerItems.isNotEmpty()) {
        FullScreenMediaPager(
            items = viewerItems,
            initialIndex = viewerStartIndex.coerceIn(0, viewerItems.lastIndex),
            onBack = { viewerStartIndex = -1 },
            onShare = { item, cleanExif ->
                scope.launch {
                    val uriToShare = if (cleanExif && !item.isVideo) {
                        PrivacyUtils.createCleanShareUri(context, item) ?: item.uri
                    } else {
                        item.uri
                    }
                    context.startActivity(
                        Intent.createChooser(
                            PrivacyUtils.buildShareIntent(uriToShare, if (cleanExif && !item.isVideo) "image/jpeg" else item.mimeType),
                            "Compartilhar mídia"
                        )
                    )
                }
            },
            onMoveToVault = { item ->
                scope.launch {
                    val ok = vault.importUri(item.uri, item.displayName)
                    if (ok) {
                        Toast.makeText(context, "Copiado para o Cofre. Remova o original se desejar.", Toast.LENGTH_SHORT).show()
                        refreshVault()
                    }
                }
            },
            onDelete = { item ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val intentSender = MediaStore.createDeleteRequest(
                        context.contentResolver,
                        listOf(item.uri)
                    ).intentSender
                    deleteLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }
            }
        )
        return
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = { Text("${selectedIds.size} selecionados") },
                    navigationIcon = {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancelar seleção")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            scope.launch {
                                val chosen = mediaItems.filter { it.id in selectedIds }
                                var moved = 0
                                chosen.forEach {
                                    if (vault.importUri(it.uri, it.displayName)) moved++
                                }
                                selectedIds = emptySet()
                                refreshVault()
                                Toast.makeText(context, "$moved item(ns) movido(s) ao Cofre.", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.Lock, contentDescription = "Mover ao Cofre")
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            IconButton(onClick = {
                                val uris = mediaItems.filter { it.id in selectedIds }.map { it.uri }
                                if (uris.isNotEmpty()) {
                                    val intentSender = MediaStore.createDeleteRequest(
                                        context.contentResolver,
                                        uris
                                    ).intentSender
                                    deleteLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Excluir selecionados")
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = when {
                                selectedAlbum != null -> selectedAlbum!!.name
                                selectedTab == 2 -> "Cofre Privado"
                                selectedTab == 3 -> "Limpeza & IA Local"
                                else -> "AuraGallery"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        if (selectedAlbum != null) {
                            IconButton(onClick = { selectedAlbum = null }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                            }
                        }
                    },
                    actions = {
                        if (selectedTab == 0 && selectedAlbum == null && hasPermission) {
                            IconButton(onClick = {
                                searchActive = !searchActive
                                if (!searchActive) searchQuery = ""
                            }) {
                                Icon(Icons.Default.Search, contentDescription = "Buscar")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        bottomBar = {
            if (hasPermission && selectedAlbum == null && !selectionMode) {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Collections, contentDescription = null) },
                        label = { Text("Fotos") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                        label = { Text("Álbuns") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        label = { Text("Cofre") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.CleaningServices, contentDescription = null) },
                        label = { Text("Limpeza") }
                    )
                }
            }
        }
    ) { innerPadding ->
        when {
            !hasPermission -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Precisamos de acesso às suas fotos e vídeos para exibir a galeria localmente.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(
                        onClick = { permissionLauncher.launch(requiredPermissions()) },
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Text("Permitir acesso")
                    }
                    if (permissionDeniedOnce) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text("Abrir configurações do app")
                        }
                    }
                }
            }
            selectedTab == 2 -> {
                VaultScreen(
                    unlocked = vaultUnlocked,
                    entries = vaultEntries,
                    modifier = Modifier.padding(innerPadding),
                    onUnlock = {
                        if (activity != null) {
                            requestBiometricUnlock(
                                activity = activity,
                                onSuccess = {
                                    vaultUnlocked = true
                                    refreshVault()
                                },
                                onError = { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            )
                        } else {
                            vaultUnlocked = true
                            refreshVault()
                        }
                    },
                    onLock = { vaultUnlocked = false },
                    onOpenEntry = { entry ->
                        scope.launch {
                            activeVaultBytes = vault.readDecryptedBytes(entry)
                        }
                    },
                    onDeleteEntry = { entry ->
                        scope.launch {
                            vault.deleteEntry(entry)
                            refreshVault()
                        }
                    }
                )
            }
            selectedTab == 3 -> {
                MaintenanceScreen(
                    isScanning = isScanning,
                    duplicates = duplicates,
                    blurCandidates = blurCandidates,
                    modifier = Modifier.padding(innerPadding),
                    onScan = {
                        scope.launch {
                            isScanning = true
                            duplicates = MediaMaintenance.findDuplicates(context, mediaItems)
                            blurCandidates = MediaMaintenance.findBlurryPhotos(context, mediaItems)
                            isScanning = false
                        }
                    },
                    onDeleteItem = { item ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val intentSender = MediaStore.createDeleteRequest(
                                context.contentResolver,
                                listOf(item.uri)
                            ).intentSender
                            deleteLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                        }
                    }
                )
            }
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            mediaItems.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Nenhuma foto ou vídeo encontrado.")
                    Button(onClick = reloadMedia, modifier = Modifier.padding(top = 12.dp)) {
                        Text("Atualizar")
                    }
                }
            }
            selectedAlbum != null -> {
                val albumItems = selectedAlbum!!.items
                MediaGrid(
                    items = albumItems,
                    selectedIds = selectedIds,
                    modifier = Modifier.padding(innerPadding),
                    onItemClick = { index ->
                        if (selectionMode) {
                            val id = albumItems[index].id
                            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                        } else {
                            viewerItems = albumItems
                            viewerStartIndex = index
                        }
                    },
                    onItemLongClick = { item ->
                        selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                    }
                )
            }
            selectedTab == 0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (searchActive) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar por nome ou pasta...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    MediaGrid(
                        items = filteredMedia,
                        selectedIds = selectedIds,
                        modifier = Modifier.weight(1f),
                        onItemClick = { index ->
                            if (selectionMode) {
                                val id = filteredMedia[index].id
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            } else {
                                viewerItems = filteredMedia
                                viewerStartIndex = index
                            }
                        },
                        onItemLongClick = { item ->
                            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                        }
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(albums, key = { it.name }) { album ->
                        AlbumCard(album = album, onClick = { selectedAlbum = album })
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceScreen(
    isScanning: Boolean,
    duplicates: List<DuplicateGroup>,
    blurCandidates: List<BlurCandidate>,
    modifier: Modifier = Modifier,
    onScan: () -> Unit,
    onDeleteItem: (MediaItem) -> Unit
) {
    val totalReclaimable = duplicates.sumOf { it.wastedBytes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Auditoria local de acervo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Executa 100% no dispositivo: hash SHA-256 para duplicatas exatas e variância Laplaciana para fotos tremidas.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (totalReclaimable > 0) {
                        Text(
                            "Espaço recuperável em duplicatas: ${formatFileSize(totalReclaimable)}",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Button(onClick = onScan, enabled = !isScanning) {
                        Text(if (isScanning) "Analisando..." else "Executar varredura")
                    }
                }
            }
        }

        if (isScanning) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        if (duplicates.isNotEmpty()) {
            item {
                Text("Duplicatas exatas (${duplicates.size} grupos)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(duplicates) { group ->
                val extra = group.items.drop(1)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Economia estimada: ${formatFileSize(group.wastedBytes)}", style = MaterialTheme.typography.bodySmall)
                        extra.forEach { dup ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(dup.displayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    IconButton(onClick = { onDeleteItem(dup) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Excluir duplicata")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (blurCandidates.isNotEmpty()) {
            item {
                Text("Possíveis fotos desfocadas (${blurCandidates.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(blurCandidates, key = { it.item.id }) { candidate ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(candidate.item.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                "Nitidez: ${String.format(Locale.getDefault(), "%.1f", candidate.sharpnessScore)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            IconButton(onClick = { onDeleteItem(candidate.item) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Excluir foto")
                            }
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
    selectedIds: Set<Long>,
    modifier: Modifier = Modifier,
    onItemClick: (Int) -> Unit,
    onItemLongClick: (MediaItem) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(items.size, key = { idx -> "${items[idx].isVideo}_${items[idx].id}" }) { index ->
            val item = items[index]
            val isSelected = item.id in selectedIds
            MediaGridTile(
                item = item,
                isSelected = isSelected,
                onClick = { onItemClick(index) },
                onLongClick = { onItemLongClick(item) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridTile(
    item: MediaItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(item.uri, item.isVideo) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .crossfade(true)
            .apply {
                if (item.isVideo) decoderFactory(VideoFrameDecoder.Factory())
            }
            .build()
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .background(Color.DarkGray)
            .then(
                if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary)
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Selecionado",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .background(Color.White, CircleShape)
            )
        }
        if (item.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Vídeo",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun VaultScreen(
    unlocked: Boolean,
    entries: List<VaultEntry>,
    modifier: Modifier = Modifier,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onOpenEntry: (VaultEntry) -> Unit,
    onDeleteEntry: (VaultEntry) -> Unit
) {
    if (!unlocked) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("Cofre criptografado (AES-256)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onUnlock) {
                Text("Desbloquear com biometria")
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${entries.size} item(ns) no cofre", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onLock) { Text("Bloquear") }
        }

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Use o cadeado na seleção ou no visualizador para guardar fotos.")
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.file.absolutePath }) { entry ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onOpenEntry(entry) }
                            .padding(10.dp)
                    ) {
                        Text(entry.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { onDeleteEntry(entry) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remover do cofre")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultBytesViewer(bytes: ByteArray, onBack: () -> Unit) {
    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = { Text("Item do Cofre", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = bytes,
                contentDescription = "Mídia criptografada",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AlbumCard(album: MediaAlbum, onClick: () -> Unit) {
    val context = LocalContext.current
    val request = remember(album.coverUri, album.coverIsVideo) {
        ImageRequest.Builder(context)
            .data(album.coverUri)
            .crossfade(true)
            .apply {
                if (album.coverIsVideo) decoderFactory(VideoFrameDecoder.Factory())
            }
            .build()
    }

    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.DarkGray)
        ) {
            AsyncImage(
                model = request,
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.count} itens",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenMediaPager(
    items: List<MediaItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    onShare: (MediaItem, Boolean) -> Unit,
    onMoveToVault: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })
    val currentItem = items[pagerState.currentPage]
    var showInfo by remember { mutableStateOf(false) }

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
                    if (currentItem.width > 0 && currentItem.height > 0) {
                        InfoRow("Resolução", "${currentItem.width} × ${currentItem.height}")
                    }
                    InfoRow("Tipo", currentItem.mimeType)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) { Text("Fechar") }
            }
        )
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentItem.displayName,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { showInfo = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Detalhes", tint = Color.White)
                    }
                    IconButton(onClick = { onMoveToVault(currentItem) }) {
                        Icon(Icons.Default.Lock, contentDescription = "Mover ao Cofre", tint = Color.White)
                    }
                    if (!currentItem.isVideo) {
                        IconButton(onClick = { onShare(currentItem, true) }) {
                            Icon(Icons.Default.Shield, contentDescription = "Compartilhar sem GPS/EXIF", tint = Color.White)
                        }
                    }
                    IconButton(onClick = { onShare(currentItem, false) }) {
                        Icon(Icons.Default.Share, contentDescription = "Compartilhar original", tint = Color.White)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        IconButton(onClick = { onDelete(currentItem) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black.copy(alpha = 0.7f))
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black)
        ) { page ->
            val item = items[page]
            if (item.isVideo) {
                VideoPlayerBox(uri = item.uri)
            } else {
                ZoomableImage(item = item)
            }
        }
    }
}

@Composable
private fun ZoomableImage(item: MediaItem) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    val request = remember(item.uri) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale > 1f) Offset(offset.x + pan.x, offset.y + pan.y) else Offset.Zero
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun VideoPlayerBox(uri: Uri) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(uri)
                    setOnPreparedListener { it.isLooping = false }
                    start()
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "$label:", fontWeight = FontWeight.SemiBold)
        Text(text = value, modifier = Modifier.weight(1f))
    }
}
