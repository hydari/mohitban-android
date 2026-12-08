package ir.mohitban.app.ui.dashboard

import android.Manifest
import ir.mohitban.app.ui.theme.Corners
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ir.mohitban.app.R
import ir.mohitban.app.core.jalali.Jalali
import ir.mohitban.app.core.jalali.JalaliDate
import ir.mohitban.app.core.text.amountText
import ir.mohitban.app.core.text.fa
import ir.mohitban.app.core.text.rial
import ir.mohitban.app.domain.model.FuelEntry
import ir.mohitban.app.domain.model.FuelType
import ir.mohitban.app.domain.model.RangerProfile
import ir.mohitban.app.domain.model.Vehicle
import ir.mohitban.app.domain.model.VehicleType
import ir.mohitban.app.domain.repository.FuelRepository
import ir.mohitban.app.domain.repository.ProfileRepository
import ir.mohitban.app.domain.repository.SettingsRepository
import ir.mohitban.app.reminder.ReportReminder
import ir.mohitban.app.ui.alerts.Alerts
import ir.mohitban.app.ui.common.appViewModel
import ir.mohitban.app.ui.components.BottomBar
import ir.mohitban.app.ui.components.CircleIcon
import ir.mohitban.app.ui.components.GlassBackdrop
import ir.mohitban.app.ui.components.GlassCard
import androidx.compose.foundation.layout.width
import ir.mohitban.app.ui.components.GlassRing
import ir.mohitban.app.ui.components.LocalGlassBackdrop
import ir.mohitban.app.ui.components.MainTab
import ir.mohitban.app.ui.components.PlateView
import ir.mohitban.app.ui.components.ShimmerLogo
import ir.mohitban.app.ui.components.SkeuoBell
import ir.mohitban.app.ui.components.rememberStoredImage
import ir.mohitban.app.ui.theme.MColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import ir.mohitban.app.ui.components.Developer
import ir.mohitban.app.ui.components.DeveloperDialog
import ir.mohitban.app.ui.components.glossSweep
import ir.mohitban.app.domain.model.ShiftStatus
import ir.mohitban.app.ui.shift.ShiftColors
import ir.mohitban.app.ui.shift.ShiftText
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import ir.mohitban.app.ui.components.safeBottomPadding
import ir.mohitban.app.ui.alerts.AlertSeen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Explore
import ir.mohitban.app.ui.components.PulseDot
import ir.mohitban.app.ui.components.SkyHeader
import ir.mohitban.app.ui.components.rememberCountUp
import ir.mohitban.app.ui.components.staggerIn
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn

data class DashboardState(
    val profile: RangerProfile? = null,
    val vehicle: Vehicle? = null,
    val vehicleCount: Int = 0,
    val seasonEntries: List<FuelEntry> = emptyList(),
    val due: ReportReminder.Due? = null,
    val lastBackupAt: Long? = null,
    val reportedKey: Int? = null,
    val shift: ir.mohitban.app.domain.model.ShiftPattern? = null,
)

