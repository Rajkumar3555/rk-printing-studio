package com.rkprintingstudio.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioScreen(this) }
    }
}

private fun loadBitmap(context: Context, uri: Uri): Bitmap? = try {
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
} catch (_: Exception) { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScreen(context: MainActivity) {
    var front by remember { mutableStateOf<Bitmap?>(null) }
    var back by remember { mutableStateOf<Bitmap?>(null) }
    var copiesText by remember { mutableStateOf("6") }
    var widthText by remember { mutableStateOf("85.6") }
    var heightText by remember { mutableStateOf("54") }
    var gapText by remember { mutableStateOf("5") }
    var marginText by remember { mutableStateOf("8") }
    var columnsText by remember { mutableStateOf("2") }
    var showGuides by remember { mutableStateOf(true) }
    var frontRotation by remember { mutableIntStateOf(0) }
    var backRotation by remember { mutableIntStateOf(0) }
    var frontOffsetX by remember { mutableFloatStateOf(0f) }
    var frontOffsetY by remember { mutableFloatStateOf(0f) }
    var backOffsetX by remember { mutableFloatStateOf(0f) }
    var backOffsetY by remember { mutableFloatStateOf(0f) }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pdfPages by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Select the front and back images to start a CNIC job.") }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            front = loadBitmap(context, uri)
            pdfFile = null
            status = if (front != null) "Front side loaded. Now select the back side." else "Unable to read that image. Try another image."
        }
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            back = loadBitmap(context, uri)
            pdfFile = null
            status = if (back != null) "Back side loaded." else "Unable to read that image. Try another image."
        }
    }

    val copies = copiesText.toIntOrNull()?.coerceIn(1, 1000) ?: 1
    val cardW = widthText.toFloatOrNull()
    val cardH = heightText.toFloatOrNull()
    val gap = gapText.toFloatOrNull()
    val margin = marginText.toFloatOrNull()
    val columns = columnsText.toIntOrNull()?.coerceIn(1, 4) ?: 2
    val settingsValid = cardW != null && cardH != null && gap != null && margin != null &&
        cardW in 20f..180f && cardH in 15f..120f && gap in 0f..25f && margin in 0f..30f

    MaterialTheme(colorScheme = lightColorScheme(
        primary = ComposeColor(0xFF2457D6),
        secondary = ComposeColor(0xFF13A89E),
        background = ComposeColor(0xFFF3F6FC),
        surface = ComposeColor.White
    )) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Raja Print Manager", fontWeight = FontWeight.Bold)
                            Text("CNIC Duplex Studio", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ComposeColor.White)
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().background(ComposeColor(0xFFF3F6FC))
                    .padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ComposeColor(0xFF172B58)),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = ComposeColor.White, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("ADVANCED CNIC DUPLEX", color = ComposeColor.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        }
                        Text("Arrange matching front and back copies on A4 sheets with adjustable card size, spacing and cutting guides.",
                            color = ComposeColor(0xFFDCE6FF), fontSize = 13.sp)
                        Text("Standard CNIC: 85.6 × 54 mm", color = ComposeColor.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }

                SectionTitle("1. CNIC images", "Choose the two sides of the same card")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ImagePickCard("FRONT SIDE", front, Modifier.weight(1f)) {
                        frontPicker.launch("image/*")
                    }
                    ImagePickCard("BACK SIDE", back, Modifier.weight(1f)) {
                        backPicker.launch("image/*")
                    }
                }
                if (front != null || back != null) {
                    OutlinedButton(
                        onClick = { front = null; back = null; pdfFile = null; status = "Both image selections cleared." },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Clear selected CNIC images")
                    }
                }

                SectionTitle("2. Copies and card dimensions", "Choose standard size or enter your own")
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = copiesText, onValueChange = { copiesText = it.filter(Char::isDigit).take(4); pdfFile = null },
                            label = { Text("Total copies") }, supportingText = { Text("1–1000 copies; app divides them across A4 sheet pairs.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NumberField("Width (mm)", widthText, { widthText = it; pdfFile = null }, Modifier.weight(1f))
                            NumberField("Height (mm)", heightText, { heightText = it; pdfFile = null }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NumberField("Gap (mm)", gapText, { gapText = it; pdfFile = null }, Modifier.weight(1f))
                            NumberField("Page margin (mm)", marginText, { marginText = it; pdfFile = null }, Modifier.weight(1f))
                        }
                        NumberField("Columns per row (1–4)", columnsText, { columnsText = it.filter(Char::isDigit).take(1); pdfFile = null }, Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = showGuides, onCheckedChange = { showGuides = it; pdfFile = null })
                            Column(Modifier.weight(1f)) {
                                Text("Cutting guides", fontWeight = FontWeight.SemiBold)
                                Text("Dashed outline around every card", fontSize = 11.sp, color = ComposeColor.Gray)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SuggestionChip(onClick = { widthText = "85.6"; heightText = "54"; pdfFile = null }, label = { Text("Standard CNIC") })
                            SuggestionChip(onClick = { gapText = "5"; marginText = "8"; pdfFile = null }, label = { Text("Balanced spacing") })
                        }
                    }
                }

                SectionTitle("3. Image alignment & rotation", "Correct sideways images and fine-tune front/back registration")
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AlignmentControls(
                            title = "Front side", rotation = frontRotation,
                            onRotateLeft = { frontRotation = (frontRotation - 90 + 360) % 360; pdfFile = null },
                            onRotateRight = { frontRotation = (frontRotation + 90) % 360; pdfFile = null },
                            onResetRotation = { frontRotation = 0; frontOffsetX = 0f; frontOffsetY = 0f; pdfFile = null },
                            offsetX = frontOffsetX, offsetY = frontOffsetY,
                            onOffsetX = { frontOffsetX = it; pdfFile = null },
                            onOffsetY = { frontOffsetY = it; pdfFile = null }
                        )
                        HorizontalDivider()
                        AlignmentControls(
                            title = "Back side", rotation = backRotation,
                            onRotateLeft = { backRotation = (backRotation - 90 + 360) % 360; pdfFile = null },
                            onRotateRight = { backRotation = (backRotation + 90) % 360; pdfFile = null },
                            onResetRotation = { backRotation = 0; backOffsetX = 0f; backOffsetY = 0f; pdfFile = null },
                            offsetX = backOffsetX, offsetY = backOffsetY,
                            onOffsetX = { backOffsetX = it; pdfFile = null },
                            onOffsetY = { backOffsetY = it; pdfFile = null }
                        )
                        Text("Auto-fit keeps the complete image inside the card. X/Y adjustments move the printed image in millimetres for printer-feed calibration; use a plain-paper test first.",
                            fontSize = 11.sp, color = ComposeColor(0xFF52627D))
                    }
                }

                SectionTitle("4. Create and print", "Front and back pages are generated in matching pairs")
                Button(
                    onClick = {
                        if (front == null || back == null) {
                            status = "Please select both front and back images."
                        } else if (copiesText.toIntOrNull()?.let { it in 1..1000 } != true || !settingsValid) {
                            status = "Check the copy count and dimensions. Use valid millimetre values."
                        } else {
                            try {
                                val result = createCnicPdf(
                                    context, front!!, back!!, copies,
                                    cardW!!, cardH!!, gap!!, margin!!, columns, showGuides,
                                    frontRotation, backRotation, frontOffsetX, frontOffsetY, backOffsetX, backOffsetY
                                )
                                pdfFile = result.first
                                pdfPages = result.second
                                status = "Print PDF ready: $copies copies across ${pdfPages / 2} A4 sheet pair(s)."
                            } catch (e: Exception) {
                                status = "Could not create PDF: ${e.message ?: "Unknown error"}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("GENERATE PAIRED A4 PDF", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { pdfFile?.let { printPdf(context, it, pdfPages) } ?: run { status = "Generate the PDF first." } },
                    enabled = pdfFile != null,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF12856F)),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("OPEN ANDROID PRINT SYSTEM", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        front = null; back = null; copiesText = "6"; widthText = "85.6"; heightText = "54"
                        gapText = "5"; marginText = "8"; columnsText = "2"; showGuides = true
                        frontRotation = 0; backRotation = 0; frontOffsetX = 0f; frontOffsetY = 0f; backOffsetX = 0f; backOffsetY = 0f
                        pdfFile = null; pdfPages = 0; status = "Ready for a new CNIC job."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Reset this job")
                }

                Card(colors = CardDefaults.cardColors(containerColor = ComposeColor.White), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ComposeColor(0xFF12856F))
                            Spacer(Modifier.width(7.dp))
                            Text("JOB STATUS", color = ComposeColor(0xFF2457D6), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Text(status, fontSize = 13.sp)
                        if (pdfFile != null) Text("$pdfPages A4 pages • PDF stored temporarily for printing", fontSize = 11.sp, color = ComposeColor.Gray)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = ComposeColor(0xFFEAF0FF)), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("IMPORTANT PRINT CHECK", fontWeight = FontWeight.Bold, color = ComposeColor(0xFF172B58), fontSize = 12.sp)
                        Text("In Android print settings select A4 and Actual Size / 100%. Enable duplex and choose the correct flip edge only if your printer supports automatic two-sided printing. The app keeps the same positions on each front/back page pair. Printer feed direction can vary, so test on plain paper and adjust alignment before printing customer documents.",
                            fontSize = 12.sp, color = ComposeColor(0xFF33415C))
                        Text("CNIC images are processed locally and are not added to a job-history database.", fontSize = 11.sp, color = ComposeColor(0xFF33415C), fontWeight = FontWeight.SemiBold)
                    }
                }
                Text("Raja Print Manager • Android • Offline CNIC PDF workflow", fontSize = 11.sp, color = ComposeColor.Gray)
            }
        }
    }
}

