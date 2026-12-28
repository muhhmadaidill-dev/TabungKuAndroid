package id.tabungku.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Daftar target yang sudah selesai dan diarsipkan. */
@Composable
fun LembarArsip(
    targets: List<TargetTabungan>,
    terkumpulMap: Map<String, Long>,
    sembunyikanSaldo: Boolean,
    onKembalikan: (TargetTabungan) -> Unit,
    onTutup: () -> Unit
) {
    LembarForm(onDismissRequest = onTutup, judul = "📦 Arsip Target Selesai") {
        if (targets.isEmpty()) {
            Text(
                "Belum ada target di arsip. Target yang sudah 100% punya tombol Arsipkan di kartunya.",
                color = Color(0xB3FFFFFF), fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(targets, key = { it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color(0x1AFFFFFF)).padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${t.emoji} ${t.nama}", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Target ${tampilNominal(t.nominal, sembunyikanSaldo)} • sisa dana ${tampilNominal(terkumpulMap[t.id] ?: 0L, sembunyikanSaldo)}",
                                color = Color(0xB3FFFFFF), fontSize = 12.sp
                            )
                            Text("Diarsipkan ${formatTanggalPendek(t.diarsipkan ?: 0L)}", color = Color(0xB3FFFFFF), fontSize = 12.sp)
                        }
                        TextButton(onClick = { onKembalikan(t) }) { Text("Kembalikan") }
                    }
                }
            }
        }
    }
}
