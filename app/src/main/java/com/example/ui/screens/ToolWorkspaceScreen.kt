package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import android.graphics.Bitmap
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.pdf.PdfEngine
import com.example.data.pdf.PdfRenderErrorType
import com.example.data.pdf.PdfRenderOutcome
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ads.findActivity
import com.example.core.formatFileSize
import com.example.security.SecurityUtils
import com.example.data.local.PdfRecordEntity
import com.example.data.model.AiSummaryUiState
import com.example.data.model.CompressionLevel
import com.example.data.model.OrganizedPageItem
import com.example.data.model.PdfToolType
import com.example.data.model.PickedPdfInfo
import com.example.data.model.ScanFilterMode
import com.example.data.model.SignaturePlacement
import com.example.data.model.SplitWorkspaceMode
import com.example.data.model.TargetSizeUnit
import com.example.ui.components.AnimatedOptionChip
import com.example.ui.components.AnimatedSelectableCard
import com.example.ui.components.FittedSingleLineText
import com.example.ui.components.ShimmerBox
import com.example.ui.components.ShimmerTextLine
import com.example.ui.components.SignaturePad
import com.example.ui.components.bringIntoViewAboveKeyboard
import com.example.ui.components.pressScaleEffect
import com.example.ui.components.rememberPaperlyHaptics
import com.example.ui.components.renderSignatureBitmap
import com.example.ui.theme.PaperlyEmerald
import com.example.ui.theme.PaperlyIndigo
import com.example.ui.theme.PaperlyViolet
import com.example.ui.viewmodel.PaperlyViewModel
import com.example.ui.viewmodel.WorkspaceUiState
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWorkspaceScreen(
    workspace: WorkspaceUiState,
    recentRecords: List<PdfRecordEntity>,
    aiSummaryState: AiSummaryUiState,
    isPro: Boolean,
    aiSummaryCredits: Int,
    onUpgradeProClick: () -> Unit,
    onOpenMultiShotCamera: () -> Unit,
    viewModel: PaperlyViewModel,
    onBack: () -> Unit,
    onProcessingComplete: (Long) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptics = rememberPaperlyHaptics()
    val tool = workspace.activeTool
    val aiCooldownSeconds by viewModel.aiCooldownSeconds.collectAsStateWithLifecycle()

    LaunchedEffect(aiSummaryState) {
        if (aiSummaryState is AiSummaryUiState.Success) {
            haptics.confirmSuccess()
        }
    }

    val signatureStrokes = remember { mutableStateListOf<List<Offset>>() }
    var signatureCanvasSize by remember { mutableStateOf(IntSize.Zero) }
    var isLaunchingSmartScanner by remember { mutableStateOf(false) }

    val openMultiplePdfsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.addPickedPdfUris(uris)
    }

    val openSinglePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addPickedPdfUris(listOf(uri))
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importScanImageUris(uris, fromSmartScan = false)
        }
    }

    val smartScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        isLaunchingSmartScanner = false
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (pageUris.isNotEmpty()) {
                viewModel.importScanImageUris(pageUris, fromSmartScan = true)
            }
        }
    }

    fun launchSmartDocumentScanner() {
        val hostActivity = activity
        if (hostActivity == null) {
            viewModel.postMessage("Unable to launch Smart Scanner right now.")
            return
        }
        isLaunchingSmartScanner = true
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .build()
        val scanner = GmsDocumentScanning.getClient(options)
        scanner.getStartScanIntent(hostActivity)
            .addOnSuccessListener { intentSender ->
                smartScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { err ->
                isLaunchingSmartScanner = false
                viewModel.postMessage(
                    SecurityUtils.toSafeUserMessage(
                        err,
                        "Smart Document Scanner is unavailable on this device. Try Normal Photo mode."
                    )
                )
            }
    }

    val toolTitle = when (tool) {
        PdfToolType.MERGE -> stringResource(R.string.tool_merge_title)
        PdfToolType.SPLIT -> stringResource(R.string.tool_split_title)
        PdfToolType.COMPRESS -> stringResource(R.string.tool_compress_title)
        PdfToolType.SCAN -> stringResource(R.string.tool_scan_title)
        PdfToolType.IMAGE_TO_PDF -> stringResource(R.string.tool_img2pdf_title)
        PdfToolType.AI_SUMMARIZE -> stringResource(R.string.tool_ai_title)
        PdfToolType.SIGN -> stringResource(R.string.tool_sign_title)
        PdfToolType.LOCK -> stringResource(R.string.tool_lock_title)
    }

    val canProcess = when (tool) {
        PdfToolType.MERGE -> workspace.selectedPdfs.size >= 2
        PdfToolType.SPLIT -> if (workspace.splitMode == SplitWorkspaceMode.ORGANIZE) {
            workspace.selectedPdfs.isNotEmpty() && workspace.organizedPages.isNotEmpty()
        } else {
            workspace.selectedPdfs.isNotEmpty() && workspace.splitPageRange.isNotBlank()
        }
        PdfToolType.COMPRESS -> workspace.selectedPdfs.isNotEmpty()
        PdfToolType.SCAN, PdfToolType.IMAGE_TO_PDF -> workspace.scanImageUris.isNotEmpty()
        PdfToolType.SIGN -> workspace.selectedPdfs.isNotEmpty() && signatureStrokes.isNotEmpty()
        PdfToolType.LOCK -> workspace.selectedPdfs.isNotEmpty() &&
            workspace.lockPassword.length >= 4 &&
            workspace.lockPassword == workspace.lockConfirmPassword
        PdfToolType.AI_SUMMARIZE -> workspace.selectedPdfs.isNotEmpty()
    } && !workspace.processing.isProcessing

    val showProcessAction = tool != PdfToolType.AI_SUMMARIZE &&
        !((tool == PdfToolType.SCAN || tool == PdfToolType.IMAGE_TO_PDF) &&
            workspace.scanImageUris.isEmpty() &&
            !workspace.processing.isProcessing)

    val workspaceListState = rememberLazyListState()
    val hapticFeedback = LocalHapticFeedback.current
    var draggingPdfId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var previewingMergePdf by remember { mutableStateOf<PickedPdfInfo?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = toolTitle, style = MaterialTheme.typography.titleLarge)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = if (tool == PdfToolType.AI_SUMMARIZE) "Gemini AI" else "100% Local",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.lightTap()
                            onBack()
                        },
                        modifier = Modifier.testTag("workspace_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = workspaceListState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .graphicsLayer {},
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = if (imeVisible) 140.dp else 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Error banner
                workspace.processing.errorMessage?.let { errorMsg ->
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (tool == PdfToolType.SCAN || tool == PdfToolType.IMAGE_TO_PDF) {
                    item {
                        ScanWorkspaceContent(
                            imageUris = workspace.scanImageUris,
                            filterMode = workspace.scanFilterMode,
                            outputName = workspace.outputFileName,
                            isLaunchingSmartScanner = isLaunchingSmartScanner,
                            isGalleryFirstMode = tool == PdfToolType.IMAGE_TO_PDF,
                            onSmartScan = { launchSmartDocumentScanner() },
                            onOpenMultiShotCamera = onOpenMultiShotCamera,
                            onPickFromGallery = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onMoveLeft = viewModel::moveScanImageLeft,
                            onMoveRight = viewModel::moveScanImageRight,
                            onRemoveImage = viewModel::removeScanImageAt,
                            onClearAll = viewModel::clearScanImages,
                            onSelectFilterMode = viewModel::selectScanFilterMode,
                            onOutputNameChange = viewModel::updateOutputFileName
                        )
                    }
                } else {
                    // PDF File Picker Card
                    item {
                        PdfFilePickerSection(
                            tool = tool,
                            selectedPdfs = workspace.selectedPdfs,
                            recentRecords = recentRecords,
                            onPickFromDevice = {
                                if (tool == PdfToolType.MERGE) {
                                    openMultiplePdfsLauncher.launch(arrayOf("application/pdf"))
                                } else {
                                    openSinglePdfLauncher.launch(arrayOf("application/pdf"))
                                }
                            },
                            onPickRecent = viewModel::selectExistingRecord
                        )
                    }

                    // Selected PDF List (finger drag-to-reorder + View preview for Merge)
                    if (workspace.selectedPdfs.isNotEmpty()) {
                        itemsIndexed(workspace.selectedPdfs, key = { _, item -> item.id }) { index, pdf ->
                            val currentIndex by rememberUpdatedState(index)
                            val currentPdfs by rememberUpdatedState(workspace.selectedPdfs)
                            val isDragging = draggingPdfId == pdf.id

                            val cardModifier = if (isDragging) {
                                Modifier
                                    .zIndex(1f)
                                    .graphicsLayer {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        shadowElevation = 14f
                                    }
                            } else {
                                Modifier.animateItem()
                            }

                            val dragHandleModifier = if (tool == PdfToolType.MERGE) {
                                Modifier.pointerInput(pdf.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingPdfId = pdf.id
                                            dragOffsetY = 0f
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragEnd = {
                                            draggingPdfId = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingPdfId = null
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val visible = workspaceListState.layoutInfo.visibleItemsInfo
                                            val currentInfo = visible.firstOrNull { it.key == pdf.id }
                                                ?: return@detectDragGestures

                                            if (dragOffsetY > 0f && currentIndex < currentPdfs.lastIndex) {
                                                val nextId = currentPdfs[currentIndex + 1].id
                                                val nextInfo = visible.firstOrNull { it.key == nextId }
                                                val swapStep = (nextInfo?.size ?: currentInfo.size).toFloat()
                                                if (dragOffsetY >= swapStep * 0.55f) {
                                                    viewModel.movePdf(currentIndex, currentIndex + 1)
                                                    dragOffsetY -= swapStep
                                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (dragOffsetY < 0f && currentIndex > 0) {
                                                val prevId = currentPdfs[currentIndex - 1].id
                                                val prevInfo = visible.firstOrNull { it.key == prevId }
                                                val swapStep = (prevInfo?.size ?: currentInfo.size).toFloat()
                                                if (dragOffsetY <= -swapStep * 0.55f) {
                                                    viewModel.movePdf(currentIndex, currentIndex - 1)
                                                    dragOffsetY += swapStep
                                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    )
                                }
                            } else {
                                Modifier
                            }

                            SelectedPdfItemCard(
                                pdf = pdf,
                                index = index,
                                showMergeActions = tool == PdfToolType.MERGE,
                                isDragging = isDragging,
                                dragHandleModifier = dragHandleModifier,
                                onPreview = { previewingMergePdf = pdf },
                                onRemove = { viewModel.removePdfAt(index) },
                                modifier = cardModifier
                            )
                        }
                    }

                    // Tool-specific controls
                    when (tool) {
                        PdfToolType.MERGE -> {
                            item {
                                OutputNameField(
                                    value = workspace.outputFileName,
                                    onValueChange = viewModel::updateOutputFileName,
                                    helper = if (workspace.selectedPdfs.size < 2) "Select at least 2 PDF files to merge." else "Files will merge in the exact order shown above."
                                )
                            }
                        }

                        PdfToolType.SPLIT -> {
                            workspace.selectedPdfs.firstOrNull()?.let { pdf ->
                                item {
                                    SplitControlsCard(
                                        pdf = pdf,
                                        workspace = workspace,
                                        viewModel = viewModel,
                                        onRangeChange = viewModel::updateSplitPageRange,
                                        onOutputNameChange = viewModel::updateOutputFileName
                                    )
                                }
                            }
                        }

                        PdfToolType.COMPRESS -> {
                            workspace.selectedPdfs.firstOrNull()?.let { pdf ->
                                item {
                                    CompressControlsCard(
                                        pdf = pdf,
                                        selectedLevel = workspace.compressionLevel,
                                        useExactTarget = workspace.compressUseExactTarget,
                                        targetValue = workspace.compressTargetValue,
                                        targetUnit = workspace.compressTargetUnit,
                                        outputName = workspace.outputFileName,
                                        onSelectLevel = viewModel::updateCompressionLevel,
                                        onTargetConfigChange = viewModel::updatePdfTargetCompression,
                                        onOutputNameChange = viewModel::updateOutputFileName
                                    )
                                }
                            }
                        }

                        PdfToolType.SIGN -> {
                            workspace.selectedPdfs.firstOrNull()?.let { pdf ->
                                item {
                                    SignControlsCard(
                                        pdf = pdf,
                                        workspace = workspace,
                                        strokes = signatureStrokes,
                                        canvasSize = signatureCanvasSize,
                                        onPageChange = viewModel::updateSignTargetPage,
                                        onPlacementChange = viewModel::updateSignPlacement,
                                        onTransformChange = viewModel::updateSignTransform,
                                        onStrokeAdded = { signatureStrokes.add(it) },
                                        onClearStrokes = { signatureStrokes.clear() },
                                        onCanvasSizeChanged = { signatureCanvasSize = it },
                                        onOutputNameChange = viewModel::updateOutputFileName
                                    )
                                }
                            }
                        }

                        PdfToolType.LOCK -> {
                            workspace.selectedPdfs.firstOrNull()?.let { _ ->
                                item {
                                    LockControlsCard(
                                        password = workspace.lockPassword,
                                        confirmPassword = workspace.lockConfirmPassword,
                                        outputName = workspace.outputFileName,
                                        onPasswordChange = viewModel::updateLockPassword,
                                        onConfirmPasswordChange = viewModel::updateLockConfirmPassword,
                                        onOutputNameChange = viewModel::updateOutputFileName
                                    )
                                }
                            }
                        }

                        PdfToolType.AI_SUMMARIZE -> {
                            item {
                                AiSummarizeWorkspaceSection(
                                    selectedPdf = workspace.selectedPdfs.firstOrNull(),
                                    aiState = aiSummaryState,
                                    isPro = isPro,
                                    aiSummaryCredits = aiSummaryCredits,
                                    aiCooldownSeconds = aiCooldownSeconds,
                                    onSummarizeClick = viewModel::summarizeSelectedPdf,
                                    onUpgradeProClick = onUpgradeProClick,
                                    onCopySummary = { summaryText ->
                                        haptics.lightTap()
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(
                                            ClipData.newPlainText(
                                                "Paperly AI Summary",
                                                stripMarkdownForPlainText(summaryText)
                                            )
                                        )
                                        viewModel.postMessage("Summary copied to clipboard")
                                    },
                                    onShareSummary = { summaryText ->
                                        haptics.lightTap()
                                        runCatching {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Paperly AI Summary")
                                                putExtra(Intent.EXTRA_TEXT, stripMarkdownForPlainText(summaryText))
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share summary"))
                                        }.onFailure {
                                            viewModel.postMessage("Unable to share summary right now.")
                                        }
                                    },
                                    onExportPdf = { fileName, summaryText ->
                                        haptics.lightTap()
                                        viewModel.exportSummaryAsPdf(
                                            sourceFileName = fileName,
                                            summaryText = summaryText,
                                            onSuccess = onProcessingComplete
                                        )
                                    }
                                )
                            }
                        }

                        PdfToolType.SCAN, PdfToolType.IMAGE_TO_PDF -> Unit
                    }
                }

                if (showProcessAction) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnimatedVisibility(visible = workspace.processing.isProcessing) {
                                val animatedProgress by animateFloatAsState(
                                    targetValue = workspace.processing.progress.coerceIn(0f, 1f),
                                    label = "pdf_progress"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = workspace.processing.message.ifBlank { "Processing..." },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${(animatedProgress * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { animatedProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .testTag("process_progress_bar")
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    haptics.lightTap()
                                    val sigBmp = if (tool == PdfToolType.SIGN) {
                                        renderSignatureBitmap(signatureStrokes, signatureCanvasSize)
                                    } else {
                                        null
                                    }
                                    viewModel.processActiveTool(
                                        signatureBitmap = sigBmp,
                                        onSuccess = onProcessingComplete
                                    )
                                },
                                enabled = canProcess,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("process_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                val ctaLabel = when {
                                    workspace.processing.isProcessing -> "Processing..."
                                    tool == PdfToolType.SPLIT && workspace.splitMode == SplitWorkspaceMode.ORGANIZE ->
                                        "Save Organized PDF (${workspace.organizedPages.size} pages)"
                                    else -> stringResource(R.string.process_pdf)
                                }
                                FittedSingleLineText(
                                    text = ctaLabel,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewingMergePdf?.let { pdf ->
        MergePdfPreviewModal(
            pdf = pdf,
            pdfEngine = viewModel.pdfEngine,
            onDismiss = { previewingMergePdf = null }
        )
    }
}

@Composable
private fun PdfFilePickerSection(
    tool: PdfToolType,
    selectedPdfs: List<PickedPdfInfo>,
    recentRecords: List<PdfRecordEntity>,
    onPickFromDevice: () -> Unit,
    onPickRecent: (PdfRecordEntity) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (tool == PdfToolType.MERGE) "Select PDFs to merge" else "Select a PDF file",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (tool == PdfToolType.MERGE) {
                            "${selectedPdfs.size} file(s) queued"
                        } else {
                            "Pick from device storage or your recent Paperly files"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onPickFromDevice,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("pick_pdf_file_button"),
                shape = RoundedCornerShape(13.dp)
            ) {
                Icon(
                    imageVector = if (selectedPdfs.isEmpty()) Icons.Filled.UploadFile else Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FittedSingleLineText(
                    text = if (tool == PdfToolType.MERGE) {
                        if (selectedPdfs.isEmpty()) "Choose PDF Files" else "Add More PDFs"
                    } else {
                        if (selectedPdfs.isEmpty()) "Choose PDF File" else "Replace PDF File"
                    }
                )
            }

            if (recentRecords.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quick pick from Recent PDFs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentRecords.take(6), key = { it.id }) { rec ->
                            AnimatedOptionChip(
                                label = rec.displayName,
                                selected = false,
                                onClick = { onPickRecent(rec) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.widthIn(max = 185.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedPdfItemCard(
    pdf: PickedPdfInfo,
    index: Int,
    showMergeActions: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onPreview: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("selected_pdf_item_$index"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDragging) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDragging) 6.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showMergeActions) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .then(dragHandleModifier)
                        .testTag("drag_handle_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Drag to reorder ${pdf.displayName}",
                        tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = pdf.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${pdf.pageCount} pages • ${formatFileSize(pdf.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showMergeActions) {
                IconButton(
                    onClick = onPreview,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("view_pdf_$index")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = "View ${pdf.displayName}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("remove_pdf_$index")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Remove ${pdf.displayName}")
            }
        }
    }
}

@Composable
private fun MergePdfPreviewModal(
    pdf: PickedPdfInfo,
    pdfEngine: PdfEngine,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .heightIn(min = 320.dp, max = 660.dp)
                .testTag("merge_pdf_preview_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pdf.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${pdf.pageCount} pages • ${formatFileSize(pdf.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("merge_pdf_preview_close")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close preview")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(count = pdf.pageCount.coerceAtLeast(1), key = { it }) { pageIdx ->
                        val outcome by produceState(
                            initialValue = PdfRenderOutcome(null, PdfRenderErrorType.NONE),
                            key1 = pdf.localPath,
                            key2 = pageIdx
                        ) {
                            value = pdfEngine.renderPageThumbnailWithStatus(
                                filePath = pdf.localPath,
                                pageIndex = pageIdx,
                                maxWidth = 900
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val bmp = outcome.bitmap?.takeIf { !it.isRecycled }
                                when {
                                    bmp != null -> {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Page ${pageIdx + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    outcome.errorType == PdfRenderErrorType.PASSWORD_PROTECTED -> {
                                        Text(
                                            text = "Password-protected PDF — unlock before previewing.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(24.dp)
                                        )
                                    }
                                    outcome.errorType == PdfRenderErrorType.CORRUPTED -> {
                                        Text(
                                            text = "Unable to render page ${pageIdx + 1}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(24.dp)
                                        )
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(220.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = "Page ${pageIdx + 1} of ${pdf.pageCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitControlsCard(
    pdf: PickedPdfInfo,
    workspace: WorkspaceUiState,
    viewModel: PaperlyViewModel,
    onRangeChange: (String) -> Unit,
    onOutputNameChange: (String) -> Unit
) {
    val haptics = rememberPaperlyHaptics()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedOptionChip(
                    label = "Extract Range",
                    selected = workspace.splitMode == SplitWorkspaceMode.RANGE,
                    onClick = { viewModel.setSplitMode(SplitWorkspaceMode.RANGE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("split_mode_range")
                )
                AnimatedOptionChip(
                    label = "Organize Pages",
                    selected = workspace.splitMode == SplitWorkspaceMode.ORGANIZE,
                    onClick = { viewModel.setSplitMode(SplitWorkspaceMode.ORGANIZE) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.ViewCarousel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("split_mode_organize")
                )
            }

            if (workspace.splitMode == SplitWorkspaceMode.RANGE) {
                Text(
                    text = "Pages to Extract (1–${pdf.pageCount})",
                    style = MaterialTheme.typography.titleSmall
                )

                OutlinedTextField(
                    value = workspace.splitPageRange,
                    onValueChange = onRangeChange,
                    label = { Text("Page range (e.g. 1-3, 5)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewAboveKeyboard()
                        .testTag("split_range_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = buildList {
                        add("Page 1" to "1")
                        if (pdf.pageCount >= 2) add("First 2" to "1-2")
                        if (pdf.pageCount >= 3) add("Last Page" to "${pdf.pageCount}")
                        add("All" to "all")
                    }
                    items(presets, key = { it.second }) { (label, value) ->
                        AnimatedOptionChip(
                            label = label,
                            selected = workspace.splitPageRange.equals(value, ignoreCase = true),
                            onClick = { onRangeChange(value) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val bmp = workspace.previewThumbnail?.takeIf { !it.isRecycled }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Page 1 preview",
                            modifier = Modifier
                                .size(width = 56.dp, height = 74.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        ShimmerBox(
                            modifier = Modifier.size(width = 56.dp, height = 74.dp),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                    Text(
                        text = if (bmp != null) {
                            "Page 1 preview shown. Extracted pages preserve original vector quality."
                        } else {
                            "Rendering page 1 preview..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Organize Pages (${workspace.organizedPages.size} of ${pdf.pageCount})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Rotate 90°, reorder left/right, or remove pages",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics.lightTap()
                            viewModel.resetOrganizedPages()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("organizer_reset_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("organizer_pages_row")
                ) {
                    itemsIndexed(
                        items = workspace.organizedPages,
                        key = { _, page -> page.id }
                    ) { index, pageItem ->
                        OrganizerPageCard(
                            pdfPath = pdf.localPath,
                            pageItem = pageItem,
                            index = index,
                            total = workspace.organizedPages.size,
                            viewModel = viewModel,
                            onRotate = {
                                haptics.selectionClick()
                                viewModel.rotateOrganizedPage90(index)
                            },
                            onMoveLeft = {
                                haptics.lightTap()
                                viewModel.moveOrganizedPageLeft(index)
                            },
                            onMoveRight = {
                                haptics.lightTap()
                                viewModel.moveOrganizedPageRight(index)
                            },
                            onDelete = {
                                haptics.lightTap()
                                viewModel.deleteOrganizedPage(index)
                            }
                        )
                    }
                }
            }

            OutputNameField(
                value = workspace.outputFileName,
                onValueChange = onOutputNameChange,
                helper = null
            )
        }
    }
}

@Composable
private fun OrganizerPageCard(
    pdfPath: String,
    pageItem: OrganizedPageItem,
    index: Int,
    total: Int,
    viewModel: PaperlyViewModel,
    onRotate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb by produceState<android.graphics.Bitmap?>(
        initialValue = viewModel.pdfEngine.getCachedPageThumbnail(pdfPath, pageItem.originalPageIndex, 240),
        pdfPath,
        pageItem.originalPageIndex
    ) {
        if (value == null) {
            value = viewModel.pdfEngine.renderPageThumbnail(pdfPath, pageItem.originalPageIndex, 240)
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .width(142.dp)
            .testTag("organizer_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumb?.takeIf { !it.isRecycled }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${pageItem.originalPageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .graphicsLayer {
                                rotationZ = pageItem.rotationDegrees.toFloat()
                            }
                    )
                } else {
                    ShimmerBox(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "#${pageItem.originalPageIndex + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (pageItem.rotationDegrees != 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "${pageItem.rotationDegrees}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMoveLeft,
                    enabled = index > 0,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("organizer_left_$index")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Move page left",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRotate,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("organizer_rotate_$index")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                        contentDescription = "Rotate 90 degrees",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveRight,
                    enabled = index < total - 1,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("organizer_right_$index")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Move page right",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    enabled = total > 1,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("organizer_delete_$index")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete page",
                        tint = if (total > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompressControlsCard(
    pdf: PickedPdfInfo,
    selectedLevel: CompressionLevel,
    useExactTarget: Boolean,
    targetValue: String,
    targetUnit: TargetSizeUnit,
    outputName: String,
    onSelectLevel: (CompressionLevel) -> Unit,
    onTargetConfigChange: (Boolean, String, TargetSizeUnit) -> Unit,
    onOutputNameChange: (String) -> Unit
) {
    val formPresets = listOf(
        Triple("UPSC / SSC Photo (50 KB)", "50", TargetSizeUnit.KB),
        Triple("Signature (20 KB)", "20", TargetSizeUnit.KB),
        Triple("Portal PDF (200 KB)", "200", TargetSizeUnit.KB),
        Triple("High-Res Print (1 MB)", "1", TargetSizeUnit.MB)
    )
    val presets = listOf(
        Triple("50 KB", "50", TargetSizeUnit.KB),
        Triple("100 KB", "100", TargetSizeUnit.KB),
        Triple("200 KB", "200", TargetSizeUnit.KB),
        Triple("500 KB", "500", TargetSizeUnit.KB),
        Triple("1 MB", "1", TargetSizeUnit.MB)
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Compression Level • Original ${formatFileSize(pdf.sizeBytes)}",
                style = MaterialTheme.typography.titleSmall
            )

            CompressionLevel.entries.forEach { level ->
                val selected = !useExactTarget && level == selectedLevel
                AnimatedSelectableCard(
                    selected = selected,
                    onClick = { onSelectLevel(level) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compress_level_${level.name.lowercase()}")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(level.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = level.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            val exactCardBorder by animateColorAsState(
                targetValue = if (useExactTarget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                animationSpec = tween(durationMillis = 160, easing = EaseOutCubic),
                label = "exact_target_border"
            )
            val exactCardBg by animateColorAsState(
                targetValue = if (useExactTarget) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                },
                animationSpec = tween(durationMillis = 160, easing = EaseOutCubic),
                label = "exact_target_bg"
            )
            val exactCardInteraction = remember { MutableInteractionSource() }
            val haptics = rememberPaperlyHaptics()

            Card(
                onClick = {
                    haptics.selectionClick()
                    onTargetConfigChange(true, targetValue.ifBlank { "200" }, targetUnit)
                },
                interactionSource = exactCardInteraction,
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = exactCardBg),
                border = BorderStroke(
                    width = if (useExactTarget) 1.5.dp else 1.dp,
                    color = exactCardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScaleEffect(exactCardInteraction)
                    .testTag("pdf_exact_target_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exact Target File Size",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "1-tap exam & portal presets or custom KB/MB target",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (useExactTarget) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Exact Target Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "1-Tap Exam & Portal Presets",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(formPresets, key = { it.first }) { (label, valueStr, unit) ->
                            val isSelected = useExactTarget && targetValue == valueStr && targetUnit == unit
                            AnimatedOptionChip(
                                label = label,
                                selected = isSelected,
                                onClick = { onTargetConfigChange(true, valueStr, unit) },
                                modifier = Modifier.testTag("pdf_form_preset_${valueStr}_${unit.label.lowercase()}")
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets, key = { it.first }) { (label, valueStr, unit) ->
                            val isSelected = useExactTarget && targetValue == valueStr && targetUnit == unit
                            AnimatedOptionChip(
                                label = label,
                                selected = isSelected,
                                onClick = { onTargetConfigChange(true, valueStr, unit) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = targetValue,
                            onValueChange = { onTargetConfigChange(true, it, targetUnit) },
                            label = { Text("Target Size") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .bringIntoViewAboveKeyboard()
                                .testTag("pdf_target_size_input")
                        )
                        TargetSizeUnit.entries.forEach { unit ->
                            val unitSelected = useExactTarget && targetUnit == unit
                            AnimatedOptionChip(
                                label = unit.label,
                                selected = unitSelected,
                                onClick = {
                                    onTargetConfigChange(true, targetValue.ifBlank { "200" }, unit)
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            OutputNameField(
                value = outputName,
                onValueChange = onOutputNameChange,
                helper = null
            )
        }
    }
}

@Composable
private fun ScanWorkspaceContent(
    imageUris: List<Uri>,
    filterMode: ScanFilterMode,
    outputName: String,
    isLaunchingSmartScanner: Boolean,
    isGalleryFirstMode: Boolean = false,
    onSmartScan: () -> Unit,
    onOpenMultiShotCamera: () -> Unit,
    onPickFromGallery: () -> Unit,
    onMoveLeft: (Int) -> Unit,
    onMoveRight: (Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onClearAll: () -> Unit,
    onSelectFilterMode: (ScanFilterMode) -> Unit,
    onOutputNameChange: (String) -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberPaperlyHaptics()
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = when {
                    isGalleryFirstMode && imageUris.isEmpty() -> "Convert Photos & Screenshots to PDF"
                    isGalleryFirstMode -> "Add More Photos"
                    imageUris.isEmpty() -> "Choose Scan Mode"
                    else -> "Add More Pages"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (isGalleryFirstMode) {
                ScanModeOptionCard(
                    title = "Select Photos from Gallery",
                    subtitle = "Pick up to 20 photos, screenshots, or documents to merge into one crisp PDF.",
                    icon = Icons.Filled.PhotoLibrary,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    badgeText = "Multi-Select",
                    pillTags = listOf("JPG, PNG, WEBP", "100% Clarity", "Reorder Pages"),
                    highlighted = true,
                    enabled = true,
                    isLoading = false,
                    testTagName = "image_to_pdf_gallery_card",
                    onClick = {
                        haptics.selectionClick()
                        onPickFromGallery()
                    }
                )

                ScanModeOptionCard(
                    title = stringResource(R.string.scan_mode_normal_title),
                    subtitle = stringResource(R.string.scan_mode_normal_desc),
                    icon = Icons.Filled.CameraAlt,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    iconContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                    badgeText = "Full Sensor",
                    pillTags = listOf("Max Clarity", "Multi-Shot"),
                    highlighted = false,
                    enabled = true,
                    isLoading = false,
                    testTagName = "image_to_pdf_camera_card",
                    onClick = {
                        haptics.selectionClick()
                        onOpenMultiShotCamera()
                    }
                )
            } else {
                // Card 1: Smart Document Scan (Recommended)
                ScanModeOptionCard(
                    title = stringResource(R.string.scan_mode_smart_title),
                    subtitle = stringResource(R.string.scan_mode_smart_desc),
                    icon = Icons.Filled.DocumentScanner,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    badgeText = stringResource(R.string.scan_mode_smart_badge),
                    pillTags = if (isLaunchingSmartScanner) {
                        listOf("Opening Smart Scanner…")
                    } else {
                        listOf("Auto-crop", "Straighten", "Clean")
                    },
                    highlighted = true,
                    enabled = !isLaunchingSmartScanner,
                    isLoading = isLaunchingSmartScanner,
                    testTagName = "scan_mode_smart_card",
                    onClick = {
                        haptics.selectionClick()
                        onSmartScan()
                    }
                )

                // Card 2: Full-Sensor Camera
                ScanModeOptionCard(
                    title = stringResource(R.string.scan_mode_normal_title),
                    subtitle = stringResource(R.string.scan_mode_normal_desc),
                    icon = Icons.Filled.CameraAlt,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    iconContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                    badgeText = "Full Sensor",
                    pillTags = listOf("Max Clarity", "Multi-Shot"),
                    highlighted = false,
                    enabled = true,
                    isLoading = false,
                    testTagName = "scan_mode_normal_card",
                    onClick = {
                        haptics.selectionClick()
                        onOpenMultiShotCamera()
                    }
                )

                // Card 3: Import from Gallery
                ScanModeOptionCard(
                    title = stringResource(R.string.scan_mode_gallery_title),
                    subtitle = stringResource(R.string.scan_mode_gallery_desc),
                    icon = Icons.Filled.PhotoLibrary,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconContainerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                    badgeText = null,
                    pillTags = listOf("Multi-Select", "Photos & Screenshots"),
                    highlighted = false,
                    enabled = true,
                    isLoading = false,
                    testTagName = "scan_mode_gallery_card",
                    onClick = {
                        haptics.selectionClick()
                        onPickFromGallery()
                    }
                )
            }

            if (imageUris.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PaperlyEmerald.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, PaperlyEmerald.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("scan_bottom_tip_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = PaperlyEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Studio Scan Quality Tip",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Good Lighting • Auto-Edge Detection • 100% Full Sensor Clarity",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (imageUris.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${imageUris.size} page(s) ready",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Reorder, remove, or add more pages before creating your PDF",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("scan_clear_all_button")
                        ) {
                            Text("Clear all")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(
                            items = imageUris,
                            key = { idx, uri -> "${uri}_$idx" }
                        ) { idx, uri ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 114.dp, height = 152.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    val thumbRequest = remember(uri) {
                                        ImageRequest.Builder(context)
                                            .data(uri)
                                            .size(360, 480)
                                            .crossfade(true)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = thumbRequest,
                                        contentDescription = "Scanned page ${idx + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveImage(idx) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .testTag("remove_scan_page_$idx")
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove page ${idx + 1}",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { onMoveLeft(idx) },
                                        enabled = idx > 0,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("move_scan_left_$idx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "Move page ${idx + 1} earlier",
                                                modifier = Modifier.size(22.dp),
                                                tint = if (idx > 0) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                                }
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { onMoveRight(idx) },
                                        enabled = idx < imageUris.lastIndex,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("move_scan_right_$idx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Move page ${idx + 1} later",
                                                modifier = Modifier.size(22.dp),
                                                tint = if (idx < imageUris.lastIndex) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scan_color_mode_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Scan Quality & Filter",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (filterMode == ScanFilterMode.ORIGINAL) {
                                            Surface(
                                                shape = CircleShape,
                                                color = PaperlyEmerald.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "100% Clarity",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PaperlyEmerald,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = filterMode.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ScanFilterMode.entries.forEach { mode ->
                                        val isSelected = filterMode == mode
                                        val pillBg by animateColorAsState(
                                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            animationSpec = tween(durationMillis = 160, easing = EaseOutCubic),
                                            label = "scan_mode_bg_${mode.name}"
                                        )
                                        val pillTextColor by animateColorAsState(
                                            targetValue = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            animationSpec = tween(durationMillis = 160, easing = EaseOutCubic),
                                            label = "scan_mode_text_${mode.name}"
                                        )
                                        val modeInteraction = remember { MutableInteractionSource() }

                                        Surface(
                                            onClick = {
                                                haptics.selectionClick()
                                                onSelectFilterMode(mode)
                                            },
                                            interactionSource = modeInteraction,
                                            shape = CircleShape,
                                            color = pillBg,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .pressScaleEffect(modeInteraction)
                                                .testTag("scan_color_mode_${mode.name.lowercase()}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            ) {
                                                FittedSingleLineText(
                                                    text = mode.shortLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = pillTextColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "100% crystal clarity • Need smaller KB for a portal? Use Compress PDF",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("scan_clarity_helper_hint")
                            )
                        }
                    }

                    OutputNameField(
                        value = outputName,
                        onValueChange = onOutputNameChange,
                        helper = null
                    )
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScanModeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconContainerColor: Color,
    badgeText: String?,
    pillTags: List<String>,
    highlighted: Boolean,
    enabled: Boolean,
    isLoading: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val highlightedSurface = MaterialTheme.colorScheme.primaryContainer
        .copy(alpha = 0.28f)
        .compositeOver(MaterialTheme.colorScheme.surface)

    Card(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) highlightedSurface else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (badgeText != null) {
                        Surface(
                            shape = CircleShape,
                            color = PaperlyEmerald.copy(alpha = 0.15f),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = PaperlyEmerald,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pillTags.forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = if (highlighted) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (highlighted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = if (highlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SignControlsCard(
    pdf: PickedPdfInfo,
    workspace: WorkspaceUiState,
    strokes: List<List<Offset>>,
    canvasSize: IntSize,
    onPageChange: (Int) -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onTransformChange: (Float, Float, Float) -> Unit,
    onStrokeAdded: (List<Offset>) -> Unit,
    onClearStrokes: () -> Unit,
    onCanvasSizeChanged: (IntSize) -> Unit,
    onOutputNameChange: (String) -> Unit
) {
    val signaturePreviewBmp = remember(strokes.size, canvasSize) {
        if (strokes.isEmpty()) null else renderSignatureBitmap(strokes, canvasSize)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SignaturePad(
                strokes = strokes,
                onStrokeAdded = onStrokeAdded,
                onClear = onClearStrokes,
                onSizeChanged = onCanvasSizeChanged
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Position & Resize on Page", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (signaturePreviewBmp != null) {
                            "Drag signature box or corner handle on preview"
                        } else {
                            "Draw your signature above, then drag to place"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onPageChange(workspace.signTargetPage - 1) },
                        enabled = workspace.signTargetPage > 1,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("-")
                    }
                    Text(
                        text = "${workspace.signTargetPage}/${pdf.pageCount}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedButton(
                        onClick = { onPageChange(workspace.signTargetPage + 1) },
                        enabled = workspace.signTargetPage < pdf.pageCount,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("+")
                    }
                }
            }

            val thumbBmp = workspace.previewThumbnail?.takeIf { !it.isRecycled }
            if (thumbBmp == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    ShimmerBox(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    ) {
                        Text(
                            text = "Loading page ${workspace.signTargetPage} preview...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            thumbBmp?.let { bmp ->
                val pageAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(pageAspect.coerceIn(0.55f, 1.6f))
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .background(Color.White)
                ) {
                    val density = LocalDensity.current
                    val pageW = with(density) { maxWidth.toPx() }
                    val pageH = with(density) { maxHeight.toPx() }

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Target page preview",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds
                    )

                    val safeSigBmp = signaturePreviewBmp?.takeIf { !it.isRecycled }
                    if (safeSigBmp != null) {
                        val sigAspect = safeSigBmp.height.toFloat() /
                            safeSigBmp.width.coerceAtLeast(1).toFloat()
                        val sigW = pageW * workspace.signWidthFraction.coerceIn(0.12f, 0.75f)
                        val sigH = (sigW * sigAspect).coerceAtMost(pageH * 0.65f)
                        val finalSigW = sigH / sigAspect.coerceAtLeast(0.01f)

                        val centerX = (workspace.signCenterXNorm * pageW)
                            .coerceIn(finalSigW / 2f, (pageW - finalSigW / 2f).coerceAtLeast(finalSigW / 2f))
                        val centerY = (workspace.signCenterYNorm * pageH)
                            .coerceIn(sigH / 2f, (pageH - sigH / 2f).coerceAtLeast(sigH / 2f))

                        val topLeftX = (centerX - finalSigW / 2f).roundToInt()
                        val topLeftY = (centerY - sigH / 2f).roundToInt()

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(topLeftX, topLeftY) }
                                .size(
                                    width = with(density) { finalSigW.toDp() },
                                    height = with(density) { sigH.toDp() }
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .pointerInput(pageW, pageH, workspace.signWidthFraction) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val nextX = (workspace.signCenterXNorm + dragAmount.x / pageW)
                                            .coerceIn(0.08f, 0.92f)
                                        val nextY = (workspace.signCenterYNorm + dragAmount.y / pageH)
                                            .coerceIn(0.08f, 0.92f)
                                        onTransformChange(nextX, nextY, workspace.signWidthFraction)
                                    }
                                }
                                .testTag("draggable_signature_box")
                        ) {
                            Image(
                                bitmap = safeSigBmp.asImageBitmap(),
                                contentDescription = "Draggable signature",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp),
                                contentScale = ContentScale.Fit
                            )

                            // Bottom-right resize handle
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .pointerInput(pageW) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val deltaFrac = dragAmount.x / pageW
                                            val nextWidth = (workspace.signWidthFraction + deltaFrac)
                                                .coerceIn(0.12f, 0.72f)
                                            onTransformChange(
                                                workspace.signCenterXNorm,
                                                workspace.signCenterYNorm,
                                                nextWidth
                                            )
                                        }
                                    }
                                    .testTag("signature_resize_handle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenWith,
                                        contentDescription = "Resize signature",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Accessible size slider & quick snap presets
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Signature Size",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(workspace.signWidthFraction * 100).roundToInt()}% page width",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = workspace.signWidthFraction,
                    onValueChange = { newWidth ->
                        onTransformChange(workspace.signCenterXNorm, workspace.signCenterYNorm, newWidth)
                    },
                    valueRange = 0.12f..0.72f,
                    modifier = Modifier.testTag("signature_size_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Quick Snap Position", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SignaturePlacement.entries, key = { it.name }) { placement ->
                        AnimatedOptionChip(
                            label = placement.label,
                            selected = workspace.signPlacement == placement,
                            onClick = { onPlacementChange(placement) }
                        )
                    }
                }
            }

            OutputNameField(
                value = workspace.outputFileName,
                onValueChange = onOutputNameChange,
                helper = null
            )
        }
    }
}

@Composable
private fun LockControlsCard(
    password: String,
    confirmPassword: String,
    outputName: String,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onOutputNameChange: (String) -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    val hasMismatch = confirmPassword.isNotEmpty() && password != confirmPassword
    val tooShort = password.isNotEmpty() && password.length < 4

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PaperlyEmerald.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = PaperlyEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text("Set PDF Password", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "128-bit encryption • Processed 100% locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text("Password (min 4 characters)") },
                singleLine = true,
                isError = tooShort,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewAboveKeyboard()
                    .testTag("lock_password_input")
            )

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = { Text("Confirm password") },
                singleLine = true,
                isError = hasMismatch,
                supportingText = when {
                    tooShort -> { { Text("Use at least 4 characters") } }
                    hasMismatch -> { { Text("Passwords do not match") } }
                    else -> null
                },
                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                        Icon(
                            imageVector = if (confirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (confirmVisible) "Hide confirm password" else "Show confirm password"
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewAboveKeyboard()
                    .testTag("lock_confirm_password_input")
            )

            OutputNameField(
                value = outputName,
                onValueChange = onOutputNameChange,
                helper = "Anyone opening this PDF will be prompted for your password."
            )
        }
    }
}

private sealed interface SummaryBlock {
    data class Heading(val title: String) : SummaryBlock
    data class Bullet(val content: String) : SummaryBlock
    data class Numbered(val prefix: String, val content: String) : SummaryBlock
    data class Paragraph(val content: String) : SummaryBlock
}

private val NUMBERED_ITEM_REGEX = Regex("^(\\d+[.)])\\s+(.*)$")
private val BOLD_SEGMENT_REGEX = Regex("\\*\\*(.+?)\\*\\*")

private fun parseSummaryBlocks(raw: String): List<SummaryBlock> {
    return raw.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            val numberedMatch = NUMBERED_ITEM_REGEX.matchEntire(line)
            val looksLikePlainHeading = line.endsWith(":") &&
                !line.startsWith("•") &&
                !line.startsWith("- ") &&
                !line.startsWith("* ") &&
                numberedMatch == null &&
                line.length <= 64
            when {
                line.startsWith("#") || looksLikePlainHeading -> {
                    val cleanTitle = line.trimStart('#', ' ')
                        .replace("**", "")
                        .trim()
                    SummaryBlock.Heading(cleanTitle)
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("•") -> {
                    val body = line.removePrefix("- ")
                        .removePrefix("* ")
                        .removePrefix("•")
                        .trim()
                    SummaryBlock.Bullet(body)
                }
                numberedMatch != null -> {
                    SummaryBlock.Numbered(
                        prefix = numberedMatch.groupValues[1],
                        content = numberedMatch.groupValues[2].trim()
                    )
                }
                else -> SummaryBlock.Paragraph(line)
            }
        }
}

private fun parseBoldMarkdown(text: String, boldColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        for (match in BOLD_SEGMENT_REGEX.findAll(text)) {
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first).replace("**", ""))
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                append(match.groupValues[1])
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor).replace("**", ""))
        }
    }
}

private fun stripMarkdownForPlainText(raw: String): String {
    return raw.replace("**", "")
        .lines()
        .joinToString("\n") { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("#")) trimmed.trimStart('#', ' ') else line
        }
        .trim()
}

@Composable
private fun AiSummarizeWorkspaceSection(
    selectedPdf: PickedPdfInfo?,
    aiState: AiSummaryUiState,
    isPro: Boolean,
    aiSummaryCredits: Int,
    aiCooldownSeconds: Int,
    onSummarizeClick: () -> Unit,
    onUpgradeProClick: () -> Unit,
    onCopySummary: (String) -> Unit,
    onShareSummary: (String) -> Unit,
    onExportPdf: (String, String) -> Unit
) {
    val haptics = rememberPaperlyHaptics()
    val isBusy = aiState is AiSummaryUiState.Extracting ||
        aiState is AiSummaryUiState.Loading ||
        aiState is AiSummaryUiState.Formatting
    val isCoolingDown = aiCooldownSeconds > 0

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!isPro) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (aiSummaryCredits > 0) {
                    PaperlyEmerald.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    1.dp,
                    if (aiSummaryCredits > 0) PaperlyEmerald.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_summary_credit_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            aiSummaryCredits == 1 -> "1 free summary credit ready"
                            aiSummaryCredits > 1 -> "$aiSummaryCredits free summary credits ready"
                            else -> "Watch a short video or start a 3-day trial to summarize"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (aiSummaryCredits > 0) PaperlyEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = {
                haptics.lightTap()
                onSummarizeClick()
            },
            enabled = selectedPdf != null && !isBusy && !isCoolingDown,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("summarize_with_ai_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            FittedSingleLineText(
                text = when {
                    aiState is AiSummaryUiState.Extracting -> "Extracting PDF text..."
                    aiState is AiSummaryUiState.Loading -> "Analyzing document..."
                    aiState is AiSummaryUiState.Formatting -> "Formatting summary..."
                    aiState is AiSummaryUiState.Streaming -> "Analyzing document..."
                    isCoolingDown -> "Wait ${aiCooldownSeconds}s..."
                    else -> "Summarize with Gemini AI"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }

        when (aiState) {
            AiSummaryUiState.Idle -> Unit
            AiSummaryUiState.Extracting, AiSummaryUiState.Loading, AiSummaryUiState.Formatting -> {
                val activeStepIndex = when (aiState) {
                    AiSummaryUiState.Extracting -> 0
                    AiSummaryUiState.Loading -> 1
                    AiSummaryUiState.Formatting -> 2
                }
                val stepTitle = when (aiState) {
                    AiSummaryUiState.Extracting -> "Extracting PDF text..."
                    AiSummaryUiState.Loading -> "Analyzing document..."
                    AiSummaryUiState.Formatting -> "Formatting summary..."
                }
                val stepSubtitle = when (aiState) {
                    AiSummaryUiState.Extracting -> "Cleaning and compressing text for fast upload"
                    AiSummaryUiState.Loading -> "Detecting document type & key insights"
                    AiSummaryUiState.Formatting -> "Structuring executive brief & highlights"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_summary_progress_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                            Column {
                                Text(
                                    text = stepTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stepSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Extract", "Analyze", "Format").forEachIndexed { idx, label ->
                                val isActive = idx == activeStepIndex
                                val isCompleted = idx < activeStepIndex
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isActive -> MaterialTheme.colorScheme.primaryContainer
                                        isCompleted -> PaperlyEmerald.copy(alpha = 0.14f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    }
                                ) {
                                    Text(
                                        text = "${idx + 1}. $label",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isActive -> MaterialTheme.colorScheme.primary
                                            isCompleted -> PaperlyEmerald
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerTextLine(widthFraction = 0.92f, height = 11.dp)
                            ShimmerTextLine(widthFraction = 0.78f, height = 11.dp)
                            ShimmerTextLine(widthFraction = 0.60f, height = 11.dp)
                        }
                    }
                }
            }

            is AiSummaryUiState.Streaming, is AiSummaryUiState.Success -> {
                val summaryText = when (aiState) {
                    is AiSummaryUiState.Streaming -> aiState.text
                    is AiSummaryUiState.Success -> aiState.text
                }
                val fileName = when (aiState) {
                    is AiSummaryUiState.Streaming -> aiState.fileName
                    is AiSummaryUiState.Success -> aiState.fileName
                }
                val wasTruncated = (aiState as? AiSummaryUiState.Success)?.wasTruncated == true
                val isDone = aiState is AiSummaryUiState.Success
                val blocks = remember(summaryText) { parseSummaryBlocks(summaryText) }
                val boldTextColor = MaterialTheme.colorScheme.onSurface

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_summary_result_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Executive Brief • $fileName",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Complete",
                                    tint = PaperlyEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (wasTruncated) {
                            Text(
                                text = "Summarized the first 18,000 cleaned characters for rapid 2–4s delivery.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            blocks.forEachIndexed { index, block ->
                                when (block) {
                                    is SummaryBlock.Heading -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = if (index == 0) 2.dp else 8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(16.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                            Text(
                                                text = block.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    is SummaryBlock.Bullet -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = "•",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = parseBoldMarkdown(block.content, boldTextColor),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    is SummaryBlock.Numbered -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = block.prefix,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = parseBoldMarkdown(block.content, boldTextColor),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    is SummaryBlock.Paragraph -> {
                                        Text(
                                            text = parseBoldMarkdown(block.content, boldTextColor),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (isDone) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onCopySummary(summaryText) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_ai_summary_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FittedSingleLineText("Copy Text")
                                }
                                OutlinedButton(
                                    onClick = { onShareSummary(summaryText) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("share_ai_summary_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FittedSingleLineText("Share")
                                }
                            }
                            Button(
                                onClick = { onExportPdf(fileName, summaryText) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("export_summary_pdf_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                FittedSingleLineText("Export as PDF", fontWeight = FontWeight.SemiBold)
                            }

                            if (!isPro) {
                                Surface(
                                    onClick = onUpgradeProClick,
                                    shape = RoundedCornerShape(50),
                                    color = PaperlyIndigo.copy(alpha = 0.08f),
                                    border = BorderStroke(
                                        1.dp,
                                        Brush.horizontalGradient(
                                            listOf(
                                                PaperlyIndigo.copy(alpha = 0.35f),
                                                PaperlyViolet.copy(alpha = 0.35f)
                                            )
                                        )
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("summary_upgrade_pro_pill")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = null,
                                            tint = PaperlyIndigo,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Upgrade to Pro for unlimited instant summaries without ads →",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PaperlyIndigo
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is AiSummaryUiState.Error -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_summary_error_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = "Could not summarize PDF",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(
                            onClick = onSummarizeClick,
                            enabled = !isCoolingDown,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            FittedSingleLineText(if (isCoolingDown) "Wait ${aiCooldownSeconds}s..." else "Retry")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutputNameField(
    value: String,
    onValueChange: (String) -> Unit,
    helper: String?
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("Output filename") },
            suffix = { Text(".pdf") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewAboveKeyboard()
                .testTag("output_filename_input")
        )
        if (!helper.isNullOrBlank()) {
            Text(
                text = helper,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