@Composable
private fun AlignmentControls(
    title: String, rotation: Int,
    onRotateLeft: () -> Unit, onRotateRight: () -> Unit, onResetRotation: () -> Unit,
    offsetX: Float, offsetY: Float, onOffsetX: (Float) -> Unit, onOffsetY: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Bold, color = ComposeColor(0xFF172B58), modifier = Modifier.weight(1f))
            Text("$rotation°", fontWeight = FontWeight.SemiBold, color = ComposeColor(0xFF2457D6))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRotateLeft, modifier = Modifier.weight(1f)) { Text("↶ Rotate left 90°") }
            OutlinedButton(onClick = onRotateRight, modifier = Modifier.weight(1f)) { Text("↷ Rotate right 90°") }
        }
        Text("Horizontal adjustment: ${"%.1f".format(offsetX)} mm", fontSize = 12.sp)
        Slider(value = offsetX, onValueChange = onOffsetX, valueRange = -5f..5f)
        Text("Vertical adjustment: ${"%.1f".format(offsetY)} mm", fontSize = 12.sp)
        Slider(value = offsetY, onValueChange = onOffsetY, valueRange = -5f..5f)
        TextButton(onClick = onResetRotation) { Text("Reset rotation and alignment") }
    }
}

private fun rotateForPrint(source: Bitmap, degrees: Int): Bitmap {
    val normalized = ((degrees % 360) + 360) % 360
    if (normalized == 0) return source
    val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ComposeColor(0xFF172B58))
        Text(subtitle, fontSize = 12.sp, color = ComposeColor.Gray)
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(7)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun ImagePickCard(label: String, bitmap: Bitmap?, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = label, modifier = Modifier.fillMaxWidth().height(112.dp))
            } else {
                Box(Modifier.fillMaxWidth().height(112.dp).background(ComposeColor(0xFFEFF3FA), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = ComposeColor(0xFF7890B8), modifier = Modifier.size(34.dp))
                }
            }
            Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(if (bitmap == null) "Choose image" else "Change image")
            }
        }
    }
}

