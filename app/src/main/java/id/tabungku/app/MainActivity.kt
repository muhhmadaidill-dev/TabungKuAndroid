package id.tabungku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

data class Transaksi(
    val judul: String,
    val jumlah: Long
)

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Muat data yang tersimpan di HP
        val data = getSharedPreferences("tabungku", MODE_PRIVATE)
        val saldoAwal = data.getLong("saldo", 0L)
        val riwayatAwal = data.getString("riwayat", "").orEmpty()
            .lines()
            .mapNotNull { baris ->
                val bagian = baris.split("|")
                val jumlah = bagian.getOrNull(1)?.toLongOrNull()
                if (jumlah == null) null else Transaksi(bagian[0], jumlah)
            }

        setContent {
            var saldo by remember { mutableLongStateOf(saldoAwal) }
            var riwayat by remember {
                mutableStateOf(riwayatAwal)
            }
            var nominal by remember { mutableStateOf("") }
            var dialog by remember { mutableStateOf(false) }
            var jenis by remember { mutableStateOf("Tambah") }
            var pesan by remember { mutableStateOf("") }

            val rupiah = NumberFormat.getCurrencyInstance(
                Locale("in", "ID")
            )

            MaterialTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("TabungKu") }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(20.dp)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp)
                            ) {
                                Text("Total Saldo")
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    rupiah.format(saldo),
                                    style = MaterialTheme.typography.headlineMedium
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Button(
                            onClick = {
                                jenis = "Tambah"
                                nominal = ""
                                pesan = ""
                                dialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("＋ Tambah Tabungan")
                        }

                        OutlinedButton(
                            onClick = {
                                jenis = "Ambil"
                                nominal = ""
                                pesan = ""
                                dialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("− Ambil Tabungan")
                        }

                        Spacer(Modifier.height(24.dp))
                        Text(
                            "Riwayat Transaksi",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(10.dp))

                        if (riwayat.isEmpty()) {
                            Text("Belum ada transaksi.")
                        } else {
                            LazyColumn {
                                items(riwayat) { item ->
                                    ListItem(
                                        headlineContent = {
                                            Text(item.judul)
                                        },
                                        supportingContent = {
                                            Text(rupiah.format(item.jumlah))
                                        }
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }

                if (dialog) {
                    AlertDialog(
                        onDismissRequest = { dialog = false },
                        title = { Text("$jenis Tabungan") },
                        text = {
                            Column {
                                OutlinedTextField(
                                    value = nominal,
                                    onValueChange = {
                                        nominal = it.filter { c -> c.isDigit() }
                                    },
                                    label = { Text("Nominal Rupiah") }
                                )
                                if (pesan.isNotEmpty()) {
                                    Text(pesan)
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val angka = nominal.toLongOrNull()

                                    if (angka == null || angka <= 0) {
                                        pesan = "Masukkan nominal yang benar."
                                    } else if (
                                        jenis == "Ambil" && angka > saldo
                                    ) {
                                        pesan = "Saldo tidak mencukupi."
                                    } else {
                                        if (jenis == "Tambah") {
                                            saldo += angka
                                        } else {
                                            saldo -= angka
                                        }

                                        riwayat = listOf(
                                            Transaksi(jenis, angka)
                                        ) + riwayat

                                        // Simpan ke HP
                                        data.edit()
                                            .putLong("saldo", saldo)
                                            .putString(
                                                "riwayat",
                                                riwayat.joinToString("\n") {
                                                    "${it.judul}|${it.jumlah}"
                                                }
                                            )
                                            .apply()

                                        dialog = false
                                        pesan = ""
                                    }
                                }
                            ) {
                                Text("Simpan")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { dialog = false }
                            ) {
                                Text("Batal")
                            }
                        }
                    )
                }
            }
        }
    }
}
