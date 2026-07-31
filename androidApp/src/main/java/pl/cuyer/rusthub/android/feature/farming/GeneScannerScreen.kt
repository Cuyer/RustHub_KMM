package pl.cuyer.rusthub.android.feature.farming

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.collections.immutable.ImmutableList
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

/**
 * Analyser resolution. The default 640x480 leaves a gene letter roughly a dozen
 * pixels tall at arm's length, which is below what the recogniser can read.
 */
private val AnalysisResolution = Size(1280, 720)

private const val GuideWidthFraction = 0.9f

/** Enough to read a hint over a bright scene without hiding what is behind it. */
private const val ScrimAlpha = 0.85f

private val GuideStroke = 2.dp
private val PermissionIconSize = 48.dp
private val ReviewMarkerSize = 16.dp
private val PanelMaxWidth = 480.dp

/** Alpha for the frame's packed pixels; the analyser never reports transparency. */
private val OpaqueAlpha = 0xFF shl 24

private val HarmfulGenes = Gene.entries.filterNot { it.isBeneficial }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GeneScannerScreen(
    state: State<GeneScannerState>,
    onAction: (GeneScannerAction) -> Unit,
    onFrame: (GeneFrame) -> Unit,
    canAcceptFrame: () -> Boolean,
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
                    canAcceptFrame = canAcceptFrame,
                    onFrame = onFrame,
                    modifier = Modifier.fillMaxSize(),
                )
                GeneFramingGuide()
                if (current.isScanning) {
                    ScanProgressHint(
                        diagnostics = current.diagnostics,
                        modifier = Modifier.align(Alignment.BottomCenter),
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
 * [onFrame]. Binding lives in a [DisposableEffect] so the camera is released the
 * moment the screen leaves composition rather than whenever the process gets
 * around to it — a still-bound camera keeps the hardware and its indicator on.
 */
@Composable
private fun CameraViewfinder(
    canAcceptFrame: () -> Boolean,
    onFrame: (GeneFrame) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFrame by rememberUpdatedState(onFrame)
    val currentCanAcceptFrame by rememberUpdatedState(canAcceptFrame)
    val previewView = remember(context) {
        PreviewView(context).apply {
            // TextureView rather than the default SurfaceView: the framing guide
            // and the review panel are Compose content drawn on top, and a
            // SurfaceView owns its own surface outside that draw order.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(context, lifecycleOwner, previewView) {
        // One analysis thread, and at most one frame on it: the view model drops
        // frames while a read is in flight, so nothing queues behind it.
        val executor = Executors.newSingleThreadExecutor()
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
                            buildAnalysis(
                                executor = executor,
                                canAcceptFrame = { currentCanAcceptFrame() },
                            ) { frame -> currentOnFrame(frame) },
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

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

private fun buildPreview(previewView: PreviewView): Preview =
    Preview.Builder().build().apply { setSurfaceProvider(previewView.surfaceProvider) }

private fun buildAnalysis(
    executor: Executor,
    canAcceptFrame: () -> Boolean,
    onFrame: (GeneFrame) -> Unit,
): ImageAnalysis {
    val analysis = ImageAnalysis.Builder()
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        AnalysisResolution,
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    )
                )
                .build()
        )
        // Reading a row takes far longer than the gap between frames, so a queued
        // frame would only ever be answered once it was already stale.
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        // Lets CameraX do the colour conversion on its own pipeline instead of
        // hand-rolling YUV→RGB per frame here.
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .build()
    analysis.setAnalyzer(executor) { image ->
        try {
            // Asked before converting, not after. Packing a frame allocates a
            // multi-megabyte array and touches every pixel; with KEEP_ONLY_LATEST
            // the analyser runs back-to-back at sensor rate, so doing that work
            // for frames that are then dropped burns it continuously — including
            // the whole time a proposal sits frozen and every frame is discarded.
            if (canAcceptFrame()) onFrame(image.toGeneFrame())
        } finally {
            // CameraX hands out a small fixed pool of buffers. Leaking one starves
            // the pool and the camera stops delivering frames altogether.
            image.close()
        }
    }
    return analysis
}

/**
 * Repack one analyser frame as upright, packed ARGB.
 *
 * `rotationDegrees` is folded into the write index rather than corrected later:
 * the sensor is mounted landscape while the phone is held portrait, and a row of
 * six gene boxes read sideways is not a row the detector can find at all.
 */
private fun ImageProxy.toGeneFrame(): GeneFrame {
    val plane = planes[0]
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val rotation = imageInfo.rotationDegrees
    val quarterTurn = rotation == 90 || rotation == 270
    val frameWidth = if (quarterTurn) height else width
    val frameHeight = if (quarterTurn) width else height
    val pixels = IntArray(frameWidth * frameHeight)
    val row = ByteArray(rowStride)
    // Every source row lands on a straight line of the destination; the rotation
    // only decides where that line starts and which way it walks.
    val step = when (rotation) {
        90 -> frameWidth
        180 -> -1
        270 -> -frameWidth
        else -> 1
    }
    buffer.rewind()
    for (y in 0 until height) {
        val rowStart = y * rowStride
        if (rowStart >= buffer.limit()) break
        buffer.position(rowStart)
        // The last row is often short of a full stride. Reading only what is
        // there and walking no further keeps the previous row's bytes, still
        // sitting in this reused buffer, out of the frame.
        val available = minOf(rowStride, buffer.remaining())
        buffer.get(row, 0, available)
        val readable = minOf(width, available / pixelStride)
        var target = when (rotation) {
            90 -> frameWidth - 1 - y
            180 -> (frameHeight - y) * frameWidth - 1
            270 -> (frameHeight - 1) * frameWidth + y
            else -> y * frameWidth
        }
        var source = 0
        // A plain loop rather than `repeat`: a lambda would box both cursors into
        // a Ref on every one of the frame's million-odd pixels.
        for (x in 0 until readable) {
            pixels[target] = OpaqueAlpha or
                ((row[source].toInt() and 0xFF) shl 16) or
                ((row[source + 1].toInt() and 0xFF) shl 8) or
                (row[source + 2].toInt() and 0xFF)
            source += pixelStride
            target += step
        }
    }
    return GeneFrame(frameWidth, frameHeight, pixels)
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
 * Tells the player what the last frame actually contained.
 *
 * Without it an empty viewfinder is indistinguishable from a broken one, and
 * "it never scans anything" has nowhere to go. Coloured regions at zero points
 * at the picture — light, distance, or a panel that is not solid blocks of
 * colour. Regions found but no row means they are there and not lining up,
 * which is framing. Characters read with no gene strings means the text is
 * legible but nothing in it looks like six gene letters.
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
                text = stringResource(SharedRes.strings.scan_nothing_yet.resourceId),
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
