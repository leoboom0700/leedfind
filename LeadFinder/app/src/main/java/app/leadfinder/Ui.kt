package app.leadfinder

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, secret: Boolean = false, mono: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    Column(modifier) {
        Text(label, fontSize = 11.sp, color = c.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(
                color = c.onSurface, fontSize = 14.sp, fontFeatureSettings = "tnum",
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            ),
            cursorBrush = SolidColor(c.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().height(38.dp)
                .background(c.background, RoundedCornerShape(4.dp))
                .border(1.dp, c.outline, RoundedCornerShape(4.dp)),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) { inner() }
            },
        )
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier.clip(shape)
            .background(if (selected) c.primaryContainer else c.surface)
            .border(1.dp, if (selected) c.primary else c.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text, fontSize = 13.sp,
            color = if (selected) c.onPrimaryContainer else c.onSurface,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
fun Act(text: String, onClick: () -> Unit) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onClick).padding(end = 14.dp, top = 6.dp, bottom = 4.dp),
    )
}

@Composable
fun TopBar(title: String, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 0.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                content()
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun SearchScreen(vm: SearchViewModel, onSettings: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val c = MaterialTheme.colorScheme
    val f = ui.form
    val visible = remember(ui.leads, ui.form, ui.favorites, ui.onlyFavs) { ui.visible() }
    var formOpen by rememberSaveable { mutableStateOf(true) }
    var radiusOpen by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    fun toast(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    fun open(url: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: ActivityNotFoundException) { toast("Нет приложения для открытия ссылки") }
    }
    fun export(fmt: Exporter.Format) {
        menu = false
        if (visible.isEmpty()) toast("Нечего экспортировать") else Exporter.share(ctx, visible, fmt)
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            TopBar("Лиды без сайта") {
                Box {
                    Act("Экспорт") { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Exporter.Format.values().forEach { fmt ->
                            DropdownMenuItem(text = { Text(fmt.label, fontSize = 14.sp) }, onClick = { export(fmt) })
                        }
                    }
                }
                Act("Настройки", onSettings)
            }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Column(Modifier.fillMaxWidth().background(c.surface).padding(12.dp)) {
                    if (formOpen) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Ниша", f.niche, { v -> vm.updateForm { it.copy(niche = v) } }, Modifier.weight(1f))
                            Field("Город / район", f.city, { v -> vm.updateForm { it.copy(city = v) } }, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Источники", fontSize = 11.sp, color = c.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Source.values().forEach { s ->
                                Chip(s.label, s in f.sources) {
                                    vm.updateForm { it.copy(sources = if (s in it.sources) it.sources - s else it.sources + s) }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Field("Рейтинг от", f.minRating, { v -> vm.updateForm { it.copy(minRating = v) } }, Modifier.weight(1f), KeyboardType.Decimal, mono = true)
                            Field("до", f.maxRating, { v -> vm.updateForm { it.copy(maxRating = v) } }, Modifier.weight(1f), KeyboardType.Decimal, mono = true)
                            Field("Отзывов от", f.minReviews, { v -> vm.updateForm { it.copy(minReviews = v) } }, Modifier.weight(1f), KeyboardType.Number, mono = true)
                            Field("до", f.maxReviews, { v -> vm.updateForm { it.copy(maxReviews = v) } }, Modifier.weight(1f), KeyboardType.Number, mono = true)
                        }
                        Row {
                            Act(if (radiusOpen) "Радиус от точки: скрыть" else "Радиус от точки") { radiusOpen = !radiusOpen }
                        }
                        if (radiusOpen) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Field("Широта", f.lat, { v -> vm.updateForm { it.copy(lat = v) } }, Modifier.weight(1f), KeyboardType.Ascii, mono = true)
                                Field("Долгота", f.lon, { v -> vm.updateForm { it.copy(lon = v) } }, Modifier.weight(1f), KeyboardType.Ascii, mono = true)
                                Field("Радиус, км", f.radiusKm, { v -> vm.updateForm { it.copy(radiusKm = v) } }, Modifier.weight(1f), KeyboardType.Decimal, mono = true)
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    } else {
                        Text(
                            listOf(f.niche, f.city).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        )
                        Text(f.sources.joinToString(", ") { it.label }, fontSize = 12.sp, color = c.onSurfaceVariant)
                        Row { Act("Изменить") { formOpen = true } }
                    }
                    ui.message?.let { Text(it, fontSize = 13.sp, color = c.error, modifier = Modifier.padding(bottom = 6.dp)) }
                    Button(
                        onClick = { if (ui.running) vm.stop() else if (vm.search()) formOpen = false },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (ui.running) "Остановить" else "Искать") }
                }
                HorizontalDivider(color = c.outline)
            }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Chip("Соцсети вместо сайта — тоже лид", f.includeSocial) { vm.updateForm { it.copy(includeSocial = !it.includeSocial) } }
                    Chip("Есть телефон", f.needPhone) { vm.updateForm { it.copy(needPhone = !it.needPhone) } }
                    Chip("Избранное", ui.onlyFavs) { vm.setOnlyFavs(!ui.onlyFavs) }
                }
            }
            if (ui.started) item {
                Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
                    val noSite = ui.leads.count { f.siteOk(it.website) }
                    Text(
                        "Найдено: ${ui.leads.size} · без сайта: $noSite · показано: ${visible.size}",
                        style = Num.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface),
                    )
                    Text(ui.phase, fontSize = 12.sp, color = c.onSurfaceVariant)
                    ui.sourceLines.forEach { (s, t) ->
                        val bad = t.startsWith("ошибка") || t.startsWith("сбой")
                        Text(
                            "${s.label.padEnd(7)} $t",
                            style = Num.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = if (bad) c.error else c.onSurfaceVariant),
                        )
                    }
                }
            }
            if (!ui.started) item {
                Text(
                    "Укажите нишу и город, отметьте источники и нажмите «Искать». Ключи API вводятся в «Настройках».",
                    fontSize = 13.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(12.dp),
                )
            } else if (!ui.running && visible.isEmpty()) item {
                Text(
                    "Ничего не подошло. Ослабьте фильтры или проверьте статус источников выше.",
                    fontSize = 13.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(12.dp),
                )
            }
            items(visible) { l ->
                val fav = l.isFavorite(ui.favorites)
                Column(Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(l.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(l.sources.joinToString(", ") { it.label }, fontSize = 12.sp, color = c.onSurfaceVariant)
                    }
                    if (l.address.isNotBlank()) Text(l.address, fontSize = 13.sp, color = c.onSurfaceVariant)
                    Row(Modifier.padding(top = 2.dp)) {
                        Text(
                            if (l.phones.isEmpty()) "нет телефона" else l.phones.joinToString("  "),
                            style = Num.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = if (l.phones.isEmpty()) c.onSurfaceVariant else c.onSurface),
                            modifier = Modifier.weight(1f),
                        )
                        if (l.rating != null || l.reviews != null) {
                            val r = l.rating?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—"
                            Text("$r · ${l.reviews ?: "—"}", style = Num.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = c.onSurface))
                        }
                    }
                    Text(
                        listOf(l.website.label, l.category).filter { it.isNotBlank() }.joinToString(" · "),
                        fontSize = 12.sp, color = if (l.website == WebsiteStatus.NONE) c.primary else c.onSurfaceVariant,
                        fontWeight = if (l.website == WebsiteStatus.NONE) FontWeight.Medium else FontWeight.Normal,
                    )
                    Row {
                        if (l.phones.isNotEmpty()) Act("Копировать") {
                            clip.setText(AnnotatedString(l.phones.joinToString(", "))); toast("Телефон скопирован")
                        }
                        l.refs.forEach { r -> Act(r.source.label) { open(r.url) } }
                        Act(if (fav) "Убрать из избранного" else "В избранное") { vm.toggleFav(l) }
                    }
                }
                HorizontalDivider(color = c.outline)
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: SearchViewModel, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var s by remember { mutableStateOf(vm.settings) }
    var delayTxt by remember { mutableStateOf(s.delayMs.toString()) }
    var maxTxt by remember { mutableStateOf(s.maxPerSource.toString()) }
    Scaffold(containerColor = c.background, topBar = { TopBar("Настройки") { Act("Назад", onBack) } }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Field("Google Places API (New): ключ", s.googleKey, { s = s.copy(googleKey = it) }, secret = true)
            Field("Яндекс, API Поиска по организациям: ключ", s.yandexKey, { s = s.copy(yandexKey = it) }, secret = true)
            Field("2ГИС Places API: ключ", s.gisKey, { s = s.copy(gisKey = it) }, secret = true)
            Field("Прокси HTTP (host:port), необязательно", s.proxy, { s = s.copy(proxy = it) }, mono = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Пауза между запросами, мс", delayTxt, { delayTxt = it.filter { ch -> ch.isDigit() } }, Modifier.weight(1f), KeyboardType.Number, mono = true)
                Field("Лимит результатов на источник", maxTxt, { maxTxt = it.filter { ch -> ch.isDigit() } }, Modifier.weight(1f), KeyboardType.Number, mono = true)
            }
            Button(
                onClick = {
                    vm.saveSettings(s.copy(
                        delayMs = (delayTxt.toLongOrNull() ?: 400L).coerceIn(0L, 10000L),
                        maxPerSource = (maxTxt.toIntOrNull() ?: 120).coerceIn(20, 500),
                    ))
                    onBack()
                },
                shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth(),
            ) { Text("Сохранить") }
            Text(
                "Ключи хранятся только на устройстве. Лимиты: Google — до 60 результатов на запрос; " +
                    "2ГИС — зависит от тарифа ключа; Яндекс — до 500 на запрос, рейтинг не отдаётся " +
                    "(при фильтре по рейтингу такие записи скрываются, пока их не дополнит другой источник).",
                fontSize = 12.sp, color = c.onSurfaceVariant,
            )
        }
    }
}
