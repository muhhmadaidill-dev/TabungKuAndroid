package id.tabungku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF142B4A)
private val Teal = Color(0xFF18A999)
private val Pale = Color(0xFFF4F7FB)
private val Muted = Color(0xFF718096)

data class Tx(val id: Long, val title: String, val amount: Long, val deposit: Boolean, val date: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TabungKuApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabungKuApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("tabungku_data", 0) }
    var goal by remember { mutableLongStateOf(prefs.getLong("goal", 1_000_000L)) }
    var transactions by remember { mutableStateOf(loadTransactions(prefs.getString("transactions", "[]") ?: "[]")) }
    val balance = transactions.sumOf { if (it.deposit) it.amount else -it.amount }.coerceAtLeast(0L)
    var dialog by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var titleText by remember { mutableStateOf("") }
    var goalText by remember { mutableStateOf("") }

    fun save() {
        val arr = JSONArray()
        transactions.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title).put("amount", it.amount)
                .put("deposit", it.deposit).put("date", it.date))
        }
        prefs.edit().putString("transactions", arr.toString()).putLong("goal", goal).apply()
    }

    MaterialTheme(
        colorScheme = lightColorScheme(primary = Navy, secondary = Teal, background = Pale, surface = Color.White)
    ) {
        Scaffold(containerColor = Pale, topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("TabungKu", fontWeight = FontWeight.Bold, color = Navy)
                        Text("Atur uang, capai tujuan", fontSize = 12.sp, color = Muted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Pale)
            )
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Navy)) {
                        Column(Modifier.fillMaxWidth().padding(22.dp)) {
                            Text("TOTAL SALDO", color = Color(0xFFB9C8D9), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            Text(rupiah(balance), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(18.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Savings, contentDescription = null, tint = Color(0xFF7DE0D0))
                                Spacer(Modifier.width(8.dp))
                                Text("Terus konsisten menabung!", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Flag, contentDescription = null, tint = Teal)
                                Spacer(Modifier.width(8.dp))
                                Text("Target tabungan", fontWeight = FontWeight.Bold, color = Navy)
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { goalText = goal.toString(); dialog = "goal" }) { Text("Ubah target") }
                            }
                            Text(rupiah(goal), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
                            Spacer(Modifier.height(12.dp))
                            val progress = if (goal > 0) (balance.toFloat() / goal).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(9.dp), color = Teal, trackColor = Pale)
                            Spacer(Modifier.height(7.dp))
                            Row {
                                Text("${(progress * 100).toInt()}% tercapai", color = Teal, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Spacer(Modifier.weight(1f))
                                Text("Sisa ${rupiah((goal - balance).coerceAtLeast(0))}", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ActionCard("Tambah", "Simpan uang", Teal, Icons.Default.Add, Modifier.weight(1f)) {
                            titleText = ""; amountText = ""; dialog = "deposit"
                        }
                        ActionCard("Tarik", "Ambil uang", Color(0xFFE28B55), Icons.Default.ArrowUpward, Modifier.weight(1f)) {
                            titleText = ""; amountText = ""; dialog = "withdraw"
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Riwayat transaksi", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Navy)
                        Spacer(Modifier.weight(1f))
                        Text("${transactions.size} transaksi", color = Muted, fontSize = 12.sp)
                    }
                }
                if (transactions.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Savings, contentDescription = null, tint = Muted, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Belum ada transaksi", color = Navy, fontWeight = FontWeight.SemiBold)
                                Text("Catat tabungan pertamamu untuk memulai.", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(transactions.sortedByDescending { it.date }, key = { it.id }) { tx ->
                        TransactionRow(tx)
                    }
                }
            }
        }

        if (dialog == "deposit" || dialog == "withdraw") {
            val isDeposit = dialog == "deposit"
            AlertDialog(
                onDismissRequest = { dialog = "" },
                title = { Text(if (isDeposit) "Tambah tabungan" else "Penarikan") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = titleText, onValueChange = { titleText = it },
                            label = { Text("Keterangan") }, placeholder = { Text(if (isDeposit) "Contoh: Uang saku" else "Contoh: Keperluan sekolah") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = amountText, onValueChange = { amountText = it.filter(Char::isDigit) },
                            label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val amount = amountText.toLongOrNull()
                        if (amount != null && amount > 0 && (isDeposit || amount <= balance)) {
                            transactions = transactions + Tx(System.currentTimeMillis(), titleText.ifBlank { if (isDeposit) "Tabungan" else "Penarikan" }, amount, isDeposit, System.currentTimeMillis())
                            save()
                            dialog = ""
                        }
                    }) { Text("Simpan") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Batal") } }
            )
        }

        if (dialog == "goal") {
            AlertDialog(
                onDismissRequest = { dialog = "" },
                title = { Text("Atur target tabungan") },
                text = {
                    OutlinedTextField(
                        value = goalText, onValueChange = { goalText = it.filter(Char::isDigit) },
                        label = { Text("Target (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val value = goalText.toLongOrNull()
                        if (value != null && value > 0) { goal = value; save(); dialog = "" }
                    }) { Text("Simpan") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Batal") } }
            )
        }
    }
}

@Composable
private fun ActionCard(title: String, subtitle: String, tint: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Box(Modifier.size(38.dp).background(tint.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun TransactionRow(tx: Tx) {
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(if (tx.deposit) Teal.copy(alpha = .12f) else Color(0xFFFFF0E7), CircleShape), contentAlignment = Alignment.Center) {
                Icon(if (tx.deposit) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, contentDescription = null, tint = if (tx.deposit) Teal else Color(0xFFE28B55))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tx.title, color = Navy, fontWeight = FontWeight.SemiBold)
                Text(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(tx.date)), color = Muted, fontSize = 11.sp)
            }
            Text((if (tx.deposit) "+" else "-") + rupiah(tx.amount), color = if (tx.deposit) Teal else Color(0xFFE28B55), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

private fun rupiah(value: Long): String =
    NumberFormat.getCurrencyInstance(Locale("id", "ID")).format(value).replace(",00", "")

private fun loadTransactions(raw: String): List<Tx> {
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Tx(o.getLong("id"), o.getString("title"), o.getLong("amount"), o.getBoolean("deposit"), o.getLong("date"))
        }
    } catch (_: Exception) { emptyList() }
}
