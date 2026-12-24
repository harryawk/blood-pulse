package com.harryawk.pulsekotlin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val bg = Color(0xFF0A0B0F)
private val panel = Color(0xFF141720)
private val stroke = Color(0xFF293142)
private val pink = Color(0xFFFF3D66)
private val muted = Color(0xFF8792A8)
private val cyan = Color(0xFF20C9F5)
private val green = Color(0xFF00C98D)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PulseApp() }
    }
}

@Composable private fun PulseApp() {
    var tab by remember { mutableIntStateOf(0) }
    var pattern by remember { mutableIntStateOf(0) }
    var preset by remember { mutableIntStateOf(1) }
    var running by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(25 * 60) }
    var reaction by remember { mutableStateOf("TAP TO START") }
    var startedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(running) {
        while (running) { delay(1000); if (seconds > 0) seconds-- else running = false }
    }
    Column(Modifier.fillMaxSize().background(bg).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) { Dot(pink); Spacer(Modifier.width(8.dp)); Text("PULSE", color=Color.White, fontSize=19.sp, fontWeight=FontWeight.Bold, letterSpacing=2.sp) }
            Pill("KOTLIN", pink)
        }
        Spacer(Modifier.height(24.dp))
        when (tab) {
            0 -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    listOf("Box 4-4","4-7-8","Flow","Deep").forEachIndexed { i,s -> Choice(s, pattern==i, Modifier.weight(1f)) { pattern=i } }
                }
                Spacer(Modifier.height(20.dp))
                Card(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) {
                        BreathRings(Modifier.fillMaxWidth().aspectRatio(1f))
                        Column(horizontalAlignment=Alignment.CenterHorizontally) { Text("INHALE", color=pink, fontWeight=FontWeight.Bold, letterSpacing=2.sp); Text("3.2s",color=Color.White,fontSize=30.sp,fontWeight=FontWeight.Bold) }
                        Text("4s Inhale · 4s Hold · 4s Exhale · 4s Hold", color=muted, fontSize=11.sp, modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=22.dp))
                    }
                }
                Spacer(Modifier.height(20.dp)); Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { Stat("CYCLES","04",Color.White,Modifier.weight(1f)); Stat("CALM MIN","01",cyan,Modifier.weight(1f)); Stat("TEMPO","3.8 bpm",green,Modifier.weight(1f)) }
                Spacer(Modifier.height(14.dp)); Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { Action(if(running) "Pause Session" else "Begin Session",Modifier.weight(1f),pink){running=!running}; Action("Reset",Modifier.width(88.dp),panel){running=false} }
                Spacer(Modifier.height(16.dp)); Text("Pure Kotlin · Native Android · Compose UI", color=muted, fontSize=11.sp)
            }
            1 -> {
                Text("FOCUS", color=Color.White,fontSize=26.sp,fontWeight=FontWeight.Bold); Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("15m","25m Flow","45m","5m Break").forEachIndexed { i,s -> Choice(s,preset==i,Modifier.weight(1f)){preset=i;seconds=listOf(900,1500,2700,300)[i];running=false} } }
                Spacer(Modifier.height(20.dp)); Card(Modifier.weight(1f).fillMaxWidth()) { Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){ ProgressRing(seconds/1500f); Text("%02d:%02d".format(seconds/60,seconds%60),color=Color.White,fontSize=42.sp,fontWeight=FontWeight.Bold) } }
                Spacer(Modifier.height(16.dp)); Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Action(if(running)"Pause" else "Start focus",Modifier.weight(1f),pink){running=!running};Action("+5 min",Modifier.width(100.dp),panel){seconds+=300};Action("Reset",Modifier.width(82.dp),panel){seconds=listOf(900,1500,2700,300)[preset];running=false}}
            }
            else -> {
                Text("REACTION LAB",color=Color.White,fontSize=26.sp,fontWeight=FontWeight.Bold); Spacer(Modifier.height(16.dp))
                Card(Modifier.fillMaxWidth().weight(1f)) { Box(Modifier.fillMaxSize().clickable { if(reaction=="TAP TO START") { reaction="WAIT…"; startedAt=System.nanoTime() } else { reaction="${(System.nanoTime()-startedAt)/1_000_000} ms" } },contentAlignment=Alignment.Center) { Column(horizontalAlignment=Alignment.CenterHorizontally){ Text(reaction,color=pink,fontSize=28.sp,fontWeight=FontWeight.Bold); Spacer(Modifier.height(10.dp)); Text("Tap the card when it changes",color=muted) } } }
                Spacer(Modifier.height(18.dp)); Card(Modifier.fillMaxWidth().height(260.dp)){Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("VULKAN CONSTELLATION\n\nKotlin canvas comparison",color=muted,fontSize=15.sp,lineHeight=24.sp)}}
            }
        }
        Spacer(Modifier.height(18.dp)); Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(panel).padding(7.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
            listOf("Breathe","Focus","Lab").forEachIndexed { i,s -> Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if(tab==i) Color(0xFF32141E) else Color.Transparent).clickable{tab=i}.padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally){Dot(if(tab==i)pink else muted); Spacer(Modifier.height(4.dp));Text(s,color=if(tab==i)Color.White else muted,fontSize=12.sp)} }
        }
    }
}

