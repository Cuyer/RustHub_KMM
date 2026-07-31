package pl.cuyer.rusthub.android.feature.farming

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import java.util.concurrent.Executors
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppOutlinedButton
import pl.cuyer.rusthub.android.designsystem.GeneChip
import pl.cuyer.rusthub.android.designsystem.GeneStringRow
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.data.farming.GeneFrame
import pl.cuyer.rusthub.data.farming.GeneScanDiagnostics
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.ScannedSlot
import pl.cuyer.rusthub.presentation.features.farming.GeneScannerAction
import pl.cuyer.rusthub.presentation.features.farming.GeneScannerState
import pl.cuyer.rusthub.util.CrashReporter

private const val GuideWidthFraction = 0.9f

/** Enough to read a hint over a bright scene without hiding what is behind it. */
private const val ScrimAlpha = 0.85f

private val GuideStroke = 2.dp
private val PermissionIconSize = 48.dp
private val ReviewMarkerSize = 16.dp
private val PanelMaxWidth = 480.dp
private val ShutterSize = 72.dp
private val ShutterInset = 32.dp

/**
 * Longest side a still is scaled down to before it is packed into an int array.
 *
 * A sensor's full output would cost hundreds of megabytes at four bytes a
 * pixel, but cropping too hard defeats the point of capturing a still at all:
 * the gene row is around a sixth of a normal shot, so every halving of the
 * frame halves the letters with it, and they start near the size at which they
 * stop resolving.
 */
private const val MaxFrameSide = 3500

private val HarmfulGenes = Gene.entries.filterNot { it.isBeneficial }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GeneScannerScreen(
    state: State<GeneScannerState>,
    onAction: (GeneScannerAction) -> Unit,
    onCapture: (GeneFrame) -> Unit,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The controller is an application-scoped singleton, so without binding it
    // to this composable's activity it has nothing to launch the system dialog
    // from and providePermission fails silently — the request button does
    // nothing at all. Every other permission-requesting screen binds it too.
    val permissionsController = koinInject<PermissionsController>()
    BindEffect(permissionsController)

    // Granting the permission from system settings does not restart the process,
    // so without re-checking on resume the denial panel would be a dead end for
    // the rest of the screen's life — including the route the screen itself
    // sends the player down.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onAction(GeneScannerAction.OnResume)
    }

    // A screenshot beats a photograph of a screen outright — no glare, no
    // moire, no focus to miss, and the letters are already pixel-exact. For a
    // game played at a desk it is likely the shorter road.
    val context = LocalContext.current
    val currentOnCapture by rememberUpdatedState(onCapture)
    val scope = rememberCoroutineScope()
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                withContext(Dispatchers.Default) { context.readGeneFrame(uri) }
                    ?.let(currentOnCapture)
            }
        }
    }

    Scaffold(
        modifier = modifier.testTag(TestTags.GENE_SCANNER_ROOT),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                // The app's bars are transparent because they sit over the
                // painted background. Over a live viewfinder that reads as the
                // preview eating into the bar, so this one gets a surface of
                // its own to stay legible against whatever is in shot.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Text(
                        text = stringResource(SharedRes.strings.gene_scanner.resourceId),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            pickImage.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = stringResource(
                                SharedRes.strings.pick_from_gallery.resourceId
                            ),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                SharedRes.strings.navigate_up.resourceId
                            ),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val current = state.value
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (current.isPermissionGranted) {
                CameraViewfinder(
                    onCapture = onCapture,
                    modifier = Modifier.fillMaxSize(),
                )
                GeneFramingGuide()
                if (current.isScanning && current.notFound) {
                    ScanProgressHint(
                        diagnostics = current.diagnostics,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            } else {
                CameraPermissionPanel(
                    isDenied = current.isPermissionDenied,
                    onRequest = { onAction(GeneScannerAction.OnRequestPermission) },
                )
            }
            current.result?.let { result ->
                ScanReviewPanel(
                    result = result,
                    isSaving = current.isSaving,
                    onAction = onAction,
                )
            }
            if (current.batch.isNotEmpty()) {
                BatchReviewPanel(
                    genomes = current.batch,
                    isSaving = current.isSaving,
                    onAction = onAction,
                )
            }
        }
    }
}

/**
 * A bound back camera drawn into a [PreviewView], plus the analyser that feeds
 * [onCapture]. Binding lives in a [DisposableEffect] so the camera is released the
 * moment the screen leaves composition rather than whenever the process gets
 * around to it — a still-bound camera keeps the hardware and its indicator on.
 */
