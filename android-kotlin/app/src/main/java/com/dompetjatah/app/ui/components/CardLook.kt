package com.dompetjatah.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.sheets.SheetNote
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.CARD_COLORS
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.cardColor
import com.dompetjatah.app.ui.theme.cardFace
import com.dompetjatah.app.ui.theme.readableCard

/** The user's colour, or one of six by hashing the id so a wallet keeps its colour. */
@Composable
fun walletFace(id: String, color: String?): Pair<Color, Color> {
    cardColor(color)?.let { return cardFace(it) }
    var hash = 0
    for (character in id) hash = (hash * 31 + character.code) and 0x7FFFFFFF
    val faces = AppTheme.colors.walletFaces
    return faces[hash % faces.size]
}

/** Built-in logos; the wallet stores the name. */
private val LOGOS: List<Pair<AppIcon, String>>
    get() = listOf(
        AppIcon.Wallet to t("Dompet"), AppIcon.Bank to "Bank", AppIcon.Card to t("Kartu"), AppIcon.Cash to t("Uang tunai"),
        AppIcon.Phone to t("HP"), AppIcon.Cart to t("Belanja"), AppIcon.Food to t("Makan"), AppIcon.Home to t("Rumah"),
        AppIcon.Car to t("Kendaraan"), AppIcon.Gift to t("Hadiah"), AppIcon.Heart to t("Hati"), AppIcon.Star to t("Bintang"),
    )

/** What a screen reader says for each of [CARD_COLORS], in the same order. */
private val COLOR_NAMES: List<String>
    get() = listOf(
        t("Hijau"), t("Hijau toska"), t("Biru"), t("Ungu tua"),
        t("Ungu"), t("Merah muda"), t("Merah"), t("Merah bata"),
        t("Cokelat"), t("Hijau zaitun"), t("Abu-abu"), t("Hitam"),
    )

/** A picture wins over a built-in logo; nothing is drawn without either. */
@Composable
fun WalletLogo(icon: String?, image: ImageBitmap?) {
    if (image != null) {
        Image(image, null, Modifier.size(28.dp).clip(RoundedCornerShape(Radius.small)), contentScale = ContentScale.Crop)
    } else {
        LOGOS.firstOrNull { it.first.name == icon }?.let { Icon(it.first, size = 22.dp, color = Color.White) }
    }
}

/** Colour and logo of one wallet card, with a preview on top. Empty strings mean automatic and none. */
@Composable
fun CardLookFields(
    id: String,
    name: String,
    color: String,
    icon: String,
    image: ImageBitmap?,
    onColor: (String) -> Unit,
    onIcon: (String) -> Unit,
    /** Null until the wallet exists: the picture is kept under its id. */
    onPickImage: (() -> Unit)?,
    onResetImage: () -> Unit,
) {
    val colors = AppTheme.colors
    val face = walletFace(id, color)
    FieldLabel(t("Tampilan kartu"))
    Spacer(Modifier.height(Spacing.s1))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.group))
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .padding(Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        WalletLogo(icon, image)
        Text(
            name.ifBlank { t("Nama dompet") },
            style = AppTheme.typography.sub,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(Spacing.s3))

    var custom by rememberSaveable { mutableStateOf(color.isNotEmpty() && color !in CARD_COLORS) }
    Text(t("Warna"), style = AppTheme.typography.foot, color = colors.text2)
    Spacer(Modifier.height(Spacing.s1))
    SegmentedChoice(
        options = listOf(SelectOption("auto", t("Otomatis")), SelectOption("list", t("Pilihan")), SelectOption("own", t("Warna bebas"))),
        selected = if (custom) "own" else if (color.isEmpty()) "auto" else "list",
        onSelect = {
            custom = it == "own"
            onColor(if (it == "auto") "" else color.takeIf { c -> custom || c in CARD_COLORS } ?: CARD_COLORS[0])
        },
    )
    Spacer(Modifier.height(Spacing.s2))
    if (custom) {
        ColorSliders(color.ifEmpty { CARD_COLORS[0] }, onColor)
    } else if (color.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s1), verticalArrangement = Arrangement.spacedBy(Spacing.s1)) {
            CARD_COLORS.forEachIndexed { index, hex ->
                Choice(hex == color, COLOR_NAMES[index], { onColor(hex) }) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(cardColor(hex)!!), contentAlignment = Alignment.Center) {
                        if (hex == color) Icon(AppIcon.Check, size = 18.dp, color = Color.White, strokeWidth = 2.6f)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(Spacing.s3))

    Text(t("Logo"), style = AppTheme.typography.foot, color = colors.text2)
    Spacer(Modifier.height(Spacing.s1))
    if (image == null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s1), verticalArrangement = Arrangement.spacedBy(Spacing.s1)) {
            Choice(icon.isEmpty(), t("Tanpa logo"), { onIcon("") }) { Icon(AppIcon.Close, size = 20.dp, color = colors.text3) }
            for ((logo, label) in LOGOS) {
                Choice(icon == logo.name, label, { onIcon(logo.name) }) {
                    Icon(logo, size = 22.dp, color = if (icon == logo.name) colors.green else colors.text2)
                }
            }
        }
    }
    Spacer(Modifier.height(Spacing.s2))
    if (onPickImage == null) {
        SheetNote(t("Logo dari galeri bisa dipasang setelah dompet disimpan."))
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            SettingsActionButton(t("Gambar dari galeri"), onPickImage, Modifier.weight(1f))
            if (image != null) SettingsActionButton(t("Hapus gambar"), onResetImage, Modifier.weight(1f))
        }
        Spacer(Modifier.height(Spacing.s1))
        SheetNote(t("Gambar langsung terpasang dan hanya disimpan di HP ini, tidak ikut berkas cadangan."))
    }
}

@Composable
private fun Choice(selected: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radius.control)
    Box(
        Modifier
            .size(48.dp)
            .clip(shape)
            .background(if (selected) colors.greenPale else colors.field)
            .border(1.dp, if (selected) colors.green else colors.fieldLine, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ColorSliders(start: String, onColor: (String) -> Unit) {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(cardColor(start)?.toArgb() ?: 0, it) }
    var hue by rememberSaveable { mutableStateOf(hsv[0]) }
    var saturation by rememberSaveable { mutableStateOf(hsv[1]) }
    var value by rememberSaveable { mutableStateOf(hsv[2]) }
    val send = { onColor("#%06X".format(java.util.Locale.ROOT, readableCard(Color.hsv(hue, saturation, value)).toArgb() and 0xFFFFFF)) }
    Column {
        ColorSlider(t("Rona"), hue, 360f) { hue = it; send() }
        ColorSlider(t("Kepekatan"), saturation, 1f) { saturation = it; send() }
        ColorSlider(t("Kecerahan"), value, 1f) { value = it; send() }
        SheetNote(t("Warna yang terlalu terang digelapkan otomatis supaya tulisannya tetap terbaca."))
    }
}

@Composable
private fun ColorSlider(label: String, value: Float, max: Float, onValue: (Float) -> Unit) {
    val colors = AppTheme.colors
    Text(label, style = AppTheme.typography.foot, color = colors.text2)
    Slider(
        value = value,
        onValueChange = onValue,
        valueRange = 0f..max,
        modifier = Modifier.semantics { contentDescription = label },
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.tintTrack),
    )
}
