package id.hpdealfinder.ui.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.hpdealfinder.ui.discover.CategoryStyles
import id.hpdealfinder.ui.discover.MeshBackdrop
import id.hpdealfinder.ui.discover.TicketShape
import id.hpdealfinder.ui.icons.MhIcons
import id.hpdealfinder.ui.motion.rememberTapHaptic
import id.hpdealfinder.ui.motion.tabularNumbers
import kotlin.math.roundToInt

private val STUB = 104.dp

/** Kalkulator diskon: hasilnya berupa tiket di atas, semua masukan langsung mengubahnya. */
@Composable
internal fun DealCalculator(modifier: Modifier = Modifier) {
    var price by rememberSaveable { mutableLongStateOf(250_000L) }
    var percent by rememberSaveable { mutableFloatStateOf(50f) }
    var extra by rememberSaveable { mutableFloatStateOf(0f) }
    var cap by rememberSaveable { mutableLongStateOf(0L) }
    var voucher by rememberSaveable { mutableLongStateOf(0L) }
    var restaurant by rememberSaveable { mutableStateOf(false) }
    var people by rememberSaveable { mutableIntStateOf(1) }
    val deal = DealInput(price, percent, extra, cap, voucher, restaurant, people)
    val result = remember(deal) { computeDeal(deal) }
    val context = LocalContext.current

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DealReceipt(deal, result)

        val insight = dealInsight(deal, result)
        // Teks terakhir ditahan supaya kotaknya tidak kosong selama memudar.
        val lastInsight = remember { arrayOf("") }
        if (insight != null) lastInsight[0] = insight
        AnimatedVisibility(insight != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Icon(MhIcons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                Text(lastInsight[0], style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.testTag("deal_insight"))
            }
        }

        ToolCard {
            Column(Modifier.padding(vertical = 16.dp)) {
                MoneyField("Harga awal", price, { price = it }, "deal_price", Modifier.padding(horizontal = 18.dp), big = true)
                ChipRow {
                    listOf(10_000L to "+10 rb", 50_000L to "+50 rb", 100_000L to "+100 rb", 500_000L to "+500 rb").forEach { (add, label) ->
                        ToolChip(label, { price = (price + add).coerceAtMost(9_999_999_999L) })
                    }
                    ToolChip("Hapus", { price = 0L })
                }
                PercentSlider("Diskon", percent, "deal_percent") { percent = it }
                ChipRow {
                    listOf(10f, 20f, 30f, 50f, 70f).forEach { ToolChip(percentText(it), { percent = it }, selected = percent == it) }
                    ToolChip("Beli 1 gratis 1", { percent = 50f })
                    ToolChip("Beli 2 gratis 1", { percent = 100f / 3f }, selected = percent == 100f / 3f)
                }
                PercentSlider("Diskon tambahan", extra, "deal_extra") { extra = it }
            }
        }

        ToolCard {
            Column(Modifier.padding(vertical = 16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 18.dp)) {
                    MoneyField("Maks. potongan", cap, { cap = it }, "deal_cap", Modifier.weight(1f), hint = "Tanpa batas")
                    MoneyField("Voucher / cashback", voucher, { voucher = it }, "deal_voucher", Modifier.weight(1f), hint = "Tidak ada")
                }
                val haptic = rememberTapHaptic()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth()
                        .toggleable(restaurant, role = Role.Switch) { haptic(); restaurant = it }
                        .padding(horizontal = 18.dp, vertical = 8.dp).testTag("deal_restaurant")
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Pajak & servis resto", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Servis 5% dan pajak 10%, bisa beda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        restaurant, onCheckedChange = null, modifier = Modifier.padding(start = 12.dp),
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.secondary, checkedThumbColor = Color.White,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant, uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Bayar patungan", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (people == 1) "Bayar sendiri" else "${rupiah(result.perPerson)} per orang",
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("deal_per_person")
                        )
                    }
                    Stepper(people, 1..20, "orang") { people = it }
                }
            }
        }

        DealBreakdown(deal, result)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolButton("Bagikan hitungan", { shareText(context, dealShareText(deal, result)) }, Modifier.weight(1.5f), icon = MhIcons.Share, enabled = price > 0)
            ToolButton("Ulangi", { price = 0L; percent = 0f; extra = 0f; cap = 0L; voucher = 0L; restaurant = false; people = 1 }, Modifier.weight(1f), icon = MhIcons.Refresh, primary = false)
        }
        Text(
            "Hitungan ini perkiraan. Aturan toko, seperti minimal belanja atau barang yang dikecualikan, tetap berlaku.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent.createChooser(send, "Bagikan hitungan").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Tidak ada aplikasi untuk berbagi.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)
) { content() }