class DashboardViewModel(profiles: ProfileRepository, fuel: FuelRepository, settings: SettingsRepository) : ViewModel() {
    val today = JalaliDate.today()
    val season = today.season
    val year = today.year
    val state: StateFlow<DashboardState> = combine(
        combine(profiles.profile, profiles.vehicles, settings.defaultVehicleId) { p, vs, d -> Triple(p, vs, d) },
        fuel.observeSeason(today.year, today.season),
        settings.reminder,
        settings.lastBackupAt,
        settings.shift,
    ) { pvd, e, reminder, backup, shift ->
        val (p, vs, defaultId) = pvd
        DashboardState(
            profile = p,
            vehicle = vs.firstOrNull { it.id == defaultId } ?: vs.firstOrNull(),
            vehicleCount = vs.size,
            seasonEntries = e,
            due = ReportReminder.due(today, reminder.reportedSeasonKey),
            lastBackupAt = backup,
            reportedKey = reminder.reportedSeasonKey,
            shift = shift,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())
}

@Composable
fun DashboardScreen(
    onFuel: () -> Unit,
    onRecords: () -> Unit,
    onReport: () -> Unit,
    onVehicle: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onAlerts: () -> Unit,
    onShift: () -> Unit,
    onGasht: () -> Unit,
    onTab: (MainTab) -> Unit,
    onDaily: () -> Unit = {},
    onLand: () -> Unit = {},
    onIdentify: () -> Unit = {},
) {
    val vm = appViewModel { c, _ -> DashboardViewModel(c.profileRepository, c.fuelRepository, c.settingsRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    var alertsY by remember { mutableFloatStateOf(0f) }

    // Android 13+: ask once for permission to show the quarterly-report reminder on the lock screen
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scopeLaunchCheck(context)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ReportReminder.check(context.applicationContext)
        }
    }

    val profile = state.profile
    val photo by rememberStoredImage(profile?.photoPath, 300)
    val alerts = Alerts.build(vm.today, profile?.fullName.orEmpty(), state.reportedKey, state.lastBackupAt, state.shift)
    val urgentCount = alerts.count { it.urgent }
    val seenKey by AlertSeen.flow(context).collectAsStateWithLifecycle()
    // yellow + swinging until the alerts page has been opened for these alerts
    val unseen = urgentCount > 0 && seenKey != Alerts.key(alerts)
    val shiftStatus = state.shift?.status(vm.today.jdn)

    Box(Modifier.fillMaxSize().background(MColors.Bg)) {
        CompositionLocalProvider(LocalGlassBackdrop provides null) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val headerH = statusTop + 206.dp
            val headerPx = with(density) { headerH.toPx() }
            // the sheet has covered the sky: the status bar sits on the light page
            val covered by remember { androidx.compose.runtime.derivedStateOf { scroll.value > headerPx - with(density) { (statusTop + 8.dp).toPx() } } }
            val province = profile?.province.orEmpty().trim().removePrefix("استان").trim()
            // sun times fall back to the county chosen at registration when the phone has no position
            var home by remember { mutableStateOf<Pair<Double, Double>?>(null) }
            LaunchedEffect(profile?.city, profile?.province) {
                val p = profile ?: return@LaunchedEffect
                home = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    ir.mohitban.app.gasht.Whereabouts.countyCenter(context, p.city, p.province)?.let { it.lat to it.lon }
                }
            }
            // ---------- the living sky stays in place; the page slides over it ----------
            SkyHeader(Modifier.fillMaxWidth().height(headerH), parallax = { -scroll.value / 2 }, fallback = home, darkIcons = covered) {
                Column(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(top = 14.dp)
                        .graphicsLayer {
                            // the organisation block drifts up, shrinks a little and fades as the page rises
                            val k = (scroll.value / (headerPx * 0.55f)).coerceIn(0f, 1f)
                            alpha = 1f - k
                            translationY = -scroll.value * 0.35f
                            val sc = 1f - 0.08f * k
                            scaleX = sc; scaleY = sc
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ShimmerLogo(size = 66.dp, modifier = Modifier.padding(bottom = 4.dp).staggerIn(0, "dash"))
                    OrgPlate("سازمان حفاظت محیط زیست", 10.5.sp, Modifier.staggerIn(1, "dash"))
                    if (province.isNotEmpty()) OrgPlate("اداره کل حفاظت محیط زیست استان $province", 9.5.sp, Modifier.staggerIn(2, "dash"))
                }
            }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val screenH = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Spacer(Modifier.height(headerH - 28.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = screenH - statusTop)
                    .shadow(18.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), ambientColor = Color(0xFF0B2414), spotColor = Color(0xFF0B2414))
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(MColors.Bg)
                    .padding(horizontal = 18.dp),
            ) {
                Spacer(Modifier.height(6.dp))

                // ---------- birthday ----------
                val birth = profile?.birthJdn
                if (birth != null && ir.mohitban.app.reminder.BirthdayReminder.isBirthday(birth, vm.today)) {
                    BirthdayCard(profile.fullName, Modifier.padding(top = 12.dp).staggerIn(3, "dash"))
                }

                // ---------- the ranger's official card ----------
                OfficerCard(
                    profile = profile, photo = photo, today = vm.today.jdn,
                    onDuty = shiftStatus?.let { it is ShiftStatus.OnDuty },
                    // the bell is always there; it rings (gold, swinging, with a count) while there is a new alert
                    bell = { MinimalBell(ringing = unseen, count = if (unseen) urgentCount else 0, onClick = onAlerts, light = true) },
                    onClick = onProfile,
                    modifier = Modifier.padding(top = 12.dp).staggerIn(3, "dash"),
                )

                // ---------- today's shift ----------
                val onDuty = shiftStatus is ShiftStatus.OnDuty
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(4, "dash"), dark = true, onClick = onShift) {
                    CircleIcon(
                        when {
                            shiftStatus == null -> Icons.Outlined.EventRepeat
                            onDuty -> Icons.Outlined.Shield
                            else -> Icons.Outlined.Bedtime
                        },
                        if (shiftStatus == null || onDuty) ShiftColors.On else ShiftColors.Off, Color.White,
                        size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            if (shiftStatus == null) "شیفت کاری" else ShiftText.title(shiftStatus),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (onDuty) ShiftColors.On else MColors.Ink,
                        )
                        Text(
                            if (shiftStatus == null) "الگوی شیفت خود را ثبت کنید" else ShiftText.detail(shiftStatus),
                            style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (shiftStatus != null) {
                        // status pill: green and lit when on duty, grey and "off" when resting
                        Box(
                            Modifier
                                .padding(end = 14.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (onDuty) ShiftColors.On else Color(0xFFE1E7E2))
                                .border(1.dp, if (onDuty) Color(0x99FFFFFF) else Color(0xFFD3DAD5), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                if (onDuty) "شیفت" else "استراحت",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (onDuty) Color.White else MColors.Muted,
                            )
                        }
                    }
                }

                // ---------- گشت‌یار ----------
                val rec by ir.mohitban.app.gasht.GashtSession.record.collectAsStateWithLifecycle()
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(5, "dash"), dark = true, onClick = onGasht) {
                    CircleIcon(
                        Icons.Outlined.Explore, Color(0xFF2F7FC1), Color.White,
                        size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("گشت‌یار", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                        Text(
                            if (rec.active) "در حال ضبط مسیر گشت…" else "موقعیت من، ضبط مسیر، راهنمای بازگشت و ابزارها",
                            style = MaterialTheme.typography.labelSmall, color = if (rec.active) MColors.Error else MColors.Muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (rec.active) PulseDot(Color(0xFFE5483B), Modifier.padding(end = 2.dp), size = 10.dp, active = !rec.paused)
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MColors.Muted,
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp).size(20.dp),
                    )
                }

                // ---------- daily patrol report ----------
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(5, "dash"), dark = true, onClick = onDaily) {
                    CircleIcon(
                        Icons.AutoMirrored.Outlined.Assignment, Color(0xFF6A5ACD), Color.White,
                        size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("گزارش روزانه گشت", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                        Text(
                            "فرم رسمی پایش روزانه: گونه‌ها، تخلفات، امضا و ارسال",
                            style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MColors.Muted,
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp).size(20.dp),
                    )
                }

                // ---------- land violation report (right under the daily patrol report) ----------
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(6, "dash"), dark = true, onClick = onLand) {
                    CircleIcon(
                        Icons.Outlined.Terrain, Color(0xFFC62828), Color.White,
                        size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("تخلف اراضی ملی", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                        Text(
                            "ثبت متخلف، موقعیت و نقشه‌ی تخلف برای رئیس اداره",
                            style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MColors.Muted,
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp).size(20.dp),
                    )
                }

                // ---------- offline bird recognition ----------
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(5, "dash"), dark = true, onClick = onIdentify) {
                    CircleIcon(
                        Icons.Outlined.ImageSearch, Color(0xFF1F9A8A), Color.White,
                        size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("شناسایی با هوش مصنوعی", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                        Text("پرنده، گیاه، درخت، حشره و جانوران؛ بدون اینترنت", style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MColors.Muted,
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp).size(20.dp),
                    )
                }

                // ---------- main action ----------
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(6, "dash"), radius = Corners.R, onClick = onFuel) {
                    CircleIcon(Icons.Outlined.LocalGasStation, Color(0xFF239B56), Color.White, size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("ثبت سند سوخت", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.GreenDark)
                        Text("ثبت سند سوخت بنزین و گاز CNG", style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    CircleIcon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, MColors.Green.copy(alpha = 0.14f), MColors.Green,
                        size = 30.dp, iconSize = 17.dp, modifier = Modifier.padding(end = 14.dp),
                    )
                }

                // ---------- default vehicle ----------
                state.vehicle?.let { v ->
                    GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(7, "dash"), dark = true, onClick = onVehicle) {
                        CircleIcon(
                            if (v.type == VehicleType.MOTORCYCLE) Icons.Outlined.TwoWheeler else Icons.Outlined.DirectionsCar,
                            Color(0xFF2F7FC1), Color.White, size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(v.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "آخرین کیلومتر: ${v.odometer.rial()}",
                                style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                        Box(Modifier.padding(start = 6.dp, end = 14.dp)) {
                            PlateView(v.plate, height = if (v.type == VehicleType.CAR) 32.dp else 28.dp)
                        }
                    }
                }

                // ---------- quick tiles ----------
                val countShown = rememberCountUp(state.seasonEntries.size.toLong(), "dash.count")
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).staggerIn(8, "dash"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile(Icons.AutoMirrored.Outlined.FormatListBulleted, "سوابق سوخت", "${countShown.toInt().fa()} ثبت در ${vm.season.title}", Modifier.weight(1f), onRecords, Color(0xFF2F7FC1))
                    QuickTile(Icons.Outlined.Assessment, "گزارش فصلی", "${vm.season.title} ${vm.year.fa()}", Modifier.weight(1f), onReport, Color(0xFFE08A1E))
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).staggerIn(9, "dash"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile(Icons.Outlined.DirectionsCar, "وسایل نقلیه", "${state.vehicleCount.fa()} وسیله | پلاک‌ها", Modifier.weight(1f), onVehicle, Color(0xFF1F9A8A))
                    QuickTile(Icons.Outlined.Settings, "تنظیمات", "نرخ‌ها و پشتیبان", Modifier.weight(1f), onSettings, Color(0xFF5F6F7A))
                }
                // ---------- alerts entry (details in their own page) ----------
                GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(10, "dash"), dark = true, onClick = onAlerts) {
                    CircleIcon(
                        Icons.Outlined.NotificationsActive, Color(0xFFD99A1E), Color.White, size = DashIcon, iconSize = 23.dp,
                        modifier = Modifier.padding(start = 14.dp),
                    )
                    Text(
                        "اعلان‌ها و یادآوری‌ها", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    if (alerts.isNotEmpty()) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape)
                                .background(if (urgentCount > 0) Color(0xFFE5483B) else MColors.Muted),
                            contentAlignment = Alignment.Center,
                        ) { Text(alerts.size.fa(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White) }
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MColors.Muted,
                        modifier = Modifier.padding(start = 8.dp, end = 14.dp).size(20.dp),
                    )
                }

