package com.lokesh.insuretrack

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.schedule(this)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val ctx = LocalContext.current
    var policies by remember { mutableStateOf(Store.load(ctx)) }
    var formFor by remember { mutableStateOf<Policy?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Policy?>(null) }
    var filter by remember { mutableStateOf("All") }
    var menu by remember { mutableStateOf(false) }
    fun update(list: List<Policy>) { policies = list; Store.save(ctx, list) }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(Store.toJson(policies).toByteArray()) }
        }.onSuccess { toast(ctx, "Backup saved") }.onFailure { toast(ctx, "Backup failed") }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            Store.fromJson(ctx.contentResolver.openInputStream(uri)!!.bufferedReader().readText())
        }.onSuccess { imported ->
            update((imported + policies).distinctBy { it.id }); toast(ctx, "Restored ${imported.size} policies")
        }.onFailure { toast(ctx, "Not a valid backup file") }
    }

    val owners = policies.map { it.owner.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    val shown = policies.filter { filter == "All" || it.owner.trim() == filter }.sortedBy { it.expiry }
    val expired = policies.count { it.daysLeft() < 0 }
    val dueSoon = policies.count { it.daysLeft() in 0..30 }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("InsureTrack") }, actions = {
                TextButton(onClick = { menu = true }) { Text("⋮", fontSize = 22.sp) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Backup to file") }, onClick = {
                        menu = false; exporter.launch("insuretrack-backup-${LocalDate.now()}.json")
                    })
                    DropdownMenuItem(text = { Text("Restore from file") }, onClick = {
                        menu = false; importer.launch(arrayOf("application/json", "text/plain", "*/*"))
                    })
                    DropdownMenuItem(text = { Text("Send test reminder") }, onClick = {
                        menu = false; Notifier.check(ctx, test = true)
                    })
                }
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { formFor = null; showForm = true }) { Text("+  Add policy") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                "Expired: $expired   ·   Due in 30 days: $dueSoon   ·   Total: ${policies.size}",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium
            )
            if (owners.size > 1) Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (listOf("All") + owners).forEach { o ->
                    FilterChip(selected = filter == o, onClick = { filter = o }, label = { Text(o) })
                }
            }
            if (shown.isEmpty()) Text(
                "No policies yet. Tap “+ Add policy” to add your first vehicle.",
                Modifier.padding(24.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { p ->
                    PolicyCard(p,
                        onEdit = { formFor = p; showForm = true },
                        onRenew = { formFor = p.copy(expiry = p.expiry.plusYears(1)); showForm = true },
                        onDelete = { toDelete = p })
                }
            }
        }
    }

    if (showForm) PolicyForm(formFor, owners, onDismiss = { showForm = false }) { saved ->
        update(if (policies.any { it.id == saved.id }) policies.map { if (it.id == saved.id) saved else it }
               else policies + saved)
        showForm = false
    }
    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete ${p.regNo.uppercase()}?") },
            text = { Text("This removes the policy record from the app.") },
            confirmButton = { TextButton(onClick = { update(policies - p); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PolicyCard(p: Policy, onEdit: () -> Unit, onRenew: () -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    val d = p.daysLeft()
    val (color, status) = when {
        d < 0 -> Color(0xFFC62828) to "Expired ${-d} day(s) ago"
        d == 0L -> Color(0xFFC62828) to "Expires TODAY"
        d <= 30 -> Color(0xFFEF6C00) to "Expires in $d day(s)"
        else -> Color(0xFF2E7D32) to "$d days left"
    }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(color))
            Column(Modifier.padding(12.dp).weight(1f)) {
                Text("${typeIcon(p.type)}  ${p.regNo.uppercase()}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(listOf(p.owner, p.insurer).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium)
                if (p.policyNo.isNotBlank()) Text("Policy no: ${p.policyNo}", style = MaterialTheme.typography.bodySmall)
                Text("Expiry: ${p.expiry.format(FMT)}" + if (p.premium.isNotBlank()) "   ·   ₹${p.premium}" else "",
                    style = MaterialTheme.typography.bodySmall)
                if (p.notes.isNotBlank()) Text(p.notes, style = MaterialTheme.typography.bodySmall)
                Text(status, color = color, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick = onRenew) { Text("Renewed") }
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = { addToCalendar(ctx, p) }) { Text("Calendar") }
                    TextButton(onClick = onDelete) { Text("Delete") }
                }
            }
        }
    }
}

fun addToCalendar(ctx: Context, p: Policy) {
    val start = p.expiry.minusDays(7).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val i = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 30 * 60 * 1000)
        .putExtra(CalendarContract.Events.TITLE, "Renew insurance: ${p.regNo.uppercase()} (${p.owner})")
        .putExtra(CalendarContract.Events.DESCRIPTION,
            "${p.insurer} policy ${p.policyNo} expires on ${p.expiry.format(FMT)}")
    runCatching { ctx.startActivity(i) }.onFailure { toast(ctx, "No calendar app found") }
}

@Composable
fun Field(label: String, value: String, number: Boolean = false, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolicyForm(initial: Policy?, owners: List<String>, onDismiss: () -> Unit, onSave: (Policy) -> Unit) {
    val ctx = LocalContext.current
    val base = initial ?: Policy()
    var type by remember { mutableStateOf(base.type) }
    var regNo by remember { mutableStateOf(base.regNo) }
    var owner by remember { mutableStateOf(base.owner) }
    var insurer by remember { mutableStateOf(base.insurer) }
    var policyNo by remember { mutableStateOf(base.policyNo) }
    var expiry by remember { mutableStateOf(base.expiry) }
    var premium by remember { mutableStateOf(base.premium) }
    var notes by remember { mutableStateOf(base.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add policy" else "Policy details") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TYPES.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) }) }
                }
                Field("Vehicle reg. no. *", regNo) { regNo = it }
                Field("Owner (e.g. Self, Father, Wife) *", owner) { owner = it }
                if (owners.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    owners.forEach { o -> AssistChip(onClick = { owner = o }, label = { Text(o) }) }
                }
                Field("Insurance company", insurer) { insurer = it }
                Field("Policy number", policyNo) { policyNo = it }
                OutlinedButton(onClick = {
                    DatePickerDialog(ctx, { _, y, m, day -> expiry = LocalDate.of(y, m + 1, day) },
                        expiry.year, expiry.monthValue - 1, expiry.dayOfMonth).show()
                }, Modifier.fillMaxWidth()) { Text("Expiry date: ${expiry.format(FMT)}") }
                Field("Premium (₹)", premium, number = true) { premium = it }
                Field("Notes (agent name, phone…)", notes) { notes = it }
            }
        },
        confirmButton = {
            TextButton(enabled = regNo.isNotBlank() && owner.isNotBlank(), onClick = {
                onSave(base.copy(type = type, regNo = regNo.trim(), owner = owner.trim(), insurer = insurer.trim(),
                    policyNo = policyNo.trim(), expiry = expiry, premium = premium.trim(), notes = notes.trim()))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
