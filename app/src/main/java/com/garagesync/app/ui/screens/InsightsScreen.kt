package com.garagesync.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import com.garagesync.app.data.logic.*
import com.garagesync.app.data.model.*
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.components.*
import com.garagesync.app.ui.theme.*
import com.garagesync.app.util.*
import java.time.YearMonth

@Composable
fun InsightsScreen(viewModel: GarageSyncViewModel, data: VehicleData, onBack: () -> Unit) {
    var span by rememberSaveable { mutableIntStateOf(6) }
    val months = remember(data, span) { data.months(span) }
    val fuel = months.sumOf { it.fuel }
    val service = months.sumOf { it.service }
    val total = fuel + service
    val start = months.first().month
    val inSpan = remember(data, span) {
        data.copy(
            fuel = data.fuel.filter { YearMonth.from(it.dateMillis.toLocalDate()) in start..YearMonth.now() },
            service = data.service.filter { YearMonth.from(it.dateMillis.toLocalDate()) in start..YearMonth.now() },
        )
    }
    // Months before the first entry would drag the averages down.
    val counted = months.dropWhile { it.total == 0.0 }.size.coerceAtLeast(1)
    val savePdf = rememberReportSaver(viewModel, excel = false, "Last $span months") { listOf(inSpan) }

    Page("Insights", onBack) {
        Segments(listOf("3 months", "6 months"), if (span == 3) 0 else 1, { span = if (it == 0) 3 else 6 }, strong = true)
        Hero {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                val share = if (total > 0) (fuel / total).toFloat() else 0f
                Ring(share, Periwinkle, if (total > 0) Amber else colors.heroTrack, 15.dp, round = false) {
                    Figure("${Math.round(share * 100)}%", 30)
                    Label("fuel", size = 14f, color = colors.heroMuted)
                }
                Column(Modifier.weight(1f)) {
                    Label("Total spent", color = colors.heroMuted)
                    Figure(money(total), if (total >= 1_00_000) 28 else 36, Modifier.padding(top = 2.dp, bottom = 12.dp))
                    @Composable
                    fun Line(color: Color, label: String, value: Double) = Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
                        Label(label, Modifier.weight(1f).padding(start = 8.dp))
                        Label(money(value), weight = 600)
                    }
                    Line(Periwinkle, "Fuel", fuel)
                    Line(Amber, "Service", service)
                }
            }
        }
        val jobs = inSpan.service.groupBy { it.description.trim().lowercase() }.values
            .map { it.first().description to it.sumOf { e -> e.cost } }.sortedByDescending { it.second }.take(6)
        Panel {
            SectionTitle("Service costs, highest first")
            if (jobs.isEmpty()) Label("No service in this period.", Modifier.padding(top = 6.dp), color = colors.muted)
            Column(Modifier.padding(top = if (jobs.isEmpty()) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                jobs.forEach { (name, cost) ->
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Label(name, Modifier.weight(1f), maxLines = 1)
                            Label(money(cost), weight = 600)
                        }
                        Spacer(Modifier.height(4.dp))
                        Meter(if (jobs[0].second > 0) (cost / jobs[0].second).toFloat() else 0f, Amber, colors.field, 8.dp)
                    }
                }
            }
        }
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Figure(money(total / counted), 24)
                    Label("Average a month", size = 14f, color = colors.muted)
                }
                Column(Modifier.weight(1f)) {
                    Figure("About ${money(Math.round(fuel / counted / 100) * 100.0)}", 24)
                    Label("Likely fuel cost in ${YearMonth.now().plusMonths(1).longName()}", size = 14f, color = colors.muted)
                }
            }
        }
        OutlineButton("Download report", Glyph.Download, savePdf)
    }
}
