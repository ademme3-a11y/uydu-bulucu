package com.uydubulucu.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val Good = Color(0xFF4CAF50)
private val Target = Color(0xFFFFB020)
private val Warn = Color(0xFFFF7043)

private fun fmt(v: Double, digits: Int = 1): String =
    String.format(Locale.US, "%.${digits}f", v)

private fun parseNum(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

@Composable
fun UyduBulucuApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // --- Durum ---
    var satIndex by remember { mutableIntStateOf(0) }
    var customSat by remember { mutableStateOf(false) }
    var customLonText by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }

    var latText by remember { mutableStateOf("") }
    var lonText by remember { mutableStateOf("") }
    var altitude by remember { mutableDoubleStateOf(0.0) }
    var locationStatus by remember { mutableStateOf("Konum henüz alınmadı") }

    var pointing by remember { mutableStateOf<Pointing?>(null) }
    var accuracy by remember { mutableIntStateOf(3) }

    // --- Konum ---
    fun fetchLocation() {
        locationStatus = "Konum alınıyor…"
        LocationProvider.request(context) { p ->
            if (p != null) {
                latText = fmt(p.lat, 5)
                lonText = fmt(p.lon, 5)
                altitude = p.altitude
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
    val satLon: Double? =
        if (customSat) parseNum(customLonText)?.takeIf { it in -180.0..180.0 }
        else Satellites.all[satIndex].longitude

    val angles: LookAngles? =
        if (lat != null && lon != null && satLon != null) SatMath.lookAngles(lat, lon, satLon)
        else null

    val declination =
        if (lat != null && lon != null) DeviceOrientation.declination(lat, lon, altitude) else 0.0

    val currentPointing = pointing
    val trueHeading =
        currentPointing?.let { SatMath.normalize360(it.magneticAzimuth + declination) }

    // --- Arayüz ---
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Uydu Bulucu",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // Uydu seçimi
        Card {
            Text("Uydu", style = MaterialTheme.typography.labelLarge)
            Box {
                OutlinedButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (customSat) "Özel boylam" else Satellites.all[satIndex].label,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    Satellites.all.forEachIndexed { i, sat ->
                        DropdownMenuItem(
                            text = { Text(sat.label) },
                            onClick = {
                                satIndex = i
                                customSat = false
                                menuOpen = false
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Özel boylam gir…") },
                        onClick = {
                            customSat = true
                            menuOpen = false
                        },
                    )
                }
            }
            if (customSat) {
                NumberField(
                    value = customLonText,
                    onChange = { customLonText = it },
                    label = "Uydu boylamı (doğu +, batı −)",
                )
            }
        }

        // Konum
        Card {
            Text("Konumum", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField(
                    value = latText,
                    onChange = { latText = it },
                    label = "Enlem",
                    modifier = Modifier.weight(1f),
                )
                NumberField(
                    value = lonText,
                    onChange = { lonText = it },
                    label = "Boylam",
                    modifier = Modifier.weight(1f),
                )
            }
            Button(onClick = { askLocation() }, modifier = Modifier.fillMaxWidth()) {
                Text("GPS ile konumumu al")
            }
            Text(
                locationStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Sonuçlar
        Card {
            Text("Çanak ayarı", style = MaterialTheme.typography.labelLarge)
            if (angles == null) {
                Text(
                    "Hesaplamak için geçerli bir konum ve uydu boylamı gerekli.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ResultRow("Azimut (gerçek kuzey)", "${fmt(angles.azimuth)}°")
                ResultRow(
                    "Azimut (pusula için)",
                    "${fmt(SatMath.normalize360(angles.azimuth - declination))}°",
                )
                ResultRow("Elevasyon", "${fmt(angles.elevation)}°")
                ResultRow("LNB eğimi (skew)", "${fmt(angles.skew)}°")
                Text(
                    "Manyetik sapma: ${fmt(declination)}° (pusula değeri bu sapma düşülerek verilir).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!angles.isVisible) {
                    Text(
                        "Bu uydu bulunduğunuz konumdan ufkun altında kalıyor, alınamaz.",
                        color = Warn,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Canlı yönlendirme
        Card {
            Text("Canlı yönlendirme", style = MaterialTheme.typography.labelLarge)
            Text(
                "Telefonun ARKA yüzünü çanağın baktığı yöne doğrultun (çanağın arkasına yaslayın " +
                    "ya da LNB koluyla aynı doğrultuda tutun). Çanağın metal gövdesi pusulayı " +
                    "bozar; mümkünse ölçümü çanaktan 1-2 m uzakta, aynı yöne bakarak yapın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!orientation.isAvailable) {
                Text("Bu cihazda yön sensörü bulunamadı.", color = Warn)
            } else if (currentPointing == null || trueHeading == null) {
                Text("Sensör verisi bekleniyor…")
            } else {
                val azDelta = angles?.let { SatMath.signedDelta(it.azimuth, trueHeading) }
                val elDelta = angles?.let { it.elevation - currentPointing.elevation }
                val azOk = azDelta != null && abs(azDelta) <= 2.0
                val elOk = elDelta != null && abs(elDelta) <= 1.5

                CompassDial(
                    heading = trueHeading,
                    targetAzimuth = angles?.azimuth,
                    aligned = azOk,
                    modifier = Modifier
                        .size(260.dp)
                        .align(Alignment.CenterHorizontally),
                )

                ResultRow("Telefonun baktığı yön", "${fmt(trueHeading)}°")
                ResultRow("Telefonun eğimi (elevasyon)", "${fmt(currentPointing.elevation)}°")

                if (azDelta != null && elDelta != null) {
                    HintLine(
                        ok = azOk,
                        text = when {
                            azOk -> "Azimut doğru ✓"
                            azDelta > 0 -> "Sağa ${fmt(abs(azDelta), 0)}° dön"
                            else -> "Sola ${fmt(abs(azDelta), 0)}° dön"
                        },
                    )
                    HintLine(
                        ok = elOk,
                        text = when {
                            elOk -> "Elevasyon doğru ✓"
                            elDelta > 0 -> "Yukarı ${fmt(abs(elDelta), 0)}° kaldır"
                            else -> "Aşağı ${fmt(abs(elDelta), 0)}° indir"
                        },
                    )
                }

                if (accuracy <= 1) {
                    Text(
                        "Pusula kalibrasyonu zayıf. Telefonu havada 8 çizer gibi hareket ettirin " +
                            "ve metal nesnelerden uzak durun.",
                        color = Warn,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Text(
            "Not: Uygulama sinyal gücünü ölçemez. Kaba ayarı buradan yapın, ince ayarı " +
                "alıcı/uydu bulucu cihazın sinyal çubuğuna bakarak tamamlayın.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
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
        keyboardActions = KeyboardActions.Default,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
private fun HintLine(ok: Boolean, text: String) {
    Text(
        text,
        color = if (ok) Good else Target,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
}

/**
 * Pusula kadranı. Kadran, telefonun baktığı yöne göre döner: ekranın üstü her zaman telefonun
 * baktığı yöndür. Turuncu nokta uydunun azimutudur; üstteki işaretle çakışınca hedeftesiniz.
 */
@Composable
private fun CompassDial(
    heading: Double,
    targetAzimuth: Double?,
    aligned: Boolean,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val ringColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp,
        fontWeight = FontWeight.Bold)

    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = min(size.width, size.height) / 2f - 8.dp.toPx()

        // Dönen kadran
        rotate(degrees = (-heading).toFloat(), pivot = c) {
            drawCircle(
                color = if (aligned) Good else ringColor,
                radius = r,
                center = c,
                style = Stroke(width = 3.dp.toPx()),
            )
            for (deg in 0 until 360 step 10) {
                val major = deg % 90 == 0
                val len = if (major) 16.dp.toPx() else if (deg % 30 == 0) 11.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = ringColor,
                    start = pointOnCircle(c, r, deg.toDouble()),
                    end = pointOnCircle(c, r - len, deg.toDouble()),
                    strokeWidth = if (major) 3.dp.toPx() else 1.5.dp.toPx(),
                )
            }
            // Kuzey işareti
            drawCircle(Color(0xFFE53935), radius = 6.dp.toPx(), center = pointOnCircle(c, r - 28.dp.toPx(), 0.0))

            // Yön harfleri (kadranla birlikte dönerler)
            val letters = listOf("K" to 0.0, "D" to 90.0, "G" to 180.0, "B" to 270.0)
            for ((letter, deg) in letters) {
                val layout = textMeasurer.measure(letter, labelStyle)
                val p = pointOnCircle(c, r - 46.dp.toPx(), deg)
                // Harfi ters döndürerek okunur tut
                rotate(degrees = heading.toFloat(), pivot = p) {
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f),
                    )
                }
            }

            // Hedef uydu
            if (targetAzimuth != null) {
                drawLine(
                    color = Target,
                    start = c,
                    end = pointOnCircle(c, r - 10.dp.toPx(), targetAzimuth),
                    strokeWidth = 2.dp.toPx(),
                )
                drawCircle(Target, radius = 11.dp.toPx(), center = pointOnCircle(c, r - 10.dp.toPx(), targetAzimuth))
            }
        }

        // Sabit işaretçi (telefonun baktığı yön)
        val tri = Path().apply {
            moveTo(c.x, c.y - r - 4.dp.toPx())
            lineTo(c.x - 9.dp.toPx(), c.y - r + 14.dp.toPx())
            lineTo(c.x + 9.dp.toPx(), c.y - r + 14.dp.toPx())
            close()
        }
        drawPath(tri, color = if (aligned) Good else Color.White)
        drawCircle(Color.White, radius = 3.dp.toPx(), center = c)
    }
}

private fun DrawScope.pointOnCircle(center: Offset, radius: Float, azimuthDeg: Double): Offset {
    val a = Math.toRadians(azimuthDeg)
    return Offset(
        center.x + radius * sin(a).toFloat(),
        center.y - radius * cos(a).toFloat(),
    )
}