@Composable private fun Card(modifier: Modifier=Modifier, content: @Composable ()->Unit) { Box(modifier.clip(RoundedCornerShape(24.dp)).background(panel),contentAlignment=Alignment.Center){content()} }
@Composable private fun Dot(c:Color){Box(Modifier.size(8.dp).clip(CircleShape).background(c))}
@Composable private fun Pill(s:String,c:Color){Box(Modifier.clip(CircleShape).background(Color(0xFF24121A)).padding(horizontal=14.dp,vertical=7.dp)){Text(s,color=c,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}}
@Composable private fun Choice(s:String,selected:Boolean,modifier:Modifier=Modifier,onClick:()->Unit){Box(modifier.clip(CircleShape).background(if(selected)Color(0xFF32141E) else panel).clickable(onClick=onClick).padding(vertical=10.dp),contentAlignment=Alignment.Center){Text(s,color=if(selected)pink else muted,fontSize=11.sp)}}
@Composable private fun Stat(label:String,value:String,color:Color,modifier:Modifier){Column(modifier.clip(RoundedCornerShape(18.dp)).background(panel).padding(12.dp)){Text(label,color=muted,fontSize=9.sp,letterSpacing=1.sp);Spacer(Modifier.height(7.dp));Text(value,color=color,fontSize=16.sp,fontWeight=FontWeight.Bold)}}
@Composable private fun Action(label:String,modifier:Modifier,color:Color,onClick:()->Unit){Box(modifier.height(50.dp).clip(RoundedCornerShape(18.dp)).background(color).clickable(onClick=onClick),contentAlignment=Alignment.Center){Text(label,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=14.sp)}}
@Composable private fun BreathRings(modifier:Modifier){Canvas(modifier.padding(26.dp)){val r=size.minDimension*.36f;drawCircle(stroke,radius=r*1.38f,style=Stroke(1.dp.toPx()));drawCircle(pink,radius=r,style=Stroke(1.dp.toPx()));drawCircle(pink.copy(alpha=.35f),radius=r*.75f,style=Stroke(1.dp.toPx()));drawArc(pink,-90f,260f,false,topLeft=Offset(size.width/2-r*1.2f,size.height/2-r*1.2f),size=Size(r*2.4f,r*2.4f),style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))}}
@Composable private fun ProgressRing(progress:Float){Canvas(Modifier.size(280.dp)){val sw=9.dp.toPx();drawArc(stroke,-90f,360f,false,style=Stroke(sw,cap=StrokeCap.Round));drawArc(pink,-90f,(progress.coerceIn(0f,1f)*360f),false,style=Stroke(sw,cap=StrokeCap.Round))}}
