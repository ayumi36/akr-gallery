package com.akirou.akrgallery

import android.app.Activity
import android.app.RecoverableSecurityException
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.spring
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .components {
                    add(VideoFrameDecoder.Factory())
                    add(ThumbKeyer())
                    add(ThumbFetcher.Factory(applicationContext))
                }
                .crossfade(false)
                .build()
        )
        enableEdgeToEdge()
        setContent { GalleryTheme { GalleryRoot() } }
    }
}

@Composable
fun GalleryRoot(vm: GalleryVm = viewModel()) {
    val ctx = LocalContext.current
    val perms = remember { mediaPermissions() }
    var hasAccess by remember { mutableStateOf(hasMediaAccess(ctx)) }
    var asked by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        hasAccess = hasMediaAccess(ctx)
        if (hasAccess) vm.refresh()
    }
    // Android 10 only: items left to delete, one system approval per item.
    var pending by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var retryTick by remember { mutableIntStateOf(0) }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT < 30 && pending.isNotEmpty()) {
                retryTick++
            } else {
                vm.selected = emptySet()
                vm.refresh()
            }
        } else {
            pending = emptyList()
            vm.refresh()
        }
    }
    fun legacyDelete(uris: List<Uri>) {
        val rest = ArrayList(uris)
        while (rest.isNotEmpty()) {
            try {
                ctx.contentResolver.delete(rest.first(), null, null)
                rest.removeAt(0)
            } catch (e: RecoverableSecurityException) {
                pending = rest.toList()
                deleteLauncher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
                return
            } catch (_: Exception) {
                rest.removeAt(0)
            }
        }
        pending = emptyList()
        vm.selected = emptySet()
        vm.refresh()
    }
    LaunchedEffect(retryTick) {
        if (retryTick > 0 && pending.isNotEmpty()) legacyDelete(pending)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = hasMediaAccess(ctx)
        if (hasAccess) vm.refresh()
    }
    LaunchedEffect(Unit) { if (!hasAccess) permLauncher.launch(perms) }

    BackHandler(enabled = vm.viewer == null && vm.selected.isNotEmpty()) { vm.selected = emptySet() }
    BackHandler(
        enabled = vm.viewer == null && vm.selected.isEmpty() && vm.tab == Tab.ALBUMS && vm.album != null
    ) { vm.closeAlbum() }

    val requestDelete: (List<Media>) -> Unit = { ms ->
        if (ms.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching {
                    val sender = MediaStore.createDeleteRequest(ctx.contentResolver, ms.map { it.uri }).intentSender
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
            } else {
                legacyDelete(ms.map { it.uri })
            }
        }
    }

    val favLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        vm.refresh()
    }
    // Android 11+: flips the system Favorites flag (the system asks for approval). Older: in-app list.
    val toggleFav: (Media) -> Unit = { m ->
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val sender = MediaStore.createFavoriteRequest(ctx.contentResolver, listOf(m.uri), !m.favorite).intentSender
                favLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
        } else {
            vm.toggleFav(m.id)
        }
    }

    val list = remember(
        vm.items, vm.tab, vm.album, vm.query,
        // New index entries only matter while searching, and not under an open viewer.
        if (vm.query.isNotBlank() && vm.viewer == null) vm.indexed else 0,
        // Un-favoriting must not pull the photo out from under an open viewer.
        if (vm.tab == Tab.FAVORITES && vm.viewer == null) vm.favs else null,
    ) { vm.visible() }
    val albums = remember(vm.items) { albumsOf(vm.items) }

    // Grow-from-tile open / shrink-back-to-tile close.
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val addToAlbum: (Media, Album?, String?) -> Unit = { m, a, n ->
        scope.launch {
            val ok = withContext(Dispatchers.IO) { copyToAlbum(ctx, m, a, n) }
            Toast.makeText(
                ctx,
                if (ok) "Added to ${a?.name ?: n}" else "Couldn't add to that album",
                Toast.LENGTH_SHORT,
            ).show()
            if (ok) vm.refresh()
        }
    }
    val heroes = remember { mutableStateListOf<HeroAnim>() }
    var closing by remember { mutableStateOf(false) }
    // Critically damped spring: keeps its velocity when interrupted, so it can be re-targeted.
    val heroSpec = remember { spring<Float>(dampingRatio = 1f, stiffness = 420f) }

    val openItem: (Int) -> Unit = open@{ i ->
        if (vm.viewer != null) return@open
        val m = list.getOrNull(i) ?: return@open
        val h = HeroAnim(m, tileBounds(gridState, list, i))
        heroes.add(h)
        vm.viewer = i
        scope.launch {
            // If a close takes this flight over, animateTo is cancelled and the close removes it.
            h.progress.animateTo(1f, heroSpec)
            heroes.remove(h)
        }
    }
    val closeViewer: () -> Unit = close@{
        if (closing) return@close
        val i = vm.viewer ?: return@close
        val m = list.getOrNull(i)
        if (m == null) {
            vm.viewer = null
            return@close
        }
        closing = true
        scope.launch {
            revealTile(gridState, list, i)
            withFrameNanos { }
            val to = tileBounds(gridState, list, i)
            // Still opening? Turn that flight around from where it is instead of restarting.
            val h = heroes.lastOrNull { it.opening && it.m.id == m.id }
                ?: HeroAnim(m, to).also {
                    it.progress.snapTo(1f)
                    heroes.add(it)
                }
            h.from = to
            h.opening = false
            // The grid is usable again right away, a new tile can open while this one shrinks.
            vm.viewer = null
            closing = false
            h.progress.animateTo(0f, heroSpec)
            heroes.remove(h)
        }
    }
    BackHandler(enabled = vm.viewer != null) { closeViewer() }

    Box(Modifier.fillMaxSize()) {
        if (!hasAccess) {
            PermissionScreen(
                asked = asked,
                onAllow = { permLauncher.launch(perms) },
                onSettings = { openAppSettings(ctx) },
            )
        } else {
            Shell(vm = vm, list = list, gridState = gridState, onOpen = openItem, onDelete = requestDelete)
            val vi = vm.viewer
            if (vi != null && list.isNotEmpty()) {
                // Hidden while the hero image is flying; the real pager takes over when it lands.
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (heroes.any { it.opening }) 0f else 1f }) {
                    Viewer(
                        list = list,
                        start = vi,
                        onClose = closeViewer,
                        onPage = { vm.viewer = it },
                        onShare = { shareMedia(ctx, listOf(it)) },
                        onDelete = { requestDelete(listOf(it)) },
                        isFav = vm::isFav,
                        albums = albums,
                        onFav = toggleFav,
                        onAdd = addToAlbum,
                    )
                }
            }
            for (h in heroes) key(h) { HeroOverlay(h) }
        }
    }
}

@Composable
private fun PermissionScreen(asked: Boolean, onAllow: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PhotoLibrary, null,
                Modifier.size(42.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Photos & videos access",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Gallery needs access to show your photos and videos. Nothing leaves your phone.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAllow) { Text("Allow access") }
        if (asked) TextButton(onClick = onSettings) { Text("Open settings") }
    }
}
