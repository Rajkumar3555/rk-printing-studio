package com.rkprintingstudio.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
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
    var copies by remember { mutableIntStateOf(1) }
    var status by remember { mutableStateOf("Choose both sides of the CNIC to begin.") }
    var pdfFile by remember { mutableStateOf<File?>(null) }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) front = loadBitmap(context, uri)
        status = if (front != null) "Front image selected." else "Could not open front image."
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) back = loadBitmap(context, uri)
        status = if (back != null) "Back image selected." else "Could not open back image."
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = ComposeColor(0xFF2457D6), secondary = ComposeColor(0xFF13A89E), background = ComposeColor(0xFFF4F6FB))) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Column { Text("RK Printing Studio", fontWeight = FontWeight.Bold); Text("Print shop assistant", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ComposeColor.White)
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().background(ComposeColor(0xFFF4F6FB)).padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = ComposeColor(0xFF172B58)), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CNIC DUPLEX PRINT", color = ComposeColor.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text("Arrange front and back sides at CR80 card size on A4 paper.", color = ComposeColor(0xFFDCE6FF), fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = ComposeColor.White)
                            Spacer(Modifier.width(8.dp))
                            Text("85.6 × 54 mm  •  A4 sheet", color = ComposeColor.White, fontSize = 12.sp)
                        }
                    }
                }
                Text("1. Select CNIC images", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ImagePickCard("FRONT SIDE", front, Modifier.weight(1f)) { frontPicker.launch("image/*") }
                    ImagePickCard("BACK SIDE", back, Modifier.weight(1f)) { backPicker.launch("image/*") }
                }
                Text("2. Number of copies", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("$copies ${if (copies == 1) "copy" else "copies"}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Each copy is placed at actual CR80 dimensions.", fontSize = 12.sp, color = ComposeColor.Gray)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { copies = (copies - 1).coerceAtLeast(1) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text("−", fontSize = 20.sp) }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { copies = (copies + 1).coerceAtMost(8) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text("+", fontSize = 20.sp) }
                        }
                    }
                }
                Button(
                    onClick = {
                        if (front == null || back == null) status = "Please select both front and back images first."
                        else try {
                            pdfFile = createCnicPdf(context, front!!, back!!, copies)
                            status = "PDF prepared: 2 pages (front sheet, then back sheet). Tap Print PDF."
                        } catch (e: Exception) { status = "PDF error: ${e.message}" }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("CREATE CNIC PRINT PDF", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { pdfFile?.let { printPdf(context, it) } ?: run { status = "Create the PDF first." } },
                    enabled = pdfFile != null,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF12856F)),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PRINT PDF", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { front = null; back = null; copies = 1; pdfFile = null; status = "Ready for a new job." },
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Default.RestartAlt, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Reset this job") }

                Card(colors = CardDefaults.cardColors(containerColor = ComposeColor.White), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("STATUS", color = ComposeColor(0xFF2457D6), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text(status, fontSize = 13.sp)
                    }
                }
                Text("Printing note: choose A4 paper and 100% / Actual Size in the print settings. For automatic duplex, use the printer's duplex option. If it does not support duplex, print the front page first and re-feed the sheet for the back page. Test alignment on plain paper before using a customer's card.", fontSize = 12.sp, color = ComposeColor.DarkGray)
                Text("Version 1.0 • Works offline • CNIC layout is a starting print template; printer alignment must be calibrated.", fontSize = 11.sp, color = ComposeColor.Gray)
            }
        }
    }
}

@Composable
private fun ImagePickCard(label: String, bitmap: Bitmap?, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = label, modifier = Modifier.fillMaxWidth().height(100.dp))
            else Box(Modifier.fillMaxWidth().height(100.dp).background(ComposeColor(0xFFEFF3FA), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Image, contentDescription = null, tint = ComposeColor(0xFF7890B8), modifier = Modifier.size(34.dp))
            }
            Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(if (bitmap == null) "Choose image" else "Change") }
        }
    }
}

private fun createCnicPdf(context: Context, front: Bitmap, back: Bitmap, copies: Int): File {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val cardW = 243.2f
    val cardH = 153.4f
    val marginX = 36f
    val gapX = 20f
    val gapY = 22f
    val startY = 55f
    val columns = 2
    val slots = min(copies, 8)
    listOf(front, back).forEachIndexed { side, bitmap ->
        val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, side + 1).create()
        val page = document.startPage(info)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        val guide = Paint(Paint.ANTI_ALIAS_FLAG)
        guide.color = Color.DKGRAY
        guide.style = Paint.Style.STROKE
        guide.strokeWidth = 0.7f
        guide.pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 3f), 0f)
        for (i in 0 until slots) {
            val col = i % columns
            val row = i / columns
            val x = marginX + col * (cardW + gapX)
            val y = startY + row * (cardH + gapY)
            val rect = RectF(x, y, x + cardW, y + cardH)
            canvas.drawBitmap(bitmap, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawRect(rect, guide)
        }
        document.finishPage(page)
    }
    val out = File(context.cacheDir, "RK-CNIC-${System.currentTimeMillis()}.pdf")
    FileOutputStream(out).use { document.writeTo(it) }
    document.close()
    return out
}

private fun printPdf(context: Context, file: File) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    manager.print("RK Printing Studio - CNIC", object : PrintDocumentAdapter() {
        override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?, cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
            if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
            val info = PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(2).build()
            callback.onLayoutFinished(info, true)
        }
        override fun onWrite(pages: Array<out android.print.PageRange>?, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?, callback: WriteResultCallback) {
            try {
                FileInputStream(file).use { input -> FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) } }
                callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
            } catch (e: Exception) { callback.onWriteFailed(e.message) }
        }
    }, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setResolution(android.print.PrintAttributes.Resolution("rk", "Default", 300, 300)).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
}
