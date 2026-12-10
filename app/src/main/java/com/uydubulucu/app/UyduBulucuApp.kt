package com.uydubulucu.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/** Telefon uyduya bu açıdan yakınsa "kilitlendi" sayılır. */
private const val LOCK_ON = 3.0

/** Kilit, bu açıdan fazla uzaklaşınca düşer (titremesin diye daha geniş). */
private const val LOCK_OFF = 5.0

private fun fmt(v: Double, digits: Int = 1): String =
    String.format(Locale.US, "%.${digits}f", v)

private fun parseNum(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/** Konumdan görülebilen geostationer yayın (azimut, elevasyon) noktaları. */
private fun buildArc(lat: Double?, lon: Double?): List<Pair<Double, Double>> {
    if (lat == null || lon == null) return emptyList()
    val out = ArrayList<Pair<Double, Double>>()
    var satLon = -60.0
    while (satLon <= 110.0) {
        val a = SatMath.lookAngles(lat, lon, satLon)
        if (a.isVisible) out.add(Pair(a.azimuth, a.elevation))
        satLon += 1.5
    }
    return out
}

@Composable
fun UyduBulucuApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs(context) }
    val feedback = remember { Feedback(context) }
    DisposableEffect(Unit) { onDispose { feedback.release() } }

    // --- Durum ---
    var satIndex by remember {
        mutableIntStateOf(prefs.satIndex.coerceIn(-1, Satellites.all.lastIndex))
    }
    var customLonText by remember { mutableStateOf(prefs.customLon) }
    var menuOpen by remember { mutableStateOf(false) }

    var latText by remember { mutableStateOf(prefs.lat) }
    var lonText by remember { mutableStateOf(prefs.lon) }
    var altitude by remember { mutableDoubleStateOf(0.0) }
    var locationStatus by remember {
        mutableStateOf(if (prefs.lat.isEmpty()) "Konum henüz alınmadı" else "Kayıtlı konum kullanılıyor")
    }
    var editLocation by remember { mutableStateOf(false) }

    var soundOn by remember { mutableStateOf(prefs.sound) }
    var vibrateOn by remember { mutableStateOf(prefs.vibrate) }

    var pointing by remember { mutableStateOf<Pointing?>(null) }
    var accuracy by remember { mutableIntStateOf(3) }
    var locked by remember { mutableStateOf(false) }

    // --- Konum ---
    fun fetchLocation() {
        locationStatus = "Konum alınıyor…"
        LocationProvider.request(context) { p ->
            if (p != null) {
                latText = fmt(p.lat, 5)
                lonText = fmt(p.lon, 5)
                altitude = p.altitude
                prefs.lat = latText
                prefs.lon = lonText
                locationStatus = "GPS konumu alındı"
            } else {
                locationStatus = "Konum alınamadı. GPS açık mı? Değerleri elle girebilirsiniz."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) fetchLocation()
        else locationStatus = "Konum izni verilmedi. Değerleri elle girebilirsiniz."
    }

    fun askLocation() {
        if (LocationProvider.hasPermission(context)) {
            fetchLocation()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        if (LocationProvider.hasPermission(context)) fetchLocation()
    }

    // --- Sensör ---
    val orientation = remember(context) {
        DeviceOrientation(
            context,
            onUpdate = { pointing = it },
            onAccuracy = { accuracy = it },
        )
    }
    DisposableEffect(lifecycleOwner, orientation) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> orientation.start()
                Lifecycle.Event.ON_PAUSE -> orientation.stop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            orientation.stop()
        }
    }

    // --- Hesaplama ---
    val lat = parseNum(latText)?.takeIf { it in -90.0..90.0 }
    val lon = parseNum(lonText)?.takeIf { it in -180.0..180.0 }
    val hasLoc = lat != null && lon != null
    val satLon: Double? =
        if (satIndex < 0) parseNum(customLonText)?.takeIf { it in -180.0..180.0 }
        else Satellites.all[satIndex].longitude

    val angles: LookAngles? =
        if (lat != null && lon != null && satLon != null) SatMath.lookAngles(lat, lon, satLon)
        else null

    val looks: List<LookAngles?> = remember(lat, lon) {
        Satellites.all.map { s ->
            if (lat != null && lon != null) SatMath.lookAngles(lat, lon, s.longitude) else null
        }
    }
    val skyItems: List<SkyItem> = remember(looks) {
        val list = ArrayList<SkyItem>()
        looks.forEachIndexed { i, l ->
            if (l != null && l.isVisible) {
                list.add(SkyItem(Satellites.all[i].mapLabel, l.azimuth, l.elevation, i))
            }
        }
        list
    }
    val arc = remember(lat, lon) { buildArc(lat, lon) }

    val target: SkyItem? =
        if (angles != null && angles.isVisible) {
            val label = if (satIndex < 0) "Özel ${lonTag(satLon ?: 0.0)}" else Satellites.all[satIndex].mapLabel
            SkyItem(label, angles.azimuth, angles.elevation, satIndex)
        } else null

    val declination = remember(lat, lon, altitude) {
        if (lat != null && lon != null) DeviceOrientation.declination(lat, lon, altitude) else 0.0
    }

    val p = pointing
    val trueHeading: Double? = p?.let { SatMath.normalize360(it.magneticAzimuth + declination) }

    // Telefonun baktığı yön ile uydu arasındaki açı
    val sep: Double? =
        if (angles != null && angles.isVisible && p != null && trueHeading != null) {
            SatMath.angularSeparation(trueHeading, p.elevation, angles.azimuth, angles.elevation)
        } else null

    // Kilitlenme: titreşim + ses
    LaunchedEffect(sep) {
        val s = sep
        if (!locked && s != null && s <= LOCK_ON) {
            locked = true
            feedback.lock(soundOn, vibrateOn)
        } else if (locked && (s == null || s >= LOCK_OFF)) {
            locked = false
        }
    }

    // --- Arayüz ---
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Pal.Bg1, Pal.Bg2)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rnd = Random(7)
            repeat(80) {
                drawCircle(
                    Color.White.copy(alpha = 0.1f + rnd.nextFloat() * 0.4f),
                    radius = (0.4f + rnd.nextFloat() * 1.1f).dp.toPx(),
                    center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Başlık ve ses/titreşim anahtarları
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Uydu Bulucu",
                    modifier = Modifier.weight(1f),
                    color = Pal.Text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Toggle("🔊", "Ses", soundOn) {
                    soundOn = !soundOn
                    prefs.sound = soundOn
                }
                Spacer(Modifier.width(8.dp))
                Toggle("📳", "Titreşim", vibrateOn) {
                    vibrateOn = !vibrateOn
                    prefs.vibrate = vibrateOn
                }
            }

            // Uydu seçimi
            Box(modifier = Modifier.fillMaxWidth()) {
                val selName = if (satIndex < 0) "Özel boylam" else Satellites.all[satIndex].name
                val selSub = if (satIndex < 0) {
                    satLon?.let { lonTag(it) } ?: "Boylam girin"
                } else Satellites.all[satIndex].tag
                Button(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Pal.Accent,
                        contentColor = Color.White,
                    ),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selName, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1)
                        Text(selSub, fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                    }
                    Text("▾", fontSize = 20.sp)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    Satellites.all.forEachIndexed { i, sat ->
                        val look = looks[i]
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(sat.menuLabel)
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        when {
                                            look == null -> ""
                                            look.isVisible -> "${fmt(look.elevation)}°"
                                            else -> "ufuk altı"
                                        },
                                        color = if (look != null && !look.isVisible) Pal.Warn else Pal.TextDim,
                                    )
                                }
                            },
                            onClick = {
                                satIndex = i
                                prefs.satIndex = i
                                menuOpen = false
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Özel boylam gir…") },
                        onClick = {
                            satIndex = -1
                            prefs.satIndex = -1
                            menuOpen = false
                        },
                    )
                }
            }
            if (satIndex < 0) {
                NumberField(
                    value = customLonText,
                    onChange = {
                        customLonText = it
                        prefs.customLon = it
                    },
                    label = "Uydu boylamı (doğu +, batı −)",
                )
            }

            // Azimut / Elevasyon / Skew
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Pal.Card)
                    .border(1.dp, Pal.CardBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoTile("🧭", "Azimut", angles?.let { "${fmt(it.azimuth)}°" } ?: "—", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(44.dp).background(Pal.CardBorder))
                InfoTile("📡", "Elevasyon", angles?.let { "${fmt(it.elevation)}°" } ?: "—", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(44.dp).background(Pal.CardBorder))
                InfoTile("🔄", "Skew", angles?.let { "${fmt(it.skew)}°" } ?: "—", Modifier.weight(1f))
            }

            // Yuvarlak gökyüzü haritası
            SkyDial(
                heading = trueHeading,
                phoneElevation = p?.elevation,
                items = skyItems,
                arc = arc,
                selectedIndex = satIndex,
                target = target,
                locked = locked,
                hasLocation = hasLoc,
                onPick = { idx ->
                    satIndex = idx
                    prefs.satIndex = idx
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )

            // Yönlendirme
            Panel {
                when {
                    angles == null -> Text(
                        "Hesaplamak için geçerli bir konum ve uydu boylamı gerekli.",
                        color = Pal.TextDim,
                    )
                    !angles.isVisible -> Text(
                        "Bu uydu bulunduğunuz konumdan ufkun altında kalıyor, alınamaz. " +
                            "Haritadaki başka bir uyduya dokunarak seçebilirsiniz.",
                        color = Pal.Warn,
                        fontWeight = FontWeight.SemiBold,
                    )
                    !orientation.isAvailable -> Text("Bu cihazda yön sensörü bulunamadı.", color = Pal.Warn)
                    p == null || trueHeading == null -> Text("Sensör verisi bekleniyor…", color = Pal.TextDim)
                    locked -> {
                        Text(
                            "✓ KİLİTLENDİ",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            color = Pal.Lock,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "Hedefe ${fmt(sep ?: 0.0)}° kaldı. Çanağı bu konumda sabitleyin.",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            color = Pal.TextDim,
                        )
                    }
                    else -> {
                        val azDelta = SatMath.signedDelta(angles.azimuth, trueHeading)
                        val elDelta = angles.elevation - p.elevation
                        val azOk = abs(azDelta) <= LOCK_ON
                        val elOk = abs(elDelta) <= LOCK_ON
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HintChip(
                                text = when {
                                    azOk -> "Azimut ✓"
                                    azDelta > 0 -> "➡ Sağa ${fmt(abs(azDelta), 0)}°"
                                    else -> "⬅ Sola ${fmt(abs(azDelta), 0)}°"
                                },
                                ok = azOk,
                                modifier = Modifier.weight(1f),
                            )
                            HintChip(
                                text = when {
                                    elOk -> "Elevasyon ✓"
                                    elDelta > 0 -> "⬆ Yukarı ${fmt(abs(elDelta), 0)}°"
                                    else -> "⬇ Aşağı ${fmt(abs(elDelta), 0)}°"
                                },
                                ok = elOk,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text(
                            "Hedefe uzaklık: ${fmt(sep ?: 0.0)}°   ·   Telefon: ${fmt(trueHeading)}° / ${fmt(p.elevation)}°",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            color = Pal.TextDim,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (accuracy <= 1 && orientation.isAvailable) {
                    Text(
                        "Pusula kalibrasyonu zayıf. Telefonu havada 8 çizer gibi hareket ettirin " +
                            "ve metal nesnelerden uzak durun.",
                        color = Pal.Warn,
                        fontSize = 12.sp,
                    )
                }
            }

            // Konum
            Panel {
                Text("📍 Konumum", color = Pal.TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (lat != null && lon != null) {
                    Text(
                        "${fmt(lat, 5)}, ${fmt(lon, 5)}",
                        color = Pal.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (editLocation || !hasLoc) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberField(
                            value = latText,
                            onChange = {
                                latText = it
                                prefs.lat = it
                            },
                            label = "Enlem",
                            modifier = Modifier.weight(1f),
                        )
                        NumberField(
                            value = lonText,
                            onChange = {
                                lonText = it
                                prefs.lon = it
                            },
                            label = "Boylam",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { askLocation() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Pal.Accent,
                            contentColor = Color.White,
                        ),
                    ) { Text("GPS ile al") }
                    OutlinedButton(
                        onClick = { editLocation = !editLocation },
                        modifier = Modifier.weight(1f),
                    ) { Text(if (editLocation) "Tamam" else "Elle gir") }
                }
                Text(locationStatus, color = Pal.TextDim, fontSize = 12.sp)
            }

            Text(
                "Telefonun ARKA yüzünü çanağın baktığı yöne doğrultun; beyaz nişangahı turuncu " +
                    "uydu noktasının üstüne getirin. Haritadaki bir uyduya dokunarak onu hedef " +
                    "seçebilirsiniz. Çanağın metal gövdesi pusulayı bozar: ölçümü çanaktan 1-2 m " +
                    "uzakta yapın. Uygulama sinyal gücünü ölçemez; ince ayarı alıcının sinyal " +
                    "çubuğuna bakarak tamamlayın.",
                color = Pal.TextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Pal.Card)
            .border(1.dp, Pal.CardBorder, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun Toggle(icon: String, label: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (on) Pal.Accent.copy(alpha = 0.3f) else Color.Transparent)
            .border(1.dp, if (on) Pal.Accent else Pal.CardBorder, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 14.sp)
        Spacer(Modifier.width(4.dp))
        Text(label, color = if (on) Pal.Text else Pal.TextDim, fontSize = 12.sp)
    }
}

@Composable
private fun InfoTile(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(icon, fontSize = 22.sp)
        Text(label, color = Pal.TextDim, fontSize = 12.sp)
        Text(value, color = Pal.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HintChip(text: String, ok: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (ok) Pal.Lock.copy(alpha = 0.18f) else Pal.Accent.copy(alpha = 0.2f))
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (ok) Pal.Lock else Pal.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = modifier.fillMaxWidth(),
    )
}
