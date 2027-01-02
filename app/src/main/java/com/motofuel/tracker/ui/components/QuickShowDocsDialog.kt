package com.motofuel.tracker.ui.components

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.motofuel.tracker.data.DocumentStore
import com.motofuel.tracker.model.DocumentType
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.VehicleDocument
import com.motofuel.tracker.ui.theme.MotoFuelColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-screen high-brightness swipeable card deck (RC -> DL -> Insurance -> PUC -> others)
 * built for quick roadside / traffic-check inspection in India.
 */
@Composable
fun QuickShowDocsDialog(
    documents: List<VehicleDocument>,
    vehicleName: String,
    initialDocId: Long? = null,
    onExternalLaunch: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    // Boost screen brightness to 100% while Quick Show is open, restore on dismiss
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: -1f
        window?.let {
            it.attributes = it.attributes.apply { screenBrightness = 1f }
        }
        onDispose {
            window?.let {
                it.attributes = it.attributes.apply { screenBrightness = prevBrightness }
            }
        }
    }

    val priorityOrder = listOf(
        DocumentType.RC,
        DocumentType.DL,
        DocumentType.INSURANCE,
        DocumentType.PUC,
        DocumentType.WARRANTY,
        DocumentType.INVOICE,
        DocumentType.OTHER
    )
    val sortedDocs = documents.sortedBy { priorityOrder.indexOf(it.type).let { idx -> if (idx < 0) 99 else idx } }
    val initialIdx = initialDocId?.let { id -> sortedDocs.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { sortedDocs.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0D12))
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Quick Show • Traffic Check", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("$vehicleName • Swipe left/right • Max brightness", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E293B))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            // Swipeable doc cards
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val doc = sortedDocs[page]
                val daysLeft = doc.expiryDateMs?.let { Formatters.daysUntil(it) }
                val (badgeText, badgeBg, badgeFg) = when {
                    daysLeft == null -> Triple("STORED", Color(0xFF334155), Color.White)
                    daysLeft < 0L -> Triple("EXPIRED ${-daysLeft}d AGO", Color(0xFF7F1D1D), Color(0xFFFCA5A5))
                    daysLeft == 0L -> Triple("EXPIRES TODAY", Color(0xFF7F1D1D), Color(0xFFFCA5A5))
                    daysLeft <= 30L -> Triple("EXPIRES IN ${daysLeft}d", Color(0xFF78350F), Color(0xFFFDE68A))
                    else -> Triple("VALID • ${daysLeft}d LEFT", Color(0xFF14532D), Color(0xFF86EFAC))
                }

                val previewBmp by produceState<Bitmap?>(initialValue = null, doc.filePath) {
                    value = if (doc.filePath.isNotBlank()) loadPreviewBitmap(doc.filePath) else null
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .border(2.dp, Color(0xFFE2E8F0), RoundedCornerShape(24.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.title, color = Color(0xFF0F172A), fontSize = 22.sp, fontWeight = FontWeight.Black)
                            if (doc.isShared) {
                                Text("Shared • All Vehicles", color = Color(0xFF475569), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeBg)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(badgeText, color = badgeFg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (doc.docNumber.isNotBlank() || doc.expiryDateMs != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFF1F5F9))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("NUMBER", color = Color(0xFF64748B), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(doc.docNumber.ifBlank { "—" }, color = Color(0xFF0F172A), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("VALID TILL", color = Color(0xFF64748B), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    doc.expiryDateMs?.let { Formatters.dateFull(it) } ?: "—",
                                    color = Color(0xFF0F172A),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Document Image / PDF Page-1 Preview
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp!!.asImageBitmap(),
                                contentDescription = doc.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(Icons.Rounded.Badge, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(44.dp))
                                Text(
                                    text = if (doc.filePath.isBlank()) "No file attached yet" else "Tap Open Full to view file",
                                    color = Color(0xFF64748B),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (doc.filePath.isNotBlank()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onExternalLaunch()
                                    if (!DocumentStore.openDocument(context, doc.filePath)) {
                                        Toast.makeText(context, "Document file not found", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Full", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    onExternalLaunch()
                                    if (!DocumentStore.shareDocument(context, doc.title, doc.filePath)) {
                                        Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Dot indicators
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                sortedDocs.forEachIndexed { idx, _ ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
                            .width(if (active) 22.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (active) c.primary else Color(0xFF475569))
                    )
                }
            }
        }
    }
}

private suspend fun loadPreviewBitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
    val file = File(path)
    if (!file.exists()) return@withContext null
    runCatching {
        if (file.extension.equals("pdf", ignoreCase = true)) {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@runCatching null
                    renderer.openPage(0).use { page ->
                        val scale = (1080f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                        val w = (page.width * scale).toInt().coerceAtMost(1400)
                        val h = (page.height * scale).toInt().coerceAtMost(1800)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > 1400 || opts.outHeight / sample > 1800) {
                sample *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()
}
