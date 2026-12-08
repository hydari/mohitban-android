package ir.mohitban.app.ui.land

import android.Manifest
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image as ImageIcon
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mohitban.app.container
import ir.mohitban.app.core.jalali.JalaliDate
import ir.mohitban.app.core.text.Validators
import ir.mohitban.app.core.text.digitsOnly
import ir.mohitban.app.core.text.fa
import ir.mohitban.app.gasht.CoordFormat
import ir.mohitban.app.gasht.GeoPoint
import ir.mohitban.app.gasht.GpsLocation
import ir.mohitban.app.gasht.Whereabouts
import ir.mohitban.app.land.LandViolation
import ir.mohitban.app.land.LandViolationStore
import ir.mohitban.app.land.PointMode
import ir.mohitban.app.ui.common.Share
import ir.mohitban.app.ui.components.AppCard
import ir.mohitban.app.ui.components.CircleIcon
import ir.mohitban.app.ui.components.ConfirmDialog
import ir.mohitban.app.ui.components.MField
import ir.mohitban.app.ui.components.NumericMode
import ir.mohitban.app.ui.components.OutlinePill
import ir.mohitban.app.ui.components.PillButton
import ir.mohitban.app.ui.components.SectionTitle
import ir.mohitban.app.ui.components.SignatureField
import ir.mohitban.app.ui.components.SuccessDialog
import ir.mohitban.app.ui.components.TopBar
import ir.mohitban.app.ui.components.rememberSignatureFieldState
import ir.mohitban.app.ui.components.safeBottomPadding
import ir.mohitban.app.ui.theme.MColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

// ====================================================================== list

