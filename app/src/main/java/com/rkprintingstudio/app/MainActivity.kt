package com.rkprintingstudio.app

import android.content.Context
import android.content.Intent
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
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Settings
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

private data class CnicPerson(
    val front: Bitmap? = null,
    val back: Bitmap? = null,
    val copies: String = "1"
)

private fun loadBitmap(context: Context, uri: Uri): Bitmap? = try {
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
} catch (_: Exception) { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScreen(context: MainActivity) {
    val people = remember { mutableStateListOf(CnicPerson()) }
    var selectedPerson by remember { mutableIntStateOf(0) }
    var pickingSide by remember { mutableStateOf("front") }
    var showSettings by remember { mutableStateOf(false) }
    var widthText by remember { mutableStateOf("85.6") }
    var heightText by remember { mutableStateOf("54") }
    var gapText by remember { mutableStateOf("2") }
    var marginText by remember { mutableStateOf("2") }
    var columnsText by remember { mutableStateOf("2") }
    var showGuides by remember { mutableStateOf(true) }
    var frontRotation by remember { mutableIntStateOf(0) }
    var backRotation by remember { mutableIntStateOf(0) }
    var frontOffsetX by remember { mutableFloatStateOf(0f) }
    var frontOffsetY by remember { mutableFloatStateOf(0f) }
    var backOffsetX by remember { mutableFloatStateOf(0f) }
    var backOffsetY by remember { mutableFloatStateOf(0f) }
    var duplexMode by remember { mutableIntStateOf(PrintAttributes.DUPLEX_MODE_LONG_EDGE) }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pdfPages by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Add CNIC front and back images to begin.") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && selectedPerson in people.indices) {
            val bitmap = loadBitmap(context, uri)
            if (bitmap != null) {
                val old = people[selectedPerson]
                people[selectedPerson] = if (pickingSide == "front") old.copy(front = bitmap) else old.copy(back = bitmap)
                pdfFile = null
                status = "Person ${selectedPerson + 1}: ${pickingSide.replaceFirstChar { it.uppercase() }} image added."
            } else status = "Could not read this image. Please choose another."
        }
    }

    val cardW = widthText.toFloatOrNull()
    val cardH = heightText.toFloatOrNull()
    val gap = gapText.toFloatOrNull()
    val margin = marginText.toFloatOrNull()
    val columns = columnsText.toIntOrNull()?.coerceIn(1, 4) ?: 2
    val settingsValid = cardW != null && cardH != null && gap != null && margin != null &&
        cardW in 20f..180f && cardH in 15f..120f && gap in 0f..25f && margin in 0f..30f
    val readyPeople = people.filter { it.front != null && it.back != null && (it.copies.toIntOrNull() ?: 0) in 1..1000 }
    val totalCopies = readyPeople.sumOf { it.copies.toIntOrNull() ?: 0 }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = ComposeColor(0xFF2457D6), secondary = ComposeColor(0xFF13A89E),
        background = ComposeColor(0xFFF3F6FC), surface = ComposeColor.White
    )) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Raja Print Manager", fontWeight = FontWeight.Bold)
                            Text(if (showSettings) "Print settings" else "CNIC duplex printing", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = {
                        if (showSettings) IconButton(onClick = { showSettings = false }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (!showSettings) IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ComposeColor.White)
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().background(ComposeColor(0xFFF3F6FC))
                    .padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                if (showSettings) {
                    SettingsScreen(
                        widthText, { widthText = it; pdfFile = null },
                        heightText, { heightText = it; pdfFile = null },
                        gapText, { gapText = it; pdfFile = null },
                        marginText, { marginText = it; pdfFile = null },
                        columnsText, { columnsText = it; pdfFile = null },
                        showGuides, { showGuides = it; pdfFile = null },
                        frontRotation, { frontRotation = it; pdfFile = null },
                        backRotation, { backRotation = it; pdfFile = null },
                        frontOffsetX, { frontOffsetX = it; pdfFile = null },
                        frontOffsetY, { frontOffsetY = it; pdfFile = null },
                        backOffsetX, { backOffsetX = it; pdfFile = null },
                        backOffsetY, { backOffsetY = it; pdfFile = null },
                        duplexMode, { duplexMode = it; pdfFile = null }
                    )
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = ComposeColor(0xFF172B58)),
                        shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Badge, contentDescription = null, tint = ComposeColor.White, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(9.dp))
                                Text("CNIC PRINT PREVIEW", color = ComposeColor.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                            Text("Preview each person's front and back, set copies, then print the complete batch.",
                                color = ComposeColor(0xFFDCE6FF), fontSize = 12.sp)
                            Text("Standard card • 85.6 × 54 mm • A4 sheets", color = ComposeColor.White, fontSize = 12.sp)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("People in this print job", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ComposeColor(0xFF172B58))
                            Text("${people.size} person(s) • $totalCopies ready copies", fontSize = 12.sp, color = ComposeColor.Gray)
                        }
                        Button(onClick = {
                            people.add(CnicPerson())
                            selectedPerson = people.lastIndex
                            pdfFile = null
                            status = "Person ${people.size} added. Choose their front and back images."
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add person")
                        }
                    }

                    people.forEachIndexed { index, person ->
                        Card(shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Person ${index + 1}", fontWeight = FontWeight.Bold, color = ComposeColor(0xFF172B58),
                                        modifier = Modifier.weight(1f))
                                    if (people.size > 1) TextButton(onClick = {
                                        people.removeAt(index)
                                        selectedPerson = (selectedPerson.coerceAtMost(people.lastIndex)).coerceAtLeast(0)
                                        pdfFile = null
                                    }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                                        Text("Remove")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    ImagePickCard("FRONT", person.front, Modifier.weight(1f)) {
                                        selectedPerson = index; pickingSide = "front"; picker.launch("image/*")
                                    }
                                    ImagePickCard("BACK", person.back, Modifier.weight(1f)) {
                                        selectedPerson = index; pickingSide = "back"; picker.launch("image/*")
                                    }
                                }
                                OutlinedTextField(
                                    value = person.copies,
                                    onValueChange = { value ->
                                        people[index] = people[index].copy(copies = value.filter(Char::isDigit).take(4))
                                        pdfFile = null
                                    },
                                    label = { Text("Copies for this person") },
                                    supportingText = { Text("Enter 1–1000 copies") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true, modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    when {
                                        person.front == null && person.back == null -> "Add both sides to include this person."
                                        person.front == null -> "Front image is missing."
                                        person.back == null -> "Back image is missing."
                                        (person.copies.toIntOrNull() ?: 0) !in 1..1000 -> "Enter a valid copy count."
                                        else -> "Ready • ${person.copies} paired front/back copies"
                                    },
                                    fontSize = 11.sp, color = ComposeColor(0xFF52627D)
                                )
                            }
                        }
                    }

                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Automatic CNIC adjustment", fontWeight = FontWeight.Bold, color = ComposeColor(0xFF172B58))
                            Text("Both sides are automatically oriented to the same card shape and fitted to the exact same 85.6 × 54 mm (or custom) boundary. Images are fitted without cropping. Fine adjustments are in Settings.",
                                fontSize = 12.sp, color = ComposeColor(0xFF52627D))
                        }
                    }

                    Button(
                        onClick = {
                            val invalid = people.withIndex().filter { it.value.front == null || it.value.back == null ||
                                (it.value.copies.toIntOrNull() ?: 0) !in 1..1000 }
                            if (invalid.isNotEmpty()) {
                                status = "Complete both images and a valid copy count for every person, or remove incomplete people."
                            } else if (!settingsValid) {
                                status = "Check card dimensions and layout in Settings."
                            } else {
                                try {
                                    val jobs = people.map { PersonPrintJob(it.front!!, it.back!!, it.copies.toInt()) }
                                    val result = createBatchCnicPdf(context, jobs, cardW!!, cardH!!, gap!!, margin!!,
                                        columns, showGuides, frontRotation, backRotation,
                                        frontOffsetX, frontOffsetY, backOffsetX, backOffsetY)
                                    pdfFile = result.first
                                    pdfPages = result.second
                                    status = "Ready: $totalCopies copies for ${people.size} people • ${pdfPages / 2} paired A4 sheet(s)."
                                } catch (e: Exception) {
                                    status = "Could not create print file: ${e.message ?: "Unknown error"}"
                                }
                            }
                        },
                        enabled = readyPeople.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("PREPARE DUPLEX PRINT • $totalCopies COPIES", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { pdfFile?.let { printPdf(context, it, pdfPages, duplexMode) }
                            ?: run { status = "Prepare the duplex print first." } },
                        enabled = pdfFile != null,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF12856F)),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("PRINT FRONT + BACK (DUPLEX)", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val file = pdfFile
                            if (file == null) {
                                status = "Prepare the duplex PDF first."
                            } else {
                                try {
                                    val uri = FileProvider.getUriForFile(
                                        context, "${context.packageName}.fileprovider", file
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        clipData = android.content.ClipData.newUri(context.contentResolver, "CNIC duplex PDF", uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Open PDF with Epson or another print app"))
                                } catch (e: Exception) {
                                    status = "Could not share PDF: ${e.message ?: "Unknown error"}"
                                }
                            }
                        },
                        enabled = pdfFile != null,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SHARE PDF WITH EPSON PRINT APP")
                    }
                    OutlinedButton(
                        onClick = {
                            pdfFile?.let { sharePdfToEpsonApps(context, it) }
                                ?: run { status = "Prepare the duplex PDF first." }
                        },
                        enabled = pdfFile != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SHARE PDF TO EPSON PRINT APP")
                    }
                    OutlinedButton(onClick = {
                        people.clear(); people.add(CnicPerson()); selectedPerson = 0
                        pdfFile = null; pdfPages = 0; status = "New print job. Add CNIC images."
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Clear this print job")
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = ComposeColor.White), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("JOB STATUS", color = ComposeColor(0xFF2457D6), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(status, fontSize = 13.sp)
                            if (pdfFile != null) Text("$pdfPages A4 pages • paired front/back PDF ready", fontSize = 11.sp, color = ComposeColor.Gray)
                        }
                    }
                    Text("Images are processed locally and are not saved in print history.", fontSize = 11.sp, color = ComposeColor.Gray)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    width: String, onWidth: (String) -> Unit, height: String, onHeight: (String) -> Unit,
    gap: String, onGap: (String) -> Unit, margin: String, onMargin: (String) -> Unit,
    columns: String, onColumns: (String) -> Unit, guides: Boolean, onGuides: (Boolean) -> Unit,
    frontRotation: Int, onFrontRotation: (Int) -> Unit, backRotation: Int, onBackRotation: (Int) -> Unit,
    frontX: Float, onFrontX: (Float) -> Unit, frontY: Float, onFrontY: (Float) -> Unit,
    backX: Float, onBackX: (Float) -> Unit, backY: Float, onBackY: (Float) -> Unit,
    duplexMode: Int, onDuplexMode: (Int) -> Unit
) {
    Text("Layout & card size", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ComposeColor(0xFF172B58))
    Card(colors = CardDefaults.cardColors(containerColor = ComposeColor.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                NumberField("Width (mm)", width, onWidth, Modifier.weight(1f))
                NumberField("Height (mm)", height, onHeight, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                NumberField("Copy gap (mm)", gap, onGap, Modifier.weight(1f))
                NumberField("Outer page margin (mm)", margin, onMargin, Modifier.weight(1f))
            }
            NumberField("Columns per row (1–4)", columns, onColumns, Modifier.fillMaxWidth())
            Text("Reduced 2 mm default outer margins and 2 mm copy gaps use more of the A4 sheet. CNICs remain at the selected real-world size; left/right free space depends on how many card columns fit.", fontSize = 12.sp, color = ComposeColor(0xFF667085))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = guides, onCheckedChange = onGuides)
                Text("Show dashed cutting guides")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SuggestionChip(onClick = { onWidth("85.6"); onHeight("54") }, label = { Text("Standard CNIC") })
                SuggestionChip(onClick = { onGap("2"); onMargin("2"); onColumns("2") }, label = { Text("Balanced layout") })
            }
        }
    }
    Text("Automatic orientation & fine alignment", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ComposeColor(0xFF172B58))
    Card(colors = CardDefaults.cardColors(containerColor = ComposeColor.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            AlignmentSettings("Front", frontRotation, onFrontRotation, frontX, onFrontX, frontY, onFrontY)
            HorizontalDivider()
            AlignmentSettings("Back", backRotation, onBackRotation, backX, onBackX, backY, onBackY)
            Text("Auto-orientation first matches each image to the card's landscape/portrait shape. Manual rotation and X/Y offsets are applied afterwards. Check alignment on plain paper before using customer CNICs.",
                fontSize = 11.sp, color = ComposeColor(0xFF52627D))
        }
    }
    Text("Duplex printing", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ComposeColor(0xFF172B58))
    Card(colors = CardDefaults.cardColors(containerColor = ComposeColor.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Choose the back-side flip direction:", fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = duplexMode == PrintAttributes.DUPLEX_MODE_LONG_EDGE,
                    onClick = { onDuplexMode(PrintAttributes.DUPLEX_MODE_LONG_EDGE) })
                Column {
                    Text("Flip on long edge", fontWeight = FontWeight.SemiBold)
                    Text("Usually used for landscape cards", fontSize = 11.sp, color = ComposeColor.Gray)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = duplexMode == PrintAttributes.DUPLEX_MODE_SHORT_EDGE,
                    onClick = { onDuplexMode(PrintAttributes.DUPLEX_MODE_SHORT_EDGE) })
                Column {
                    Text("Flip on short edge", fontWeight = FontWeight.SemiBold)
                    Text("Use if your printer flips this way", fontSize = 11.sp, color = ComposeColor.Gray)
                }
            }
            Text("The printer and Android print service must support automatic two-sided printing. If duplex controls are unavailable, print the paired PDF using the printer's manual two-sided workflow.",
                fontSize = 11.sp, color = ComposeColor(0xFF52627D))
        }
    }
}