/** Tiket hasil: kiri yang dibayar, sobekan kanan yang dihemat. */
@Composable
private fun DealReceipt(d: DealInput, r: DealResult) {
    val style = CategoryStyles.Promo
    Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(TicketShape(corner = 26.dp, notch = 11.dp, stubWidth = STUB))) {
        MeshBackdrop(
            colors = listOf(style.start, style.end, lerp(style.end, style.glow, 0.28f), lerp(style.start, Color.Black, 0.35f)),
            running = true, modifier = Modifier.matchParentSize()
        )
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f).padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Kamu bayar", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                RollingMoney(r.pay, TextStyle(fontFamily = MaterialTheme.typography.titleLarge.fontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 38.sp, letterSpacing = (-0.8).sp), Color.White, Modifier.testTag("deal_pay"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(24.dp)) {
                    Text(rupiah(d.price), style = MaterialTheme.typography.bodyMedium.tabularNumbers().copy(textDecoration = if (r.saved > 0) TextDecoration.LineThrough else null), color = Color.White.copy(alpha = 0.85f))
                    if (d.people > 1) Text(
                        "${rupiah(r.perPerson)}/orang", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.width(STUB).fillMaxHeight().drawBehind {
                    drawLine(
                        Color.White.copy(alpha = 0.6f), Offset(0f, 18.dp.toPx()), Offset(0f, size.height - 18.dp.toPx()), 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                    )
                }.padding(horizontal = 6.dp)
            ) {
                Text("Hemat", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                AnimatedContent(percentText(r.savedPercent), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "saved") {
                    Text(it, style = MaterialTheme.typography.headlineSmall.tabularNumbers().copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 1, modifier = Modifier.testTag("deal_saved_percent"))
                }
                Text(rupiah(r.saved), style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Batang yang menunjukkan ke mana harga awalnya pergi, dengan angka tiap langkah di bawahnya. */
@Composable
private fun DealBreakdown(d: DealInput, r: DealResult) {
    val pay = MaterialTheme.colorScheme.secondary
    val rows = buildList {
        add(Triple("Harga awal", rupiah(d.price), null as Color?))
        if (r.first > 0) add(Triple("Diskon ${percentText(d.percent)}", "-" + rupiah(r.first), ToolPalette[4]))
        if (r.second > 0) add(Triple("Tambahan ${percentText(d.extra)}", "-" + rupiah(r.second), ToolPalette[6]))
        if (r.voucher > 0) add(Triple("Voucher", "-" + rupiah(r.voucher), ToolPalette[9]))
        if (r.service > 0) add(Triple("Servis 5%", "+" + rupiah(r.service), null))
        if (r.tax > 0) add(Triple("Pajak 10%", "+" + rupiah(r.tax), null))
    }
    val total = d.price.coerceAtLeast(1).toFloat()
    val spec = spring<Float>(dampingRatio = 0.8f, stiffness = 300f)
    val parts = listOf(
        animateFloatAsState(r.first / total, spec, label = "first") to ToolPalette[4],
        animateFloatAsState(r.second / total, spec, label = "second") to ToolPalette[6],
        animateFloatAsState(r.voucher / total, spec, label = "voucher") to ToolPalette[9]
    )
    ToolCard {
        Column(Modifier.padding(18.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Rincian", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface)
            val empty = MaterialTheme.colorScheme.surfaceVariant
            Canvas(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
                drawRect(if (d.price > 0) pay else empty)
                var end = size.width
                for ((part, color) in parts.asReversed()) {
                    val w = size.width * part.value.coerceIn(0f, 1f)
                    drawRect(color, Offset(end - w, 0f), Size(w, size.height))
                    end -= w
                }
            }
            rows.forEach { (label, value, color) -> BreakdownRow(label, value, color) }
            Canvas(Modifier.fillMaxWidth().height(1.dp)) {
                drawLine(empty, Offset.Zero, Offset(size.width, 0f), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            }
            BreakdownRow("Bayar", rupiah(r.pay), pay, strong = true)
        }
    }
}

@Composable
private fun BreakdownRow(label: String, value: String, color: Color?, strong: Boolean = false) {
    val style = if (strong) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.bodyMedium
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color ?: Color.Transparent, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(label, style = style, color = if (strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = style.tabularNumbers(), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PercentSlider(title: String, value: Float, tag: String, onChange: (Float) -> Unit) {
    val haptic = rememberTapHaptic()
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(percentText(value), style = MaterialTheme.typography.titleLarge.tabularNumbers().copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface)
        }
        Slider(
            value = value,
            onValueChange = { raw ->
                val step = raw.roundToInt().toFloat()
                // Getar halus tiap kelipatan 10, seperti takik di kenop.
                if (step != value) { if ((step / 10).toInt() != (value / 10).toInt()) haptic(); onChange(step) }
            },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.secondary, activeTrackColor = MaterialTheme.colorScheme.secondary, inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.semantics { contentDescription = title }.testTag(tag)
        )
    }
}

@Composable
private fun Stepper(value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    val haptic = rememberTapHaptic()
    @Composable
    fun Step(sign: String, next: Int, label: String) {
        val on = next in range
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = on, onClickLabel = label, role = Role.Button) { haptic(); onChange(next) }
                .semantics { contentDescription = label }
        ) { Text(sign, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 1f else 0.35f)) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Step("-", value - 1, "Kurangi $unit")
        Text("$value", style = MaterialTheme.typography.titleLarge.tabularNumbers().copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.width(46.dp).testTag("deal_people"))
        Step("+", value + 1, "Tambah $unit")
    }
}

/** Kolom nominal: hanya angka, titik ribuan muncul sendiri saat diketik. */
@Composable
private fun MoneyField(label: String, value: Long, onChange: (Long) -> Unit, tag: String, modifier: Modifier = Modifier, big: Boolean = false, hint: String = "0") {
    val focus = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(if (value == 0L) "" else value.toString())) }
    // Nilai juga bisa berubah dari luar kolom (tombol +10 rb, Ulangi).
    if ((field.text.toLongOrNull() ?: 0L) != value) field = (if (value == 0L) "" else value.toString()).let { TextFieldValue(it, TextRange(it.length)) }
    val style = (if (big) MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.titleSmall)
        .tabularNumbers().copy(color = MaterialTheme.colorScheme.onSurface)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = field,
            onValueChange = { next ->
                val digits = moneyDigits(next.text)
                field = if (digits == next.text) next else TextFieldValue(digits, TextRange((next.selection.end - (next.text.length - digits.length)).coerceIn(0, digits.length)))
                onChange(digits.toLongOrNull() ?: 0L)
            },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            visualTransformation = ThousandsTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = if (big) 11.dp else 13.dp)
                ) {
                    if (big || field.text.isNotEmpty()) Text("Rp", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 4.dp))
                    Box(Modifier.weight(1f)) {
                        if (field.text.isEmpty()) Text(hint, style = if (big) style else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        inner()
                    }
                }
            }
        )
    }
}
