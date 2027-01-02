package com.motofuel.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.motofuel.tracker.ui.theme.MotoFuelColors
import kotlinx.coroutines.launch

private data class IntroSlide(
    val badge: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
    val highlights: List<String>
)

@Composable
fun OnboardingDialog(
    showSampleButton: Boolean,
    onFinish: () -> Unit,
    onTrySample: () -> Unit
) {
    val c = MotoFuelColors.current
    val scope = rememberCoroutineScope()

    val slides = listOf(
        IntroSlide(
            badge = "MILEAGE & WIDGETS",
            title = "Track Real Efficiency\nRight on Home Screen",
            body = "Track every bike, scooter, or car (Petrol, Diesel, Hybrid, CNG & EV) in ₹ INR — 100% offline with zero ads.",
            icon = Icons.Rounded.LocalGasStation,
            highlights = listOf(
                "Exact km/L, km/kWh & km/kg efficiency + ₹/km",
                "4×2 & 2×2 widgets with quick Odo & + Fill/+ Charge",
                "Shareable 1080×1350 Efficiency Cards"
            )
        ),
        IntroSlide(
            badge = "DOCUMENT VAULT",
            title = "Traffic-Check Ready\nIn One Tap",
            body = "Store RC, DL (shared across all vehicles), Insurance, PUC & service invoices safely offline.",
            icon = Icons.Rounded.Badge,
            highlights = listOf(
                "OCR auto-reads expiry dates & plate numbers",
                "Max-brightness swipeable Quick Show deck",
                "Optional Biometric / PIN vault lock"
            )
        ),
        IntroSlide(
            badge = "TRIPS & MOTOMECHG",
            title = "Split Trip Costs &\nSmart Care Picks",
            body = "Find nearby destinations, estimate fuel or charge before you ride, and get timely service reminders.",
            icon = Icons.Rounded.Map,
            highlights = listOf(
                "Nearby-first map search + Google Maps launch",
                "Split trip fuel or charge cost across 1–5 riders",
                "Curated Bike & Car picks in the Shop tab"
            )
        )
    )

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val isLastPage = pagerState.currentPage == slides.lastIndex

    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .safeDrawingPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MotoFuel",
                    color = c.primary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(999.dp))
                        .clickable(onClick = onFinish)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isLastPage) "Close" else "Skip",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Swipeable Intro Slides
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val slide = slides[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.primarySoft)
                            .border(1.dp, c.primary.copy(alpha = 0.35f), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.secondarySoft)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = slide.badge,
                            color = c.secondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = slide.title,
                        color = c.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        lineHeight = 32.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = slide.body,
                        color = c.textSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        slide.highlights.forEach { point ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(c.primary)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = point,
                                    color = c.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Dots + CTA
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.indices.forEach { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(7.dp)
                                .width(if (active) 24.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (active) c.primary else c.cardBorder)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isLastPage) {
                            onFinish()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        text = if (isLastPage) "Get Started" else "Next",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isLastPage && showSampleButton) {
                    OutlinedButton(
                        onClick = onTrySample,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Try with Sample Data", color = c.secondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