@Composable
private fun AlignmentSettings(
    title: String, rotation: Int, onRotation: (Int) -> Unit,
    x: Float, onX: (Float) -> Unit, y: Float, onY: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$title side", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("$rotation°", color = ComposeColor(0xFF2457D6), fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onRotation((rotation - 90 + 360) % 360) }, modifier = Modifier.weight(1f)) { Text("↶ Rotate left") }
            OutlinedButton(onClick = { onRotation((rotation + 90) % 360) }, modifier = Modifier.weight(1f)) { Text("↷ Rotate right") }
        }
        Text("Left / right: ${"%.1f".format(x)} mm", fontSize = 12.sp)
        Slider(value = x, onValueChange = onX, valueRange = -5f..5f)
        Text("Up / down: ${"%.1f".format(y)} mm", fontSize = 12.sp)
        Slider(value = y, onValueChange = onY, valueRange = -5f..5f)
        TextButton(onClick = { onRotation(0); onX(0f); onY(0f) }) { Text("Reset $title alignment") }
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(7)) },
        label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true, modifier = modifier)
}

@Composable
private fun ImagePickCard(label: String, bitmap: Bitmap?, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor(0xFFF5F7FC))) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = label,
                modifier = Modifier.fillMaxWidth().height(104.dp))
            else Box(Modifier.fillMaxWidth().height(104.dp).background(ComposeColor(0xFFE7ECF5), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Image, contentDescription = null, tint = ComposeColor(0xFF7890B8), modifier = Modifier.size(32.dp))
            }
            Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(if (bitmap == null) "Choose image" else "Change")
            }
        }
    }
}

