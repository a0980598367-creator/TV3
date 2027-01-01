package com.imarflex.ducktv

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val BgDark = Color(0xFF131820)
val CardCream = Color(0xFFFAF7F0)
val DuckOrange = Color(0xFFFF9F1C)
val DuckOutline = Color(0xFF4A3525)
val CheekPink = Color(0xFFFF9E80)
val LeafGreen = Color(0xFF38B000)

data class HdmiItem(val id: String, val name: String, val connected: Boolean)

class MainActivity : ComponentActivity() {
    private var volumeTrigger by mutableIntStateOf(0)
    private var currentVolume by mutableIntStateOf(50)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        currentVolume = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100) / maxVol

        setContent {
            CallDuckTvApp(
                volumeTrigger = volumeTrigger,
                currentVolume = currentVolume
            )
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val dir = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
            currentVolume = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100) / maxVol
            volumeTrigger++
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
fun CallDuckTvApp(volumeTrigger: Int, currentVolume: Int) {
    val context = LocalContext.current
    var noSignalPort by remember { mutableStateOf<String?>(null) }
    var showDrawer by remember { mutableStateOf(false) }
    var loadingTarget by remember { mutableStateOf<String?>(null) }
    var showVolumeHud by remember { mutableStateOf(false) }
    var isQuacking by remember { mutableStateOf(false) }

    LaunchedEffect(volumeTrigger) {
        if (volumeTrigger > 0) {
            showVolumeHud = true
            isQuacking = true
            delay(450)
            isQuacking = false
            delay(2000)
            showVolumeHud = false
        }
    }

    LaunchedEffect(loadingTarget) {
        if (loadingTarget != null) {
            delay(1200)
            loadingTarget = null
        }
    }

    val hdmiList = remember {
        val mgr = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        val list = mgr?.tvInputList?.filter { it.type == TvInputInfo.TYPE_HDMI }?.map { info ->
            val state = mgr.getInputState(info.id)
            HdmiItem(info.id, info.loadLabel(context).toString(), state == TvInputManager.INPUT_STATE_CONNECTED)
        }.orEmpty()
        list.ifEmpty {
            listOf(
                HdmiItem("hdmi1", "HDMI 1 (PC / 主機)", true),
                HdmiItem("hdmi2", "HDMI 2 (機上盒)", true),
                HdmiItem("hdmi3", "HDMI 3 (空閒)", false)
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgDark)) {
        if (noSignalPort != null) {
            NoSignalScreen(
                portName = noSignalPort!!,
                onAutoSwitch = {
                    val active = hdmiList.firstOrNull { it.connected }
                    if (active != null) {
                        loadingTarget = active.name
                        launchHdmi(context, active.id)
                    }
                    noSignalPort = null
                },
                onBackHome = { noSignalPort = null }
            )
        } else {
            HomeScreen(
                hdmiList = hdmiList,
                onSelectHdmi = { item ->
                    if (!item.connected) {
                        noSignalPort = item.name
                    } else {
                        loadingTarget = item.name
                        launchHdmi(context, item.id)
                    }
                },
                onOpenDrawer = { showDrawer = true },
                onLoadingApp = { label -> loadingTarget = label }
            )
        }

        if (showDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { showDrawer = false },
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(340.dp)
                        .background(Color(0xFF1B222D))
                        .padding(28.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PeekingDuckIcon(modifier = Modifier.size(56.dp), elevatedHead = true)
                            Spacer(Modifier.width(12.dp))
                            Text("訊號源快捷清單", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(24.dp))
                        hdmiList.forEach { item ->
                            DuckFocusableButton(
                                text = "${item.name} ${if (item.connected) "●" else "○"}",
                                fullWidth = true,
                                onClick = {
                                    showDrawer = false
                                    if (!item.connected) noSignalPort = item.name
                                    else {
                                        loadingTarget = item.name
                                        launchHdmi(context, item.id)
                                    }
                                }
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                    DuckFocusableButton(
                        text = "返回首頁",
                        fullWidth = true,
                        highlightDefault = true,
                        onClick = {
                            showDrawer = false
                            noSignalPort = null
                        }
                    )
                }
            }
        }

        if (loadingTarget != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(32.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardCream)
                    .border(3.dp, DuckOrange, RoundedCornerShape(24.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DuckFootprintIcon(modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("正在載入 $loadingTarget ...", color = BgDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showVolumeHud) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .width(680.dp)
                    .clip(RoundedCornerShape(40.dp))
                    .background(Color(0xE6131820))
                    .border(2.dp, CardCream.copy(alpha = 0.35f), RoundedCornerShape(40.dp))
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("音量", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(18.dp))
                    Box(modifier = Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.CenterStart) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                        val fraction = (currentVolume / 100f).coerceIn(0.05f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(DuckOrange)
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Spacer(Modifier.weight(fraction))
                            SwimmingDuckIcon(isQuacking = isQuacking, modifier = Modifier.size(46.dp))
                            if (fraction < 1f) Spacer(Modifier.weight(1f - fraction))
                        }
                    }
                    Spacer(Modifier.width(18.dp))
                    Text("$currentVolume", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    hdmiList: List<HdmiItem>,
    onSelectHdmi: (HdmiItem) -> Unit,
    onOpenDrawer: () -> Unit,
    onLoadingApp: (String) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("IMARFLEX", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(14.dp))
                PeekingDuckIcon(modifier = Modifier.size(48.dp), elevatedHead = true)
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .background(CardCream, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("午安！按方向鍵一秒切訊號源", color = BgDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DuckFocusableButton(text = "訊號源清單", onClick = onOpenDrawer)
                DuckFocusableButton(
                    text = "Wi-Fi 網路設定",
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
            }
        }

        Spacer(Modifier.height(34.dp))
        Text("訊號源快捷島", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            items(hdmiList) { item ->
                var focused by remember { mutableStateOf(false) }
                Box(modifier = Modifier.width(265.dp).height(195.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(165.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(CardCream)
                            .border(if (focused) 4.dp else 0.dp, DuckOrange, RoundedCornerShape(28.dp))
                            .onFocusChanged { focused = it.isFocused }
                            .clickable { onSelectHdmi(item) }
                            .padding(22.dp)
                    ) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.name, color = BgDark, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(if (item.connected) LeafGreen else Color.Gray)
                                )
                            }
                            Text(
                                text = if (item.connected) "● 已連線（按確定切換）" else "○ 未接裝置",
                                color = if (item.connected) LeafGreen else Color.Gray,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (focused) {
                        PeekingDuckIcon(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .size(64.dp),
                            elevatedHead = true
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(30.dp))
        Text("常用串流與設定", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            val apps = listOf(
                "YouTube" to "com.google.android.youtube.tv",
                "Netflix" to "com.netflix.ninja",
                "Disney+" to "com.disney.disneyplus",
                "系統設定" to "SETTINGS"
            )
            apps.forEach { (label, pkg) ->
                DuckFocusableButton(text = label, onClick = {
                    onLoadingApp(label)
                    if (pkg == "SETTINGS") {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else {
                        val intent = context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
                            ?: context.packageManager.getLaunchIntentForPackage(pkg)
                        if (intent != null) context.startActivity(intent)
                    }
                })
            }
        }
    }
}

@Composable
fun NoSignalScreen(portName: String, onAutoSwitch: () -> Unit, onBackHome: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PeekingDuckIcon(modifier = Modifier.size(110.dp), elevatedHead = true)
        Spacer(Modifier.height(20.dp))
        Text("$portName 目前無訊號", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("請確認外接裝置已開機，或直接跳轉至有訊號的孔位", color = Color.LightGray, fontSize = 20.sp)
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            DuckFocusableButton(text = "▶ 自動跳轉至有訊號孔位", highlightDefault = true, onClick = onAutoSwitch)
            DuckFocusableButton(text = "返回首頁", onClick = onBackHome)
        }
    }
}

@Composable
fun DuckFocusableButton(
    text: String,
    fullWidth: Boolean = false,
    highlightDefault: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = if (focused || highlightDefault) DuckOrange else CardCream
    Box(
        modifier = Modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(if (focused) 3.dp else 0.dp, Color.White, RoundedCornerShape(24.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 26.dp, vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = BgDark, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PeekingDuckIcon(modifier: Modifier = Modifier, elevatedHead: Boolean = true) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val headOffsetY = if (elevatedHead) -h * 0.06f else 0f

        drawOval(DuckOutline, Offset(w * 0.44f, h * 0.05f + headOffsetY), Size(w * 0.08f, h * 0.14f))
        drawOval(CardCream, Offset(w * 0.45f, h * 0.07f + headOffsetY), Size(w * 0.07f, h * 0.12f))

        drawOval(CardCream, Offset(w * 0.18f, h * 0.14f + headOffsetY), Size(w * 0.64f, h * 0.56f))
        drawOval(DuckOutline, Offset(w * 0.18f, h * 0.14f + headOffsetY), Size(w * 0.64f, h * 0.56f), style = Stroke(3f))

        drawCircle(DuckOutline, radius = w * 0.042f, center = Offset(w * 0.36f, h * 0.38f + headOffsetY))
        drawCircle(DuckOutline, radius = w * 0.042f, center = Offset(w * 0.64f, h * 0.38f + headOffsetY))
        drawCircle(CheekPink.copy(alpha = 0.7f), radius = w * 0.055f, center = Offset(w * 0.28f, h * 0.46f + headOffsetY))
        drawCircle(CheekPink.copy(alpha = 0.7f), radius = w * 0.055f, center = Offset(w * 0.72f, h * 0.46f + headOffsetY))

        drawOval(DuckOrange, Offset(w * 0.35f, h * 0.44f + headOffsetY), Size(w * 0.30f, h * 0.16f))
        drawOval(DuckOutline, Offset(w * 0.35f, h * 0.44f + headOffsetY), Size(w * 0.30f, h * 0.16f), style = Stroke(2.5f))

        val leftPaw = Path().apply {
            moveTo(w * 0.20f, h * 0.88f)
            lineTo(w * 0.26f, h * 0.72f)
            lineTo(w * 0.32f, h * 0.88f)
            lineTo(w * 0.38f, h * 0.72f)
            lineTo(w * 0.43f, h * 0.88f)
            close()
        }
        val rightPaw = Path().apply {
            moveTo(w * 0.57f, h * 0.88f)
            lineTo(w * 0.62f, h * 0.72f)
            lineTo(w * 0.68f, h * 0.88f)
            lineTo(w * 0.74f, h * 0.72f)
            lineTo(w * 0.80f, h * 0.88f)
            close()
        }
        drawPath(leftPaw, DuckOrange)
        drawPath(leftPaw, DuckOutline, style = Stroke(2.5f))
        drawPath(rightPaw, DuckOrange)
        drawPath(rightPaw, DuckOutline, style = Stroke(2.5f))
    }
}

@Composable
fun DuckFootprintIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val footprint = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.16f, h * 0.36f)
            lineTo(w * 0.34f, h * 0.42f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.66f, h * 0.42f)
            lineTo(w * 0.84f, h * 0.36f)
            close()
        }
        drawPath(footprint, DuckOrange)
        drawPath(footprint, DuckOutline, style = Stroke(2f))
    }
}

@Composable
fun SwimmingDuckIcon(isQuacking: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(Color(0xFF4CC9F0), Offset(w * 0.1f, h * 0.82f), Offset(w * 0.9f, h * 0.82f), strokeWidth = 3f)
        drawOval(CardCream, Offset(w * 0.15f, h * 0.42f), Size(w * 0.62f, h * 0.38f))
        drawCircle(CardCream, radius = w * 0.22f, center = Offset(w * 0.65f, h * 0.34f))
        drawCircle(DuckOutline, radius = w * 0.035f, center = Offset(w * 0.70f, h * 0.30f))
        if (isQuacking) {
            drawOval(DuckOrange, Offset(w * 0.80f, h * 0.26f), Size(w * 0.20f, h * 0.10f))
            drawOval(DuckOrange, Offset(w * 0.79f, h * 0.38f), Size(w * 0.18f, h * 0.08f))
        } else {
            drawOval(DuckOrange, Offset(w * 0.80f, h * 0.32f), Size(w * 0.20f, h * 0.10f))
        }
    }
}

fun launchHdmi(context: Context, inputId: String) {
    try {
        val uri = TvContract.buildChannelUriForPassthroughInput(inputId)
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