private data class PrintGrid(val columns: Int, val rows: Int, val perSheet: Int, val startX: Float, val startY: Float, val cardW: Float, val cardH: Float, val gap: Float)

private fun createCnicPdf(
    context: Context, front: Bitmap, back: Bitmap, copies: Int,
    widthMm: Float, heightMm: Float, gapMm: Float, marginMm: Float,
    requestedColumns: Int, showGuides: Boolean,
    frontRotation: Int, backRotation: Int,
    frontOffsetXmm: Float, frontOffsetYmm: Float, backOffsetXmm: Float, backOffsetYmm: Float
): Pair<File, Int> {
    val pageWidth = 595
    val pageHeight = 842
    fun pt(mm: Float) = mm * 72f / 25.4f
    val cardW = pt(widthMm)
    val cardH = pt(heightMm)
    val gap = pt(gapMm)
    val margin = pt(marginMm)
    val maxColumns = floor((pageWidth - 2 * margin + gap) / (cardW + gap)).toInt()
    val maxRows = floor((pageHeight - 2 * margin + gap) / (cardH + gap)).toInt()
    val columns = requestedColumns.coerceAtMost(maxColumns)
    if (columns < 1 || maxRows < 1) throw IllegalArgumentException("The selected card size and margins do not fit on A4.")
    val rows = maxRows
    val gridW = columns * cardW + (columns - 1) * gap
    val gridH = rows * cardH + (rows - 1) * gap
    val grid = PrintGrid(columns, rows, columns * rows, (pageWidth - gridW) / 2f, (pageHeight - gridH) / 2f, cardW, cardH, gap)
    val sheetCount = ceil(copies.toFloat() / grid.perSheet).toInt()
    val pageCount = sheetCount * 2
    val document = PdfDocument()
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        style = Paint.Style.STROKE
        strokeWidth = 0.65f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(3.5f, 2.5f), 0f)
    }
    val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    var copyIndex = 0
    for (sheet in 0 until sheetCount) {
        for (side in 0..1) {
            val pageNo = sheet * 2 + side + 1
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo).create()
            val page = document.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val source = if (side == 0) rotateForPrint(front, frontRotation) else rotateForPrint(back, backRotation)
            val offsetX = pt(if (side == 0) frontOffsetXmm else backOffsetXmm)
            val offsetY = pt(if (side == 0) frontOffsetYmm else backOffsetYmm)
            val remaining = (copies - copyIndex).coerceAtMost(grid.perSheet)
            for (slot in 0 until remaining) {
                val col = slot % grid.columns
                val row = slot / grid.columns
                val left = grid.startX + col * (grid.cardW + grid.gap)
                val top = grid.startY + row * (grid.cardH + grid.gap)
                val target = RectF(left, top, left + grid.cardW, top + grid.cardH)
                canvas.drawRect(target, whitePaint)
                // Fit the complete source image inside the exact card boundary; never crop document content.
                val scale = min(target.width() / source.width.toFloat(), target.height() / source.height.toFloat())
                val drawW = source.width * scale
                val drawH = source.height * scale
                val fitted = RectF(
                    target.centerX() - drawW / 2f + offsetX, target.centerY() - drawH / 2f + offsetY,
                    target.centerX() + drawW / 2f + offsetX, target.centerY() + drawH / 2f + offsetY
                )
                canvas.drawBitmap(source, null, fitted, imagePaint)
                if (showGuides) canvas.drawRect(target, borderPaint)
            }
            document.finishPage(page)
        }
        copyIndex += (copies - copyIndex).coerceAtMost(grid.perSheet)
    }
    val out = File(context.cacheDir, "Raja-CNIC-${System.currentTimeMillis()}.pdf")
    try {
        FileOutputStream(out).use { document.writeTo(it) }
    } finally {
        document.close()
    }
    return out to pageCount
}

private fun printPdf(context: Context, file: File, pageCount: Int) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    manager.print("Raja Print Manager - CNIC", object : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(file.name)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageCount)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out android.print.PageRange>?, destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?, callback: WriteResultCallback
        ) {
            try {
                FileInputStream(file).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) }
                }
                callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message ?: "Unable to send PDF to printer.")
            }
        }
    }, PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        .setResolution(PrintAttributes.Resolution("raja", "Default", 300, 300))
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .build())
}