                // ---------- season summary ----------
                val entries = state.seasonEntries
                if (entries.isNotEmpty()) {
                    val totalShown = rememberCountUp(entries.sumOf { it.total }, "dash.total")
                    GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp).height(DashH).staggerIn(11, "dash"), dark = true, onClick = onReport) {
                        CircleIcon(Icons.Outlined.Assessment, Color(0xFF239B56), Color.White, size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 14.dp))
                        Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
                            Text("جمع ${vm.season.title} ${vm.year.fa()}", style = MaterialTheme.typography.labelSmall, color = MColors.Muted)
                            Text("${totalShown.rial()} ریال", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.GreenDark)
                            val g = entries.filter { it.fuelType == FuelType.GASOLINE }.sumOf { it.amount }
                            val c = entries.filter { it.fuelType == FuelType.CNG }.sumOf { it.amount }
                            Text(
                                "بنزین ${g.amountText()} لیتر  |  گاز ${c.amountText()} کیلوگرم",
                                style = MaterialTheme.typography.labelSmall, color = MColors.Muted,
                            )
                        }
                    }
                }

                // ---------- credit ----------
                var showDev by remember { mutableStateOf(false) }
                Column(
                    Modifier.fillMaxWidth().padding(top = 24.dp).clip(RoundedCornerShape(Corners.R)).clickable { showDev = true }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "طراح و برنامه‌نویس: ${Developer.NAME}",
                        style = MaterialTheme.typography.bodySmall, color = MColors.Ink, textAlign = TextAlign.Center,
                    )
                    Text(
                        "محیط‌یار نسخه ${ir.mohitban.app.BuildConfigCompat.versionName(context).fa()}",
                        style = MaterialTheme.typography.labelSmall, color = MColors.Muted, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (showDev) DeveloperDialog(onDismiss = { showDev = false })
                Spacer(Modifier.height(124.dp))
            }
            }
            }
            BottomBar(MainTab.HOME, onTab, Modifier.align(Alignment.BottomCenter))
            // the dashboard is the root screen: back twice within 2 s to leave the app
            var lastBack by remember { mutableStateOf(0L) }
            var exitHint by remember { mutableStateOf(false) }
            androidx.activity.compose.BackHandler {
                val now = android.os.SystemClock.elapsedRealtime()
                if (exitHint && now - lastBack < 2000) context.findActivity()?.finish()
                else { lastBack = now; exitHint = true }
            }
            LaunchedEffect(lastBack) {
                if (exitHint) { kotlinx.coroutines.delay(2000); exitHint = false }
            }
            if (exitHint) {
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .safeBottomPadding()
                        .padding(bottom = 104.dp, start = 24.dp, end = 24.dp)
                        .shadow(10.dp, RoundedCornerShape(Corners.R))
                        .clip(RoundedCornerShape(Corners.R))
                        .background(Color(0xF21A2620))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(Corners.R))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.NotificationsNone, null, tint = Color(0xFFFFC857), modifier = Modifier.size(20.dp))
                    Text(
                        "  برای خروج از برنامه، دوبار دکمه بازگشت را بزنید",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = Color.White,
                    )
                }
            }
        }
    }
}

