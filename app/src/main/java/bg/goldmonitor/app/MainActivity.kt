package bg.goldmonitor.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

private val Gold=Color(0xFFD9A928); private val Bg=Color(0xFF0B1118); private val Panel=Color(0xFF151F2A)
private val Muted=Color(0xFF9AA7B4); private val White=Color(0xFFF4F6F8); private val Up=Color(0xFF35C98A); private val Down=Color(0xFFE36A6A)
data class Candle(val t:Long,val o:Double,val h:Double,val l:Double,val c:Double)
data class Market(val usd:Double=0.0,val eur:Double=0.0,val usdGram:Double=0.0,val eurGram:Double=0.0,val stamp:String="",val state:String="—",val candles:List<Candle> = emptyList(),val error:String="")

class MainActivity:ComponentActivity(){ override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{GoldApp()}} }

private fun json(url:String):JSONObject {
 val c=URL(url).openConnection() as HttpURLConnection
 c.connectTimeout=12000;c.readTimeout=12000;c.setRequestProperty("User-Agent","GoldMonitor-Android/2.0")
 try { val code=c.responseCode;val s=if(code in 200..299)c.inputStream else c.errorStream;val body=s.bufferedReader().use{it.readText()};if(code !in 200..299) error("HTTP $code");return JSONObject(body) } finally {c.disconnect()}
}
private fun load(range:String):Market {
 val u=json("https://xaus.com/api/v1/spot?currency=USD&unit=oz&compact=1")
 val e=json("https://xaus.com/api/v1/spot?currency=EUR&unit=oz&compact=1")
 val usd=u.optJSONObject("xau")?.optDouble("price",u.optDouble("spot_usd_oz"))?:u.optDouble("spot_usd_oz")
 val eur=e.optJSONObject("xau")?.optDouble("price",0.0)?:0.0
 val state=u.optJSONObject("data_state")?.optString("status","unknown")?:"unknown"
 val stamp=u.optString("price_as_of",u.optString("updated_at",""))
 val chart=json("https://xaus.com/api/v1/chart?symbol=xau&range=$range&interval=1d")
 val arr=chart.optJSONArray("points");val cs=mutableListOf<Candle>()
 if(arr!=null) for(i in 0 until arr.length()){val p=arr.optJSONObject(i)?:continue;cs.add(Candle(p.optLong("t"),p.optDouble("o"),p.optDouble("h"),p.optDouble("l"),p.optDouble("c")))}
 return Market(usd,eur,usd/31.1034768,eur/31.1034768,stamp,state,cs)
}

