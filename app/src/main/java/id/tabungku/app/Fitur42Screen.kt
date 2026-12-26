package id.tabungku.app

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale

@Composable
fun Fitur42Screen(
    transaksi: List<Transaksi>,
    aksen: Color,
    kacaBrush: androidx.compose.ui.graphics.Brush,
    formatNominal: (Long) -> String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { TabungKuDbHelper(context.applicationContext) }
    var tab by remember { mutableStateOf("Kalender") }
    var agenda by remember { mutableStateOf(emptyList<AgendaKeuangan>()) }
    var utang by remember { mutableStateOf(emptyList<CatatanUtang>()) }
    var dashboard by remember { mutableStateOf(KonfigurasiDashboard()) }
    var namaAgenda by remember { mutableStateOf("") }
    var nominalAgenda by remember { mutableStateOf("") }
    var jenisAgenda by remember { mutableStateOf(JenisAgenda.PENGINGAT) }
    var waktuAgenda by remember { mutableStateOf(System.currentTimeMillis()) }
    var namaPihak by remember { mutableStateOf("") }
    var nominalUtang by remember { mutableStateOf("") }
    var jenisUtang by remember { mutableStateOf(JenisUtang.UTANG) }
    var jatuhTempoUtang by remember { mutableStateOf<Long?>(null) }
    var pembayaran by remember { mutableStateOf("") }
    var utangTerpilih by remember { mutableStateOf<String?>(null) }
    var pesanError by remember { mutableStateOf<String?>(null) }

    fun muat() {
        scope.launch {
            val data = withContext(Dispatchers.IO) {
                Triple(db.muatAgenda(), db.muatUtang(), db.muatDashboard() ?: KonfigurasiDashboard())
            }
            agenda = data.first
            utang = data.second
            dashboard = data.third
        }
    }
    LaunchedEffect(Unit) { muat() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth().background(Color(0x22FFFFFF), RoundedCornerShape(20.dp)).padding(18.dp)) {
            Text("FITUR BARU • V4.2", color = aksen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Pusat Keuangan", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Kalender, utang-piutang, dashboard, dan analisis lokal.", color = Color.LightGray, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Kalender", "Utang", "Dashboard", "Analisis").forEach { label ->
                FilterChip(
                    selected = tab == label,
                    onClick = { tab = label },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }

        when (tab) {
            "Kalender" -> {
                Text("Agenda keuangan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                OutlinedTextField(
                    value = namaAgenda, onValueChange = { namaAgenda = it },
                    label = { Text("Nama agenda") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nominalAgenda, onValueChange = { nominalAgenda = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp), opsional") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = waktuAgenda }
                    DatePickerDialog(context, { _, year, month, day ->
                        waktuAgenda = Calendar.getInstance().apply { set(year, month, day, 12, 0, 0) }.timeInMillis
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Tanggal: ${SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(waktuAgenda))}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(JenisAgenda.PEMASUKAN, JenisAgenda.PENGELUARAN, JenisAgenda.TAGIHAN, JenisAgenda.PENGINGAT).forEach { jenis ->
                        FilterChip(selected = jenisAgenda == jenis, onClick = { jenisAgenda = jenis }, label = {
                            Text(when (jenis) {
                                JenisAgenda.PEMASUKAN -> "Masuk"
                                JenisAgenda.PENGELUARAN -> "Keluar"
                                JenisAgenda.TAGIHAN -> "Tagihan"
                                JenisAgenda.PENGINGAT -> "Ingatkan"
                            }, fontSize = 10.sp)
                        })
                    }
                }
                Button(
                    onClick = {
                        val nominal = nominalAgenda.toLongOrNull() ?: 0L
                        if (namaAgenda.isBlank()) pesanError = "Nama agenda wajib diisi."
                        else scope.launch {
                            val item = AgendaKeuangan(judul = namaAgenda.trim(), jenis = jenisAgenda, nominal = nominal, waktu = waktuAgenda)
                            withContext(Dispatchers.IO) { db.simpanAgenda(item) }
                            namaAgenda = ""; nominalAgenda = ""; waktuAgenda = System.currentTimeMillis(); pesanError = null; muat()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = aksen),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Tambah agenda", color = Color(0xFF10251D)) }
                Text("Agenda tersimpan", color = Color.White, fontWeight = FontWeight.SemiBold)
                if (agenda.isEmpty()) Text("Belum ada agenda.", color = Color.LightGray)
                agenda.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().background(Color(0x22FFFFFF), RoundedCornerShape(14.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.judul, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("${item.jenis.name.lowercase().replace('_', ' ')} • ${SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(item.waktu))}", color = Color.LightGray, fontSize = 12.sp)
                            if (item.nominal > 0) Text(formatNominal(item.nominal), color = aksen, fontSize = 12.sp)
                        }
                        TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { db.hapusAgenda(item.id) }; muat() } }) { Text("Hapus") }
                    }
                }
            }
            "Utang" -> {
                Text("Kelola utang & piutang", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                OutlinedTextField(value = namaPihak, onValueChange = { namaPihak = it }, label = { Text("Nama orang / pihak") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nominalUtang, onValueChange = { nominalUtang = it.filter(Char::isDigit) }, label = { Text("Nominal awal (Rp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance()
                    DatePickerDialog(context, { _, year, month, day ->
                        jatuhTempoUtang = Calendar.getInstance().apply { set(year, month, day, 12, 0, 0) }.timeInMillis
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(jatuhTempoUtang?.let { "Jatuh tempo: ${SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(it))}" } ?: "Atur tanggal jatuh tempo (opsional)")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = jenisUtang == JenisUtang.UTANG, onClick = { jenisUtang = JenisUtang.UTANG }, label = { Text("Saya berutang") })
                    FilterChip(selected = jenisUtang == JenisUtang.PIUTANG, onClick = { jenisUtang = JenisUtang.PIUTANG }, label = { Text("Orang berutang") })
                }
                Button(onClick = {
                    val jumlah = nominalUtang.toLongOrNull()
                    if (namaPihak.isBlank() || jumlah == null || jumlah <= 0L) pesanError = "Isi nama dan nominal yang valid."
                    else scope.launch {
                        withContext(Dispatchers.IO) { db.simpanUtang(CatatanUtang(namaPihak = namaPihak.trim(), jenis = jenisUtang, nominalAwal = jumlah, jatuhTempo = jatuhTempoUtang)) }
                        namaPihak = ""; nominalUtang = ""; jatuhTempoUtang = null; pesanError = null; muat()
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = aksen), modifier = Modifier.fillMaxWidth()) { Text("Simpan catatan", color = Color(0xFF10251D)) }

                utang.forEach { item ->
                    Column(Modifier.fillMaxWidth().background(Color(0x22FFFFFF), RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(item.namaPihak + if (item.jenis == JenisUtang.UTANG) " • Utang" else " • Piutang", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Sisa: ${formatNominal(item.sisa)} • ${item.status.name.lowercase().replace('_', ' ')}", color = if (item.sisa == 0L) Color(0xFF6EE7B7) else Color.LightGray, fontSize = 12.sp)
                        if (item.sisa > 0L) {
                            OutlinedTextField(
                                value = if (utangTerpilih == item.id) pembayaran else "",
                                onValueChange = { utangTerpilih = item.id; pembayaran = it.filter(Char::isDigit) },
                                label = { Text("Pembayaran masuk (Rp)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    val dibayar = pembayaran.toLongOrNull()
                                    if (dibayar == null || dibayar <= 0L || dibayar > item.sisa) pesanError = "Nominal pembayaran tidak valid."
                                    else scope.launch {
                                        withContext(Dispatchers.IO) { db.simpanUtang(item.copy(sudahDibayar = item.sudahDibayar + dibayar)) }
                                        pembayaran = ""; utangTerpilih = null; pesanError = null; muat()
                                    }
                                }) { Text("Catat bayar") }
                                TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { db.hapusUtang(item.id) }; muat() } }) { Text("Hapus") }
                            }
                        } else {
                            TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { db.hapusUtang(item.id) }; muat() } }) { Text("Hapus catatan") }
                        }
                    }
                }
                if (utang.isEmpty()) Text("Belum ada catatan utang/piutang.", color = Color.LightGray)
            }
            "Dashboard" -> {
                Text("Atur kartu Beranda", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Centang kartu yang ingin ditampilkan. Pengaturan disimpan di perangkat.", color = Color.LightGray, fontSize = 12.sp)
                dashboard.urutanKartu.distinct().forEach { kartu ->
                    val aktif = kartu !in dashboard.kartuTersembunyi
                    Row(Modifier.fillMaxWidth().clickable {
                        val tersembunyi = if (aktif) dashboard.kartuTersembunyi + kartu else dashboard.kartuTersembunyi - kartu
                        val baru = dashboard.copy(kartuTersembunyi = tersembunyi)
                        dashboard = baru
                        scope.launch { withContext(Dispatchers.IO) { db.simpanDashboard(baru) } }
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = aktif, onCheckedChange = { checked ->
                            val tersembunyi = if (checked) dashboard.kartuTersembunyi - kartu else dashboard.kartuTersembunyi + kartu
                            val baru = dashboard.copy(kartuTersembunyi = tersembunyi)
                            dashboard = baru
                            scope.launch { withContext(Dispatchers.IO) { db.simpanDashboard(baru) } }
                        })
                        Text(kartu.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val urutan = dashboard.urutanKartu.toMutableList()
                            val index = urutan.indexOf(kartu)
                            if (index > 0) {
                                val pindah = urutan.removeAt(index)
                                urutan.add(index - 1, pindah)
                                val baru = dashboard.copy(urutanKartu = urutan)
                                dashboard = baru
                                scope.launch { withContext(Dispatchers.IO) { db.simpanDashboard(baru) } }
                            }
                        }) { Text("↑") }
                        TextButton(onClick = {
                            val urutan = dashboard.urutanKartu.toMutableList()
                            val index = urutan.indexOf(kartu)
                            if (index >= 0 && index < urutan.lastIndex) {
                                val pindah = urutan.removeAt(index)
                                urutan.add(index + 1, pindah)
                                val baru = dashboard.copy(urutanKartu = urutan)
                                dashboard = baru
                                scope.launch { withContext(Dispatchers.IO) { db.simpanDashboard(baru) } }
                            }
                        }) { Text("↓") }
                    }
                }
            }
            else -> {
                Text("Analisis keuangan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                val insight = remember(transaksi) { buatInsightKeuangan(transaksi, 0L) }
                insight.forEach { item ->
                    Column(Modifier.fillMaxWidth().background(Color(0x22FFFFFF), RoundedCornerShape(14.dp)).padding(14.dp)) {
                        Text(item.judul, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(item.pesan, color = Color.LightGray, fontSize = 13.sp)
                    }
                }
                Text("Analisis diproses lokal dari transaksi perangkat ini.", color = aksen, fontSize = 12.sp)
            }
        }
        pesanError?.let { Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp) }
        Spacer(Modifier.height(10.dp))
    }
}