private fun initials(name: String?): String {
    if (name.isNullOrBlank()) return ""
    return name.trim().split(" ", "‌").filter { it.isNotBlank() }.take(2).joinToString(" ") { it.first().toString() }
}

@Composable
private fun QuickTile(icon: ImageVector, title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit, color: Color) {
    GlassCard(modifier.height(DashH), dark = true, radius = Corners.R, onClick = onClick) {
        CircleIcon(icon, color, Color.White, size = DashIcon, iconSize = 23.dp, modifier = Modifier.padding(start = 12.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

/** Runs the reminder check right after the permission was granted. */
private fun scopeLaunchCheck(context: Context) {
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { ReportReminder.check(context.applicationContext) }
}

/** Small green "verified" seal with a white check. */
@Composable
private fun VerifiedBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(16.dp)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF4CD07D), Color(0xFF1E8C47)))),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Outlined.Check, "تأیید شده", tint = Color.White, modifier = Modifier.size(11.dp)) }
}

/** White glossy plate with green text, used for the organisation names under the logo. */
@Composable
private fun OrgPlate(text: String, size: androidx.compose.ui.unit.TextUnit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFEFF6F1))))
            .border(1.dp, Color(0xFFCFE3D5), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text, color = MColors.Green, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = size, fontWeight = FontWeight.Bold),
        )
    }
}