/** The land violation reports, newest first. With [chrome] false it sits inside the reports page. */
@Composable
fun LandViolationsScreen(onNew: () -> Unit, onOpen: (Long) -> Unit, chrome: Boolean = true, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val ver by LandViolationStore.version.collectAsState()
    var list by remember { mutableStateOf<List<LandViolation>?>(null) }
    LaunchedEffect(ver) { list = withContext(Dispatchers.IO) { LandViolationStore.all(context) } }
    var askDelete by remember { mutableStateOf<LandViolation?>(null) }

    Column(Modifier.fillMaxSize().background(MColors.Bg)) {
        if (chrome) TopBar("گزارش تخلف اراضی ملی", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            PillButton("ثبت گزارش تخلف جدید", onNew, Modifier.padding(top = 4.dp), icon = Icons.Outlined.Add)
            val items = list
            when {
                items == null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MColors.Green) }
                items.isEmpty() -> Text(
                    "هنوز گزارشی ثبت نشده است. مشخصات متخلف، محل و مختصات تخلف را ثبت کنید تا فرم رسمی برای رئیس اداره ساخته شود.",
                    style = MaterialTheme.typography.bodyMedium, color = MColors.Muted, modifier = Modifier.padding(top = 20.dp),
                )
                else -> {
                    SectionTitle("گزارش‌های ثبت‌شده (${items.size.fa()})")
                    items.forEach { v ->
                        AppCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = { onOpen(v.id) }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircleIcon(Icons.Outlined.Terrain, Color(0xFFFBE9E7), MColors.Error, size = 40.dp)
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Text(v.offenderName.ifBlank { "—" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                                    Text(
                                        JalaliDate.fromJdn(v.jdn).formatLong().fa() + if (v.location.isNotBlank()) " | ${v.location}" else "",
                                        style = MaterialTheme.typography.labelSmall, color = MColors.Muted, maxLines = 1,
                                    )
                                    if (v.areaSqm > 0) Text(
                                        "مساحت ${String.format(Locale.US, "%.0f", v.areaSqm).fa()} متر مربع",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Error,
                                    )
                                }
                                Box(Modifier.size(36.dp).clip(CircleShape).clickable { askDelete = v }, contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.DeleteOutline, "حذف", tint = MColors.Muted, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (chrome) 30.dp else 120.dp))
        }
    }
    askDelete?.let { v ->
        ConfirmDialog(
            title = "حذف گزارش", text = "گزارش تخلف ${v.offenderName} حذف شود؟", confirm = "حذف", danger = true,
            onDismiss = { askDelete = null },
            onConfirm = {
                askDelete = null
                LandViolationStore.delete(context, v.id)?.let { gone -> context.container.files.delete(gone.signaturePath) }
            },
        )
    }
}

// ====================================================================== form

@Composable
fun LandViolationEditScreen(id: Long, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf<LandViolation?>(null) }
    var profile by remember { mutableStateOf<ir.mohitban.app.domain.model.RangerProfile?>(null) }
    var loaded by remember { mutableStateOf(false) }

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var nationalId by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var county by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var localName by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PointMode.SINGLE) }
    val points = remember { mutableStateListOf<GeoPoint>() }
    var description by remember { mutableStateOf("") }
    var colleague by remember { mutableStateOf("") }
    val sig = rememberSignatureFieldState()
    var showErrors by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Long?>(null) }
    var locating by remember { mutableStateOf(-1) }
    var manual by remember { mutableStateOf("") }

    LaunchedEffect(id) {
        val c = context.container
        val (p, r) = withContext(Dispatchers.IO) { c.profileRepository.getProfile() to (if (id != 0L) LandViolationStore.get(context, id) else null) }
        profile = p; old = r
        if (r != null) {
            firstName = r.firstName; lastName = r.lastName; fatherName = r.fatherName; nationalId = r.nationalId; mobile = r.mobile
            county = r.county; district = r.district; village = r.village; localName = r.localName
            mode = r.mode; points.clear(); points.addAll(r.points)
            description = r.description; colleague = r.colleague
            withContext(Dispatchers.IO) { c.files.loadBitmap(r.signaturePath, 900) }?.let { sig.existing = it.asImageBitmap() }
        }
        loaded = true
    }

    // the slot waiting for the location permission: it is captured as soon as the ranger allows it
    var pendingSlot by remember { mutableStateOf(-1) }
    // the slot whose position is wanted while the GPS is off (the ranger is asked to switch it on)
    var locationOff by remember { mutableStateOf(-1) }
    // the GPS state is watched, so the warning shows at once when it is off and disappears when it is on
    var gpsOffNow by remember { mutableStateOf(!GpsLocation.isGpsOn(context)) }
    LaunchedEffect(Unit) { while (true) { gpsOffNow = !GpsLocation.isGpsOn(context); kotlinx.coroutines.delay(2000) } }

    /** Takes the position of slot [slot] from the GPS (waits for a fix) and names the place if still empty. */
    fun capture(slot: Int) {
        if (locating >= 0) return
        if (!GpsLocation.isGpsOn(context)) { locationOff = slot; return }
        locating = slot
        scope.launch {
            var best: ir.mohitban.app.gasht.Fix? = null
            // a good fix (within 30 m) is taken at once; otherwise the best one seen in 20 s
            runCatching {
                withTimeoutOrNull(20_000) {
                    GpsLocation.updates(context).collect { f ->
                        best = f
                        if ((f.accuracy ?: 99f) <= 30f) throw kotlinx.coroutines.CancellationException("good fix")
                    }
                }
            }
            val fix = best
            locating = -1
            if (fix == null) {
                Toast.makeText(context, if (GpsLocation.isGpsOn(context)) "موقعیت دریافت نشد؛ به فضای باز بروید و دوباره بزنید" else "GPS گوشی خاموش است؛ آن را روشن کنید", Toast.LENGTH_LONG).show()
                if (!GpsLocation.isGpsOn(context)) locationOff = slot
                return@launch
            }
            if (slot < points.size) points[slot] = fix.point else points.add(fix.point)
            if (county.isBlank() || village.isBlank()) {
                val w = withContext(Dispatchers.IO) { runCatching { Whereabouts.locate(context, fix.point) }.getOrNull() }
                if (w != null) {
                    if (county.isBlank()) county = w.county.orEmpty().removePrefix("شهرستان").trim()
                    // the nearest settlement names the village only when the point is in it or right next to it
                    if (village.isBlank() && (w.inside || (w.placeDistance ?: Double.MAX_VALUE) < 3000.0)) village = w.place?.name.orEmpty()
                }
            }
        }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val s = pendingSlot
        pendingSlot = -1
        if (granted && s >= 0) capture(s)
        else if (!granted) Toast.makeText(context, "برای ثبت موقعیت، دسترسی به مکان لازم است", Toast.LENGTH_LONG).show()
    }
    fun captureOrAsk(slot: Int) {
        if (!GpsLocation.hasPermission(context)) { pendingSlot = slot; askPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
        else capture(slot)
    }
    if (locationOff >= 0) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { locationOff = -1 },
            title = { Text("موقعیت مکانی خاموش است") },
            text = { Text("برای ثبت نقطه‌ی تخلف، GPS گوشی باید روشن باشد. GPS را روشن کنید و سپس دوباره دکمه‌ی موقعیت را بزنید.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    locationOff = -1
                    runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("روشن کردن GPS") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { locationOff = -1 }) { Text("انصراف") } },
        )
    }

    val need = mode.count
    val errFirst = firstName.isBlank()
    val errLast = lastName.isBlank()
    val errFather = fatherName.isBlank()
    val errNid = Validators.nationalId(nationalId)
    val errMobile = Validators.mobile(mobile)
    val errCounty = county.isBlank()
    val errPoints = points.size < need
    val errDesc = description.isBlank()
    val errColleague = colleague.isBlank()
    val errSig = sig.isEmpty

    fun save() {
        showErrors = true
        val p = profile
        if (p == null) { Toast.makeText(context, "ابتدا اطلاعات فردی را در تنظیمات ثبت کنید", Toast.LENGTH_LONG).show(); return }
        if (errFirst || errLast || errFather || errNid != null || errMobile != null || errCounty || errPoints || errDesc || errColleague || errSig) {
            Toast.makeText(context, "موارد قرمز را کامل کنید", Toast.LENGTH_SHORT).show(); return
        }
        saving = true
        scope.launch {
            val c = context.container
            val newId = withContext(Dispatchers.IO) {
                runCatching {
                    val path = sig.bitmap?.let { b -> c.files.savePng(b, "land_sig").also { old?.signaturePath?.let { o -> c.files.delete(o) } } } ?: old?.signaturePath
                    LandViolationStore.save(
                        context,
                        LandViolation(
                            id = old?.id ?: 0L, jdn = old?.jdn ?: JalaliDate.today().jdn,
                            firstName = firstName.trim(), lastName = lastName.trim(), fatherName = fatherName.trim(),
                            nationalId = nationalId.digitsOnly(), mobile = mobile.digitsOnly(),
                            county = county.trim(), district = district.trim(), village = village.trim(), localName = localName.trim(),
                            mode = mode, points = points.take(need),
                            description = description.trim(), colleague = colleague.trim(),
                            rangerName = p.fullName, rangerGrade = p.grade, rangerRank = p.rank, rangerNationalId = p.nationalId,
                            station = p.station, province = p.province, signaturePath = path,
                            createdAt = old?.createdAt ?: System.currentTimeMillis(), editedAt = if (old != null) System.currentTimeMillis() else null,
                        ),
                    )
                }.getOrNull()
            }
            saving = false
            if (newId != null) saved = newId else Toast.makeText(context, "ذخیره‌ی گزارش انجام نشد", Toast.LENGTH_LONG).show()
        }
    }

    Box(Modifier.fillMaxSize().background(MColors.Bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(if (old == null) "گزارش تخلف اراضی ملی" else "ویرایش گزارش تخلف", onBack = onBack)
            if (!loaded) {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MColors.Green) }
                return@Column
            }
            Column(Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                SectionTitle("مشخصات متخلف")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MField(firstName, { firstName = it }, Modifier.weight(1f), label = "نام", error = if (showErrors && errFirst) "نام را وارد کنید" else null)
                    MField(lastName, { lastName = it }, Modifier.weight(1f), label = "نام خانوادگی", error = if (showErrors && errLast) "نام خانوادگی را وارد کنید" else null)
                }
                MField(fatherName, { fatherName = it }, Modifier.padding(top = 8.dp), label = "نام پدر", error = if (showErrors && errFather) "نام پدر را وارد کنید" else null)
                MField(
                    nationalId, { nationalId = it.digitsOnly().take(10) }, Modifier.padding(top = 8.dp), label = "کد ملی", numeric = NumericMode.Digits, maxLength = 10,
                    // the check digit is verified as soon as ten digits are typed
                    error = if ((showErrors || nationalId.length == 10) && errNid != null) errNid else null,
                    success = if (nationalId.length == 10 && errNid == null) "کد ملی معتبر است" else null,
                )
                MField(
                    mobile, { mobile = it.digitsOnly().take(11) }, Modifier.padding(top = 8.dp), label = "شماره‌ی همراه", numeric = NumericMode.Digits, maxLength = 11,
                    error = if ((showErrors || mobile.length == 11) && errMobile != null) errMobile else null,
                )

                SectionTitle("محل تخلف")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MField(county, { county = it }, Modifier.weight(1f), label = "شهرستان", error = if (showErrors && errCounty) "شهرستان را وارد کنید" else null)
                    MField(district, { district = it }, Modifier.weight(1f), label = "بخش")
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MField(village, { village = it }, Modifier.weight(1f), label = "روستا")
                    MField(localName, { localName = it }, Modifier.weight(1f), label = "نام محلی")
                }

                SectionTitle("موقعیت مکانی")
                if (gpsOffNow) Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFDECEA))
                        .clickable { runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("موقعیت مکانی (GPS) خاموش است. برای ثبت نقطه، آن را روشن کنید.", style = MaterialTheme.typography.labelMedium, color = MColors.Error, modifier = Modifier.weight(1f))
                    Text("روشن کردن", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MColors.Error, modifier = Modifier.padding(start = 8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PointMode.entries.forEach { m ->
                        val on = mode == m
                        Box(
                            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (on) MColors.Green.copy(alpha = 0.12f) else Color.White)
                                .border(if (on) 1.5.dp else 1.dp, if (on) MColors.Green else MColors.Line, RoundedCornerShape(12.dp))
                                .clickable { mode = m; while (points.size > m.count) points.removeAt(points.size - 1) },
                            contentAlignment = Alignment.Center,
                        ) { Text(m.title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = if (on) MColors.Green else MColors.Ink) }
                    }
                }
                if (mode == PointMode.AREA) Text(
                    "در چهار گوشه‌ی محدوده بایستید و هر نقطه را به ترتیب (دور تا دور) ثبت کنید تا مساحت و محیط محاسبه شود.",
                    style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 6.dp),
                )
                for (i in 0 until need) {
                    val p = points.getOrNull(i)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)
                            .border(1.dp, MColors.Line, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(if (need == 1) "نقطه‌ی تخلف" else "نقطه‌ی ${(i + 1).fa()}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                            Text(
                                if (p != null) CoordFormat.decimal(p) else if (locating == i) "در حال دریافت موقعیت…" else "ثبت نشده",
                                style = MaterialTheme.typography.labelSmall, color = if (p != null) MColors.Green else MColors.Muted,
                            )
                        }
                        if (locating == i) CircularProgressIndicator(color = MColors.Green, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        else {
                            Box(
                                Modifier.size(38.dp).clip(CircleShape).background(MColors.Green.copy(alpha = if (i <= points.size) 0.12f else 0.04f))
                                    .clickable(enabled = i <= points.size) { captureOrAsk(i) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.MyLocation, "ثبت موقعیت فعلی", tint = if (i <= points.size) MColors.Green else MColors.Hint) }
                            if (p != null) Box(Modifier.size(38.dp).clip(CircleShape).clickable { points.removeAt(i) }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Close, "حذف", tint = MColors.Error, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                // a position can also be typed (or pasted from another GPS)
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MField(manual, { manual = it }, Modifier.weight(1f), placeholder = "ورود دستی مختصات: 38.1234, 46.5678", keyboardType = androidx.compose.ui.text.input.KeyboardType.Text)
                    Box(
                        Modifier.padding(start = 8.dp).size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (manual.isBlank()) MColors.Line else MColors.Green)
                            .clickable(enabled = manual.isNotBlank()) {
                                val g = CoordFormat.parse(manual)
                                if (g == null || points.size >= need) {
                                    Toast.makeText(context, if (g == null) "مختصات خوانده نشد" else "همه‌ی نقطه‌ها ثبت شده است", Toast.LENGTH_SHORT).show()
                                } else { points.add(g); manual = "" }
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Add, "افزودن", tint = Color.White) }
                }
                if (showErrors && errPoints) Text("موقعیت را ثبت کنید (${points.size.fa()} از ${need.fa()})", style = MaterialTheme.typography.labelSmall, color = MColors.Error, modifier = Modifier.padding(top = 4.dp))
                if (mode == PointMode.AREA && points.size >= 3) {
                    val area = ir.mohitban.app.gasht.Geo.area(points.toList())
                    val per = ir.mohitban.app.gasht.Geo.pathLength(points.toList() + points.first())
                    AppCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("مساحت محدوده", style = MaterialTheme.typography.labelMedium, color = MColors.Muted)
                            Text(
                                "${String.format(Locale.US, "%.0f", area).fa()} متر مربع  (${String.format(Locale.US, "%.3f", area / 10_000).fa()} هکتار)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black), color = MColors.Error,
                            )
                            Text("محیط: ${String.format(Locale.US, "%.0f", per).fa()} متر", style = MaterialTheme.typography.labelMedium, color = MColors.Muted)
                        }
                    }
                }

                SectionTitle("شرح تخلف")
                OutlinedTextField(
                    value = description, onValueChange = { description = it.take(3000) },
                    modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 12, isError = showErrors && errDesc,
                    placeholder = { Text("نوع تخلف (تصرف، تخریب، ساخت‌وساز، تغییر کاربری…)، وضعیت محل و اقدام انجام‌شده", color = MColors.Hint, style = MaterialTheme.typography.bodySmall) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MColors.Green, unfocusedBorderColor = MColors.Line, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
                )
                if (showErrors && errDesc) Text("شرح تخلف را بنویسید", style = MaterialTheme.typography.labelSmall, color = MColors.Error, modifier = Modifier.padding(top = 4.dp))

                SectionTitle("همکار محیط زیست")
                MField(colleague, { colleague = it }, label = "نام و نام خانوادگی همکار", error = if (showErrors && errColleague) "نام همکار را وارد کنید" else null)

                SectionTitle("امضای تنظیم‌کننده")
                SignatureField(sig, "امضای محیط‌بان", required = true, error = if (showErrors && errSig) "امضا لازم است" else null)

                PillButton("ذخیره و نمایش فرم", { save() }, Modifier.padding(top = 18.dp), icon = Icons.Outlined.Check, enabled = !saving, loading = saving)
                Spacer(Modifier.height(16.dp))
                Spacer(Modifier.safeBottomPadding())
            }
        }
    }
    saved?.let { sid -> SuccessDialog("گزارش تخلف ذخیره شد", onFinished = { saved = null; onSaved(sid) }) }
}

