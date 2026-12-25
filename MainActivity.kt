
package id.tabungku.app

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

data class Transaksi(
    val judul: String,
    val jumlah: Long
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(
            "tabungku_data",
            Context.MODE_PRIVATE
        )

        var saldoAwal = prefs.getLong("saldo", 0L)

        val riwayatAwal = mutableListOf<Transaksi>()

        try {
            val array = JSONArray(
                prefs.getString("riwayat", "[]")
            )

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                riwayatAwal.add(
                    Transaksi(
                        item.getString("judul"),
                        item.getLong("jumlah")
                    )
                )
            }
        } catch (_: Exception) {
            // Data riwayat tidak terbaca.
        }

        setContent {
            var saldo by remember {
                mutableLongStateOf(saldoAwal)
            }

            var riwayat by remember {
                mutableStateOf(riwayatAwal.toList())
            }

            var nominal by remember {
                mutableStateOf("")
            }

            var dialog by remember {
                mutableStateOf(false)
            }

            var jenis by remember {
                mutableStateOf("Tambah")
            }

            var pesan by remember {
                mutableStateOf("")
            }

            val rupiah = NumberFormat.getCurrencyInstance(
                Locale("in", "ID")
            )

            fun simpanData(
                saldoBaru: Long,
                daftar: List<Transaksi>
            ) {
                val array = JSONArray()

                daftar.forEach { transaksi ->
                    val item = JSONObject()
                    item.put("judul", transaksi.judul)
                    item.put("jumlah", transaksi.jumlah)
                    array.put(item)
                }

                prefs.edit()
                    .putLong("saldo", saldoBaru)
                    .putString("riwayat", array.toString())
                    .apply()
            }

            MaterialTheme {
                Scaffold { padding ->

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(20.dp)
                    ) {

                        Text(
                            text = "TabungKu",
                            style = MaterialTheme.typography.headlineLarge
                        )

                        Spacer(Modifier.height(20.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text("Total Saldo")

                                Spacer(Modifier.height(10.dp))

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
                            Text("Tambah Tabungan")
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
                            Text("Ambil Tabungan")
                        }

                        Spacer(Modifier.height(25.dp))

                        Text(
                            "Riwayat Transaksi",
                            style = MaterialTheme.typography.titleLarge
                        )

                        Spacer(Modifier.height(10.dp))

                        if (riwayat.isEmpty()) {
                            Text("Belum ada transaksi.")
                        } else {
                            LazyColumn {
                                items(riwayat) { transaksi ->

                                    ListItem(
                                        headlineContent = {
                                            Text(transaksi.judul)
                                        },
                                        supportingContent = {
                                            Text(
                                                rupiah.format(
                                                    transaksi.jumlah
                                                )
                                            )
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
                        onDismissRequest = {
                            dialog = false
                        },

                        title = {
                            Text("$jenis Tabungan")
                        },

                        text = {
                            Column {
                                OutlinedTextField(
                                    value = nominal,
                                    onValueChange = {
                                        nominal = it.filter { karakter ->
                                            karakter.isDigit()
                                        }
                                    },
                                    label = {
                                        Text("Nominal Rupiah")
                                    }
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

                                    when {
                                        angka == null || angka <= 0 -> {
                                            pesan = "Nominal tidak valid."
                                        }

                                        jenis == "Ambil" && angka > saldo -> {
                                            pesan = "Saldo tidak mencukupi."
                                        }

                                        jenis == "Tambah" &&
                                            saldo > Long.MAX_VALUE - angka -> {
                                            pesan = "Saldo melebihi batas."
                                        }

                                        else -> {
                                            val saldoBaru =
                                                if (jenis == "Tambah") {
                                                    saldo + angka
                                                } else {
                                                    saldo - angka
                                                }

                                            val daftarBaru = listOf(
                                                Transaksi(jenis, angka)
                                            ) + riwayat

                                            simpanData(
                                                saldoBaru,
                                                daftarBaru
                                            )

                                            saldo = saldoBaru
                                            riwayat = daftarBaru
                                            dialog = false
                                            pesan = ""
                                        }
                                    }
                                }
                            ) {
                                Text("Simpan")
                            }
                        },

                        dismissButton = {
                            TextButton(
                                onClick = {
                                    dialog = false
                                }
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