/** A simple white outline bell that swings when something needs attention; red dot shows the count. */
@Composable
internal fun MinimalBell(ringing: Boolean, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier, light: Boolean = false) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "bell")
    val swing by t.animateFloat(
        initialValue = 0f, targetValue = 0f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.keyframes {
                durationMillis = 3200
                0f at 0
                -18f at 120
                14f at 260
                -10f at 400
                6f at 540
                0f at 680
                0f at 3200
            },
        ),
        label = "swing",
    )
    Box(modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(
            if (ringing) Icons.Filled.Notifications else Icons.Outlined.NotificationsNone, "اعلان‌ها",
            tint = if (ringing) Color(0xFFFFC21A) else if (light) Color.White else MColors.Ink,
            modifier = Modifier
                .size(27.dp)
                .graphicsLayer {
                    rotationZ = if (ringing) swing else 0f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.1f)
                },
        )
        if (count > 0) {
            val pop = remember(count) { androidx.compose.animation.core.Animatable(0.3f) }
            LaunchedEffect(count) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.38f, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium)) }
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 7.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.size(15.dp).clip(CircleShape)
                    .background(Color(0xFFE5483B)).border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(count.fa(), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 10.sp))
            }
        }
    }
}

private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** One height and icon size for every dashboard card, so the page reads as a tidy grid. */
private val DashH = 78.dp
private val DashIcon = 46.dp

/** Lets a child of a horizontally padded column reach both screen edges. */
private fun Modifier.fullBleed(padding: androidx.compose.ui.unit.Dp): Modifier = layout { m, c ->
    val extra = (padding * 2).roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}