@Composable
private fun CameraViewfinder(
    onCapture: (GeneFrame) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCapture by rememberUpdatedState(onCapture)
    val previewView = remember(context) {
        PreviewView(context).apply {
            // TextureView rather than the default SurfaceView: the framing guide
            // and the review panel are Compose content drawn on top, and a
            // SurfaceView owns its own surface outside that draw order.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val capture = remember {
        ImageCapture.Builder()
            // The letters are small and the shot is deliberate, so latency
            // matters far less than getting a sharp, well-exposed frame.
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(context, lifecycleOwner, previewView) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener(
            {
                // The provider can resolve after the screen is gone; binding then
                // would attach a camera nothing is left to unbind.
                if (!disposed) {
                    runCatching {
                        val cameraProvider = future.get()
                        provider = cameraProvider
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            buildPreview(previewView),
                            capture,
                        )
                    }.onFailure { throwable -> CrashReporter.recordException(throwable) }
                }
            },
            ContextCompat.getMainExecutor(context),
        )

        onDispose {
            disposed = true
            provider?.unbindAll()
            executor.shutdown()
        }
    }

    Box(modifier = modifier) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        ShutterButton(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = ShutterInset),
            onClick = {
                capture.takePicture(
                    executor,
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            try {
                                image.toGeneFrame()?.let(currentOnCapture)
                            } finally {
                                // A leaked proxy starves the camera's buffer pool
                                // and it stops delivering altogether.
                                image.close()
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            CrashReporter.recordException(exception)
                        }
                    },
                )
            },
        )
    }
}

@Composable
private fun ShutterButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(ShutterSize),
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoCamera,
            contentDescription = stringResource(SharedRes.strings.scan_genes.resourceId),
        )
    }
}

private fun buildPreview(previewView: PreviewView): Preview =
    Preview.Builder().build().apply { surfaceProvider = previewView.surfaceProvider }

/**
 * Packs a captured still into a [GeneFrame], rotated upright and capped in size.
 *
 * The cap is not cosmetic: a full-resolution still is tens of megapixels, and at
 * four bytes a pixel the int array alone would run to hundreds of megabytes.
 * [MaxFrameSide] still leaves a gene letter far larger than the recogniser needs.
 */
private fun ImageProxy.toGeneFrame(): GeneFrame? {
    val source = runCatching { toBitmap() }.getOrNull() ?: return null
    val rotation = imageInfo.rotationDegrees
    val scale = minOf(
        1f,
        MaxFrameSide.toFloat() / maxOf(source.width, source.height),
    )
    val matrix = Matrix().apply {
        if (scale < 1f) postScale(scale, scale)
        if (rotation != 0) postRotate(rotation.toFloat())
    }
    val upright = if (matrix.isIdentity) {
        source
    } else {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
    val pixels = IntArray(upright.width * upright.height)
    upright.getPixels(pixels, 0, upright.width, 0, 0, upright.width, upright.height)
    return GeneFrame(upright.width, upright.height, pixels)
}

/**
 * Answers a shot that produced nothing.
 *
 * The player pressed a button, so silence is not an option — and the counts say
 * which of three different problems it was. Coloured regions at zero points at
 * the picture: light, distance, or a panel that is not blocks of colour.
 * Characters read but no gene strings means the text was legible and nothing in
 * it looked like six gene letters, which is a framing problem rather than an
 * exposure one.
 */
@Composable
private fun ScanProgressHint(
    diagnostics: GeneScanDiagnostics,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(spacing.medium)
            .widthIn(max = PanelMaxWidth),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surface.copy(alpha = ScrimAlpha),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(SharedRes.strings.scan_no_genes_found.resourceId),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(
                    SharedRes.strings.scan_diagnostics.resourceId,
                    diagnostics.colouredRegions,
                    diagnostics.charactersRead,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Gene strings read as text. Several usually land at once — that is the point
 * of reading from a written list rather than one plant at a time — so this
 * reviews them together and saves them in one go.
 */
@Composable
private fun BatchReviewPanel(
    genomes: ImmutableList<Genome>,
    isSaving: Boolean,
    onAction: (GeneScannerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = ScrimAlpha),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .padding(spacing.medium)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(
                    SharedRes.strings.gene_strings_found.resourceId,
                    genomes.size,
                ),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(
                text = stringResource(SharedRes.strings.gene_scan_review_warning.resourceId),
                modifier = Modifier.widthIn(max = PanelMaxWidth),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = PanelMaxWidth),
                verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                items(items = genomes, key = { it.symbols }) { genome ->
                    GeneStringRow(genome = genome, modifier = Modifier.fillMaxWidth())
                }
            }
            Row(
                modifier = Modifier.widthIn(max = PanelMaxWidth),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            ) {
                AppOutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(GeneScannerAction.OnRetake) },
                    enabled = !isSaving,
                ) {
                    Text(stringResource(SharedRes.strings.retake.resourceId))
                }
                AppFilledButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(GeneScannerAction.OnConfirm) },
                    enabled = !isSaving,
                ) {
                    Text(stringResource(SharedRes.strings.save_all.resourceId))
                }
            }
        }
    }
}