private data class PersonPrintJob(val front: Bitmap, val back: Bitmap, val copies: Int)

private fun autoOrient(source: Bitmap, cardWidthMm: Float, cardHeightMm: Float): Bitmap {
    val imageLandscape = source.width >= source.height
    val cardLandscape = cardWidthMm >= cardHeightMm
    if (imageLandscape == cardLandscape) return source
    val matrix = Matrix().apply { postRotate(90f) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun rotateForPrint(source: Bitmap, degrees: Int): Bitmap {
    val normalized = ((degrees % 360) + 360) % 360
    if (normalized == 0) return source
    val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun createBatchCnicPdf(
    context: Context, jobs: List<PersonPrintJob>, widthMm: Float, heightMm: Float,
    gapMm: Float, marginMm: Float, requestedColumns: Int, showGuides: Boolean,
    frontRotation: Int, backRotation: Int,
    frontOffsetXmm: Float, frontOffsetYmm: Float, backOffsetXmm: Float, backOffsetYmm: Float
): Pair<File, Int> {
    val pageWidth = 595
    val pageHeight = 842
    fun pt(mm: Float) = mm * 72f / 25.4f
    val cardW = pt(widthMm); val cardH = pt(heightMm); val gap = pt(gapMm); val margin = pt(marginMm)
    val maxColumns = floor((pageWidth - 2 * margin + gap) / (cardW + gap)).toInt()
    val maxRows = floor((pageHeight - 2 * margin + gap) / (cardH + gap)).toInt()
    val columns = requestedColumns.coerceAtMost(maxColumns)
    if (columns < 1 || maxRows < 1) throw IllegalArgumentException("Selected card size and margins do not fit on A4.")
    val rows = maxRows
    val perSheet = columns * rows
    val copies = jobs.flatMap { job -> List(job.copies) { job } }
    val sheetCount = ceil(copies.size.toFloat() / perSheet).toInt()
    val document = PdfDocument()
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY; style = Paint.Style.STROKE; strokeWidth = 0.65f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(3.5f, 2.5f), 0f)
    }
    val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    for (sheet in 0 until sheetCount) {
        for (side in 0..1) {
            val pageNo = sheet * 2 + side + 1
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo).create()
            val page = document.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val first = sheet * perSheet
            val last = min(first + perSheet, copies.size)
            val copiesOnThisSheet = last - first
            val actualRows = ceil(copiesOnThisSheet.toFloat() / columns).toInt()
            val gridW = columns * cardW + (columns - 1) * gap
            val gridH = actualRows * cardH + (actualRows - 1) * gap
            val startX = (pageWidth - gridW) / 2f
            val startY = (pageHeight - gridH) / 2f
            for (copyIndex in first until last) {
                val slot = copyIndex - first
                val col = slot % columns
                val row = slot / columns
                val job = copies[copyIndex]
                val raw = if (side == 0) job.front else job.back
                val oriented = autoOrient(raw, widthMm, heightMm)
                val source = rotateForPrint(oriented, if (side == 0) frontRotation else backRotation)
                val offsetX = pt(if (side == 0) frontOffsetXmm else backOffsetXmm)
                val offsetY = pt(if (side == 0) frontOffsetYmm else backOffsetYmm)
                val left = startX + col * (cardW + gap)
                val top = startY + row * (cardH + gap)
                val target = RectF(left, top, left + cardW, top + cardH)
                canvas.drawRect(target, whitePaint)
                val scale = min(target.width() / source.width.toFloat(), target.height() / source.height.toFloat())
                val drawW = source.width * scale; val drawH = source.height * scale
                val fitted = RectF(target.centerX() - drawW / 2f + offsetX, target.centerY() - drawH / 2f + offsetY,
                    target.centerX() + drawW / 2f + offsetX, target.centerY() + drawH / 2f + offsetY)
                canvas.drawBitmap(source, null, fitted, imagePaint)
                if (showGuides) canvas.drawRect(target, borderPaint)
            }
            document.finishPage(page)
        }
    }
    val out = File(context.cacheDir, "Raja-CNIC-Batch-${System.currentTimeMillis()}.pdf")
    try { FileOutputStream(out).use { document.writeTo(it) } } finally { document.close() }
    return out to (sheetCount * 2)
}

private fun printPdf(context: Context, file: File, pageCount: Int, duplexMode: Int) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    manager.print("Raja Print Manager - CNIC Duplex", object : PrintDocumentAdapter() {
        override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
            if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
            val info = PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageCount).build()
            callback.onLayoutFinished(info, true)
        }
        override fun onWrite(pages: Array<out android.print.PageRange>?, destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?, callback: WriteResultCallback) {
            try {
                FileInputStream(file).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) }
                }
                callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
            } catch (e: Exception) { callback.onWriteFailed(e.message ?: "Unable to send PDF to printer.") }
        }
    }, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        .setResolution(PrintAttributes.Resolution("raja", "Default", 300, 300))
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .setDuplexMode(duplexMode).build())
}


private fun sharePdfToEpsonApps(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Send CNIC PDF to Epson printing app"))
    } catch (e: Exception) {
        android.widget.Toast.makeText(context, "Unable to share PDF: ${e.message ?: "Unknown error"}", android.widget.Toast.LENGTH_LONG).show()
    }
}