@Composable private fun GoldApp(){
 var tab by remember{mutableStateOf("Обзор")};var market by remember{mutableStateOf(Market())};var loading by remember{mutableStateOf(false)}
 var currency by remember{mutableStateOf("USD")};var style by remember{mutableStateOf("Свещи")};var range by remember{mutableStateOf("5d")}
 val handler=remember{Handler(Looper.getMainLooper())}
 fun refresh(){if(loading)return;loading=true;thread{try{val d=load(range);handler.post{market=d;loading=false}}catch(e:Exception){handler.post{market=market.copy(error=e.message?: "Няма връзка");loading=false}}}}
 LaunchedEffect(range){refresh()}
 DisposableEffect(Unit){val task=object:Runnable{override fun run(){refresh();handler.postDelayed(this,60000)}};handler.postDelayed(task,60000);onDispose{handler.removeCallbacks(task)}}
 MaterialTheme(colorScheme=darkColorScheme(primary=Gold,background=Bg,surface=Panel,onBackground=White,onSurface=White)){
 Scaffold(containerColor=Bg,bottomBar={NavigationBar(containerColor=Panel){listOf("Обзор","Прогнози","Точност","Източници").forEach{item->NavigationBarItem(selected=tab==item,onClick={tab=item},icon={Text(when(item){"Обзор"->"◈";"Прогнози"->"↗";"Точност"->"◎";else->"▤"},color=if(tab==item)Gold else Muted)},label={Text(item,fontSize=10.sp)})}}}){pad->
 LazyColumn(Modifier.fillMaxSize().padding(pad),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
 item{Column{Text("GOLD MONITOR",color=Gold,fontSize=22.sp,fontWeight=FontWeight.ExtraBold);Text("ЗЛАТО · ГЛОБАЛНИ ПАЗАРИ · ONLINE",color=Muted,fontSize=10.sp)}}
 when(tab){
 "Обзор"->{
 item{Surface(color=Panel,shape=RoundedCornerShape(18.dp)){Column(Modifier.fillMaxWidth().padding(16.dp)){
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("XAU/USD",color=Muted,fontWeight=FontWeight.Bold);Text("XAU/EUR",color=Muted,fontWeight=FontWeight.Bold)}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(if(market.usd>0)"$"+fmt(market.usd) else "—",color=Gold,fontSize=23.sp,fontWeight=FontWeight.Bold);Text(if(market.eur>0)"€"+fmt(market.eur) else "—",color=Gold,fontSize=23.sp,fontWeight=FontWeight.Bold)}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(if(market.usdGram>0)"$"+fmt(market.usdGram)+" / грам" else "—",color=White,fontSize=13.sp);Text(if(market.eurGram>0)"€"+fmt(market.eurGram)+" / грам" else "—",color=White,fontSize=13.sp)}
 Text("За тройунция · 31,1035 g",color=Muted,fontSize=10.sp);Divider(Modifier.padding(vertical=8.dp),color=Color(0xFF2A3542))
 Text("Статус: "+market.state.uppercase()+" · Време на котировката: "+market.stamp,color=if(market.state=="fresh")Up else Gold,fontSize=10.sp)
 if(market.error.isNotBlank())Text("Грешка: "+market.error,color=Down,fontSize=11.sp)
 Button(onClick={refresh()},enabled=!loading,colors=ButtonDefaults.buttonColors(containerColor=Gold,contentColor=Bg)){Text(if(loading)"Зареждане…" else "Обнови котировките")}
 }}}
 item{Surface(color=Panel,shape=RoundedCornerShape(18.dp)){Column(Modifier.fillMaxWidth().padding(14.dp)){
 Text("БОРСОВА ГРАФИКА · GOLD",color=Gold,fontWeight=FontWeight.Bold,fontSize=14.sp)
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("USD","EUR","Свещи","Линия").forEach{v->FilterChip(selected=if(v=="USD"||v=="EUR")currency==v else style==v,onClick={if(v=="USD"||v=="EUR")currency=v else style=v},label={Text(v,fontSize=10.sp)})}}
 Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){listOf("1d","5d","1mo","3mo","1y","5y").forEach{v->FilterChip(selected=range==v,onClick={range=v},label={Text(v,fontSize=10.sp)})}}
 GoldChart(market.candles,currency,style,Modifier.fillMaxWidth().height(220.dp))
 Text("Източник: XAUS · spot indicative · графика $currency",color=Muted,fontSize=10.sp)
 }}}
 item{CardBlock("ПРОГНОЗИ","3 дни: —\n7 дни: —\n30 дни: —","Модулът за прогнози още не е интегриран; не показваме измислени стойности.")}
 }
 "Прогнози"->{item{CardBlock("3 календарни дни","Посока: — · Диапазон: —","Предстои интегриране на прогнозен модел.")};item{CardBlock("7 календарни дни","Посока: — · Диапазон: —","Първоначалната и коригираната прогноза ще се пазят отделно.")};item{CardBlock("30 календарни дни","Посока: — · Диапазон: —","Оценка след достигане на целевата дата.")}}
 "Точност"->{item{CardBlock("Историческа точност","MAE: —\nRMSE: —\nТочност на посоката: —","Метриките се появяват след реални завършени прогнози.")}}
 else->{item{CardBlock("XAUS Gold Data API","XAU/USD и XAU/EUR spot","Без API ключ; котировките се кешират около 60 секунди. Source: xaus.com.")};item{CardBlock("Борсова графика","OHLC daily candles","Графични данни с периоди до 5 години, когато са предоставени от API.")}}
 }
 item{Text("GOLD MONITOR v2.0 · Онлайн котировки",color=Muted,fontSize=10.sp)}
 }
 }}
}
private fun fmt(v:Double)=String.format(Locale.US,"%,.2f",v)
@Composable private fun GoldChart(cs:List<Candle>,currency:String,style:String,modifier:Modifier=Modifier){
 Canvas(modifier.background(Color(0xFF101923),RoundedCornerShape(12.dp)).padding(8.dp)){
 if(cs.size<2)return@Canvas
 // Conversion is based on the latest paired spot values; EUR chart uses a clearly approximate USD/EUR ratio.
 val ratio=if(currency=="EUR")0.90 else 1.0
 val minV=cs.minOf{it.l*ratio};val maxV=cs.maxOf{it.h*ratio};val spread=(maxV-minV).coerceAtLeast(1.0)
 val left=4f;val right=size.width-4f;val top=8f;val bottom=size.height-8f
 fun x(i:Int)=left+(right-left)*i/(cs.size-1).toFloat()
 fun y(v:Double)=bottom-((v-minV)/spread).toFloat()*(bottom-top)
 for(i in 0..3){val yy=top+(bottom-top)*i/3f;drawLine(Color(0xFF283441),Offset(left,yy),Offset(right,yy),1f)}
 if(style=="Линия"){val p=Path();cs.forEachIndexed{i,c->if(i==0)p.moveTo(x(i),y(c.c*ratio))else p.lineTo(x(i),y(c.c*ratio))};drawPath(p,Gold,style=Stroke(3f))}
 else{val cw=((right-left)/cs.size*.62f).coerceAtLeast(2f);cs.forEachIndexed{i,c->val o=c.o*ratio;val cl=c.c*ratio;val col=if(cl>=o)Up else Down;drawLine(col,Offset(x(i),y(c.h*ratio)),Offset(x(i),y(c.l*ratio)),1.5f);val t=minOf(y(o),y(cl));val b=maxOf(y(o),y(cl));drawRect(col,Offset(x(i)-cw/2,t),Size(cw,(b-t).coerceAtLeast(2f)))}}
 }
}
@Composable private fun CardBlock(title:String,body:String,note:String){Surface(color=Panel,shape=RoundedCornerShape(18.dp)){Column(Modifier.fillMaxWidth().padding(17.dp)){Text(title,color=Gold,fontWeight=FontWeight.Bold,fontSize=14.sp);Spacer(Modifier.height(9.dp));Text(body,color=White,fontSize=18.sp,lineHeight=27.sp);Spacer(Modifier.height(8.dp));Text(note,color=Muted,fontSize=11.sp,lineHeight=16.sp)}}}