/** Six outlines the player lines the in-game row up with, plus what to do. */
@Composable
private fun GeneFramingGuide(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(GuideWidthFraction),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Gene.SLOTS.toFloat()),
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            repeat(Gene.SLOTS) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(
                            width = GuideStroke,
                            // Fixed white rather than a scheme role: this sits on
                            // an arbitrary camera image, not on a themed surface.
                            color = Color.White,
                            shape = MaterialTheme.shapes.extraSmall,
                        )
                )
            }
        }
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.surface.copy(alpha = ScrimAlpha),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Text(
                text = stringResource(SharedRes.strings.gene_scanner_framing_hint.resourceId),
                modifier = Modifier.padding(
                    horizontal = spacing.xmedium,
                    vertical = spacing.xxmedium,
                ),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CameraPermissionPanel(
    isDenied: Boolean,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(max = PanelMaxWidth)
            .fillMaxSize()
            .padding(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoCamera,
            contentDescription = null,
            modifier = Modifier.size(PermissionIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(SharedRes.strings.camera_permission_rationale.resourceId),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (isDenied) {
            Text(
                text = stringResource(SharedRes.strings.camera_permission_denied.resourceId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        AppFilledButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onRequest,
        ) {
            Text(stringResource(SharedRes.strings.allow_camera_access.resourceId))
        }
    }
}

/**
 * The frozen proposal. Opaque on purpose: a live preview behind it would keep
 * moving while the player checks six letters that no longer come from it.
 */
@Composable
private fun ScanReviewPanel(
    result: GeneScanResult,
    isSaving: Boolean,
    onAction: (GeneScannerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterVertically),
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = PanelMaxWidth)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                result.slots.forEachIndexed { index, slot ->
                    ScannedSlotChip(
                        slot = slot,
                        modifier = Modifier.weight(1f),
                        // Confirm reads the genome as it was when the save
                        // started, so a slot edited afterwards would show
                        // something the saved clone does not have.
                        onClick = if (isSaving) {
                            null
                        } else {
                            { onAction(GeneScannerAction.OnSlotChange(index, slot.nextGene())) }
                        },
                    )
                }
            }
            Text(
                text = stringResource(SharedRes.strings.gene_scan_review_warning.resourceId),
                modifier = Modifier.widthIn(max = PanelMaxWidth),
                style = MaterialTheme.typography.bodySmall,
                color = if (result.needsReview) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier
                    .widthIn(max = PanelMaxWidth)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            ) {
                AppOutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(GeneScannerAction.OnRetake) },
                    enabled = !isSaving,
                ) {
                    Text(stringResource(SharedRes.strings.retake.resourceId))
                }
                AppFilledButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(GeneScannerAction.OnConfirm) },
                    enabled = result.isComplete,
                    isLoading = isSaving,
                ) {
                    Text(stringResource(SharedRes.strings.save_clone.resourceId))
                }
            }
        }
    }
}

@Composable
private fun ScannedSlotChip(
    slot: ScannedSlot,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
    ) {
        GeneChip(
            gene = slot.gene,
            modifier = Modifier.fillMaxWidth(),
            selected = slot.gene != null,
            onClick = onClick,
        )
        // The marker keeps its space either way, so a slot the player corrects
        // does not reflow the row out from under the next tap.
        Box(
            modifier = Modifier.size(ReviewMarkerSize),
            contentAlignment = Alignment.Center,
        ) {
            if (!slot.isConfident) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = stringResource(
                        SharedRes.strings.gene_slot_unreadable.resourceId
                    ),
                    modifier = Modifier.fillMaxSize(),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/**
 * Cycling stays inside the group the box's fill colour established: colour
 * survives blur and glare that destroy the letter, so a green slot can only ever
 * have been misread as another green gene.
 */
private fun ScannedSlot.nextGene(): Gene {
    val options = if (isBeneficial) Gene.beneficial else HarmfulGenes
    return options[(options.indexOfFirst { it == gene } + 1) % options.size]
}

/**
 * Decodes a picked image into a [GeneFrame], downscaled on the way in so a
 * large screenshot cannot blow the heap.
 *
 * `BitmapFactory` rather than `ImageDecoder`, which needs API 28 while this app
 * ships to 26. Bounds are read first so the full image is never allocated —
 * only the subsampled result is.
 */
private fun Context.readGeneFrame(uri: Uri): GeneFrame? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    // inSampleSize only honours powers of two, so halve until the long side
    // fits rather than computing a ratio the decoder would round anyway.
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > MaxFrameSide) sample *= 2

    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = contentResolver.openInputStream(uri).use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: return null

    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    GeneFrame(bitmap.width, bitmap.height, pixels)
}.getOrNull()