// ====================================================================== view / send

@Composable
fun LandViolationViewScreen(id: Long, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ver by LandViolationStore.version.collectAsState()
    var pdf by remember { mutableStateOf<File?>(null) }
    var pages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<LandViolation?>(null) }
    LaunchedEffect(id, ver) {
        val c = context.container
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val r = LandViolationStore.get(context, id) ?: error("not found")
                val f = c.landViolation.createPdf(r)
                Triple(r, f, c.quarterReport.renderPages(f, 1240))
            }
        }
        result.onSuccess { (r, f, p) -> report = r; pdf = f; pages = p }.onFailure { failed = true }
    }

    fun shareImage() {
        val ps = pages
        if (ps.isEmpty()) return
        scope.launch {
            val f = withContext(Dispatchers.IO) {
                runCatching {
                    val shown = ps.take(3)
                    val w = shown.maxOf { it.width }
                    val out = Bitmap.createBitmap(w, shown.sumOf { it.height }, Bitmap.Config.ARGB_8888)
                    val cv = android.graphics.Canvas(out)
                    cv.drawColor(android.graphics.Color.WHITE)
                    var y = 0f
                    shown.forEach { cv.drawBitmap(it, 0f, y, null); y += it.height }
                    val name = "land-violation-${report?.let { JalaliDate.fromJdn(it.jdn).format().replace('/', '-') } ?: "form"}.png"
                    File(context.container.files.cacheDir, name).also { file -> FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }; out.recycle() }
                }.getOrNull()
            }
            if (f != null) Share.file(context, f, "image/png") else Toast.makeText(context, "ساخت تصویر ناموفق بود", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().background(MColors.Bg)) {
        TopBar("فرم گزارش تخلف اراضی", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            when {
                failed -> Text("این گزارش پیدا نشد یا فرم ساخته نشد.", style = MaterialTheme.typography.bodyMedium, color = MColors.Error, modifier = Modifier.padding(24.dp))
                pages.isEmpty() -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MColors.Green) }
                else -> pages.forEach { b ->
                    Image(
                        b.asImageBitmap(), "صفحه‌ی فرم", contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, MColors.Line, RoundedCornerShape(6.dp)),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (pdf != null) {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 12.dp, vertical = 10.dp).safeBottomPadding(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("ارسال PDF", { pdf?.let { Share.file(context, it, "application/pdf") } }, Modifier.weight(1f), icon = Icons.Outlined.PictureAsPdf)
                    PillButton("ارسال تصویر", { shareImage() }, Modifier.weight(1f), icon = Icons.Outlined.ImageIcon)
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinePill("چاپ", { pdf?.let { Share.print(context, it, "گزارش تخلف اراضی ملی") } }, Modifier.weight(1f), icon = Icons.Outlined.Print)
                    OutlinePill("ویرایش", { onEdit(id) }, Modifier.weight(1f), icon = Icons.Outlined.Edit)
                }
            }
        }
    }
}
